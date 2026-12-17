import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  linkedSignal,
} from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { OneViewContext } from '@common/context/oneview-context';
import { Option } from '@common/shared/formatting';
import { FORM_FIELD } from '@common/ui/form-field';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { ADMIN_QA } from '../core/sections';
import { GrafanaPanel } from '../shared/grafana-panel';
import { KpiCards, KpiItem } from '../shared/kpi-cards';
import { SampleData } from '../shared/sample-data';
import { QualityApi } from './qa-api';
import { QaPlaceholder, placeholderFor } from './qa-charts';
import { QUALITY_CATEGORIES, figure, hours, notFound, percent } from './qa-figures';
import {
  QualityApplicationDashboard,
  QualityChartCategory,
  QualityPanel,
  QualityRange,
} from './qa-models';
import { QaPeriod } from './qa-period';
import { QaPlaceholderView } from './qa-placeholder';
import { QualityStatusChip } from './quality-status';

interface Held {
  productId: number;
  value: QualityApplicationDashboard | undefined;
}

interface ShownPanel extends QualityPanel {
  placeholder: QaPlaceholder | null;
}

interface ShownCategory {
  key: QualityChartCategory;
  title: string;
  summary: string;
  panels: ShownPanel[];
}

@Component({
  selector: 'ov-qa-application',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    FORM_FIELD,
    OvLoading,
    LoadError,
    KpiCards,
    SampleData,
    GrafanaPanel,
    QaPeriod,
    QaPlaceholderView,
    QualityStatusChip,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './qa-application.html',
  styleUrl: './qa-dashboard.scss',
})
export class QaApplication {
  readonly productId = input.required<number>();
  readonly range = input.required<QualityRange>();

  private readonly api = inject(QualityApi);
  private readonly context = inject(OneViewContext);

  protected readonly adminPath = ADMIN_QA.path;
  protected readonly scopeName = this.context.scopeName;
  protected readonly chosen = new FormControl<number | null>(null);

  protected readonly resource = rxResource({
    params: () => ({ productId: this.productId(), range: this.range() }),
    stream: ({ params }) => this.api.applicationDashboard(params.productId, params.range),
  });
  protected readonly siblings = rxResource({ stream: () => this.api.applications() });

  private readonly held = linkedSignal<Held, QualityApplicationDashboard | undefined>({
    source: () => ({
      productId: this.productId(),
      value: this.resource.hasValue() ? this.resource.value() : undefined,
    }),
    computation: (next, previous) =>
      next.value ?? (previous?.source.productId === next.productId ? previous.value : undefined),
  });
  protected readonly data = this.held.asReadonly();
  protected readonly missing = computed(() => notFound(this.resource.error()));
  protected readonly loading = computed(
    () => this.resource.isLoading() || this.siblings.isLoading(),
  );

  protected readonly choices = computed<Option<number>[]>(() => {
    const productId = this.productId();
    const current = this.data()?.application;
    const all = this.siblings.hasValue() ? this.siblings.value() : [];
    const own = all.find((application) => application.productId === productId);
    const departmentId = current
      ? current.departmentId
      : (own?.departmentId ?? this.context.departmentId());
    const others = all.filter(
      (application) =>
        application.productId !== productId &&
        application.departmentId === departmentId &&
        application.enabled &&
        application.visible !== false,
    );
    return [
      { value: productId, label: current?.name ?? own?.name ?? this.scopeName() },
      ...others.map((application) => ({ value: application.productId, label: application.name })),
    ].sort((a, b) => a.label.localeCompare(b.label, 'en', { sensitivity: 'base' }));
  });

  protected readonly kpis = computed<KpiItem[]>(() => {
    const totals = this.data()?.totals;
    return totals
      ? [
          {
            label: 'Total test cases',
            value: figure(totals.testCases),
            hint: `${percent(totals.automationCoverage)} automated`,
          },
          {
            label: 'Test executions',
            value: figure(totals.testExecutions),
            hint: `${figure(totals.automatedExecutions)} automated · ${figure(totals.manualExecutions)} manual`,
          },
          {
            label: 'Passed tests',
            value: figure(totals.passed),
            hint: `pass rate ${percent(totals.passRate)}`,
            tone: 'success',
          },
          {
            label: 'Failed tests',
            value: figure(totals.failed),
            tone: totals.failed > 0 ? 'danger' : 'neutral',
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

  protected readonly targets = computed(() => {
    const targets = this.data()?.targets;
    return targets
      ? `a pass rate of at least ${percent(targets.passRateTarget)}, an automation coverage of at least ${percent(targets.coverageTarget)} and at most ${figure(targets.maxCriticalDefects)} open critical defects`
      : '';
  });

  protected readonly categories = computed<ShownCategory[]>(() => {
    const data = this.data();
    if (!data) {
      return [];
    }
    return QUALITY_CATEGORIES.map(({ key, title }) => {
      const panels = data.panels
        .filter((panel) => panel.category === key)
        .map((panel) => ({
          ...panel,
          placeholder: panel.embedUrl ? null : placeholderFor(panel.chart, data),
        }));
      const framed = panels.filter((panel) => panel.embedUrl).length;
      return {
        key,
        title,
        panels,
        summary: `${framed} of ${panels.length} charts from Grafana`,
      };
    }).filter((category) => category.panels.length > 0);
  });

  constructor() {
    effect(() => {
      const productId = this.productId();
      this.choices();
      if (this.chosen.value !== productId) {
        this.chosen.setValue(productId, { emitEvent: false });
      }
    });
    this.chosen.valueChanges.pipe(takeUntilDestroyed()).subscribe((productId) => {
      if (productId !== null && productId !== this.productId()) {
        this.context.chooseApplication(productId);
      }
    });
  }

  protected refresh(): void {
    this.resource.reload();
    this.siblings.reload();
  }
}
