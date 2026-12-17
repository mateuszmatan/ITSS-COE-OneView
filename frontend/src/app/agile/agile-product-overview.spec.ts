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
} from '../testing/fixtures';
import { AgileConfirmDialog } from './agile-confirm-dialog';
import { AgileProductDashboard, AgilePermission, AssessmentView } from './agile-models';
import {
  AgileProductOverview,
  PENDING_CONFIRMATION,
  completionNote,
  overviewActions,
  previousAssessment,
} from './agile-product-overview';
import { AgileReportRequestDialog } from './agile-report-request-dialog';
import { AgileRequestDialog } from './agile-request-dialog';
import { AgileStartDialog } from './agile-start-dialog';

const EVERYTHING: AgilePermission[] = [
  'VIEW_PRODUCT',
  'VIEW_RESULTS',
  'VIEW_REPORTS',
  'REQUEST_ASSESSMENT',
  'START_ASSESSMENT',
  'MANAGE_PARTICIPANTS',
  'SEND_REMINDERS',
  'REQUEST_REPORT',
];

const reached = (overrides: Partial<AssessmentView> = {}) =>
  assessmentView({
    responded: 7,
    participationRate: 70,
    thresholdReached: true,
    responsesNeeded: 0,
    thresholdReachedAt: '2026-11-10T08:00:00Z',
    ...overrides,
  });

const reportRequested = () =>
  reached({
    stage: 'REPORT_REQUESTED',
    status: 'REPORT_REQUESTED',
    reportRequestedAt: '2026-11-12T08:15:00Z',
    reportRequestedBy: 'sam.owner@bbh.com',
    reportRecipient: 'joe.coach@bbh.com',
    reportNote: 'Please look at testing first.',
    resultsVisible: true,
    overallScore: 2.21,
    overallLabel: 'Defined',
    satisfaction: 3.4,
    version: 3,
  });

describe('AgileProductOverview', () => {
  let fixture: ComponentFixture<AgileProductOverview>;
  let http: HttpTestingController;
  let changed: Mock<() => void>;
  let opened: Mock<(id: number | null) => void>;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileProductOverview);
    changed = vi.fn<() => void>();
    opened = vi.fn<(id: number | null) => void>();
    fixture.componentInstance.changed.subscribe(changed);
    fixture.componentInstance.opened.subscribe(opened);
  });

  afterEach(() => {
    http.verify();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const completion = () => page().querySelector<HTMLElement>('.completion')!;
  const bar = () => completion().querySelector<HTMLElement>('ov-progress-bar [role=progressbar]');
  const actions = () => page().querySelector<HTMLElement>('.actions-card');
  const action = (key: string) => actions()!.querySelector<HTMLElement>(`li.action.${key}`)!;
  const actionButton = (key: string) => action(key).querySelector<HTMLButtonElement>('button')!;
  const reportButton = () => page().querySelector<HTMLButtonElement>('button.request-report');
  const rows = (card: string) => {
    const list = page().querySelector(`${card} dl.rows`);
    return list
      ? [...list.querySelectorAll('dt')].map((term) => [text(term), text(term.nextElementSibling)])
      : [];
  };
  const dialogClosing = (...results: unknown[]) => {
    const open = vi.spyOn(TestBed.inject(Dialog), 'open');
    results.forEach((result) =>
      open.mockReturnValueOnce({ closed: of(result) } as unknown as DialogRef<unknown>),
    );
    return open;
  };

  async function show(
    dashboard: AgileProductDashboard = agileProductDashboard(),
    inputs: Record<string, unknown> = {},
  ) {
    fixture.componentRef.setInput('dashboard', dashboard);
    for (const [name, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(name, value);
    }
    await fixture.whenStable();
  }

  it('shows how many of the invited people completed the questionnaire on a bar with the threshold marked', async () => {
    await show();

    expect(text(completion().querySelector('h2'))).toBe('Questionnaire completion');
    expect(text(completion().querySelector('.card-header .muted'))).toBe(
      '70% participation required',
    );
    expect(text(completion().querySelector('.responded'))).toBe(
      '5 of 10 invited people completed the questionnaire',
    );
    expect(bar()?.getAttribute('aria-label')).toBe('Questionnaire completion');
    expect(bar()?.getAttribute('aria-valuenow')).toBe('50');
    expect(bar()?.getAttribute('aria-valuetext')).toBe('50%, 70% required');
    expect(bar()?.querySelector<HTMLElement>('.threshold')?.style.left).toBe('70%');
    expect(bar()?.querySelector('.fill')?.className).toBe('fill info');
    expect(text(completion().querySelector('.threshold-label'))).toBe('70% required');
  });

  it('keeps the report request back below the threshold, with the exact reason and how many responses are missing', async () => {
    await show(agileProductDashboard({ permissions: EVERYTHING }));

    const below = completion().querySelector<HTMLElement>('.callout.below')!;
    expect(below.classList).toContain('warning');
    expect(text(below.querySelector('p'))).toBe(
      '2 more responses needed to unlock the report request.',
    );
    expect(text(reportButton())).toBe('Request report');
    expect(reportButton()!.disabled).toBe(true);
    const reason = below.querySelector<HTMLElement>('.report-reason')!;
    expect(text(reason)).toBe('At least 70% participation is required to request a report.');
    expect(reportButton()!.getAttribute('aria-describedby')).toBe(reason.id);
    expect(completion().querySelector('.callout.reached')).toBeNull();
  });

  it('keeps the report request back while the threshold is reached by fewer than the minimum of responses', async () => {
    await show(
      agileProductDashboard({
        current: reached({
          invited: 2,
          responded: 2,
          participationRate: 100,
          minimumResponses: 3,
          resultsVisible: false,
        }),
        permissions: EVERYTHING,
      }),
    );

    const below = completion().querySelector<HTMLElement>('.callout.below')!;
    expect(completion().querySelector('.callout.reached')).toBeNull();
    expect(text(below.querySelector('p'))).toBe(
      "1 more response needed to unlock the report request. At least 3 responses are required to request a report, so that no single person's answers can be read.",
    );
    expect(reportButton()!.disabled).toBe(true);
    expect(text(below.querySelector('.report-reason'))).toBe(
      "At least 3 responses are required to request a report, so that no single person's answers can be read.",
    );
  });

  it('counts a single missing response as one and says when nobody is invited yet', async () => {
    await show(agileProductDashboard({ current: assessmentView({ responsesNeeded: 1 }) }));
    expect(text(completion().querySelector('.callout.below p'))).toBe(
      '1 more response needed to unlock the report request.',
    );

    await show(
      agileProductDashboard({
        current: assessmentView({ invited: 0, responded: 0, participationRate: null }),
      }),
    );
    expect(text(completion().querySelector('.responded'))).toBe('Nobody is invited yet.');
    expect(text(completion().querySelector('.callout.below p'))).toBe(
      'Nobody is invited yet. Invite the team so that responses can come in.',
    );
  });

  it('offers the report request once the threshold of the assessment is reached and the user may', async () => {
    await show(
      agileProductDashboard({
        current: reached({ thresholdPercent: 60 }),
        permissions: EVERYTHING,
      }),
    );

    expect(text(completion().querySelector('.card-header .muted'))).toBe(
      '60% participation required',
    );
    expect(bar()?.querySelector<HTMLElement>('.threshold')?.style.left).toBe('60%');
    expect(bar()?.querySelector('.fill')?.className).toBe('fill success');
    const callout = completion().querySelector<HTMLElement>('.callout.reached')!;
    expect(callout.classList).toContain('success');
    expect(text(callout.querySelector('p'))).toBe(
      'Threshold reached on 10 Nov 2026. Enough responses were collected: the report can now be requested from the agile coaches. Requesting it closes the questionnaire; the results and the drafts are shown from then on.',
    );
    expect(reportButton()!.disabled).toBe(false);
    expect(callout.querySelector('.report-reason')).toBeNull();
  });

  it('says which permission is missing for the report request', async () => {
    await show(agileProductDashboard({ current: reached() }), { model: agileModel() });

    expect(reportButton()!.disabled).toBe(true);
    expect(text(page().querySelector('.report-reason'))).toBe(
      'You need the permission Request report for CertScanner.',
    );
  });

  it('opens the report request, says what was recorded and reloads the page', async () => {
    await show(agileProductDashboard({ current: reached(), permissions: EVERYTHING }));
    const open = dialogClosing(reportRequested());

    reportButton()!.click();
    await fixture.whenStable();

    expect(open.mock.calls[0][0]).toBe(AgileReportRequestDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      assessment: reached(),
      productName: 'CertScanner',
      again: false,
    });
    expect(text(toast())).toContain(
      'The report request of CertScanner was recorded for joe.coach@bbh.com. The questionnaire is closed. The Notifications tab shows whether it was sent.',
    );
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('changes nothing when the report request is closed without sending', async () => {
    await show(agileProductDashboard({ current: reached(), permissions: EVERYTHING }));
    dialogClosing(undefined);

    reportButton()!.click();
    await fixture.whenStable();

    expect(toast()).toBeNull();
    expect(changed).not.toHaveBeenCalled();
  });

  it('shows a requested report with when, by whom, for whom, the drafts and a way to send it again', async () => {
    await show(
      agileProductDashboard({
        status: 'REPORT_REQUESTED',
        current: reportRequested(),
        permissions: EVERYTHING,
      }),
    );

    const callout = completion().querySelector<HTMLElement>('.callout.requested')!;
    const moment = formatDate('2026-11-12T08:15:00Z', 'd MMM y, HH:mm', 'en-US');
    expect(text(callout.querySelector('p'))).toBe(
      `Report requested on ${moment} by sam.owner@bbh.com. The request with the processed data (Excel), the draft summary brief (Word) and the draft report (PowerPoint) was recorded for joe.coach@bbh.com.`,
    );
    expect(text(callout.querySelector('.report-note'))).toBe('Note: Please look at testing first.');
    expect([...callout.querySelectorAll('button.document')].map(text)).toEqual([
      'Processed data (Excel)',
      'Summary brief draft (Word)',
      'Report draft (PowerPoint)',
    ]);
    expect(
      [...callout.querySelectorAll<HTMLButtonElement>('button.document')].every(
        (button) => !button.disabled,
      ),
    ).toBe(true);
    expect(text(reportButton())).toBe('Send the request again');
    expect(reportButton()!.disabled).toBe(false);
    expect(text(completion().querySelector('.needed'))).toBe(
      'The report was requested on 12 Nov 2026. The questionnaire is closed.',
    );
  });

  it('sends the request again through the same dialog', async () => {
    await show(agileProductDashboard({ current: reportRequested(), permissions: EVERYTHING }));
    const open = dialogClosing(reportRequested());

    reportButton()!.click();
    await fixture.whenStable();

    expect(open.mock.calls[0][1]?.data).toEqual(
      expect.objectContaining({ again: true, productName: 'CertScanner' }),
    );
    expect(text(toast())).toContain(
      'The report request of CertScanner was recorded again for joe.coach@bbh.com.',
    );
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('downloads the drafts of a requested report with the file name of the answer', async () => {
    await show(agileProductDashboard({ current: reportRequested(), permissions: EVERYTHING }));
    const original = { createObjectURL: URL.createObjectURL, revokeObjectURL: URL.revokeObjectURL };
    const create = vi.fn(() => 'blob:report');
    Object.assign(URL, { createObjectURL: create, revokeObjectURL: vi.fn() });
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});

    buttonOf(completion(), 'Processed data (Excel)').click();
    http.expectOne('/api/agile/assessments/40/documents/xlsx').flush(new Blob(['data']), {
      headers: { 'Content-Disposition': 'attachment; filename="Cert Squad - data.xlsx"' },
    });
    await fixture.whenStable();

    expect(create).toHaveBeenCalledTimes(1);
    expect((click.mock.contexts[0] as HTMLAnchorElement).download).toBe('Cert Squad - data.xlsx');
    click.mockRestore();
    Object.assign(URL, original);
  });

  it('lists every action of the product page with why it cannot be done now', async () => {
    await show(agileProductDashboard(), { model: agileModel() });

    expect(text(actions()!.querySelector('h2'))).toBe('Actions');
    const entries = [...actions()!.querySelectorAll<HTMLElement>('li.action')].map((entry) => [
      text(entry.querySelector('button')),
      entry.querySelector('button')!.disabled,
      text(entry.querySelector('.reason')),
    ]);
    expect(entries).toEqual([
      ['Request assessment', true, 'An assessment of CertScanner is already open.'],
      ['Start assessment', true, 'You need the permission Start assessment for CertScanner.'],
      ['Invite participants', true, 'You need the permission Manage participants for CertScanner.'],
      [
        'Send reminder to everybody pending (5)',
        true,
        'You need the permission Send reminders for CertScanner.',
      ],
      ['Cancel assessment', true, 'You need the permission Start assessment for CertScanner.'],
    ]);
    const reason = action('invite').querySelector('.reason')!;
    expect(reason.classList).toContain('blocked');
    expect(actionButton('invite').getAttribute('aria-describedby')).toBe(reason.id);
  });

  it('enables what the user may do at this step and explains each action', async () => {
    await show(agileProductDashboard({ permissions: EVERYTHING }));

    expect(actionButton('request').disabled).toBe(true);
    expect(actionButton('start').disabled).toBe(true);
    expect(text(action('start').querySelector('.reason'))).toBe(
      'The assessment of CertScanner has already started.',
    );
    expect(actionButton('invite').disabled).toBe(false);
    expect(text(action('invite').querySelector('.reason'))).toBe(
      'Invite more people by e-mail. Each person gets a personal link.',
    );
    expect(actionButton('remind').disabled).toBe(false);
    expect(actionButton('cancel').disabled).toBe(false);
    expect(actionButton('cancel').classList).toContain('btn-outline-danger');
    expect(action('cancel').querySelector('.reason')?.classList).not.toContain('blocked');
  });

  it('requests an assessment once the last one is completed', async () => {
    await show(
      agileProductDashboard({
        status: 'COMPLETED',
        current: completedAssessment(),
        history: [completedAssessment()],
        permissions: EVERYTHING,
      }),
    );
    expect(text(action('invite').querySelector('.reason'))).toBe(
      'People are invited only while the assessment is in progress.',
    );
    expect(text(action('cancel').querySelector('.reason'))).toBe(
      'There is no open assessment to cancel.',
    );
    const open = dialogClosing(assessmentView({ stage: 'REQUESTED', status: 'REQUESTED' }));

    actionButton('request').click();
    await fixture.whenStable();

    expect(open.mock.calls[0][0]).toBe(AgileRequestDialog);
    expect(text(toast())).toContain(
      'An assessment of CertScanner was requested. A system owner of the product starts it.',
    );
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('starts a requested assessment with the e-mail of the user as owner', async () => {
    const requested = assessmentView({
      stage: 'REQUESTED',
      status: 'REQUESTED',
      startedAt: null,
      invited: 0,
      responded: 0,
      participationRate: null,
    });
    const dashboard = agileProductDashboard({
      status: 'REQUESTED',
      current: requested,
      permissions: EVERYTHING,
    });
    await show(dashboard, { ownerEmail: 'sam.owner@bbh.com' });
    expect(text(action('start').querySelector('.reason'))).toBe(
      'Open the requested assessment for responses and invite the team.',
    );
    const open = dialogClosing(assessmentView({ invited: 3, responded: 0 }));

    actionButton('start').click();
    await fixture.whenStable();

    expect(open.mock.calls[0][0]).toBe(AgileStartDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      productId: 1,
      productName: 'CertScanner',
      requested,
      settings: dashboard.settings,
      ownerEmail: 'sam.owner@bbh.com',
    });
    expect(text(toast())).toContain(
      'The assessment of CertScanner is started and its questionnaire is open. 3 invitations recorded. The Notifications tab shows whether they were sent.',
    );
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('reminds everybody pending at once and says how many reminders were recorded', async () => {
    await show(agileProductDashboard({ permissions: EVERYTHING }));

    actionButton('remind').click();
    fixture.detectChanges();
    expect(actionButton('remind').disabled).toBe(true);
    const sent = http.expectOne({ method: 'POST', url: '/api/agile/assessments/40/reminders' });
    expect(sent.request.body).toEqual({ participantIds: null });
    sent.flush({ reminded: 5 });
    await fixture.whenStable();

    expect(text(toast())).toContain(
      '5 reminders recorded. The Notifications tab shows whether they were sent.',
    );
    expect(changed).toHaveBeenCalledTimes(1);
    expect(actionButton('remind').disabled).toBe(false);
  });

  it('shows why the reminders were refused where the user asked for them', async () => {
    await show(agileProductDashboard({ permissions: EVERYTHING }));

    actionButton('remind').click();
    http
      .expectOne('/api/agile/assessments/40/reminders')
      .flush(
        { detail: 'Reminders are sent only while the assessment is in progress.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(text(actions()!.querySelector('.banner.danger'))).toBe(
      'Reminders are sent only while the assessment is in progress.',
    );
    expect(changed).toHaveBeenCalledTimes(1);
    expect(toast()).toBeNull();
  });

  it('asks before an assessment is cancelled and reloads once it is', async () => {
    await show(agileProductDashboard({ permissions: EVERYTHING }));
    const open = dialogClosing(true);

    actionButton('cancel').click();
    await fixture.whenStable();

    expect(open.mock.calls[0][0]).toBe(AgileConfirmDialog);
    expect(open.mock.calls[0][1]?.data).toEqual(
      expect.objectContaining({
        title: 'Cancel assessment',
        confirmLabel: 'Cancel assessment',
        keepLabel: 'Keep the assessment',
        danger: true,
        message:
          'The assessment of CertScanner requested on 2 Nov 2026 is cancelled. Its questionnaire closes and the personal links stop working. A cancelled assessment cannot be opened again; request a new one when it is needed.',
      }),
    );
    expect(text(toast())).toContain('The assessment of CertScanner was cancelled.');
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('keeps the assessment when the confirmation is closed', async () => {
    await show(agileProductDashboard({ permissions: EVERYTHING }));
    dialogClosing(undefined);

    actionButton('cancel').click();
    await fixture.whenStable();

    expect(changed).not.toHaveBeenCalled();
    expect(toast()).toBeNull();
  });

  it('says that the questionnaire is not open yet while the assessment is only requested', async () => {
    await show(
      agileProductDashboard({
        status: 'REQUESTED',
        current: assessmentView({
          stage: 'REQUESTED',
          status: 'REQUESTED',
          startedAt: null,
          startedBy: null,
          ownerEmail: null,
          dueOn: null,
          invited: 0,
          responded: 0,
          participationRate: null,
          resultsVisible: false,
        }),
      }),
    );

    expect(bar()).toBeNull();
    expect(text(completion().querySelector('.waiting'))).toBe(
      'The assessment was requested on 2 Nov 2026 by ann.lee@bbh.com. A system owner of the product starts it and invites the team to the questionnaire.',
    );
    const waiting = getComputedStyle(completion().querySelector('.waiting')!);
    expect([
      getComputedStyle(completion()).display,
      waiting.flexGrow,
      waiting.justifyContent,
    ]).toEqual(['flex', '1', 'center']);
    expect(completion().querySelector('.card-header .muted')).toBeNull();
    expect(reportButton()).toBeNull();
    expect(rows('.assessment')).toEqual([
      ['Requested', '2 Nov 2026 by ann.lee@bbh.com'],
      ['Note', 'Before the next planning.'],
    ]);
  });

  it('says so when the product has no assessment at all', async () => {
    await show(agileProductDashboard({ status: 'NOT_STARTED', current: null, history: [] }));

    expect(bar()).toBeNull();
    expect(text(completion().querySelector('.none'))).toBe(
      'CertScanner has no assessment yet. The questionnaire opens when an assessment is requested and started.',
    );
    expect(text(page().querySelector('.assessment .none'))).toBe(
      'Nobody has requested an assessment of this product yet.',
    );
    expect(rows('.assessment')).toEqual([]);
    expect(text(page().querySelector('.history .empty'))).toBe(
      'CertScanner has no assessment yet.',
    );
  });

  it('lists what is known about the current assessment, with the preliminary result once the report is requested', async () => {
    await show(agileProductDashboard({ status: 'REPORT_REQUESTED', current: reportRequested() }));

    expect(text(page().querySelector('.assessment h2'))).toBe('Current assessment');
    expect(rows('.assessment').slice(0, 5)).toEqual([
      ['Requested', '2 Nov 2026 by ann.lee@bbh.com'],
      ['Note', 'Before the next planning.'],
      ['Started', '4 Nov 2026 by sam.owner@bbh.com'],
      ['Assessment owner', 'sam.owner@bbh.com'],
      ['Deadline', '18 Nov 2026'],
    ]);
    expect(rows('.assessment').at(-1)).toEqual(['Overall maturity', '2.21 Defined Preliminary']);
  });

  it('says the result is not available to a viewer without the permission to see results', async () => {
    await show(
      agileProductDashboard({
        status: 'COMPLETED',
        current: completedAssessment({
          overallScore: null,
          overallLabel: null,
          satisfaction: null,
        }),
        permissions: ['VIEW_PRODUCT'],
      }),
    );

    expect(rows('.assessment').at(-1)).toEqual(['Overall maturity', 'Not available to you']);
  });

  it('keeps the result back until enough people responded', async () => {
    await show(
      agileProductDashboard({
        current: assessmentView({
          requestNote: null,
          resultsVisible: false,
          overallScore: null,
          overallLabel: null,
        }),
      }),
    );

    expect(rows('.assessment').map(([term]) => term)).toEqual([
      'Requested',
      'Started',
      'Assessment owner',
      'Deadline',
    ]);
  });

  it('shows a completed assessment with its final result and how long it is valid', async () => {
    await show(agileProductDashboard({ status: 'COMPLETED', current: completedAssessment() }));

    expect(text(completion().querySelector('.responded'))).toBe(
      '8 of 10 invited people completed the questionnaire',
    );
    expect(text(completion().querySelector('.needed'))).toBe('Completed on 20 May 2026.');
    expect(reportButton()).toBeNull();
    expect(rows('.assessment').slice(-3)).toEqual([
      ['Completed', '20 May 2026'],
      ['Valid until', '20 Nov 2026'],
      ['Overall maturity', '2.61 Defined'],
    ]);
  });

  it('says when a cancelled assessment was cancelled', async () => {
    await show(
      agileProductDashboard({
        current: assessmentView({ stage: 'CANCELLED', cancelledAt: '2026-11-09T12:00:00Z' }),
      }),
    );

    expect(text(completion().querySelector('.cancelled'))).toBe(
      'The assessment was cancelled on 9 Nov 2026.',
    );
    expect(reportButton()).toBeNull();
  });

  it('sums up the assessment completed before the current one', async () => {
    await show();

    expect(text(page().querySelector('.previous h2'))).toBe('Previous assessment');
    expect(rows('.previous')).toEqual([
      ['Completed', '20 May 2026'],
      ['Overall maturity', '2.61 Defined'],
      ['Participation', '8 of 10 invited people responded'],
      ['Valid until', '20 Nov 2026'],
      ['Final reports', '1 report uploaded'],
    ]);
  });

  it('says that no assessment was completed before the current one', async () => {
    await show(
      agileProductDashboard({
        status: 'COMPLETED',
        current: completedAssessment(),
        history: [completedAssessment()],
      }),
    );

    expect(rows('.previous')).toEqual([]);
    expect(text(page().querySelector('.previous .none'))).toBe(
      'No earlier assessment of CertScanner was completed.',
    );
  });

  it('lists the rules of an assessment and marks the frequency as pending confirmation', async () => {
    await show();

    expect(text(page().querySelector('.rules h2'))).toBe('Assessment rules');
    expect(rows('.rules')).toEqual([
      ['Participation threshold', '70% of the invited people'],
      [
        'Minimum of responses',
        "3 responses, so that no single person's answers can be read pending confirmation",
      ],
      ['Assessment frequency', 'A completed assessment is valid for 6 months pending confirmation'],
      ['Time to respond', '14 days from the start of the assessment'],
      ['Reminder due', '7 days after the invitation'],
    ]);
    expect(text(page().querySelector('.rules .chip.warning'))).toBe(PENDING_CONFIRMATION);
    expect(PENDING_CONFIRMATION).toBe('pending confirmation');
  });

  it('drops the mark once the frequency is confirmed and counts a single month or day as one', async () => {
    const dashboard = agileProductDashboard();
    await show({
      ...dashboard,
      settings: {
        ...dashboard.settings,
        validityMonths: 1,
        validityConfirmed: true,
        responseDays: 1,
        reminderAfterDays: 1,
      },
    });

    expect([...page().querySelectorAll('.rules .chip')].length).toBe(1);
    expect(rows('.rules')[1][1]).toContain('pending confirmation');
    expect(rows('.rules').slice(2)).toEqual([
      ['Assessment frequency', 'A completed assessment is valid for 1 month'],
      ['Time to respond', '1 day from the start of the assessment'],
      ['Reminder due', '1 day after the invitation'],
    ]);
  });

  it('lists the assessments of the product with status, participation and maturity, and opens an earlier one', async () => {
    await show();

    const history = page().querySelector<HTMLElement>('.history')!;
    expect(text(history.querySelector('h2'))).toBe('Assessment history');
    expect(text(history.querySelector('.card-header .muted'))).toBe('2 assessments');
    const cells = [...history.querySelectorAll('tbody tr')].map((row) =>
      [...row.querySelectorAll('td')].map((cell) =>
        [...cell.childNodes]
          .filter((node) => node.nodeType !== Node.COMMENT_NODE)
          .map((node) => (node.textContent ?? '').replace(/\s+/g, ' ').trim())
          .filter(Boolean)
          .join(' '),
      ),
    );
    expect(cells).toEqual([
      ['2 Nov 2026', 'In progress Current assessment', '5 of 10 (50%)', '–', '–', 'Shown'],
      ['4 May 2026', 'Completed', '8 of 10 (80%)', '2.61 Defined', '20 May 2026', 'Open'],
    ]);

    buttonOf(history, 'Open the assessment requested on 4 May 2026').click();
    expect(opened).toHaveBeenCalledWith(31);
  });

  it('shows an earlier assessment read-only, without actions, and goes back to the current one', async () => {
    await show(agileProductDashboard({ permissions: EVERYTHING }), {
      assessment: completedAssessment(),
      readOnly: true,
    });

    expect(actions()).toBeNull();
    expect(page().querySelector('.previous')).toBeNull();
    expect(reportButton()).toBeNull();
    expect(text(page().querySelector('.assessment h2'))).toBe('Assessment requested on 4 May 2026');
    expect(rows('.assessment')[0]).toEqual(['Status', 'Completed']);
    expect(text(completion().querySelector('.responded'))).toBe(
      '8 of 10 invited people completed the questionnaire',
    );
    const history = page().querySelector<HTMLElement>('.history')!;
    expect(history.querySelector('tr.shown td')?.textContent).toContain('4 May 2026');

    buttonOf(history, 'Open the assessment requested on 2 Nov 2026').click();
    expect(opened).toHaveBeenCalledWith(null);
  });
});

describe('overviewActions', () => {
  it('names the number of people pending only while reminders can go out', () => {
    const labels = (dashboard: AgileProductDashboard) =>
      overviewActions(dashboard, null).map((entry) => entry.label);

    expect(labels(agileProductDashboard())).toContain('Send reminder to everybody pending (5)');
    expect(
      labels(agileProductDashboard({ current: completedAssessment(), history: [] })),
    ).toContain('Send reminder to everybody pending');
  });

  it('lets an open request be cancelled by who may request', () => {
    const requested = assessmentView({ stage: 'REQUESTED', status: 'REQUESTED' });
    const cancel = (permissions: AgilePermission[]) =>
      overviewActions(agileProductDashboard({ current: requested, permissions }), null).find(
        (entry) => entry.key === 'cancel',
      )?.reason;

    expect(cancel(['VIEW_PRODUCT', 'REQUEST_ASSESSMENT'])).toBeNull();
    expect(cancel(['VIEW_PRODUCT'])).toBe(
      'You need the permission Request assessment or Start assessment for CertScanner.',
    );
  });
});

describe('previousAssessment', () => {
  it('is the newest completed assessment other than the current one', () => {
    const older = completedAssessment({ id: 20, completedAt: '2025-11-20T16:00:00Z', reports: 0 });
    const cancelled = assessmentView({ id: 35, stage: 'CANCELLED', status: 'NOT_STARTED' });
    const dashboard = agileProductDashboard({
      current: completedAssessment(),
      history: [completedAssessment(), cancelled, older],
    });

    expect(previousAssessment(dashboard)).toEqual(older);
    expect(
      previousAssessment(agileProductDashboard({ current: null, history: [cancelled, older] })),
    ).toEqual(older);
    expect(previousAssessment(agileProductDashboard({ history: [assessmentView()] }))).toBeNull();
  });
});

describe('completionNote', () => {
  it('says how many responses are missing, or that nobody is invited yet', () => {
    expect(completionNote(assessmentView({ responsesNeeded: 1 }))).toEqual({
      text: '1 more response needed to reach 70% participation.',
      reached: false,
    });
    expect(
      completionNote(assessmentView({ invited: 0, responded: 0, participationRate: null })),
    ).toEqual({
      text: 'At least 70% of the invited people have to respond before the report can be requested.',
      reached: false,
    });
  });

  it('says that the threshold is reached, with the day when it is known', () => {
    expect(completionNote(assessmentView({ thresholdReached: true }))).toEqual({
      text: 'Threshold reached. The report can be requested.',
      reached: true,
    });
  });

  it('says where a closed questionnaire stands', () => {
    expect(
      completionNote(
        assessmentView({
          stage: 'REPORT_REQUESTED',
          reportRequestedAt: '2026-11-12T08:00:00Z',
        }),
      ).text,
    ).toBe('The report was requested on 12 Nov 2026. The questionnaire is closed.');
    expect(
      completionNote(
        assessmentView({ stage: 'UNDER_REVIEW', reviewStartedAt: '2026-11-13T08:00:00Z' }),
      ).text,
    ).toBe('Under review since 13 Nov 2026. The questionnaire is closed.');
    expect(completionNote(completedAssessment())).toEqual({
      text: 'Completed on 20 May 2026.',
      reached: true,
    });
  });
});
