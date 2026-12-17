import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import {
  CONTEXT_APPLICATION_KEY,
  CONTEXT_DEPARTMENT_KEY,
  OneViewContext,
} from '@common/context/oneview-context';
import {
  buttonOf,
  gridCell,
  gridColumn,
  gridHeaders,
  gridRows,
  settleGrid,
  text,
} from '@common/testing/dom';
import { chartOptions } from '@common/testing/highcharts';
import {
  noQualityData,
  qualityApplicationRow,
  qualityBusinessServiceDashboard,
  qualityTotals,
} from '../testing/fixtures';
import { QaBusinessService, resultsText } from './qa-business-service';
import { QualityBusinessServiceDashboard } from './qa-models';

describe('QaBusinessService', () => {
  let fixture: ComponentFixture<QaBusinessService>;
  let http: HttpTestingController;
  let context: OneViewContext;

  const URL = '/api/qa/dashboard/business-services/3?range=30d';

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    context = TestBed.inject(OneViewContext);
    context.choose(3);
    fixture = TestBed.createComponent(QaBusinessService);
    fixture.componentRef.setInput('departmentId', 3);
    fixture.componentRef.setInput('range', '30d');
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const kpis = () => [...page().querySelectorAll('ov-kpi-cards .stat')].map(text);

  async function load(
    dashboard: QualityBusinessServiceDashboard = qualityBusinessServiceDashboard(),
    url = URL,
  ) {
    fixture.detectChanges();
    http.expectOne(url).flush(dashboard);
    await fixture.whenStable();
  }

  it('heads the page with the business service, its quality status and its line of business', async () => {
    await load();

    expect(text(page().querySelector('.level-header h2'))).toBe('Corporate Technology');
    expect(text(page().querySelector('.level-header .chip'))).toBe('Needs attention');
    expect(text(page().querySelector('.level-header dt'))).toBe('LOB');
    expect(text(page().querySelector('.level-header dd'))).toBe('Technology');
    expect(text(page().querySelector('ov-sample-data'))).toContain('Sample data.');
  });

  it('says when the business service has no line of business yet', async () => {
    const dashboard = qualityBusinessServiceDashboard();
    await load({
      ...dashboard,
      businessService: { ...dashboard.businessService, lineOfBusiness: null },
    });

    expect(text(page().querySelector('.level-header dd'))).toBe('Not assigned');
  });

  it('sums up the business service in six key figures', async () => {
    await load();

    expect(page().querySelector('ov-kpi-cards [role=group]')?.getAttribute('aria-label')).toBe(
      'Quality of Corporate Technology',
    );
    expect(kpis()).toEqual([
      '2 Applications',
      '12,480 Test executions pass rate 96%',
      '9,360 Automated tests automation coverage 72.5%',
      '3,120 Manual tests',
      '37 Open defects 2 critical',
      '1,560 h Manual hours saved by test automation',
    ]);
  });

  it('draws the four charts of the specification, three of them by application', async () => {
    await load();

    expect([...page().querySelectorAll('.charts h2')].map(text)).toEqual([
      'Testing activity over time',
      'Automation vs manual testing',
      'Defects by application',
      'Test results overview',
    ]);
    const charts = [...page().querySelectorAll('.charts ov-chart')].map(chartOptions);
    expect(charts.map((options) => options.chart.type)).toEqual(['column', 'bar', 'bar', 'bar']);
    expect(charts[1].xAxis.categories).toEqual(['CertScanner', 'Ledger']);
    expect(charts[2].series.map((series: { name: string }) => series.name)).toEqual([
      'Critical',
      'Other open defects',
    ]);
  });

  it('lists the applications with their Apollo ID, their tests and their quality status', async () => {
    await load();

    expect(text(page().querySelector('.table h2'))).toBe('Applications');
    expect(text(page().querySelector('.table .card-header .muted'))).toBe(
      '2 applications · the last 30 days',
    );
    expect(text(page().querySelector('.table .section-help'))).toContain(
      'its thresholds are provisional',
    );
    expect(gridHeaders(page())).toEqual([
      'Application',
      'Apollo ID',
      'Automated tests',
      'Manual tests',
      'Test results',
      'Open defects',
      'Quality status',
    ]);
    expect(gridColumn(page(), 'name')).toEqual(['CertScanner CERT', 'Ledger LEDG']);
    expect(gridColumn(page(), 'apolloId')).toEqual(['APL-1001', 'Not mapped']);
    expect(gridColumn(page(), 'automated')).toEqual(['6,560', '2,800']);
    expect(gridColumn(page(), 'manual')).toEqual(['1,640', '1,480']);
    expect(gridColumn(page(), 'results')).toEqual([
      '8,036 passed · 164 failed (98%)',
      '3,944 passed · 336 failed (92.1%)',
    ]);
    expect(gridColumn(page(), 'openDefects')).toEqual(['12', '25']);
    expect(gridColumn(page(), 'status')).toEqual(['On target', 'Needs attention']);
    expect(
      gridRows(page()).map((row) => gridCell(row, 'status').querySelector('.chip')?.className),
    ).toEqual(['chip status success', 'chip status warning']);
  });

  it('gives the application column room for a long name and keeps the code on one line', async () => {
    await load();

    const header = page().querySelector<HTMLElement>('.ag-header-cell[col-id="name"]');
    expect(parseFloat(header?.style.width ?? '0')).toBeGreaterThanOrEqual(250);
    const code = gridRows(page())[0].querySelector('.code');
    expect(code ? getComputedStyle(code).whiteSpace : null).toBe('nowrap');
  });

  it('writes the test results of an application without executions as such', () => {
    expect(resultsText(noQualityData())).toBe('No executions');
    expect(resultsText(qualityTotals())).toBe('11,980 passed · 500 failed (96%)');
  });

  it('opens an application from its name and from its row', async () => {
    await load();
    const [cert, ledger] = gridRows(page());

    buttonOf(ledger, 'Open the dashboard of Ledger').click();
    expect(context.scope()).toEqual({ departmentId: 3, productId: 3 });

    gridCell(cert, 'openDefects').click();
    await settleGrid();
    expect(context.scope()).toEqual({ departmentId: 3, productId: 1 });
  });

  it('has its own empty state for a business service without applications', async () => {
    await load(
      qualityBusinessServiceDashboard({
        applications: [],
        totals: noQualityData({ applications: 0 }),
      }),
    );

    expect(text(page().querySelector('.no-applications h3'))).toBe(
      'No applications of Corporate Technology take part in QM Metrics yet',
    );
    expect(page().querySelector('.no-applications a')?.getAttribute('href')).toBe('/admin/qa');
    expect(text(page().querySelector('.level-header h2'))).toBe('Corporate Technology');
    expect(page().querySelector('ov-kpi-cards')).toBeNull();
    expect(page().querySelector('.charts')).toBeNull();
    expect(page().querySelector('ov-grid')).toBeNull();
  });

  it('says that a business service is not in QM Metrics when the server does not know it', async () => {
    fixture.detectChanges();
    http.expectOne(URL).flush(null, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(text(page().querySelector('.not-found h3'))).toBe(
      'the chosen business service is not in QM Metrics',
    );
    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(page().querySelector('ov-kpi-cards')).toBeNull();
  });

  it('says why the figures could not be read and reads them again', async () => {
    fixture.detectChanges();
    http.expectOne(URL).flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error'))).toContain(
      'The business service could not be loaded.',
    );
    expect(page().querySelector('.not-found')).toBeNull();

    buttonOf(page(), 'Try again').click();
    await load();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(kpis()).toHaveLength(6);
  });

  it('keeps the page in place for another period, but not for another business service', async () => {
    await load();

    fixture.componentRef.setInput('range', '90d');
    fixture.detectChanges();
    const period = http.expectOne('/api/qa/dashboard/business-services/3?range=90d');
    expect(kpis()).toHaveLength(6);
    expect(page().querySelector('ov-loading')).not.toBeNull();
    period.flush(qualityBusinessServiceDashboard({ range: '90d' }));
    await fixture.whenStable();
    expect(text(page().querySelector('.table .card-header .muted'))).toBe(
      '2 applications · the last 90 days',
    );

    fixture.componentRef.setInput('departmentId', 5);
    fixture.detectChanges();
    const other = http.expectOne('/api/qa/dashboard/business-services/5?range=90d');
    expect(page().querySelector('.level-header')).toBeNull();
    expect(kpis()).toEqual([]);
    other.flush(
      qualityBusinessServiceDashboard({
        range: '90d',
        businessService: {
          departmentId: 5,
          name: 'Fund Services',
          lineOfBusiness: 'Investor Services',
        },
        applications: [qualityApplicationRow({ productId: 2, name: 'PayHub', code: 'PAY' })],
      }),
    );
    await fixture.whenStable();

    expect(text(page().querySelector('.level-header h2'))).toBe('Fund Services');
    expect(gridColumn(page(), 'name')).toEqual(['PayHub PAY']);
  });

  it('reads the figures again on Refresh', async () => {
    await load();

    buttonOf(page(), 'Refresh').click();
    fixture.detectChanges();
    http
      .expectOne(URL)
      .flush(qualityBusinessServiceDashboard({ totals: qualityTotals({ openDefects: 40 }) }));
    await fixture.whenStable();

    expect(kpis()[4]).toBe('40 Open defects 2 critical');
  });
});
