import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormArray, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { EMPTY, Observable, catchError, finalize, ignoreElements, tap, throwError } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { Field, Fields, area, check, choice, count, line, mono } from '@common/shared/fields';
import {
  INT_MAX,
  failureText,
  filled,
  flag,
  integer,
  max,
  optional,
  revalidateAll,
  saveFailure,
  text,
} from '@common/shared/form-controls';
import { DIALOG } from '@common/ui/dialog';
import { matching } from '../shared/database-rules';
import {
  CODE_ERROR,
  CODE_MAX,
  CODE_PATTERN,
  HELP_MAX,
  LEVEL_TEXT_MAX,
  QUESTION_TITLE_MAX,
  RECOMMENDATION_MAX,
  SHORT_TITLE_MAX,
  levelName,
  nextPosition,
} from './agile-admin-texts';
import { AgileApi } from './agile-api';
import { AgileCategory, AgileModel, AgileQuestion } from './agile-models';

export interface AgileQuestionDialogData {
  question: AgileQuestion | null;
  categoryId: number;
  categories: readonly AgileCategory[];
  levels: AgileModel['levels'];
  reloaded?: (model: AgileModel) => void;
}

export const LEVEL_COUNT = 5;

function questionsIn(categories: readonly AgileCategory[], categoryId: number | null) {
  return categories.find((category) => category.id === categoryId)?.questions ?? [];
}

function valuesOf(
  question: AgileQuestion | null,
  categoryId: number,
  categories: readonly AgileCategory[],
) {
  return {
    categoryId: question?.categoryId ?? categoryId,
    code: question?.code ?? '',
    position: question?.position ?? nextPosition(questionsIn(categories, categoryId)),
    title: question?.title ?? '',
    shortTitle: question?.shortTitle ?? '',
    teamControlled: question?.teamControlled ?? false,
    help: question?.help ?? '',
    levels: Array.from({ length: LEVEL_COUNT }, (_, level) => question?.levels[level] ?? ''),
    recommendation: question?.recommendation ?? '',
    active: question?.active ?? true,
  };
}

@Component({
  selector: 'ov-agile-question-dialog',
  imports: [ReactiveFormsModule, DIALOG, Fields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>{{ title }}</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <div class="modal-body">
        <p class="intro">
          A question has a text for each of the five maturity levels; the person who answers chooses
          the one that fits the team best, or "I don't know". The code stays with the question, so
          its results stay comparable when its wording changes.
        </p>
        <div class="form-fields">
          <ov-fields [group]="form" [fields]="fields" />
        </div>
        @if (error(); as message) {
          <div class="banner" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving()">
          {{ question ? 'Save' : 'Add question' }}
        </button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(760px, 88vw);
    }

    .intro {
      margin: 0 0 8px;
      color: var(--ov-muted);
    }

    .banner {
      margin: 10px 0 0;
    }
  `,
})
export class AgileQuestionDialog {
  private readonly data = inject<AgileQuestionDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<AgileQuestion, AgileQuestionDialog>>(DialogRef);
  private readonly api = inject(AgileApi);

  protected readonly question = this.data.question;
  protected readonly title = this.question
    ? `Question ${this.question.code}`
    : `Add a question to ${this.data.categories.find((category) => category.id === this.data.categoryId)?.name ?? 'the questionnaire'}`;
  private readonly version = signal(this.question?.version ?? null);

  protected readonly fields: readonly Field[] = [
    choice(
      'categoryId',
      'Category',
      this.data.categories.map((category) => ({
        value: category.id,
        label: `${category.code} · ${category.name}`,
      })),
      '',
      6,
      {
        help: 'The maturity category the question belongs to. Its answers count in the average of this category.',
      },
    ),
    mono('code', 'Code', '', 3, {
      placeholder: 'Q10',
      help: 'A short code that names the question in the results and the reports. No two questions may have the same code.',
    }),
    count('position', 'Position', '', 3, {
      min: 1,
      step: 1,
      help: 'Where the question comes within its category. Questions with a lower position are asked first.',
    }),
    area('title', 'Title', '', 12, {
      help: 'The question as the questionnaire asks it. Write it so that business and IT people understand it alike.',
    }),
    line('shortTitle', 'Short title', '', 6, {
      hint: 'Empty: the title is used',
      help: 'A short name of the question for the charts, the reports and the preliminary analysis.',
    }),
    check('teamControlled', "Within the team's control", '', 6, {
      help: "Whether the team can change this practice on its own. The preliminary analysis lists low results of such questions as improvements within the team's reach, and the others as asks to the leadership.",
    }),
    area('help', 'Help', '', 12, {
      help: 'An explanation shown below the question, for example what to think of when answering it.',
    }),
    ...Array.from({ length: LEVEL_COUNT }, (_, level) =>
      area(`levels.${level}`, levelName(level, this.data.levels), '', 12, {
        help: `The answer that describes a team at maturity level ${level}. The questionnaire shows the five texts as the choices of the question.`,
      }),
    ),
    area('recommendation', 'Recommendation', '', 12, {
      help: 'What a team can do when it scores low on this question. The preliminary analysis of an assessment proposes it.',
    }),
    check('active', 'Active: asked in the questionnaire', '', 12, {
      help: 'Only active questions are asked and counted in the results. Make a question inactive instead of deleting it when it was already answered.',
    }),
  ];

  protected readonly form = new FormGroup({
    categoryId: new FormControl<number | null>(null, Validators.required),
    code: text('', filled, matching(CODE_PATTERN, CODE_ERROR), max(CODE_MAX)),
    position: integer(null, 1, INT_MAX, Validators.required),
    title: text('', filled, max(QUESTION_TITLE_MAX)),
    shortTitle: text('', max(SHORT_TITLE_MAX)),
    teamControlled: flag(false),
    help: text('', max(HELP_MAX)),
    levels: new FormArray(
      Array.from({ length: LEVEL_COUNT }, () => text('', filled, max(LEVEL_TEXT_MAX))),
    ),
    recommendation: text('', max(RECOMMENDATION_MAX)),
    active: flag(true),
  });
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  private readonly stale = `Not saved: someone else changed the question ${this.question?.code ?? ''} after you opened it.`;

  constructor() {
    this.form.reset(valuesOf(this.question, this.data.categoryId, this.data.categories));
    const position = this.form.controls.position;
    this.form.controls.categoryId.valueChanges
      .pipe(takeUntilDestroyed(inject(DestroyRef)))
      .subscribe((categoryId) => {
        if (!this.question && position.pristine) {
          position.setValue(nextPosition(questionsIn(this.data.categories, categoryId)));
        }
      });
  }

  protected save(): void {
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }
    const value = this.form.getRawValue();
    const request = {
      categoryId: value.categoryId ?? this.data.categoryId,
      code: value.code.trim(),
      title: value.title.trim(),
      shortTitle: optional(value.shortTitle),
      help: optional(value.help),
      levels: value.levels.map((level) => level.trim()),
      recommendation: optional(value.recommendation),
      teamControlled: value.teamControlled,
      position: value.position ?? 1,
      active: value.active,
      version: this.version(),
    };
    this.saving.set(true);
    this.error.set(null);
    const saving = this.question
      ? this.api.changeQuestion(this.question.id, request)
      : this.api.createQuestion(request);
    saving
      .pipe(
        catchError((error) =>
          error instanceof HttpErrorResponse && error.status === 409
            ? this.conflict(error)
            : throwError(() => error),
        ),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: (saved) => this.dialogRef.close(saved),
        error: (error) => this.error.set(failureText(saveFailure(this.form, error, this.stale))),
      });
  }

  private conflict(refused: HttpErrorResponse): Observable<never> {
    const question = this.question;
    if (!question) {
      this.error.set(`Not added: ${errorMessage(refused)}`);
      return EMPTY;
    }
    return this.api.model().pipe(
      tap((model) => {
        this.data.reloaded?.(model);
        const current = model.categories
          .flatMap((category) => category.questions)
          .find((entry) => entry.id === question.id);
        if (!current) {
          this.error.set(
            `${this.stale} The question was deleted, so there is nothing to save. Close the dialog.`,
          );
        } else if (current.version !== this.version()) {
          this.version.set(current.version);
          this.form.reset(valuesOf(current, current.categoryId, model.categories));
          this.error.set(
            `${this.stale} The form now shows their changes: make your change again, then save.`,
          );
        } else {
          this.error.set(`Not saved: ${errorMessage(refused)}`);
        }
      }),
      catchError((error) => {
        this.error.set(
          `Not saved: ${errorMessage(refused)} The current questionnaire could not be loaded: ${errorMessage(error)}`,
        );
        return EMPTY;
      }),
      ignoreElements(),
    );
  }
}
