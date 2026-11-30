import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { AdminArea, OneViewTab } from '../core/sections';

/** A part of the admin area: the pages that belong together under one name. */
export interface AdminPart {
  label: string;
  /** Where the part opens: its first page. */
  path: string;
  tabs: OneViewTab[];
}

/**
 * The parts of an admin area in the order their first page appears: the tabs of one group form a
 * part, a tab without a group is a part of its own. An area whose tabs name no group has no parts.
 */
export function adminParts(tabs: readonly OneViewTab[]): AdminPart[] {
  if (!tabs.some((tab) => tab.group)) {
    return [];
  }
  const parts = new Map<string, AdminPart>();
  for (const tab of tabs) {
    const label = tab.group ?? tab.label;
    const part = parts.get(label);
    if (part) {
      part.tabs.push(tab);
    } else {
      parts.set(label, { label, path: tab.path, tabs: [tab] });
    }
  }
  return [...parts.values()];
}

/** Whether the address is the page of the tab or a page below it. */
function shows(url: string, tab: OneViewTab): boolean {
  const path = url.split(/[?#]/)[0];
  return path === tab.path || path.startsWith(`${tab.path}/`);
}

/**
 * The frame of an admin area. An area with parts shows two levels: the parts first, then the pages
 * of the part that is open, so a part and its pages never stand side by side in one row. A part
 * with a single page shows no second level, and an area without parts shows its pages only.
 */
@Component({
  selector: 'ov-admin-page',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page admin">
      <header class="page-header">
        <div>
          <h1>{{ area().section.heading }}</h1>
          <p class="page-description">{{ area().section.description }}</p>
        </div>
      </header>
      @if (parts().length) {
        <nav class="part-bar" [attr.aria-label]="area().section.heading">
          @for (part of parts(); track part.label) {
            <a
              [routerLink]="part.path"
              [class.active]="part === openPart()"
              [attr.aria-current]="part === openPart() ? 'true' : null"
              >{{ part.label }}</a
            >
          }
        </nav>
      }
      @if (pages().length > 1 || !parts().length) {
        <nav
          class="tab-bar"
          [class.second-level]="parts().length"
          [attr.aria-label]="openPart()?.label ?? area().section.heading"
        >
          @for (tab of pages(); track tab.path) {
            <a [routerLink]="tab.path" routerLinkActive="active" ariaCurrentWhenActive="page">{{
              tab.label
            }}</a>
          }
        </nav>
      }
      <router-outlet />
    </div>
  `,
  styles: `
    .page-header {
      margin-bottom: 0;
      border-bottom: 0;
    }

    .part-bar,
    .tab-bar {
      display: flex;
      flex-wrap: wrap;
      margin-bottom: 12px;

      a {
        color: var(--ov-muted);
        font-weight: 500;
        text-decoration: none;
        white-space: nowrap;

        &:hover,
        &:focus-visible,
        &.active {
          color: var(--ov-navy);
        }
      }
    }

    .part-bar,
    .tab-bar:not(.second-level) {
      gap: 0 26px;
      border-bottom: 1px solid var(--ov-border);

      a {
        margin-bottom: -1px;
        padding: 6px 0 5px;
        border-bottom: 2px solid transparent;
        font-size: 13px;

        &.active {
          border-bottom-color: var(--ov-navy);
        }
      }
    }

    .part-bar a {
      font-size: 14px;
      font-weight: 600;
    }

    .tab-bar.second-level {
      gap: 6px;
      margin-top: -4px;

      a {
        padding: 3px 12px;
        border: 1px solid var(--ov-border);
        border-radius: 999px;
        background: #fff;
        font-size: 12.5px;

        &.active {
          border-color: var(--ov-navy);
          background: var(--ov-navy);
          color: #fff;
        }
      }
    }
  `,
})
export class AdminPage {
  readonly area = input.required<AdminArea>();

  private readonly router = inject(Router);
  private readonly url = toSignal(
    this.router.events.pipe(
      filter((event) => event instanceof NavigationEnd),
      map(() => this.router.url),
    ),
    { initialValue: this.router.url },
  );

  protected readonly parts = computed(() => adminParts(this.area().tabs));
  protected readonly openPart = computed(
    () => this.parts().find((part) => part.tabs.some((tab) => shows(this.url(), tab))) ?? null,
  );
  /** The pages on show: those of the open part, or every page of an area without parts. */
  protected readonly pages = computed(() =>
    this.parts().length ? (this.openPart()?.tabs ?? []) : this.area().tabs,
  );
}
