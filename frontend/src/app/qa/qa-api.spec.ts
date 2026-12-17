import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  qualityApplication,
  qualityApplicationDashboard,
  qualityBusinessServiceDashboard,
  qualityDashboard,
  qualityDefaults,
  qualitySummary,
} from '../testing/fixtures';
import { QualityApi } from './qa-api';
import {
  QualityApplicationRequest,
  QualityBusinessService,
  QualityGrafanaRequest,
  QualityGrafanaSettings,
} from './qa-models';

describe('QualityApi', () => {
  let api: QualityApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(QualityApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function answered<T>(read: (done: (value: T) => void) => void, url: string, body: T): T {
    let answer: T | undefined;
    read((value) => (answer = value));
    const request = http.expectOne(url);
    expect(request.request.method).toBe('GET');
    request.flush(body as object);
    return answer as T;
  }

  it('reads the dashboard of all business services for a period, and for one line of business', () => {
    const dashboard = qualityDashboard();

    expect(
      answered(
        (done) => api.dashboard('30d').subscribe(done),
        '/api/qa/dashboard?range=30d',
        dashboard,
      ),
    ).toEqual(dashboard);
    expect(
      answered(
        (done) => api.dashboard('90d', 'Investor Services').subscribe(done),
        '/api/qa/dashboard?range=90d&lineOfBusiness=Investor%20Services',
        dashboard,
      ),
    ).toEqual(dashboard);
    answered((done) => api.dashboard('7d', null).subscribe(done), '/api/qa/dashboard?range=7d', {
      ...dashboard,
      range: '7d',
    });
  });

  it('reads the dashboard of one business service and of one application', () => {
    const service = qualityBusinessServiceDashboard();
    const application = qualityApplicationDashboard();

    expect(
      answered(
        (done) => api.businessService(3, '180d').subscribe(done),
        '/api/qa/dashboard/business-services/3?range=180d',
        service,
      ),
    ).toEqual(service);
    expect(
      answered(
        (done) => api.applicationDashboard(1, '365d').subscribe(done),
        '/api/qa/dashboard/applications/1?range=365d',
        application,
      ),
    ).toEqual(application);
  });

  it('reads the summary of the landing page for the scope of the bar', () => {
    const summary = qualitySummary();

    answered((done) => api.summary().subscribe(done), '/api/qa/summary', summary);
    answered(
      (done) => api.summary({ departmentId: 5, productId: null }).subscribe(done),
      '/api/qa/summary?departmentId=5',
      summary,
    );
    expect(
      answered(
        (done) => api.summary({ departmentId: 3, productId: 1 }).subscribe(done),
        '/api/qa/summary?departmentId=3&productId=1',
        summary,
      ),
    ).toEqual(summary);
  });

  it('reads and changes the BBH targets and the applications', () => {
    const defaults = qualityDefaults();
    const application = qualityApplication();
    const request: QualityApplicationRequest = {
      enabled: true,
      visible: false,
      qaLead: 'Ann Lee',
      sonarProjectKey: null,
      defectProjectKey: null,
      dashboardUrl: null,
      targets: { coveragePercent: 85, passRatePercent: null, maxCriticalDefects: null },
      version: 4,
    };

    answered((done) => api.defaults().subscribe(done), '/api/qa/defaults', defaults);
    answered((done) => api.applications().subscribe(done), '/api/qa/applications', [application]);
    answered((done) => api.application(1).subscribe(done), '/api/qa/applications/1', application);

    api.changeDefaults({ targets: defaults.targets, version: defaults.version }).subscribe();
    const changedDefaults = http.expectOne('/api/qa/defaults');
    expect(changedDefaults.request.method).toBe('PUT');
    expect(changedDefaults.request.body).toEqual({
      targets: defaults.targets,
      version: defaults.version,
    });
    changedDefaults.flush(defaults);

    api.change(1, request).subscribe();
    const changed = http.expectOne('/api/qa/applications/1');
    expect(changed.request.method).toBe('PUT');
    expect(changed.request.body).toEqual(request);
    changed.flush(application);
  });

  it('reads and changes the line of business of a business service', () => {
    const service: QualityBusinessService = {
      departmentId: 3,
      name: 'Corporate Technology',
      lineOfBusiness: 'Technology',
      applicationCount: 2,
      version: 1,
    };

    answered((done) => api.businessServices().subscribe(done), '/api/qa/business-services', [
      service,
    ]);

    let saved: QualityBusinessService | undefined;
    api
      .changeBusinessService(3, { lineOfBusiness: 'Operations', version: 1 })
      .subscribe((value) => (saved = value));
    const changed = http.expectOne('/api/qa/business-services/3');
    expect(changed.request.method).toBe('PUT');
    expect(changed.request.body).toEqual({ lineOfBusiness: 'Operations', version: 1 });
    changed.flush({ ...service, lineOfBusiness: 'Operations', version: 2 });
    expect(saved?.lineOfBusiness).toBe('Operations');
  });

  it('reads and changes the Grafana panels', () => {
    const settings: QualityGrafanaSettings = {
      dashboardUrl: 'https://grafana.example.org/d/quality/quality',
      variable: null,
      panels: [
        {
          chart: 'OPEN_DEFECTS',
          category: 'QUALITY_ISSUES',
          title: 'Open defects',
          panelId: 12,
          dashboardUrl: null,
        },
      ],
      version: 2,
    };
    const request: QualityGrafanaRequest = {
      dashboardUrl: settings.dashboardUrl,
      variable: 'apollo_id',
      panels: [{ chart: 'OPEN_DEFECTS', panelId: null, dashboardUrl: null }],
      version: 2,
    };

    expect(answered((done) => api.grafana().subscribe(done), '/api/qa/grafana', settings)).toEqual(
      settings,
    );

    api.changeGrafana(request).subscribe();
    const changed = http.expectOne('/api/qa/grafana');
    expect(changed.request.method).toBe('PUT');
    expect(changed.request.body).toEqual(request);
    changed.flush(settings);
  });

  it('maps the Apollo ID of an application in the catalog, and removes it', () => {
    let saved: unknown;
    api.changeApolloId(2, 'APL-2002').subscribe((value) => (saved = value));
    const mapped = http.expectOne('/api/products/2/apollo-id');
    expect(mapped.request.method).toBe('PUT');
    expect(mapped.request.body).toEqual({ apolloId: 'APL-2002' });
    mapped.flush({ productId: 2, apolloId: 'APL-2002' });
    expect(saved).toEqual({ productId: 2, apolloId: 'APL-2002' });

    api.changeApolloId(2, null).subscribe();
    const removed = http.expectOne('/api/products/2/apollo-id');
    expect(removed.request.body).toEqual({ apolloId: null });
    removed.flush({ productId: 2, apolloId: null });
  });
});
