import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  linkedSignal,
  model,
} from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { OneViewContext } from '@common/context/oneview-context';
import { counted } from '@common/shared/formatting';
import { FORM_FIELD } from '@common/ui/form-field';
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
  defectTrends,
  executionTrends,
  manualVsAutomated,
  qualityByBusinessService,
} from './qa-charts';
import { figure, hours, percent, periodText, statusLook } from './qa-figures';
import { QualityBusinessServiceRow, QualityDashboard, QualityRange } from './qa-models';
import { QaPeriod } from './qa-period';
import { QualityStatusChip } from './quality-status';

@Component({
  selector: 'ov-qa-all',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    FORM_FIELD,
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
  templateUrl: './qa-all.html',
  styleUrl: './qa-dashboard.scss',
})
export class QaAll {
  readonly range = input.required<QualityRange>();
  readonly lineOfBusiness = model<string | null>(null);

  private readonly api = inject(QualityApi);
  private readonly context = inject(OneViewContext);

  protected readonly adminPath = ADMIN_QA.path;
  protected readonly lob = new FormControl<string | null>(null);
  protected readonly businessService = new FormControl<number | null>(null);

  protected readonly resource = rxResource({
    params: () => ({ range: this.range(), lineOfBusiness: this.lineOfBusiness() }),
    stream: ({ params }) => this.api.dashboard(params.range, params.lineOfBusiness),
  });
  protected readonly data = linkedSignal<
    QualityDashboard | undefined,
    QualityDashboard | undefined
  >({
    source: () => (this.resource.hasValue() ? this.resource.value() : undefined),
    computation: (next, previous) => next ?? previous?.value,
  });

  protected readonly services = computed(() =>
    (this.data()?.businessServices ?? []).filter((row) => row.departmentId !== null),
  );
  protected readonly summary = computed(() => {
    const data = this.data();
    return data
      ? `${counted(data.businessServices.length, 'business service')} · ${periodText(data.range)}`
      : '';
  });

  protected readonly kpis = computed<KpiItem[]>(() => {
    const totals = this.data()?.totals;
    return totals
      ? [
          { label: 'Total applications', value: figure(totals.applications) },
          {
            label: 'Total test executions',
            value: figure(totals.testExecutions),
            hint: `${figure(totals.automatedExecutions)} automated · ${figure(totals.manualExecutions)} manual`,
          },
          {
            label: 'Test automation coverage',
            value: percent(totals.automationCoverage),
            hint: `of ${figure(totals.testCases)} test cases`,
          },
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
          executionTrends(data),
          manualVsAutomated(data),
          defectTrends(data),
          qualityByBusinessService(data.businessServices),
        ]
      : [];
  });

  protected readonly rowId = (row: QualityBusinessServiceRow) => row.departmentId ?? 'none';
  protected readonly rowClass = (row: QualityBusinessServiceRow) =>
    row.departmentId === null ? undefined : 'clickable';
  protected readonly columns: GridColumn<QualityBusinessServiceRow>[] = [
    { key: 'name', header: 'Business service', value: (row) => row.name, minWidth: 170 },
    {
      key: 'applications',
      header: 'Applications',
      value: (row) => figure(row.totals.applications),
      sortValue: (row) => row.totals.applications,
      numeric: true,
    },
    {
      key: 'testExecutions',
      header: 'Test executions',
      value: (row) => figure(row.totals.testExecutions),
      sortValue: (row) => row.totals.testExecutions,
      numeric: true,
      wrapHeader: true,
      minWidth: 118,
    },
    {
      key: 'automationCoverage',
      header: 'Automation coverage',
      value: (row) => percent(row.totals.automationCoverage),
      sortValue: (row) => row.totals.automationCoverage ?? -1,
      numeric: true,
      wrapHeader: true,
      minWidth: 118,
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

  constructor() {
    effect(() => {
      const chosen = this.lineOfBusiness();
      if (this.lob.value !== chosen) {
        this.lob.setValue(chosen, { emitEvent: false });
      }
    });
    effect(() => {
      const chosen = this.lineOfBusiness();
      const known = this.data()?.linesOfBusiness;
      if (chosen !== null && known && !known.includes(chosen)) {
        this.lineOfBusiness.set(null);
      }
    });
    this.lob.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe((chosen) => this.lineOfBusiness.set(chosen));
    this.businessService.valueChanges.pipe(takeUntilDestroyed()).subscribe((departmentId) => {
      if (departmentId !== null) {
        this.context.choose(departmentId);
      }
    });
  }

  protected open(row: QualityBusinessServiceRow): void {
    if (row.departmentId !== null) {
      this.context.choose(row.departmentId);
    }
  }
}
