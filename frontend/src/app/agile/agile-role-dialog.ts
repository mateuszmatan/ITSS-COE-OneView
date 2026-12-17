import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { HttpErrorResponse } from '@angular/common/http';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import {
  EMPTY,
  Observable,
  catchError,
  finalize,
  forkJoin,
  ignoreElements,
  startWith,
  tap,
  throwError,
} from 'rxjs';
import { errorMessage } from '@common/core/errors';
import {
  failureText,
  filled,
  max,
  requiredWhen,
  revalidateAll,
  revalidateOnChange,
  saveFailure,
  text,
} from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { DIALOG } from '@common/ui/dialog';
import { FORM_FIELD } from '@common/ui/form-field';
import { OvLoading } from '@common/ui/loading';
import { pillarChoices } from './agile-admin-departments';
import { AGILE_ROLES, EMAIL_MAX, SCOPE_KINDS, ScopeKind, scopeKindOf } from './agile-admin-texts';
import { AgileApi } from './agile-api';
import {
  AgileApplication,
  AgileDepartment,
  AgileModel,
  AgileRole,
  AgileRoles,
  RoleAssignment,
  RoleAssignmentRequest,
} from './agile-models';
import { roleLabel } from './assessment-status';

export interface AgileRoleDialogData {
  assignment: RoleAssignment | null;
  model: AgileModel | null;
  reloaded?: (roles: AgileRoles) => void;
}

const SCOPE_NEEDED: Record<Exclude<ScopeKind, 'EVERYWHERE'>, string> = {
  PILLAR: 'Choose the pillar',
  DEPARTMENT: 'Choose the department',
  PRODUCT: 'Choose the product',
};

export function roleHint(role: AgileRole | null, scope: ScopeKind): string {
  if (role === 'ADMIN') {
    return scope === 'EVERYWHERE'
      ? 'An administrator everywhere has every permission and configures Agile COE'
      : 'An administrator with a scope has every permission there, but does not configure Agile COE';
  }
  return 'The permissions of the role are set in the table of permissions on this page';
}

function valuesOf(assignment: RoleAssignment | null) {
  return {
    email: assignment?.email ?? '',
    role: assignment?.role ?? null,
    scope: assignment ? scopeKindOf(assignment) : ('EVERYWHERE' as ScopeKind),
    pillar: assignment?.pillar ?? '',
    departmentId: assignment?.departmentId ?? null,
    productId: assignment?.productId ?? null,
  };
}

@Component({
  selector: 'ov-agile-role-dialog',
  imports: [ReactiveFormsModule, DIALOG, FORM_FIELD, OvLoading],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>{{ title }}</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <div class="modal-body">
        <p class="intro">
          A role gives a person its permissions in the part of Agile COE that its scope covers:
          everywhere, the departments of a pillar, one department or one product.
        </p>
        <div class="form-fields">
          <ov-form-field
            class="span-12"
            help="The e-mail address of the person. OneView compares it without regard to letter case."
          >
            <ov-label>E-mail</ov-label>
            <input
              ovInput
              type="email"
              formControlName="email"
              autocomplete="off"
              placeholder="ann.lee@bbh.com"
            />
            <ov-error>{{ errorText(form.controls.email) }}</ov-error>
          </ov-form-field>
          <ov-form-field
            class="span-6"
            help="What the person does in Agile COE. The table of permissions on this page says what each role may do."
          >
            <ov-label>Role</ov-label>
            <select ovInput formControlName="role">
              <option [ngValue]="null" disabled>Choose a role</option>
              @for (role of roles; track role.key) {
                <option [ngValue]="role.key">{{ role.label }}</option>
              }
            </select>
            <ov-hint>{{ hint() }}</ov-hint>
            <ov-error>{{ errorText(form.controls.role) }}</ov-error>
          </ov-form-field>
          <ov-form-field
            class="span-6"
            help="Where the role applies: everywhere, in every department of one pillar, in one department with its products, or for one product only."
          >
            <ov-label>Scope</ov-label>
            <select ovInput formControlName="scope">
              @for (kind of scopeKinds; track kind.key) {
                <option [ngValue]="kind.key">{{ kind.label }}</option>
              }
            </select>
            <ov-error>{{ errorText(form.controls.scope) }}</ov-error>
          </ov-form-field>
          @switch (scope()) {
            @case ('PILLAR') {
              <ov-form-field
                class="span-12"
                help="The pillar whose departments and products the role covers. The pillar of a department is set on the Departments tab."
              >
                <ov-label>Pillar</ov-label>
                <select ovInput formControlName="pillar">
                  <option value="" disabled>Choose a pillar</option>
                  @for (pillar of pillars(); track pillar) {
                    <option [value]="pillar">{{ pillar }}</option>
                  }
                </select>
                <ov-error>{{ errorText(form.controls.pillar) }}</ov-error>
              </ov-form-field>
            }
            @case ('DEPARTMENT') {
              <ov-form-field
                class="span-12"
                help="The department whose products the role covers. The departments are the business services of the Catalog."
              >
                <ov-label>Department</ov-label>
                <select ovInput formControlName="departmentId">
                  <option [ngValue]="null" disabled>Choose a department</option>
                  @for (department of departments(); track department.departmentId) {
                    <option [ngValue]="department.departmentId">{{ department.name }}</option>
                  }
                </select>
                <ov-error>{{ errorText(form.controls.departmentId) }}</ov-error>
              </ov-form-field>
            }
            @case ('PRODUCT') {
              <ov-form-field
                class="span-12"
                help="The one product the role covers. The products are those of the Catalog."
              >
                <ov-label>Product</ov-label>
                <select ovInput formControlName="productId">
                  <option [ngValue]="null" disabled>Choose a product</option>
                  @for (product of products(); track product.productId) {
                    <option [ngValue]="product.productId">
                      {{ product.name }} ({{ product.code }}){{
                        product.departmentName ? ' · ' + product.departmentName : ''
                      }}
                    </option>
                  }
                </select>
                <ov-error>{{ errorText(form.controls.productId) }}</ov-error>
              </ov-form-field>
            }
          }
        </div>
        @if (loading()) {
          <ov-loading />
        }
        @if (loadError(); as message) {
          <div class="banner danger load-error" role="alert">
            <span class="banner-text"
              >The departments and products could not be loaded. {{ message }}</span
            >
            <button type="button" class="btn btn-outline-primary" (click)="load()">
              Try again
            </button>
          </div>
        }
        @if (error(); as message) {
          <div class="banner" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving()">
          {{ assignment ? 'Save' : 'Add role' }}
        </button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(620px, 86vw);
    }

    .intro {
      margin: 0 0 8px;
      color: var(--ov-muted);
    }

    .banner {
      margin: 10px 0 0;
    }
  `,
})
export class AgileRoleDialog {
  private readonly data = inject<AgileRoleDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<RoleAssignment, AgileRoleDialog>>(DialogRef);
  private readonly api = inject(AgileApi);

  protected readonly assignment = this.data.assignment;
  protected readonly title = this.assignment
    ? `Role of ${this.assignment.email}`
    : 'Give a person a role';
  protected readonly roles = AGILE_ROLES.map((role) => ({
    key: role,
    label: roleLabel(role, this.data.model),
  }));
  protected readonly scopeKinds = SCOPE_KINDS;
  protected readonly errorText = errorText;

  protected readonly departments = signal<AgileDepartment[]>([]);
  protected readonly products = signal<AgileApplication[]>([]);
  protected readonly loading = signal(false);
  protected readonly loadError = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  private readonly version = signal(this.assignment?.version ?? null);

  protected readonly form = new FormGroup({
    email: text('', filled, Validators.email, max(EMAIL_MAX)),
    role: new FormControl<AgileRole | null>(null, Validators.required),
    scope: new FormControl<ScopeKind>('EVERYWHERE', { nonNullable: true }),
    pillar: text(
      '',
      requiredWhen((row) => row['scope'] === 'PILLAR', SCOPE_NEEDED.PILLAR),
    ),
    departmentId: new FormControl<number | null>(null, [
      requiredWhen((row) => row['scope'] === 'DEPARTMENT', SCOPE_NEEDED.DEPARTMENT),
    ]),
    productId: new FormControl<number | null>(null, [
      requiredWhen((row) => row['scope'] === 'PRODUCT', SCOPE_NEEDED.PRODUCT),
    ]),
  });

  protected readonly scope = toSignal(
    this.form.controls.scope.valueChanges.pipe(startWith(this.form.controls.scope.value)),
    { requireSync: true },
  );
  private readonly role = toSignal(
    this.form.controls.role.valueChanges.pipe(startWith(this.form.controls.role.value)),
    { requireSync: true },
  );
  protected readonly hint = computed(() => roleHint(this.role(), this.scope()));
  protected readonly pillars = computed(() => {
    const choices = pillarChoices(this.data.model?.pillars ?? [], this.departments());
    const own = this.assignment?.pillar;
    return own && !choices.includes(own) ? [...choices, own] : choices;
  });

  private readonly stale = `Not saved: someone else changed the role of ${this.assignment?.email ?? ''} after you opened it.`;

  constructor() {
    const controls = this.form.controls;
    revalidateOnChange(controls.scope, controls.pillar, controls.departmentId, controls.productId);
    this.form.reset(valuesOf(this.assignment));
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    forkJoin([this.api.departments(), this.api.applications()])
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ([departments, products]) => {
          this.departments.set(departments);
          this.products.set(
            [...products].sort((a, b) =>
              a.name.localeCompare(b.name, 'en', { sensitivity: 'base' }),
            ),
          );
        },
        error: (error) => this.loadError.set(errorMessage(error)),
      });
  }

  protected save(): void {
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }
    const value = this.form.getRawValue();
    const request: RoleAssignmentRequest = {
      email: value.email.trim(),
      role: value.role!,
      pillar: value.scope === 'PILLAR' ? value.pillar.trim() : null,
      departmentId: value.scope === 'DEPARTMENT' ? value.departmentId : null,
      productId: value.scope === 'PRODUCT' ? value.productId : null,
    };
    this.saving.set(true);
    this.error.set(null);
    const version = this.version();
    const saving =
      this.assignment && version !== null
        ? this.api.changeAssignment(this.assignment.id, request, version)
        : this.api.assignRole(request);
    saving
      .pipe(
        catchError((error) =>
          error instanceof HttpErrorResponse && error.status === 409
            ? this.conflict(error)
            : throwError(() => error),
        ),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: (saved) => this.dialogRef.close(saved),
        error: (error) => this.error.set(failureText(saveFailure(this.form, error, this.stale))),
      });
  }

  private conflict(refused: HttpErrorResponse): Observable<never> {
    const assignment = this.assignment;
    if (!assignment) {
      this.error.set(`Not added: ${errorMessage(refused)}`);
      return EMPTY;
    }
    return this.api.roles().pipe(
      tap((roles) => {
        this.data.reloaded?.(roles);
        const current = roles.assignments.find((entry) => entry.id === assignment.id);
        if (!current) {
          this.error.set(
            `${this.stale} The role was removed, so there is nothing to save. Close the dialog.`,
          );
        } else if (current.version !== this.version()) {
          this.version.set(current.version);
          this.form.reset(valuesOf(current));
          this.error.set(
            `${this.stale} The form now shows their changes: make your change again, then save.`,
          );
        } else {
          this.error.set(`Not saved: ${errorMessage(refused)}`);
        }
      }),
      catchError((error) => {
        this.error.set(
          `Not saved: ${errorMessage(refused)} The current roles could not be loaded: ${errorMessage(error)}`,
        );
        return EMPTY;
      }),
      ignoreElements(),
    );
  }
}
