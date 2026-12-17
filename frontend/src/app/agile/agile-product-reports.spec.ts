import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { formatDate } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import type { Mock } from 'vitest';
import { buttonOf, text, toast } from '@common/testing/dom';
import {
  agileModel,
  agileProductDashboard,
  assessmentView,
  completedAssessment,
  reportView,
} from '../testing/fixtures';
import { AgilePermission, AgileProductDashboard, AssessmentView } from './agile-models';
import {
  AgileProductReports,
  NOT_PDF,
  coachText,
  newestFirst,
  requestedByText,
  reviewerText,
  validityNote,
} from './agile-product-reports';
import { reportAction } from './agile-product-rules';
import { AgileReportRequestDialog } from './agile-report-request-dialog';
import { AgileUploadDialog } from './agile-upload-dialog';

const COACH: AgilePermission[] = [
  'VIEW_PRODUCT',
  'VIEW_RESULTS',
  'VIEW_REPORTS',
  'REVIEW_ASSESSMENT',
];
const requested = (overrides: Partial<AssessmentView> = {}) =>
  assessmentView({
    stage: 'REPORT_REQUESTED',
    status: 'REPORT_REQUESTED',
    thresholdReached: true,
    reportRequestedAt: '2026-11-12T08:15:00Z',
    reportRequestedBy: 'sam.owner@bbh.com',
    reportRecipient: 'joe.coach@bbh.com',
    reportNote: 'Please look at testing first.',
    resultsVisible: true,
    version: 3,
    ...overrides,
  });
const completed = () => completedAssessment({ id: 40, reports: 2, reportNote: null });
const versions = () => [
  reportView({ id: 71, assessmentId: 40 }),
  reportView({
    id: 72,
    assessmentId: 40,
    fileName: 'Cert Squad - final report v2.pdf',
    size: 2 * 1024 * 1024,
    note: 'Typos fixed.',
    uploadedAt: '2026-05-22T09:00:00Z',
  }),
];

describe('AgileProductReports', () => {
  let fixture: ComponentFixture<AgileProductReports>;
  let http: HttpTestingController;
  let changed: Mock<() => void>;
  const original = { createObjectURL: URL.createObjectURL, revokeObjectURL: URL.revokeObjectURL };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileProductReports);
    changed = vi.fn<() => void>();
    fixture.componentInstance.changed.subscribe(changed);
    Object.assign(URL, { createObjectURL: vi.fn(() => 'blob:report'), revokeObjectURL: vi.fn() });
  });

  afterEach(() => {
    http.verify();
    vi.restoreAllMocks();
    Object.assign(URL, original);
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const rows = (card: string) => {
    const list = page().querySelector(`${card} dl.rows`);
    return list
      ? [...list.querySelectorAll('dt')].map((term) => [text(term), text(term.nextElementSibling)])
      : [];
  };
  const action = (key: string) => page().querySelector<HTMLElement>(`li.action.${key}`)!;
  const actionButton = (key: string) => action(key).querySelector<HTMLButtonElement>('button')!;
  const dialogClosing = (...results: unknown[]) => {
    const open = vi.spyOn(TestBed.inject(Dialog), 'open');
    results.forEach((result) =>
      open.mockReturnValueOnce({ closed: of(result) } as unknown as DialogRef<unknown>),
    );
    return open;
  };

  async function show(
    dashboard: AgileProductDashboard = agileProductDashboard(),
    inputs: Record<string, unknown> = { model: agileModel() },
  ) {
    fixture.componentRef.setInput('dashboard', dashboard);
    for (const [name, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(name, value);
    }
    await fixture.whenStable();
  }

  async function withReports(dashboard: AgileProductDashboard, list = versions()) {
    fixture.componentRef.setInput('dashboard', dashboard);
    fixture.detectChanges();
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();
    http.expectOne('/api/agile/assessments/40/reports').flush(list);
    await fixture.whenStable();
  }

  it('shows where the report stands and why the coach actions are not open to the user', async () => {
    await show();

    expect(text(page().querySelector('.report-status h2'))).toBe('Report');
    expect(text(page().querySelector('.report-status .chip'))).toBe('Not requested yet');
    expect(rows('.report-status')).toEqual([
      ['Requested', '–'],
      ['Agile coach of the team', 'Joe Coach (joe.coach@bbh.com)'],
      ['Reviewer', 'Nobody reviews the assessment yet.'],
    ]);
    expect(actionButton('review').disabled).toBe(true);
    expect(text(action('review').querySelector('.reason'))).toBe(
      'You need the permission Review assessment for CertScanner.',
    );
    expect(actionButton('upload').disabled).toBe(true);
    expect(text(action('upload').querySelector('.reason'))).toBe(
      'You need the permission Review assessment for CertScanner.',
    );
    expect(text(page().querySelector('.drafts .reason'))).toBe(
      'You need the permission Request report, Review assessment or View reports for CertScanner.',
    );
    expect(text(page().querySelector('.reports-blocked'))).toBe(
      'You need the permission View reports for CertScanner.',
    );
  });

  it('shows the request with when, by whom and for whom, and lets a coach start the review', async () => {
    await show(agileProductDashboard({ current: requested(), permissions: COACH }));

    expect(text(page().querySelector('.report-status .chip'))).toBe(
      'Requested, waiting for an agile coach',
    );
    expect(rows('.report-status')).toEqual([
      [
        'Requested',
        `${formatDate('2026-11-12T08:15:00Z', 'd MMM y, HH:mm', 'en-US')} by sam.owner@bbh.com`,
      ],
      ['Recorded for', 'joe.coach@bbh.com'],
      ['Note', 'Please look at testing first.'],
      ['Agile coach of the team', 'Joe Coach (joe.coach@bbh.com)'],
      ['Reviewer', 'Nobody reviews the assessment yet.'],
    ]);
    expect(actionButton('review').disabled).toBe(false);

    actionButton('review').click();
    const sent = http.expectOne({ method: 'POST', url: '/api/agile/assessments/40/review' });
    expect(sent.request.body).toEqual({ version: 3 });
    sent.flush(requested({ stage: 'UNDER_REVIEW' }));
    await fixture.whenStable();

    expect(changed).toHaveBeenCalledTimes(1);
    expect(text(toast())).toContain(
      'The review of the assessment of CertScanner has started. You are its reviewer.',
    );
  });

  it('offers the report request in the Reports tab as well, and reloads once it is sent', async () => {
    const reached = assessmentView({
      responded: 7,
      participationRate: 70,
      thresholdReached: true,
      responsesNeeded: 0,
    });
    await show(
      agileProductDashboard({ current: reached, permissions: [...COACH, 'REQUEST_REPORT'] }),
    );
    const open = dialogClosing(requested());

    expect(text(actionButton('request-report'))).toBe('Request report');
    expect(actionButton('request-report').disabled).toBe(false);
    expect(text(action('request-report').querySelector('.reason'))).toBe(
      'Close the questionnaire and send the request with the drafts to the agile coaches.',
    );
    actionButton('request-report').click();
    await fixture.whenStable();

    expect(open.mock.calls[0][0]).toBe(AgileReportRequestDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      assessment: reached,
      productName: 'CertScanner',
      again: false,
    });
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('says in the Reports tab why the report cannot be requested yet', async () => {
    const dashboard = agileProductDashboard({ permissions: [...COACH, 'REQUEST_REPORT'] });
    await show(dashboard);
    const reason = reportAction(dashboard, dashboard.current, agileModel())!.reason;

    expect(reason).not.toBeNull();
    expect(actionButton('request-report').disabled).toBe(true);
    expect(text(action('request-report').querySelector('.reason.blocked'))).toBe(reason!);
  });

  it('offers no report request in a tab that is read-only', async () => {
    await show(agileProductDashboard({ permissions: [...COACH, 'REQUEST_REPORT'] }), {
      model: agileModel(),
      readOnly: true,
    });

    expect(page().querySelector('li.action.request-report')).toBeNull();
  });

  it('shows why the review could not be started where the coach acted', async () => {
    await show(agileProductDashboard({ current: requested(), permissions: COACH }));

    actionButton('review').click();
    http
      .expectOne('/api/agile/assessments/40/review')
      .flush(
        { detail: 'joe.coach@bbh.com reviews the assessment already.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('.action-error'))).toBe(
      'joe.coach@bbh.com reviews the assessment already.',
    );
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('lets the coach upload the final report during the review', async () => {
    const review = requested({
      stage: 'UNDER_REVIEW',
      reviewer: 'joe.coach@bbh.com',
      reviewStartedAt: '2026-11-13T08:00:00Z',
    });
    await show(agileProductDashboard({ current: review, permissions: COACH }));

    expect(rows('.report-status').at(-1)).toEqual([
      'Reviewer',
      'joe.coach@bbh.com, since 13 Nov 2026',
    ]);
    expect(actionButton('review').disabled).toBe(true);
    expect(text(action('review').querySelector('.reason'))).toBe(
      'joe.coach@bbh.com reviews the assessment since 13 Nov 2026.',
    );
    expect(text(action('upload').querySelector('.reason'))).toBe(
      'The first upload completes the assessment.',
    );
    const open = dialogClosing(reportView());

    actionButton('upload').click();
    await fixture.whenStable();

    expect(open.mock.calls[0][0]).toBe(AgileUploadDialog);
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('offers the generated drafts to who may see them', async () => {
    await show(agileProductDashboard({ current: requested(), permissions: COACH }));

    expect(
      [...page().querySelectorAll<HTMLButtonElement>('.drafts button.document')].map((button) => [
        text(button),
        button.disabled,
      ]),
    ).toEqual([
      ['Processed data (Excel)', false],
      ['Summary brief draft (Word)', false],
      ['Report draft (PowerPoint)', false],
    ]);
  });

  it('shows the newest final report with view and download, and the history of versions', async () => {
    await withReports(
      agileProductDashboard({ status: 'COMPLETED', current: completed(), permissions: COACH }),
    );

    const final = page().querySelector<HTMLElement>('.final-report')!;
    expect(text(final.querySelector('.card-header .muted'))).toBe('2 versions');
    expect(text(final.querySelector('.file-name'))).toBe('Cert Squad - final report v2.pdf');
    expect(text(final.querySelector('.file .muted'))).toBe('2.0 MB');
    expect(text(final.querySelector('.uploaded'))).toBe(
      `Uploaded on ${formatDate('2026-05-22T09:00:00Z', 'd MMM y, HH:mm', 'en-US')} by joe.coach@bbh.com`,
    );
    expect(text(final.querySelector('.report-note'))).toBe('Typos fixed.');
    expect(buttonOf(final, 'View').disabled).toBe(false);
    expect(
      [...final.querySelectorAll('tr.version')].map((row) =>
        [...row.querySelectorAll('td')].slice(0, 2).map(text),
      ),
    ).toEqual([
      ['2', 'Cert Squad - final report v2.pdf 2.0 MB'],
      ['1', 'Cert Squad - final report.pdf 471 kB'],
    ]);
    expect(text(action('upload').querySelector('.reason'))).toBe(
      'Upload a new version of the final report.',
    );
  });

  it('opens a PDF in the browser and downloads any version under its file name', async () => {
    await withReports(
      agileProductDashboard({ status: 'COMPLETED', current: completed(), permissions: COACH }),
    );
    const tab = { opener: window } as unknown as Window;
    const open = vi.spyOn(window, 'open').mockReturnValue(tab);
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
    const final = page().querySelector<HTMLElement>('.final-report')!;

    buttonOf(final, 'View').click();
    http.expectOne('/api/agile/reports/72/content').flush(new Blob(['%PDF']), {
      headers: {
        'Content-Disposition': 'inline; filename="Cert Squad - final report v2.pdf"',
        'Content-Type': 'application/pdf',
      },
    });
    await fixture.whenStable();
    expect(open).toHaveBeenCalledWith('blob:report', '_blank');

    const older = final.querySelectorAll<HTMLButtonElement>('button.download-version')[1];
    older.click();
    http.expectOne('/api/agile/reports/71/content').flush(new Blob(['%PDF']), {
      headers: { 'Content-Disposition': 'attachment; filename="Cert Squad - final report.pdf"' },
    });
    await fixture.whenStable();
    expect((click.mock.contexts[0] as HTMLAnchorElement).download).toBe(
      'Cert Squad - final report.pdf',
    );
  });

  it('opens only PDF files in the browser and says so', async () => {
    await withReports(
      agileProductDashboard({
        status: 'COMPLETED',
        current: completedAssessment({ id: 40, reports: 1 }),
        permissions: COACH,
      }),
      [
        reportView({
          assessmentId: 40,
          fileName: 'Cert Squad - final report.pptx',
          contentType: 'application/vnd.openxmlformats-officedocument.presentationml.presentation',
        }),
      ],
    );

    const final = page().querySelector<HTMLElement>('.final-report')!;
    expect(buttonOf(final, 'View').disabled).toBe(true);
    expect(text(final.querySelector('.toolbar .reason'))).toBe(NOT_PDF);
    expect(final.querySelector('tr.version')).toBeNull();
  });

  it('says why a final report could not be downloaded', async () => {
    await withReports(
      agileProductDashboard({ status: 'COMPLETED', current: completed(), permissions: COACH }),
    );

    buttonOf(page().querySelector('.final-report')!, 'Download').click();
    http
      .expectOne('/api/agile/reports/72/content')
      .flush(new Blob([JSON.stringify({ detail: 'The report file is missing.' })]), {
        status: 404,
        statusText: 'Not Found',
      });
    await new Promise<void>((resolve) => setTimeout(resolve, 20));
    await fixture.whenStable();

    expect(text(page().querySelector('.download-error'))).toBe('The report file is missing.');
  });

  it('says when no final report is uploaded yet and reads nothing', async () => {
    await show(agileProductDashboard({ current: requested(), permissions: COACH }));

    http.expectNone('/api/agile/assessments/40/reports');
    expect(text(page().querySelector('.no-final'))).toBe('No final report is uploaded yet.');
  });

  it('shows the validity, when the next assessment is due and that the frequency is provisional', async () => {
    await withReports(
      agileProductDashboard({ status: 'COMPLETED', current: completed(), permissions: COACH }),
    );

    expect(rows('.validity')).toEqual([
      ['Valid until', '20 Nov 2026'],
      ['Next assessment due', expect.stringMatching(/^20 Nov 2026/)],
    ]);
    expect(text(page().querySelector('.validity-note'))).toBe(
      'A completed assessment is valid for 6 months (provisional, pending confirmation); the frequency of assessments is not confirmed yet.',
    );
  });

  it('keeps an earlier assessment read-only', async () => {
    fixture.componentRef.setInput('assessment', completedAssessment({ reports: 0 }));
    fixture.componentRef.setInput('readOnly', true);
    await show(agileProductDashboard({ permissions: COACH }));

    expect(actionButton('review').disabled).toBe(true);
    expect(actionButton('upload').disabled).toBe(true);
    expect(text(action('upload').querySelector('.reason'))).toBe(
      'This is an earlier assessment. It is shown read-only.',
    );
  });

  it('has no report before the assessment is started', async () => {
    await show(
      agileProductDashboard({
        current: assessmentView({ stage: 'REQUESTED' }),
        permissions: COACH,
      }),
    );

    expect(text(page().querySelector('.no-report'))).toBe(
      'CertScanner has no started assessment, so there is no report yet.',
    );
    expect(page().querySelector('li.action')).toBeNull();
    expect(page().querySelector('.drafts')).toBeNull();
  });
});

describe('reports helpers', () => {
  it('orders the versions newest first', () => {
    expect(newestFirst(versions()).map((report) => report.id)).toEqual([72, 71]);
  });

  it('names the coach, the request and the reviewer', () => {
    const product = agileProductDashboard().product;

    expect(coachText(agileProductDashboard())).toBe('Joe Coach (joe.coach@bbh.com)');
    expect(coachText(agileProductDashboard({ product: { ...product, coach: null } }))).toBe(
      'joe.coach@bbh.com',
    );
    expect(
      coachText(agileProductDashboard({ product: { ...product, coach: null, coachEmail: null } })),
    ).toBe('No agile coach is named for the team yet.');
    expect(requestedByText(assessmentView())).toBe('–');
    expect(reviewerText(assessmentView({ reviewer: 'joe.coach@bbh.com' }))).toBe(
      'joe.coach@bbh.com',
    );
  });

  it('drops the provisional mark once the validity is confirmed', () => {
    const dashboard = agileProductDashboard();

    expect(
      validityNote({ ...dashboard, settings: { ...dashboard.settings, validityConfirmed: true } }),
    ).toBe('A completed assessment is valid for 6 months; the next one is due when it runs out.');
  });
});
