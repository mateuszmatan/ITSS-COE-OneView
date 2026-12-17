import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Dialog } from '@angular/cdk/dialog';
import { rxResource } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';
import { OneViewContext, scopeNameIn } from '@common/context/oneview-context';
import { Notifier } from '@common/core/notifier';
import { GRID, GridColumn } from '@common/ui/grid';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { configureNeeded, participation, teamSavedText, teamsSummary } from './agile-admin-texts';
import { AgileApi } from './agile-api';
import { AgileApplication } from './agile-models';
import { NOT_AVAILABLE } from './agile-product-rules';
import { AgileTeamDialog, AgileTeamDialogData } from './agile-team-dialog';
import { NOT_MAPPED, NO_PILLAR } from './agile-totals';
import { AgileViewAs } from './agile-view-as';
import { AgileViewer } from './agile-viewer';
import { AssessmentStatusChip, frameworkLabel, statusLabel } from './assessment-status';

@Component({
  selector: 'ov-agile-admin-teams',
  imports: [GRID, OvLoading, LoadError, AgileViewAs, AssessmentStatusChip],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agile-admin-teams.html',
  styleUrl: './agile-admin.scss',
})
export class AgileAdminTeams {
  private readonly api = inject(AgileApi);
  private readonly dialog = inject(Dialog);
  private readonly notifier = inject(Notifier);
  private readonly context = inject(OneViewContext);
  private readonly viewer = inject(AgileViewer);

  protected readonly accessResource = rxResource({
    params: () => ({ viewAs: this.viewer.viewAs() }),
    stream: () => this.api.access(),
  });
  private readonly modelResource = rxResource({ stream: () => this.api.model() });
  protected readonly applications = rxResource({ stream: () => this.api.applications() });

  protected readonly access = computed(() =>
    this.accessResource.hasValue() ? this.accessResource.value() : null,
  );
  protected readonly model = computed(() =>
    this.modelResource.hasValue() ? this.modelResource.value() : null,
  );
  protected readonly readOnly = computed(() => {
    const access = this.access();
    return access && !access.configure ? configureNeeded(this.model()) : null;
  });
  protected readonly notAvailable = NOT_AVAILABLE;
  protected readonly locked = computed(() => this.access()?.configure !== true);

  protected readonly participation = participation;
  protected readonly notMapped = NOT_MAPPED;
  protected readonly noPillar = NO_PILLAR;
  protected readonly level = this.context.level;
  private readonly all = computed(() =>
    this.applications.hasValue() ? this.applications.value() : [],
  );
  protected readonly scoped = computed(() =>
    this.all().filter((application) =>
      this.context.includes(application.departmentId, application.productId),
    ),
  );
  protected readonly scopeName = computed(() =>
    scopeNameIn(this.context.scope(), this.all(), this.context.scopeName()),
  );
  protected readonly summary = computed(() => teamsSummary(this.scoped()));

  protected readonly rowId = (application: AgileApplication) => application.productId;
  protected readonly columns = computed<GridColumn<AgileApplication>[]>(() => [
    {
      key: 'name',
      header: 'Product',
      value: (application) => application.name,
      wrap: true,
      minWidth: 200,
    },
    {
      key: 'team',
      header: 'Team',
      value: (application) => application.teamName ?? '',
      wrap: true,
      minWidth: 100,
    },
    {
      key: 'framework',
      header: 'Way of working',
      value: (application) => frameworkLabel(application.framework, this.model()),
      wrapHeader: true,
      minWidth: 84,
    },
    {
      key: 'coach',
      header: 'Agile coach',
      value: (application) => application.coach ?? '',
      wrap: true,
      minWidth: 190,
    },
    {
      key: 'apolloId',
      header: 'Apollo ID',
      value: (application) => application.apolloId ?? NOT_MAPPED,
      wrap: true,
      minWidth: 105,
    },
    {
      key: 'pillar',
      header: 'Pillar',
      value: (application) => application.pillar ?? NO_PILLAR,
      wrap: true,
      minWidth: 120,
    },
    {
      key: 'status',
      header: 'Status',
      value: (application) =>
        application.status ? statusLabel(application.status) : NOT_AVAILABLE,
      wrap: true,
      minWidth: 128,
    },
    { key: 'enabled', header: 'Takes part', value: participation, wrap: true, minWidth: 135 },
    { key: 'actions', header: '', wrap: true, minWidth: 80 },
  ]);

  protected edit(application: AgileApplication): void {
    if (this.locked()) {
      return;
    }
    this.dialog
      .open<AgileApplication, AgileTeamDialogData, AgileTeamDialog>(AgileTeamDialog, {
        data: {
          application,
          frameworks: this.model()?.frameworks ?? [],
          reloaded: (current) => this.show(current),
        },
      })
      .closed.pipe(filter((saved): saved is AgileApplication => !!saved))
      .subscribe((saved) => {
        this.show(saved);
        this.notifier.success(teamSavedText(saved));
      });
  }

  private show(changed: AgileApplication): void {
    this.applications.update((list) =>
      list?.map((entry) => (entry.productId === changed.productId ? changed : entry)),
    );
  }
}
