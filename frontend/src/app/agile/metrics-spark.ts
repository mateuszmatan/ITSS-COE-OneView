import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Measurement, sparkline } from './metrics-rules';

@Component({
  selector: 'ov-agile-metric-spark',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { 'aria-hidden': 'true' },
  template: `
    @if (line(); as spark) {
      <svg
        [attr.width]="spark.width"
        [attr.height]="spark.height"
        [attr.viewBox]="'0 0 ' + spark.width + ' ' + spark.height"
        focusable="false"
      >
        @if (spark.target !== null) {
          <line
            class="target"
            x1="0"
            [attr.x2]="spark.width"
            [attr.y1]="spark.target"
            [attr.y2]="spark.target"
          />
        }
        <polyline class="values" [attr.points]="spark.points" />
        <circle class="last" r="2.5" [attr.cx]="spark.last.x" [attr.cy]="spark.last.y" />
      </svg>
    } @else if (showEmpty()) {
      <span class="no-data">no data yet</span>
    }
  `,
  styles: `
    :host {
      display: inline-block;
      line-height: 0;
      vertical-align: middle;
    }

    .target {
      stroke: var(--ov-danger);
      stroke-width: 1;
      stroke-dasharray: 3 3;
    }

    .values {
      fill: none;
      stroke: var(--ov-navy);
      stroke-width: 1.5;
    }

    .last {
      fill: var(--ov-navy);
    }

    .no-data {
      color: var(--ov-muted);
      font-size: 11.5px;
      line-height: 1.4;
    }
  `,
})
export class MetricSpark {
  readonly measurements = input.required<readonly Measurement[]>();
  readonly target = input<number | null>(null);
  readonly width = input(140);
  readonly height = input(36);
  readonly showEmpty = input(false);

  protected readonly line = computed(() =>
    sparkline(this.measurements(), this.target(), this.width(), this.height()),
  );
}
