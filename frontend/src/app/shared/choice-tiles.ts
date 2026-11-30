import { ChangeDetectionStrategy, Component, input, model } from '@angular/core';

export interface Choice<T> {
  value: T;
  label: string;
  description?: string;
  note?: string;
  /** A choice that is shown but cannot be made, with its note saying why. */
  disabled?: boolean;
}

@Component({
  selector: 'ov-choice-tiles',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="tiles"
      role="radiogroup"
      [attr.aria-label]="label()"
      [style.--columns]="options().length"
    >
      @for (option of options(); track option.value) {
        <button
          type="button"
          role="radio"
          class="tile"
          [class.selected]="option.value === value()"
          [disabled]="option.disabled"
          [attr.aria-checked]="option.value === value()"
          [attr.aria-label]="option.label"
          [attr.aria-description]="describe(option)"
          (click)="value.set(option.value)"
        >
          <span class="tile-label">{{ option.label }}</span>
          @if (option.note) {
            <span class="tag tile-note">{{ option.note }}</span>
          }
          @if (option.description) {
            <span class="tile-description">{{ option.description }}</span>
          }
        </button>
      }
    </div>
  `,
  styles: `
    .tiles {
      display: grid;
      grid-template-columns: repeat(var(--columns), minmax(0, 1fr));
      gap: 10px;
    }

    .tile {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: 3px;
      padding: 10px 12px;
      border: 1px solid var(--ov-border);
      background: var(--ov-card);
      color: inherit;
      font: inherit;
      text-align: left;
      cursor: pointer;

      &:hover:not(:disabled) {
        border-color: var(--ov-navy-light);
      }

      &:disabled {
        background: var(--ov-bg, #f6f7f9);
        cursor: not-allowed;

        .tile-label,
        .tile-description {
          color: var(--ov-muted);
        }
      }

      &:focus-visible {
        outline: 2px solid var(--ov-navy);
        outline-offset: 1px;
      }

      &.selected {
        border-color: var(--ov-navy);
        box-shadow: inset 0 0 0 1px var(--ov-navy);
        background: var(--ov-info-bg);
      }
    }

    .tile-label {
      font-size: 14px;
      font-weight: 600;
      color: var(--ov-navy);
    }

    .tile-note {
      margin: 1px 0 2px;
    }

    .tile-description {
      color: var(--ov-muted);
      font-size: 12px;
    }

    @media (max-width: 700px) {
      .tiles {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class ChoiceTiles<T> {
  readonly options = input.required<readonly Choice<T>[]>();
  readonly label = input.required<string>();
  readonly value = model<T | null>(null);

  protected describe(option: Choice<T>): string | null {
    return [option.description, option.note].filter(Boolean).join(' ') || null;
  }
}
