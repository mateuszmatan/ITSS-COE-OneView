import { ChangeDetectionStrategy, Component, inject, input } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { uniqueId } from '@common/ui/form-field';
import { OvHelp } from '@common/ui/help';
import { TOGGLES } from '@common/ui/toggle-group';
import { QUALITY_RANGES } from './qa-figures';
import { QualityRange } from './qa-models';

@Component({
  selector: 'ov-qa-period',
  imports: [TOGGLES, OvHelp],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'ov-qa-period' },
  template: `
    <span class="period-label" [id]="labelId">Time period</span>
    <ov-help
      label="Time period"
      text="How far back the figures, the charts and the Grafana panels of this page reach. The address of the page keeps your choice."
    />
    <ov-toggle-group
      [value]="range()"
      (valueChange)="select($any($event))"
      [attr.aria-labelledby]="labelId"
    >
      @for (option of ranges; track option.value) {
        <button [ovToggle]="option.value">{{ option.label }}</button>
      }
    </ov-toggle-group>
  `,
  styles: `
    :host {
      display: inline-flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 4px 6px;
    }

    .period-label {
      color: var(--ov-muted);
      font-size: 12px;
      font-weight: 600;
    }
  `,
})
export class QaPeriod {
  readonly range = input.required<QualityRange>();

  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly ranges = QUALITY_RANGES;
  protected readonly labelId = uniqueId('ov-qa-period');

  protected select(range: QualityRange): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { range },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
