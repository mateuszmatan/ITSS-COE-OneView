import {
  ChangeDetectionStrategy,
  Component,
  Injector,
  computed,
  inject,
  input,
  signal,
} from '@angular/core';
import { Dialog } from '@angular/cdk/dialog';
import { rxResource } from '@angular/core/rxjs-interop';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { TOGGLES } from '@common/ui/toggle-group';
import { AgileApi } from './agile-api';
import { dayText } from './agile-figures';
import { held } from './agile-held';
import { AgileModel, AgileProductDashboard, MetricUse, MetricsCatalogue } from './agile-models';
import { AgileViewer } from './agile-viewer';
import { MetricsCatalogueView } from './metrics-catalogue';
import { MetricEvidenceLink } from './metrics-evidence';
import {
  AgileMetricPanel,
  MetricPanelData,
  MetricPanelTab,
  metricPanelConfig,
} from './metrics-panel';
import {
  CatalogueMetric,
  GROUPINGS,
  GroupCount,
  MetricGroup,
  MetricGrouping,
  betterText,
  changeOf,
  changeText,
  countOf,
  groupCount,
  groupCountText,
  groupsOf,
  latestOf,
  manageReason,
  measurementsOf,
  metricsInUse,
  perspectiveNames,
  readOnlyText,
  share,
  summaryText,
  targetText,
  usesOf,
  valueText,
} from './metrics-rules';
import { MetricSpark } from './metrics-spark';
import { MetricStatusChip } from './metrics-status';

interface MetricTile {
  group: MetricGroup;
  count: GroupCount;
  implemented: number;
  planned: number;
  text: string;
}

interface MetricRow {
  metric: CatalogueMetric;
  use: MetricUse | null;
  perspectives: string[];
  value: string;
  measuredOn: string | null;
  change: { text: string; tone: string } | null;
  target: string;
  better: string;
}

export function tilesOf(
  catalogue: MetricsCatalogue,
  grouping: MetricGrouping,
  uses: ReturnType<typeof usesOf>,
): MetricTile[] {
  return groupsOf(catalogue, grouping).map((group) => {
    const count = groupCount(catalogue, group, uses);
    return {
      group,
      count,
      implemented: share(count.implemented, count.total),
      planned: share(count.planned, count.total),
      text: groupCountText(count),
    };
  });
}

export function rowsOf(catalogue: MetricsCatalogue, uses: ReturnType<typeof usesOf>): MetricRow[] {
  return metricsInUse(catalogue, uses).map((metric) => {
    const use = uses.get(metric.code) ?? null;
    const latest = latestOf(use);
    const change = changeOf(use);
    return {
      metric,
      use,
      perspectives: perspectiveNames(catalogue, metric),
      value: valueText(latest?.value, use?.unit),
      measuredOn: latest ? dayText(latest.date) : null,
      change: change ? { text: changeText(change.delta), tone: change.tone } : null,
      target: targetText(use),
      better: use?.target !== null && use?.target !== undefined ? betterText(use.betterWhen) : '',
    };
  });
}

@Component({
  selector: 'ov-agile-product-metrics',
  imports: [
    OvLoading,
    LoadError,
    TOGGLES,
    MetricsCatalogueView,
    MetricEvidenceLink,
    MetricSpark,
    MetricStatusChip,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './metrics-tab.html',
  styleUrl: './metrics-tab.scss',
})
export class AgileProductMetrics {
  readonly dashboard = input.required<AgileProductDashboard>();
  readonly model = input<AgileModel | null>(null);

  private readonly api = inject(AgileApi);
  private readonly viewer = inject(AgileViewer);
  private readonly dialog = inject(Dialog);
  private readonly injector = inject(Injector);

  protected readonly groupings = GROUPINGS;
  protected readonly measurementsOf = measurementsOf;
  protected readonly grouping = signal<MetricGrouping>('perspective');
  protected readonly group = signal<MetricGroup | null>(null);

  private readonly productId = computed(() => this.dashboard().product.productId);

  protected readonly catalogueResource = rxResource({
    stream: () => this.api.metricsCatalogue(),
  });
  protected readonly usesResource = rxResource({
    params: () => ({ productId: this.productId(), viewAs: this.viewer.viewAs() }),
    stream: ({ params }) => this.api.metrics(params.productId),
  });
  protected readonly catalogue = computed(() =>
    this.catalogueResource.hasValue() ? this.catalogueResource.value() : undefined,
  );
  private readonly list = held<MetricUse[]>(
    () => `${this.productId()}/${this.viewer.viewAs() ?? ''}`,
    () => (this.usesResource.hasValue() ? this.usesResource.value() : undefined),
  );
  protected readonly uses = computed(() => usesOf(this.list() ?? []));
  protected readonly ready = computed(() => !!this.catalogue() && this.list() !== undefined);

  protected readonly blocked = computed(() => manageReason(this.dashboard(), this.model()));
  protected readonly readOnly = computed(() => {
    const reason = this.blocked();
    return reason ? readOnlyText(reason) : null;
  });
  protected readonly summary = computed(() => {
    const catalogue = this.catalogue();
    return catalogue ? summaryText(countOf(catalogue.metrics, this.uses())) : '';
  });
  protected readonly tiles = computed(() => {
    const catalogue = this.catalogue();
    return catalogue ? tilesOf(catalogue, this.grouping(), this.uses()) : [];
  });
  protected readonly rows = computed(() => {
    const catalogue = this.catalogue();
    return catalogue ? rowsOf(catalogue, this.uses()) : [];
  });

  protected groupBy(grouping: MetricGrouping): void {
    if (grouping !== this.grouping()) {
      this.grouping.set(grouping);
      this.group.set(null);
    }
  }

  protected pick(group: MetricGroup): void {
    this.group.update((chosen) => (chosen?.key === group.key ? null : group));
  }

  protected chosen(group: MetricGroup): boolean {
    return this.group()?.key === group.key;
  }

  protected open(metric: CatalogueMetric, tab: MetricPanelTab = 'implementation'): void {
    const catalogue = this.catalogue();
    if (!catalogue) {
      return;
    }
    this.dialog.open<unknown, MetricPanelData, AgileMetricPanel>(AgileMetricPanel, {
      ...metricPanelConfig(this.injector),
      data: {
        dashboard: this.dashboard(),
        catalogue,
        metric,
        use: this.uses().get(metric.code) ?? null,
        model: this.model(),
        tab,
        changed: (use) => this.replace(use),
      },
    });
  }

  protected reload(): void {
    if (this.catalogueResource.error()) {
      this.catalogueResource.reload();
    }
    this.usesResource.reload();
  }

  private replace(use: MetricUse): void {
    this.usesResource.update((list) => [
      ...(list ?? []).filter((entry) => entry.metricCode !== use.metricCode),
      use,
    ]);
  }
}
