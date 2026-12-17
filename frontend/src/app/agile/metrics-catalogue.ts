import {
  ChangeDetectionStrategy,
  Component,
  computed,
  input,
  model,
  output,
  signal,
} from '@angular/core';
import { FORM_FIELD } from '@common/ui/form-field';
import { NONE } from './agile-figures';
import { MetricStatus, MetricsCatalogue } from './agile-models';
import {
  CatalogueMetric,
  METRIC_STATUS_KEYS,
  MetricGroup,
  MetricUses,
  NO_MATCH,
  categoryNames,
  evidenceCountText,
  familyName,
  filterMetrics,
  measurementsOf,
  perspectiveNames,
  showingText,
  statusIn,
  statusLabel,
} from './metrics-rules';
import { MetricSpark } from './metrics-spark';
import { MetricStatusChip } from './metrics-status';

interface MetricCard {
  metric: CatalogueMetric;
  status: MetricStatus;
  family: string | null;
  perspectives: string[];
  categories: string[];
  evidence: string;
  measurements: ReturnType<typeof measurementsOf>;
  target: number | null;
}

@Component({
  selector: 'ov-agile-metrics-catalogue',
  imports: [FORM_FIELD, MetricSpark, MetricStatusChip],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="filters">
      <ov-form-field
        class="search"
        help="Finds metrics by number, title, metric name, alternative names, level, maturity category and perspective."
      >
        <ov-label>Search</ov-label>
        <input
          ovInput
          type="search"
          placeholder="Metric, category, level"
          [value]="query()"
          (input)="query.set($any($event.target).value)"
        />
      </ov-form-field>
      <ov-form-field class="status" help="Shows only the metrics with this status for the product.">
        <ov-label>Status</ov-label>
        <select ovInput [value]="status() ?? ''" (change)="pickStatus($any($event.target).value)">
          <option value="">All statuses</option>
          @for (key of statuses; track key) {
            <option [value]="key">{{ label(key) }}</option>
          }
        </select>
      </ov-form-field>
      <div class="active">
        @if (group(); as chosen) {
          <span class="chip info group-filter">
            {{ chosen.name }}
            <button
              type="button"
              class="text-link remove-group"
              [attr.aria-label]="'Remove the group filter ' + chosen.name"
              (click)="group.set(null)"
            >
              Remove
            </button>
          </span>
        }
        @if (filtering()) {
          <button type="button" class="text-link clear" (click)="clear()">Clear filters</button>
        }
      </div>
      <p class="showing" role="status">{{ showing() }}</p>
    </div>
    @if (cards().length) {
      <ul class="cards">
        @for (card of cards(); track card.metric.code) {
          <li>
            <button
              type="button"
              class="metric-card"
              [attr.aria-label]="'Open ' + card.metric.title"
              (click)="opened.emit(card.metric)"
            >
              <span class="top">
                <span class="mono code">{{ card.metric.code }}</span>
                <ov-agile-metric-status [status]="card.status" />
                @if (card.family; as family) {
                  <span class="tag family">{{ family }}</span>
                }
              </span>
              <span class="title">{{ card.metric.title }}</span>
              @if (card.metric.alternativeNames) {
                <span class="alternative"
                  >Alternative names: {{ card.metric.alternativeNames }}</span
                >
              }
              <span class="tags perspectives">
                @for (name of card.perspectives; track name) {
                  <span class="tag perspective">{{ name }}</span>
                }
              </span>
              <span class="tags categories">
                @for (name of card.categories; track name) {
                  <span class="tag category">{{ name }}</span>
                }
              </span>
              <span class="foot">
                <span class="level">Level: {{ card.metric.levels ?? none }}</span>
                <span class="evidence-count">{{ card.evidence }}</span>
                <ov-agile-metric-spark
                  [measurements]="card.measurements"
                  [target]="card.target"
                  [width]="70"
                  [height]="22"
                />
              </span>
            </button>
          </li>
        }
      </ul>
    } @else {
      <p class="empty no-match">{{ noMatch }}</p>
    }
  `,
  styles: `
    :host {
      display: block;
    }

    .filters {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 12px;
      align-items: flex-end;
      margin-bottom: 10px;
    }

    .search {
      flex: 1 1 260px;
      max-width: 380px;
    }

    .status {
      flex: 0 1 220px;
    }

    .active {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 12px;
      align-items: center;
      padding-bottom: 6px;
    }

    .group-filter {
      display: inline-flex;
      gap: 8px;
      align-items: center;
      background: var(--ov-info-bg);
      color: var(--ov-info);
    }

    .showing {
      margin: 0 0 0 auto;
      padding-bottom: 6px;
      color: var(--ov-muted);
    }

    .cards {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(100%, 270px), 1fr));
      gap: 10px;
      margin: 0;
      padding: 0;
      list-style: none;

      li {
        display: flex;
        min-width: 0;
      }
    }

    .metric-card {
      display: flex;
      flex: 1;
      flex-direction: column;
      gap: 6px;
      min-width: 0;
      padding: 10px 12px;
      border: 1px solid var(--ov-border);
      border-left: 3px solid var(--ov-navy);
      background: var(--ov-card);
      color: var(--ov-text);
      font: inherit;
      text-align: left;
      cursor: pointer;

      &:hover {
        background: var(--ov-surface);
      }

      &:focus-visible {
        outline: 2px solid var(--ov-navy);
        outline-offset: 1px;
      }
    }

    .top,
    .tags,
    .foot {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 6px;
      align-items: center;
    }

    .code {
      font-size: 11.5px;
      font-weight: 600;
      color: var(--ov-muted);
    }

    .family {
      margin-left: auto;
    }

    .title {
      font-family: var(--ov-serif);
      font-size: 15px;
      color: var(--ov-navy);
    }

    .alternative {
      color: var(--ov-muted);
      font-size: 12px;
    }

    .perspective {
      background: var(--ov-info-bg);
      color: var(--ov-info);
    }

    .category {
      background: none;
      box-shadow: inset 0 0 0 1px var(--ov-border);
    }

    .foot {
      margin-top: auto;
      padding-top: 6px;
      border-top: 1px dashed var(--ov-border);
      color: var(--ov-muted);
      font-size: 11.5px;

      ov-agile-metric-spark {
        margin-left: auto;
      }
    }

    .empty {
      margin: 0;
      padding: 22px 12px;
      color: var(--ov-muted);
      text-align: center;
    }
  `,
})
export class MetricsCatalogueView {
  readonly catalogue = input.required<MetricsCatalogue>();
  readonly uses = input.required<MetricUses>();
  readonly group = model<MetricGroup | null>(null);
  readonly opened = output<CatalogueMetric>();

  protected readonly statuses = METRIC_STATUS_KEYS;
  protected readonly label = statusLabel;
  protected readonly noMatch = NO_MATCH;
  protected readonly none = NONE;
  protected readonly query = signal('');
  protected readonly status = signal<MetricStatus | null>(null);

  protected readonly filtering = computed(
    () => !!this.group() || !!this.status() || !!this.query().trim(),
  );
  protected readonly shown = computed(() =>
    filterMetrics(this.catalogue(), this.uses(), {
      query: this.query(),
      status: this.status(),
      group: this.group(),
    }),
  );
  protected readonly showing = computed(() =>
    showingText(this.shown().length, this.catalogue().metrics.length),
  );
  protected readonly cards = computed<MetricCard[]>(() => {
    const catalogue = this.catalogue();
    const uses = this.uses();
    return this.shown().map((metric) => {
      const use = uses.get(metric.code);
      return {
        metric,
        status: statusIn(uses, metric.code),
        family: familyName(catalogue, metric),
        perspectives: perspectiveNames(catalogue, metric),
        categories: categoryNames(catalogue, metric),
        evidence: evidenceCountText(use?.evidence.length ?? 0),
        measurements: measurementsOf(use),
        target: use?.target ?? null,
      };
    });
  });

  protected pickStatus(value: string): void {
    this.status.set(
      METRIC_STATUS_KEYS.includes(value as MetricStatus) ? (value as MetricStatus) : null,
    );
  }

  protected clear(): void {
    this.query.set('');
    this.status.set(null);
    this.group.set(null);
  }
}
