import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import {
  CONTEXT_APPLICATION_KEY,
  CONTEXT_DEPARTMENT_KEY,
  OneViewContext,
} from '@common/context/oneview-context';
import { buttonOf, choose, optionsOf, selectOf, text, unexplained } from '@common/testing/dom';
import { chartOptions } from '@common/testing/highcharts';
import {
  noQualityData,
  notInQuality,
  qualityApplication,
  qualityApplicationDashboard,
  qualityPanels,
} from '../testing/fixtures';
import { QaApplication } from './qa-application';
import { QualityApplication, QualityApplicationDashboard } from './qa-models';

describe('QaApplication', () => {
  let fixture: ComponentFixture<QaApplication>;
  let http: HttpTestingController;
  let context: OneViewContext;

  const URL = '/api/qa/dashboard/applications/1?range=30d';
  const EMBED =
    'https://grafana.example.org/d-solo/quality/quality?panelId=4&var-apollo_id=APL-1001';
  const DASHBOARD = 'https://grafana.example.org/d/quality/quality';

  const ledger = qualityApplication({ productId: 3, code: 'LEDG', name: 'Ledger' });
  const hidden = qualityApplication({ productId: 6, name: 'Archive', visible: false });
  const takenOut = qualityApplication({ productId: 7, name: 'Billing', enabled: false });
  const elsewhere = notInQuality({ enabled: true, setUp: true });
  const everyone = () => [ledger, qualityApplication(), hidden, takenOut, elsewhere];

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    context = TestBed.inject(OneViewContext);
    context.choose(3, 1);
    fixture = TestBed.createComponent(QaApplication);
    fixture.componentRef.setInput('productId', 1);
    fixture.componentRef.setInput('range', '30d');
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const kpis = () => [...page().querySelectorAll('ov-kpi-cards .stat')].map(text);
  const categories = () => [...page().querySelectorAll<HTMLElement>('.category')];
  const panels = (root: ParentNode = page()) => [
    ...root.querySelectorAll<HTMLElement>('ov-grafana-panel'),
  ];
  const panel = (title: string) =>
    panels().find((candidate) => text(candidate.querySelector('.panel-title')) === title)!;
  const facts = () =>
    [...page().querySelectorAll('.level-header .pairs div')].map(
      (fact) => `${text(fact.querySelector('dt'))}: ${text(fact.querySelector('dd'))}`,
    );

  async function load(
    dashboard: QualityApplicationDashboard = qualityApplicationDashboard(),
    applications: QualityApplication[] = everyone(),
    url = URL,
  ) {
    fixture.detectChanges();
    http.expectOne(url).flush(dashboard);
    http.expectOne('/api/qa/applications').flush(applications);
    await fixture.whenStable();
  }

  it('heads the page with the application, its Apollo ID, its business service and its LOB', async () => {
    await load();

    expect(text(page().querySelector('.level-header h2'))).toBe('CertScanner CERT');
    expect(text(page().querySelector('.level-header .chip'))).toBe('On target');
    expect(facts()).toEqual([
      'Apollo ID: APL-1001',
      'Business service: Corporate Technology',
      'LOB: Technology',
      'QA lead: Ann Lee',
    ]);
    expect(text(page().querySelector('.level-header .targets'))).toBe(
      'Quality targets: a pass rate of at least 95%, an automation coverage of at least 80% and at most 0 open critical defects. The thresholds of the quality status are provisional.',
    );
  });

  it('says what is missing in the header instead of leaving it empty', async () => {
    const dashboard = qualityApplicationDashboard();
    await load({
      ...dashboard,
      application: {
        ...dashboard.application,
        apolloId: null,
        departmentId: null,
        departmentName: null,
        lineOfBusiness: null,
        qaLead: null,
      },
    });

    expect(facts()).toEqual([
      'Apollo ID: Not mapped',
      'Business service: Not in a business service',
      'LOB: Not assigned',
      'QA lead: Not named yet',
    ]);
  });

  it('sums up the application in six key figures', async () => {
    await load();

    expect(page().querySelector('ov-kpi-cards [role=group]')?.getAttribute('aria-label')).toBe(
      'Quality of CertScanner',
    );
    expect(kpis()).toEqual([
      '1,200 Total test cases 80% automated',
      '8,200 Test executions 6,560 automated · 1,640 manual',
      '8,036 Passed tests pass rate 98%',
      '164 Failed tests',
      '12 Open defects 0 critical',
      '1,093 h Manual hours saved by test automation',
    ]);
    expect(
      [...page().querySelectorAll('ov-kpi-cards .stat')].map((stat) => stat.className),
    ).toEqual([
      'stat info',
      'stat info',
      'stat success',
      'stat danger',
      'stat info',
      'stat success',
    ]);
  });

  it('shows the fourteen charts in the four categories of the specification', async () => {
    await load();

    expect(categories().map((category) => text(category.querySelector('h2')))).toEqual([
      'Test execution',
      'Automated testing',
      'Manual testing',
      'Quality issues',
    ]);
    expect(
      categories().map((category) =>
        panels(category).map((shown) => text(shown.querySelector('.panel-title'))),
      ),
    ).toEqual([
      ['Test execution trends', 'Passed vs failed tests', 'Test execution history'],
      ['Automated test executions', 'Automation coverage', 'Automation trends'],
      [
        'Manual test executions',
        'Manual test cases',
        'Manual testing trends',
        'Manual hours saved',
      ],
      ['Open defects', 'Defect severity distribution', 'Defect trends', 'Code quality'],
    ]);
    expect(categories().map((category) => text(category.querySelector('.muted')))).toEqual([
      '0 of 3 charts from Grafana',
      '0 of 3 charts from Grafana',
      '0 of 4 charts from Grafana',
      '0 of 4 charts from Grafana',
    ]);
  });

  it('labels every chart without a Grafana panel as a placeholder drawn from sample figures', async () => {
    await load();

    expect(page().querySelectorAll('iframe')).toHaveLength(0);
    expect(panels().map((shown) => text(shown.querySelector('.placeholder-label')))).toEqual(
      panels().map(() => 'Placeholder: no Grafana panel is configured for this chart'),
    );
    expect(panels().every((shown) => shown.querySelector('.placeholder-hint a'))).toBe(true);
    expect(
      chartOptions(panel('Defect severity distribution').querySelector('ov-chart')).series[0].data,
    ).toEqual([
      { y: 0, className: 'critical' },
      { y: 2, className: 'high' },
      { y: 6, className: 'medium' },
      { y: 4, className: 'low' },
    ]);
    expect(text(panel('Manual hours saved').querySelector('.placeholder-figure strong'))).toBe(
      '1,093 h',
    );
    expect(text(panel('Code quality').querySelector('.placeholder-none'))).toContain(
      'The sample source has no figures for this chart.',
    );
    expect(text(page().querySelector('ov-sample-data'))).toContain(
      'The key figures and the placeholder charts come from a sample source',
    );
  });

  it('frames the Grafana panel of a chart that has one, with a link to the dashboard', async () => {
    await load(
      qualityApplicationDashboard({
        panels: qualityPanels({
          OPEN_DEFECTS: { embedUrl: EMBED, dashboardUrl: DASHBOARD },
          CODE_QUALITY: { dashboardUrl: DASHBOARD },
        }),
      }),
    );
    const framed = panel('Open defects');

    expect(framed.querySelector('iframe')?.getAttribute('src')).toBe(EMBED);
    expect(framed.querySelector('iframe')?.getAttribute('title')).toBe('Open defects in Grafana');
    expect(framed.querySelector('ov-qa-placeholder')).toBeNull();
    expect(framed.querySelector('a.open')?.getAttribute('href')).toBe(DASHBOARD);
    expect(page().querySelectorAll('iframe')).toHaveLength(1);
    expect(panel('Code quality').querySelector('ov-qa-placeholder')).not.toBeNull();
    expect(panel('Code quality').querySelector('a.open')?.getAttribute('href')).toBe(DASHBOARD);
    expect(categories().map((category) => text(category.querySelector('.muted')))).toEqual([
      '0 of 3 charts from Grafana',
      '0 of 3 charts from Grafana',
      '0 of 4 charts from Grafana',
      '1 of 4 charts from Grafana',
    ]);
  });

  it('offers the applications of the same business service that take part, and opens one', async () => {
    await load();
    const application = selectOf(page(), 'Application');

    expect(optionsOf(application)).toEqual(['CertScanner', 'Ledger']);
    expect(text(application.selectedOptions[0])).toBe('CertScanner');
    expect(unexplained(page())).toEqual([]);

    choose(application, 'Ledger');

    expect(context.scope()).toEqual({ departmentId: 3, productId: 3 });
  });

  it('follows the application of the bar and does not show the figures of the one before', async () => {
    await load();

    fixture.componentRef.setInput('productId', 3);
    fixture.detectChanges();
    const request = http.expectOne('/api/qa/dashboard/applications/3?range=30d');

    expect(page().querySelector('.level-header')).toBeNull();
    expect(kpis()).toEqual([]);
    expect(text(selectOf(page(), 'Application').selectedOptions[0])).toBe('Ledger');

    const dashboard = qualityApplicationDashboard();
    request.flush({
      ...dashboard,
      application: { ...dashboard.application, productId: 3, name: 'Ledger', code: 'LEDG' },
    });
    await fixture.whenStable();

    expect(text(page().querySelector('.level-header h2'))).toBe('Ledger LEDG');
  });

  it('keeps the page in place while the figures of another period come', async () => {
    await load();

    fixture.componentRef.setInput('range', '365d');
    fixture.detectChanges();
    const request = http.expectOne('/api/qa/dashboard/applications/1?range=365d');
    expect(kpis()).toHaveLength(6);
    expect(panels()).toHaveLength(14);
    request.flush(qualityApplicationDashboard({ range: '365d' }));
    await fixture.whenStable();

    expect(text(panel('Manual hours saved').querySelector('.placeholder-figure span'))).toBe(
      'of manual testing saved by automation in the last 365 days',
    );
  });

  it('has its own empty state for an application that does not take part', async () => {
    const dashboard = qualityApplicationDashboard();
    await load({
      ...dashboard,
      application: { ...dashboard.application, enabled: false },
      totals: noQualityData(),
    });

    expect(text(page().querySelector('.not-taking-part h3'))).toBe(
      'CertScanner does not take part in QM Metrics',
    );
    expect(page().querySelector('.not-taking-part a')?.getAttribute('href')).toBe('/admin/qa');
    expect(text(page().querySelector('.level-header .chip'))).toBe('Does not take part');
    expect(facts()[0]).toBe('Apollo ID: APL-1001');
    expect(page().querySelector('.targets')).toBeNull();
    expect(page().querySelector('ov-kpi-cards')).toBeNull();
    expect(panels()).toEqual([]);
    expect(page().querySelector('ov-sample-data')).toBeNull();
  });

  it('says that an application is not in QM Metrics when it is unknown or hidden', async () => {
    fixture.detectChanges();
    http.expectOne(URL).flush(null, { status: 404, statusText: 'Not Found' });
    http.expectOne('/api/qa/applications').flush(everyone());
    await fixture.whenStable();

    expect(text(page().querySelector('.not-found h3'))).toBe(
      'the chosen application is not in QM Metrics',
    );
    expect(text(page().querySelector('.not-found p'))).toContain('unknown or hidden');
    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(panels()).toEqual([]);
  });

  it('says why the figures could not be read and reads them again', async () => {
    fixture.detectChanges();
    http.expectOne(URL).flush(null, { status: 502, statusText: 'Bad Gateway' });
    http.expectOne('/api/qa/applications').flush(everyone());
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error'))).toContain(
      'The application could not be loaded.',
    );

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    http.expectOne(URL).flush(qualityApplicationDashboard());
    await fixture.whenStable();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(kpis()).toHaveLength(6);
  });

  it('still shows the application when the list of the others cannot be read', async () => {
    fixture.detectChanges();
    http.expectOne(URL).flush(qualityApplicationDashboard());
    http.expectOne('/api/qa/applications').flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(optionsOf(selectOf(page(), 'Application'))).toEqual(['CertScanner']);
    expect(text(page().querySelector('ov-hint'))).toBe(
      'The other applications could not be loaded.',
    );
    expect(kpis()).toHaveLength(6);

    buttonOf(page(), 'Refresh').click();
    fixture.detectChanges();
    http.expectOne(URL).flush(qualityApplicationDashboard());
    http.expectOne('/api/qa/applications').flush(everyone());
    await fixture.whenStable();

    expect(optionsOf(selectOf(page(), 'Application'))).toEqual(['CertScanner', 'Ledger']);
    expect(page().querySelector('ov-hint')).toBeNull();
  });
});
