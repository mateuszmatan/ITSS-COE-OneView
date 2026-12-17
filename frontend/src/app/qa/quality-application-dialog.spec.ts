import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { checkboxOf, fieldOf, helpOf, inputOf, text, unexplained } from '@common/testing/dom';
import { QualityApplication } from './qa-models';
import { notInQuality, qualityApplication } from '../testing/fixtures';
import {
  QualityApplicationDialog,
  QualityApplicationDialogData,
} from './quality-application-dialog';

describe('QualityApplicationDialog', () => {
  let fixture: ComponentFixture<QualityApplicationDialog>;
  let http: HttpTestingController;
  const close = vi.fn();
  const reloaded = vi.fn();
  const bbhTargets = { coveragePercent: 80, passRatePercent: 95, maxCriticalDefects: 0 };

  async function open(application: QualityApplication) {
    TestBed.configureTestingModule({
      imports: [QualityApplicationDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useValue: { application, bbhTargets, reloaded } satisfies QualityApplicationDialogData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(QualityApplicationDialog);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
    reloaded.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;

  async function type(label: string, value: string) {
    const input = inputOf(page(), label);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('sets up an application that never took part, with the BBH targets as hints', async () => {
    await open(notInQuality());

    expect(text(page().querySelector('h2'))).toBe('Set up PayHub in QM Metrics');
    expect(text(page().querySelector('.intro'))).toBe(
      'PayHub (PAY) of Fund Services. Fields left empty are not set.',
    );
    expect(unexplained(page())).toEqual([]);
    expect(checkboxOf(page(), 'Takes part in QM Metrics').checked).toBe(true);
    expect(checkboxOf(page(), 'Visible in QM Metrics').checked).toBe(true);
    expect(inputOf(page(), 'Apollo ID').value).toBe('');
    expect(text(fieldOf(page(), 'Code coverage (%)')?.querySelector('ov-hint'))).toBe(
      'BBH target: at least 80%',
    );
    expect(text(fieldOf(page(), 'Open critical defects (at most)')?.querySelector('ov-hint'))).toBe(
      'BBH target: at most 0',
    );
    expect(text(page().querySelector('button[type=submit]'))).toBe('Set up');

    await type('QA lead', '  Eve Ray ');
    await type('Grafana dashboard', 'https://grafana.bbh.com/d/pay');
    await type('Test pass rate (%)', '90');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/qa/applications/2' });
    expect(request.request.body).toEqual({
      enabled: true,
      visible: true,
      qaLead: 'Eve Ray',
      sonarProjectKey: null,
      defectProjectKey: null,
      dashboardUrl: 'https://grafana.bbh.com/d/pay',
      targets: { coveragePercent: null, passRatePercent: 90, maxCriticalDefects: null },
      version: null,
    });
    const saved = notInQuality({ enabled: true, qaLead: 'Eve Ray', version: 0 });
    request.flush(saved);

    expect(close).toHaveBeenCalledWith(saved);
    http.expectNone('/api/products/2/apollo-id');
  });

  it('explains that the Apollo ID is the identifier shared with DevSecOps and Agile COE', async () => {
    await open(qualityApplication());

    const field = fieldOf(page(), 'Apollo ID')!;
    expect(inputOf(page(), 'Apollo ID').value).toBe('APL-1001');
    expect(text(field.querySelector('ov-hint'))).toBe(
      'The identifier shared with DevSecOps and Agile COE; a change here shows there too',
    );
    expect(helpOf(field)).toBe(
      'The ID of the application in Apollo, the application inventory of BBH. QM Metrics, DevSecOps and Agile COE know the application by it: it is stored once, with the product, so a change here shows in all three. Grafana receives it to show the charts of this application. No two applications may carry the same one.',
    );
    expect(text(fieldOf(page(), 'Grafana dashboard')?.querySelector('ov-hint'))).toBe(
      'Only when the application has a dashboard of its own',
    );
  });

  it('maps the Apollo ID through the catalog first, then saves the rest and hides the application', async () => {
    await open(qualityApplication());

    await type('Apollo ID', ' APL-2002 ');
    checkboxOf(page(), 'Visible in QM Metrics').click();
    await submit();

    http.expectNone('/api/qa/applications/1');
    const mapping = http.expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' });
    expect(mapping.request.body).toEqual({ apolloId: 'APL-2002' });
    mapping.flush({ productId: 1, apolloId: 'APL-2002' });

    expect(reloaded).toHaveBeenCalledWith(qualityApplication({ apolloId: 'APL-2002' }));
    const request = http.expectOne({ method: 'PUT', url: '/api/qa/applications/1' });
    expect(request.request.body).toMatchObject({ enabled: true, visible: false, version: 2 });
    expect(request.request.body).not.toHaveProperty('apolloId');
    const saved = qualityApplication({ apolloId: 'APL-2002', visible: false, version: 3 });
    request.flush(saved);

    expect(close).toHaveBeenCalledWith(saved);
  });

  it('takes the Apollo ID away when the field is emptied', async () => {
    await open(qualityApplication());

    await type('Apollo ID', '  ');
    await submit();

    const mapping = http.expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' });
    expect(mapping.request.body).toEqual({ apolloId: null });
    mapping.flush({ productId: 1, apolloId: null });
    http
      .expectOne({ method: 'PUT', url: '/api/qa/applications/1' })
      .flush(qualityApplication({ apolloId: null, version: 3 }));

    expect(close).toHaveBeenCalledWith(qualityApplication({ apolloId: null, version: 3 }));
  });

  it('shows at the field what the catalog says about the Apollo ID, and saves nothing then', async () => {
    await open(qualityApplication());

    await type('Apollo ID', 'APL/2002');
    await submit();
    http.expectNone('/api/products/1/apollo-id');
    expect(text(fieldOf(page(), 'Apollo ID')?.querySelector('.invalid-feedback'))).toBe(
      'Letters, digits and . _ : - only, starting with a letter or a digit',
    );

    await type('Apollo ID', 'APL-2002');
    await submit();
    http.expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' }).flush(
      {
        errors: [
          {
            field: 'apolloId',
            message: "use letters, digits, '.', '_', ':' or '-', starting with a letter or a digit",
          },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();

    expect(text(fieldOf(page(), 'Apollo ID')?.querySelector('.invalid-feedback'))).toBe(
      "use letters, digits, '.', '_', ':' or '-', starting with a letter or a digit",
    );
    expect(text(page().querySelector('[role=alert]'))).toBe(
      'The portal did not accept some values. They are marked in the form.',
    );
    http.expectNone('/api/qa/applications/1');

    await type('Apollo ID', 'APL-1002');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' })
      .flush(
        { detail: 'Apollo ID APL-1002 is already used by PayHub' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(text(fieldOf(page(), 'Apollo ID')?.querySelector('.invalid-feedback'))).toBe(
      'Apollo ID APL-1002 is already used by PayHub',
    );
    expect(text(page().querySelector('[role=alert]'))).toBe(
      'The portal did not accept some values. They are marked in the form.',
    );
    http.expectNone('/api/qa/applications/1');
    expect(reloaded).not.toHaveBeenCalled();
    expect(close).not.toHaveBeenCalled();
  });

  it('says that nothing was saved when the catalog cannot take the Apollo ID at all', async () => {
    await open(qualityApplication());

    await type('Apollo ID', 'APL-2002');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' })
      .flush({ detail: 'Product 1 does not exist' }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toBe(
      'The Apollo ID could not be saved, so nothing was saved. Product 1 does not exist',
    );
    http.expectNone('/api/qa/applications/1');
    expect(close).not.toHaveBeenCalled();
  });

  it('says that the Apollo ID was saved when the rest was not, and does not send it again', async () => {
    await open(qualityApplication());

    await type('Apollo ID', 'APL-2002');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' })
      .flush({ productId: 1, apolloId: 'APL-2002' });
    http
      .expectOne({ method: 'PUT', url: '/api/qa/applications/1' })
      .flush(
        { errors: [{ field: 'qaLead', message: 'is not a person of BBH' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toBe(
      'The Apollo ID was saved; the rest was not. The portal did not accept some values. They are marked in the form.',
    );
    expect(text(fieldOf(page(), 'QA lead')?.querySelector('.invalid-feedback'))).toBe(
      'is not a person of BBH',
    );
    expect(reloaded).toHaveBeenCalledWith(qualityApplication({ apolloId: 'APL-2002' }));
    expect(close).not.toHaveBeenCalled();

    await type('QA lead', 'Bea Lane');
    await submit();
    http.expectNone('/api/products/1/apollo-id');
    const again = http.expectOne({ method: 'PUT', url: '/api/qa/applications/1' });
    expect(again.request.body).toMatchObject({ qaLead: 'Bea Lane', version: 2 });
    again.flush(qualityApplication({ apolloId: 'APL-2002', qaLead: 'Bea Lane', version: 3 }));

    expect(close).toHaveBeenCalled();
  });

  it('says both when the Apollo ID was saved and someone else changed the rest', async () => {
    await open(qualityApplication());

    await type('Apollo ID', 'APL-2002');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' })
      .flush({ productId: 1, apolloId: 'APL-2002' });
    http
      .expectOne({ method: 'PUT', url: '/api/qa/applications/1' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    const theirs = qualityApplication({ apolloId: 'APL-2002', visible: false, version: 3 });
    http.expectOne({ method: 'GET', url: '/api/qa/applications/1' }).flush(theirs);
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toBe(
      'The Apollo ID was saved; the rest was not. Not saved: someone else changed CertScanner after you opened it. The form now shows their changes: make your change again, then save.',
    );
    expect(inputOf(page(), 'Apollo ID').value).toBe('APL-2002');
    expect(checkboxOf(page(), 'Visible in QM Metrics').checked).toBe(false);
    expect(reloaded).toHaveBeenLastCalledWith(theirs);

    await submit();
    http.expectNone('/api/products/1/apollo-id');
    const again = http.expectOne({ method: 'PUT', url: '/api/qa/applications/1' });
    expect(again.request.body).toMatchObject({ visible: false, version: 3 });
    again.flush(qualityApplication({ apolloId: 'APL-2002', visible: false, version: 4 }));

    expect(close).toHaveBeenCalled();
  });

  it('changes an application with the version it was read at and clears a target', async () => {
    await open(qualityApplication());

    expect(text(page().querySelector('h2'))).toBe('CertScanner in QM Metrics');
    expect(inputOf(page(), 'Code coverage (%)').value).toBe('85');
    expect(inputOf(page(), 'SonarQube project key').value).toBe('com.bbh:cert-scanner');

    checkboxOf(page(), 'Takes part in QM Metrics').click();
    await type('Code coverage (%)', '');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/qa/applications/1' });
    expect(request.request.body).toMatchObject({
      enabled: false,
      targets: { coveragePercent: null, passRatePercent: null, maxCriticalDefects: null },
      version: 2,
    });
    request.flush(qualityApplication({ enabled: false, version: 3 }));

    expect(close).toHaveBeenCalled();
  });

  it('checks the values before sending them', async () => {
    await open(qualityApplication());

    await type('Grafana dashboard', 'grafana dashboard');
    await type('Test pass rate (%)', '101');
    await submit();

    http.expectNone('/api/qa/applications/1');
    expect(text(fieldOf(page(), 'Grafana dashboard')?.querySelector('.invalid-feedback'))).toBe(
      'An http or https URL without spaces, double quotes, backslashes, $ or backticks',
    );
    expect(text(fieldOf(page(), 'Test pass rate (%)')?.querySelector('.invalid-feedback'))).toBe(
      'At most 100',
    );
  });

  it('marks the targets the portal did not accept and says when someone else changed it', async () => {
    await open(qualityApplication());

    await submit();
    http.expectOne('/api/qa/applications/1').flush(
      {
        errors: [
          { field: 'targets.maxCriticalDefects', message: 'must be between 0 and 999999' },
          { field: 'owner', message: 'is unknown' },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();

    expect(
      text(fieldOf(page(), 'Open critical defects (at most)')?.querySelector('.invalid-feedback')),
    ).toBe('must be between 0 and 999999');
    expect(text(page().querySelector('[role=alert]'))).toBe(
      'The portal did not accept some values. They are marked in the form. owner: is unknown',
    );

    await type('Open critical defects (at most)', '3');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/qa/applications/1' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    http
      .expectOne({ method: 'GET', url: '/api/qa/applications/1' })
      .flush(qualityApplication({ qaLead: 'Bea Lane', version: 3 }));
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toBe(
      'Not saved: someone else changed CertScanner after you opened it. The form now shows their changes: make your change again, then save.',
    );
    expect(inputOf(page(), 'QA lead').value).toBe('Bea Lane');
    expect(inputOf(page(), 'Open critical defects (at most)').value).toBe('');
    expect(reloaded).toHaveBeenCalledWith(qualityApplication({ qaLead: 'Bea Lane', version: 3 }));
    expect(close).not.toHaveBeenCalled();

    await type('Open critical defects (at most)', '3');
    await submit();
    const again = http.expectOne({ method: 'PUT', url: '/api/qa/applications/1' });
    expect(again.request.body).toMatchObject({
      qaLead: 'Bea Lane',
      targets: { maxCriticalDefects: 3 },
      version: 3,
    });
    again.flush(qualityApplication({ qaLead: 'Bea Lane', version: 4 }));

    expect(close).toHaveBeenCalled();
  });

  it('says when the changes of someone else could not be loaded either', async () => {
    await open(qualityApplication());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/qa/applications/1' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    http
      .expectOne({ method: 'GET', url: '/api/qa/applications/1' })
      .flush({ detail: 'down' }, { status: 503, statusText: 'Service Unavailable' });
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toMatch(
      /^Not saved: someone else changed CertScanner after you opened it\. Their changes could not be loaded: /,
    );
    expect(reloaded).not.toHaveBeenCalled();
    expect(close).not.toHaveBeenCalled();
  });
});
