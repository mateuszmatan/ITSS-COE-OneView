import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ApplicationRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { text, toast } from '@common/testing/dom';
import {
  agileProductDashboard,
  assessmentView,
  completedAssessment,
  participant,
  reportView,
} from '../testing/fixtures';
import { AgileConfirmDialog, AgileConfirmDialogData } from './agile-confirm-dialog';
import { AgileInviteDialog } from './agile-invite-dialog';
import {
  AgileProductActions,
  cancelMessage,
  invitedText,
  remindedText,
  removeMessage,
  reportRequestedText,
  startedText,
} from './agile-product-actions';
import { AgileUploadDialog } from './agile-upload-dialog';

const manager = agileProductDashboard({
  permissions: ['VIEW_PRODUCT', 'MANAGE_PARTICIPANTS', 'SEND_REMINDERS', 'REVIEW_ASSESSMENT'],
});
const viewer = agileProductDashboard();

describe('the texts after an action', () => {
  it('says what was recorded and points to the Notifications tab only for who may open it', () => {
    expect(startedText(manager, assessmentView({ invited: 1 }))).toBe(
      'The assessment of CertScanner is started and its questionnaire is open. 1 invitation recorded. The Notifications tab shows whether it was sent.',
    );
    expect(startedText(viewer, assessmentView({ invited: 0 }))).toBe(
      'The assessment of CertScanner is started and its questionnaire is open. Invite the team next.',
    );
    expect(
      invitedText(manager, {
        added: 2,
        alreadyInvited: ['dev.one@bbh.com'],
        participants: [],
      }),
    ).toBe(
      '2 invitations recorded. Already invited, so left out: dev.one@bbh.com. The Notifications tab shows whether they were sent.',
    );
    expect(invitedText(viewer, { added: 1, alreadyInvited: [], participants: [] })).toBe(
      '1 invitation recorded.',
    );
  });

  it('never claims that a reminder was sent', () => {
    expect(remindedText(manager, 1, participant())).toBe(
      'Reminder to dev.one@bbh.com recorded. The Notifications tab shows whether it was sent.',
    );
    expect(remindedText(manager, 0, participant())).toBe(
      'dev.one@bbh.com has responded meanwhile, so no reminder was needed.',
    );
    expect(remindedText(viewer, 3, null)).toBe('3 reminders recorded.');
    expect(remindedText(viewer, 0, null)).toBe(
      'Nobody was reminded: everybody invited has responded.',
    );
  });

  it('says for whom the report request was recorded', () => {
    const requested = assessmentView({ reportRecipient: 'joe.coach@bbh.com' });

    expect(reportRequestedText(viewer, requested, false)).toBe(
      'The report request of CertScanner was recorded for joe.coach@bbh.com. The questionnaire is closed.',
    );
    expect(reportRequestedText(manager, assessmentView(), true)).toBe(
      'The report request of CertScanner was recorded again. The Notifications tab shows whether it was sent.',
    );
  });

  it('warns what cancelling and removing do', () => {
    expect(cancelMessage(viewer, assessmentView({ stage: 'REQUESTED' }))).toBe(
      'The assessment of CertScanner requested on 2 Nov 2026 is cancelled. A cancelled assessment cannot be opened again; request a new one when it is needed.',
    );
    expect(removeMessage(viewer, participant())).toBe(
      'Dev One (dev.one@bbh.com) is taken off the people invited to the assessment of CertScanner. The personal link stops working, and the participation rate is counted without this person.',
    );
  });
});

describe('AgileProductActions', () => {
  let actions: AgileProductActions;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    actions = TestBed.inject(AgileProductActions);
  });

  afterEach(() => {
    http.verify();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
  });

  const said = async () => {
    await TestBed.inject(ApplicationRef).whenStable();
    return text(toast());
  };

  const dialogClosing = (...results: unknown[]) => {
    const open = vi.spyOn(TestBed.inject(Dialog), 'open');
    results.forEach((result) =>
      open.mockReturnValueOnce({ closed: of(result) } as unknown as DialogRef<unknown>),
    );
    return open;
  };

  it('invites with the invitation text of the assessment', async () => {
    const open = dialogClosing({ added: 1, alreadyInvited: [], participants: [] });
    const done = vi.fn();

    actions
      .invite(manager, assessmentView({ invitationText: 'Answer by Friday.' }))
      .subscribe(done);

    expect(open.mock.calls[0][0]).toBe(AgileInviteDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      assessment: assessmentView({ invitationText: 'Answer by Friday.' }),
      productName: 'CertScanner',
      message: 'Answer by Friday.',
    });
    expect(done).toHaveBeenCalledTimes(1);
    expect(await said()).toContain('1 invitation recorded.');
  });

  it('reminds one person', async () => {
    const done = vi.fn();

    actions.remind(manager, assessmentView(), participant()).subscribe(done);
    const sent = http.expectOne({ method: 'POST', url: '/api/agile/assessments/40/reminders' });
    expect(sent.request.body).toEqual({ participantIds: [501] });
    sent.flush({ reminded: 1 });

    expect(done).toHaveBeenCalledWith({ reminded: 1 });
    expect(await said()).toContain('Reminder to dev.one@bbh.com recorded.');
  });

  it('removes a participant only once the user confirms, through the confirmation', async () => {
    const open = dialogClosing(true);
    const done = vi.fn();

    actions.remove(manager, assessmentView(), participant()).subscribe(done);

    expect(open.mock.calls[0][0]).toBe(AgileConfirmDialog);
    const data = open.mock.calls[0][1]?.data as AgileConfirmDialogData;
    expect(data).toEqual(
      expect.objectContaining({
        title: 'Remove participant',
        confirmLabel: 'Remove',
        keepLabel: 'Keep the invitation',
        danger: true,
      }),
    );
    expect(done).toHaveBeenCalledWith(true);
    expect(await said()).toContain(
      'Dev One (dev.one@bbh.com) is no longer invited to the assessment of CertScanner.',
    );

    data.run().subscribe();
    http
      .expectOne({ method: 'DELETE', url: '/api/agile/assessments/40/participants/501' })
      .flush(null, { status: 204, statusText: 'No Content' });
  });

  it('cancels with the version of the assessment', async () => {
    const open = dialogClosing(undefined);
    const done = vi.fn();

    actions.cancel(manager, assessmentView()).subscribe(done);
    expect(done).not.toHaveBeenCalled();
    expect(toast()).toBeNull();

    const data = open.mock.calls[0][1]?.data as AgileConfirmDialogData;
    data.run().subscribe();
    const sent = http.expectOne({ method: 'POST', url: '/api/agile/assessments/40/cancel' });
    expect(sent.request.body).toEqual({ version: 2 });
    sent.flush(assessmentView({ stage: 'CANCELLED' }));
  });

  it('reports a cancellation refused as stale and still tells the page to reload', async () => {
    dialogClosing({ stale: 'Someone else changed the assessment meanwhile.' });
    const done = vi.fn();

    actions.cancel(manager, assessmentView()).subscribe(done);

    expect(done).toHaveBeenCalledWith(false);
    expect(await said()).toContain('Someone else changed the assessment meanwhile.');
  });

  it('reports a report request refused as stale and still tells the page to reload', async () => {
    dialogClosing({ stale: 'Someone else changed the assessment meanwhile.' });
    const done = vi.fn();

    actions.requestReport(manager, assessmentView(), false).subscribe(done);

    expect(done).toHaveBeenCalledWith(null);
    expect(await said()).toContain('Someone else changed the assessment meanwhile.');
    expect(await said()).not.toContain('was recorded');
  });

  it('starts the review and names the user its reviewer', async () => {
    const done = vi.fn();
    const requested = assessmentView({ stage: 'REPORT_REQUESTED', version: 3 });

    actions.review(manager, requested).subscribe(done);
    const sent = http.expectOne({ method: 'POST', url: '/api/agile/assessments/40/review' });
    expect(sent.request.body).toEqual({ version: 3 });
    sent.flush(assessmentView({ stage: 'UNDER_REVIEW' }));

    expect(done).toHaveBeenCalledTimes(1);
    expect(await said()).toContain(
      'The review of the assessment of CertScanner has started. You are its reviewer.',
    );
  });

  it('says that the first final report completes the assessment and a later one is a new version', async () => {
    const open = dialogClosing(reportView(), reportView({ id: 72 }));

    actions.upload(manager, assessmentView({ stage: 'UNDER_REVIEW' })).subscribe();
    expect(open.mock.calls[0][0]).toBe(AgileUploadDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      assessment: assessmentView({ stage: 'UNDER_REVIEW' }),
      productName: 'CertScanner',
      settings: manager.settings,
    });
    expect(await said()).toContain(
      'Cert Squad - final report.pdf was uploaded. The assessment of CertScanner is completed.',
    );
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());

    actions.upload(manager, completedAssessment()).subscribe();
    expect(await said()).toContain('Cert Squad - final report.pdf was uploaded as a new version.');
  });
});
