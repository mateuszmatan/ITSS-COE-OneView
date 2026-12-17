import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { dayText } from './agile-figures';
import { AssessmentView } from './agile-models';
import { reportable } from './agile-product-rules';

type StepState = 'done' | 'current' | 'pending';

interface LifecycleStep {
  key: string;
  label: string;
  detail: string | null;
  state: StepState;
}

const ALL_DONE = 6;

export function lifecycleStage(current: AssessmentView | null): number {
  switch (current?.stage) {
    case 'REQUESTED':
      return 0;
    case 'IN_PROGRESS':
      return reportable(current) ? 2 : 1;
    case 'REPORT_REQUESTED':
      return 3;
    case 'UNDER_REVIEW':
      return 4;
    case 'COMPLETED':
      return ALL_DONE;
    default:
      return -1;
  }
}

export function lifecycle(current: AssessmentView | null, threshold: number): LifecycleStep[] {
  const stage = lifecycleStage(current);
  const required = `${current?.thresholdPercent ?? threshold}% participation`;
  const steps: Omit<LifecycleStep, 'state'>[] = [
    { key: 'requested', label: 'Requested', detail: day(current?.requestedAt) },
    { key: 'in-progress', label: 'In progress', detail: day(current?.startedAt) },
    {
      key: 'threshold',
      label: 'Threshold reached',
      detail: day(current?.thresholdReachedAt) ?? required,
    },
    { key: 'report-requested', label: 'Report requested', detail: day(current?.reportRequestedAt) },
    { key: 'under-review', label: 'Under review', detail: day(current?.reviewStartedAt) },
    { key: 'completed', label: 'Completed', detail: day(current?.completedAt) },
  ];
  return steps.map((step, index) => ({
    ...step,
    state: index < stage ? 'done' : index === stage ? 'current' : 'pending',
  }));
}

function day(moment: string | null | undefined): string | null {
  return moment ? dayText(moment) : null;
}

@Component({
  selector: 'ov-agile-lifecycle',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ol class="steps" aria-label="Steps of the assessment">
      @for (step of steps(); track step.key) {
        <li
          class="step"
          [class.done]="step.state === 'done'"
          [class.current]="step.state === 'current'"
          [attr.aria-current]="step.state === 'current' ? 'step' : null"
        >
          <span class="label">
            {{ step.label }}
            @if (step.state === 'done') {
              <span class="visually-hidden">(done)</span>
            }
          </span>
          @if (step.detail) {
            <span class="when">{{ step.detail }}</span>
          }
        </li>
      }
    </ol>
  `,
  styles: `
    :host {
      display: block;
    }

    .steps {
      display: grid;
      grid-template-columns: repeat(6, minmax(0, 1fr));
      margin: 2px 0 0;
      padding: 0;
      list-style: none;
      counter-reset: step;
    }

    .step {
      position: relative;
      display: flex;
      flex-direction: column;
      align-items: center;
      min-width: 0;
      padding: 0 4px;
      color: var(--ov-muted);
      font-size: 12px;
      text-align: center;
      counter-increment: step;

      &::before {
        content: counter(step);
        position: relative;
        z-index: 1;
        display: grid;
        place-items: center;
        width: 26px;
        height: 26px;
        margin-bottom: 4px;
        border: 2px solid var(--ov-border);
        background: var(--ov-card);
        color: var(--ov-muted);
        font-size: 11px;
        font-weight: 700;
      }

      &::after {
        content: '';
        position: absolute;
        top: 12px;
        left: calc(-50% + 13px);
        right: calc(50% + 13px);
        height: 2px;
        background: var(--ov-border);
      }

      &:first-child::after {
        display: none;
      }

      &.done {
        color: var(--ov-text);

        &::before {
          content: '\\2713';
          border-color: var(--ov-success);
          background: var(--ov-success);
          color: var(--ov-card);
        }
      }

      &.done::after,
      &.current::after {
        background: var(--ov-success);
      }

      &.current {
        color: var(--ov-navy);
        font-weight: 600;

        &::before {
          border-color: var(--ov-navy);
          color: var(--ov-navy);
        }
      }
    }

    .label {
      overflow-wrap: anywhere;
    }

    .when {
      color: var(--ov-muted);
      font-size: 11px;
      font-weight: 400;
    }

    @media (max-width: 800px) {
      .steps {
        grid-template-columns: 1fr;
        gap: 6px;
      }

      .step {
        flex-flow: row wrap;
        align-items: center;
        gap: 2px 8px;
        padding: 0;
        text-align: left;

        &::before {
          flex: none;
          margin-bottom: 0;
        }

        &::after {
          display: none;
        }
      }
    }
  `,
})
export class AgileLifecycle {
  readonly current = input.required<AssessmentView | null>();
  readonly threshold = input.required<number>();

  protected readonly steps = computed(() => lifecycle(this.current(), this.threshold()));
}
