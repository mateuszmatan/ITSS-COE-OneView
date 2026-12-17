import { map, tap } from 'rxjs';
import { GroupingDialogData } from '@common/shared/grouping-dialog';
import { LINE_OF_BUSINESS_MAX, lineOfBusinessReach } from './qa-admin-texts';
import { QualityApi } from './qa-api';
import { QualityBusinessService } from './qa-models';

export interface QualityBusinessServiceDialogData {
  businessService: QualityBusinessService;
  linesOfBusiness: readonly string[];
  reloaded?: (current: QualityBusinessService[]) => void;
}

export function businessServiceDialog(
  api: QualityApi,
  { businessService, linesOfBusiness, reloaded }: QualityBusinessServiceDialogData,
): GroupingDialogData<QualityBusinessService> {
  return {
    texts: {
      title: `Line of business of ${businessService.name}`,
      label: 'Line of business (LOB)',
      help: 'The line of business (LOB) the business service belongs to. The overview of all business services in QM Metrics can be narrowed to one LOB, and it lists exactly the names given here: write a LOB the same way for every business service that belongs to it.',
      placeholder: 'Investor Services',
      hint: 'Leave it empty when the business service belongs to no line of business',
      suggestions: 'Lines of business already in use',
      lead: 'Already in use',
      stale: `Not saved: someone else changed the line of business of ${businessService.name} after you opened it.`,
      gone: `${businessService.name} is no longer a business service of the catalog, so there is nothing to save.`,
    },
    reach: lineOfBusinessReach(businessService),
    field: 'lineOfBusiness',
    max: LINE_OF_BUSINESS_MAX,
    value: businessService.lineOfBusiness,
    version: businessService.version,
    suggestions: linesOfBusiness,
    save: (lineOfBusiness, version) =>
      api.changeBusinessService(businessService.departmentId, { lineOfBusiness, version }),
    reload: () =>
      api.businessServices().pipe(
        tap((all) => reloaded?.(all)),
        map((all) => {
          const current = all.find((entry) => entry.departmentId === businessService.departmentId);
          return current ? { value: current.lineOfBusiness, version: current.version } : null;
        }),
      ),
  };
}
