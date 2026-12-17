import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { OneViewContext } from '@common/context/oneview-context';
import { counted } from '@common/shared/formatting';
import { GRID, GridColumn } from '@common/ui/grid';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { ADMIN_AGILE } from '../core/sections';
import { KpiCards, KpiItem } from '../shared/kpi-cards';
import { RadarChart } from '../shared/radar-chart';
import { SampleData } from '../shared/sample-data';
import { AgileApi } from './agile-api';
import { AgileChartView } from './agile-chart';
import {
  AgileChart,
  completionTrend,
  maturityByDepartment,
  maturityDistribution,
  maturityOverview,
  statusDistribution,
} from './agile-charts';
import { DEFAULT_PERIOD, figure, forbidden, percentText } from './agile-figures';
import { AgileFilters } from './agile-filters';
import { held } from './agile-held';
import {
  AgileAccess,
  AgileDepartmentRow,
  AgileExecutiveDashboard,
  AssessmentStatus,
} from './agile-models';
import { AgileNoAccess } from './agile-no-access';
import { NO_PILLAR, maturityKpis, periodChoices, periodLabel } from './agile-totals';
import { AgileViewer } from './agile-viewer';
import { maturityText } from './assessment-status';

@Component({
  selector: 'ov-agile-executive',
  imports: [
    RouterLink,
    GRID,
    OvLoading,
    LoadError,
    KpiCards,
    RadarChart,
    AgileFilters,
    AgileChartView,
    AgileNoAccess,
    SampleData,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agile-executive.html',
  styleUrl: './agile-dashboard.scss',
})
export class AgileExecutive {
  readonly pillar = input<string | null>(null);
  readonly period = input(DEFAULT_PERIOD);
  readonly status = input<AssessmentStatus | null>(null);
  readonly access = input<AgileAccess | null>(null);

  private readonly api = inject(AgileApi);
  private readonly context = inject(OneViewContext);
  private readonly viewer = inject(AgileViewer);

  protected readonly adminPath = ADMIN_AGILE.path;

  protected readonly resource = rxResource({
    params: () => ({
      pillar: this.pillar(),
      period: this.period(),
      status: this.status(),
      viewAs: this.viewer.viewAs(),
    }),
    stream: ({ params }) =>
      this.api.dashboard({
        pillar: params.pillar,
        period: params.period === DEFAULT_PERIOD ? null : params.period,
        status: params.status,
      }),
  });
  protected readonly data = held<AgileExecutiveDashboard>(
    () => this.viewer.viewAs() ?? '',
    () => (this.resource.hasValue() ? this.resource.value() : undefined),
  );
  protected readonly denied = computed(() => forbidden(this.resource.error()));
  protected readonly filtered = computed(
    () => !!this.pillar() || !!this.status() || this.period() !== DEFAULT_PERIOD,
  );

  protected readonly periods = computed(() => periodChoices(this.data()?.periods, this.period()));
  protected readonly pillars = computed(() => {
    const known = this.data()?.pillars ?? [];
    const chosen = this.pillar();
    return chosen && !known.includes(chosen) ? [...known, chosen] : known;
  });
  protected readonly departments = computed(() => this.data()?.departments ?? []);

  protected readonly summary = computed(() => {
    const data = this.data();
    return data
      ? `${counted(data.departments.length, 'department')} · ${periodLabel(this.periods(), data.period)}`
      : '';
  });

  protected readonly kpis = computed<KpiItem[]>(() => {
    const totals = this.data()?.totals;
    return totals ? maturityKpis(totals, 'bbh') : [];
  });

  protected readonly radar = computed(() => maturityOverview(this.data()?.categories ?? []));
  protected readonly distribution = computed(() =>
    maturityDistribution(this.data()?.maturityDistribution ?? []),
  );

  protected readonly charts = computed<AgileChart[]>(() => {
    const data = this.data();
    return data
      ? [
          statusDistribution(data.statusDistribution),
          maturityByDepartment(data.maturityByDepartment),
          completionTrend(data.completionTrend),
        ]
      : [];
  });

  protected readonly noPillar = NO_PILLAR;
  protected readonly rowId = (row: AgileDepartmentRow) => row.departmentId ?? 'none';
  protected readonly rowClass = (row: AgileDepartmentRow) =>
    row.departmentId === null ? undefined : 'clickable';
  protected readonly columns: GridColumn<AgileDepartmentRow>[] = [
    { key: 'name', header: 'Department', value: (row) => row.name, wrap: true, minWidth: 150 },
    {
      key: 'pillar',
      header: 'Pillar',
      value: (row) => row.pillar ?? NO_PILLAR,
      wrap: true,
      minWidth: 160,
    },
    {
      key: 'products',
      header: 'Products',
      value: (row) => figure(row.totals.products),
      sortValue: (row) => row.totals.products,
      numeric: true,
    },
    {
      key: 'requested',
      header: 'Requested',
      value: (row) => figure(row.totals.requested),
      sortValue: (row) => row.totals.requested,
      numeric: true,
    },
    {
      key: 'inProgress',
      header: 'In progress',
      value: (row) => figure(row.totals.inProgress),
      sortValue: (row) => row.totals.inProgress,
      numeric: true,
      wrapHeader: true,
      minWidth: 84,
    },
    {
      key: 'completed',
      header: 'Completed',
      value: (row) => figure(row.totals.completed),
      sortValue: (row) => row.totals.completed,
      numeric: true,
    },
    {
      key: 'overdue',
      header: 'Overdue',
      value: (row) => figure(row.totals.overdue),
      sortValue: (row) => row.totals.overdue,
      numeric: true,
    },
    {
      key: 'maturity',
      header: 'Average maturity',
      value: (row) => maturityText(row.totals.averageMaturity, row.totals.maturityLabel),
      sortValue: (row) => row.totals.averageMaturity ?? -1,
      wrapHeader: true,
      minWidth: 112,
    },
    {
      key: 'participation',
      header: 'Participation',
      value: (row) => percentText(row.totals.participationRate),
      sortValue: (row) => row.totals.participationRate ?? -1,
      numeric: true,
      minWidth: 110,
    },
  ];

  protected open(row: AgileDepartmentRow): void {
    if (row.departmentId !== null) {
      this.context.choose(row.departmentId);
    }
  }
}
