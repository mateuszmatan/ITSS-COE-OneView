import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { uniqueId } from '@common/ui/form-field';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { AgileApi } from './agile-api';
import { staleAction } from './agile-confirm-dialog';
import { AgileDocuments, fetched, openFile, saveFile } from './agile-downloads';
import { NONE, dayText } from './agile-figures';
import { held } from './agile-held';
import {
  AgileDownload,
  AgileModel,
  AgileProductDashboard,
  AssessmentView,
  ReportView,
} from './agile-models';
import { AgileProductActions } from './agile-product-actions';
import {
  PENDING_CONFIRMATION,
  READ_ONLY,
  allowed,
  documentsReason,
  momentText,
  nextDueText,
  reportStatus,
  reportAction,
  reportsReason,
  reviewReason,
  sizeText,
  uploadReason,
  isPdf,
} from './agile-product-rules';

export const NOT_PDF = 'Only PDF files open in the browser; download the other files.';

export function newestFirst(reports: readonly ReportView[]): ReportView[] {
  return [...reports].sort(
    (a, b) => new Date(b.uploadedAt).getTime() - new Date(a.uploadedAt).getTime() || b.id - a.id,
  );
}

export function validityNote(dashboard: AgileProductDashboard): string {
  const months = dashboard.settings.validityMonths;
  return dashboard.settings.validityConfirmed
    ? `A completed assessment is valid for ${months} months; the next one is due when it runs out.`
    : `A completed assessment is valid for ${months} months (provisional, ${PENDING_CONFIRMATION}); the frequency of assessments is not confirmed yet.`;
}

export function coachText(dashboard: AgileProductDashboard): string {
  const { coach, coachEmail } = dashboard.product;
  if (coach && coachEmail) {
    return `${coach} (${coachEmail})`;
  }
  return coach ?? coachEmail ?? 'No agile coach is named for the team yet.';
}

export function requestedByText(assessment: AssessmentView): string {
  if (!assessment.reportRequestedAt) {
    return NONE;
  }
  const by = assessment.reportRequestedBy ? ` by ${assessment.reportRequestedBy}` : '';
  return `${momentText(assessment.reportRequestedAt)}${by}`;
}

export function reviewerText(assessment: AssessmentView): string {
  if (!assessment.reviewer) {
    return 'Nobody reviews the assessment yet.';
  }
  return assessment.reviewStartedAt
    ? `${assessment.reviewer}, since ${dayText(assessment.reviewStartedAt)}`
    : assessment.reviewer;
}

@Component({
  selector: 'ov-agile-product-reports',
  imports: [OvLoading, LoadError, AgileDocuments],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: './agile-product-tabs.scss',
  template: `
    @let d = dashboard();
    @let a = shown();
    <div class="grid">
      <section class="card report-status">
        <header class="card-header">
          <h2>Report</h2>
          <span class="chip status" [class]="statusTone()">{{ status() }}</span>
        </header>
        @if (a && a.stage !== 'REQUESTED') {
          <dl class="rows">
            <dt>Requested</dt>
            <dd class="requested">{{ requestedBy(a) }}</dd>
            @if (a.reportRecipient) {
              <dt>Recorded for</dt>
              <dd class="recipient">{{ a.reportRecipient }}</dd>
            }
            @if (a.reportNote) {
              <dt>Note</dt>
              <dd class="note">{{ a.reportNote }}</dd>
            }
            <dt>Agile coach of the team</dt>
            <dd class="coach">{{ coach() }}</dd>
            <dt>Reviewer</dt>
            <dd class="reviewer">{{ reviewer(a) }}</dd>
            @if (a.completedAt) {
              <dt>Completed</dt>
              <dd class="completed">{{ day(a.completedAt) }}</dd>
            }
          </dl>
        } @else {
          <p class="empty no-report">
            {{ d.product.name }} has no started assessment, so there is no report yet.
          </p>
        }
        @if (a && a.stage !== 'REQUESTED') {
          <ul class="action-list coach-actions">
            @if (report(); as request) {
              <li class="action request-report">
                <button
                  type="button"
                  class="btn"
                  [class.btn-primary]="!request.again"
                  [class.btn-outline-primary]="request.again"
                  [disabled]="request.reason !== null"
                  [attr.aria-describedby]="ids + '-request'"
                  (click)="requestReport(request.again)"
                >
                  {{ request.label }}
                </button>
                <p class="reason" [class.blocked]="!!request.reason" [id]="ids + '-request'">
                  {{ request.reason ?? requestHint(request.again) }}
                </p>
              </li>
            }
            <li class="action review">
              <button
                type="button"
                class="btn btn-outline-primary"
                [disabled]="reviewBlocked() !== null || busy()"
                [attr.aria-describedby]="ids + '-review'"
                (click)="review()"
              >
                Start review
              </button>
              <p class="reason" [class.blocked]="!!reviewBlocked()" [id]="ids + '-review'">
                {{ reviewBlocked() ?? 'Become the reviewer of the assessment.' }}
              </p>
            </li>
            <li class="action upload">
              <button
                type="button"
                class="btn btn-primary"
                [disabled]="uploadBlocked() !== null"
                [attr.aria-describedby]="ids + '-upload'"
                (click)="upload()"
              >
                Upload final report
              </button>
              <p class="reason" [class.blocked]="!!uploadBlocked()" [id]="ids + '-upload'">
                {{ uploadBlocked() ?? uploadHint() }}
              </p>
            </li>
          </ul>
          @if (error(); as message) {
            <div class="banner danger action-error" role="alert">{{ message }}</div>
          }
        }
      </section>

      <section class="card validity">
        <header class="card-header"><h2>Validity</h2></header>
        <dl class="rows">
          @if (a?.validUntil) {
            <dt>Valid until</dt>
            <dd class="valid-until">{{ day(a?.validUntil) }}</dd>
          }
          <dt>Next assessment due</dt>
          <dd class="next-due">{{ nextDue() }}</dd>
        </dl>
        <p class="hint validity-note">{{ validity() }}</p>
      </section>
    </div>

    @if (a && a.stage !== 'REQUESTED') {
      <section class="card drafts">
        <header class="card-header"><h2>Generated drafts</h2></header>
        <p class="section-help">
          OneView prepares these documents from the answers. They are drafts for the agile coaches,
          not the final report.
        </p>
        <ov-agile-documents [assessmentId]="a.id" [blocked]="draftsBlocked()" />
      </section>

      <section class="card final-report">
        <header class="card-header">
          <h2>Final report</h2>
          @if (reports().length > 1) {
            <span class="muted">{{ reports().length }} versions</span>
          }
        </header>
        @if (listBlocked(); as reason) {
          <p class="locked reports-blocked">{{ reason }}</p>
        } @else if (a.reports === 0) {
          <p class="empty no-final">No final report is uploaded yet.</p>
        } @else if (resource.error(); as failure) {
          <ov-load-error what="The final reports" [error]="failure" (retry)="resource.reload()" />
        } @else if (loaded()) {
          @if (resource.isLoading()) {
            <ov-loading />
          }
          @if (latest(); as report) {
            <div class="latest">
              <p class="file">
                <strong class="file-name">{{ report.fileName }}</strong>
                <span class="muted">{{ size(report.size) }}</span>
              </p>
              <p class="detail uploaded">
                Uploaded on {{ moment(report.uploadedAt) }} by {{ report.uploadedBy }}
              </p>
              @if (report.note) {
                <p class="report-note">{{ report.note }}</p>
              }
              <div class="toolbar">
                <button
                  type="button"
                  class="btn btn-outline-primary view"
                  [disabled]="!pdf(report) || busyReport() !== null"
                  [attr.aria-describedby]="pdf(report) ? null : ids + '-view'"
                  (click)="view(report)"
                >
                  View
                </button>
                <button
                  type="button"
                  class="btn btn-outline-primary download"
                  [disabled]="busyReport() !== null"
                  (click)="download(report)"
                >
                  Download
                </button>
                @if (!pdf(report)) {
                  <p class="reason" [id]="ids + '-view'">{{ notPdf }}</p>
                }
              </div>
            </div>
          }
          @if (downloadError(); as message) {
            <div class="banner danger download-error" role="alert">{{ message }}</div>
          }
          @if (reports().length > 1) {
            <h3>Uploaded versions</h3>
            <div class="table-scroll">
              <table class="plain" aria-label="Uploaded versions of the final report, newest first">
                <thead>
                  <tr>
                    <th scope="col">Version</th>
                    <th scope="col">File</th>
                    <th scope="col">Uploaded</th>
                    <th scope="col">Note</th>
                    <th scope="col"><span class="visually-hidden">Download</span></th>
                  </tr>
                </thead>
                <tbody>
                  @for (report of reports(); track report.id; let index = $index) {
                    <tr class="version">
                      <td class="number">{{ reports().length - index }}</td>
                      <td>
                        {{ report.fileName }}
                        <span class="detail">{{ size(report.size) }}</span>
                      </td>
                      <td class="nowrap">
                        {{ moment(report.uploadedAt) }}
                        <span class="detail">{{ report.uploadedBy }}</span>
                      </td>
                      <td>{{ report.note ?? none }}</td>
                      <td>
                        <button
                          type="button"
                          class="btn btn-link download-version"
                          [attr.aria-label]="
                            'Download ' + report.fileName + ' of ' + moment(report.uploadedAt)
                          "
                          [disabled]="busyReport() !== null"
                          (click)="download(report)"
                        >
                          Download
                        </button>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
        } @else {
          <ov-loading />
        }
      </section>
    }
  `,
  styles: `
    .card-header .chip {
      margin-left: auto;
    }

    .rows {
      display: grid;
      grid-template-columns: minmax(130px, auto) minmax(0, 1fr);
      gap: 4px 12px;
      margin: 0 0 8px;
      font-size: 12.5px;

      dt {
        color: var(--ov-muted);
        font-weight: 600;
      }

      dd {
        margin: 0;
        overflow-wrap: anywhere;
      }
    }

    .coach-actions {
      margin-top: 10px;
    }

    .file {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 10px;
      align-items: baseline;
      margin: 0;
    }

    .report-note {
      margin: 6px 0 0;
      white-space: pre-line;
    }

    h3 {
      margin: 14px 0 6px;
      font-size: 13px;
    }
  `,
})
export class AgileProductReports {
  readonly dashboard = input.required<AgileProductDashboard>();
  readonly assessment = input<AssessmentView | null>(null);
  readonly readOnly = input(false);
  readonly model = input<AgileModel | null>(null);
  readonly changed = output<void>();

  private readonly api = inject(AgileApi);
  private readonly actions = inject(AgileProductActions);

  protected readonly ids = uniqueId('ov-agile-reports');
  protected readonly none = NONE;
  protected readonly notPdf = NOT_PDF;
  protected readonly day = dayText;
  protected readonly moment = momentText;
  protected readonly size = sizeText;
  protected readonly requestedBy = requestedByText;
  protected readonly reviewer = reviewerText;
  protected readonly busy = signal(false);
  protected readonly busyReport = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly downloadError = signal<string | null>(null);

  protected readonly shown = computed(() => this.assessment() ?? this.dashboard().current);
  protected readonly status = computed(() => reportStatus(this.shown()));
  protected readonly statusTone = computed(() => {
    switch (this.shown()?.stage) {
      case 'COMPLETED':
        return 'success';
      case 'REPORT_REQUESTED':
      case 'UNDER_REVIEW':
        return 'info';
      default:
        return 'neutral';
    }
  });
  protected readonly coach = computed(() => coachText(this.dashboard()));
  protected readonly nextDue = computed(() => nextDueText(this.dashboard()));
  protected readonly validity = computed(() => validityNote(this.dashboard()));
  protected readonly report = computed(() =>
    this.readOnly() ? null : reportAction(this.dashboard(), this.shown(), this.model()),
  );
  protected readonly reviewBlocked = computed(() =>
    this.readOnly() ? READ_ONLY : reviewReason(this.dashboard(), this.shown(), this.model()),
  );
  protected readonly uploadBlocked = computed(() =>
    this.readOnly() ? READ_ONLY : uploadReason(this.dashboard(), this.shown(), this.model()),
  );
  protected readonly uploadHint = computed(() =>
    this.shown()?.stage === 'COMPLETED'
      ? 'Upload a new version of the final report.'
      : 'The first upload completes the assessment.',
  );
  protected readonly draftsBlocked = computed(() =>
    documentsReason(this.dashboard(), this.shown(), this.model()),
  );
  protected readonly listBlocked = computed(() => reportsReason(this.dashboard(), this.model()));

  protected readonly resource = rxResource({
    params: () => {
      const shown = this.shown();
      return shown && shown.reports > 0 && this.listBlocked() === null
        ? { id: shown.id, dashboard: this.dashboard() }
        : undefined;
    },
    stream: ({ params }) => this.api.reports(params.id),
  });
  private readonly list = held<ReportView[]>(
    () => String(this.shown()?.id ?? ''),
    () => (this.resource.hasValue() ? this.resource.value() : undefined),
  );
  protected readonly loaded = computed(() => this.list() !== undefined);
  protected readonly reports = computed(() => newestFirst(this.list() ?? []));
  protected readonly latest = computed(() => this.reports()[0] ?? null);

  protected pdf(report: ReportView): boolean {
    return isPdf(report.contentType, report.fileName);
  }

  protected review(): void {
    const shown = this.shown();
    if (!shown || this.reviewBlocked() !== null || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.actions
      .review(this.dashboard(), shown)
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => this.changed.emit(),
        error: (error) => {
          this.error.set(errorMessage(error));
          if (staleAction(error)) {
            this.changed.emit();
          }
        },
      });
  }

  protected requestHint(again: boolean): string {
    return again
      ? 'Send the report request to the agile coaches once more.'
      : 'Close the questionnaire and send the request with the drafts to the agile coaches.';
  }

  protected requestReport(again: boolean): void {
    const shown = this.shown();
    if (!shown || this.report()?.reason !== null) {
      return;
    }
    this.error.set(null);
    this.actions.requestReport(this.dashboard(), shown, again).subscribe(() => this.changed.emit());
  }

  protected upload(): void {
    const shown = this.shown();
    if (!shown || this.uploadBlocked() !== null) {
      return;
    }
    this.error.set(null);
    this.actions.upload(this.dashboard(), shown).subscribe(() => this.changed.emit());
  }

  protected view(report: ReportView): void {
    if (this.pdf(report)) {
      this.fetch(report, (file) => {
        openFile(file);
      });
    }
  }

  protected download(report: ReportView): void {
    this.fetch(report, saveFile);
  }

  private fetch(report: ReportView, use: (file: AgileDownload) => void): void {
    if (this.busyReport() !== null || !allowed(this.dashboard(), 'VIEW_REPORTS')) {
      return;
    }
    this.busyReport.set(report.id);
    this.downloadError.set(null);
    fetched(this.api.reportContent(report.id), use)
      .pipe(finalize(() => this.busyReport.set(null)))
      .subscribe((failure) => this.downloadError.set(failure));
  }
}
