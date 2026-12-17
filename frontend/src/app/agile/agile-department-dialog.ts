import { map, tap } from 'rxjs';
import { GroupingDialogData } from '@common/shared/grouping-dialog';
import { PILLAR_MAX, pillarReach } from './agile-admin-texts';
import { AgileApi } from './agile-api';
import { AgileDepartment } from './agile-models';

export interface AgileDepartmentDialogData {
  department: AgileDepartment;
  pillars: readonly string[];
  reloaded?: (current: AgileDepartment[]) => void;
}

export function departmentDialog(
  api: AgileApi,
  { department, pillars, reloaded }: AgileDepartmentDialogData,
): GroupingDialogData<AgileDepartment> {
  return {
    texts: {
      title: `Pillar of ${department.name}`,
      label: 'Pillar',
      help: 'The pillar the department belongs to. The overview of all departments in Agile COE can be narrowed to one pillar, and a role can be given for a whole pillar. A pillar is compared exactly as written: write it the same way for every department that belongs to it.',
      placeholder: 'Technology',
      hint: 'Leave it empty when the department belongs to no pillar',
      suggestions: 'Pillars of BBH',
      lead: 'Pillars of BBH',
      stale: `Not saved: someone else changed the pillar of ${department.name} after you opened it.`,
      gone: `${department.name} is no longer a department of the catalog, so there is nothing to save.`,
    },
    reach: pillarReach(department),
    field: 'pillar',
    max: PILLAR_MAX,
    value: department.pillar,
    version: department.version,
    suggestions: pillars,
    save: (pillar, version) => api.changeDepartment(department.departmentId, { pillar, version }),
    reload: () =>
      api.departments().pipe(
        tap((all) => reloaded?.(all)),
        map((all) => {
          const current = all.find((entry) => entry.departmentId === department.departmentId);
          return current ? { value: current.pillar, version: current.version } : null;
        }),
      ),
  };
}
