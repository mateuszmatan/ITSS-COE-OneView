import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { counted } from '@common/shared/formatting';
import { NONE, dayText, percentText } from './agile-figures';
import { AgileProductDashboard, AssessmentView } from './agile-models';
import { scoreText } from './agile-product-rules';
import { AssessmentStatusChip, maturityText } from './assessment-status';

export function participationText(assessment: AssessmentView): string {
  if (assessment.stage === 'REQUESTED' || (!assessment.startedAt && assessment.invited === 0)) {
    return NONE;
  }
  if (assessment.invited === 0) {
    return 'Nobody invited';
  }
  return `${assessment.responded} of ${assessment.invited} (${percentText(assessment.participationRate)})`;
}

export function closedOn(assessment: AssessmentView): string {
  if (assessment.stage === 'CANCELLED') {
    return `Cancelled ${dayText(assessment.cancelledAt)}`;
  }
  return assessment.completedAt ? dayText(assessment.completedAt) : NONE;
}

@Component({
  selector: 'ov-agile-product-history',
  imports: [AssessmentStatusChip],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: './agile-product-tabs.scss',
  template: `
    @let d = dashboard();
    <section class="card history">
      <header class="card-header">
        <h2>Assessment history</h2>
        <span class="muted">{{ count() }}</span>
      </header>
      @if (d.history.length === 0) {
        <p class="empty">{{ d.product.name }} has no assessment yet.</p>
      } @else {
        <p class="section-help">
          Every assessment of {{ d.product.name }}, the newest first. Open an earlier one to see its
          participation, results and reports; it is shown read-only.
        </p>
        <div class="table-scroll">
          <table class="plain" aria-label="Assessments of the product, newest first">
            <thead>
              <tr>
                <th scope="col">Requested</th>
                <th scope="col">Status</th>
                <th scope="col">Participation</th>
                <th scope="col">Maturity</th>
                <th scope="col">Completed</th>
                <th scope="col"><span class="visually-hidden">Open</span></th>
              </tr>
            </thead>
            <tbody>
              @for (row of d.history; track row.id) {
                <tr class="assessment" [class.shown]="row.id === shownId()">
                  <td class="nowrap">{{ dayText(row.requestedAt) }}</td>
                  <td>
                    @if (row.stage === 'CANCELLED') {
                      <span class="chip neutral">Cancelled</span>
                    } @else {
                      <ov-assessment-status [status]="row.status" />
                    }
                    @if (row.id === currentId()) {
                      <span class="detail">Current assessment</span>
                    }
                  </td>
                  <td class="nowrap">{{ participation(row) }}</td>
                  <td class="nowrap">
                    {{ scoreText(d, row, maturityText) }}
                    @if (row.preliminary && row.overallScore !== null) {
                      <span class="chip neutral">Preliminary</span>
                    }
                  </td>
                  <td class="nowrap">{{ closedOn(row) }}</td>
                  <td class="nowrap">
                    @if (row.id === shownId()) {
                      <span class="muted">Shown</span>
                    } @else {
                      <button
                        type="button"
                        class="btn btn-link open"
                        [attr.aria-label]="
                          'Open the assessment requested on ' + dayText(row.requestedAt)
                        "
                        (click)="opened.emit(row.id === currentId() ? null : row.id)"
                      >
                        Open
                      </button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>
  `,
})
export class AgileProductHistory {
  readonly dashboard = input.required<AgileProductDashboard>();
  readonly shownId = input<number | null>(null);
  readonly opened = output<number | null>();

  protected readonly dayText = dayText;
  protected readonly maturityText = maturityText;
  protected readonly scoreText = scoreText;
  protected readonly participation = participationText;
  protected readonly closedOn = closedOn;

  protected readonly currentId = computed(() => this.dashboard().current?.id ?? null);
  protected readonly count = computed(() => counted(this.dashboard().history.length, 'assessment'));
}
