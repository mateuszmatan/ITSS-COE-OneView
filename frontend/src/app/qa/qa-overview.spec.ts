import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import {
  CONTEXT_APPLICATION_KEY,
  CONTEXT_DEPARTMENT_KEY,
  OneViewContext,
} from '@common/context/oneview-context';
import { buttonOf, choose, gridRows, selectOf, text } from '@common/testing/dom';
import { QA_METRICS } from '../core/sections';
import {
  qualityApplication,
  qualityApplicationDashboard,
  qualityBusinessServiceDashboard,
  qualityBusinessServiceRow,
  qualityDashboard,
} from '../testing/fixtures';
import { QaOverviewPage } from './qa-overview';

describe('QaOverviewPage', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;
  let context: OneViewContext;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'qa', component: QaOverviewPage }], withComponentInputBinding()),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    context = TestBed.inject(OneViewContext);
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => harness.routeNativeElement as HTMLElement;
  const crumbs = () =>
    [...page().querySelectorAll('.breadcrumb .crumb, .breadcrumb .here')].map(text);
  const settle = () => harness.fixture.whenStable();
  const navigated = () => new Promise<void>((resolve) => setTimeout(resolve));

  async function open(url = '/qa') {
    harness = await RouterTestingHarness.create(url);
    harness.detectChanges();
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

  async function answerAll(url = '/api/qa/dashboard?range=30d') {
    http.expectOne(url).flush(qualityDashboard());
    await settle();
  }

  it('is headed QM Metrics with its subtitle and what the area is for', async () => {
    await open();
    await answerAll();

    expect(text(page().querySelector('h1'))).toBe('QM Metrics');
    expect(text(page().querySelector('h1 + .page-subtitle'))).toBe('Quality Management Overview');
    expect(text(page().querySelector('.page-description'))).toBe(QA_METRICS.description);
    expect(page().querySelector('.page-header a')?.getAttribute('href')).toBe('/admin/qa');
    expect(text(page().querySelector('.page-header a'))).toBe('Set up in OneView Admin');
  });

  it('shows all business services when nothing is chosen in the bar', async () => {
    await open();
    await answerAll();

    expect(page().querySelector('ov-qa-all')).not.toBeNull();
    expect(page().querySelector('ov-qa-business-service')).toBeNull();
    expect(page().querySelector('ov-qa-application')).toBeNull();
    expect(crumbs()).toEqual(['QM Metrics']);
    expect(gridRows(page())).toHaveLength(3);
  });

  it('follows the bar down to a business service and to an application, and back up', async () => {
    loadLists();
    await open();
    await answerAll();

    buttonOf(page(), 'Open the dashboard of Corporate Technology').click();
    harness.detectChanges();
    http
      .expectOne('/api/qa/dashboard/business-services/3?range=30d')
      .flush(qualityBusinessServiceDashboard());
    await settle();

    expect(page().querySelector('ov-qa-all')).toBeNull();
    expect(page().querySelector('ov-qa-business-service')).not.toBeNull();
    expect(crumbs()).toEqual(['QM Metrics', 'Corporate Technology']);
    expect(text(page().querySelector('h1'))).toBe('QM Metrics');

    buttonOf(page(), 'Open the dashboard of CertScanner').click();
    harness.detectChanges();
    http
      .expectOne('/api/qa/dashboard/applications/1?range=30d')
      .flush(qualityApplicationDashboard());
    http.expectOne('/api/qa/applications').flush([qualityApplication()]);
    await settle();

    expect(page().querySelector('ov-qa-business-service')).toBeNull();
    expect(page().querySelector('ov-qa-application')).not.toBeNull();
    expect(crumbs()).toEqual(['QM Metrics', 'Corporate Technology', 'CertScanner']);
    expect(text(page().querySelector('.breadcrumb [aria-current=page]'))).toBe('CertScanner');

    buttonOf(page().querySelector('.breadcrumb')!, 'Corporate Technology').click();
    harness.detectChanges();
    http
      .expectOne('/api/qa/dashboard/business-services/3?range=30d')
      .flush(qualityBusinessServiceDashboard());
    await settle();

    expect(context.scope()).toEqual({ departmentId: 3, productId: null });
    expect(page().querySelector('ov-qa-business-service')).not.toBeNull();

    buttonOf(page().querySelector('.breadcrumb')!, 'QM Metrics').click();
    harness.detectChanges();
    await answerAll();

    expect(context.scope()).toEqual({ departmentId: null, productId: null });
    expect(page().querySelector('ov-qa-all')).not.toBeNull();
  });

  it('opens on the level of what the bar already holds', async () => {
    context.choose(3, 1);
    await open();
    http
      .expectOne('/api/qa/dashboard/applications/1?range=30d')
      .flush(qualityApplicationDashboard());
    http.expectOne('/api/qa/applications').flush([qualityApplication()]);
    await settle();

    expect(page().querySelector('ov-qa-application')).not.toBeNull();
    expect(text(page().querySelector('.level-header h2'))).toBe('CertScanner CERT');
    expect(crumbs()).toEqual(['QM Metrics', 'Business service', 'Application']);
  });

  it('takes the time period from the address and writes the chosen one back to it', async () => {
    await open('/qa?range=90d');
    await answerAll('/api/qa/dashboard?range=90d');

    expect(text(page().querySelector('button[role=radio][aria-checked=true]'))).toBe('90 days');

    buttonOf(page(), '7 days').click();
    await navigated();
    harness.detectChanges();
    await answerAll('/api/qa/dashboard?range=7d');

    expect(TestBed.inject(Router).url).toBe('/qa?range=7d');
    expect(text(page().querySelector('button[role=radio][aria-checked=true]'))).toBe('7 days');
  });

  it('keeps the time period when the level changes', async () => {
    await open('/qa?range=180d');
    await answerAll('/api/qa/dashboard?range=180d');

    context.choose(5);
    harness.detectChanges();
    http
      .expectOne('/api/qa/dashboard/business-services/5?range=180d')
      .flush(qualityBusinessServiceDashboard({ range: '180d' }));
    await settle();

    expect(text(page().querySelector('button[role=radio][aria-checked=true]'))).toBe('180 days');
    expect(TestBed.inject(Router).url).toBe('/qa?range=180d');
  });

  it('reads 30 days for a period it does not know', async () => {
    await open('/qa?range=14d');
    await answerAll('/api/qa/dashboard?range=30d');

    expect(text(page().querySelector('button[role=radio][aria-checked=true]'))).toBe('30 days');
  });

  it('remembers the line of business while a business service is open', async () => {
    await open();
    await answerAll();

    choose(selectOf(page(), 'Line of business (LOB)'), 'Technology');
    harness.detectChanges();
    http
      .expectOne('/api/qa/dashboard?range=30d&lineOfBusiness=Technology')
      .flush(qualityDashboard({ businessServices: [qualityBusinessServiceRow()] }));
    await settle();

    context.choose(3);
    harness.detectChanges();
    http
      .expectOne('/api/qa/dashboard/business-services/3?range=30d')
      .flush(qualityBusinessServiceDashboard());
    await settle();

    context.choose(null);
    harness.detectChanges();
    http
      .expectOne('/api/qa/dashboard?range=30d&lineOfBusiness=Technology')
      .flush(qualityDashboard({ businessServices: [qualityBusinessServiceRow()] }));
    await settle();

    expect(text(selectOf(page(), 'Line of business (LOB)').selectedOptions[0])).toBe('Technology');
    expect(gridRows(page())).toHaveLength(1);
  });
});
