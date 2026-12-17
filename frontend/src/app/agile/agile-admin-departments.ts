import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Dialog } from '@angular/cdk/dialog';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { filter } from 'rxjs';
import { Notifier } from '@common/core/notifier';
import { GroupingDialog, GroupingDialogData } from '@common/shared/grouping-dialog';
import { GRID, GridColumn } from '@common/ui/grid';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { ADMIN_DEPARTMENTS } from '../core/sections';
import { pillarSavedText, pillarsSummary } from './agile-admin-texts';
import { AgileApi } from './agile-api';
import { departmentDialog } from './agile-department-dialog';
import { forbidden } from './agile-figures';
import { AgileDepartment } from './agile-models';
import { AgileNoAccess } from './agile-no-access';
import { NO_PILLAR } from './agile-totals';
import { AgileViewAs } from './agile-view-as';
import { AgileViewer } from './agile-viewer';

export function pillarChoices(
  known: readonly string[],
  departments: readonly AgileDepartment[],
): string[] {
  const used = departments
    .map((department) => department.pillar)
    .filter((pillar): pillar is string => !!pillar)
    .sort((a, b) => a.localeCompare(b, 'en', { sensitivity: 'base' }));
  return [...new Set([...known, ...used])];
}

@Component({
  selector: 'ov-agile-admin-departments',
  imports: [RouterLink, GRID, OvLoading, LoadError, AgileViewAs, AgileNoAccess],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agile-admin-departments.html',
  styleUrl: './agile-admin.scss',
})
export class AgileAdminDepartments {
  private readonly api = inject(AgileApi);
  private readonly dialog = inject(Dialog);
  private readonly notifier = inject(Notifier);
  private readonly viewer = inject(AgileViewer);

  protected readonly accessResource = rxResource({
    params: () => ({ viewAs: this.viewer.viewAs() }),
    stream: () => this.api.access(),
  });
  private readonly modelResource = rxResource({ stream: () => this.api.model() });
  protected readonly departments = rxResource({
    params: () => ({ viewAs: this.viewer.viewAs() }),
    stream: () => this.api.departments(),
  });

  protected readonly access = computed(() =>
    this.accessResource.hasValue() ? this.accessResource.value() : null,
  );
  protected readonly model = computed(() =>
    this.modelResource.hasValue() ? this.modelResource.value() : null,
  );
  protected readonly denied = computed(() => forbidden(this.departments.error()));
  protected readonly catalog = ADMIN_DEPARTMENTS;
  protected readonly noPillar = NO_PILLAR;

  private readonly all = computed(() =>
    this.departments.hasValue() ? this.departments.value() : [],
  );
  protected readonly summary = computed(() => pillarsSummary(this.all()));
  protected readonly pillars = computed(() =>
    pillarChoices(this.model()?.pillars ?? [], this.all()),
  );

  protected readonly rowId = (department: AgileDepartment) => department.departmentId;
  protected readonly columns: GridColumn<AgileDepartment>[] = [
    { key: 'name', header: 'Department', value: (department) => department.name, minWidth: 220 },
    {
      key: 'pillar',
      header: 'Pillar',
      value: (department) => department.pillar ?? NO_PILLAR,
      minWidth: 200,
    },
    {
      key: 'productCount',
      header: 'Products',
      value: (department) => department.productCount,
      numeric: true,
      width: 130,
    },
    { key: 'actions', header: '', width: 140 },
  ];

  protected edit(department: AgileDepartment): void {
    this.dialog
      .open<AgileDepartment, GroupingDialogData<AgileDepartment>, GroupingDialog<AgileDepartment>>(
        GroupingDialog,
        {
          data: departmentDialog(this.api, {
            department,
            pillars: this.pillars(),
            reloaded: (current) => this.departments.set(current),
          }),
        },
      )
      .closed.pipe(filter((saved): saved is AgileDepartment => !!saved))
      .subscribe((saved) => {
        this.departments.update((list) =>
          list?.map((entry) => (entry.departmentId === saved.departmentId ? saved : entry)),
        );
        this.notifier.success(pillarSavedText(saved));
      });
  }
}
