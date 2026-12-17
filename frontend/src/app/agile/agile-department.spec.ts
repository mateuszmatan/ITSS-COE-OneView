import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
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
  toast,
  unexplained,
} from '@common/testing/dom';
import { chartOptions } from '@common/testing/highcharts';
import {
  agileAccess,
  agileDepartmentDashboard,
  agileModel,
  agileProductRow,
  agileTotals,
  assessmentView,
  categoryAverages,
  departmentHeadAccess,
} from '../testing/fixtures';
import { AgileDepartmentView, progressOf, requestedText } from './agile-department';
import { AgileAccess, AgileDepartmentDashboard } from './agile-models';
import { AgileRequestDialog } from './agile-request-dialog';
import { AGILE_VIEW_AS_KEY, AgileViewer } from './agile-viewer';

describe('AgileDepartmentView', () => {
  let fixture: ComponentFixture<AgileDepartmentView>;
  let http: HttpTestingController;
  let context: OneViewContext;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    context = TestBed.inject(OneViewContext);
    context.choose(3);
    fixture = TestBed.createComponent(AgileDepartmentView);
    fixture.componentRef.setInput('departmentId', 3);
  });

  afterEach(() => {
    http.verify();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const kpis = () => [...page().querySelectorAll('ov-kpi-cards .stat')].map(text);
  const chartTitles = () => [...page().querySelectorAll('.charts h2')].map(text);
  const row = (name: string) =>
    gridRows(page()).find((candidate) => text(gridCell(candidate, 'name')).startsWith(name))!;
  const asked = (departmentId = 3): TestRequest =>
    http.expectOne((request) => request.url === `/api/agile/dashboard/departments/${departmentId}`);
  const filterOf = (request: TestRequest) =>
    Object.fromEntries(
      request.request.params.keys().map((key) => [key, request.request.params.get(key)]),
    );
  const dialogClosing = (...results: unknown[]) => {
    const open = vi.spyOn(TestBed.inject(Dialog), 'open');
    results.forEach((result) =>
      open.mockReturnValueOnce({ closed: of(result) } as unknown as DialogRef<unknown>),
    );
    return open;
  };

  function show(inputs: Record<string, unknown> = {}) {
    for (const [name, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(name, value);
    }
    fixture.detectChanges();
  }

  async function load(
    dashboard: AgileDepartmentDashboard = agileDepartmentDashboard(),
    inputs: Record<string, unknown> = {},
  ) {
    show(inputs);
    const request = asked();
    request.flush(dashboard);
    await fixture.whenStable();
    await settleGrid();
    return request;
  }

  async function refuse(status: number, body: object, access: AgileAccess | null = null) {
    show({ access });
    asked().flush(body, { status, statusText: 'Refused' });
    await fixture.whenStable();
  }

  it('names the department and its pillar and sums it up in six key figures', async () => {
    const request = await load();

    expect(request.request.method).toBe('GET');
    expect(filterOf(request)).toEqual({});
    expect(text(page().querySelector('.level-header h2'))).toBe('Corporate Technology');
    expect(text(page().querySelector('.level-header dt'))).toBe('Pillar');
    expect(text(page().querySelector('.level-header dd'))).toBe('Corporate Technology');
    expect(page().querySelector('ov-kpi-cards [role=group]')?.getAttribute('aria-label')).toBe(
      'Agile maturity of Corporate Technology',
    );
    expect(kpis()).toEqual([
      '3 Total products 1 not started',
      '0 Assessments requested waiting to be started',
      '1 In progress participation 66.7%',
      '1 Completed assessments',
      '2.40 Average maturity Defined',
      '0 Overdue assessments',
    ]);
  });

  it('labels the figures as sample data while they count products of the sample data', async () => {
    await load(agileDepartmentDashboard({ sample: true }));

    expect(text(page().querySelector('ov-sample-data'))).toContain('Sample data.');
  });

  it('shows no sample label for a department without sample products', async () => {
    await load();

    expect(page().querySelector('ov-sample-data')).toBeNull();
  });

  it('says that the department has no pillar yet', async () => {
    await load(
      agileDepartmentDashboard({
        department: { departmentId: 3, name: 'Corporate Technology', pillar: null },
      }),
    );

    expect(text(page().querySelector('.level-header dd'))).toBe('Not assigned');
  });

  it('draws the three charts of the specification', async () => {
    await load();

    expect(chartTitles()).toEqual([
      'Maturity by product',
      'Assessment progress',
      'Maturity category comparison',
    ]);
    const byProduct = chartOptions(page().querySelector('.charts ov-chart'));
    expect(byProduct.chart.type).toBe('bar');
    expect(byProduct.xAxis.categories).toEqual(['CertScanner', 'Ledger', 'Vault']);
    expect(byProduct.yAxis.max).toBe(4);
    expect(byProduct.series[0].data).toEqual([
      { y: 2.61, className: 'final' },
      { y: 2.19, className: 'preliminary' },
      { y: null, className: 'final' },
    ]);

    expect(page().querySelector('ov-radar-chart svg')?.getAttribute('aria-label')).toContain(
      'Average maturity of each category of Corporate Technology against all of BBH, on the scale 0 to 4. Value Delivery: 2.60 against 2.40;',
    );
    expect([...page().querySelectorAll('ov-radar-chart .legend span')].map(text)).toEqual([
      'Corporate Technology',
      'BBH',
    ]);
  });

  it('shows how far the assessment of each product is, in words as well as in a bar', async () => {
    await load();

    expect(
      [...page().querySelectorAll('.charts.paired > *')].map((part) => part.className),
    ).toEqual(['stack', 'card chart radar']);
    expect([...page().querySelectorAll('.charts.paired > .stack > .card h2')].map(text)).toEqual([
      'Maturity by product',
      'Assessment progress',
    ]);
    expect(text(page().querySelector('.participation .muted'))).toBe(
      'Participation of each product',
    );
    const rows = [...page().querySelectorAll('.progress-row')];
    expect(rows.map((entry) => text(entry.querySelector('.product')))).toEqual([
      'CertScanner',
      'Ledger',
    ]);
    expect(rows.map((entry) => text(entry.querySelector('ov-progress-bar .value')))).toEqual([
      '80%',
      '50%',
    ]);
    expect(rows.map((entry) => text(entry.querySelector('.state')))).toEqual([
      '8 of 10 invited people responded · threshold reached',
      '3 of 6 invited people responded · below the threshold',
    ]);
    const bars = [...page().querySelectorAll('.progress-row [role=progressbar]')];
    expect(bars.map((bar) => bar.getAttribute('aria-label'))).toEqual([
      'Participation of CertScanner',
      'Participation of Ledger',
    ]);
    expect(bars.map((bar) => bar.getAttribute('aria-valuenow'))).toEqual(['80', '50']);
    expect(bars.map((bar) => bar.querySelector('.fill')?.className)).toEqual([
      'fill success',
      'fill info',
    ]);
    expect(page().querySelector('.progress-row .threshold')).toBeNull();
  });

  it('says so when no product of the department has an assessment or a result', async () => {
    await load(
      agileDepartmentDashboard({
        categories: categoryAverages().map((category) => ({ ...category, average: null })),
        products: [
          agileProductRow({
            status: 'NOT_STARTED',
            assessmentId: null,
            invited: 0,
            responded: 0,
            participationRate: null,
            maturity: null,
            maturityLabel: null,
          }),
        ],
      }),
    );

    expect([...page().querySelectorAll('.charts .chart-empty')].map(text)).toEqual([
      'No assessment in this scope has results yet.',
      'No product of this department has an assessment yet.',
      'No assessment in this scope has results yet.',
    ]);
    expect(page().querySelector('.charts ov-chart')).toBeNull();
    expect(page().querySelector('ov-radar-chart')).toBeNull();
  });

  it('lists the products with the columns of the specification', async () => {
    await load();

    expect(text(page().querySelector('.table h2'))).toBe('Products');
    expect(text(page().querySelector('.table .card-header .muted'))).toBe(
      '3 products · Latest assessment',
    );
    expect(text(page().querySelector('.table .section-help'))).toContain(
      'A maturity level marked preliminary is not final until an agile coach uploads the report; it comes from the responses collected when the report was requested.',
    );
    expect(gridHeaders(page())).toEqual([
      'Product',
      'Apollo ID',
      'Assessment status',
      'Participation rate',
      'Maturity level',
      'Last assessment',
      'Next assessment due',
      'Actions',
    ]);
    expect(gridColumn(page(), 'name')).toEqual(['CertScanner CERT', 'Ledger LEDG', 'Vault VAULT']);
    expect(gridColumn(page(), 'apolloId')).toEqual(['APM0012345', 'Not mapped', 'APM0077777']);
    expect(gridColumn(page(), 'status')).toEqual(['Completed', 'In progress', 'Not started']);
    expect(
      gridRows(page()).map((entry) => gridCell(entry, 'status').querySelector('.chip')?.className),
    ).toEqual(['chip status success', 'chip status info', 'chip status neutral']);
    expect(gridColumn(page(), 'participation')).toEqual(['80%', '50%', '–']);
    expect(gridColumn(page(), 'maturity')).toEqual([
      '2.61 Defined',
      '2.19 Defined Preliminary',
      '–',
    ]);
    expect(gridColumn(page(), 'lastAssessmentOn')).toEqual(['20 Nov 2026', '–', '–']);
    expect(gridColumn(page(), 'nextAssessmentDueOn')).toEqual(['20 May 2027', '–', '–']);
    expect(gridColumn(page(), 'actions')).toEqual([
      'View Request',
      'View Request An assessment of Ledger is already open.',
      'View Request You need the permission Request assessment for Vault.',
    ]);
  });

  it('opens a product from its name, from View and from its row', async () => {
    await load();

    buttonOf(row('CertScanner'), 'Open the assessment of CertScanner').click();
    expect(context.scope()).toEqual({ departmentId: 3, productId: 1 });

    buttonOf(row('Ledger'), 'View Ledger').click();
    expect(context.scope()).toEqual({ departmentId: 3, productId: 6 });

    gridCell(row('Vault'), 'participation').click();
    await settleGrid();
    expect(context.scope()).toEqual({ departmentId: 3, productId: 7 });
  });

  it('lets Request be used only where it is allowed and no assessment is open, and says why not', async () => {
    await load(agileDepartmentDashboard(), { model: agileModel() });
    const request = (name: string) => buttonOf(row(name), `Request an assessment of ${name}`);

    const reason = (name: string) =>
      page().querySelector(`#${request(name).getAttribute('aria-describedby')}`);

    expect(request('CertScanner').disabled).toBe(false);
    expect(request('CertScanner').getAttribute('aria-describedby')).toBeNull();
    expect(row('CertScanner').querySelector('.reason')).toBeNull();
    expect(request('Ledger').disabled).toBe(true);
    expect(text(reason('Ledger'))).toBe('An assessment of Ledger is already open.');
    expect(request('Vault').disabled).toBe(true);
    expect(text(reason('Vault'))).toBe('You need the permission Request assessment for Vault.');
    expect(request('Vault').getAttribute('title')).toBeNull();
  });

  it('refuses a request while the assessment of a product is open, also when it is overdue', async () => {
    await load(
      agileDepartmentDashboard({
        products: [
          agileProductRow({ name: 'CertScanner', status: 'OVERDUE', open: true }),
          agileProductRow({ productId: 6, name: 'Ledger', status: 'OVERDUE', open: false }),
        ],
      }),
    );
    const request = (name: string) => buttonOf(row(name), `Request an assessment of ${name}`);

    expect(request('CertScanner').disabled).toBe(true);
    expect(text(row('CertScanner').querySelector('.reason'))).toBe(
      'An assessment of CertScanner is already open.',
    );
    expect(request('Ledger').disabled).toBe(false);
  });

  it('opens the dialog for a request, says what happens next and reads the department again', async () => {
    await load();
    const open = dialogClosing(assessmentView({ stage: 'REQUESTED', status: 'REQUESTED' }));

    buttonOf(row('CertScanner'), 'Request an assessment of CertScanner').click();
    fixture.detectChanges();

    expect(open.mock.calls[0][0]).toBe(AgileRequestDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      productId: 1,
      productName: 'CertScanner',
      departmentName: 'Corporate Technology',
    });
    expect(context.scope()).toEqual({ departmentId: 3, productId: null });
    expect(text(toast())).toContain(
      'An assessment of CertScanner was requested. A system owner of the product starts it.',
    );

    asked().flush(
      agileDepartmentDashboard({
        products: [agileProductRow({ status: 'REQUESTED', assessmentId: 52, open: true })],
      }),
    );
    await fixture.whenStable();
    await settleGrid();

    expect(gridColumn(page(), 'status')).toEqual(['Requested']);
    expect(buttonOf(row('CertScanner'), 'Request an assessment of CertScanner').disabled).toBe(
      true,
    );
  });

  it('changes nothing when the dialog closes without a request', async () => {
    await load();
    const open = dialogClosing(undefined);

    buttonOf(row('CertScanner'), 'Request an assessment of CertScanner').click();
    await fixture.whenStable();

    expect(open).toHaveBeenCalledTimes(1);
    expect(toast()).toBeNull();
    http.expectNone((request) => request.url.startsWith('/api/agile/dashboard'));
  });

  it('has the period and the status as filters, each explained, and asks the portal for them', async () => {
    const request = await load(agileDepartmentDashboard({ period: '2026-H2' }), {
      period: '2026-H2',
      status: 'IN_PROGRESS',
    });

    expect(filterOf(request)).toEqual({ period: '2026-H2', status: 'IN_PROGRESS' });
    expect([...page().querySelectorAll('ov-agile-filters ov-label')].map(text)).toEqual([
      'Assessment period',
      'Assessment status',
    ]);
    expect(unexplained(page())).toEqual([]);
    expect(optionsOf(selectOf(page(), 'Assessment period'))).toEqual([
      'Latest assessment',
      '2026 H2',
    ]);
    expect(selectOf(page(), 'Assessment period').value).toBe('2026-H2');
    expect(selectOf(page(), 'Assessment status').value).toBe('IN_PROGRESS');
    expect(text(page().querySelector('.table .card-header .muted'))).toBe('3 products · 2026 H2');
  });

  it('reads the department again on Refresh and keeps the page in place meanwhile', async () => {
    await load();

    buttonOf(page(), 'Refresh').click();
    fixture.detectChanges();
    const request = asked();

    expect(page().querySelector('ov-loading')).not.toBeNull();
    expect(kpis()).toHaveLength(6);
    expect(buttonOf(page(), 'Refresh').disabled).toBe(true);

    request.flush(agileDepartmentDashboard({ totals: agileTotals({ products: 8 }) }));
    await fixture.whenStable();

    expect(kpis()[0]).toBe('8 Total products 1 not started');
    expect(page().querySelector('ov-loading')).toBeNull();
  });

  it('reads another department without showing the one before', async () => {
    await load();

    show({ departmentId: 5 });
    const request = asked(5);

    expect(page().querySelector('.level-header')).toBeNull();
    expect(kpis()).toEqual([]);

    request.flush(
      agileDepartmentDashboard({
        department: { departmentId: 5, name: 'Fund Services', pillar: 'Fund Services & ETF' },
      }),
    );
    await fixture.whenStable();

    expect(text(page().querySelector('.level-header h2'))).toBe('Fund Services');
  });

  it('reads the department again for the person viewed', async () => {
    await load();

    TestBed.inject(AgileViewer).view('sam.owner@bbh.com');
    fixture.detectChanges();
    const request = asked();

    expect(page().querySelector('.level-header')).toBeNull();

    request.flush(agileDepartmentDashboard({ products: [agileProductRow()] }));
    await fixture.whenStable();
    await settleGrid();

    expect(gridColumn(page(), 'name')).toEqual(['CertScanner CERT']);
  });

  it('says that no product of the department takes part yet and sends who may configure to OneView Admin', async () => {
    await load(agileDepartmentDashboard({ products: [] }), { access: agileAccess() });

    expect(text(page().querySelector('.level-header h2'))).toBe('Corporate Technology');
    expect(text(page().querySelector('.no-products h3'))).toBe(
      'No products of Corporate Technology take part in Agile COE yet',
    );
    expect(text(page().querySelector('.no-products p'))).toBe(
      'An administrator sets up the teams of the products in OneView Admin.',
    );
    expect(page().querySelector('.no-products a')?.getAttribute('href')).toBe('/admin/agile');
    expect(page().querySelector('ov-kpi-cards')).toBeNull();
    expect(page().querySelector('ov-grid')).toBeNull();
  });

  it('has no way to OneView Admin for who may not configure, and says when the filters leave nothing', async () => {
    await load(agileDepartmentDashboard({ products: [] }), { access: departmentHeadAccess() });

    expect(page().querySelector('.no-products a')).toBeNull();

    show({ status: 'OVERDUE' });
    asked().flush(agileDepartmentDashboard({ products: [] }));
    await fixture.whenStable();

    expect(text(page().querySelector('.no-products h3'))).toBe(
      'No products of Corporate Technology match the filters',
    );
    expect(text(page().querySelector('.no-products p'))).toBe(
      'Choose another assessment period or assessment status in the filters above.',
    );
  });

  it('says that the user has no access when the portal refuses, in the words of the portal', async () => {
    await refuse(
      403,
      {
        title: 'Forbidden',
        status: 403,
        detail: 'You need the permission View department dashboard for Corporate Technology.',
      },
      departmentHeadAccess({
        roles: [
          { ...departmentHeadAccess().roles[0], departmentId: 5, departmentName: 'Fund Services' },
        ],
      }),
    );

    expect(text(page().querySelector('ov-agile-no-access h3'))).toBe('You do not have access');
    expect(text(page().querySelector('ov-agile-no-access .reason'))).toBe(
      'You need the permission View department dashboard for Corporate Technology.',
    );
    expect(page().querySelector('ov-agile-filters')).toBeNull();

    buttonOf(page(), 'Department Fund Services').click();
    expect(context.scope()).toEqual({ departmentId: 5, productId: null });
  });

  it('says that the department is not in Agile COE when the portal does not know it', async () => {
    await refuse(404, { title: 'Not Found', status: 404, detail: 'No department 3.' });

    expect(text(page().querySelector('.not-found h3'))).toBe('This department is not in Agile COE');
    expect(text(page().querySelector('.not-found p'))).toBe(
      'OneView has no department with this number. Choose another department in the bar above.',
    );
    expect(page().querySelector('ov-agile-filters')).toBeNull();
    expect(page().querySelector('ov-load-error')).toBeNull();
  });

  it('says what went wrong when the department cannot be read and reads it again on request', async () => {
    await refuse(500, { title: 'Internal Server Error', status: 500 });

    expect(text(page().querySelector('ov-load-error .banner-text'))).toContain(
      'The department could not be loaded.',
    );

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    asked().flush(agileDepartmentDashboard());
    await fixture.whenStable();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(kpis()).toHaveLength(6);
  });

  it('gives the product column room for a long name and keeps the code on one line', async () => {
    await load();

    const header = page().querySelector<HTMLElement>('.ag-header-cell[col-id="name"]');
    expect(parseFloat(header?.style.width ?? '0')).toBeGreaterThanOrEqual(205);
    const code = page().querySelector('.ag-row .code');
    expect(code ? getComputedStyle(code).whiteSpace : null).toBe('nowrap');
  });
});

describe('progressOf', () => {
  const progress = (overrides: Parameters<typeof agileProductRow>[0]) =>
    progressOf(agileProductRow(overrides));

  it('says that a requested assessment has not started', () => {
    expect(
      progress({ status: 'REQUESTED', invited: 0, responded: 0, participationRate: null }),
    ).toEqual({
      productId: 1,
      name: 'CertScanner',
      value: null,
      tone: 'neutral',
      state: 'Requested, not started yet',
    });
  });

  it('counts the responses of an open questionnaire and says that the threshold is not reached', () => {
    expect(
      progress({ status: 'IN_PROGRESS', invited: 1, responded: 0, participationRate: 0 }),
    ).toMatchObject({
      value: 0,
      tone: 'info',
      state: '0 of 1 invited person responded · below the threshold',
    });
    expect(
      progress({ status: 'IN_PROGRESS', invited: 0, responded: 0, participationRate: null }),
    ).toMatchObject({ value: null, tone: 'info', state: 'Nobody is invited yet' });
  });

  it('says that the threshold is reached from ready for review on', () => {
    for (const status of [
      'READY_FOR_REVIEW',
      'REPORT_REQUESTED',
      'UNDER_REVIEW',
      'COMPLETED',
    ] as const) {
      expect(progress({ status })).toMatchObject({
        value: 80,
        tone: 'success',
        state: '8 of 10 invited people responded · threshold reached',
      });
    }
  });

  it('marks an overdue assessment and makes no statement about its threshold', () => {
    expect(
      progress({ status: 'OVERDUE', invited: 1200, responded: 30, participationRate: 2.5 }),
    ).toMatchObject({
      value: 2.5,
      tone: 'danger',
      state: '30 of 1,200 invited people responded',
    });
  });
});

describe('requestedText', () => {
  it('says who goes on after a request', () => {
    expect(requestedText('Ledger')).toBe(
      'An assessment of Ledger was requested. A system owner of the product starts it.',
    );
  });
});
