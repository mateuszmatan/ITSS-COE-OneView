import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { OneViewContext } from '@common/context/oneview-context';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { ADMIN_AGILE, AGILE_MATURITY } from '../core/sections';
import { LevelBreadcrumb } from '../shared/level-breadcrumb';
import { AgileApi } from './agile-api';
import { AgileDepartmentView } from './agile-department';
import { AgileExecutive } from './agile-executive';
import { periodOf } from './agile-figures';
import { held } from './agile-held';
import { AgileAccess } from './agile-models';
import { AgileProduct } from './agile-product';
import { AgileViewAs } from './agile-view-as';
import { AgileViewer } from './agile-viewer';
import { statusOf } from './assessment-status';

@Component({
  selector: 'ov-agile-overview',
  imports: [
    RouterLink,
    OvLoading,
    LoadError,
    LevelBreadcrumb,
    AgileViewAs,
    AgileExecutive,
    AgileDepartmentView,
    AgileProduct,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agile-overview.html',
  styleUrl: './agile-overview.scss',
})
export class AgileOverviewPage {
  readonly pillar = input<string>();
  readonly period = input<string>();
  readonly status = input<string>();
  readonly tab = input<string>();

  protected readonly context = inject(OneViewContext);
  private readonly api = inject(AgileApi);
  private readonly viewer = inject(AgileViewer);

  protected readonly section = AGILE_MATURITY;
  protected readonly adminPath = ADMIN_AGILE.path;

  protected readonly accessResource = rxResource({
    params: () => ({ viewAs: this.viewer.viewAs() }),
    stream: () => this.api.access(),
  });
  private readonly modelResource = rxResource({ stream: () => this.api.model() });

  protected readonly access = held<AgileAccess>(
    () => '',
    () => (this.accessResource.hasValue() ? this.accessResource.value() : undefined),
  );
  protected readonly model = computed(() =>
    this.modelResource.hasValue() ? this.modelResource.value() : null,
  );

  protected readonly chosenPillar = computed(() => this.pillar()?.trim() || null);
  protected readonly chosenPeriod = computed(() => periodOf(this.period()));
  protected readonly chosenStatus = computed(() => statusOf(this.status()));
  protected readonly chosenTab = computed(() => this.tab() ?? null);
}
