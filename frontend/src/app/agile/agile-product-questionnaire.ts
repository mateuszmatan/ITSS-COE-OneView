import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { counted } from '@common/shared/formatting';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { PANEL } from '@common/ui/panel';
import { AgileApi } from './agile-api';
import { dayText } from './agile-figures';
import { held } from './agile-held';
import { AgileProductDashboard, Questionnaire } from './agile-models';
import { AgileViewer } from './agile-viewer';
import { I_DONT_KNOW, questionCount, questionnaireLink, stepsOf } from './questionnaire-rules';

export const WORDING_NOTE =
  'The wording of a question can differ per department, so that every team reads it in its own terms. The questions and their five answers stay the same in every department, so the results stay comparable.';

export function wordingText(dashboard: AgileProductDashboard): string {
  return dashboard.product.departmentName
    ? `Shown in the wording of ${dashboard.product.departmentName}, as the team of ${dashboard.product.name} sees it.`
    : `Shown in the common wording: ${dashboard.product.name} belongs to no department.`;
}

export function openText(dashboard: AgileProductDashboard, preview: Questionnaire): string {
  const current = dashboard.current;
  if (current?.stage === 'IN_PROGRESS') {
    const due = preview.dueOn ?? current.dueOn;
    return due
      ? `The questionnaire is open for responses until ${dayText(due)}.`
      : 'The questionnaire is open for responses.';
  }
  return 'The questionnaire is not open for responses: it opens when an assessment of the product is started and closes when its report is requested.';
}

export function scaleText(preview: Questionnaire): string {
  const levels = preview.levels;
  const range =
    levels.length > 1
      ? `from ${levels[0].label} (${levels[0].level}) to ${levels[levels.length - 1].label} (${levels[levels.length - 1].level})`
      : 'on a five-point scale';
  return `Every question is answered with one of five answers, ${range}, or with "${I_DONT_KNOW}". Before the categories, each person says what their role is, which results they would like to see, how happy they are with the way of working of the team (1 to 5) and where the team could use support. The answers are anonymous.`;
}

export function levelName(preview: Questionnaire, level: number): string {
  const found = preview.levels.find((entry) => entry.level === level);
  return found ? `${level} · ${found.label}` : String(level);
}

@Component({
  selector: 'ov-agile-product-questionnaire',
  imports: [RouterLink, OvLoading, LoadError, PANEL],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: './agile-product-tabs.scss',
  template: `
    @let d = dashboard();
    @if (d.myQuestionnaire; as mine) {
      <section class="card mine" [class.done]="mine.completed">
        @if (mine.completed) {
          <p class="mine-text">
            You completed the questionnaire of this assessment. Your answers were recorded
            anonymously. Thank you.
          </p>
        } @else {
          <p class="mine-text">You are invited to answer the questionnaire of this assessment.</p>
          <a class="btn btn-primary open-mine" [routerLink]="link(mine.token)"
            >Open my questionnaire</a
          >
        }
      </section>
    }
    <section class="card preview">
      <header class="card-header">
        <h2>Questionnaire</h2>
        @if (preview(); as q) {
          <span class="muted size">{{ size() }}</span>
        }
      </header>
      @if (resource.error(); as failure) {
        <ov-load-error what="The questionnaire" [error]="failure" (retry)="resource.reload()" />
      } @else if (preview(); as q) {
        @if (resource.isLoading()) {
          <ov-loading />
        }
        <p class="state">{{ open() }}</p>
        <div class="callout wording" role="note">
          <p>{{ wordingNote }}</p>
          <p class="wording-of">{{ wording() }}</p>
        </div>
        <p class="hint scale">{{ scale() }}</p>
        <div class="accordion categories">
          @for (step of categories(); track step.key) {
            @let category = step.category!;
            <ov-panel>
              <ov-panel-header>
                <span class="panel-title"
                  ><strong class="category-name">{{ category.name }}</strong></span
                >
                <span class="panel-description">{{
                  questionsText(category.questions.length)
                }}</span>
              </ov-panel-header>
              <ng-template ovPanelContent>
                @if (category.description) {
                  <p class="description">{{ category.description }}</p>
                }
                <ol class="question-list" [start]="step.first">
                  @for (question of category.questions; track question.questionId) {
                    <li class="question">
                      <strong class="title">{{ question.title }}</strong>
                      <span class="mono muted code">{{ question.code }}</span>
                      @if (question.help) {
                        <p class="help">{{ question.help }}</p>
                      }
                      <ul class="levels">
                        @for (text of question.levels; track $index) {
                          <li>
                            <span class="level-name">{{ levelName(q, $index) }}</span
                            >&ngsp;<span class="level-text">{{ text }}</span>
                          </li>
                        }
                        <li class="unknown">
                          <span class="level-name">Not counted</span>&ngsp;<span
                            class="level-text"
                            >{{ iDontKnow }}</span
                          >
                        </li>
                      </ul>
                    </li>
                  }
                </ol>
              </ng-template>
            </ov-panel>
          } @empty {
            <p class="empty">The questionnaire has no active question yet.</p>
          }
        </div>
      } @else {
        <ov-loading />
      }
    </section>
  `,
  styles: `
    .mine {
      display: flex;
      flex-wrap: wrap;
      gap: 6px 16px;
      align-items: center;
      justify-content: space-between;
      border-left: 3px solid var(--ov-navy);

      &.done {
        border-left-color: var(--ov-success);
      }
    }

    .mine-text,
    .state {
      margin: 0;
    }

    .state {
      margin-bottom: 8px;
    }

    .wording {
      margin: 0 0 8px;

      p:last-child {
        margin-bottom: 0;
      }
    }

    .scale {
      margin: 0 0 10px;
      max-width: 900px;
    }

    .description {
      margin: 0 0 8px;
      color: var(--ov-muted);
    }

    .question-list {
      display: grid;
      gap: 10px;
      margin: 0;
      padding-left: 22px;
    }

    .title {
      font-weight: 600;
    }

    .code {
      margin-left: 6px;
      font-size: 11.5px;
    }

    .help {
      margin: 2px 0 0;
      color: var(--ov-muted);
      font-size: 12px;
    }

    .levels {
      display: grid;
      gap: 2px;
      margin: 4px 0 0;
      padding: 0;
      list-style: none;
      font-size: 12.5px;

      li {
        display: grid;
        grid-template-columns: minmax(120px, max-content) minmax(0, 1fr);
        gap: 0 10px;
      }
    }

    .level-name {
      color: var(--ov-muted);
      white-space: nowrap;
    }

    @media (max-width: 640px) {
      .levels li {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class AgileProductQuestionnaire {
  readonly dashboard = input.required<AgileProductDashboard>();

  private readonly api = inject(AgileApi);
  private readonly viewer = inject(AgileViewer);

  protected readonly wordingNote = WORDING_NOTE;
  protected readonly iDontKnow = I_DONT_KNOW;
  protected readonly levelName = levelName;
  protected readonly link = questionnaireLink;

  private readonly productId = computed(() => this.dashboard().product.productId);

  protected readonly resource = rxResource({
    params: () => ({ productId: this.productId(), viewAs: this.viewer.viewAs() }),
    stream: ({ params }) => this.api.questionnairePreview(params.productId),
  });
  protected readonly preview = held<Questionnaire>(
    () => `${this.productId()}/${this.viewer.viewAs() ?? ''}`,
    () => (this.resource.hasValue() ? this.resource.value() : undefined),
  );

  protected readonly categories = computed(() => {
    const preview = this.preview();
    return preview ? stepsOf(preview).filter((step) => step.category !== null) : [];
  });
  protected readonly size = computed(() => {
    const preview = this.preview();
    return preview
      ? `${counted(preview.categories.length, 'category', 'categories')} · ${counted(questionCount(preview), 'question')}`
      : '';
  });
  protected readonly open = computed(() => {
    const preview = this.preview();
    return preview ? openText(this.dashboard(), preview) : '';
  });
  protected readonly wording = computed(() => wordingText(this.dashboard()));
  protected readonly scale = computed(() => {
    const preview = this.preview();
    return preview ? scaleText(preview) : '';
  });

  protected questionsText(count: number): string {
    return counted(count, 'question');
  }
}
