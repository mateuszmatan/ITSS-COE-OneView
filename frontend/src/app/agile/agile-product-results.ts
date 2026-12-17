import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { errorMessage } from '@common/core/errors';
import { counted } from '@common/shared/formatting';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { RadarAxis, RadarChart } from '../shared/radar-chart';
import { AgileApi } from './agile-api';
import {
  MAX_MATURITY,
  NONE,
  dayText,
  percentText,
  respondedText,
  scoreText,
} from './agile-figures';
import { held } from './agile-held';
import { AgileModel, AgileProductDashboard, AssessmentView, MaturityResults } from './agile-models';
import { allowed, resultsReason } from './agile-product-rules';

type Category = MaturityResults['categories'][number];
type Question = Category['questions'][number];

interface LevelEntry {
  level: number;
  label: string;
  description: string | null;
}

interface ShareRow {
  label: string;
  count: number;
  width: number;
  level: number | null;
}

export const LEVEL_LABELS = ['Non-existent', 'Just started', 'Defined', 'Maturing', 'Seasoned'];

export function levelLegend(
  model: AgileModel | null | undefined,
  results: MaturityResults,
): LevelEntry[] {
  if (model?.levels.length) {
    return [...model.levels]
      .sort((a, b) => a.level - b.level)
      .map(({ level, label, description }) => ({ level, label, description }));
  }
  const labels = results.distribution.length
    ? [...results.distribution].sort((a, b) => a.level - b.level)
    : LEVEL_LABELS.map((label, level) => ({ level, label }));
  return labels.map(({ level, label }) => ({ level, label, description: null }));
}

function levelOf(label: string | null, legend: readonly LevelEntry[]): number | null {
  return legend.find((entry) => entry.label === label)?.level ?? null;
}

export function radarAxes(results: MaturityResults): RadarAxis[] {
  return results.categories.map((category) => ({
    label: category.name,
    value: category.average,
    comparison: category.previousAverage,
  }));
}

export function changeText(current: number | null, previous: number | null): string {
  if (typeof current !== 'number' || typeof previous !== 'number') {
    return NONE;
  }
  const change = Math.round((current - previous) * 100) / 100;
  if (change === 0) {
    return 'No change';
  }
  return change > 0 ? `+${change.toFixed(2)}` : `−${Math.abs(change).toFixed(2)}`;
}

function changeTone(current: number | null, previous: number | null): string {
  if (typeof current !== 'number' || typeof previous !== 'number') {
    return '';
  }
  const change = Math.round((current - previous) * 100) / 100;
  return change > 0 ? 'up' : change < 0 ? 'down' : '';
}

export function scoreWidth(average: number | null): number {
  return typeof average === 'number'
    ? Math.round(Math.min(1, Math.max(0, average / MAX_MATURITY)) * 100)
    : 0;
}

export function answerCount(question: Question): number {
  return question.counts.reduce((sum, count) => sum + count, 0);
}

function widthOf(count: number, largest: number): number {
  return largest > 0 ? Math.round((count / largest) * 100) : 0;
}

export function distributionRows(results: MaturityResults): ShareRow[] {
  const rows = [...results.distribution].sort((a, b) => a.level - b.level);
  const largest = Math.max(0, ...rows.map((row) => row.questions));
  return rows.map((row) => ({
    label: row.label,
    count: row.questions,
    width: widthOf(row.questions, largest),
    level: row.level,
  }));
}

export function satisfactionRows(results: MaturityResults): ShareRow[] {
  const counts = results.satisfactionDistribution;
  const largest = Math.max(0, ...counts);
  return counts.map((count, index) => ({
    label: `${index + 1} of 5`,
    count,
    width: widthOf(count, largest),
    level: null,
  }));
}

export function unknownText(results: MaturityResults): string {
  const { answers, total, share } = results.unknown;
  if (total === 0) {
    return 'No answers yet.';
  }
  return `${counted(answers, 'answer')} of ${total} were "I don't know" (${percentText(share)}).`;
}

export function previousText(results: MaturityResults): string | null {
  const previous = results.previous;
  if (!previous) {
    return null;
  }
  const when = previous.completedAt ? `completed on ${dayText(previous.completedAt)}` : 'earlier';
  const label = previous.overallLabel ? ` ${previous.overallLabel}` : '';
  return `Previous assessment, ${when}: ${scoreText(previous.overall)}${label}`;
}

@Component({
  selector: 'ov-agile-product-results',
  imports: [OvLoading, LoadError, RadarChart],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: './agile-product-tabs.scss',
  template: `
    @if (blocked(); as reason) {
      <section class="card results">
        <header class="card-header"><h2>Maturity results</h2></header>
        <p class="locked results-locked">{{ reason }}</p>
      </section>
    } @else if (refused(); as reason) {
      <section class="card results">
        <header class="card-header"><h2>Maturity results</h2></header>
        <p class="locked results-locked">{{ reason }}</p>
      </section>
    } @else if (resource.error(); as failure) {
      <ov-load-error what="The maturity results" [error]="failure" (retry)="resource.reload()" />
    } @else if (results(); as r) {
      @if (resource.isLoading()) {
        <ov-loading />
      }
      <section class="card results overall">
        <header class="card-header">
          <h2>
            Maturity results
            @if (r.preliminary) {
              <span class="chip info preliminary">Preliminary</span>
            }
          </h2>
          <span class="muted responses">{{ responses() }}</span>
        </header>
        @if (r.preliminary) {
          <p class="hint preliminary-note">
            Preliminary: the report is not final until an agile coach uploads it; the figures come
            from the responses collected when the report was requested.
          </p>
        }
        <p class="score">
          <strong class="overall-score">{{ score(r.overall) }}</strong>
          <span class="overall-label">{{ r.overallLabel ?? noValue }}</span>
          <span class="muted">overall maturity of 0 to 4</span>
        </p>
        @if (previous(); as text) {
          <p class="hint previous">{{ text }}</p>
        }
        <ul class="legend levels" aria-label="Maturity levels">
          @for (entry of legend(); track entry.level) {
            <li>
              <i class="swatch" [class]="'level-' + entry.level"></i>
              <strong>{{ entry.level }} {{ entry.label }}</strong>
              @if (entry.description) {
                <span class="detail">{{ entry.description }}</span>
              }
            </li>
          }
        </ul>
      </section>

      <div class="grid by-category">
        <section class="card radar">
          <header class="card-header"><h2>Maturity by category</h2></header>
          <ov-radar-chart
            [axes]="axes()"
            label="Average maturity by category"
            seriesLabel="This assessment"
            comparisonLabel="Previous assessment"
          />
          @if (!r.previous) {
            <p class="hint">There is no earlier assessment to compare with.</p>
          }
        </section>

        <section class="card categories">
          <header class="card-header"><h2>Categories</h2></header>
          <div class="table-scroll">
            <table class="plain" aria-label="Maturity by category">
              <thead>
                <tr>
                  <th scope="col">Category</th>
                  <th scope="col" class="number">Average</th>
                  <th scope="col">Level</th>
                  <th scope="col" class="number">I don't know</th>
                  <th scope="col" class="number">Previous</th>
                  <th scope="col" class="number">Change</th>
                </tr>
              </thead>
              <tbody>
                @for (category of r.categories; track category.categoryId) {
                  <tr class="category">
                    <th scope="row">{{ category.name }}</th>
                    <td class="number">
                      <strong>{{ score(category.average) }}</strong>
                    </td>
                    <td>{{ category.label ?? noValue }}</td>
                    <td class="number">
                      <span [class.chip]="category.uncertain" [class.danger]="category.uncertain">
                        {{ percent(category.unknownShare) }}
                      </span>
                    </td>
                    <td class="number">{{ score(category.previousAverage) }}</td>
                    <td
                      class="number change"
                      [class]="tone(category.average, category.previousAverage)"
                    >
                      {{ change(category.average, category.previousAverage) }}
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <p class="hint">
            Shares of "I don't know" from {{ r.uncertainPercent }}% are marked: the answers of that
            category or question are uncertain.
          </p>
        </section>
      </div>

      <section class="card questions">
        <header class="card-header"><h2>Questions by category</h2></header>
        @for (category of r.categories; track category.categoryId) {
          <div class="question-group">
            <h3>
              {{ category.name }}
              <span class="muted">{{ score(category.average) }} {{ category.label ?? '' }}</span>
            </h3>
            @if (category.questions.length === 0) {
              <p class="empty">This category has no questions with answers.</p>
            } @else {
              <div class="table-scroll">
                <table class="plain" [attr.aria-label]="'Questions of ' + category.name">
                  <thead>
                    <tr>
                      <th scope="col">Question</th>
                      <th scope="col">Current level (0 to 4)</th>
                      <th scope="col">Level</th>
                      <th scope="col" class="number">I don't know</th>
                      <th scope="col" class="number">Answers</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (question of category.questions; track question.questionId) {
                      <tr class="question">
                        <td>
                          {{ question.shortTitle ?? question.title }}
                          @if (question.shortTitle && question.shortTitle !== question.title) {
                            <span class="detail">{{ question.title }}</span>
                          }
                        </td>
                        <td class="nowrap">
                          <span class="bar" aria-hidden="true">
                            <i
                              [class]="levelClass(question.label)"
                              [style.width.%]="width(question.average)"
                            ></i>
                          </span>
                          {{ score(question.average) }}
                        </td>
                        <td>{{ question.label ?? noValue }}</td>
                        <td class="number unknown" [class.high]="question.uncertain">
                          @if (question.uncertain) {
                            <span class="chip danger">{{ percent(question.unknownShare) }}</span>
                          } @else {
                            {{ percent(question.unknownShare) }}
                          }
                        </td>
                        <td class="number">{{ answers(question) }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }
          </div>
        }
      </section>

      <div class="grid">
        <section class="card distribution">
          <header class="card-header"><h2>Questions by maturity level</h2></header>
          <table class="plain" aria-label="Questions by maturity level">
            <tbody>
              @for (row of levels(); track row.label) {
                <tr>
                  <th scope="row">{{ row.level }} {{ row.label }}</th>
                  <td>
                    <span class="bar" aria-hidden="true">
                      <i [class]="'level-' + row.level" [style.width.%]="row.width"></i>
                    </span>
                  </td>
                  <td class="number">{{ questionCount(row.count) }}</td>
                </tr>
              }
            </tbody>
          </table>
          <h3>"I don't know"</h3>
          <p class="unknown-total">{{ unknown() }}</p>
        </section>

        <section class="card satisfaction">
          <header class="card-header"><h2>Satisfaction</h2></header>
          <p class="score">
            <strong class="satisfaction-score">{{ score(r.satisfaction) }}</strong>
            <span class="muted">of 5 on average</span>
          </p>
          <table class="plain" aria-label="Satisfaction answers">
            <tbody>
              @for (row of satisfaction(); track row.label) {
                <tr>
                  <th scope="row">{{ row.label }}</th>
                  <td>
                    <span class="bar" aria-hidden="true"><i [style.width.%]="row.width"></i></span>
                  </td>
                  <td class="number">{{ answerText(row.count) }}</td>
                </tr>
              }
            </tbody>
          </table>
          <h3>Support topics</h3>
          @if (r.supportTopics.length) {
            <table class="plain topics" aria-label="Support topics">
              <tbody>
                @for (topic of r.supportTopics; track topic.name) {
                  <tr>
                    <th scope="row">{{ topic.name }}</th>
                    <td class="number">{{ mentions(topic.count) }}</td>
                    <td class="number">{{ percent(topic.share) }}</td>
                  </tr>
                }
              </tbody>
            </table>
          } @else {
            <p class="empty no-topics">Nobody asked for support on a topic.</p>
          }
        </section>
      </div>

      @if (coach() || r.comments.length || r.supportTexts.length) {
        <section class="card coach">
          <header class="card-header"><h2>Comments and support requests</h2></header>
          <p class="section-help">
            Anonymous texts of the respondents, shown to agile coaches only. Nothing tells who wrote
            them.
          </p>
          <h3>Comments</h3>
          @if (r.comments.length) {
            <ul class="texts comments">
              @for (comment of r.comments; track $index) {
                <li>
                  <span class="detail">{{ comment.category }}</span>
                  {{ comment.text }}
                </li>
              }
            </ul>
          } @else {
            <p class="empty">No comments.</p>
          }
          <h3>Support requests</h3>
          @if (r.supportTexts.length) {
            <ul class="texts support-texts">
              @for (text of r.supportTexts; track $index) {
                <li>{{ text }}</li>
              }
            </ul>
          } @else {
            <p class="empty">No support requests.</p>
          }
        </section>
      } @else {
        <p class="hint coach-only">
          The anonymous comments and support requests are shown to agile coaches only.
        </p>
      }
    } @else {
      <ov-loading />
    }
  `,
  styles: `
    .card-header h2 .chip {
      margin-left: 8px;
      font-size: 11px;
    }

    .score {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 10px;
      align-items: baseline;
      margin: 4px 0 8px;

      strong {
        font-size: 22px;
      }
    }

    .legend.levels {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
      gap: 6px 12px;
      margin: 10px 0 0;
      padding: 0;
      list-style: none;
      font-size: 12px;

      .swatch {
        display: inline-block;
        width: 10px;
        height: 10px;
        margin-right: 6px;
      }
    }

    h3 {
      margin: 14px 0 6px;
      font-size: 13px;
    }

    .question-group h3 .muted {
      margin-left: 6px;
      font-weight: 400;
    }

    .grid.by-category {
      grid-template-columns: minmax(0, 2fr) minmax(0, 3fr);
    }

    .categories table.plain {
      th,
      td {
        padding: 5px 6px;
      }

      th {
        white-space: normal;
      }

      tbody th {
        min-width: 120px;
      }
    }

    @media (max-width: 1100px) {
      .grid.by-category {
        grid-template-columns: minmax(0, 1fr);
      }
    }

    .change.up {
      color: var(--ov-success);
    }

    .change.down {
      color: var(--ov-danger);
    }

    .texts {
      margin: 0;
      padding-left: 18px;
      font-size: 12.5px;

      li {
        margin-bottom: 6px;
      }
    }
  `,
})
export class AgileProductResults {
  readonly dashboard = input.required<AgileProductDashboard>();
  readonly assessment = input<AssessmentView | null>(null);
  readonly model = input<AgileModel | null>(null);

  private readonly api = inject(AgileApi);

  protected readonly noValue = NONE;
  protected readonly score = scoreText;
  protected readonly percent = percentText;
  protected readonly change = changeText;
  protected readonly tone = changeTone;
  protected readonly width = scoreWidth;
  protected readonly answers = answerCount;

  protected readonly shown = computed(() => this.assessment() ?? this.dashboard().current);
  protected readonly blocked = computed(() =>
    resultsReason(this.dashboard(), this.shown(), this.model()),
  );

  protected readonly resource = rxResource({
    params: () => {
      const shown = this.shown();
      return shown && this.blocked() === null
        ? { id: shown.id, dashboard: this.dashboard() }
        : undefined;
    },
    stream: ({ params }) => this.api.results(params.id),
  });
  protected readonly refused = computed(() => {
    const failure = this.resource.error();
    return failure instanceof HttpErrorResponse &&
      (failure.status === 403 || failure.status === 409)
      ? errorMessage(failure)
      : null;
  });
  protected readonly results = held<MaturityResults>(
    () => String(this.shown()?.id ?? ''),
    () => (this.resource.hasValue() ? this.resource.value() : undefined),
  );

  protected readonly legend = computed(() => {
    const results = this.results();
    return results ? levelLegend(this.model(), results) : [];
  });
  protected readonly axes = computed(() => {
    const results = this.results();
    return results ? radarAxes(results) : [];
  });
  protected readonly levels = computed(() => {
    const results = this.results();
    return results ? distributionRows(results) : [];
  });
  protected readonly satisfaction = computed(() => {
    const results = this.results();
    return results ? satisfactionRows(results) : [];
  });
  protected readonly unknown = computed(() => {
    const results = this.results();
    return results ? unknownText(results) : '';
  });
  protected readonly previous = computed(() => {
    const results = this.results();
    return results ? previousText(results) : null;
  });
  protected readonly responses = computed(() => {
    const results = this.results();
    return results ? respondedText(results.responses, results.invited) : '';
  });
  protected readonly coach = computed(() => allowed(this.dashboard(), 'REVIEW_ASSESSMENT'));

  protected levelClass(label: string | null): string {
    const level = levelOf(label, this.legend());
    return level === null ? '' : `level-${level}`;
  }

  protected questionCount(count: number): string {
    return counted(count, 'question');
  }

  protected answerText(count: number): string {
    return counted(count, 'answer');
  }

  protected mentions(count: number): string {
    return counted(count, 'mention');
  }
}
