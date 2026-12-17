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
import {
  NOT_ASSIGNED,
  businessServicesSummary,
  lineOfBusinessSavedText,
  linesOfBusiness,
} from './qa-admin-texts';
import { QualityApi } from './qa-api';
import { QualityBusinessService } from './qa-models';
import { businessServiceDialog } from './quality-business-service-dialog';

@Component({
  selector: 'ov-qa-admin-business-services',
  imports: [RouterLink, GRID, OvLoading, LoadError],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './qa-admin-business-services.html',
  styleUrl: './qa-admin.scss',
})
export class QaAdminBusinessServices {
  private readonly api = inject(QualityApi);
  private readonly dialog = inject(Dialog);
  private readonly notifier = inject(Notifier);

  protected readonly businessServices = rxResource({ stream: () => this.api.businessServices() });
  protected readonly catalog = ADMIN_DEPARTMENTS;
  protected readonly notAssigned = NOT_ASSIGNED;

  private readonly all = computed(() =>
    this.businessServices.hasValue() ? this.businessServices.value() : [],
  );
  protected readonly summary = computed(() => businessServicesSummary(this.all()));
  protected readonly inUse = computed(() => linesOfBusiness(this.all()));

  protected readonly rowId = (service: QualityBusinessService) => service.departmentId;
  protected readonly columns: GridColumn<QualityBusinessService>[] = [
    {
      key: 'name',
      header: 'Business service',
      value: (service) => service.name,
      minWidth: 220,
    },
    {
      key: 'lineOfBusiness',
      header: 'LOB',
      value: (service) => service.lineOfBusiness ?? NOT_ASSIGNED,
      minWidth: 200,
    },
    {
      key: 'applicationCount',
      header: 'Applications',
      value: (service) => service.applicationCount,
      numeric: true,
      width: 130,
    },
    { key: 'actions', header: '', width: 130 },
  ];

  protected edit(businessService: QualityBusinessService): void {
    this.dialog
      .open<
        QualityBusinessService,
        GroupingDialogData<QualityBusinessService>,
        GroupingDialog<QualityBusinessService>
      >(GroupingDialog, {
        data: businessServiceDialog(this.api, {
          businessService,
          linesOfBusiness: this.inUse(),
          reloaded: (current) => this.businessServices.set(current),
        }),
      })
      .closed.pipe(filter((saved): saved is QualityBusinessService => !!saved))
      .subscribe((saved) => {
        this.businessServices.update((list) =>
          list?.map((entry) => (entry.departmentId === saved.departmentId ? saved : entry)),
        );
        this.notifier.success(lineOfBusinessSavedText(saved));
      });
  }
}
