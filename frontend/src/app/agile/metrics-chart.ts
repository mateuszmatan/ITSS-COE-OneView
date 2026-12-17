import {
  ChangeDetectionStrategy,
  Component,
  ViewEncapsulation,
  computed,
  input,
} from '@angular/core';
import { plainText } from '@common/shared/formatting';
import { OvChart } from '@common/ui/chart';
import { dayText } from './agile-figures';
import { Measurement, numberText, valueText } from './metrics-rules';

const CHART_HEIGHT = 220;

function dayOf(date: string): number {
  const [year, month, day] = date.split('-').map(Number);
  return Date.UTC(year, month - 1, day);
}

export function measurementChartOptions(
  measurements: readonly Measurement[],
  target: number | null,
  unit: string | null,
): Record<string, unknown> {
  const shown = plainText((unit ?? '').replace(/[{}]/g, '').trim());
  const suffix = shown ? ` ${shown}` : '';
  return {
    chart: { type: 'line', height: CHART_HEIGHT, spacing: [12, 8, 8, 4] },
    xAxis: {
      type: 'datetime',
      tickLength: 0,
      labels: { format: '{value:%e %b %y}' },
    },
    yAxis: {
      title: { text: null },
      ...(target !== null && {
        softMin: target,
        softMax: target,
        plotLines: [
          {
            value: target,
            className: 'target',
            zIndex: 3,
            label: { text: `Target ${numberText(target)}${suffix}`, align: 'left', x: 4 },
          },
        ],
      }),
    },
    tooltip: {
      xDateFormat: '%e %b %Y',
      pointFormat: `{series.name}: <b>{point.y}</b>${suffix}<br/>`,
    },
    plotOptions: {
      series: { animation: false, marker: { enabled: true, radius: 3.5 } },
    },
    series: [
      {
        name: 'Measurement',
        className: 'measurement',
        data: measurements.map((measurement) => [dayOf(measurement.date), measurement.value]),
      },
    ],
  };
}

export function chartSummary(
  measurements: readonly Measurement[],
  target: number | null,
  unit: string | null,
): string {
  const values = measurements
    .map((measurement) => `${dayText(measurement.date)}: ${valueText(measurement.value, unit)}`)
    .join('; ');
  return target === null ? values : `${values}. Target ${valueText(target, unit)}`;
}

@Component({
  selector: 'ov-agile-metric-chart',
  imports: [OvChart],
  changeDetection: ChangeDetectionStrategy.OnPush,
  encapsulation: ViewEncapsulation.None,
  styleUrl: './metrics-chart.css',
  host: { class: 'ov-agile-metric-chart' },
  template: `
    @if (measurements().length === 0) {
      <p class="chart-empty">{{ empty() }}</p>
    } @else {
      <ov-chart [options]="options()" [label]="summary()" />
      <div class="visually-hidden">
        <table>
          <caption>
            {{
              caption()
            }}
          </caption>
          <thead>
            <tr>
              <th scope="col">Date</th>
              <th scope="col">Value</th>
            </tr>
          </thead>
          <tbody>
            @for (measurement of measurements(); track measurement.date) {
              <tr>
                <th scope="row">{{ day(measurement.date) }}</th>
                <td>{{ value(measurement.value) }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }
  `,
})
export class MetricChart {
  readonly measurements = input.required<readonly Measurement[]>();
  readonly target = input<number | null>(null);
  readonly unit = input<string | null>(null);
  readonly caption = input('Measurements');
  readonly empty = input('No measurements yet.');

  protected readonly day = dayText;
  protected readonly options = computed(() =>
    measurementChartOptions(this.measurements(), this.target(), this.unit()),
  );
  protected readonly summary = computed(() =>
    chartSummary(this.measurements(), this.target(), this.unit()),
  );

  protected value(value: number): string {
    return valueText(value, this.unit());
  }
}
