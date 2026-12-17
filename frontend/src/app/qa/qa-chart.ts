import {
  ChangeDetectionStrategy,
  Component,
  ViewEncapsulation,
  computed,
  input,
} from '@angular/core';
import { OvChart } from '@common/ui/chart';
import { QaChart, chartOptions } from './qa-charts';
import { figure, percent } from './qa-figures';

@Component({
  selector: 'ov-qa-chart',
  imports: [OvChart],
  changeDetection: ChangeDetectionStrategy.OnPush,
  encapsulation: ViewEncapsulation.None,
  styleUrl: './qa-chart.css',
  host: { class: 'ov-qa-chart' },
  template: `
    <ov-chart [options]="options()" [label]="chart().summary" />
    @if (chart().series.length > 1) {
      <div class="legend">
        @for (series of chart().series; track series.className) {
          <span><i class="swatch" [class]="series.className"></i>{{ series.name }}</span>
        }
      </div>
    }
    <div class="visually-hidden">
      <table>
        <caption>
          {{
            chart().title
          }}
        </caption>
        <thead>
          <tr>
            <th scope="col">{{ chart().categoryLabel }}</th>
            @for (series of chart().series; track series.className) {
              <th scope="col">{{ series.name }}</th>
            }
          </tr>
        </thead>
        <tbody>
          @for (category of chart().categories; track $index; let row = $index) {
            <tr>
              <th scope="row">{{ category }}</th>
              @for (series of chart().series; track series.className) {
                <td>{{ cell(series.data[row]) }}</td>
              }
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class QaChartView {
  readonly chart = input.required<QaChart>();

  protected readonly options = computed(() => chartOptions(this.chart()));

  protected cell(value: number | null | undefined): string {
    return this.chart().percent ? percent(value) : figure(value);
  }
}
