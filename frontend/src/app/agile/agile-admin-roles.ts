import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Dialog } from '@angular/cdk/dialog';
import { rxResource } from '@angular/core/rxjs-interop';
import { filter, finalize } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { Notifier } from '@common/core/notifier';
import { HasUnsavedChanges } from '@common/core/unsaved-changes';
import { counted } from '@common/shared/formatting';
import { GRID, GridColumn } from '@common/ui/grid';
import { LoadError } from '@common/ui/load-error';
import { OvLoading, OvSpinner } from '@common/ui/loading';
import {
  AGILE_PERMISSIONS,
  AGILE_ROLES,
  PROVISIONAL_PERMISSIONS,
  PermissionCell,
  assignmentText,
  assignmentsSummary,
  byPersonAndRole,
  cellKey,
  differsText,
  matrixSavedText,
  scopeText,
} from './agile-admin-texts';
import { AgileApi } from './agile-api';
import { AgileConfirmDialog, AgileConfirmDialogData } from './agile-confirm-dialog';
import { forbidden } from './agile-figures';
import { AgilePermission, AgileRoles, RoleAssignment } from './agile-models';
import { AgileNoAccess } from './agile-no-access';
import { AgileRoleDialog, AgileRoleDialogData } from './agile-role-dialog';
import { AgileViewAs } from './agile-view-as';
import { AgileViewer } from './agile-viewer';
import { permissionLabel, roleLabel } from './assessment-status';

interface MatrixCell extends PermissionCell {
  key: string;
  saved: boolean;
  fixed: boolean;
  differs: boolean;
  unsaved: boolean;
  label: string;
}

interface MatrixRow {
  permission: AgilePermission;
  label: string;
  description: string;
  cells: MatrixCell[];
}

@Component({
  selector: 'ov-agile-admin-roles',
  imports: [GRID, OvLoading, OvSpinner, LoadError, AgileViewAs, AgileNoAccess],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agile-admin-roles.html',
  styleUrl: './agile-admin.scss',
})
export class AgileAdminRoles implements HasUnsavedChanges {
  private readonly api = inject(AgileApi);
  private readonly dialog = inject(Dialog);
  private readonly notifier = inject(Notifier);
  private readonly viewer = inject(AgileViewer);

  protected readonly accessResource = rxResource({
    params: () => ({ viewAs: this.viewer.viewAs() }),
    stream: () => this.api.access(),
  });
  private readonly modelResource = rxResource({ stream: () => this.api.model() });
  protected readonly roles = rxResource({
    params: () => ({ viewAs: this.viewer.viewAs() }),
    stream: () => this.api.roles(),
  });

  protected readonly access = computed(() =>
    this.accessResource.hasValue() ? this.accessResource.value() : null,
  );
  protected readonly model = computed(() =>
    this.modelResource.hasValue() ? this.modelResource.value() : null,
  );
  protected readonly denied = computed(() => forbidden(this.roles.error()));
  protected readonly provisional = PROVISIONAL_PERMISSIONS;

  private readonly draft = signal<ReadonlyMap<string, boolean>>(new Map());
  protected readonly saving = signal(false);
  protected readonly saveError = signal<string | null>(null);

  protected readonly assignments = computed(() =>
    this.roles.hasValue() ? [...this.roles.value().assignments].sort(byPersonAndRole) : [],
  );
  protected readonly summary = computed(() => assignmentsSummary(this.assignments()));
  protected readonly rowId = (assignment: RoleAssignment) => assignment.id;
  protected readonly columns = computed<GridColumn<RoleAssignment>[]>(() => [
    { key: 'email', header: 'Person', value: (assignment) => assignment.email, minWidth: 220 },
    {
      key: 'role',
      header: 'Role',
      value: (assignment) => roleLabel(assignment.role, this.model()),
      minWidth: 170,
    },
    { key: 'scope', header: 'Scope', value: scopeText, minWidth: 220 },
    { key: 'actions', header: '', width: 150 },
  ]);

  protected readonly roleColumns = computed(() =>
    AGILE_ROLES.map((role) => ({ role, label: roleLabel(role, this.model()) })),
  );
  protected readonly rows = computed<MatrixRow[]>(() => {
    if (!this.roles.hasValue()) {
      return [];
    }
    const model = this.model();
    const draft = this.draft();
    const stored = new Map(
      this.roles.value().matrix.map((cell) => [cellKey(cell.role, cell.permission), cell]),
    );
    return AGILE_PERMISSIONS.map((permission) => ({
      permission,
      label: permissionLabel(permission, model),
      description: model?.permissions.find((entry) => entry.key === permission)?.description ?? '',
      cells: AGILE_ROLES.map((role) => {
        const key = cellKey(role, permission);
        const fixed = role === 'ADMIN';
        const saved = fixed || (stored.get(key)?.allowed ?? false);
        const byDefault = fixed || (stored.get(key)?.byDefault ?? false);
        const allowed = fixed || (draft.get(key) ?? saved);
        return {
          key,
          role,
          permission,
          allowed,
          byDefault,
          saved,
          fixed,
          differs: allowed !== byDefault,
          unsaved: draft.has(key),
          label: `${roleLabel(role, model)}: ${permissionLabel(permission, model)}`,
        };
      }),
    }));
  });
  protected readonly differing = computed(() =>
    this.rows()
      .flatMap((row) => row.cells)
      .filter((cell) => cell.differs)
      .map((cell) => ({ cell, text: differsText(cell, this.model()) })),
  );
  protected readonly changes = computed(() => this.draft().size);
  protected readonly matrixSummary = computed(() => {
    const differing = this.differing().length;
    return differing === 0
      ? 'All as by default'
      : `${counted(differing, 'entry', 'entries')} ${differing === 1 ? 'differs' : 'differ'} from the default`;
  });

  hasUnsavedChanges(): boolean {
    return this.draft().size > 0;
  }

  protected toggle(cell: MatrixCell, allowed: boolean): void {
    this.set(cell, allowed);
  }

  protected backToDefault(cell: MatrixCell): void {
    this.set(cell, cell.byDefault);
  }

  protected discard(): void {
    this.draft.set(new Map());
    this.saveError.set(null);
  }

  protected save(): void {
    if (this.saving() || this.draft().size === 0) {
      return;
    }
    const entries = this.rows()
      .flatMap((row) => row.cells)
      .filter((cell) => cell.unsaved)
      .map((cell) => ({ role: cell.role, permission: cell.permission, allowed: cell.allowed }));
    this.saving.set(true);
    this.saveError.set(null);
    this.api
      .changeMatrix(entries)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (saved) => {
          this.roles.set(saved);
          this.draft.set(new Map());
          this.notifier.success(matrixSavedText(saved.matrix));
        },
        error: (error) => this.saveError.set(`Not saved: ${errorMessage(error)}`),
      });
  }

  protected add(): void {
    this.open(null);
  }

  protected edit(assignment: RoleAssignment): void {
    this.open(assignment);
  }

  protected remove(assignment: RoleAssignment): void {
    const text = assignmentText(assignment, this.model());
    this.dialog
      .open<boolean, AgileConfirmDialogData, AgileConfirmDialog>(AgileConfirmDialog, {
        data: {
          title: 'Remove the role?',
          message: `${text}. The person loses the permissions of this role at once.`,
          confirmLabel: 'Remove role',
          keepLabel: 'Keep it',
          danger: true,
          run: () => this.api.removeAssignment(assignment.id),
        },
      })
      .closed.pipe(filter((removed) => removed === true))
      .subscribe(() => {
        this.showAssignments((list) => list.filter((entry) => entry.id !== assignment.id));
        this.notifier.success(`Role removed: ${text}.`);
      });
  }

  private open(assignment: RoleAssignment | null): void {
    this.dialog
      .open<RoleAssignment, AgileRoleDialogData, AgileRoleDialog>(AgileRoleDialog, {
        data: {
          assignment,
          model: this.model(),
          reloaded: (current) => this.showAssignments(() => current.assignments),
        },
      })
      .closed.pipe(filter((saved): saved is RoleAssignment => !!saved))
      .subscribe((saved) => {
        this.showAssignments((list) => [...list.filter((entry) => entry.id !== saved.id), saved]);
        const text = assignmentText(saved, this.model());
        this.notifier.success(assignment ? `Role saved: ${text}.` : `Role given: ${text}.`);
      });
  }

  private showAssignments(change: (list: RoleAssignment[]) => RoleAssignment[]): void {
    this.roles.update(
      (roles): AgileRoles | undefined =>
        roles && { ...roles, assignments: change(roles.assignments).sort(byPersonAndRole) },
    );
  }

  private set(cell: MatrixCell, allowed: boolean): void {
    if (cell.fixed) {
      return;
    }
    this.saveError.set(null);
    this.draft.update((draft) => {
      const next = new Map(draft);
      if (allowed === cell.saved) {
        next.delete(cell.key);
      } else {
        next.set(cell.key, allowed);
      }
      return next;
    });
  }
}
