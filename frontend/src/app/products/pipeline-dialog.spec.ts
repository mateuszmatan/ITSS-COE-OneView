import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { fieldOf, helpOf, inputOf, text, unexplained } from '@common/testing/dom';
import { pipeline } from '../testing/fixtures';
import { Pipeline } from '../core/models';
import { PipelineDialog } from './pipeline-dialog';

describe('PipelineDialog', () => {
  let fixture: ComponentFixture<PipelineDialog>;
  let http: HttpTestingController;
  const close = vi.fn();

  async function render(stored: Pipeline) {
    TestBed.configureTestingModule({
      imports: [PipelineDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: DIALOG_DATA, useValue: { pipeline: stored } },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PipelineDialog);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
  });

  const dialog = () => fixture.componentInstance;
  const form = () => dialog()['form'];
  const page = () => fixture.nativeElement as HTMLElement;
  const submit = async () => {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  };
  const type = async (label: string, value: string) => {
    const input = inputOf(page(), label);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    input.dispatchEvent(new Event('blur'));
    await fixture.whenStable();
  };
  const labels = () =>
    [...page().querySelectorAll('ov-label')].map((label) => label.textContent?.trim());

  it('keeps the type of a stored pipeline and shows only its own job field', async () => {
    const stored = pipeline({ type: 'SECURITY', extendedPipelineJob: 'CERT/gui-extended' });
    await render(stored);

    expect(form().controls.type.disabled).toBe(true);
    expect(form().controls.extendedPipelineJob.enabled).toBe(true);
    expect(form().controls.securityPipelineJob.disabled).toBe(true);
  });

  it.each(['SECURITY', 'EXTENDED'] as const)(
    'explains every field of a %s pipeline with a help text',
    async (type) => {
      const stored = pipeline({ type });
      await render(stored);

      expect(unexplained(page())).toEqual([]);
      expect(helpOf(fieldOf(page(), 'Jenkins agents')!)).toBe(
        'Jenkins agent labels or label expressions the pipeline may run on. A run uses the one chosen in its AGENT_NAME parameter.',
      );
    },
  );

  it('shows the security pipeline field of an extended pipeline', async () => {
    const stored = pipeline({
      type: 'EXTENDED',
      securityPipelineJob: 'CERT/gui-security',
      description: 'Deploys to QC',
    });
    await render(stored);

    expect(page().querySelector('h2')?.textContent).toBe('Settings of the pipeline gui · Extended');
    expect(text(page().querySelector('.intro'))).toBe(
      'Where and how Jenkins runs this pipeline of gui. Its type cannot be changed.',
    );
    expect(labels()).toContain('Security pipeline job');
    expect(labels()).not.toContain('Extended pipeline job');
    expect(inputOf(page(), 'Security pipeline job').value).toBe('CERT/gui-security');
    expect(page().querySelector('button[type=submit]')?.textContent?.trim()).toBe('Save settings');
  });

  it('saves the settings of a stored pipeline with trimmed values', async () => {
    const stored = pipeline();
    await render(stored);

    await type('Jenkins agents', ' linux-agent,  docker ');
    await type('Jenkins job', '');
    await type('Description', '  Release build  ');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/pipelines/100' });
    expect(request.request.body).toEqual({
      type: 'FULL',
      agentLabels: ['linux-agent', 'docker'],
      extendedPipelineJob: null,
      securityPipelineJob: null,
      jenkinsJob: null,
      description: 'Release build',
      version: 3,
      optionalSteps: [],
    });
    expect(page().querySelector('ov-spinner')).not.toBeNull();
    await submit();
    http.expectNone({ method: 'PUT', url: '/api/pipelines/100' });

    request.flush(pipeline({ agentLabels: ['linux-agent', 'docker'] }));
    expect(close).toHaveBeenCalledWith(pipeline({ agentLabels: ['linux-agent', 'docker'] }));
  });

  it('reloads the settings someone else saved meanwhile and saves the next change on top', async () => {
    const stored = pipeline();
    await render(stored);

    await type('Description', 'Release build');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/pipelines/100' })
      .flush(
        { detail: 'The record was changed by someone else in the meantime.' },
        { status: 409, statusText: 'Conflict' },
      );
    const current = pipeline({ version: 4, jenkinsJob: 'DevSecOps/CERT/gui-full-v2' });
    http.expectOne({ method: 'GET', url: '/api/pipelines/100' }).flush(current);
    await fixture.whenStable();

    expect(page().querySelector('[role=alert]')?.textContent).toBe(
      'Not saved: someone else changed the settings of this pipeline after you opened them. The form now shows their settings: make your change again, then save.',
    );
    expect(inputOf(page(), 'Jenkins job').value).toBe('DevSecOps/CERT/gui-full-v2');
    expect(inputOf(page(), 'Description').value).toBe('');
    expect(page().querySelector('ov-spinner')).toBeNull();
    expect(close).not.toHaveBeenCalled();

    await type('Description', 'Release build');
    await submit();
    const request = http.expectOne({ method: 'PUT', url: '/api/pipelines/100' });
    expect(request.request.body).toMatchObject({
      jenkinsJob: 'DevSecOps/CERT/gui-full-v2',
      description: 'Release build',
      version: 4,
    });
    request.flush(current);
    expect(close).toHaveBeenCalledWith(current);
  });

  it('says when the settings someone else saved meanwhile could not be loaded', async () => {
    const stored = pipeline();
    await render(stored);

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/pipelines/100' })
      .flush(null, { status: 409, statusText: 'Conflict' });
    http
      .expectOne({ method: 'GET', url: '/api/pipelines/100' })
      .flush(null, { status: 0, statusText: 'Unknown Error' });
    await fixture.whenStable();

    expect(page().querySelector('[role=alert]')?.textContent).toBe(
      'Not saved: someone else changed the settings of this pipeline after you opened them, and the current settings could not be loaded. The portal cannot be reached. Check your network connection and try again.',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('shows a Nexus IQ GoldenFix pipeline without a job of another pipeline', async () => {
    await render(pipeline({ id: 104, type: 'NEXUS_IQ', jenkinsJob: null }));

    expect(page().querySelector('ov-hint')?.textContent).toContain(
      "GoldenFix opens a pull request with safe versions in the service's Bitbucket repository",
    );
    expect(labels()).toEqual([
      'Pipeline type',
      'Jenkins agents',
      'Jenkins job',
      'Steps a pipeline of its own design may leave out',
      'Description',
    ]);

    await type('Jenkins job', 'DevSecOps/CERT/gui-nexusiq');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/pipelines/104' });
    expect(request.request.body).toEqual({
      type: 'NEXUS_IQ',
      agentLabels: ['linux-agent'],
      extendedPipelineJob: null,
      securityPipelineJob: null,
      jenkinsJob: 'DevSecOps/CERT/gui-nexusiq',
      description: null,
      version: 3,
      optionalSteps: [],
    });
    const saved = pipeline({ id: 104, type: 'NEXUS_IQ' });
    request.flush(saved);
    expect(close).toHaveBeenCalledWith(saved);
  });

  it('offers only the steps of the pipeline type that a pipeline of its own design may leave out', async () => {
    const stored = pipeline({
      type: 'EXTENDED',
      securityPipelineJob: 'CERT/gui-security',
      optionalSteps: ['performanceTests'],
    });
    await render(stored);

    const select = fieldOf(
      page(),
      'Steps a pipeline of its own design may leave out',
    )!.querySelector('select')!;
    expect(select.multiple).toBe(true);
    expect([...select.options].map((option) => option.textContent?.trim())).toEqual([
      'Deployment to the lower test region',
      'Regression tests',
      'Smoke tests',
      'Performance tests',
      'DAST (AppScan)',
    ]);
    expect([...select.selectedOptions].map((option) => option.textContent?.trim())).toEqual([
      'Performance tests',
    ]);
    expect(helpOf(fieldOf(page(), 'Steps a pipeline of its own design may leave out')!)).toContain(
      'refuses the release to Nexus and the deployment to the higher test region',
    );

    form().controls.optionalSteps.setValue(['dast', 'smokeTests']);
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/pipelines/100' });
    expect(request.request.body.optionalSteps).toEqual(['smokeTests', 'dast']);
    request.flush(stored);
  });

  it('keeps of the stored steps only those of the pipeline type', async () => {
    await render(pipeline({ type: 'SECURITY', optionalSteps: ['sast', 'dast', 'unitTests'] }));

    expect(form().controls.optionalSteps.value).toEqual(['unitTests', 'sast']);
  });

  it('refuses unusable agent labels and job paths before sending', async () => {
    await render(pipeline());

    await type('Jenkins agents', `linux && docker, ${'x'.repeat(101)}`);
    await type('Jenkins job', 'DevSecOps/CERT?branch=main');
    await submit();

    http.expectNone('/api/pipelines/100');
    const errors = [...page().querySelectorAll('ov-error')].map((e) => e.textContent?.trim());
    expect(errors).toContain(`At most 100 characters per label: ${'x'.repeat(101)}`);
    expect(errors).toContain(
      'A job path such as DevSecOps/CERT/backend-api-full, or an http or https URL',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('marks the fields the API refused and lists the problems without a field', async () => {
    await render(pipeline());

    await submit();
    http.expectOne({ method: 'PUT', url: '/api/pipelines/100' }).flush(
      {
        title: 'Bad Request',
        detail: 'The request has invalid values',
        errors: [
          { field: 'jenkinsJob', message: 'is used by the full pipeline of api' },
          { field: 'serviceId', message: 'the service was deleted' },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();

    expect(form().controls.jenkinsJob.errors).toEqual({
      server: 'is used by the full pipeline of api',
    });
    expect(page().querySelector('[role=alert]')?.textContent).toBe('the service was deleted');
    expect(page().querySelector('ov-spinner')).toBeNull();
    expect(close).not.toHaveBeenCalled();
  });
});
