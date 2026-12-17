import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { Dialog } from '@angular/cdk/dialog';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { filter } from 'rxjs';
import { OneViewContext } from '@common/context/oneview-context';
import { Notifier } from '@common/core/notifier';
import { counted } from '@common/shared/formatting';
import { GRID, GridColumn } from '@common/ui/grid';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { ADMIN_AGILE } from '../core/sections';
import { KpiCards, KpiItem } from '../shared/kpi-cards';
import { SampleData } from '../shared/sample-data';
import { ProgressBar, ProgressTone } from '../shared/progress-bar';
import { RadarChart } from '../shared/radar-chart';
import { AgileApi } from './agile-api';
import { AgileChartView } from './agile-chart';
import { categoryComparison, maturityByProduct } from './agile-charts';
import {
  DEFAULT_PERIOD,
  dayText,
  forbidden,
  notFound,
  percentText,
  respondedText,
} from './agile-figures';
import { AgileFilters } from './agile-filters';
import { held } from './agile-held';
import {
  AgileAccess,
  AgileDepartmentDashboard,
  AgileModel,
  AgileProductRow,
  AssessmentStatus,
  AssessmentView,
} from './agile-models';
import { AgileNoAccess } from './agile-no-access';
import { AgileRequestDialog, AgileRequestDialogData } from './agile-request-dialog';
import { NOT_MAPPED, NO_PILLAR, maturityKpis, periodChoices, periodLabel } from './agile-totals';
import { AgileViewer } from './agile-viewer';
import {
  AssessmentStatusChip,
  THRESHOLD_REACHED_STATUSES,
  maturityText,
  requestBlocked,
  statusLabel,
} from './assessment-status';

interface ProductProgress {
  productId: number;
  name: string;
  value: number | null;
  tone: ProgressTone;
  state: string;
}

export function progressOf(row: AgileProductRow): ProductProgress {
  const responded = respondedText(row.responded, row.invited);
  const reached = THRESHOLD_REACHED_STATUSES.includes(row.status);
  const waiting = row.status === 'REQUESTED';
  return {
    productId: row.productId,
    name: row.name,
    value: row.participationRate,
    tone: reached ? 'success' : row.status === 'OVERDUE' ? 'danger' : waiting ? 'neutral' : 'info',
    state: waiting
      ? 'Requested, not started yet'
      : reached
        ? `${responded} · threshold reached`
        : row.status === 'IN_PROGRESS' && row.invited > 0
          ? `${responded} · below the threshold`
          : responded,
  };
}

export function requestedText(product: string): string {
  return `An assessment of ${product} was requested. A system owner of the product starts it.`;
}

@Component({
  selector: 'ov-agile-department',
  imports: [
    RouterLink,
    GRID,
    OvLoading,
    LoadError,
    KpiCards,
    ProgressBar,
    RadarChart,
    AgileFilters,
    AgileChartView,
    AgileNoAccess,
    AssessmentStatusChip,
    SampleData,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agile-department.html',
  styleUrl: './agile-dashboard.scss',
})
export class AgileDepartmentView {
  readonly departmentId = input.required<number>();
  readonly period = input(DEFAULT_PERIOD);
  readonly status = input<AssessmentStatus | null>(null);
  readonly access = input<AgileAccess | null>(null);
  readonly model = input<AgileModel | null>(null);

  private readonly api = inject(AgileApi);
  private readonly context = inject(OneViewContext);
  private readonly viewer = inject(AgileViewer);
  private readonly dialog = inject(Dialog);
  private readonly notifier = inject(Notifier);

  protected readonly adminPath = ADMIN_AGILE.path;
  protected readonly name = computed(() => this.context.department()?.name ?? 'This department');
  protected readonly noPillar = NO_PILLAR;
  protected readonly notMapped = NOT_MAPPED;
  protected readonly maturityText = maturityText;

  protected readonly resource = rxResource({
    params: () => ({
      departmentId: this.departmentId(),
      period: this.period(),
      status: this.status(),
      viewAs: this.viewer.viewAs(),
    }),
    stream: ({ params }) =>
      this.api.department(params.departmentId, {
        period: params.period === DEFAULT_PERIOD ? null : params.period,
        status: params.status,
      }),
  });
  protected readonly data = held<AgileDepartmentDashboard>(
    () => `${this.departmentId()}/${this.viewer.viewAs() ?? ''}`,
    () => (this.resource.hasValue() ? this.resource.value() : undefined),
  );
  protected readonly denied = computed(() => forbidden(this.resource.error()));
  protected readonly missing = computed(() => notFound(this.resource.error()));
  protected readonly filtered = computed(() => !!this.status() || this.period() !== DEFAULT_PERIOD);

  protected readonly periods = computed(() => periodChoices(this.data()?.periods, this.period()));

  protected readonly summary = computed(() => {
    const data = this.data();
    return data
      ? `${counted(data.products.length, 'product')} · ${periodLabel(this.periods(), data.period)}`
      : '';
  });

  protected readonly kpis = computed<KpiItem[]>(() => {
    const totals = this.data()?.totals;
    return totals ? maturityKpis(totals, 'department') : [];
  });

  protected readonly byProduct = computed(() => maturityByProduct(this.data()?.products ?? []));
  protected readonly progress = computed(() =>
    (this.data()?.products ?? []).filter((row) => row.status !== 'NOT_STARTED').map(progressOf),
  );
  protected readonly radar = computed(() => {
    const data = this.data();
    return categoryComparison(data?.categories ?? [], data?.department.name ?? this.name());
  });

  protected readonly rowId = (row: AgileProductRow) => row.productId;
  protected readonly rowClass = () => 'clickable';
  protected readonly columns: GridColumn<AgileProductRow>[] = [
    { key: 'name', header: 'Product', value: (row) => row.name, wrap: true, minWidth: 205 },
    {
      key: 'apolloId',
      header: 'Apollo ID',
      value: (row) => row.apolloId ?? NOT_MAPPED,
      wrap: true,
      minWidth: 105,
    },
    {
      key: 'status',
      header: 'Assessment status',
      value: (row) => statusLabel(row.status),
      wrap: true,
      wrapHeader: true,
      minWidth: 128,
    },
    {
      key: 'participation',
      header: 'Participation rate',
      value: (row) => percentText(row.participationRate),
      sortValue: (row) => row.participationRate ?? -1,
      numeric: true,
      wrapHeader: true,
      minWidth: 110,
    },
    {
      key: 'maturity',
      header: 'Maturity level',
      value: (row) => maturityText(row.maturity, row.maturityLabel),
      sortValue: (row) => row.maturity ?? -1,
      wrap: true,
      wrapHeader: true,
      minWidth: 140,
    },
    {
      key: 'lastAssessmentOn',
      header: 'Last assessment',
      value: (row) => dayText(row.lastAssessmentOn),
      sortValue: (row) => row.lastAssessmentOn ?? '',
      wrapHeader: true,
      minWidth: 108,
    },
    {
      key: 'nextAssessmentDueOn',
      header: 'Next assessment due',
      value: (row) => dayText(row.nextAssessmentDueOn),
      sortValue: (row) => row.nextAssessmentDueOn ?? '',
      wrapHeader: true,
      minWidth: 118,
    },
    { key: 'actions', header: 'Actions', wrap: true, minWidth: 170 },
  ];

  protected blocked(row: AgileProductRow): string | null {
    return requestBlocked(row.name, row.permissions, row.open, this.model());
  }

  protected open(row: AgileProductRow): void {
    this.context.choose(this.departmentId(), row.productId);
  }

  protected request(row: AgileProductRow): void {
    if (this.blocked(row) !== null) {
      return;
    }
    this.dialog
      .open<AssessmentView, AgileRequestDialogData, AgileRequestDialog>(AgileRequestDialog, {
        data: {
          productId: row.productId,
          productName: row.name,
          departmentName: this.data()?.department.name,
        },
      })
      .closed.pipe(filter((requested): requested is AssessmentView => !!requested))
      .subscribe(() => {
        this.notifier.success(requestedText(row.name));
        this.resource.reload();
      });
  }
}
