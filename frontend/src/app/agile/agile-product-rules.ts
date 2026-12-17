import { formatDate } from '@angular/common';
import { counted } from '@common/shared/formatting';
import { NONE, dayText, daysUntil } from './agile-figures';
import {
  AgileModel,
  AgilePermission,
  AgileProductDashboard,
  AssessmentStage,
  AssessmentView,
  Delivery,
  DocumentKind,
  NotificationKind,
  Participant,
} from './agile-models';
import { OPEN_STAGES, permissionLabel, requestBlocked } from './assessment-status';

export type Reason = string | null;
type Model = AgileModel | null | undefined;
type Tone = 'info' | 'success' | 'warning' | 'danger' | 'neutral';

export const PENDING_CONFIRMATION = 'pending confirmation';
export const ANONYMITY_NOTE =
  'Responses are anonymous: OneView only tracks whether someone completed the questionnaire, never which answers they gave.';
export const DELIVERY_NOTE =
  'Recorded notifications reach nobody until the delivery of notifications is configured for Agile COE. OneView keeps every notification it prepares and shows here whether it was sent.';
const NOT_IN_PROGRESS = 'People are invited only while the assessment is in progress.';
const NO_REMINDERS = 'Reminders are sent only while the assessment is in progress.';
const NO_REMOVAL = 'Invitations are taken back only while the assessment is in progress.';
const NOTHING_TO_CANCEL = 'There is no open assessment to cancel.';
export const READ_ONLY = 'This is an earlier assessment. It is shown read-only.';
const NO_LINK = 'OneView has no personal link for this person.';
const NO_LINK_CLOSED = 'Personal links work only while the assessment is in progress.';
const REPORT_FILE_TYPES = ['pdf', 'pptx', 'docx', 'xlsx'];
export const REPORT_FILE_MAX = 20 * 1024 * 1024;
export const REPORT_NOTE_MAX = 2000;
export const EMAIL_MAX = 320;
export const SUBJECT_MAX = 500;
export const INVITATION_TEXT_MAX = 4000;

const REPORT_STAGES: readonly AssessmentStage[] = ['REPORT_REQUESTED', 'UNDER_REVIEW', 'COMPLETED'];
const DAY = 86_400_000;

export const NOTIFICATION_KINDS: Record<NotificationKind, string> = {
  ASSESSMENT_REQUEST: 'Assessment request',
  INVITATION: 'Invitation',
  REMINDER: 'Reminder',
  THRESHOLD_REACHED: 'Threshold reached',
  REPORT_REQUEST: 'Report request',
  REPORT_UPLOADED: 'Final report uploaded',
  DELIVERY_TEST: 'Delivery test',
};

export const DELIVERIES: Record<Delivery, { label: string; tone: Tone }> = {
  RECORDED: { label: 'Recorded, not sent', tone: 'warning' },
  SENT: { label: 'Sent', tone: 'success' },
  FAILED: { label: 'Failed', tone: 'danger' },
};

const DOCUMENTS: Record<DocumentKind, { label: string; format: string }> = {
  XLSX: { label: 'Processed data', format: 'Excel' },
  DOCX: { label: 'Summary brief draft', format: 'Word' },
  PPTX: { label: 'Report draft', format: 'PowerPoint' },
};

export const DOCUMENT_KINDS: readonly DocumentKind[] = ['XLSX', 'DOCX', 'PPTX'];

export function documentLabel(kind: DocumentKind): string {
  const document = DOCUMENTS[kind];
  return document ? `${document.label} (${document.format})` : kind;
}

export function thresholdSentence(percent: number): string {
  return `At least ${percent}% participation is required to request a report.`;
}

export function minimumSentence(minimum: number): string {
  return `At least ${minimum} responses are required to request a report, so that no single person's answers can be read.`;
}

export const RESULTS_LOCKED =
  "Results are shown once the report is requested. Requesting the report closes the questionnaire, so nobody can work out one person's answers from changes in the results.";

export const DRAFTS_LOCKED =
  'The drafts are generated when the report is requested, from the responses kept then.';

export const NOT_AVAILABLE = 'Not available to you';

export function reportable(assessment: AssessmentView): boolean {
  return assessment.thresholdReached && assessment.responded >= assessment.minimumResponses;
}

export function stillNeeded(assessment: AssessmentView): number {
  return Math.max(
    assessment.responsesNeeded,
    assessment.minimumResponses - assessment.responded,
    0,
  );
}

export function refusal(assessment: AssessmentView): Reason {
  if (!assessment.thresholdReached) {
    return thresholdSentence(assessment.thresholdPercent);
  }
  return reportable(assessment) ? null : minimumSentence(assessment.minimumResponses);
}

export function scoreText(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView,
  shown: (score: number | null, label: string | null) => string,
): string {
  if (
    assessment.overallScore === null &&
    assessment.resultsVisible &&
    !allowed(dashboard, 'VIEW_RESULTS')
  ) {
    return NOT_AVAILABLE;
  }
  return shown(assessment.overallScore, assessment.overallLabel);
}

export function momentText(moment: string | null | undefined): string {
  return moment ? formatDate(moment, 'd MMM y, HH:mm', 'en-US') : NONE;
}

export function completedText(responded: number, invited: number): string {
  if (invited === 0) {
    return 'Nobody is invited yet.';
  }
  return `${responded} of ${invited} invited ${invited === 1 ? 'person' : 'people'} completed the questionnaire`;
}

export function neededText(needed: number): string {
  return `${counted(needed, 'more response')} needed`;
}

export function pending(assessment: AssessmentView): number {
  return Math.max(0, assessment.invited - assessment.responded);
}

function isOpen(assessment: AssessmentView | null | undefined): boolean {
  return !!assessment && OPEN_STAGES.includes(assessment.stage);
}

export function allowed(dashboard: AgileProductDashboard, permission: AgilePermission): boolean {
  return dashboard.permissions.includes(permission);
}

function either(labels: string[]): string {
  return labels.length > 1
    ? `${labels.slice(0, -1).join(', ')} or ${labels[labels.length - 1]}`
    : labels.join('');
}

export function needs(
  dashboard: AgileProductDashboard,
  model: Model,
  ...permissions: AgilePermission[]
): Reason {
  if (permissions.some((permission) => allowed(dashboard, permission))) {
    return null;
  }
  const labels = permissions.map((permission) => permissionLabel(permission, model));
  return `You need the permission ${either(labels)} for ${dashboard.product.name}.`;
}

export function deliveryHint(dashboard: AgileProductDashboard, many = false): string {
  return allowed(dashboard, 'MANAGE_PARTICIPANTS') || allowed(dashboard, 'REVIEW_ASSESSMENT')
    ? ` The Notifications tab shows whether ${many ? 'they were' : 'it was'} sent.`
    : '';
}

export function requestReason(dashboard: AgileProductDashboard, model: Model): Reason {
  return requestBlocked(
    dashboard.product.name,
    dashboard.permissions,
    isOpen(dashboard.current),
    model,
  );
}

export function startReason(dashboard: AgileProductDashboard, model: Model): Reason {
  const current = dashboard.current;
  return (
    needs(dashboard, model, 'START_ASSESSMENT') ??
    (current && isOpen(current) && current.stage !== 'REQUESTED'
      ? `The assessment of ${dashboard.product.name} has already started.`
      : null)
  );
}

export function inviteReason(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  model: Model,
): Reason {
  return (
    needs(dashboard, model, 'MANAGE_PARTICIPANTS') ??
    (assessment?.stage === 'IN_PROGRESS' ? null : NOT_IN_PROGRESS)
  );
}

export function remindAllReason(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  model: Model,
): Reason {
  const missing = needs(dashboard, model, 'SEND_REMINDERS');
  if (missing) {
    return missing;
  }
  if (assessment?.stage !== 'IN_PROGRESS') {
    return NO_REMINDERS;
  }
  if (assessment.invited === 0) {
    return 'Nobody is invited yet.';
  }
  return pending(assessment) === 0 ? 'Everybody invited has completed the questionnaire.' : null;
}

export function cancelReason(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  model: Model,
): Reason {
  if (!assessment || !isOpen(assessment)) {
    return NOTHING_TO_CANCEL;
  }
  return assessment.stage === 'REQUESTED'
    ? needs(dashboard, model, 'REQUEST_ASSESSMENT', 'START_ASSESSMENT')
    : needs(dashboard, model, 'START_ASSESSMENT');
}

interface ReportAction {
  label: string;
  again: boolean;
  reason: Reason;
}

export function reportAction(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  model: Model,
): ReportAction | null {
  if (assessment?.stage === 'REPORT_REQUESTED' || assessment?.stage === 'UNDER_REVIEW') {
    return {
      label: 'Send the request again',
      again: true,
      reason: needs(dashboard, model, 'REQUEST_REPORT'),
    };
  }
  if (assessment?.stage !== 'IN_PROGRESS') {
    return null;
  }
  return {
    label: 'Request report',
    again: false,
    reason: refusal(assessment) ?? needs(dashboard, model, 'REQUEST_REPORT'),
  };
}

export function reviewReason(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  model: Model,
): Reason {
  const missing = needs(dashboard, model, 'REVIEW_ASSESSMENT');
  if (missing) {
    return missing;
  }
  switch (assessment?.stage) {
    case 'REPORT_REQUESTED':
      return null;
    case 'UNDER_REVIEW':
      return `${assessment.reviewer ?? 'An agile coach'} reviews the assessment since ${dayText(assessment.reviewStartedAt)}.`;
    case 'COMPLETED':
      return 'The assessment is completed.';
    default:
      return 'The review starts once the report is requested.';
  }
}

export function uploadReason(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  model: Model,
): Reason {
  return (
    needs(dashboard, model, 'REVIEW_ASSESSMENT') ??
    (assessment && REPORT_STAGES.includes(assessment.stage)
      ? null
      : 'A final report is uploaded once the report is requested.')
  );
}

export function documentsReason(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  model: Model,
): Reason {
  const missing = needs(dashboard, model, 'REQUEST_REPORT', 'REVIEW_ASSESSMENT', 'VIEW_REPORTS');
  if (missing) {
    return missing;
  }
  return assessment?.resultsVisible ? null : DRAFTS_LOCKED;
}

export function participantsReason(dashboard: AgileProductDashboard, model: Model): Reason {
  return needs(dashboard, model, 'VIEW_RESULTS', 'MANAGE_PARTICIPANTS');
}

export function resultsReason(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  model: Model,
): Reason {
  const missing = needs(dashboard, model, 'VIEW_RESULTS');
  if (missing) {
    return missing;
  }
  if (!assessment || assessment.stage === 'REQUESTED') {
    return `${dashboard.product.name} has no results yet: the questionnaire opens when an assessment is started.`;
  }
  return assessment.resultsVisible ? null : RESULTS_LOCKED;
}

export function reportsReason(dashboard: AgileProductDashboard, model: Model): Reason {
  return needs(dashboard, model, 'VIEW_REPORTS');
}

export function notificationsReason(dashboard: AgileProductDashboard, model: Model): Reason {
  return needs(dashboard, model, 'MANAGE_PARTICIPANTS', 'REVIEW_ASSESSMENT');
}

export function remindReason(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  model: Model,
): Reason {
  return (
    needs(dashboard, model, 'SEND_REMINDERS') ??
    (assessment?.stage === 'IN_PROGRESS' ? null : NO_REMINDERS)
  );
}

export function removeReason(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  model: Model,
): Reason {
  return (
    needs(dashboard, model, 'MANAGE_PARTICIPANTS') ??
    (assessment?.stage === 'IN_PROGRESS' ? null : NO_REMOVAL)
  );
}

export function copyReason(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView | null,
  participant: Participant,
  model: Model,
): Reason {
  if (participant.link) {
    return null;
  }
  return (
    needs(dashboard, model, 'MANAGE_PARTICIPANTS') ??
    (assessment?.stage === 'IN_PROGRESS' ? NO_LINK : NO_LINK_CLOSED)
  );
}

export function personName(participant: Pick<Participant, 'email' | 'name'>): string {
  return participant.name ? `${participant.name} (${participant.email})` : participant.email;
}

export function daysSince(moment: string, now: Date = new Date()): number {
  return Math.floor((now.getTime() - new Date(moment).getTime()) / DAY);
}

export function reminderDue(
  participant: Participant,
  assessment: AssessmentView | null,
  reminderAfterDays: number,
  now: Date = new Date(),
): boolean {
  return (
    assessment?.stage === 'IN_PROGRESS' &&
    !participant.completedOn &&
    daysSince(participant.remindedAt ?? participant.invitedAt, now) >= reminderAfterDays
  );
}

export function personalLink(link: string, origin: string): string {
  if (/^https?:\/\//i.test(link)) {
    return link;
  }
  return `${origin.replace(/\/+$/, '')}${link.startsWith('/') ? '' : '/'}${link}`;
}

export function reportStatus(assessment: AssessmentView | null): string {
  switch (assessment?.stage) {
    case 'REPORT_REQUESTED':
      return 'Requested, waiting for an agile coach';
    case 'UNDER_REVIEW':
      return 'Under review by an agile coach';
    case 'COMPLETED':
      return 'Final report uploaded';
    case 'CANCELLED':
      return 'Not requested: the assessment was cancelled';
    case 'IN_PROGRESS':
      return reportable(assessment) ? 'Ready to be requested' : 'Not requested yet';
    default:
      return 'Not requested yet';
  }
}

export function sizeText(bytes: number): string {
  if (bytes < 1024) {
    return counted(bytes, 'byte');
  }
  if (bytes < 1024 * 1024) {
    return `${Math.round(bytes / 1024)} kB`;
  }
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export function fileProblem(file: File | null | undefined): Reason {
  if (!file) {
    return 'Choose the file of the final report.';
  }
  const extension = /\.([^.]+)$/.exec(file.name)?.[1]?.toLowerCase() ?? '';
  if (!REPORT_FILE_TYPES.includes(extension)) {
    return 'Choose a PDF, PowerPoint (.pptx), Word (.docx) or Excel (.xlsx) file.';
  }
  if (file.size === 0) {
    return 'The file is empty.';
  }
  return file.size > REPORT_FILE_MAX
    ? `The file has ${sizeText(file.size)}; a final report may have at most 20 MB.`
    : null;
}

export function isPdf(contentType: string, fileName: string): boolean {
  return /application\/pdf/i.test(contentType) || /\.pdf$/i.test(fileName);
}

export function dueDate(today: Date, days: number): string {
  const due = new Date(today.getFullYear(), today.getMonth(), today.getDate() + days);
  return formatDate(due, 'yyyy-MM-dd', 'en-US');
}

export function nextDueText(dashboard: AgileProductDashboard, now: Date = new Date()): string {
  const next = dashboard.nextAssessmentDueOn;
  if (!next) {
    return 'After the first completed assessment';
  }
  return daysUntil(next, now) < 0 ? `${dayText(next)}, overdue` : dayText(next);
}
