import {
  ChangeDetectionStrategy,
  Component,
  ViewEncapsulation,
  computed,
  input,
} from '@angular/core';
import { NONE } from './agile-figures';
import { MetricsCatalogue } from './agile-models';
import { CatalogueMetric, DESCRIPTION_SECTIONS, hasContent } from './metrics-rules';

interface DescriptionSection {
  key: string;
  title: string;
  html: string | null;
  wide: boolean;
}

export function descriptionOf(metric: CatalogueMetric): DescriptionSection[] {
  const sections = DESCRIPTION_SECTIONS.map(({ key, title, wide }) => ({
    key,
    title,
    wide,
    html: hasContent(metric.description[key]) ? metric.description[key] : null,
  }));
  return metric.appendix
    ? [
        ...sections,
        {
          key: 'appendix',
          title: metric.appendix.title,
          wide: true,
          html: hasContent(metric.appendix.html) ? metric.appendix.html : null,
        },
      ]
    : sections;
}

@Component({
  selector: 'ov-agile-metric-description',
  changeDetection: ChangeDetectionStrategy.OnPush,
  encapsulation: ViewEncapsulation.None,
  host: { class: 'ov-agile-metric-description' },
  template: `
    @if (family(); as described) {
      <details class="family">
        <summary>
          <strong>{{ described.name }}</strong
          >&ngsp;<span class="muted">family description</span>
        </summary>
        @for (section of described.sections; track $index) {
          <h4>{{ section.title }}</h4>
          <div class="html" [innerHTML]="section.html"></div>
        }
      </details>
    }
    <div class="sections">
      @for (section of sections(); track section.key) {
        <section class="section" [class.wide]="section.wide" [attr.data-key]="section.key">
          <h4>{{ section.title }}</h4>
          @if (section.html; as html) {
            <div class="html" [innerHTML]="html"></div>
          } @else {
            <p class="nothing">{{ none }}</p>
          }
        </section>
      }
    </div>
    <p class="source">From the {{ catalogue().source }}.</p>
  `,
  styles: `
    .ov-agile-metric-description {
      display: block;
      font-size: 12.5px;

      .family {
        margin-bottom: 12px;
        padding: 8px 12px;
        border: 1px solid var(--ov-border);
        border-left: 3px solid var(--ov-navy);
        background: var(--ov-surface);

        summary {
          cursor: pointer;
        }
      }

      .sections {
        display: grid;
        grid-template-columns: repeat(2, minmax(0, 1fr));
        gap: 10px;
      }

      .section {
        min-width: 0;
        padding: 8px 12px;
        border: 1px solid var(--ov-border);
        overflow-wrap: anywhere;

        &.wide {
          grid-column: 1 / -1;
        }
      }

      h4 {
        margin: 8px 0 4px;
        color: var(--ov-navy);
        font-size: 11.5px;
        font-weight: 600;
        letter-spacing: 0.04em;
        text-transform: uppercase;
      }

      .section h4 {
        margin-top: 0;
      }

      .html {
        p {
          margin: 0 0 6px;
        }

        ul,
        ol {
          margin: 2px 0 8px;
          padding-left: 20px;
        }

        li {
          margin: 2px 0;
        }

        li.nested {
          margin-left: 18px;
          list-style: circle;
        }

        a {
          color: var(--ov-primary);
          text-decoration: underline;
        }

        img.figure {
          display: block;
          max-width: 100%;
          height: auto;
          margin: 6px 0;
          border: 1px solid var(--ov-border);
          background: var(--ov-card);
        }

        .mark {
          display: inline-block;
          padding: 0 6px;
          font-size: 11px;
          font-weight: 600;
          line-height: 18px;

          &.yes {
            background: var(--ov-success-bg);
            color: var(--ov-success);
          }

          &.partly {
            background: var(--ov-warning-bg);
            color: var(--ov-warning);
          }

          &.no {
            background: var(--ov-danger-bg);
            color: var(--ov-danger);
          }
        }
      }

      .nothing {
        margin: 0;
        color: var(--ov-muted);
      }

      .source {
        margin: 10px 0 0;
        color: var(--ov-muted);
        font-size: 11.5px;
      }

      @media (max-width: 760px) {
        .sections {
          grid-template-columns: minmax(0, 1fr);
        }
      }
    }
  `,
})
export class MetricDescription {
  readonly catalogue = input.required<MetricsCatalogue>();
  readonly metric = input.required<CatalogueMetric>();

  protected readonly none = NONE;
  protected readonly sections = computed(() => descriptionOf(this.metric()));
  protected readonly family = computed(() => {
    const key = this.metric().family;
    return key ? (this.catalogue().families.find((family) => family.key === key) ?? null) : null;
  });
}
