import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { OneViewContext } from '@common/context/oneview-context';
import { AgileAccess } from './agile-models';

export const NO_ROLE_FOR_PAGE = 'Your roles in Agile COE do not cover this page.';

export function deniedReason(error: unknown): string {
  const body: unknown = error instanceof HttpErrorResponse ? error.error : null;
  const detail = body && typeof body === 'object' ? (body as { detail?: unknown }).detail : null;
  return typeof detail === 'string' && detail.trim() ? detail.trim() : NO_ROLE_FOR_PAGE;
}

interface Place {
  key: string;
  label: string;
  departmentId: number | null;
  productId: number | null;
}

@Component({
  selector: 'ov-agile-no-access',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card empty-state no-access" role="alert">
      <h3>You do not have access</h3>
      <p class="reason">{{ reason() }}</p>
      @if (places().length) {
        <p class="hint">Your roles in Agile COE let you open:</p>
        <ul class="places">
          @for (place of places(); track place.key) {
            <li>
              <button type="button" class="btn btn-outline-primary" (click)="open(place)">
                {{ place.label }}
              </button>
            </li>
          }
        </ul>
      } @else {
        <p class="hint">
          An administrator of Agile COE gives people their roles in OneView Admin, under Roles and
          permissions.
        </p>
      }
    </section>
  `,
  styles: `
    :host {
      display: block;
    }

    .no-access {
      margin-bottom: 12px;
      border-left: 3px solid var(--ov-warning);
    }

    .reason {
      color: var(--ov-text);
      font-weight: 600;
    }

    .hint {
      margin-bottom: 8px;
    }

    .places {
      display: flex;
      flex-wrap: wrap;
      justify-content: center;
      gap: 6px;
      margin: 0;
      padding: 0;
      list-style: none;
    }
  `,
})
export class AgileNoAccess {
  readonly error = input.required<unknown>();
  readonly access = input<AgileAccess | null>(null);

  private readonly context = inject(OneViewContext);

  protected readonly reason = computed(() => deniedReason(this.error()));

  protected readonly places = computed<Place[]>(() => {
    const access = this.access();
    if (!access) {
      return [];
    }
    const scope = this.context.scope();
    const places = new Map<string, Place>();
    if (access.executive && this.context.level() !== 'bbh') {
      places.set('all', {
        key: 'all',
        label: 'All departments',
        departmentId: null,
        productId: null,
      });
    }
    for (const role of access.roles) {
      if (role.productId !== null && role.productId !== scope.productId) {
        places.set(`product-${role.productId}`, {
          key: `product-${role.productId}`,
          label: `Product ${role.productName ?? role.productId}`,
          departmentId: null,
          productId: role.productId,
        });
      } else if (role.productId === null && role.departmentId !== null) {
        if (!role.departmentDashboard) {
          for (const product of this.context.applications()) {
            if (product.departmentId === role.departmentId && product.id !== scope.productId) {
              places.set(`product-${product.id}`, {
                key: `product-${product.id}`,
                label: `Product ${product.name}`,
                departmentId: null,
                productId: product.id,
              });
            }
          }
        } else if (role.departmentId !== scope.departmentId || scope.productId !== null) {
          places.set(`department-${role.departmentId}`, {
            key: `department-${role.departmentId}`,
            label: `Department ${role.departmentName ?? role.departmentId}`,
            departmentId: role.departmentId,
            productId: null,
          });
        }
      }
    }
    return [...places.values()];
  });

  protected open(place: Place): void {
    if (place.productId !== null) {
      this.context.chooseApplication(place.productId);
    } else {
      this.context.choose(place.departmentId);
    }
  }
}
