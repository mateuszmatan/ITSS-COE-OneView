import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { MetricStatus } from './agile-models';
import { METRIC_STATUSES } from './metrics-rules';

@Component({
  selector: 'ov-agile-metric-status',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<span class="chip" [class]="look().tone">{{ look().label }}</span>`,
})
export class MetricStatusChip {
  readonly status = input.required<MetricStatus>();

  protected readonly look = computed(
    () => METRIC_STATUSES[this.status()] ?? { label: this.status(), tone: 'neutral' },
  );
}
