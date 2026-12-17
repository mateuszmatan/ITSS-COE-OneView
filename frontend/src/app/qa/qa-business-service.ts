import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  linkedSignal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { OneViewContext } from '@common/context/oneview-context';
import { counted } from '@common/shared/formatting';
import { GRID, GridColumn } from '@common/ui/grid';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { ADMIN_QA } from '../core/sections';
import { KpiCards, KpiItem } from '../shared/kpi-cards';
import { SampleData } from '../shared/sample-data';
import { QualityApi } from './qa-api';
import { QaChartView } from './qa-chart';
import {
  QaChart,
  automationVsManual,
  defectsByApplication,
  testResults,
  testingActivity,
} from './qa-charts';
import { figure, hours, notFound, percent, periodText, statusLook } from './qa-figures';
import {
  QualityApplicationRow,
  QualityBusinessServiceDashboard,
  QualityRange,
  QualityTotals,
} from './qa-models';
import { QaPeriod } from './qa-period';
import { QualityStatusChip } from './quality-status';

interface Held {
  departmentId: number;
  value: QualityBusinessServiceDashboard | undefined;
}

export function resultsText(totals: QualityTotals): string {
  return totals.testExecutions === 0
    ? 'No executions'
    : `${figure(totals.passed)} passed · ${figure(totals.failed)} failed (${percent(totals.passRate)})`;
}

@Component({
  selector: 'ov-qa-business-service',
  imports: [
    RouterLink,
    GRID,
    OvLoading,
    LoadError,
    KpiCards,
    SampleData,
    QaPeriod,
    QaChartView,
    QualityStatusChip,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './qa-business-service.html',
  styleUrl: './qa-dashboard.scss',
})
export class QaBusinessService {
  readonly departmentId = input.required<number>();
  readonly range = input.required<QualityRange>();

  private readonly api = inject(QualityApi);
  private readonly context = inject(OneViewContext);

  protected readonly adminPath = ADMIN_QA.path;
  protected readonly scopeName = this.context.scopeName;

  protected readonly resource = rxResource({
    params: () => ({ departmentId: this.departmentId(), range: this.range() }),
    stream: ({ params }) => this.api.businessService(params.departmentId, params.range),
  });
  private readonly held = linkedSignal<Held, QualityBusinessServiceDashboard | undefined>({
    source: () => ({
      departmentId: this.departmentId(),
      value: this.resource.hasValue() ? this.resource.value() : undefined,
    }),
    computation: (next, previous) =>
      next.value ??
      (previous?.source.departmentId === next.departmentId ? previous.value : undefined),
  });
  protected readonly data = this.held.asReadonly();
  protected readonly missing = computed(() => notFound(this.resource.error()));

  protected readonly summary = computed(() => {
    const data = this.data();
    return data
      ? `${counted(data.applications.length, 'application')} · ${periodText(data.range)}`
      : '';
  });

  protected readonly kpis = computed<KpiItem[]>(() => {
    const totals = this.data()?.totals;
    return totals
      ? [
          { label: 'Applications', value: figure(totals.applications) },
          {
            label: 'Test executions',
            value: figure(totals.testExecutions),
            hint: `pass rate ${percent(totals.passRate)}`,
          },
          {
            label: 'Automated tests',
            value: figure(totals.automatedExecutions),
            hint: `automation coverage ${percent(totals.automationCoverage)}`,
          },
          { label: 'Manual tests', value: figure(totals.manualExecutions) },
          {
            label: 'Open defects',
            value: figure(totals.openDefects),
            hint: `${figure(totals.criticalDefects)} critical`,
            tone: totals.criticalDefects > 0 ? 'danger' : 'info',
          },
          {
            label: 'Manual hours saved',
            value: hours(totals.manualHoursSaved),
            hint: 'by test automation',
            tone: 'success',
          },
        ]
      : [];
  });

  protected readonly charts = computed<QaChart[]>(() => {
    const data = this.data();
    return data
      ? [
          testingActivity(data),
          automationVsManual(data.applications),
          defectsByApplication(data.applications),
          testResults(data.applications),
        ]
      : [];
  });

  protected readonly rowId = (row: QualityApplicationRow) => row.productId;
  protected readonly rowClass = () => 'clickable';
  protected readonly columns: GridColumn<QualityApplicationRow>[] = [
    { key: 'name', header: 'Application', value: (row) => row.name, wrap: true, minWidth: 250 },
    {
      key: 'apolloId',
      header: 'Apollo ID',
      value: (row) => row.apolloId ?? 'Not mapped',
    },
    {
      key: 'automated',
      header: 'Automated tests',
      value: (row) => figure(row.totals.automatedExecutions),
      sortValue: (row) => row.totals.automatedExecutions,
      numeric: true,
      wrapHeader: true,
      minWidth: 112,
    },
    {
      key: 'manual',
      header: 'Manual tests',
      value: (row) => figure(row.totals.manualExecutions),
      sortValue: (row) => row.totals.manualExecutions,
      numeric: true,
      wrapHeader: true,
      minWidth: 88,
    },
    {
      key: 'results',
      header: 'Test results',
      value: (row) => resultsText(row.totals),
      sortValue: (row) => row.totals.passRate ?? -1,
      wrap: true,
      minWidth: 150,
    },
    {
      key: 'openDefects',
      header: 'Open defects',
      value: (row) => figure(row.totals.openDefects),
      sortValue: (row) => row.totals.openDefects,
      numeric: true,
      wrapHeader: true,
      minWidth: 96,
    },
    {
      key: 'status',
      header: 'Quality status',
      value: (row) => statusLook(row.totals.status).label,
      wrapHeader: true,
      minWidth: 128,
    },
  ];

  protected open(row: QualityApplicationRow): void {
    this.context.choose(this.departmentId(), row.productId);
  }
}
