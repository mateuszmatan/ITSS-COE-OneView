import {
  ChangeDetectionStrategy,
  Component,
  ViewEncapsulation,
  computed,
  input,
} from '@angular/core';
import { OvChart } from '@common/ui/chart';
import { AgileChart, agileChartOptions, chartValue, legendOf } from './agile-charts';

@Component({
  selector: 'ov-agile-chart',
  imports: [OvChart],
  changeDetection: ChangeDetectionStrategy.OnPush,
  encapsulation: ViewEncapsulation.None,
  styleUrl: './agile-chart.css',
  host: { class: 'ov-agile-chart' },
  template: `
    @if (chart().empty; as nothing) {
      <p class="chart-empty">{{ nothing }}</p>
    } @else {
      <ov-chart [options]="options()" [label]="chart().summary" />
      @if (legend().length) {
        <div class="legend">
          @for (entry of legend(); track entry.className) {
            <span><i class="swatch" [class]="entry.className"></i>{{ entry.label }}</span>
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
    }
  `,
})
export class AgileChartView {
  readonly chart = input.required<AgileChart>();

  protected readonly options = computed(() => agileChartOptions(this.chart()));
  protected readonly legend = computed(() => legendOf(this.chart()));

  protected cell(value: number | null | undefined): string {
    return chartValue(this.chart(), value);
  }
}
