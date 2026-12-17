import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { uniqueId } from '@common/ui/form-field';
import { AgileAccess, AgileModel } from './agile-models';
import { AgileViewer } from './agile-viewer';
import { roleLabel } from './assessment-status';

export const VIEW_AS_SENTENCE =
  'OneView has no sign-in yet. Choose a person to see Agile COE with their roles.';

type AccessRole = AgileAccess['roles'][number];

export function roleText(role: AccessRole, model?: AgileModel | null): string {
  const label = roleLabel(role.role, model);
  if (role.productId !== null) {
    return `${label} · ${role.productName ?? `product ${role.productId}`}`;
  }
  if (role.departmentId !== null) {
    return `${label} · ${role.departmentName ?? `department ${role.departmentId}`}`;
  }
  return role.pillar ? `${label} · pillar ${role.pillar}` : `${label} · everywhere`;
}

@Component({
  selector: 'ov-agile-view-as',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (visible()) {
      <aside class="view-as" [class.viewing]="viewing()" aria-label="View Agile COE as a person">
        <label class="who" [for]="selectId">View as</label>
        <select
          class="form-select form-select-sm person"
          [id]="selectId"
          [attr.aria-describedby]="sentenceId"
          (change)="choose($any($event.target).value)"
        >
          <option value="" [selected]="!viewing()">Administrator (yourself)</option>
          @for (email of people(); track email) {
            <option [value]="email" [selected]="email === viewing()">{{ email }}</option>
          }
        </select>
        <span class="sentence" [id]="sentenceId">{{ sentence }}</span>
        @if (viewing(); as email) {
          <ul class="roles" [attr.aria-label]="'Roles of ' + email">
            @for (role of roles(); track $index) {
              <li class="chip neutral">{{ role }}</li>
            } @empty {
              @if (known()) {
                <li class="chip neutral none">No role in Agile COE</li>
              }
            }
          </ul>
          <button type="button" class="btn btn-outline-primary back" (click)="back()">
            Back to administrator
          </button>
        }
      </aside>
    }
  `,
  styles: `
    :host {
      display: block;
    }

    .view-as {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 4px 10px;
      margin-bottom: 10px;
      padding: 4px 10px;
      border: 1px solid var(--ov-border);
      border-left: 3px solid var(--ov-neutral);
      background: var(--ov-card);
      font-size: 12px;

      &.viewing {
        border-left-color: var(--ov-warning);
        background: var(--ov-warning-bg);
      }
    }

    .who {
      margin: 0;
      color: var(--ov-muted);
      font-weight: 600;
      white-space: nowrap;
    }

    .person {
      width: auto;
      min-width: 200px;
      max-width: 100%;
    }

    .sentence {
      flex: 1 1 260px;
      color: var(--ov-muted);
    }

    .roles {
      display: flex;
      flex-wrap: wrap;
      gap: 4px;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .back {
      padding-top: 1px;
      padding-bottom: 1px;
      font-size: 12px;
      white-space: nowrap;
    }
  `,
})
export class AgileViewAs {
  readonly access = input<AgileAccess | null>(null);
  readonly model = input<AgileModel | null>(null);

  private readonly viewer = inject(AgileViewer);

  protected readonly sentence = VIEW_AS_SENTENCE;
  protected readonly selectId = uniqueId('ov-agile-view-as');
  protected readonly sentenceId = uniqueId('ov-agile-view-as-sentence');
  protected readonly viewing = this.viewer.viewAs;

  protected readonly known = computed(() => {
    const access = this.access();
    return !!access && access.viewingAs === this.viewing();
  });

  protected readonly visible = computed(() => {
    const access = this.access();
    return this.viewing() !== null || access?.administrator === true || !!access?.viewingAs;
  });

  protected readonly people = computed(() => {
    const people = this.access()?.people ?? [];
    const viewing = this.viewing();
    return viewing && !people.includes(viewing) ? [viewing, ...people] : people;
  });

  protected readonly roles = computed(() =>
    this.known() ? (this.access()?.roles ?? []).map((role) => roleText(role, this.model())) : [],
  );

  protected choose(email: string): void {
    this.viewer.view(email || null);
  }

  protected back(): void {
    this.viewer.backToAdministrator();
  }
}
