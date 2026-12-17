import { NgTemplateOutlet } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { Observable, finalize } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { staleAction } from './agile-confirm-dialog';
import { counted } from '@common/shared/formatting';
import { uniqueId } from '@common/ui/form-field';
import { ProgressBar } from '../shared/progress-bar';
import { AgileDocuments } from './agile-downloads';
import { dayText, respondedText } from './agile-figures';
import { AgileModel, AgileProductDashboard, AssessmentView } from './agile-models';
import { AgileProductActions } from './agile-product-actions';
import { AgileProductHistory } from './agile-product-history';
import {
  PENDING_CONFIRMATION,
  Reason,
  cancelReason,
  completedText,
  documentsReason,
  inviteReason,
  momentText,
  minimumSentence,
  neededText,
  pending,
  remindAllReason,
  reportAction,
  reportable,
  requestReason,
  scoreText,
  startReason,
  stillNeeded,
} from './agile-product-rules';
import { AssessmentStatusChip, maturityText } from './assessment-status';

export { PENDING_CONFIRMATION } from './agile-product-rules';

interface CompletionNote {
  text: string;
  reached: boolean;
}

type OverviewAction = 'request' | 'start' | 'invite' | 'remind' | 'cancel';

interface OverviewEntry {
  key: OverviewAction;
  label: string;
  hint: string;
  reason: Reason;
  danger: boolean;
}

export function completionNote(current: AssessmentView): CompletionNote {
  switch (current.stage) {
    case 'REPORT_REQUESTED':
      return {
        text: `The report was requested on ${dayText(current.reportRequestedAt)}. The questionnaire is closed.`,
        reached: true,
      };
    case 'UNDER_REVIEW':
      return {
        text: `Under review since ${dayText(current.reviewStartedAt)}. The questionnaire is closed.`,
        reached: true,
      };
    case 'COMPLETED':
      return { text: `Completed on ${dayText(current.completedAt)}.`, reached: true };
    default:
      if (current.thresholdReached && !reportable(current)) {
        return { text: minimumSentence(current.minimumResponses), reached: false };
      }
      if (reportable(current)) {
        return {
          text: current.thresholdReachedAt
            ? `Threshold reached on ${dayText(current.thresholdReachedAt)}. The report can be requested.`
            : 'Threshold reached. The report can be requested.',
          reached: true,
        };
      }
      return {
        text:
          current.invited === 0
            ? `At least ${current.thresholdPercent}% of the invited people have to respond before the report can be requested.`
            : `${counted(current.responsesNeeded, 'more response')} needed to reach ${current.thresholdPercent}% participation.`,
        reached: false,
      };
  }
}

export function previousAssessment(dashboard: AgileProductDashboard): AssessmentView | null {
  const current = dashboard.current?.id ?? null;
  return (
    dashboard.history.find(
      (assessment) => assessment.stage === 'COMPLETED' && assessment.id !== current,
    ) ?? null
  );
}

export function overviewActions(
  dashboard: AgileProductDashboard,
  model: AgileModel | null,
): OverviewEntry[] {
  const current = dashboard.current;
  const waiting = current?.stage === 'IN_PROGRESS' ? pending(current) : 0;
  return [
    {
      key: 'request',
      label: 'Request assessment',
      hint: 'Ask for a new assessment of the product. A system owner of the product starts it.',
      reason: requestReason(dashboard, model),
      danger: false,
    },
    {
      key: 'start',
      label: 'Start assessment',
      hint:
        current?.stage === 'REQUESTED'
          ? 'Open the requested assessment for responses and invite the team.'
          : 'Create an assessment, open its questionnaire for responses and invite the team.',
      reason: startReason(dashboard, model),
      danger: false,
    },
    {
      key: 'invite',
      label: 'Invite participants',
      hint: 'Invite more people by e-mail. Each person gets a personal link.',
      reason: inviteReason(dashboard, current, model),
      danger: false,
    },
    {
      key: 'remind',
      label:
        waiting > 0
          ? `Send reminder to everybody pending (${waiting})`
          : 'Send reminder to everybody pending',
      hint: 'Remind the invited people who have not responded yet.',
      reason: remindAllReason(dashboard, current, model),
      danger: false,
    },
    {
      key: 'cancel',
      label: 'Cancel assessment',
      hint: 'Stop the open assessment. A cancelled assessment cannot be opened again.',
      reason: cancelReason(dashboard, current, model),
      danger: true,
    },
  ];
}

@Component({
  selector: 'ov-agile-product-overview',
  imports: [
    NgTemplateOutlet,
    ProgressBar,
    AgileDocuments,
    AgileProductHistory,
    AssessmentStatusChip,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrls: ['./agile-dashboard.scss', './agile-product-tabs.scss'],
  template: `
    @let d = dashboard();
    <ng-template #reportButton>
      @if (report(); as action) {
        <div class="report-action">
          <button
            type="button"
            class="btn request-report"
            [class.btn-primary]="!action.again"
            [class.btn-outline-primary]="action.again"
            [disabled]="action.reason !== null"
            [attr.aria-describedby]="action.reason ? reportReasonId : null"
            (click)="requestReport(action.again)"
          >
            {{ action.label }}
          </button>
          @if (action.reason; as reason) {
            <p class="reason blocked report-reason" [id]="reportReasonId">{{ reason }}</p>
          }
        </div>
      }
    </ng-template>
    <div class="charts">
      <section class="card completion">
        <header class="card-header">
          <h2>Questionnaire completion</h2>
          @if (started(); as assessment) {
            <span class="muted">{{ assessment.thresholdPercent }}% participation required</span>
          }
        </header>
        @if (started(); as assessment) {
          <p class="responded">{{ responded() }}</p>
          <ov-progress-bar
            label="Questionnaire completion"
            [value]="assessment.participationRate ?? 0"
            [threshold]="assessment.thresholdPercent"
            [thresholdLabel]="assessment.thresholdPercent + '% required'"
            [tone]="assessment.thresholdReached ? 'success' : 'info'"
          />
          @if (assessment.stage === 'CANCELLED') {
            <p class="needed cancelled">
              The assessment was cancelled on {{ dayText(assessment.cancelledAt) }}.
            </p>
          } @else if (assessment.stage === 'IN_PROGRESS') {
            @if (canRequest()) {
              <div class="callout success report reached">
                <p>
                  <strong>Threshold reached{{ reachedOn() }}.</strong> Enough responses were
                  collected: the report can now be requested from the agile coaches. Requesting it
                  closes the questionnaire; the results and the drafts are shown from then on.
                </p>
                <ng-container [ngTemplateOutlet]="reportButton" />
              </div>
            } @else {
              <div class="callout warning report below">
                @if (missing(); as needed) {
                  <p>
                    <strong>{{ needed }}</strong> to unlock the report request.
                    @if (assessment.thresholdReached) {
                      {{ minimumSentence(assessment.minimumResponses) }}
                    }
                  </p>
                } @else {
                  <p>
                    <strong>Nobody is invited yet.</strong> Invite the team so that responses can
                    come in.
                  </p>
                }
                <ng-container [ngTemplateOutlet]="reportButton" />
              </div>
            }
          } @else {
            @if (note(); as state) {
              <p class="needed" [class.reached]="state.reached">{{ state.text }}</p>
            }
            @if (assessment.reportRequestedAt) {
              <div class="callout report requested">
                <p>
                  <strong>Report requested on {{ momentText(assessment.reportRequestedAt) }}</strong
                  >{{ requestedBy() }}. The request with the processed data (Excel), the draft
                  summary brief (Word) and the draft report (PowerPoint) was recorded for
                  {{ assessment.reportRecipient ?? 'the agile coaches' }}.
                </p>
                @if (assessment.reportNote) {
                  <p class="report-note">Note: {{ assessment.reportNote }}</p>
                }
                <ov-agile-documents [assessmentId]="assessment.id" [blocked]="drafts()" />
                <ng-container [ngTemplateOutlet]="reportButton" />
              </div>
            }
          }
        } @else if (shown(); as requested) {
          <p class="chart-empty waiting">
            The assessment was requested on {{ dayText(requested.requestedAt) }} by
            {{ requested.requestedBy }}. A system owner of the product starts it and invites the
            team to the questionnaire.
          </p>
        } @else {
          <p class="chart-empty none">
            {{ d.product.name }} has no assessment yet. The questionnaire opens when an assessment
            is requested and started.
          </p>
        }
      </section>

      @if (!readOnly()) {
        <section class="card actions-card">
          <header class="card-header">
            <h2>Actions</h2>
          </header>
          <ul class="action-list">
            @for (entry of entries(); track entry.key) {
              <li class="action" [class]="entry.key">
                <button
                  type="button"
                  class="btn"
                  [class.btn-outline-primary]="!entry.danger"
                  [class.btn-outline-danger]="entry.danger"
                  [disabled]="entry.reason !== null || busy()"
                  [attr.aria-describedby]="actionId + '-' + entry.key"
                  (click)="run(entry.key)"
                >
                  {{ entry.label }}
                </button>
                <p
                  class="reason"
                  [class.blocked]="entry.reason !== null"
                  [id]="actionId + '-' + entry.key"
                >
                  {{ entry.reason ?? entry.hint }}
                </p>
              </li>
            }
          </ul>
          @if (error(); as message) {
            <div class="banner danger" role="alert">{{ message }}</div>
          }
        </section>
      }

      <section class="card facts assessment">
        <header class="card-header">
          <h2>{{ factsTitle() }}</h2>
        </header>
        @if (shown(); as current) {
          <dl class="rows">
            @if (readOnly()) {
              <dt>Status</dt>
              <dd>
                @if (current.stage === 'CANCELLED') {
                  <span class="chip neutral">Cancelled</span>
                } @else {
                  <ov-assessment-status [status]="current.status" />
                }
              </dd>
            }
            <dt>Requested</dt>
            <dd>{{ dayText(current.requestedAt) }} by {{ current.requestedBy }}</dd>
            @if (current.requestNote) {
              <dt>Note</dt>
              <dd class="request-note">{{ current.requestNote }}</dd>
            }
            @if (current.startedAt) {
              <dt>Started</dt>
              <dd>
                {{ dayText(current.startedAt) }}
                @if (current.startedBy) {
                  by {{ current.startedBy }}
                }
              </dd>
            }
            @if (current.ownerEmail) {
              <dt>Assessment owner</dt>
              <dd>{{ current.ownerEmail }}</dd>
            }
            @if (current.dueOn) {
              <dt>Deadline</dt>
              <dd>{{ dayText(current.dueOn) }}</dd>
            }
            @if (current.completedAt) {
              <dt>Completed</dt>
              <dd>{{ dayText(current.completedAt) }}</dd>
            }
            @if (current.validUntil) {
              <dt>Valid until</dt>
              <dd>{{ dayText(current.validUntil) }}</dd>
            }
            @if (current.cancelledAt) {
              <dt>Cancelled</dt>
              <dd>{{ dayText(current.cancelledAt) }}</dd>
            }
            @if (current.resultsVisible) {
              <dt>Overall maturity</dt>
              <dd>
                {{ scoreText(d, current, maturityText) }}
                @if (current.preliminary && current.overallScore !== null) {
                  <span class="chip neutral pending">Preliminary</span>
                }
              </dd>
            }
          </dl>
        } @else {
          <p class="chart-empty none">Nobody has requested an assessment of this product yet.</p>
        }
      </section>

      @if (!readOnly()) {
        <section class="card facts previous">
          <header class="card-header">
            <h2>Previous assessment</h2>
          </header>
          @if (previous(); as last) {
            <dl class="rows">
              <dt>Completed</dt>
              <dd>{{ dayText(last.completedAt) }}</dd>
              <dt>Overall maturity</dt>
              <dd>{{ scoreText(d, last, maturityText) }}</dd>
              <dt>Participation</dt>
              <dd>{{ respondedText(last.responded, last.invited) }}</dd>
              @if (last.validUntil) {
                <dt>Valid until</dt>
                <dd>{{ dayText(last.validUntil) }}</dd>
              }
              <dt>Final reports</dt>
              <dd>{{ reportsText(last.reports) }}</dd>
            </dl>
          } @else {
            <p class="chart-empty none">
              No earlier assessment of {{ d.product.name }} was completed.
            </p>
          }
        </section>
      }

      <section class="card facts rules">
        <header class="card-header">
          <h2>Assessment rules</h2>
        </header>
        <dl class="rows">
          <dt>Participation threshold</dt>
          <dd>{{ d.settings.participationThreshold }}% of the invited people</dd>
          <dt>Minimum of responses</dt>
          <dd>
            {{ d.settings.minimumResponses }} responses, so that no single person's answers can be
            read
            <span class="chip warning pending">{{ pendingConfirmation }}</span>
          </dd>
          <dt>Assessment frequency</dt>
          <dd>
            A completed assessment is valid for {{ months() }}
            @if (!d.settings.validityConfirmed) {
              <span class="chip warning pending">{{ pendingConfirmation }}</span>
            }
          </dd>
          <dt>Time to respond</dt>
          <dd>{{ days(d.settings.responseDays) }} from the start of the assessment</dd>
          <dt>Reminder due</dt>
          <dd>{{ days(d.settings.reminderAfterDays) }} after the invitation</dd>
        </dl>
      </section>
    </div>

    <ov-agile-product-history
      [dashboard]="d"
      [shownId]="shown()?.id ?? null"
      (opened)="opened.emit($event)"
    />
  `,
})
export class AgileProductOverview {
  readonly dashboard = input.required<AgileProductDashboard>();
  readonly assessment = input<AssessmentView | null>(null);
  readonly readOnly = input(false);
  readonly model = input<AgileModel | null>(null);
  readonly ownerEmail = input<string | null>(null);
  readonly changed = output<void>();
  readonly opened = output<number | null>();

  private readonly actions = inject(AgileProductActions);

  protected readonly pendingConfirmation = PENDING_CONFIRMATION;
  protected readonly dayText = dayText;
  protected readonly momentText = momentText;
  protected readonly maturityText = maturityText;
  protected readonly scoreText = scoreText;
  protected readonly minimumSentence = minimumSentence;
  protected readonly respondedText = respondedText;
  protected readonly actionId = uniqueId('ov-agile-action');
  protected readonly reportReasonId = uniqueId('ov-agile-report-reason');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly shown = computed(() => this.assessment() ?? this.dashboard().current);
  protected readonly started = computed(() => {
    const shown = this.shown();
    return shown && shown.stage !== 'REQUESTED' ? shown : null;
  });
  protected readonly responded = computed(() => {
    const started = this.started();
    return started ? completedText(started.responded, started.invited) : '';
  });
  protected readonly note = computed(() => {
    const started = this.started();
    return started ? completionNote(started) : null;
  });
  protected readonly missing = computed(() => {
    const started = this.started();
    return started && started.invited > 0 ? neededText(stillNeeded(started)) : null;
  });
  protected readonly canRequest = computed(() => {
    const started = this.started();
    return !!started && reportable(started);
  });
  protected readonly reachedOn = computed(() => {
    const reached = this.started()?.thresholdReachedAt;
    return reached ? ` on ${dayText(reached)}` : '';
  });
  protected readonly requestedBy = computed(() => {
    const by = this.started()?.reportRequestedBy;
    return by ? ` by ${by}` : '';
  });
  protected readonly report = computed(() =>
    this.readOnly() ? null : reportAction(this.dashboard(), this.started(), this.model()),
  );
  protected readonly drafts = computed(() =>
    documentsReason(this.dashboard(), this.started(), this.model()),
  );
  protected readonly entries = computed(() => overviewActions(this.dashboard(), this.model()));
  protected readonly previous = computed(() => previousAssessment(this.dashboard()));
  protected readonly factsTitle = computed(() => {
    const shown = this.shown();
    return this.readOnly() && shown
      ? `Assessment requested on ${dayText(shown.requestedAt)}`
      : 'Current assessment';
  });
  protected readonly months = computed(() =>
    counted(this.dashboard().settings.validityMonths, 'month'),
  );

  protected days(count: number): string {
    return counted(count, 'day');
  }

  protected reportsText(count: number): string {
    return count === 0 ? 'None uploaded' : `${counted(count, 'report')} uploaded`;
  }

  protected run(key: OverviewAction): void {
    const entry = this.entries().find((candidate) => candidate.key === key);
    if (!entry || entry.reason !== null || this.busy()) {
      return;
    }
    this.error.set(null);
    this.flow(key).subscribe({
      next: () => this.changed.emit(),
      error: (error) => {
        this.error.set(errorMessage(error));
        if (staleAction(error)) {
          this.changed.emit();
        }
      },
    });
  }

  protected requestReport(again: boolean): void {
    const started = this.started();
    if (!started || this.report()?.reason !== null) {
      return;
    }
    this.actions
      .requestReport(this.dashboard(), started, again)
      .subscribe(() => this.changed.emit());
  }

  private flow(key: OverviewAction): Observable<unknown> {
    const dashboard = this.dashboard();
    const current = dashboard.current!;
    switch (key) {
      case 'request':
        return this.actions.request(dashboard);
      case 'start':
        return this.actions.start(dashboard, this.ownerEmail());
      case 'invite':
        return this.actions.invite(dashboard, current);
      case 'cancel':
        return this.actions.cancel(dashboard, current);
      default:
        this.busy.set(true);
        return this.actions
          .remind(dashboard, current, null)
          .pipe(finalize(() => this.busy.set(false)));
    }
  }
}
