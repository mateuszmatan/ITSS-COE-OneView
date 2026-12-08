import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { finalize, forkJoin } from 'rxjs';

export const CONTEXT_DEPARTMENT_KEY = 'oneview.department';
export const CONTEXT_APPLICATION_KEY = 'oneview.application';

export interface ContextScope {
  departmentId: number | null;
  productId: number | null;
}

export type ContextLevel = 'bbh' | 'department' | 'application';

export interface ContextDepartment {
  id: number;
  name: string;
}

export interface ContextApplication {
  id: number;
  code: string;
  name: string;
  departmentId: number | null;
  departmentName: string | null;
}

interface ContextLists {
  departments: ContextDepartment[];
  applications: ContextApplication[];
}

export function scopeParams(scope?: ContextScope | null): Record<string, number> {
  const params: Record<string, number> = {};
  if (scope?.departmentId != null) {
    params['departmentId'] = scope.departmentId;
  }
  if (scope?.productId != null) {
    params['productId'] = scope.productId;
  }
  return params;
}

export function inScope(
  scope: ContextScope,
  departmentId: number | null | undefined,
  productId?: number | null,
): boolean {
  if (scope.productId !== null) {
    return productId === scope.productId;
  }
  return scope.departmentId === null || departmentId === scope.departmentId;
}

export interface NamedApplication {
  productId: number;
  name: string;
  departmentId: number | null;
  departmentName: string | null;
}

export function scopeNameIn(
  scope: ContextScope,
  applications: readonly NamedApplication[],
  fallback: string,
): string {
  if (scope.productId !== null) {
    return (
      applications.find((application) => application.productId === scope.productId)?.name ??
      fallback
    );
  }
  if (scope.departmentId !== null) {
    return (
      applications.find((application) => application.departmentId === scope.departmentId)
        ?.departmentName ?? fallback
    );
  }
  return 'BBH';
}

function stored(key: string): number | null {
  try {
    const value = localStorage.getItem(key);
    return value && /^\d+$/.test(value) ? Number(value) : null;
  } catch {
    return null;
  }
}

function store(key: string, id: number | null): void {
  try {
    if (id === null) {
      localStorage.removeItem(key);
    } else {
      localStorage.setItem(key, String(id));
    }
  } catch {
    return;
  }
}

const byName = (a: { name: string }, b: { name: string }) =>
  a.name.localeCompare(b.name, undefined, { sensitivity: 'base' });

@Injectable({ providedIn: 'root' })
export class OneViewContext {
  private readonly http = inject(HttpClient);
  private readonly chosen = signal<ContextScope>({
    departmentId: stored(CONTEXT_DEPARTMENT_KEY),
    productId: stored(CONTEXT_APPLICATION_KEY),
  });
  private readonly lists = signal<ContextLists | null>(null);

  readonly scope = this.chosen.asReadonly();
  readonly departmentId = computed(() => this.chosen().departmentId);
  readonly productId = computed(() => this.chosen().productId);
  readonly level = computed<ContextLevel>(() =>
    this.productId() !== null ? 'application' : this.departmentId() !== null ? 'department' : 'bbh',
  );

  readonly loading = signal(false);
  readonly loadError = signal<unknown>(null);
  readonly loaded = computed(() => this.lists() !== null);
  readonly departments = computed(() => this.lists()?.departments ?? []);
  readonly applications = computed(() => this.lists()?.applications ?? []);

  readonly department = computed(
    () => this.departments().find((department) => department.id === this.departmentId()) ?? null,
  );
  readonly application = computed(
    () => this.applications().find((application) => application.id === this.productId()) ?? null,
  );
  readonly applicationsInScope = computed(() => {
    const departmentId = this.departmentId();
    return departmentId === null
      ? this.applications()
      : this.applications().filter((application) => application.departmentId === departmentId);
  });
  readonly scopeName = computed(() => {
    switch (this.level()) {
      case 'application':
        return this.application()?.name ?? 'the chosen application';
      case 'department':
        return this.department()?.name ?? 'the chosen business service';
      default:
        return 'BBH';
    }
  });

  choose(departmentId: number | null, productId: number | null = null): void {
    const current = this.chosen();
    if (current.departmentId === departmentId && current.productId === productId) {
      return;
    }
    this.chosen.set({ departmentId, productId });
    store(CONTEXT_DEPARTMENT_KEY, departmentId);
    store(CONTEXT_APPLICATION_KEY, productId);
  }

  chooseApplication(productId: number | null): void {
    if (productId === null) {
      this.choose(this.departmentId(), null);
      return;
    }
    const application = this.applications().find((candidate) => candidate.id === productId);
    this.choose(application ? application.departmentId : this.departmentId(), productId);
  }

  includes(departmentId: number | null | undefined, productId?: number | null): boolean {
    return inScope(this.chosen(), departmentId, productId);
  }

  refresh(): void {
    if (this.loading()) {
      return;
    }
    this.loading.set(true);
    forkJoin({
      departments: this.http.get<ContextDepartment[]>('/api/departments'),
      applications: this.http.get<ContextApplication[]>('/api/products'),
    })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ({ departments, applications }) => {
          this.lists.set({
            departments: departments.map(({ id, name }) => ({ id, name })),
            applications: applications
              .map(({ id, code, name, departmentId, departmentName }) => ({
                id,
                code,
                name,
                departmentId: departmentId ?? null,
                departmentName: departmentName ?? null,
              }))
              .sort(byName),
          });
          this.loadError.set(null);
          this.reconcile();
        },
        error: (error: unknown) => this.loadError.set(error),
      });
  }

  ensureLoaded(): void {
    if (!this.loaded() && !this.loading()) {
      this.refresh();
    }
  }

  private reconcile(): void {
    const { departmentId, productId } = this.chosen();
    const application = this.application();
    if (productId !== null && !application) {
      this.choose(this.department() ? departmentId : null, null);
    } else if (application && application.departmentId !== departmentId) {
      this.choose(application.departmentId, application.id);
    } else if (departmentId !== null && !this.department()) {
      this.choose(null, null);
    }
  }
}
