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
  choose,
  gridCell,
  gridColumn,
  gridHeaders,
  gridRows,
  optionsOf,
  selectOf,
  settleGrid,
  text,
  unexplained,
} from '@common/testing/dom';
import { chartOptions } from '@common/testing/highcharts';
import { qualityBusinessServiceRow, qualityDashboard, qualityTotals } from '../testing/fixtures';
import { QaAll } from './qa-all';
import { QualityDashboard, QualitySource } from './qa-models';

describe('QaAll', () => {
  let fixture: ComponentFixture<QaAll>;
  let http: HttpTestingController;
  let context: OneViewContext;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    context = TestBed.inject(OneViewContext);
    fixture = TestBed.createComponent(QaAll);
    fixture.componentRef.setInput('range', '30d');
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const arrived = () => new Promise<void>((resolve) => setTimeout(resolve));
  const kpis = () => [...page().querySelectorAll('ov-kpi-cards .stat')].map(text);
  const chartTitles = () => [...page().querySelectorAll('.charts h2')].map(text);
  const technology = () =>
    qualityDashboard({
      businessServices: [qualityBusinessServiceRow()],
      totals: qualityTotals(),
    });

  async function load(
    dashboard: QualityDashboard = qualityDashboard(),
    url = '/api/qa/dashboard?range=30d',
  ) {
    fixture.detectChanges();
    http.expectOne(url).flush(dashboard);
    await fixture.whenStable();
  }

  it('sums up the quality of all business services in five key figures', async () => {
    await load();

    expect(page().querySelector('ov-kpi-cards [role=group]')?.getAttribute('aria-label')).toBe(
      'Quality of all business services',
    );
    expect(kpis()).toEqual([
      '4 Total applications',
      '16,580 Total test executions 11,820 automated · 4,760 manual',
      '68.1% Test automation coverage of 2,460 test cases',
      '58 Open defects 5 critical',
      '1,970 h Manual hours saved by test automation',
    ]);
    expect(
      [...page().querySelectorAll('ov-kpi-cards .stat')].map((stat) => stat.className),
    ).toEqual(['stat info', 'stat info', 'stat info', 'stat danger', 'stat success']);
  });

  it('says that the figures are sample data for as long as the source is the sample', async () => {
    await load();

    expect(text(page().querySelector('ov-sample-data'))).toBe(
      'Sample data. These figures are examples that show how the page works; they are not production metrics. They come from a sample source until the test and defect tools are connected.',
    );

    buttonOf(page(), 'Refresh').click();
    fixture.detectChanges();
    http
      .expectOne('/api/qa/dashboard?range=30d')
      .flush(qualityDashboard({ source: 'TOOLS' as QualitySource }));
    await fixture.whenStable();

    expect(page().querySelector('ov-sample-data')).toBeNull();
  });

  it('draws the four charts of the specification, each with its figures', async () => {
    await load();

    expect(chartTitles()).toEqual([
      'Test execution trends',
      'Manual vs automated testing',
      'Defect trends',
      'Quality overview by business service',
    ]);
    const charts = [...page().querySelectorAll('.charts ov-chart')].map(chartOptions);
    expect(charts.map((options) => options.chart.type)).toEqual([
      'column',
      'line',
      'column',
      'bar',
    ]);
    expect(charts[0].xAxis.categories).toEqual(['17 Nov', '24 Nov', '1 Dec']);
    expect(charts[3].xAxis.categories).toEqual([
      'Corporate Technology',
      'Fund Services',
      'No business service',
    ]);
    expect(page().querySelectorAll('.charts .visually-hidden > table')).toHaveLength(4);
  });

  it('lists the business services with their figures and their quality status as text', async () => {
    await load();

    expect(text(page().querySelector('.table h2'))).toBe('Business services');
    expect(text(page().querySelector('.table .card-header .muted'))).toBe(
      '3 business services · the last 30 days',
    );
    expect(text(page().querySelector('.table .section-help'))).toContain(
      'its thresholds are provisional',
    );
    expect(gridHeaders(page())).toEqual([
      'Business service',
      'Applications',
      'Test executions',
      'Automation coverage',
      'Open defects',
      'Quality status',
    ]);
    expect(gridColumn(page(), 'name')).toEqual([
      'Corporate Technology',
      'Fund Services',
      'No business service',
    ]);
    expect(gridColumn(page(), 'applications')).toEqual(['2', '1', '1']);
    expect(gridColumn(page(), 'testExecutions')).toEqual(['12,480', '4,100', '0']);
    expect(gridColumn(page(), 'automationCoverage')).toEqual(['72.5%', '55%', '–']);
    expect(gridColumn(page(), 'openDefects')).toEqual(['37', '21', '0']);
    expect(gridColumn(page(), 'status')).toEqual(['Needs attention', 'At risk', 'No data']);
    expect(
      gridRows(page()).map((row) => gridCell(row, 'status').querySelector('.chip')?.className),
    ).toEqual(['chip status warning', 'chip status danger', 'chip status neutral']);
  });

  it('opens a business service from its row, but not the applications without one', async () => {
    await load();
    const [, fund, none] = gridRows(page());

    expect(none.querySelector('button')).toBeNull();
    expect(none.classList).not.toContain('clickable');
    gridCell(none, 'applications').click();
    await settleGrid();
    expect(context.scope()).toEqual({ departmentId: null, productId: null });

    expect(fund.classList).toContain('clickable');
    buttonOf(fund, 'Open the dashboard of Fund Services').click();

    expect(context.scope()).toEqual({ departmentId: 5, productId: null });
  });

  it('opens a business service when its row is clicked anywhere', async () => {
    await load();

    gridCell(gridRows(page())[0], 'openDefects').click();
    await settleGrid();

    expect(context.scope()).toEqual({ departmentId: 3, productId: null });
  });

  it('filters by line of business and keeps the page in place while the answer comes', async () => {
    await load();
    const lob = selectOf(page(), 'Line of business (LOB)');

    expect(optionsOf(lob)).toEqual(['All lines of business', 'Investor Services', 'Technology']);
    expect(unexplained(page())).toEqual([]);

    choose(lob, 'Technology');
    fixture.detectChanges();
    const request = http.expectOne('/api/qa/dashboard?range=30d&lineOfBusiness=Technology');

    expect(fixture.componentInstance.lineOfBusiness()).toBe('Technology');
    expect(page().querySelector('ov-loading')).not.toBeNull();
    expect(kpis()[0]).toBe('4 Total applications');

    request.flush(technology());
    await fixture.whenStable();

    expect(page().querySelector('ov-loading')).toBeNull();
    expect(kpis()[0]).toBe('2 Total applications');
    expect(gridColumn(page(), 'name')).toEqual(['Corporate Technology']);
    expect(optionsOf(selectOf(page(), 'Business service'))).toEqual([
      'All business services',
      'Corporate Technology',
    ]);

    choose(lob, 'All lines of business');
    fixture.detectChanges();
    http.expectOne('/api/qa/dashboard?range=30d').flush(qualityDashboard());
    await fixture.whenStable();

    expect(fixture.componentInstance.lineOfBusiness()).toBeNull();
    expect(gridRows(page())).toHaveLength(3);
  });

  it('starts with the line of business chosen earlier and drops one that is no longer in use', async () => {
    fixture.componentRef.setInput('lineOfBusiness', 'Technology');
    await load(technology(), '/api/qa/dashboard?range=30d&lineOfBusiness=Technology');

    expect(selectOf(page(), 'Line of business (LOB)').selectedOptions[0].textContent).toContain(
      'Technology',
    );

    buttonOf(page(), 'Refresh').click();
    fixture.detectChanges();
    http
      .expectOne('/api/qa/dashboard?range=30d&lineOfBusiness=Technology')
      .flush(qualityDashboard({ linesOfBusiness: ['Investor Services'], businessServices: [] }));
    await arrived();
    fixture.detectChanges();
    http.expectOne('/api/qa/dashboard?range=30d').flush(qualityDashboard());
    await fixture.whenStable();

    expect(fixture.componentInstance.lineOfBusiness()).toBeNull();
    expect(gridRows(page())).toHaveLength(3);
  });

  it('opens the business service chosen in the filter, which lists only real business services', async () => {
    await load();
    const service = selectOf(page(), 'Business service');

    expect(optionsOf(service)).toEqual([
      'All business services',
      'Corporate Technology',
      'Fund Services',
    ]);

    choose(service, 'Fund Services');

    expect(context.scope()).toEqual({ departmentId: 5, productId: null });
  });

  it('reads the figures again for another time period', async () => {
    await load();

    fixture.componentRef.setInput('range', '7d');
    fixture.detectChanges();
    const request = http.expectOne('/api/qa/dashboard?range=7d');
    expect(chartTitles()).toHaveLength(4);
    request.flush(qualityDashboard({ range: '7d' }));
    await fixture.whenStable();

    expect(text(page().querySelector('.table .card-header .muted'))).toBe(
      '3 business services · the last 7 days',
    );
  });

  it('says when no application takes part yet, and when a line of business has none', async () => {
    await load(qualityDashboard({ businessServices: [], linesOfBusiness: ['Technology'] }));

    expect(text(page().querySelector('.empty-state h3'))).toBe(
      'No applications take part in QM Metrics yet',
    );
    expect(page().querySelector('.empty-state a')?.getAttribute('href')).toBe('/admin/qa');
    expect(page().querySelector('ov-kpi-cards')).toBeNull();
    expect(page().querySelector('ov-grid')).toBeNull();

    choose(selectOf(page(), 'Line of business (LOB)'), 'Technology');
    fixture.detectChanges();
    http
      .expectOne('/api/qa/dashboard?range=30d&lineOfBusiness=Technology')
      .flush(qualityDashboard({ businessServices: [], linesOfBusiness: ['Technology'] }));
    await fixture.whenStable();

    expect(text(page().querySelector('.empty-state h3'))).toBe(
      'No applications in the line of business Technology',
    );
    expect(page().querySelector('.empty-state a')).toBeNull();
  });

  it('says why the figures could not be read and reads them again', async () => {
    fixture.detectChanges();
    http
      .expectOne('/api/qa/dashboard?range=30d')
      .flush({ message: 'The sample source is down' }, { status: 503, statusText: 'Unavailable' });
    await fixture.whenStable();

    const error = page().querySelector('ov-load-error');
    expect(text(error)).toContain('QM Metrics could not be loaded.');
    expect(page().querySelector('ov-kpi-cards')).toBeNull();

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    http.expectOne('/api/qa/dashboard?range=30d').flush(qualityDashboard());
    await fixture.whenStable();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(kpis()).toHaveLength(5);
  });
});
