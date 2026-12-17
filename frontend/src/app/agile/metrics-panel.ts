import {
  ChangeDetectionStrategy,
  Component,
  Injector,
  computed,
  inject,
  signal,
} from '@angular/core';
import { DIALOG_DATA, DialogConfig } from '@angular/cdk/dialog';
import { createGlobalPositionStrategy } from '@angular/cdk/overlay';
import { DIALOG } from '@common/ui/dialog';
import { OvTab, OvTabs } from '@common/ui/tabs';
import { AgileModel, AgileProductDashboard, MetricUse, MetricsCatalogue } from './agile-models';
import { MetricDescription } from './metrics-description';
import { MetricImplementation } from './metrics-implementation';
import {
  CatalogueMetric,
  efficacyName,
  familyName,
  manageReason,
  perspectiveNames,
} from './metrics-rules';
import { MetricStatusChip } from './metrics-status';

export type MetricPanelTab = 'implementation' | 'description';

export interface MetricPanelData {
  dashboard: AgileProductDashboard;
  catalogue: MetricsCatalogue;
  metric: CatalogueMetric;
  use: MetricUse | null;
  model: AgileModel | null;
  tab?: MetricPanelTab;
  changed?: (use: MetricUse) => void;
}

export const PANEL_TABS: readonly OvTab[] = [
  { key: 'implementation', label: 'Implementation' },
  { key: 'description', label: 'Catalogue description' },
];

type MetricPanelConfig = Pick<
  DialogConfig,
  'positionStrategy' | 'width' | 'maxWidth' | 'height' | 'maxHeight' | 'panelClass'
>;

export function metricPanelConfig(injector: Injector): MetricPanelConfig {
  return {
    positionStrategy: createGlobalPositionStrategy(injector).top('0').right('0'),
    width: 'min(900px, 100vw)',
    maxWidth: '100vw',
    height: '100vh',
    maxHeight: '100vh',
    panelClass: 'ov-dialog',
  };
}

@Component({
  selector: 'ov-agile-metric-panel',
  imports: [DIALOG, OvTabs, MetricStatusChip, MetricImplementation, MetricDescription],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header class="panel-header">
      <div class="top">
        <span class="mono code">{{ metric.code }}</span>
        <ov-agile-metric-status [status]="status()" />
        @if (family) {
          <span class="tag family">{{ family }}</span>
        }
        <button type="button" class="btn btn-outline-primary close" ovDialogClose>Close</button>
      </div>
      <h2 ovDialogTitle>{{ metric.title }}</h2>
      @if (metricName) {
        <p class="names metric-name">Metric name: {{ metricName }}</p>
      }
      @if (metric.alternativeNames) {
        <p class="names alternative-names">Alternative names: {{ metric.alternativeNames }}</p>
      }
      <p class="tags">
        @for (name of perspectives; track name) {
          <span class="tag perspective">{{ name }}</span
          >&ngsp;
        }
        @if (metric.perspectiveProposed) {
          <span class="muted proposed">The perspectives are a proposal.</span>
        }
        @if (efficacy) {
          <span class="tag efficacy">Team efficacy: {{ efficacy }}</span>
        }
      </p>
      <ov-tabs #bar label="Parts of the metric" [tabs]="tabs" [(selected)]="selected" />
    </header>
    <div
      class="panel-body"
      role="tabpanel"
      [id]="bar.panelId(selected())"
      [attr.aria-labelledby]="bar.tabId(selected())"
    >
      @if (selected() === 'description') {
        <ov-agile-metric-description [catalogue]="data.catalogue" [metric]="metric" />
      }
      <ov-agile-metric-implementation
        [style.display]="selected() === 'implementation' ? null : 'none'"
        [productId]="data.dashboard.product.productId"
        [productName]="data.dashboard.product.name"
        [metric]="metric"
        [use]="data.use"
        [blocked]="blocked"
        (changed)="changed($event)"
      />
    </div>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      height: 100%;
      min-height: 0;
    }

    .panel-header {
      flex: none;
      padding: 14px 20px 0;
      border-bottom: 1px solid var(--ov-border);
      border-top: 3px solid var(--ov-navy);
    }

    .top {
      display: flex;
      flex-wrap: wrap;
      gap: 6px 10px;
      align-items: center;
      margin-bottom: 6px;
    }

    .code {
      font-size: 12px;
      font-weight: 600;
      color: var(--ov-muted);
    }

    .close {
      margin-left: auto;
    }

    .names {
      margin: 0;
      color: var(--ov-muted);
      font-size: 12px;
    }

    .tags {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 6px;
      align-items: baseline;
      margin: 6px 0 10px;
    }

    .perspective {
      background: var(--ov-info-bg);
      color: var(--ov-info);
    }

    .efficacy {
      background: none;
      box-shadow: inset 0 0 0 1px var(--ov-border);
    }

    .proposed {
      font-size: 12px;
    }

    ov-tabs {
      margin-bottom: -1px;
      border-bottom: 0;
    }

    .panel-body {
      flex: 1 1 auto;
      min-height: 0;
      padding: 14px 20px 16px;
      overflow: auto;
    }
  `,
})
export class AgileMetricPanel {
  protected readonly data = inject<MetricPanelData>(DIALOG_DATA);

  protected readonly metric = this.data.metric;
  protected readonly tabs = PANEL_TABS;
  protected readonly selected = signal<string>(this.data.tab ?? 'implementation');
  protected readonly family = familyName(this.data.catalogue, this.metric);
  protected readonly efficacy = this.metric.perspectives.includes('team')
    ? efficacyName(this.data.catalogue, this.metric)
    : null;
  protected readonly perspectives = perspectiveNames(this.data.catalogue, this.metric);
  protected readonly metricName =
    this.metric.metricName && this.metric.metricName !== this.metric.title
      ? this.metric.metricName
      : null;
  protected readonly blocked = manageReason(this.data.dashboard, this.data.model);

  private readonly current = signal<MetricUse | null>(this.data.use);
  protected readonly status = computed(() => this.current()?.status ?? 'NONE');

  protected changed(use: MetricUse): void {
    this.current.set(use);
    this.data.changed?.(use);
  }
}
