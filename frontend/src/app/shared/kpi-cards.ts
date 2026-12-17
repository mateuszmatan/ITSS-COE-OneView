import { ChangeDetectionStrategy, Component, input } from '@angular/core';

type KpiTone = 'info' | 'success' | 'warning' | 'danger' | 'neutral';

export interface KpiItem {
  label: string;
  value: string | number;
  hint?: string;
  tone?: KpiTone;
}

@Component({
  selector: 'ov-kpi-cards',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="stats" role="group" [attr.aria-label]="label()">
      @for (item of items(); track item.label) {
        <div class="stat" [class]="item.tone ?? 'info'">
          <strong>{{ item.value }}</strong
          >&ngsp;<span>{{ item.label }}</span>
          @if (item.hint) {
            &ngsp;<small class="hint">{{ item.hint }}</small>
          }
        </div>
      }
    </div>
  `,
  styles: `
    :host {
      display: block;
    }

    .stats {
      grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
    }

    .stat {
      flex-direction: column;
      gap: 0;
      min-width: 0;

      &.warning {
        border-left-color: var(--ov-warning);
      }
    }

    .hint {
      color: var(--ov-muted);
      font-size: 11px;
    }
  `,
})
export class KpiCards {
  readonly items = input.required<readonly KpiItem[]>();
  readonly label = input('Key figures');
}
