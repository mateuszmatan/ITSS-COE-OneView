import { Dialog } from '@angular/cdk/dialog';
import { Injectable, inject } from '@angular/core';
import { Observable, filter, map, tap } from 'rxjs';
import { Notifier } from '@common/core/notifier';
import { counted, listed } from '@common/shared/formatting';
import { AgileApi } from './agile-api';
import {
  AgileConfirmDialog,
  AgileConfirmDialogData,
  StaleAction,
  isStale,
} from './agile-confirm-dialog';
import { dayText } from './agile-figures';
import { AgileInviteDialog, AgileInviteDialogData } from './agile-invite-dialog';
import {
  AgileProductDashboard,
  AssessmentView,
  InvitedParticipants,
  Participant,
  RemindersSent,
  ReportView,
} from './agile-models';
import { deliveryHint, personName } from './agile-product-rules';
import {
  AgileReportRequestDialog,
  AgileReportRequestDialogData,
} from './agile-report-request-dialog';
import { AgileRequestDialog, AgileRequestDialogData } from './agile-request-dialog';
import { AgileStartDialog, AgileStartDialogData } from './agile-start-dialog';
import { AgileUploadDialog, AgileUploadDialogData } from './agile-upload-dialog';

export function startedText(dashboard: AgileProductDashboard, started: AssessmentView): string {
  const opened = `The assessment of ${dashboard.product.name} is started and its questionnaire is open.`;
  return started.invited > 0
    ? `${opened} ${counted(started.invited, 'invitation')} recorded.${deliveryHint(dashboard, started.invited > 1)}`
    : `${opened} Invite the team next.`;
}

export function invitedText(
  dashboard: AgileProductDashboard,
  invited: InvitedParticipants,
): string {
  const skipped = invited.alreadyInvited.length
    ? ` Already invited, so left out: ${listed(invited.alreadyInvited)}.`
    : '';
  return `${counted(invited.added, 'invitation')} recorded.${skipped}${deliveryHint(dashboard, invited.added > 1)}`;
}

export function remindedText(
  dashboard: AgileProductDashboard,
  reminded: number,
  participant: Participant | null,
): string {
  if (reminded === 0) {
    return participant
      ? `${participant.email} has responded meanwhile, so no reminder was needed.`
      : 'Nobody was reminded: everybody invited has responded.';
  }
  return participant
    ? `Reminder to ${participant.email} recorded.${deliveryHint(dashboard)}`
    : `${counted(reminded, 'reminder')} recorded.${deliveryHint(dashboard, reminded > 1)}`;
}

export function reportRequestedText(
  dashboard: AgileProductDashboard,
  requested: AssessmentView,
  again: boolean,
): string {
  const recipient = requested.reportRecipient ? ` for ${requested.reportRecipient}` : '';
  return again
    ? `The report request of ${dashboard.product.name} was recorded again${recipient}.${deliveryHint(dashboard)}`
    : `The report request of ${dashboard.product.name} was recorded${recipient}. The questionnaire is closed.${deliveryHint(dashboard)}`;
}

export function cancelMessage(
  dashboard: AgileProductDashboard,
  assessment: AssessmentView,
): string {
  const closing =
    assessment.stage === 'IN_PROGRESS'
      ? ' Its questionnaire closes and the personal links stop working.'
      : '';
  return `The assessment of ${dashboard.product.name} requested on ${dayText(assessment.requestedAt)} is cancelled.${closing} A cancelled assessment cannot be opened again; request a new one when it is needed.`;
}

export function removeMessage(dashboard: AgileProductDashboard, participant: Participant): string {
  return `${personName(participant)} is taken off the people invited to the assessment of ${dashboard.product.name}. The personal link stops working, and the participation rate is counted without this person.`;
}

@Injectable({ providedIn: 'root' })
export class AgileProductActions {
  private readonly dialog = inject(Dialog);
  private readonly api = inject(AgileApi);
  private readonly notifier = inject(Notifier);

  request(dashboard: AgileProductDashboard): Observable<AssessmentView> {
    const { productId, name, departmentName } = dashboard.product;
    return this.dialog
      .open<AssessmentView, AgileRequestDialogData, AgileRequestDialog>(AgileRequestDialog, {
        data: { productId, productName: name, departmentName },
      })
      .closed.pipe(
        filter((requested): requested is AssessmentView => !!requested),
        tap(() =>
          this.notifier.success(
            `An assessment of ${name} was requested. A system owner of the product starts it.`,
          ),
        ),
      );
  }

  start(dashboard: AgileProductDashboard, ownerEmail: string | null): Observable<AssessmentView> {
    const current = dashboard.current;
    return this.dialog
      .open<AssessmentView, AgileStartDialogData, AgileStartDialog>(AgileStartDialog, {
        data: {
          productId: dashboard.product.productId,
          productName: dashboard.product.name,
          requested: current?.stage === 'REQUESTED' ? current : null,
          settings: dashboard.settings,
          ownerEmail,
        },
      })
      .closed.pipe(
        filter((started): started is AssessmentView => !!started),
        tap((started) => this.notifier.success(startedText(dashboard, started))),
      );
  }

  invite(
    dashboard: AgileProductDashboard,
    assessment: AssessmentView,
  ): Observable<InvitedParticipants> {
    return this.dialog
      .open<InvitedParticipants, AgileInviteDialogData, AgileInviteDialog>(AgileInviteDialog, {
        data: {
          assessment,
          productName: dashboard.product.name,
          message: assessment.invitationText ?? dashboard.settings.invitationText,
        },
      })
      .closed.pipe(
        filter((invited): invited is InvitedParticipants => !!invited),
        tap((invited) => this.notifier.success(invitedText(dashboard, invited))),
      );
  }

  remind(
    dashboard: AgileProductDashboard,
    assessment: AssessmentView,
    participant: Participant | null,
  ): Observable<RemindersSent> {
    return this.api
      .sendReminders(assessment.id, participant ? [participant.id] : null)
      .pipe(
        tap((sent) => this.notifier.success(remindedText(dashboard, sent.reminded, participant))),
      );
  }

  cancel(dashboard: AgileProductDashboard, assessment: AssessmentView): Observable<boolean> {
    return this.confirm(
      {
        title: 'Cancel assessment',
        message: cancelMessage(dashboard, assessment),
        confirmLabel: 'Cancel assessment',
        keepLabel: 'Keep the assessment',
        danger: true,
        run: () => this.api.cancelAssessment(assessment.id, assessment.version),
      },
      `The assessment of ${dashboard.product.name} was cancelled.`,
    );
  }

  remove(
    dashboard: AgileProductDashboard,
    assessment: AssessmentView,
    participant: Participant,
  ): Observable<boolean> {
    return this.confirm(
      {
        title: 'Remove participant',
        message: removeMessage(dashboard, participant),
        confirmLabel: 'Remove',
        keepLabel: 'Keep the invitation',
        danger: true,
        run: () => this.api.removeParticipant(assessment.id, participant.id),
      },
      `${personName(participant)} is no longer invited to the assessment of ${dashboard.product.name}.`,
    );
  }

  requestReport(
    dashboard: AgileProductDashboard,
    assessment: AssessmentView,
    again: boolean,
  ): Observable<AssessmentView | null> {
    return this.dialog
      .open<AssessmentView | StaleAction, AgileReportRequestDialogData, AgileReportRequestDialog>(
        AgileReportRequestDialog,
        {
          data: { assessment, productName: dashboard.product.name, again },
        },
      )
      .closed.pipe(
        filter((requested): requested is AssessmentView | StaleAction => !!requested),
        map((requested) => {
          if (isStale(requested)) {
            this.notifier.error(requested.stale);
            return null;
          }
          this.notifier.success(reportRequestedText(dashboard, requested, again));
          return requested;
        }),
      );
  }

  review(dashboard: AgileProductDashboard, assessment: AssessmentView): Observable<AssessmentView> {
    return this.api
      .startReview(assessment.id, assessment.version)
      .pipe(
        tap(() =>
          this.notifier.success(
            `The review of the assessment of ${dashboard.product.name} has started. You are its reviewer.`,
          ),
        ),
      );
  }

  upload(dashboard: AgileProductDashboard, assessment: AssessmentView): Observable<ReportView> {
    const first = assessment.stage !== 'COMPLETED' && assessment.reports === 0;
    return this.dialog
      .open<ReportView, AgileUploadDialogData, AgileUploadDialog>(AgileUploadDialog, {
        data: { assessment, productName: dashboard.product.name, settings: dashboard.settings },
      })
      .closed.pipe(
        filter((report): report is ReportView => !!report),
        tap((report) =>
          this.notifier.success(
            first
              ? `${report.fileName} was uploaded. The assessment of ${dashboard.product.name} is completed.`
              : `${report.fileName} was uploaded as a new version.`,
          ),
        ),
      );
  }

  private confirm(data: AgileConfirmDialogData, done: string): Observable<boolean> {
    return this.dialog
      .open<true | StaleAction, AgileConfirmDialogData, AgileConfirmDialog>(AgileConfirmDialog, {
        data: { ...data, reloadsOnConflict: true },
      })
      .closed.pipe(
        filter((closed): closed is true | StaleAction => closed === true || isStale(closed)),
        map((closed) => {
          if (isStale(closed)) {
            this.notifier.error(closed.stale);
            return false;
          }
          this.notifier.success(done);
          return true;
        }),
      );
  }
}
