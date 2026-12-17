import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import {
  CONTEXT_APPLICATION_KEY,
  CONTEXT_DEPARTMENT_KEY,
  OneViewContext,
} from '@common/context/oneview-context';
import {
  buttonOf,
  choose,
  gridRows,
  optionsOf,
  selectOf,
  settleGrid,
  text,
} from '@common/testing/dom';
import { AGILE_MATURITY } from '../core/sections';
import {
  agileAccess,
  agileDepartmentDashboard,
  agileExecutiveDashboard,
  agileModel,
  agileProductDashboard,
  departmentHeadAccess,
} from '../testing/fixtures';
import { AgileAccess } from './agile-models';
import { AgileOverviewPage } from './agile-overview';
import { AGILE_VIEW_AS_KEY, VIEW_AS_HEADER, agileViewAsInterceptor } from './agile-viewer';

describe('AgileOverviewPage', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;
  let context: OneViewContext;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([agileViewAsInterceptor])),
        provideHttpClientTesting(),
        provideRouter(
          [{ path: 'agile', component: AgileOverviewPage }],
          withComponentInputBinding(),
        ),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    context = TestBed.inject(OneViewContext);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => harness.routeNativeElement as HTMLElement;
  const crumbs = () =>
    [...page().querySelectorAll('.breadcrumb .crumb, .breadcrumb .here')].map(text);
  const settle = () => harness.fixture.whenStable();
  const viewAs = () => page().querySelector<HTMLSelectElement>('ov-agile-view-as select')!;
  const dashboard = (): TestRequest =>
    http.expectOne((request) => request.url === '/api/agile/dashboard');
  const department = (id = 3): TestRequest =>
    http.expectOne((request) => request.url === `/api/agile/dashboard/departments/${id}`);
  const product = (id = 1): TestRequest => http.expectOne(`/api/agile/products/${id}`);
  const viewedAs = (request: TestRequest) => request.request.headers.get(VIEW_AS_HEADER);

  async function open(url = '/agile') {
    harness = await RouterTestingHarness.create(url);
    harness.detectChanges();
  }

  const arrived = () => new Promise<void>((resolve) => setTimeout(resolve));

  async function answerAccess(access: AgileAccess = agileAccess()) {
    const request = http.expectOne('/api/agile/access');
    request.flush(access);
    await arrived();
    harness.detectChanges();
    return request;
  }

  async function start(url = '/agile', access: AgileAccess = agileAccess()) {
    await open(url);
    http.expectOne('/api/agile/model').flush(agileModel());
    await answerAccess(access);
  }

  function loadLists() {
    context.refresh();
    http.expectOne('/api/departments').flush([
      { id: 3, name: 'Corporate Technology' },
      { id: 5, name: 'Fund Services' },
    ]);
    http.expectOne('/api/products').flush([
      {
        id: 1,
        code: 'CERT',
        name: 'CertScanner',
        departmentId: 3,
        departmentName: 'Corporate Technology',
      },
    ]);
  }

  it('is headed Agile COE with its subtitle and what the area is for', async () => {
    await start();
    dashboard().flush(agileExecutiveDashboard());
    await settle();

    expect(text(page().querySelector('h1'))).toBe('Agile COE');
    expect(text(page().querySelector('h1 + .page-subtitle'))).toBe('Agile Maturity Overview');
    expect(text(page().querySelector('.page-description'))).toBe(AGILE_MATURITY.description);
    expect(text(page().querySelector('.page-header a'))).toBe('Set up in OneView Admin');
    expect(page().querySelector('.page-header a')?.getAttribute('href')).toBe('/admin/agile');
  });

  it('waits for the access of the user before it asks for any figures', async () => {
    await open();

    expect(page().querySelector('ov-loading')).not.toBeNull();
    expect(page().querySelector('ov-agile-executive')).toBeNull();
    expect(page().querySelector('ov-agile-view-as .view-as')).toBeNull();
    expect(page().querySelector('.page-header a')).toBeNull();
    http.expectNone((request) => request.url === '/api/agile/dashboard');

    http.expectOne('/api/agile/model').flush(agileModel());
    await answerAccess();

    expect(page().querySelector('ov-agile-executive')).not.toBeNull();
    dashboard().flush(agileExecutiveDashboard());
    await settle();
  });

  it('shows all departments when nothing is chosen in the bar', async () => {
    await start();
    dashboard().flush(agileExecutiveDashboard());
    await settle();
    await settleGrid();

    expect(page().querySelector('ov-agile-executive')).not.toBeNull();
    expect(page().querySelector('ov-agile-department')).toBeNull();
    expect(page().querySelector('ov-agile-product')).toBeNull();
    expect(crumbs()).toEqual(['Agile COE']);
    expect(gridRows(page())).toHaveLength(3);
  });

  it('follows the bar down to a department and to a product, and back up', async () => {
    loadLists();
    await start();
    dashboard().flush(agileExecutiveDashboard());
    await settle();
    await settleGrid();

    buttonOf(page(), 'Open the dashboard of Corporate Technology').click();
    harness.detectChanges();
    department().flush(agileDepartmentDashboard());
    await settle();
    await settleGrid();

    expect(page().querySelector('ov-agile-executive')).toBeNull();
    expect(page().querySelector('ov-agile-department')).not.toBeNull();
    expect(crumbs()).toEqual(['Agile COE', 'Corporate Technology']);
    expect(text(page().querySelector('h1'))).toBe('Agile COE');

    buttonOf(page(), 'Open the assessment of CertScanner').click();
    harness.detectChanges();
    product().flush(agileProductDashboard());
    await settle();

    expect(page().querySelector('ov-agile-department')).toBeNull();
    expect(page().querySelector('ov-agile-product')).not.toBeNull();
    expect(crumbs()).toEqual(['Agile COE', 'Corporate Technology', 'CertScanner']);

    buttonOf(page().querySelector('.breadcrumb')!, 'Agile COE').click();
    harness.detectChanges();
    dashboard().flush(agileExecutiveDashboard());
    await settle();

    expect(page().querySelector('ov-agile-executive')).not.toBeNull();
    expect(page().querySelector('ov-agile-product')).toBeNull();
    expect(context.scope()).toEqual({ departmentId: null, productId: null });
  });

  it('names the levels department and product before the bar knows their names', async () => {
    context.choose(3, 1);
    await start();
    product().flush(agileProductDashboard());
    await settle();

    expect(crumbs()).toEqual(['Agile COE', 'Department', 'Product']);
  });

  it('hands the filters of the address to the page of all departments', async () => {
    await start('/agile?pillar=%20Fund%20Services%20%26%20ETF%20&period=2026-H1&status=OVERDUE');
    const request = dashboard();

    expect(request.request.params.get('pillar')).toBe('Fund Services & ETF');
    expect(request.request.params.get('period')).toBe('2026-H1');
    expect(request.request.params.get('status')).toBe('OVERDUE');
    request.flush(agileExecutiveDashboard({ period: '2026-H1' }));
    await settle();

    expect(selectOf(page(), 'Assessment status').value).toBe('OVERDUE');
  });

  it('ignores a period or a status in the address that Agile COE does not know', async () => {
    await start('/agile?period=last-year&status=LOST&pillar=%20');
    const request = dashboard();

    expect(request.request.params.keys()).toEqual([]);
    request.flush(agileExecutiveDashboard());
    await settle();

    expect(selectOf(page(), 'Assessment period').value).toBe('LATEST');
    expect(selectOf(page(), 'Assessment status').value).toBe('');
  });

  it('hands the period and the status to the page of a department and writes a change to the address', async () => {
    context.choose(3);
    await start('/agile?period=2026-H2&status=COMPLETED&pillar=Other');
    const request = department();

    expect(request.request.params.keys().sort()).toEqual(['period', 'status']);
    expect(request.request.params.get('period')).toBe('2026-H2');
    expect(request.request.params.get('status')).toBe('COMPLETED');
    request.flush(agileDepartmentDashboard({ period: '2026-H2' }));
    await settle();

    choose(selectOf(page(), 'Assessment status'), 'All statuses');
    await arrived();
    harness.detectChanges();

    expect(TestBed.inject(Router).url).toBe('/agile?period=2026-H2&pillar=Other');
    const next = department();
    expect(next.request.params.keys()).toEqual(['period']);
    next.flush(agileDepartmentDashboard({ period: '2026-H2' }));
    await settle();
  });

  it('lets the administrator view Agile COE as a person and reads everything again with their roles', async () => {
    await start();
    const mine = dashboard();
    expect(viewedAs(mine)).toBeNull();
    mine.flush(agileExecutiveDashboard());
    await settle();

    expect(optionsOf(viewAs())).toEqual([
      'Administrator (yourself)',
      'ann.lee@bbh.com',
      'joe.coach@bbh.com',
      'sam.owner@bbh.com',
    ]);
    expect(text(page().querySelector('ov-agile-view-as .sentence'))).toBe(
      'OneView has no sign-in yet. Choose a person to see Agile COE with their roles.',
    );

    choose(viewAs(), 'ann.lee@bbh.com');
    harness.detectChanges();

    expect(sessionStorage.getItem(AGILE_VIEW_AS_KEY)).toBe('ann.lee@bbh.com');
    const refused = dashboard();
    expect(viewedAs(refused)).toBe('ann.lee@bbh.com');
    refused.flush(
      {
        title: 'Forbidden',
        status: 403,
        detail: 'You need the permission View executive dashboard.',
      },
      { status: 403, statusText: 'Forbidden' },
    );
    const access = await answerAccess(departmentHeadAccess());
    expect(viewedAs(access)).toBe('ann.lee@bbh.com');
    await settle();

    expect(text(page().querySelector('ov-agile-no-access h3'))).toBe('You do not have access');
    expect(text(page().querySelector('ov-agile-no-access .reason'))).toBe(
      'You need the permission View executive dashboard.',
    );
    expect([...page().querySelectorAll('ov-agile-view-as .roles .chip')].map(text)).toEqual([
      'Department head · Corporate Technology',
    ]);
    expect(page().querySelector('.page-header a')).toBeNull();
    expect(viewAs().value).toBe('ann.lee@bbh.com');

    buttonOf(page(), 'Department Corporate Technology').click();
    harness.detectChanges();
    const allowed = department();
    expect(viewedAs(allowed)).toBe('ann.lee@bbh.com');
    allowed.flush(agileDepartmentDashboard());
    await settle();

    expect(page().querySelector('ov-agile-department .level-header')).not.toBeNull();

    buttonOf(page(), 'Back to administrator').click();
    harness.detectChanges();

    expect(sessionStorage.getItem(AGILE_VIEW_AS_KEY)).toBeNull();
    const back = department();
    expect(viewedAs(back)).toBeNull();
    back.flush(agileDepartmentDashboard());
    expect(viewedAs(await answerAccess())).toBeNull();
    await settle();

    expect(viewAs().value).toBe('');
    expect(text(page().querySelector('.page-header a'))).toBe('Set up in OneView Admin');
  });

  it('views as the person remembered for this browser session', async () => {
    sessionStorage.setItem(AGILE_VIEW_AS_KEY, 'ann.lee@bbh.com');
    context.choose(3);
    await open();
    http.expectOne('/api/agile/model').flush(agileModel());
    const access = await answerAccess(departmentHeadAccess());

    expect(viewedAs(access)).toBe('ann.lee@bbh.com');
    const request = department();
    expect(viewedAs(request)).toBe('ann.lee@bbh.com');
    request.flush(agileDepartmentDashboard());
    await settle();

    expect(viewAs().value).toBe('ann.lee@bbh.com');
    expect(buttonOf(page(), 'Back to administrator')).toBeDefined();
  });

  it('has no bar to view as a person and no way to OneView Admin for who is not the administrator', async () => {
    context.choose(3);
    await start('/agile', departmentHeadAccess({ viewingAs: null, people: [] }));
    department().flush(agileDepartmentDashboard());
    await settle();

    expect(page().querySelector('ov-agile-view-as .view-as')).toBeNull();
    expect(page().querySelector('.page-header a')).toBeNull();
    expect(page().querySelector('ov-agile-department .level-header')).not.toBeNull();
  });

  it('says what went wrong when the access cannot be read and reads it again on request', async () => {
    await open();
    http.expectOne('/api/agile/model').flush(agileModel());
    http
      .expectOne('/api/agile/access')
      .flush({ title: 'Bad Gateway', status: 502 }, { status: 502, statusText: 'Bad Gateway' });
    await settle();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toContain(
      'Your access to Agile COE could not be loaded.',
    );
    expect(page().querySelector('ov-agile-executive')).toBeNull();

    buttonOf(page(), 'Try again').click();
    harness.detectChanges();
    await answerAccess();
    dashboard().flush(agileExecutiveDashboard());
    await settle();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(page().querySelector('ov-agile-executive ov-kpi-cards')).not.toBeNull();
  });

  it('works with the labels of its own when the model cannot be read', async () => {
    context.choose(3, 1);
    await open();
    http
      .expectOne('/api/agile/model')
      .flush({ title: 'Bad Gateway', status: 502 }, { status: 502, statusText: 'Bad Gateway' });
    await answerAccess();
    product().flush(agileProductDashboard());
    await settle();

    expect(text(page().querySelector('ov-agile-product ov-assessment-status'))).toBe('In progress');
    expect(page().querySelector('ov-load-error')).toBeNull();
  });
});
