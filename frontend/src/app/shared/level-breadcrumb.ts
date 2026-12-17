import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { OneViewContext } from '@common/context/oneview-context';

interface Crumb {
  label: string;
  open: () => void;
}

@Component({
  selector: 'ov-level-breadcrumb',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <nav class="breadcrumb" aria-label="Breadcrumb">
      @for (crumb of crumbs(); track $index) {
        @if (!$first) {
          <span class="sep" aria-hidden="true">/</span>
        }
        @if ($last) {
          <span class="here" aria-current="page">{{ crumb.label }}</span>
        } @else {
          <button type="button" class="crumb" (click)="crumb.open()">{{ crumb.label }}</button>
        }
      }
    </nav>
  `,
  styles: `
    .crumb {
      padding: 0;
      border: 0;
      background: none;
      color: var(--ov-muted);
      font: inherit;
      cursor: pointer;

      &:hover {
        color: var(--ov-primary);
        text-decoration: underline;
      }

      &:focus-visible {
        outline: 2px solid var(--ov-navy);
        outline-offset: 2px;
      }
    }

    .here {
      color: var(--ov-text);
    }
  `,
})
export class LevelBreadcrumb {
  readonly area = input.required<string>();
  readonly department = input<string | null>();
  readonly application = input<string | null>();
  readonly departmentLabel = input('Business service');
  readonly applicationLabel = input('Application');

  private readonly context = inject(OneViewContext);

  protected readonly crumbs = computed<Crumb[]>(() => {
    const { departmentId, productId } = this.context.scope();
    const crumbs: Crumb[] = [{ label: this.area(), open: () => this.context.choose(null) }];
    if (departmentId !== null) {
      crumbs.push({
        label: this.department() ?? this.context.department()?.name ?? this.departmentLabel(),
        open: () => this.context.choose(departmentId),
      });
    }
    if (productId !== null) {
      crumbs.push({
        label: this.application() ?? this.context.application()?.name ?? this.applicationLabel(),
        open: () => this.context.choose(departmentId, productId),
      });
    }
    return crumbs;
  });
}
