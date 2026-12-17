import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ADMIN_QA } from '../core/sections';
import { QaChartView } from './qa-chart';
import { QaPlaceholder } from './qa-charts';

@Component({
  selector: 'ov-qa-placeholder',
  imports: [RouterLink, QaChartView],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let shown = placeholder();
    <p class="placeholder-label">Placeholder: no Grafana panel is configured for this chart</p>
    @if (shown.kind === 'chart') {
      <ov-qa-chart [chart]="shown.chart" />
    } @else if (shown.kind === 'figure') {
      <p class="placeholder-figure">
        <strong>{{ shown.value }}</strong> <span>{{ shown.caption }}</span>
      </p>
    } @else {
      <p class="placeholder-none">{{ shown.text }}</p>
    }
    <p class="placeholder-hint">
      For the administrator: set the panel of this chart under
      <a [routerLink]="adminPath">Admin, QM Metrics</a>, Grafana panels.
    </p>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 4px;
      height: 100%;
      min-width: 0;
    }

    p {
      margin: 0;
    }

    .placeholder-label {
      color: var(--ov-warning);
      font-size: 12px;
      font-weight: 600;
    }

    .placeholder-figure {
      display: flex;
      flex: 1;
      flex-direction: column;
      justify-content: center;

      strong {
        color: var(--ov-navy);
        font-family: var(--ov-serif);
        font-size: 28px;
        font-weight: 500;
        line-height: 1.2;
      }

      span {
        color: var(--ov-muted);
      }
    }

    .placeholder-none {
      display: flex;
      flex: 1;
      flex-direction: column;
      justify-content: center;
      color: var(--ov-muted);
    }

    .placeholder-hint {
      margin-top: auto;
      color: var(--ov-muted);
      font-size: 11.5px;
    }
  `,
})
export class QaPlaceholderView {
  readonly placeholder = input.required<QaPlaceholder>();
  protected readonly adminPath = ADMIN_QA.path;
}
