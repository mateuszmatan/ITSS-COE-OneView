import { formatDate } from '@angular/common';
import {
  agileModel,
  agileProductDashboard,
  assessmentView,
  completedAssessment,
  participant,
} from '../testing/fixtures';
import { AgilePermission, AssessmentView } from './agile-models';
import {
  DELIVERIES,
  DRAFTS_LOCKED,
  NOT_AVAILABLE,
  NOTIFICATION_KINDS,
  REPORT_FILE_MAX,
  RESULTS_LOCKED,
  completedText,
  copyReason,
  daysSince,
  deliveryHint,
  documentLabel,
  documentsReason,
  dueDate,
  fileProblem,
  inviteReason,
  isPdf,
  minimumSentence,
  momentText,
  neededText,
  needs,
  nextDueText,
  notificationsReason,
  participantsReason,
  pending,
  refusal,
  personName,
  personalLink,
  remindAllReason,
  remindReason,
  reminderDue,
  removeReason,
  reportAction,
  reportStatus,
  reportable,
  resultsReason,
  reviewReason,
  scoreText,
  sizeText,
  startReason,
  stillNeeded,
  thresholdSentence,
  uploadReason,
} from './agile-product-rules';

const allowedTo = (...permissions: AgilePermission[]) =>
  agileProductDashboard({ permissions: ['VIEW_PRODUCT', ...permissions] });
const fileOf = (name: string, size: number) => {
  const file = new File(['x'], name);
  Object.defineProperty(file, 'size', { value: size });
  return file;
};

describe('thresholdSentence', () => {
  it('is the sentence of the specification with the threshold of the assessment', () => {
    expect(thresholdSentence(70)).toBe(
      'At least 70% participation is required to request a report.',
    );
    expect(thresholdSentence(60)).toBe(
      'At least 60% participation is required to request a report.',
    );
  });
});

describe('the locked results and the minimum of responses', () => {
  it('says the results wait for the report request because it closes the questionnaire', () => {
    expect(RESULTS_LOCKED).toBe(
      "Results are shown once the report is requested. Requesting the report closes the questionnaire, so nobody can work out one person's answers from changes in the results.",
    );
    expect(DRAFTS_LOCKED).toBe(
      'The drafts are generated when the report is requested, from the responses kept then.',
    );
  });

  it('names the minimum the API answers', () => {
    expect(minimumSentence(3)).toBe(
      "At least 3 responses are required to request a report, so that no single person's answers can be read.",
    );
    expect(minimumSentence(4)).toBe(
      "At least 4 responses are required to request a report, so that no single person's answers can be read.",
    );
  });

  it('allows the request only with the threshold and the minimum reached', () => {
    const reached = (responded: number, minimumResponses = 3) =>
      assessmentView({
        invited: responded,
        responded,
        participationRate: 100,
        thresholdReached: true,
        responsesNeeded: 0,
        minimumResponses,
      });

    expect(reportable(reached(3))).toBe(true);
    expect(reportable(reached(2))).toBe(false);
    expect(reportable(reached(3, 4))).toBe(false);
    expect(reportable(assessmentView())).toBe(false);
    expect(refusal(reached(3))).toBeNull();
    expect(refusal(reached(2))).toBe(minimumSentence(3));
    expect(refusal(reached(3, 4))).toBe(minimumSentence(4));
    expect(refusal(assessmentView({ thresholdPercent: 60 }))).toBe(
      'At least 60% participation is required to request a report.',
    );
  });

  it('counts the responses still needed for both rules', () => {
    expect(stillNeeded(assessmentView({ responsesNeeded: 2, responded: 5 }))).toBe(2);
    expect(
      stillNeeded(
        assessmentView({ invited: 2, responded: 2, thresholdReached: true, responsesNeeded: 0 }),
      ),
    ).toBe(1);
    expect(stillNeeded(assessmentView({ invited: 2, responded: 0, responsesNeeded: 2 }))).toBe(3);
    expect(
      stillNeeded(
        assessmentView({ invited: 4, responded: 4, thresholdReached: true, responsesNeeded: 0 }),
      ),
    ).toBe(0);
  });

  it('shows a score withheld for want of the permission as not available', () => {
    const shown = (score: number | null, label: string | null) =>
      score === null ? '-' : `${label} (${score})`;
    const closed = completedAssessment({ overallScore: null, overallLabel: null });

    expect(scoreText(allowedTo(), closed, shown)).toBe(NOT_AVAILABLE);
    expect(NOT_AVAILABLE).toBe('Not available to you');
    expect(scoreText(allowedTo('VIEW_RESULTS'), closed, shown)).toBe('-');
    expect(
      scoreText(allowedTo(), assessmentView({ resultsVisible: false, overallScore: null }), shown),
    ).toBe('-');
    expect(scoreText(allowedTo(), completedAssessment(), shown)).toBe(
      `${completedAssessment().overallLabel} (${completedAssessment().overallScore})`,
    );
  });
});

describe('completedText and neededText', () => {
  it('counts the people who completed the questionnaire', () => {
    expect(completedText(5, 10)).toBe('5 of 10 invited people completed the questionnaire');
    expect(completedText(1, 1)).toBe('1 of 1 invited person completed the questionnaire');
    expect(completedText(0, 0)).toBe('Nobody is invited yet.');
    expect(neededText(2)).toBe('2 more responses needed');
    expect(neededText(1)).toBe('1 more response needed');
  });

  it('counts who is pending', () => {
    expect(pending(assessmentView())).toBe(5);
    expect(pending(assessmentView({ invited: 3, responded: 3 }))).toBe(0);
  });
});

describe('needs', () => {
  it('names the missing permissions with the labels of the model', () => {
    const dashboard = allowedTo();

    expect(needs(dashboard, agileModel(), 'REVIEW_ASSESSMENT')).toBe(
      'You need the permission Review assessment for CertScanner.',
    );
    expect(needs(dashboard, null, 'REQUEST_REPORT', 'REVIEW_ASSESSMENT', 'VIEW_REPORTS')).toBe(
      'You need the permission Request report, Review assessment or View reports for CertScanner.',
    );
    expect(needs(allowedTo('VIEW_REPORTS'), null, 'REQUEST_REPORT', 'VIEW_REPORTS')).toBeNull();
  });

  it('points to the Notifications tab only for who may open it', () => {
    expect(deliveryHint(allowedTo())).toBe('');
    expect(deliveryHint(allowedTo('MANAGE_PARTICIPANTS'))).toBe(
      ' The Notifications tab shows whether it was sent.',
    );
    expect(deliveryHint(allowedTo('REVIEW_ASSESSMENT'), true)).toBe(
      ' The Notifications tab shows whether they were sent.',
    );
  });
});

describe('the reasons of the actions', () => {
  const inProgress = assessmentView();
  const completed = completedAssessment();

  it('starts an assessment that is requested or none, never one already started', () => {
    expect(startReason(allowedTo(), null)).toBe(
      'You need the permission Start assessment for CertScanner.',
    );
    expect(startReason(allowedTo('START_ASSESSMENT'), null)).toBe(
      'The assessment of CertScanner has already started.',
    );
    expect(
      startReason(
        agileProductDashboard({
          current: assessmentView({ stage: 'REQUESTED' }),
          permissions: ['START_ASSESSMENT'],
        }),
        null,
      ),
    ).toBeNull();
    expect(
      startReason(
        agileProductDashboard({ current: completed, permissions: ['START_ASSESSMENT'] }),
        null,
      ),
    ).toBeNull();
  });

  it('invites, reminds and removes only while the assessment is in progress', () => {
    const manager = allowedTo('MANAGE_PARTICIPANTS', 'SEND_REMINDERS');

    expect(inviteReason(manager, inProgress, null)).toBeNull();
    expect(inviteReason(manager, completed, null)).toBe(
      'People are invited only while the assessment is in progress.',
    );
    expect(remindReason(manager, completed, null)).toBe(
      'Reminders are sent only while the assessment is in progress.',
    );
    expect(removeReason(manager, completed, null)).toBe(
      'Invitations are taken back only while the assessment is in progress.',
    );
    expect(inviteReason(allowedTo(), inProgress, null)).toBe(
      'You need the permission Manage participants for CertScanner.',
    );
  });

  it('reminds everybody only when somebody is pending', () => {
    const reminder = allowedTo('SEND_REMINDERS');

    expect(remindAllReason(reminder, inProgress, null)).toBeNull();
    expect(remindAllReason(reminder, assessmentView({ invited: 0, responded: 0 }), null)).toBe(
      'Nobody is invited yet.',
    );
    expect(remindAllReason(reminder, assessmentView({ invited: 4, responded: 4 }), null)).toBe(
      'Everybody invited has completed the questionnaire.',
    );
    expect(remindAllReason(allowedTo(), inProgress, null)).toBe(
      'You need the permission Send reminders for CertScanner.',
    );
  });

  it('keeps the report request back below the threshold with the exact sentence', () => {
    const requester = allowedTo('REQUEST_REPORT');

    expect(reportAction(requester, inProgress, null)).toEqual({
      label: 'Request report',
      again: false,
      reason: 'At least 70% participation is required to request a report.',
    });
    expect(reportAction(requester, assessmentView({ thresholdReached: true }), null)).toEqual({
      label: 'Request report',
      again: false,
      reason: null,
    });
    expect(
      reportAction(allowedTo(), assessmentView({ thresholdReached: true }), null)?.reason,
    ).toBe('You need the permission Request report for CertScanner.');
    expect(reportAction(requester, assessmentView({ stage: 'UNDER_REVIEW' }), null)).toEqual({
      label: 'Send the request again',
      again: true,
      reason: null,
    });
    expect(reportAction(requester, completed, null)).toBeNull();
    expect(reportAction(requester, null, null)).toBeNull();
  });

  it('lets a coach start the review only of a requested report', () => {
    const coach = allowedTo('REVIEW_ASSESSMENT');

    expect(reviewReason(coach, assessmentView({ stage: 'REPORT_REQUESTED' }), null)).toBeNull();
    expect(
      reviewReason(
        coach,
        assessmentView({
          stage: 'UNDER_REVIEW',
          reviewer: 'joe.coach@bbh.com',
          reviewStartedAt: '2026-11-13T08:00:00Z',
        }),
        null,
      ),
    ).toBe('joe.coach@bbh.com reviews the assessment since 13 Nov 2026.');
    expect(reviewReason(coach, completed, null)).toBe('The assessment is completed.');
    expect(reviewReason(coach, inProgress, null)).toBe(
      'The review starts once the report is requested.',
    );
    expect(reviewReason(allowedTo(), inProgress, null)).toBe(
      'You need the permission Review assessment for CertScanner.',
    );
  });

  it('lets a coach upload a final report once the report is requested, also again later', () => {
    const coach = allowedTo('REVIEW_ASSESSMENT');

    expect(uploadReason(coach, assessmentView({ stage: 'REPORT_REQUESTED' }), null)).toBeNull();
    expect(uploadReason(coach, assessmentView({ stage: 'UNDER_REVIEW' }), null)).toBeNull();
    expect(uploadReason(coach, completed, null)).toBeNull();
    expect(uploadReason(coach, inProgress, null)).toBe(
      'A final report is uploaded once the report is requested.',
    );
  });

  it('offers the drafts only once the report is requested', () => {
    const viewer = allowedTo('VIEW_REPORTS');
    const requested = assessmentView({ stage: 'REPORT_REQUESTED', resultsVisible: true });

    expect(documentsReason(viewer, requested, null)).toBeNull();
    expect(documentsReason(viewer, completedAssessment(), null)).toBeNull();
    expect(documentsReason(viewer, inProgress, null)).toBe(DRAFTS_LOCKED);
    expect(
      documentsReason(viewer, assessmentView({ thresholdReached: true, responded: 7 }), null),
    ).toBe('The drafts are generated when the report is requested, from the responses kept then.');
    expect(documentsReason(allowedTo(), inProgress, null)).toBe(
      'You need the permission Request report, Review assessment or View reports for CertScanner.',
    );
  });

  it('locks the results until the report is requested, whatever the participation', () => {
    const requested = assessmentView({ stage: 'REPORT_REQUESTED', resultsVisible: true });

    expect(resultsReason(allowedTo('VIEW_RESULTS'), requested, null)).toBeNull();
    expect(resultsReason(allowedTo('VIEW_RESULTS'), inProgress, null)).toBe(RESULTS_LOCKED);
    expect(
      resultsReason(
        allowedTo('VIEW_RESULTS'),
        assessmentView({ thresholdReached: true, responded: 7, participationRate: 70 }),
        null,
      ),
    ).toBe(
      "Results are shown once the report is requested. Requesting the report closes the questionnaire, so nobody can work out one person's answers from changes in the results.",
    );
    expect(
      resultsReason(allowedTo('VIEW_RESULTS'), assessmentView({ stage: 'REQUESTED' }), null),
    ).toBe(
      'CertScanner has no results yet: the questionnaire opens when an assessment is started.',
    );
    expect(resultsReason(allowedTo(), inProgress, null)).toBe(
      'You need the permission View results for CertScanner.',
    );
  });

  it('names the permissions of the participants and the notifications', () => {
    expect(participantsReason(allowedTo('VIEW_RESULTS'), null)).toBeNull();
    expect(participantsReason(allowedTo(), null)).toBe(
      'You need the permission View results or Manage participants for CertScanner.',
    );
    expect(notificationsReason(allowedTo('REVIEW_ASSESSMENT'), null)).toBeNull();
    expect(notificationsReason(allowedTo(), null)).toBe(
      'You need the permission Manage participants or Review assessment for CertScanner.',
    );
  });

  it('copies a personal link only when the portal gave one', () => {
    const running = assessmentView({ stage: 'IN_PROGRESS' });
    expect(
      copyReason(allowedTo(), running, participant({ link: '/agile/q/abc' }), null),
    ).toBeNull();
    expect(copyReason(allowedTo(), running, participant(), null)).toBe(
      'You need the permission Manage participants for CertScanner.',
    );
    expect(copyReason(allowedTo('MANAGE_PARTICIPANTS'), running, participant(), null)).toBe(
      'OneView has no personal link for this person.',
    );
  });

  it('says that personal links work only while the questionnaire is open', () => {
    for (const stage of ['REPORT_REQUESTED', 'UNDER_REVIEW', 'COMPLETED', 'CANCELLED'] as const) {
      expect(
        copyReason(
          allowedTo('MANAGE_PARTICIPANTS'),
          assessmentView({ stage }),
          participant(),
          null,
        ),
      ).toBe('Personal links work only while the assessment is in progress.');
    }
  });
});

describe('reminderDue', () => {
  const now = new Date('2026-11-12T10:30:00Z');

  it('is due once the reminder days passed after the invitation or the last reminder', () => {
    expect(daysSince('2026-11-04T10:30:00Z', now)).toBe(8);
    expect(reminderDue(participant(), assessmentView(), 7, now)).toBe(true);
    expect(reminderDue(participant(), assessmentView(), 9, now)).toBe(false);
    expect(
      reminderDue(participant({ remindedAt: '2026-11-10T08:00:00Z' }), assessmentView(), 7, now),
    ).toBe(false);
  });

  it('is never due for who completed, or when the questionnaire is closed', () => {
    expect(reminderDue(participant({ completedOn: '2026-11-05' }), assessmentView(), 7, now)).toBe(
      false,
    );
    expect(reminderDue(participant(), completedAssessment(), 7, now)).toBe(false);
  });
});

describe('personalLink and personName', () => {
  it('makes a relative link absolute with the origin of the page', () => {
    expect(personalLink('/agile/q/abc', 'https://oneview.bbh.com')).toBe(
      'https://oneview.bbh.com/agile/q/abc',
    );
    expect(personalLink('agile/q/abc', 'https://oneview.bbh.com/')).toBe(
      'https://oneview.bbh.com/agile/q/abc',
    );
    expect(personalLink('https://portal.bbh.com/q/abc', 'https://oneview.bbh.com')).toBe(
      'https://portal.bbh.com/q/abc',
    );
  });

  it('names a person with the address', () => {
    expect(personName(participant())).toBe('Dev One (dev.one@bbh.com)');
    expect(personName(participant({ name: null }))).toBe('dev.one@bbh.com');
  });
});

describe('fileProblem', () => {
  it('accepts a PDF, PowerPoint, Word or Excel file of at most 20 MB', () => {
    expect(fileProblem(fileOf('report.pdf', 1000))).toBeNull();
    expect(fileProblem(fileOf('Report.PPTX', REPORT_FILE_MAX))).toBeNull();
    expect(fileProblem(fileOf('brief.docx', 10))).toBeNull();
    expect(fileProblem(fileOf('data.xlsx', 10))).toBeNull();
  });

  it('says what is wrong with any other file', () => {
    expect(fileProblem(null)).toBe('Choose the file of the final report.');
    expect(fileProblem(fileOf('report.doc', 10))).toBe(
      'Choose a PDF, PowerPoint (.pptx), Word (.docx) or Excel (.xlsx) file.',
    );
    expect(fileProblem(fileOf('report', 10))).toBe(
      'Choose a PDF, PowerPoint (.pptx), Word (.docx) or Excel (.xlsx) file.',
    );
    expect(fileProblem(fileOf('report.pdf', 0))).toBe('The file is empty.');
    expect(fileProblem(fileOf('report.pdf', REPORT_FILE_MAX + 1))).toBe(
      'The file has 20.0 MB; a final report may have at most 20 MB.',
    );
    expect(fileProblem(fileOf('report.pdf', 25 * 1024 * 1024))).toBe(
      'The file has 25.0 MB; a final report may have at most 20 MB.',
    );
  });

  it('writes sizes for people', () => {
    expect(sizeText(1)).toBe('1 byte');
    expect(sizeText(900)).toBe('900 bytes');
    expect(sizeText(482133)).toBe('471 kB');
    expect(sizeText(3 * 1024 * 1024)).toBe('3.0 MB');
  });

  it('opens only PDF files in the browser', () => {
    expect(isPdf('application/pdf', 'report.bin')).toBe(true);
    expect(isPdf('application/octet-stream', 'report.PDF')).toBe(true);
    expect(isPdf('application/vnd.ms-powerpoint', 'report.pptx')).toBe(false);
  });
});

describe('labels and days', () => {
  it('names the kinds of notification, their delivery and the documents', () => {
    expect(NOTIFICATION_KINDS.REPORT_UPLOADED).toBe('Final report uploaded');
    expect(DELIVERIES.RECORDED).toEqual({ label: 'Recorded, not sent', tone: 'warning' });
    expect(DELIVERIES.SENT.label).toBe('Sent');
    expect(DELIVERIES.FAILED).toEqual({ label: 'Failed', tone: 'danger' });
    expect(documentLabel('XLSX')).toBe('Processed data (Excel)');
    expect(documentLabel('DOCX')).toBe('Summary brief draft (Word)');
    expect(documentLabel('PPTX')).toBe('Report draft (PowerPoint)');
  });

  it('writes moments with the time and days as dates of the calendar', () => {
    expect(momentText('2026-11-12T08:15:00Z')).toBe(
      formatDate('2026-11-12T08:15:00Z', 'd MMM y, HH:mm', 'en-US'),
    );
    expect(momentText(null)).toBe('–');
    expect(dueDate(new Date(2026, 11, 16, 23, 30), 14)).toBe('2026-12-30');
    expect(dueDate(new Date(2026, 11, 31), 1)).toBe('2027-01-01');
  });

  it('says when the next assessment is due', () => {
    const now = new Date(2026, 10, 10);

    expect(nextDueText(agileProductDashboard(), now)).toBe('20 Nov 2026');
    expect(nextDueText(agileProductDashboard({ nextAssessmentDueOn: '2026-11-01' }), now)).toBe(
      '1 Nov 2026, overdue',
    );
    expect(nextDueText(agileProductDashboard({ nextAssessmentDueOn: null }), now)).toBe(
      'After the first completed assessment',
    );
  });

  it('describes where the report stands', () => {
    const status = (overrides: Partial<AssessmentView>) => reportStatus(assessmentView(overrides));

    expect(status({})).toBe('Not requested yet');
    expect(status({ thresholdReached: true })).toBe('Ready to be requested');
    expect(status({ stage: 'REPORT_REQUESTED' })).toBe('Requested, waiting for an agile coach');
    expect(status({ stage: 'UNDER_REVIEW' })).toBe('Under review by an agile coach');
    expect(status({ stage: 'COMPLETED' })).toBe('Final report uploaded');
    expect(status({ stage: 'CANCELLED' })).toBe('Not requested: the assessment was cancelled');
    expect(reportStatus(null)).toBe('Not requested yet');
  });
});
