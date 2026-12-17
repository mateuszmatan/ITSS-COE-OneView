import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export type ProgressTone = 'info' | 'success' | 'warning' | 'danger' | 'neutral';

function share(value: number | null | undefined): number | null {
  return typeof value === 'number' && Number.isFinite(value)
    ? Math.min(100, Math.max(0, Math.round(value * 10) / 10))
    : null;
}

@Component({
  selector: 'ov-progress-bar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="track"
      role="progressbar"
      aria-valuemin="0"
      aria-valuemax="100"
      [attr.aria-valuenow]="shown()"
      [attr.aria-valuetext]="spoken()"
      [attr.aria-label]="label()"
    >
      <div class="fill" [class]="tone()" [style.width.%]="shown() ?? 0"></div>
      @if (mark() !== null) {
        <span class="threshold" aria-hidden="true" [style.left.%]="mark()"></span>
      }
    </div>
    <div class="caption">
      <span class="value">{{ valueText() }}</span>
      @if (thresholdLabel(); as note) {
        <span class="threshold-label">{{ note }}</span>
      }
    </div>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .track {
      position: relative;
      height: 8px;
      background: var(--ov-neutral-bg);
    }

    .fill {
      height: 100%;
      background: var(--ov-info);

      &.success {
        background: var(--ov-success);
      }

      &.warning {
        background: var(--ov-warning);
      }

      &.danger {
        background: var(--ov-danger);
      }

      &.neutral {
        background: var(--ov-neutral);
      }
    }

    .threshold {
      position: absolute;
      top: -3px;
      bottom: -3px;
      width: 2px;
      margin-left: -1px;
      background: var(--ov-text);
    }

    .caption {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      justify-content: space-between;
      gap: 0 12px;
      margin-top: 3px;
      font-size: 12px;
    }

    .value {
      color: var(--ov-text);
      font-weight: 600;
    }

    .threshold-label {
      color: var(--ov-muted);
    }
  `,
})
export class ProgressBar {
  readonly value = input<number | null>(null);
  readonly threshold = input<number | null>();
  readonly thresholdLabel = input<string>();
  readonly tone = input<ProgressTone>('info');
  readonly label = input('Progress');

  protected readonly shown = computed(() => share(this.value()));
  protected readonly mark = computed(() => share(this.threshold()));
  protected readonly valueText = computed(() => {
    const shown = this.shown();
    return shown === null ? 'No value yet' : `${shown}%`;
  });
  protected readonly spoken = computed(() =>
    [this.valueText(), this.thresholdLabel()].filter(Boolean).join(', '),
  );
}
