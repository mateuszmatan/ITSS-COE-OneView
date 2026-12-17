import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of } from 'rxjs';
import {
  CONTEXT_APPLICATION_KEY,
  CONTEXT_DEPARTMENT_KEY,
  OneViewContext,
} from '@common/context/oneview-context';
import { buttonOf, text, toast } from '@common/testing/dom';
import { OvTabs } from '@common/ui/tabs';
import {
  agileAccess,
  agileModel,
  agileProductDashboard,
  assessmentView,
  completedAssessment,
  departmentHeadAccess,
  fourMetricCatalogue,
  maturityResults,
  metricUse,
  notificationView,
  participant,
  twoCategoryQuestionnaire,
} from '../testing/fixtures';
import { AgileAccess, AgileProductDashboard } from './agile-models';
import {
  AgileProduct,
  NOT_SET,
  PRODUCT_TABS,
  lastAssessmentCard,
  lifecycleNote,
  nextDueCard,
  statusCard,
  summaryCards,
  viewedAssessment,
  viewedText,
} from './agile-product';
import { AgileRequestDialog } from './agile-request-dialog';
import { AGILE_VIEW_AS_KEY, AgileViewer } from './agile-viewer';

const NOW = new Date(2026, 10, 10, 15, 30);
const REQUESTED = {
  status: 'REPORT_REQUESTED',
  current: assessmentView({
    stage: 'REPORT_REQUESTED',
    status: 'REPORT_REQUESTED',
    thresholdReached: true,
    responded: 7,
    resultsVisible: true,
    overallScore: 2.21,
    overallLabel: 'Defined',
  }),
} satisfies Partial<AgileProductDashboard>;
const completed = (overrides: Partial<AgileProductDashboard> = {}) =>
  agileProductDashboard({
    status: 'COMPLETED',
    current: completedAssessment(),
    history: [completedAssessment()],
    ...overrides,
  });
const notTakingPart = () =>
  agileProductDashboard({
    product: {
      ...agileProductDashboard().product,
      enabled: false,
      teamName: null,
      framework: null,
      coach: null,
      coachEmail: null,
    },
    status: 'NOT_STARTED',
    current: null,
    history: [],
    nextAssessmentDueOn: null,
    permissions: ['VIEW_PRODUCT'],
  });

describe('AgileProduct', () => {
  let fixture: ComponentFixture<AgileProduct>;
  let http: HttpTestingController;
  let context: OneViewContext;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    context = TestBed.inject(OneViewContext);
    context.choose(3, 1);
    fixture = TestBed.createComponent(AgileProduct);
    fixture.componentRef.setInput('productId', 1);
  });

  afterEach(() => {
    http.verify();
    vi.useRealTimers();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const header = () => page().querySelector<HTMLElement>('.level-header')!;
  const pairs = () =>
    [...header().querySelectorAll('dl.pairs > div')].map((pair) => [
      text(pair.querySelector('dt')),
      text(pair.querySelector('dd')),
    ]);
  const cards = () => [...page().querySelectorAll('ov-kpi-cards .stat')].map(text);
  const requestEntry = () => page().querySelector<HTMLElement>('.actions-card li.action.request')!;
  const request = () => requestEntry().querySelector<HTMLButtonElement>('button')!;
  const requestReason = () => text(requestEntry().querySelector('.reason'));
  const asked = (productId = 1): TestRequest => http.expectOne(`/api/agile/products/${productId}`);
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
    dashboard: AgileProductDashboard = agileProductDashboard(),
    inputs: Record<string, unknown> = {},
  ) {
    show(inputs);
    const sent = asked();
    sent.flush(dashboard);
    await fixture.whenStable();
    return sent;
  }

  async function arrive() {
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  }

  async function refuse(status: number, body: object, access: AgileAccess | null = null) {
    show({ access });
    asked().flush(body, { status, statusText: 'Refused' });
    await fixture.whenStable();
  }

  it('names the product with its Apollo ID, department, pillar, team and coach and shows the status as text', async () => {
    const sent = await load();

    expect(sent.request.method).toBe('GET');
    expect(text(header().querySelector('h2'))).toBe('CertScanner CERT');
    expect(text(header().querySelector('ov-assessment-status'))).toBe('In progress');
    expect(header().querySelector('ov-assessment-status .chip')?.className).toBe(
      'chip status info',
    );
    expect(pairs()).toEqual([
      ['Apollo ID', 'APM0012345'],
      ['Department', 'Corporate Technology'],
      ['Pillar', 'Corporate Technology'],
      ['Team', 'Cert Squad'],
      ['Way of working', 'Scrum'],
      ['Agile coach', 'Joe Coach (joe.coach@bbh.com)'],
    ]);
    expect(header().querySelector('dd.mono')).not.toBeNull();
  });

  it('labels a product of the sample data as sample data', async () => {
    const dashboard = agileProductDashboard();
    await load({ ...dashboard, product: { ...dashboard.product, sample: true } });

    expect(text(page().querySelector('ov-sample-data'))).toContain('Sample data.');
  });

  it('shows no sample label for a real product', async () => {
    await load();

    expect(page().querySelector('ov-sample-data')).toBeNull();
  });

  it('says what is not set up instead of leaving it empty', async () => {
    await load(
      agileProductDashboard({
        product: {
          ...agileProductDashboard().product,
          apolloId: null,
          departmentId: null,
          departmentName: null,
          pillar: null,
          teamName: null,
          framework: null,
          coach: null,
          coachEmail: null,
        },
      }),
    );

    expect(NOT_SET).toBe('Not set');
    expect(pairs()).toEqual([
      ['Apollo ID', 'Not mapped'],
      ['Department', 'No department'],
      ['Pillar', 'Not assigned'],
      ['Team', 'Not set'],
      ['Way of working', 'Not set'],
      ['Agile coach', 'Not set'],
    ]);
    expect(header().querySelector('dd.muted')).not.toBeNull();
    expect(header().querySelector('dd.mono')).toBeNull();
  });

  it('names the way of working as the portal does', async () => {
    await load(
      agileProductDashboard({
        product: { ...agileProductDashboard().product, framework: 'SAFE' },
      }),
      { model: agileModel({ frameworks: [{ key: 'SAFE', label: 'Scaled Agile' }] }) },
    );

    expect(pairs()[4]).toEqual(['Way of working', 'Scaled Agile']);
  });

  it('sums up the assessment in the six cards of its status, participation and dates', async () => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(NOW);
    await load();

    expect(page().querySelector('ov-kpi-cards [role=group]')?.getAttribute('aria-label')).toBe(
      'Assessment of CertScanner',
    );
    expect(cards()).toEqual([
      'In progress Assessment status 8 days to the deadline, 18 Nov 2026',
      '10 Invited participants',
      '5 Completed responses',
      '50% Participation rate 70% required',
      '20 May 2026 Last assessment date maturity 2.61 Defined',
      '20 Nov 2026 Next assessment due frequency pending confirmation',
    ]);
    expect(
      [...page().querySelectorAll('ov-kpi-cards .stat')].map((stat) => stat.className),
    ).toEqual(['stat info', 'stat info', 'stat info', 'stat info', 'stat info', 'stat info']);
  });

  it('names the status in the first card as the portal does', async () => {
    await load(agileProductDashboard(), {
      model: agileModel({ statuses: [{ key: 'IN_PROGRESS', label: 'Running' }] }),
    });

    expect(cards()[0]).toContain('Running Assessment status');
  });

  it('shows the steps of the assessment with where it stands and what comes next', async () => {
    await load();

    const lifecycle = page().querySelector<HTMLElement>('.lifecycle')!;
    expect(text(lifecycle.querySelector('h2'))).toBe('Agile maturity assessment');
    expect([...lifecycle.querySelectorAll('.step .label')].map(text)).toEqual([
      'Requested (done)',
      'In progress',
      'Threshold reached',
      'Report requested',
      'Under review',
      'Completed',
    ]);
    expect(text(lifecycle.querySelector('.step[aria-current=step] .label'))).toBe('In progress');
    expect(text(lifecycle.querySelector('.lifecycle-note'))).toBe(
      'The questionnaire is open. The report can be requested once 70% of the invited people responded.',
    );
  });

  it('has the overview as its first part, as a tab with its panel', async () => {
    await load(agileProductDashboard(), { tab: 'something-else' });

    expect(PRODUCT_TABS.map((tab) => tab.label)).toEqual([
      'Overview',
      'Questionnaire',
      'Participants & responses',
      'Maturity results',
      'Reports',
      'Metrics',
      'Notifications',
    ]);
    const tabs = page().querySelector<HTMLElement>('ov-tabs')!;
    expect(tabs.getAttribute('aria-label')).toBe('Parts of the product page');
    expect([...tabs.querySelectorAll('[role=tab]')].map(text)).toEqual(
      PRODUCT_TABS.map((tab) => tab.label),
    );
    const tab = tabs.querySelector<HTMLElement>('[role=tab]')!;
    expect(text(tab)).toBe('Overview');
    expect(tab.getAttribute('aria-selected')).toBe('true');
    const panel = page().querySelector<HTMLElement>('[role=tabpanel]')!;
    expect(panel.id).toBe(tab.getAttribute('aria-controls'));
    expect(panel.getAttribute('aria-labelledby')).toBe(tab.id);
    expect([...panel.querySelectorAll('ov-agile-product-overview h2')].map(text)).toEqual([
      'Questionnaire completion',
      'Actions',
      'Current assessment',
      'Previous assessment',
      'Assessment rules',
      'Assessment history',
    ]);
    expect(page().querySelector('.read-only-view')).toBeNull();
  });

  it('shows each part of the page in the panel of its tab and reads only what that part needs', async () => {
    const dashboard = agileProductDashboard({
      ...REQUESTED,
      permissions: ['VIEW_PRODUCT', 'VIEW_RESULTS', 'VIEW_REPORTS', 'MANAGE_PARTICIPANTS'],
    });
    show({ tab: 'participants' });
    asked().flush(dashboard);
    await arrive();
    const panel = () => page().querySelector<HTMLElement>('[role=tabpanel]')!;
    http.expectOne('/api/agile/assessments/40/participants').flush([participant()]);
    await fixture.whenStable();
    expect(text(panel().querySelector('ov-agile-product-participants h2'))).toBe(
      'Participants & responses',
    );

    show({ tab: 'results' });
    await arrive();
    http.expectOne('/api/agile/assessments/40/results').flush(maturityResults());
    await fixture.whenStable();
    expect(panel().querySelector('ov-agile-product-results .overall')).not.toBeNull();

    show({ tab: 'reports' });
    await fixture.whenStable();
    expect(text(panel().querySelector('ov-agile-product-reports .report-status h2'))).toBe(
      'Report',
    );

    show({ tab: 'metrics' });
    await arrive();
    http.expectOne('/api/agile/metrics/catalogue').flush(fourMetricCatalogue());
    http.expectOne('/api/agile/products/1/metrics').flush([metricUse({ metricCode: 'M07' })]);
    await fixture.whenStable();
    expect(text(panel().querySelector('ov-agile-product-metrics .summary-text'))).toBe(
      '1 of 4 catalogue metrics implemented, 0 planned',
    );

    show({ tab: 'notifications' });
    await arrive();
    http.expectOne('/api/agile/products/1/notifications').flush([notificationView()]);
    await fixture.whenStable();
    expect(text(panel().querySelector('ov-agile-product-notifications .subject'))).toBe(
      'Agile maturity assessment of Cert Squad',
    );

    show({ tab: 'questionnaire' });
    await arrive();
    http.expectOne('/api/agile/products/1/questionnaire').flush(twoCategoryQuestionnaire());
    await fixture.whenStable();
    expect(
      [...panel().querySelectorAll('ov-agile-product-questionnaire .category-name')].map(text),
    ).toEqual(['Value Delivery', 'Team Empowerment']);
  });

  it('reads the product again after an action in a part of the page', async () => {
    show({ tab: 'participants' });
    asked().flush(
      agileProductDashboard({
        permissions: ['VIEW_PRODUCT', 'VIEW_RESULTS', 'MANAGE_PARTICIPANTS', 'SEND_REMINDERS'],
      }),
    );
    await arrive();
    http.expectOne('/api/agile/assessments/40/participants').flush([participant()]);
    await fixture.whenStable();

    buttonOf(page(), 'Remind dev.one@bbh.com').click();
    http.expectOne('/api/agile/assessments/40/reminders').flush({ reminded: 1 });
    await arrive();

    asked().flush(agileProductDashboard());
    await arrive();
    http.expectOne('/api/agile/assessments/40/participants').flush([participant({ reminders: 1 })]);
    await fixture.whenStable();
    expect(text(toast())).toContain('Reminder to dev.one@bbh.com recorded.');
  });

  it('lets an assessment be requested only when none is open and the user may, and says why not', async () => {
    await load(agileProductDashboard(), { model: agileModel() });

    expect(header().querySelector('button')).toBeNull();
    expect(request().disabled).toBe(true);
    expect(requestReason()).toBe('An assessment of CertScanner is already open.');

    buttonOf(page(), 'Refresh').click();
    fixture.detectChanges();
    asked().flush(completed());
    await fixture.whenStable();

    expect(request().disabled).toBe(false);
    expect(requestReason()).toBe(
      'Ask for a new assessment of the product. A system owner of the product starts it.',
    );

    buttonOf(page(), 'Refresh').click();
    fixture.detectChanges();
    asked().flush(completed({ permissions: ['VIEW_PRODUCT', 'VIEW_RESULTS'] }));
    await fixture.whenStable();

    expect(request().disabled).toBe(true);
    expect(requestReason()).toBe('You need the permission Request assessment for CertScanner.');
  });

  it('opens the dialog for a request, says what happens next and reads the product again', async () => {
    await load(completed());
    const open = dialogClosing(assessmentView({ stage: 'REQUESTED', status: 'REQUESTED' }));

    request().click();
    fixture.detectChanges();

    expect(open.mock.calls[0][0]).toBe(AgileRequestDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      productId: 1,
      productName: 'CertScanner',
      departmentName: 'Corporate Technology',
    });
    expect(text(toast())).toContain(
      'An assessment of CertScanner was requested. A system owner of the product starts it.',
    );

    asked().flush(
      agileProductDashboard({
        status: 'REQUESTED',
        current: assessmentView({ stage: 'REQUESTED', status: 'REQUESTED', startedAt: null }),
      }),
    );
    await fixture.whenStable();

    expect(text(header().querySelector('ov-assessment-status'))).toBe('Requested');
    expect(request().disabled).toBe(true);
    expect(requestReason()).toBe('An assessment of CertScanner is already open.');
    expect(text(page().querySelector('.lifecycle-note'))).toBe(
      'A system owner of the product starts the assessment and invites the team.',
    );
  });

  it('changes nothing when the dialog closes without a request', async () => {
    await load(completed());
    const open = dialogClosing(undefined);

    request().click();
    await fixture.whenStable();

    expect(open).toHaveBeenCalledTimes(1);
    expect(toast()).toBeNull();
    http.expectNone('/api/agile/products/1');
  });

  it('says that the product does not take part and sends who may configure to OneView Admin', async () => {
    await load(notTakingPart(), { access: agileAccess() });

    expect(text(header().querySelector('.chip'))).toBe('Does not take part');
    expect(header().querySelector('ov-assessment-status')).toBeNull();
    expect(header().querySelector('button.request')).toBeNull();
    const state = page().querySelector<HTMLElement>('.not-taking-part')!;
    expect(text(state.querySelector('h3'))).toBe('CertScanner does not take part in Agile COE');
    expect(text(state.querySelector('p'))).toBe(
      'The product has no assessment and is in no dashboard of Agile COE. An administrator sets up its team in OneView Admin and ticks "Takes part in Agile COE".',
    );
    expect(text(state.querySelector('a'))).toBe('Open OneView Admin');
    expect(state.querySelector('a')?.getAttribute('href')).toBe('/admin/agile');
    expect(page().querySelector('ov-kpi-cards')).toBeNull();
    expect(page().querySelector('.lifecycle')).toBeNull();
    expect(page().querySelector('ov-tabs')).toBeNull();
  });

  it('has no way to OneView Admin for who may not configure', async () => {
    await load(notTakingPart(), { access: departmentHeadAccess() });

    expect(text(page().querySelector('.not-taking-part h3'))).toBe(
      'CertScanner does not take part in Agile COE',
    );
    expect(page().querySelector('.not-taking-part a')).toBeNull();
  });

  it('reads the product again on Refresh and keeps the page in place meanwhile', async () => {
    await load();

    buttonOf(page(), 'Refresh').click();
    fixture.detectChanges();
    const sent = asked();

    expect(page().querySelector('ov-loading')).not.toBeNull();
    expect(page().querySelector('.level-header')).not.toBeNull();
    expect(buttonOf(page(), 'Refresh').disabled).toBe(true);

    sent.flush(completed());
    await fixture.whenStable();

    expect(page().querySelector('ov-loading')).toBeNull();
    expect(text(header().querySelector('ov-assessment-status'))).toBe('Completed');
  });

  it('reads another product and the product for another person without showing what was there before', async () => {
    await load();

    show({ productId: 6 });
    const other = asked(6);
    expect(page().querySelector('.level-header')).toBeNull();
    other.flush(
      agileProductDashboard({
        product: { ...agileProductDashboard().product, productId: 6, name: 'Ledger', code: 'LEDG' },
      }),
    );
    await fixture.whenStable();
    expect(text(header().querySelector('h2'))).toBe('Ledger LEDG');

    TestBed.inject(AgileViewer).view('sam.owner@bbh.com');
    fixture.detectChanges();
    const viewed = asked(6);
    expect(page().querySelector('.level-header')).toBeNull();
    viewed.flush(completed());
    await fixture.whenStable();
    expect(text(header().querySelector('ov-assessment-status'))).toBe('Completed');
  });

  it('says that the user has no access when the portal refuses, in the words of the portal', async () => {
    await refuse(
      403,
      {
        title: 'Forbidden',
        status: 403,
        detail: 'You need the permission View product for CertScanner.',
      },
      departmentHeadAccess({
        roles: [
          { ...departmentHeadAccess().roles[0], departmentId: 5, departmentName: 'Fund Services' },
        ],
      }),
    );

    expect(text(page().querySelector('ov-agile-no-access h3'))).toBe('You do not have access');
    expect(text(page().querySelector('ov-agile-no-access .reason'))).toBe(
      'You need the permission View product for CertScanner.',
    );
    expect(page().querySelector('.toolbar')).toBeNull();
    expect(page().querySelector('ov-load-error')).toBeNull();

    buttonOf(page(), 'Department Fund Services').click();
    expect(context.scope()).toEqual({ departmentId: 5, productId: null });
  });

  it('says that the product is not in Agile COE when the portal does not know it', async () => {
    await refuse(404, { title: 'Not Found', status: 404, detail: 'No product 1.' });

    expect(text(page().querySelector('.not-found h3'))).toBe('This product is not in Agile COE');
    expect(text(page().querySelector('.not-found p'))).toBe(
      'OneView has no product with this number. Choose another product in the bar above.',
    );
    expect(page().querySelector('.toolbar')).toBeNull();
    expect(page().querySelector('ov-load-error')).toBeNull();
  });

  it('says what went wrong when the product cannot be read and reads it again on request', async () => {
    await refuse(500, { title: 'Internal Server Error', status: 500 });

    expect(text(page().querySelector('ov-load-error .banner-text'))).toContain(
      'The product could not be loaded.',
    );

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    asked().flush(agileProductDashboard());
    await fixture.whenStable();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(text(header().querySelector('h2'))).toBe('CertScanner CERT');
  });
});

describe('AgileProduct in the address', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;
  const arrived = () => new Promise<void>((resolve) => setTimeout(resolve));

  beforeEach(async () => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter(
          [{ path: 'agile', component: AgileProduct, data: { productId: 1 } }],
          withComponentInputBinding(),
        ),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create('/agile?tab=overview&period=2026-H1');
    http.expectOne('/api/agile/products/1').flush(agileProductDashboard(REQUESTED));
    await harness.fixture.whenStable();
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  it('keeps the part of the page in the address, and the first part needs none', async () => {
    const tabs = harness.fixture.debugElement.query(By.directive(OvTabs));
    const url = () => TestBed.inject(Router).url;

    tabs.triggerEventHandler('selectedChange', 'results');
    await arrived();
    harness.detectChanges();
    await arrived();
    expect(url()).toBe('/agile?tab=results&period=2026-H1');
    http.expectOne('/api/agile/assessments/40/results').flush(maturityResults());
    await harness.fixture.whenStable();
    const selected = () =>
      [...(harness.routeNativeElement as HTMLElement).querySelectorAll('[role=tab]')]
        .filter((tab) => tab.getAttribute('aria-selected') === 'true')
        .map(text);
    expect(selected()).toEqual(['Maturity results']);
    expect(
      (harness.routeNativeElement as HTMLElement).querySelector('ov-agile-product-results'),
    ).not.toBeNull();

    tabs.triggerEventHandler('selectedChange', 'overview');
    await harness.fixture.whenStable();
    expect(url()).toBe('/agile?period=2026-H1');
    expect(selected()).toEqual(['Overview']);
  });

  it('opens an earlier assessment read-only from the history, keeps it in the address and goes back', async () => {
    const url = () => TestBed.inject(Router).url;
    const page = () => harness.routeNativeElement as HTMLElement;

    buttonOf(page(), 'Open the assessment requested on 4 May 2026').click();
    await harness.fixture.whenStable();

    expect(url()).toBe('/agile?tab=overview&period=2026-H1&assessment=31');
    const banner = page().querySelector<HTMLElement>('.read-only-view')!;
    expect(text(banner.querySelector('.banner-text'))).toBe(
      'You are looking at the assessment requested on 4 May 2026, completed on 20 May 2026. It is shown read-only; nothing can be changed in it.',
    );
    expect(page().querySelector('.actions-card')).toBeNull();
    expect(text(page().querySelector('.assessment h2'))).toBe('Assessment requested on 4 May 2026');

    buttonOf(page(), 'Back to the current assessment').click();
    await harness.fixture.whenStable();

    expect(url()).toBe('/agile?tab=overview&period=2026-H1');
    expect(page().querySelector('.read-only-view')).toBeNull();
    expect(page().querySelector('.actions-card')).not.toBeNull();
  });

  it('shows the current assessment when the address names one the product does not have', async () => {
    await harness.navigateByUrl('/agile?assessment=40');
    await harness.fixture.whenStable();
    const page = harness.routeNativeElement as HTMLElement;

    expect(page.querySelector('.read-only-view')).toBeNull();
    expect(text(page.querySelector('.assessment h2'))).toBe('Current assessment');
  });
});

describe('viewedAssessment', () => {
  it('is an earlier assessment of the history, never the current one', () => {
    const dashboard = agileProductDashboard();

    expect(viewedAssessment(dashboard, 31)).toEqual(completedAssessment());
    expect(viewedAssessment(dashboard, 40)).toBeNull();
    expect(viewedAssessment(dashboard, 99)).toBeNull();
    expect(viewedAssessment(dashboard, null)).toBeNull();
  });

  it('says which assessment is shown read-only', () => {
    expect(
      viewedText(assessmentView({ stage: 'CANCELLED', cancelledAt: '2026-11-09T12:00:00Z' })),
    ).toBe(
      'You are looking at the assessment requested on 2 Nov 2026, cancelled on 9 Nov 2026. It is shown read-only; nothing can be changed in it.',
    );
    expect(viewedText(assessmentView())).toBe(
      'You are looking at the assessment requested on 2 Nov 2026. It is shown read-only; nothing can be changed in it.',
    );
  });
});

describe('statusCard', () => {
  it('shows the status of the product with the days left of an assessment that waits for responses', () => {
    expect(statusCard(agileProductDashboard(), null, NOW)).toEqual({
      label: 'Assessment status',
      value: 'In progress',
      hint: '8 days to the deadline, 18 Nov 2026',
      tone: 'info',
    });
    expect(
      statusCard(
        agileProductDashboard({
          status: 'REQUESTED',
          current: assessmentView({ stage: 'REQUESTED', status: 'REQUESTED', dueOn: '2026-11-11' }),
        }),
        null,
        NOW,
      ),
    ).toMatchObject({ value: 'Requested', hint: '1 day to the deadline, 11 Nov 2026' });
    expect(statusCard(agileProductDashboard(), null, new Date(2026, 10, 18, 23, 59))).toMatchObject(
      { hint: 'the deadline is today, 18 Nov 2026' },
    );
  });

  it('says that the deadline has passed', () => {
    expect(
      statusCard(agileProductDashboard({ status: 'OVERDUE' }), null, new Date(2026, 10, 19)),
    ).toEqual({
      label: 'Assessment status',
      value: 'Overdue',
      hint: 'the deadline 18 Nov 2026 has passed',
      tone: 'danger',
    });
  });

  it('names no deadline once nothing waits for responses, and none without an assessment', () => {
    expect(
      statusCard(
        agileProductDashboard({
          status: 'UNDER_REVIEW',
          current: assessmentView({ stage: 'UNDER_REVIEW', status: 'UNDER_REVIEW' }),
        }),
        null,
        NOW,
      ),
    ).toEqual({ label: 'Assessment status', value: 'Under review', tone: 'info' });
    expect(statusCard(completed(), null, NOW)).toEqual({
      label: 'Assessment status',
      value: 'Completed',
      tone: 'success',
    });
    expect(
      statusCard(agileProductDashboard({ current: assessmentView({ dueOn: null }) }), null, NOW),
    ).toEqual({ label: 'Assessment status', value: 'In progress', tone: 'info' });
    expect(
      statusCard(agileProductDashboard({ status: 'NOT_STARTED', current: null }), null, NOW),
    ).toEqual({ label: 'Assessment status', value: 'Not started', tone: 'neutral' });
  });

  it('takes the name of the status from the portal', () => {
    expect(
      statusCard(
        agileProductDashboard({ status: 'READY_FOR_REVIEW' }),
        agileModel({ statuses: [{ key: 'READY_FOR_REVIEW', label: 'Ready for the coach' }] }),
        NOW,
      ),
    ).toMatchObject({ value: 'Ready for the coach', tone: 'warning' });
  });
});

describe('lastAssessmentCard', () => {
  it('shows the day the newest completed assessment was completed, with its maturity', () => {
    expect(lastAssessmentCard(agileProductDashboard())).toEqual({
      label: 'Last assessment date',
      value: '20 May 2026',
      hint: 'maturity 2.61 Defined',
    });
    expect(
      lastAssessmentCard(
        completed({
          current: completedAssessment({ completedAt: '2026-11-08T10:00:00Z', overallScore: 3.1 }),
          history: [
            completedAssessment({ completedAt: '2026-11-08T10:00:00Z', overallScore: 3.1 }),
            completedAssessment({ id: 12 }),
          ],
        }),
      ),
    ).toMatchObject({ value: '8 Nov 2026', hint: 'maturity 3.10 Defined' });
  });

  it('leaves out assessments that were cancelled or are still open', () => {
    expect(
      lastAssessmentCard(
        agileProductDashboard({
          history: [
            assessmentView(),
            assessmentView({ id: 35, stage: 'CANCELLED', cancelledAt: '2026-08-01T09:00:00Z' }),
          ],
        }),
      ),
    ).toEqual({
      label: 'Last assessment date',
      value: '–',
      hint: 'no assessment completed yet',
    });
    expect(lastAssessmentCard(agileProductDashboard({ current: null, history: [] })).value).toBe(
      '–',
    );
  });
});

describe('nextDueCard', () => {
  it('shows when the next assessment is due and how the day is found', () => {
    expect(
      nextDueCard(
        completed({
          nextAssessmentDueOn: '2026-11-20',
          settings: { ...agileProductDashboard().settings, validityConfirmed: true },
        }),
        NOW,
      ),
    ).toEqual({
      label: 'Next assessment due',
      value: '20 Nov 2026',
      hint: '6 months after the last one',
      tone: 'info',
    });
    expect(nextDueCard(agileProductDashboard(), NOW)).toMatchObject({
      value: '20 Nov 2026',
      hint: 'frequency pending confirmation',
    });
  });

  it('marks a next assessment that is overdue and says when there is none yet', () => {
    expect(nextDueCard(completed({ nextAssessmentDueOn: '2026-11-09' }), NOW)).toMatchObject({
      value: '9 Nov 2026',
      tone: 'danger',
    });
    expect(
      nextDueCard(agileProductDashboard({ current: null, nextAssessmentDueOn: null }), NOW),
    ).toEqual({
      label: 'Next assessment due',
      value: '–',
      hint: 'after the first completed assessment',
      tone: 'info',
    });
  });
});

describe('summaryCards', () => {
  it('has the six cards of the product: status, invited, responses, rate, last and next assessment', () => {
    expect(summaryCards(agileProductDashboard(), null, NOW).map((card) => card.label)).toEqual([
      'Assessment status',
      'Invited participants',
      'Completed responses',
      'Participation rate',
      'Last assessment date',
      'Next assessment due',
    ]);
  });

  it('counts the invited and the responses of the current assessment against its threshold', () => {
    expect(summaryCards(agileProductDashboard(), null, NOW).slice(1, 4)).toEqual([
      { label: 'Invited participants', value: '10' },
      { label: 'Completed responses', value: '5' },
      { label: 'Participation rate', value: '50%', hint: '70% required', tone: 'info' },
    ]);
    expect(
      summaryCards(
        completed({
          current: completedAssessment({ thresholdPercent: 60, participationRate: 83.33 }),
        }),
        null,
        NOW,
      )[3],
    ).toEqual({
      label: 'Participation rate',
      value: '83.3%',
      hint: '60% required',
      tone: 'success',
    });
  });

  it('shows nothing invited and the threshold of the settings without an assessment', () => {
    const cards = summaryCards(
      agileProductDashboard({
        status: 'NOT_STARTED',
        current: null,
        history: [],
        nextAssessmentDueOn: null,
        settings: { ...agileProductDashboard().settings, participationThreshold: 75 },
      }),
      null,
      NOW,
    );

    expect(cards.map((card) => card.value)).toEqual(['Not started', '0', '0', '–', '–', '–']);
    expect(cards[3].hint).toBe('75% required');
  });
});

describe('lifecycleNote', () => {
  const note = (overrides: Partial<AgileProductDashboard>) =>
    lifecycleNote(agileProductDashboard(overrides));

  it('says what comes next at every step', () => {
    expect(note({ current: null, status: 'NOT_STARTED' })).toBe(
      'No assessment yet: the steps start when an assessment is requested.',
    );
    expect(note({ current: assessmentView({ stage: 'REQUESTED' }), status: 'REQUESTED' })).toBe(
      'A system owner of the product starts the assessment and invites the team.',
    );
    expect(note({ current: assessmentView({ thresholdPercent: 60 }) })).toBe(
      'The questionnaire is open. The report can be requested once 60% of the invited people responded.',
    );
    expect(
      note({ current: assessmentView({ thresholdReached: true }), status: 'READY_FOR_REVIEW' }),
    ).toBe(
      'Enough people responded: the report can be requested from the agile coaches. Results are shown once it is requested.',
    );
    expect(
      note({
        current: assessmentView({ invited: 2, responded: 2, thresholdReached: true }),
        status: 'IN_PROGRESS',
      }),
    ).toBe(
      "The questionnaire is open. At least 3 responses are required to request a report, so that no single person's answers can be read.",
    );
    expect(
      note({ current: assessmentView({ stage: 'REPORT_REQUESTED' }), status: 'REPORT_REQUESTED' }),
    ).toBe('The report is requested. An agile coach takes the assessment into review.');
    expect(
      note({ current: assessmentView({ stage: 'UNDER_REVIEW' }), status: 'UNDER_REVIEW' }),
    ).toBe('An agile coach reviews the assessment and uploads the final report.');
    expect(note({ current: completedAssessment(), status: 'COMPLETED' })).toBe(
      'The final report is uploaded and the assessment is completed.',
    );
  });

  it('says why an assessment is overdue', () => {
    expect(note({ status: 'OVERDUE' })).toBe(
      'The assessment is overdue: its deadline was 18 Nov 2026.',
    );
    expect(note({ current: completedAssessment(), status: 'OVERDUE' })).toBe(
      'The assessment is overdue: it was valid until 20 Nov 2026. Request a new one.',
    );
  });
});
