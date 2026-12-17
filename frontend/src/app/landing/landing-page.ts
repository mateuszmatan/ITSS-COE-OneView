import { ChangeDetectionStrategy, Component, ResourceRef, computed, inject } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { OneViewContext } from '@common/context/oneview-context';
import { AgileApi } from '../agile/agile-api';
import { scoreText } from '../agile/agile-figures';
import { AgileSummary } from '../agile/agile-models';
import { MonitoringApi } from '../core/api';
import { ProductHealth, RunResult } from '../core/models';
import { AGILE, AREAS, DEVSECOPS, LANDING, QA } from '../core/sections';
import { QualityApi } from '../qa/qa-api';
import { figure, percent, statusLook } from '../qa/qa-figures';
import { QualitySummary } from '../qa/qa-models';

export interface AreaFigure {
  value: string;
  label: string;
}

interface AreaFigures {
  state: 'loading' | 'error' | 'shown';
  figures: AreaFigure[];
  sample?: boolean;
}

function figuresOf<T>(
  resource: ResourceRef<T | undefined>,
  figures: (value: T) => AreaFigure[],
  sample: (value: T) => boolean = () => false,
): AreaFigures {
  if (resource.error()) {
    return { state: 'error', figures: [] };
  }
  if (!resource.hasValue()) {
    return { state: 'loading', figures: [] };
  }
  const value = resource.value() as T;
  return { state: 'shown', figures: figures(value), sample: sample(value) };
}

export function devSecOpsFigures(products: readonly ProductHealth[]): AreaFigure[] {
  const totals: Partial<Record<RunResult, number>> = {};
  for (const product of products) {
    for (const [status, count] of Object.entries(product.statusCounts) as [RunResult, number][]) {
      totals[status] = (totals[status] ?? 0) + count;
    }
  }
  const pipelines = Object.values(totals).reduce((sum, count) => sum + (count ?? 0), 0);
  return [
    { value: String(pipelines), label: pipelines === 1 ? 'pipeline' : 'pipelines' },
    { value: String(totals.SUCCESS ?? 0), label: 'passed' },
    {
      value: String((totals.FAILURE ?? 0) + (totals.UNSTABLE ?? 0)),
      label: 'failed or with warnings',
    },
  ];
}

export function qualityFigures(summary: QualitySummary, one: boolean): AreaFigure[] {
  const measured: AreaFigure[] = [
    { value: percent(summary.automationCoverage), label: 'automation coverage' },
    {
      value: figure(summary.openDefects),
      label: summary.openDefects === 1 ? 'open defect' : 'open defects',
    },
  ];
  if (one) {
    return summary.applications === 0
      ? [{ value: 'Does not take part', label: 'in QM Metrics' }]
      : [{ value: statusLook(summary.status).label, label: 'quality status' }, ...measured];
  }
  return [
    {
      value: figure(summary.applications),
      label: summary.applications === 1 ? 'application takes part' : 'applications take part',
    },
    ...(summary.applications === 0 ? [] : measured),
    ...(summary.notSetUp === 0 ? [] : [{ value: figure(summary.notSetUp), label: 'not set up' }]),
  ];
}

function assessmentState(summary: AgileSummary): AreaFigure {
  if (summary.overdue > 0) {
    return { value: 'Overdue', label: 'assessment' };
  }
  if (summary.completed > 0) {
    return { value: 'Completed', label: 'assessment' };
  }
  return summary.inProgress > 0
    ? { value: 'In progress', label: 'assessment' }
    : { value: 'Not assessed', label: 'yet' };
}

function maturityFigure(summary: AgileSummary, label: string): AreaFigure {
  return {
    value: scoreText(summary.averageMaturity),
    label: summary.maturityLabel ? `${label}, ${summary.maturityLabel}` : label,
  };
}

export function agileFigures(summary: AgileSummary, one: boolean): AreaFigure[] {
  if (one) {
    if (summary.products === 0) {
      return [{ value: 'Does not take part', label: 'in Agile COE' }];
    }
    return [
      assessmentState(summary),
      ...(summary.averageMaturity === null ? [] : [maturityFigure(summary, 'agile maturity')]),
    ];
  }
  const taking: AreaFigure[] =
    summary.products === 0
      ? []
      : [
          maturityFigure(summary, 'average maturity'),
          {
            value: figure(summary.completed),
            label: summary.completed === 1 ? 'assessment completed' : 'assessments completed',
          },
          { value: figure(summary.inProgress), label: 'in progress' },
          ...(summary.overdue === 0 ? [] : [{ value: figure(summary.overdue), label: 'overdue' }]),
        ];
  return [
    {
      value: figure(summary.products),
      label: summary.products === 1 ? 'product takes part' : 'products take part',
    },
    ...taking,
    ...(summary.notTakingPart === 0
      ? []
      : [
          {
            value: figure(summary.notTakingPart),
            label: summary.notTakingPart === 1 ? 'does not take part' : 'do not take part',
          },
        ]),
  ];
}

@Component({
  selector: 'ov-landing-page',
  imports: [RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <header class="page-header">
        <div>
          <h1>{{ landing.heading }}</h1>
          <p class="page-description">{{ landing.description }}</p>
        </div>
      </header>

      <p class="scope-note">
        @if (level() === 'bbh') {
          The figures on the cards are for the whole of BBH. Choose a business service or an
          application above to see only theirs.
        } @else {
          The figures on the cards are for {{ scopeName() }}. Choose All business services above to
          see the whole of BBH.
        }
      </p>

      <ul class="areas">
        @for (area of areas; track area.key) {
          <li>
            <a class="card area-card" [routerLink]="area.path">
              <h2>{{ area.label }}</h2>
              <p class="area-description">{{ area.description }}</p>
              @if (area.sections.length > 1) {
                <ul class="area-sections" [attr.aria-label]="'Sections of ' + area.label">
                  @for (section of area.sections; track section.path) {
                    <li>{{ section.label }}</li>
                  }
                </ul>
              }
              @if (figures()[area.key]; as summary) {
                @switch (summary.state) {
                  @case ('shown') {
                    <ul class="area-figures" [attr.aria-label]="area.label + ' in ' + scopeName()">
                      @for (figure of summary.figures; track figure.label) {
                        <li>
                          <strong>{{ figure.value }}</strong
                          >&ngsp;<span>{{ figure.label }}</span>
                        </li>
                      }
                    </ul>
                    @if (summary.sample) {
                      <p class="area-sample">
                        Sample data: these figures are examples, not production metrics.
                      </p>
                    }
                  }
                  @case ('error') {
                    <p class="area-figures-note">The figures could not be read just now.</p>
                  }
                  @default {
                    <p class="area-figures-note">Reading the figures…</p>
                  }
                }
              }
              <span class="area-open">Open {{ area.label }}</span>
            </a>
          </li>
        }
      </ul>
    </div>
  `,
  styles: `
    .areas {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
      gap: 16px;
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .areas > li {
      display: flex;
    }

    .area-card {
      display: flex;
      flex: 1;
      flex-direction: column;
      gap: 10px;
      min-height: 220px;
      padding: 18px 20px;
      border-top: 4px solid var(--ov-navy);
      border-radius: 4px;
      color: var(--ov-text);
      text-decoration: none;
      transition:
        box-shadow 0.15s ease,
        border-color 0.15s ease;

      &:hover,
      &:focus-visible {
        border-color: var(--ov-navy);
        box-shadow: 0 4px 14px rgba(12, 35, 64, 0.16);
      }

      &:focus-visible {
        outline: 2px solid var(--ov-navy);
        outline-offset: 2px;
      }

      h2 {
        margin: 0;
        color: var(--ov-navy);
        font-family: var(--ov-serif);
        font-size: 21px;
        font-weight: 400;
      }
    }

    .area-description {
      margin: 0;
      color: var(--ov-muted);
      line-height: 1.45;
    }

    .area-sections {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
      margin: 0;
      padding: 0;
      list-style: none;

      li {
        padding: 2px 9px;
        border-radius: 10px;
        background: var(--ov-neutral-bg);
        color: var(--ov-neutral);
        font-size: 11.5px;
        font-weight: 600;
        white-space: nowrap;
      }
    }

    .scope-note {
      margin: -4px 0 12px;
      color: var(--ov-muted);
      font-size: 12.5px;
    }

    .area-figures {
      display: flex;
      flex-wrap: wrap;
      gap: 6px 18px;
      margin: 0;
      padding: 8px 0 0;
      border-top: 1px solid var(--ov-border);
      list-style: none;

      li {
        display: flex;
        align-items: baseline;
        gap: 5px;
        font-size: 12.5px;
      }

      strong {
        color: var(--ov-navy);
        font-family: var(--ov-serif);
        font-size: 18px;
        font-weight: 500;
      }

      span {
        color: var(--ov-muted);
      }
    }

    .area-figures-note {
      margin: 0;
      padding-top: 8px;
      border-top: 1px solid var(--ov-border);
      color: var(--ov-muted);
      font-size: 12px;
    }

    .area-sample {
      margin: -4px 0 0;
      color: var(--ov-warning);
      font-size: 11.5px;
      font-weight: 600;
    }

    .area-open {
      margin-top: auto;
      padding-top: 6px;
      color: var(--ov-navy);
      font-size: 13px;
      font-weight: 600;

      &::after {
        content: ' \\2192';
      }
    }
  `,
})
export class LandingPage {
  private readonly context = inject(OneViewContext);
  private readonly monitoringApi = inject(MonitoringApi);
  private readonly qualityApi = inject(QualityApi);
  private readonly agileApi = inject(AgileApi);

  protected readonly landing = LANDING;
  protected readonly areas = AREAS;
  protected readonly level = this.context.level;

  private readonly monitoring = rxResource({ stream: () => this.monitoringApi.overview() });
  private readonly quality = rxResource({
    params: () => this.context.scope(),
    stream: ({ params }) => this.qualityApi.summary(params),
  });
  private readonly agile = rxResource({
    params: () => this.context.scope(),
    stream: ({ params }) => this.agileApi.summary(params),
  });

  protected readonly scopeName = this.context.scopeName;

  protected readonly figures = computed<Record<string, AreaFigures | undefined>>(() => {
    const one = this.level() === 'application';
    const shown = <T extends { departmentId: number | null; productId: number }>(rows: T[]) =>
      rows.filter((row) => this.context.includes(row.departmentId, row.productId));
    return {
      [DEVSECOPS.key]: figuresOf(this.monitoring, (overview) =>
        devSecOpsFigures(shown(overview.products)),
      ),
      [QA.key]: figuresOf(
        this.quality,
        (summary) => qualityFigures(summary, one),
        (summary) => summary.source === 'SAMPLE',
      ),
      [AGILE.key]: figuresOf(
        this.agile,
        (summary) => agileFigures(summary, one),
        (summary) => summary.sample,
      ),
    };
  });
}
