import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { buttonOf, inputOf, selectOf, text, unexplained } from '@common/testing/dom';
import { Pipeline } from '../core/models';
import { createdJenkinsJob, pipeline } from '../testing/fixtures';
import { JenkinsJobCreator } from './jenkins-job-creator';
import { JenkinsJob } from './self-service-model';

describe('JenkinsJobCreator', () => {
  const GUI = 'https://bitbucket.bbh.com/projects/CERT/repos/gui';
  const API = 'https://bitbucket.bbh.com/projects/CERT/repos/api';
  let fixture: ComponentFixture<JenkinsJobCreator>;
  let http: HttpTestingController;

  const job = (names: string, repository: string, run: Pipeline | null): JenkinsJob => ({
    names,
    starts: [{ serviceName: names, repository, pipeline: run }],
  });
  const TWO_JOBS = [
    job('gui', GUI, pipeline()),
    job(
      'api',
      API,
      pipeline({ id: 101, serviceName: 'api', jenkinsJob: 'DevSecOps/CERT/api-full' }),
    ),
  ];

  async function render(inputs: Record<string, unknown> = {}) {
    TestBed.configureTestingModule({
      imports: [JenkinsJobCreator],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(JenkinsJobCreator);
    const all = {
      jobs: TWO_JOBS,
      pipeline: 'FULL',
      ready: true,
      jenkinsUrl: 'https://jenkins.bbh.com',
      credentialsId: 'bb-reader',
      ...inputs,
    };
    Object.entries(all).forEach(([name, value]) => fixture.componentRef.setInput(name, value));
    await fixture.whenStable();
  }

  afterEach(() => http.verify());

  const page = () => fixture.nativeElement as HTMLElement;
  const tiles = () => [...page().querySelectorAll<HTMLButtonElement>('ov-choice-tiles .tile')];
  const chosen = () =>
    tiles()
      .filter((tile) => tile.getAttribute('aria-checked') === 'true')
      .map((tile) => text(tile.querySelector('.tile-label')));
  /** Every job with its name and path, then how far its creation is. */
  const jobs = () =>
    [...page().querySelectorAll('.jobs li')].map((job) => [...job.children].map(text).join(' | '));

  async function type(label: string, value: string) {
    const input = inputOf(page(), label);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function create(label = 'Create the Jenkins jobs') {
    buttonOf(page(), label).click();
    await fixture.whenStable();
  }

  it.each([false, null])(
    'does not offer to create the jobs while the Jenkins automation is %s, and says where it is set up',
    async (ready) => {
      await render({ ready });

      expect(tiles().map((tile) => tile.disabled)).toEqual([true, false]);
      expect(text(tiles()[0])).toContain('Not set up in Admin');
      expect(chosen()).toEqual(['I ask my Jenkins administrator']);
      expect(text(page().querySelector('[data-testid=jobs-not-automated]'))).toBe(
        'OneView cannot create Jenkins jobs yet: an administrator sets its generic user under Admin, Jenkins automation.',
      );
      expect(page().querySelector('[data-testid=jobs-not-automated] a')?.getAttribute('href')).toBe(
        '/admin/jenkins',
      );
      expect(page().querySelector('form')).toBeNull();
      expect([...page().querySelectorAll('.job-names li')].map(text)).toEqual([
        'gui: DevSecOps/CERT/gui-full',
        'api: DevSecOps/CERT/api-full',
      ]);
      expect(text(page())).toContain(
        "Ask for a Pipeline job per service that reads the Jenkinsfile from the service's repository (Pipeline script from SCM), with these names:",
      );
    },
  );

  it('names the shared jobs to ask for, with the reason of a GoldenFix pipeline', async () => {
    await render({ ready: false, shared: true, pipeline: 'NEXUS_IQ' });

    expect(text(page())).toContain(
      'Ask for one Pipeline job for each Jenkinsfile above, not one per service, that reads the Jenkinsfile from its repository (Pipeline script from SCM): one GoldenFix pull request then covers all the services of the job. Use these names:',
    );
  });

  it('offers to create the jobs once the Jenkins automation is set up, with what Admin and the template say', async () => {
    await render();

    expect(tiles().map((tile) => tile.disabled)).toEqual([false, false]);
    expect(chosen()).toEqual(['OneView creates the Jenkins jobs']);
    expect(page().querySelector('[data-testid=jobs-not-automated]')).toBeNull();
    expect(inputOf(page(), 'Jenkins address').value).toBe('https://jenkins.bbh.com');
    expect(inputOf(page(), 'Jenkins credential for the repositories').value).toBe('bb-reader');
    expect(selectOf(page(), 'Kind of job').value).toContain('PIPELINE');
    expect(jobs()).toEqual([
      'gui : DevSecOps/CERT/gui-full | Not created yet',
      'api : DevSecOps/CERT/api-full | Not created yet',
    ]);
    expect(unexplained(page())).toEqual([]);
  });

  it('lets the user ask the Jenkins administrator although OneView could create the jobs', async () => {
    await render();

    tiles()[1].click();
    await fixture.whenStable();

    expect(chosen()).toEqual(['I ask my Jenkins administrator']);
    expect(page().querySelector('form')).toBeNull();
    expect(page().querySelectorAll('.job-names li').length).toBe(2);
  });

  it('creates one job after another in the folders of its name and shows where each one is', async () => {
    await render();
    await type('Branch', ' release ');
    await type('Jenkinsfile', 'ci/Jenkinsfile');
    await create();

    const first = http.expectOne({ method: 'POST', url: '/api/pipelines/100/jenkins-job' });
    expect(first.request.body).toEqual({
      jenkinsUrl: 'https://jenkins.bbh.com',
      folder: 'DevSecOps/CERT',
      name: 'gui-full',
      kind: 'PIPELINE',
      repositoryUrl: GUI,
      branch: 'release',
      scriptPath: 'ci/Jenkinsfile',
      credentialsId: 'bb-reader',
    });
    http.expectNone('/api/pipelines/101/jenkins-job');
    expect(jobs()[0]).toContain('Creating…');
    expect(buttonOf(page(), 'Create the Jenkins jobs').disabled).toBe(true);

    first.flush(
      createdJenkinsJob({
        jobUrl: 'https://jenkins.bbh.com/job/DevSecOps/job/CERT/job/gui-full/',
        trigger: 'Jenkins polls branch release.',
      }),
    );
    const second = http.expectOne({ method: 'POST', url: '/api/pipelines/101/jenkins-job' });
    expect(second.request.body).toEqual(
      expect.objectContaining({ folder: 'DevSecOps/CERT', name: 'api-full', repositoryUrl: API }),
    );
    second.flush(createdJenkinsJob({ pipelineIds: [101] }));
    await fixture.whenStable();

    expect(jobs()[0]).toBe(
      'gui : DevSecOps/CERT/gui-full | Createdhttps://jenkins.bbh.com/job/DevSecOps/job/CERT/job/gui-full/ Jenkins polls branch release. It reads ci/Jenkinsfile.',
    );
    expect(page().querySelector('[data-testid="job-gui"] a')?.getAttribute('href')).toBe(
      'https://jenkins.bbh.com/job/DevSecOps/job/CERT/job/gui-full/',
    );
    expect(jobs()[1]).toContain('Created');
    expect(page().querySelector('.btn-primary')).toBeNull();
  });

  it('sends no branch for a Multibranch Pipeline job and none of the settings left empty', async () => {
    await render({ jobs: [TWO_JOBS[0]], credentialsId: null });
    const kind = selectOf(page(), 'Kind of job');
    kind.selectedIndex = 1;
    kind.dispatchEvent(new Event('change'));
    await fixture.whenStable();

    expect(page().querySelector('input[formcontrolname=branch]')).toBeNull();
    await create();

    const request = http.expectOne('/api/pipelines/100/jenkins-job');
    expect(request.request.body).toEqual(
      expect.objectContaining({
        kind: 'MULTIBRANCH',
        branch: null,
        scriptPath: null,
        credentialsId: null,
      }),
    );
    request.flush(createdJenkinsJob({ kind: 'MULTIBRANCH' }));
  });

  it('keeps going after a job Jenkins refuses, says why and tries only that job again', async () => {
    await render();
    await create();
    http
      .expectOne('/api/pipelines/100/jenkins-job')
      .flush(
        { detail: 'Jenkins already has the job. OneView never changes an existing job.' },
        { status: 409, statusText: 'Conflict' },
      );
    http.expectOne('/api/pipelines/101/jenkins-job').flush(createdJenkinsJob());
    await fixture.whenStable();

    expect(jobs()[0]).toBe(
      'gui : DevSecOps/CERT/gui-full | Jenkins already has the job. OneView never changes an existing job.',
    );
    expect(page().querySelector('[data-testid="job-gui"] [role=alert]')).not.toBeNull();
    expect(jobs()[1]).toContain('Created');

    await create('Try the remaining jobs again');
    http.expectOne('/api/pipelines/100/jenkins-job').flush(createdJenkinsJob());
    await fixture.whenStable();

    expect(jobs()[0]).toContain('Created');
    expect(page().querySelector('.btn-primary')).toBeNull();
  });

  it('creates nothing without the address of Jenkins', async () => {
    await render({ jenkinsUrl: null });
    await create();

    expect(text(page())).toContain('Required');

    await type('Jenkins address', 'jenkins');
    await create();

    expect(text(page())).toContain('Give the http or https address of Jenkins');
  });

  it('leaves the jobs it cannot create to the user and says why', async () => {
    await render({
      jobs: [
        job('gui', '', pipeline()),
        job('api', API, pipeline({ id: 101, activeKey: null })),
        job('tool', API, null),
      ],
    });

    expect(jobs()).toEqual([
      'gui : DevSecOps/CERT/gui-full | Its service has no Bitbucket repository: add one in the Services step. Create this job in Jenkins yourself.',
      'api : DevSecOps/CERT/gui-full | Its key is invalidated: issue a new key first. Create this job in Jenkins yourself.',
      'tool | Its pipeline is not listed yet. Create this job in Jenkins yourself.',
    ]);
    expect(page().querySelector('.btn-primary')).toBeNull();
  });
});
