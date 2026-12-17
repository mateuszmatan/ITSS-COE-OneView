import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { HttpErrorResponse } from '@angular/common/http';
import { FormArray, FormGroup, ReactiveFormsModule } from '@angular/forms';
import {
  EMPTY,
  Observable,
  catchError,
  finalize,
  forkJoin,
  ignoreElements,
  tap,
  throwError,
} from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { Field, Fields, area } from '@common/shared/fields';
import {
  failureText,
  max,
  optional,
  revalidateAll,
  saveFailure,
  text,
} from '@common/shared/form-controls';
import { DIALOG } from '@common/ui/dialog';
import { FORM_FIELD } from '@common/ui/form-field';
import { OvLoading, OvSpinner } from '@common/ui/loading';
import { HELP_MAX, LEVEL_TEXT_MAX, QUESTION_TITLE_MAX, levelName } from './agile-admin-texts';
import { AgileApi } from './agile-api';
import { AgileDepartment, AgileModel, AgileQuestion, QuestionVariant } from './agile-models';
import { LEVEL_COUNT } from './agile-question-dialog';

export interface AgileWordingDialogData {
  question: AgileQuestion;
  levels: AgileModel['levels'];
}

export interface WordingChange {
  department: string;
  removed: boolean;
}

export const NO_OWN_TEXT =
  "Nothing to save: enter at least one text of the department's own, or remove its wording.";

function valuesOf(variant: QuestionVariant | null) {
  return {
    title: variant?.title ?? '',
    help: variant?.help ?? '',
    levels: Array.from({ length: LEVEL_COUNT }, (_, level) => variant?.levels[level] ?? ''),
  };
}

@Component({
  selector: 'ov-agile-wording-dialog',
  imports: [ReactiveFormsModule, DIALOG, Fields, FORM_FIELD, OvLoading, OvSpinner],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>Department wording of {{ question.code }}</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <div class="modal-body">
        <p class="intro">
          A department can read this question in words of its own. It stays the same question
          {{ question.code }}, so the answers of every department are counted together and stay
          comparable. An empty field keeps the common text, which is shown in it in grey.
        </p>
        @if (loading()) {
          <ov-loading />
        } @else if (loadError(); as message) {
          <div class="banner danger load-error" role="alert">
            <span class="banner-text">The wordings could not be loaded. {{ message }}</span>
            <button type="button" class="btn btn-outline-primary" (click)="load()">
              Try again
            </button>
          </div>
        } @else {
          <div class="form-fields">
            <ov-form-field
              class="span-8"
              help="The department whose people read this wording. The departments are the business services of the Catalog."
            >
              <ov-label>Department</ov-label>
              <select ovInput (change)="choose($any($event.target).value)">
                <option value="" [selected]="chosenId() === null" [disabled]="chosenId() !== null">
                  Choose a department
                </option>
                @for (department of departments(); track department.departmentId) {
                  <option
                    [value]="department.departmentId"
                    [selected]="department.departmentId === chosenId()"
                  >
                    {{ department.name }}{{ owned(department) ? ' · own wording' : '' }}
                  </option>
                }
              </select>
              <ov-hint>{{ ownedText() }}</ov-hint>
            </ov-form-field>
            @if (chosenId() !== null) {
              <ov-fields [group]="form" [fields]="fields" />
            }
          </div>
          @if (departments().length === 0) {
            <p class="muted none">There are no departments in the Catalog yet.</p>
          }
        }
        @if (error(); as message) {
          <div class="banner" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        @if (variant()) {
          <button
            type="button"
            class="btn btn-outline-danger remove"
            [disabled]="saving()"
            (click)="remove()"
          >
            Remove the wording
          </button>
        }
        <span class="spacer"></span>
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving() || chosenId() === null">
          @if (saving()) {
            <ov-spinner />
          }
          Save the wording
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

    .modal-footer {
      display: flex;
      align-items: center;
    }

    .spacer {
      flex: 1;
    }

    .banner {
      margin: 10px 0 0;
    }

    .none {
      margin: 8px 0 0;
    }
  `,
})
export class AgileWordingDialog {
  private readonly data = inject<AgileWordingDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<WordingChange, AgileWordingDialog>>(DialogRef);
  private readonly api = inject(AgileApi);

  protected readonly question = this.data.question;
  protected readonly departments = signal<AgileDepartment[]>([]);
  protected readonly variants = signal<QuestionVariant[]>([]);
  protected readonly chosenId = signal<number | null>(null);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly variant = computed(
    () => this.variants().find((entry) => entry.departmentId === this.chosenId()) ?? null,
  );
  private readonly chosen = computed(
    () =>
      this.departments().find((department) => department.departmentId === this.chosenId()) ?? null,
  );
  protected readonly ownedText = computed(() => {
    const count = this.variants().length;
    if (count === 0) {
      return 'No department has a wording of its own yet';
    }
    return count === 1
      ? '1 department has a wording of its own'
      : `${count} departments have a wording of their own`;
  });

  protected readonly fields: readonly Field[] = [
    area('title', 'Title', '', 12, {
      placeholder: this.question.title,
      help: 'The question as this department reads it. Leave it empty to ask the common title.',
    }),
    area('help', 'Help', '', 12, {
      placeholder: this.question.help ?? '',
      help: 'The explanation below the question for this department. Leave it empty to show the common help.',
    }),
    ...Array.from({ length: LEVEL_COUNT }, (_, level) =>
      area(`levels.${level}`, levelName(level, this.data.levels), '', 12, {
        placeholder: this.question.levels[level] ?? '',
        help: `The answer of maturity level ${level} in the words of this department. Leave it empty to show the common text.`,
      }),
    ),
  ];

  protected readonly form = new FormGroup({
    title: text('', max(QUESTION_TITLE_MAX)),
    help: text('', max(HELP_MAX)),
    levels: new FormArray(Array.from({ length: LEVEL_COUNT }, () => text('', max(LEVEL_TEXT_MAX)))),
  });

  constructor() {
    this.load();
  }

  protected owned(department: AgileDepartment): boolean {
    return this.variants().some((variant) => variant.departmentId === department.departmentId);
  }

  protected load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    forkJoin([this.api.departments(), this.api.variants(this.question.id)])
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: ([departments, variants]) => {
          this.departments.set(departments);
          this.variants.set(variants);
          const first = variants.find((variant) =>
            departments.some((department) => department.departmentId === variant.departmentId),
          );
          this.show(this.chosenId() ?? first?.departmentId ?? null);
        },
        error: (error) => this.loadError.set(errorMessage(error)),
      });
  }

  protected choose(value: string): void {
    this.show(value ? Number(value) : null);
  }

  protected save(): void {
    const department = this.chosen();
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (!department || this.form.invalid || this.saving()) {
      return;
    }
    const value = this.form.getRawValue();
    const request = {
      title: optional(value.title),
      help: optional(value.help),
      levels: value.levels.map((level) => optional(level)),
      version: this.variant()?.version ?? null,
    };
    if (!request.title && !request.help && request.levels.every((level) => level === null)) {
      this.error.set(NO_OWN_TEXT);
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    this.api
      .changeVariant(this.question.id, department.departmentId, request)
      .pipe(
        catchError((error) =>
          error instanceof HttpErrorResponse && error.status === 409
            ? this.reload(department, error)
            : throwError(() => error),
        ),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: () => this.dialogRef.close({ department: department.name, removed: false }),
        error: (error) =>
          this.error.set(failureText(saveFailure(this.form, error, errorMessage(error)))),
      });
  }

  protected remove(): void {
    const department = this.chosen();
    if (!department || this.saving()) {
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    this.api
      .deleteVariant(this.question.id, department.departmentId)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: () => this.dialogRef.close({ department: department.name, removed: true }),
        error: (error) => this.error.set(`Not removed: ${errorMessage(error)}`),
      });
  }

  private show(departmentId: number | null): void {
    this.chosenId.set(departmentId);
    this.error.set(null);
    this.form.reset(valuesOf(this.variant()));
  }

  private reload(department: AgileDepartment, refused: HttpErrorResponse): Observable<never> {
    const stale = `Not saved: someone else changed the wording of ${this.question.code} for ${department.name} after you opened it.`;
    return this.api.variants(this.question.id).pipe(
      tap((variants) => {
        this.variants.set(variants);
        this.show(department.departmentId);
        this.error.set(
          `${stale} The form now shows their wording: make your change again, then save.`,
        );
      }),
      catchError((error) => {
        this.error.set(
          `Not saved: ${errorMessage(refused)} The current wordings could not be loaded: ${errorMessage(error)}`,
        );
        return EMPTY;
      }),
      ignoreElements(),
    );
  }
}
