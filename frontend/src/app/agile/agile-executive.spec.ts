import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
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
  optionsOf,
  selectOf,
  settleGrid,
  text,
  unexplained,
} from '@common/testing/dom';
import { chartOptions } from '@common/testing/highcharts';
import {
  agileAccess,
  agileExecutiveDashboard,
  agileTotals,
  departmentHeadAccess,
  statusCounts,
} from '../testing/fixtures';
import { AgileExecutive } from './agile-executive';
import { AgileAccess, AgileExecutiveDashboard } from './agile-models';
import { AGILE_VIEW_AS_KEY, AgileViewer } from './agile-viewer';

const NOTHING = agileTotals({
  products: 0,
  requested: 0,
  inProgress: 0,
  completed: 0,
  overdue: 0,
  notStarted: 0,
  averageMaturity: null,
  maturityLabel: null,
  participationRate: null,
});

describe('AgileExecutive', () => {
  let fixture: ComponentFixture<AgileExecutive>;
  let http: HttpTestingController;
  let context: OneViewContext;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    context = TestBed.inject(OneViewContext);
    fixture = TestBed.createComponent(AgileExecutive);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const kpis = () => [...page().querySelectorAll('ov-kpi-cards .stat')].map(text);
  const chartTitles = () => [...page().querySelectorAll('.charts h2')].map(text);
  const asked = (): TestRequest =>
    http.expectOne((request) => request.url === '/api/agile/dashboard');
  const filterOf = (request: TestRequest) =>
    Object.fromEntries(
      request.request.params.keys().map((key) => [key, request.request.params.get(key)]),
    );

  function show(inputs: Record<string, unknown> = {}) {
    for (const [name, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(name, value);
    }
    fixture.detectChanges();
  }

  async function load(
    dashboard: AgileExecutiveDashboard = agileExecutiveDashboard(),
    inputs: Record<string, unknown> = {},
  ) {
    show(inputs);
    const request = asked();
    request.flush(dashboard);
    await fixture.whenStable();
    return request;
  }

  async function refuse(status: number, body: object, access: AgileAccess | null = null) {
    show({ access });
    asked().flush(body, { status, statusText: 'Refused' });
    await fixture.whenStable();
  }

  it('sums up the agile maturity of all departments in six key figures', async () => {
    const request = await load();

    expect(request.request.method).toBe('GET');
    expect(filterOf(request)).toEqual({});
    expect(page().querySelector('ov-kpi-cards [role=group]')?.getAttribute('aria-label')).toBe(
      'Agile maturity of all departments',
    );
    expect(kpis()).toEqual([
      '12 Total products 1 not started',
      '1 Assessments requested waiting to be started',
      '4 Assessments in progress participation 64.5%',
      '5 Completed assessments',
      '2.47 Average agile maturity Defined',
      '1 Overdue assessments',
    ]);
    expect(
      [...page().querySelectorAll('ov-kpi-cards .stat')].map((stat) => stat.className),
    ).toEqual(['stat info', 'stat info', 'stat info', 'stat success', 'stat info', 'stat danger']);
  });

  it('says so when no assessment has results and nothing is overdue', async () => {
    await load(
      agileExecutiveDashboard({
        totals: agileTotals({ overdue: 0, averageMaturity: null, maturityLabel: null }),
      }),
    );

    expect(kpis().slice(4)).toEqual([
      '– Average agile maturity No results yet',
      '0 Overdue assessments',
    ]);
    expect(page().querySelectorAll('ov-kpi-cards .stat')[5].className).toBe('stat info');
  });

  it('draws the four charts of the specification, each with its figures', async () => {
    await load();

    expect(chartTitles()).toEqual([
      'Agile maturity overview',
      'Assessment status distribution',
      'Agile maturity by department',
      'Assessment completion trends',
    ]);
    expect(
      [...page().querySelectorAll('.charts.paired > .card')].map((card) =>
        card.classList.contains('wide'),
      ),
    ).toEqual([true, false, false, true]);
    expect(page().querySelectorAll('.radar .overview > .overview-part')).toHaveLength(2);
    expect(page().querySelector('.radar .overview-part ov-radar-chart')).not.toBeNull();
    expect(page().querySelector('.radar .overview-part h3 + ov-agile-chart')).not.toBeNull();
    expect(text(page().querySelector('.radar h3'))).toBe('Maturity distribution across products');
    expect(text(page().querySelector('.radar .muted'))).toBe('Scale 0 to 4');
    expect(page().querySelector('ov-radar-chart svg')?.getAttribute('aria-label')).toBe(
      'Average maturity of each category on the scale 0 to 4. Value Delivery: 2.60; Adaptability & Responsiveness to Change: 2.10; Team Empowerment: 3.05; Organizational & Leadership Support: 1.75; Technical Excellence: 2.40; Continuous Improvements: 2.90',
    );
    expect(page().querySelectorAll('ov-radar-chart .legend')).toHaveLength(0);

    const charts = [...page().querySelectorAll('.charts ov-chart')].map(chartOptions);
    expect(charts.map((options) => options.chart.type)).toEqual([
      'column',
      'column',
      'bar',
      'column',
    ]);
    expect(charts[0].xAxis.categories).toEqual([
      'Non-existent',
      'Just started',
      'Defined',
      'Maturing',
      'Seasoned',
    ]);
    expect(charts[0].series[0].data).toEqual([0, 1, 3, 1, 0]);
    expect(charts[1].xAxis.categories).toEqual([
      'Not started',
      'Requested',
      'In progress',
      'Ready for review',
      'Report requested',
      'Under review',
      'Completed',
      'Overdue',
    ]);
    expect(charts[2].xAxis.categories).toEqual([
      'Corporate Technology',
      'Fund Services',
      'No department',
    ]);
    expect(charts[2].series[0].data).toEqual([2.61, 2.2, null]);
    expect(charts[3].xAxis.categories).toEqual(['Sep 2026', 'Oct 2026', 'Nov 2026']);
    expect(charts[3].series.map((series: { name: string }) => series.name)).toEqual([
      'Requested',
      'Completed',
    ]);
    expect(page().querySelectorAll('.charts .visually-hidden > table')).toHaveLength(5);
  });

  it('labels the figures as sample data while they count products of the sample data', async () => {
    await load(agileExecutiveDashboard({ sample: true }));

    expect(text(page().querySelector('ov-sample-data'))).toContain('Sample data.');
  });

  it('shows no sample label for figures without sample products', async () => {
    await load();

    expect(page().querySelector('ov-sample-data')).toBeNull();
  });

  it('says that a chart has nothing to show instead of drawing an empty one', async () => {
    await load(
      agileExecutiveDashboard({
        categories: agileExecutiveDashboard().categories.map((category) => ({
          ...category,
          average: null,
        })),
        maturityByDepartment: [{ departmentId: 3, name: 'Corporate Technology', average: null }],
        completionTrend: [
          { month: '2026-10', requested: 0, completed: 0 },
          { month: '2026-11', requested: 0, completed: 0 },
        ],
        statusDistribution: statusCounts({ NOT_STARTED: 12 }),
        maturityDistribution: agileExecutiveDashboard().maturityDistribution.map((entry) => ({
          ...entry,
          products: 0,
        })),
      }),
    );

    expect([...page().querySelectorAll('.charts .chart-empty')].map(text)).toEqual([
      'No assessment in this scope has results yet.',
      'No assessment in this scope has results yet.',
      'No assessment in this scope has results yet.',
      'No assessment was requested or completed in the last 2 months.',
    ]);
    expect(page().querySelector('ov-radar-chart')).toBeNull();
    expect(page().querySelectorAll('.charts ov-chart')).toHaveLength(1);
  });

  it('lists the departments with their figures', async () => {
    await load();
    await settleGrid();

    expect(text(page().querySelector('.table h2'))).toBe('Departments');
    expect(text(page().querySelector('.table .card-header .muted'))).toBe(
      '3 departments · Latest assessment',
    );
    expect(text(page().querySelector('.table .section-help'))).toContain(
      'Participation is the share of the invited people who responded.',
    );
    expect(gridHeaders(page())).toEqual([
      'Department',
      'Pillar',
      'Products',
      'Requested',
      'In progress',
      'Completed',
      'Overdue',
      'Average maturity',
      'Participation',
    ]);
    expect(gridColumn(page(), 'name')).toEqual([
      'Corporate Technology',
      'Fund Services',
      'No department',
    ]);
    expect(gridColumn(page(), 'pillar')).toEqual([
      'Corporate Technology',
      'Fund Services & ETF',
      'Not assigned',
    ]);
    expect(gridColumn(page(), 'products')).toEqual(['7', '4', '1']);
    expect(gridColumn(page(), 'requested')).toEqual(['1', '0', '0']);
    expect(gridColumn(page(), 'inProgress')).toEqual(['2', '2', '0']);
    expect(gridColumn(page(), 'completed')).toEqual(['3', '2', '0']);
    expect(gridColumn(page(), 'overdue')).toEqual(['0', '1', '0']);
    expect(gridColumn(page(), 'maturity')).toEqual(['2.61 Defined', '2.20 Defined', '–']);
    expect(gridColumn(page(), 'participation')).toEqual(['71.4%', '55%', '–']);
    expect(gridCell(gridRows(page())[2], 'pillar').querySelector('.muted')).not.toBeNull();
  });

  it('opens a department from its name and from its row, but not the products without a department', async () => {
    await load();
    await settleGrid();
    const [technology, funds, none] = gridRows(page());

    expect(technology.classList.contains('clickable')).toBe(true);
    expect(none.classList.contains('clickable')).toBe(false);
    expect(gridCell(none, 'name').querySelector('button')).toBeNull();

    gridCell(none, 'products').click();
    await settleGrid();
    expect(context.scope()).toEqual({ departmentId: null, productId: null });

    buttonOf(technology, 'Open the dashboard of Corporate Technology').click();
    expect(context.scope()).toEqual({ departmentId: 3, productId: null });

    gridCell(funds, 'completed').click();
    await settleGrid();
    expect(context.scope()).toEqual({ departmentId: 5, productId: null });
  });

  it('has the four filters of the specification, each explained, with what the portal knows', async () => {
    await load();

    expect([...page().querySelectorAll('ov-agile-filters ov-label')].map(text)).toEqual([
      'Pillar',
      'Department',
      'Assessment period',
      'Assessment status',
    ]);
    expect(unexplained(page())).toEqual([]);
    expect(optionsOf(selectOf(page(), 'Pillar'))).toEqual([
      'All pillars',
      'Corporate Technology',
      'Fund Services & ETF',
    ]);
    expect(optionsOf(selectOf(page(), 'Department'))).toEqual([
      'All departments',
      'Corporate Technology',
      'Fund Services',
    ]);
    expect(optionsOf(selectOf(page(), 'Assessment period'))).toEqual([
      'Latest assessment',
      '2026 H2',
      '2026 H1',
    ]);
  });

  it('asks the portal for what the filters say and keeps a choice the portal does not list', async () => {
    const request = await load(
      agileExecutiveDashboard({ period: '2025-H2', pillars: ['Corporate Technology'] }),
      { pillar: 'Fund Services & ETF', period: '2025-H2', status: 'OVERDUE' },
    );

    expect(filterOf(request)).toEqual({
      pillar: 'Fund Services & ETF',
      period: '2025-H2',
      status: 'OVERDUE',
    });
    expect(optionsOf(selectOf(page(), 'Pillar'))).toEqual([
      'All pillars',
      'Corporate Technology',
      'Fund Services & ETF',
    ]);
    expect(selectOf(page(), 'Pillar').value).toBe('Fund Services & ETF');
    expect(optionsOf(selectOf(page(), 'Assessment period'))).toEqual([
      'Latest assessment',
      '2026 H2',
      '2026 H1',
      '2025 H2',
    ]);
    expect(selectOf(page(), 'Assessment period').value).toBe('2025-H2');
    expect(selectOf(page(), 'Assessment status').value).toBe('OVERDUE');
    expect(text(page().querySelector('.table .card-header .muted'))).toBe(
      '3 departments · 2025 H2',
    );
  });

  it('reads the figures again when a filter changes and keeps the page in place meanwhile', async () => {
    await load();

    show({ period: '2026-H1' });
    const request = asked();

    expect(filterOf(request)).toEqual({ period: '2026-H1' });
    expect(page().querySelector('ov-loading')).not.toBeNull();
    expect(kpis()).toHaveLength(6);
    expect(buttonOf(page(), 'Refresh').disabled).toBe(true);

    request.flush(
      agileExecutiveDashboard({ period: '2026-H1', totals: agileTotals({ products: 9 }) }),
    );
    await fixture.whenStable();

    expect(page().querySelector('ov-loading')).toBeNull();
    expect(kpis()[0]).toBe('9 Total products 1 not started');
    expect(buttonOf(page(), 'Refresh').disabled).toBe(false);
  });

  it('reads the figures again on Refresh', async () => {
    await load();

    buttonOf(page(), 'Refresh').click();
    fixture.detectChanges();
    asked().flush(agileExecutiveDashboard({ totals: agileTotals({ completed: 6 }) }));
    await fixture.whenStable();

    expect(kpis()[3]).toBe('6 Completed assessments');
  });

  it('reads the figures again for the person viewed and does not show the figures of the one before', async () => {
    await load();

    TestBed.inject(AgileViewer).view('ann.lee@bbh.com');
    fixture.detectChanges();
    const request = asked();

    expect(kpis()).toEqual([]);
    expect(page().querySelector('ov-grid')).toBeNull();
    expect(page().querySelector('ov-loading')).not.toBeNull();

    request.flush(agileExecutiveDashboard({ totals: agileTotals({ products: 3 }) }));
    await fixture.whenStable();

    expect(kpis()[0]).toBe('3 Total products 1 not started');
  });

  it('says that no product takes part yet and sends who may configure to OneView Admin', async () => {
    await load(agileExecutiveDashboard({ totals: NOTHING, departments: [] }), {
      access: agileAccess(),
    });

    expect(text(page().querySelector('.empty-state h3'))).toBe(
      'No products take part in Agile COE yet',
    );
    expect(text(page().querySelector('.empty-state p'))).toBe(
      'An administrator sets up the teams of the products and the pillars of the departments in OneView Admin.',
    );
    const link = page().querySelector<HTMLAnchorElement>('.empty-state a')!;
    expect(text(link)).toBe('Open OneView Admin');
    expect(link.getAttribute('href')).toBe('/admin/agile');
    expect(page().querySelector('ov-kpi-cards')).toBeNull();
    expect(page().querySelector('.charts')).toBeNull();
    expect(page().querySelector('ov-agile-filters')).not.toBeNull();
  });

  it('has no way to OneView Admin for who may not configure', async () => {
    await load(agileExecutiveDashboard({ totals: NOTHING, departments: [] }), {
      access: departmentHeadAccess({ executive: true }),
    });

    expect(text(page().querySelector('.empty-state h3'))).toBe(
      'No products take part in Agile COE yet',
    );
    expect(page().querySelector('.empty-state a')).toBeNull();
  });

  it('says that the filters leave nothing when they do', async () => {
    await load(agileExecutiveDashboard({ totals: NOTHING, departments: [] }), {
      status: 'UNDER_REVIEW',
      access: agileAccess(),
    });

    expect(text(page().querySelector('.empty-state h3'))).toBe('No products match the filters');
    expect(text(page().querySelector('.empty-state p'))).toBe(
      'Choose another pillar, assessment period or assessment status in the filters above.',
    );
    expect(page().querySelector('.empty-state a')).toBeNull();
  });

  it('says that the user has no access when the portal refuses, in the words of the portal', async () => {
    await refuse(
      403,
      {
        title: 'Forbidden',
        status: 403,
        detail: 'You need the permission View executive dashboard.',
      },
      departmentHeadAccess(),
    );

    expect(text(page().querySelector('ov-agile-no-access h3'))).toBe('You do not have access');
    expect(text(page().querySelector('ov-agile-no-access .reason'))).toBe(
      'You need the permission View executive dashboard.',
    );
    expect(buttonOf(page(), 'Department Corporate Technology')).toBeDefined();
    expect(page().querySelector('ov-agile-filters')).toBeNull();
    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(page().querySelector('ov-kpi-cards')).toBeNull();
  });

  it('says what went wrong when the figures cannot be read and reads them again on request', async () => {
    await refuse(502, {
      title: 'Bad Gateway',
      status: 502,
      detail: 'The database is not reachable.',
    });

    expect(text(page().querySelector('ov-load-error .banner-text'))).toContain(
      'Agile COE could not be loaded.',
    );
    expect(page().querySelector('ov-agile-no-access')).toBeNull();
    expect(page().querySelector('ov-agile-filters')).not.toBeNull();

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    asked().flush(agileExecutiveDashboard());
    await fixture.whenStable();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(kpis()).toHaveLength(6);
  });

  it('gives the department and its pillar room for their names', async () => {
    await load();

    const width = (key: string) =>
      parseFloat(
        page().querySelector<HTMLElement>(`.ag-header-cell[col-id="${key}"]`)?.style.width ?? '0',
      );
    expect(width('name')).toBeGreaterThanOrEqual(150);
    expect(width('pillar')).toBeGreaterThanOrEqual(160);
  });
});
