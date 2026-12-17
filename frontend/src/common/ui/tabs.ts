import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  inject,
  input,
  model,
} from '@angular/core';
import { uniqueId } from './form-field';

export interface OvTab {
  key: string;
  label: string;
  count?: number;
}

const STEPS: Record<string, number> = { ArrowRight: 1, ArrowDown: 1, ArrowLeft: -1, ArrowUp: -1 };

@Component({
  selector: 'ov-tabs',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'ov-tabs',
    role: 'tablist',
    '[attr.aria-label]': 'label()',
    '(keydown)': 'move($event)',
  },
  template: `
    @for (tab of tabs(); track tab.key) {
      <button
        type="button"
        role="tab"
        class="tab"
        [class.active]="tab.key === current()"
        [id]="tabId(tab.key)"
        [attr.aria-selected]="tab.key === current()"
        [attr.aria-controls]="panelId(tab.key)"
        [attr.tabindex]="tab.key === current() ? 0 : -1"
        (click)="selected.set(tab.key)"
      >
        {{ tab.label }}
        @if (tab.count !== undefined) {
          <span class="count">{{ tab.count }}</span>
        }
      </button>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      gap: 0 26px;
      margin-bottom: 12px;
      border-bottom: 1px solid var(--ov-border);
    }

    .tab {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      margin-bottom: -1px;
      padding: 6px 0 5px;
      border: 0;
      border-bottom: 2px solid transparent;
      background: none;
      color: var(--ov-muted);
      font: inherit;
      font-size: 13px;
      font-weight: 500;
      white-space: nowrap;
      cursor: pointer;

      &:hover,
      &.active {
        color: var(--ov-navy);
      }

      &.active {
        border-bottom-color: var(--ov-navy);
        font-weight: 600;
      }

      &:focus-visible {
        outline: 2px solid var(--ov-navy);
        outline-offset: 2px;
      }
    }
  `,
})
export class OvTabs {
  readonly tabs = input.required<readonly OvTab[]>();
  readonly selected = model.required<string>();
  readonly label = input<string>();
  readonly name = input(uniqueId('ov-tabs'));

  private readonly element = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly current = computed(() => {
    const tabs = this.tabs();
    return tabs.some((tab) => tab.key === this.selected()) ? this.selected() : tabs[0]?.key;
  });

  tabId(key: string): string {
    return `${this.name()}-tab-${key}`;
  }

  panelId(key: string): string {
    return `${this.name()}-panel-${key}`;
  }

  protected move(event: KeyboardEvent): void {
    const tabs = this.tabs();
    const at = tabs.findIndex((tab) => tab.key === this.current());
    const to =
      event.key === 'Home'
        ? 0
        : event.key === 'End'
          ? tabs.length - 1
          : STEPS[event.key]
            ? (at + STEPS[event.key] + tabs.length) % tabs.length
            : -1;
    if (at < 0 || to < 0) {
      return;
    }
    event.preventDefault();
    this.selected.set(tabs[to].key);
    this.element.querySelectorAll<HTMLButtonElement>('button[role=tab]')[to]?.focus();
  }
}
