import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { HttpErrorResponse } from '@angular/common/http';
import { FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { EMPTY, Observable, catchError, finalize, ignoreElements, tap, throwError } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { Field, Fields, area, check, count, line, mono } from '@common/shared/fields';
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
  CATEGORY_DESCRIPTION_MAX,
  CATEGORY_NAME_MAX,
  CODE_ERROR,
  CODE_MAX,
  CODE_PATTERN,
} from './agile-admin-texts';
import { AgileApi } from './agile-api';
import { AgileCategory, AgileModel } from './agile-models';

export interface AgileCategoryDialogData {
  category: AgileCategory | null;
  position: number;
  reloaded?: (model: AgileModel) => void;
}

function valuesOf(category: AgileCategory | null, position: number) {
  return {
    code: category?.code ?? '',
    name: category?.name ?? '',
    description: category?.description ?? '',
    position: category?.position ?? position,
    active: category?.active ?? true,
  };
}

@Component({
  selector: 'ov-agile-category-dialog',
  imports: [ReactiveFormsModule, DIALOG, Fields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>{{ title }}</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <div class="modal-body">
        <p class="intro">
          The questions of a category are asked together, on one page of the questionnaire, in the
          order of their position. The results show an average per category.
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
          {{ category ? 'Save' : 'Add category' }}
        </button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(620px, 86vw);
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
export class AgileCategoryDialog {
  private readonly data = inject<AgileCategoryDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<AgileCategory, AgileCategoryDialog>>(DialogRef);
  private readonly api = inject(AgileApi);

  protected readonly category = this.data.category;
  protected readonly title = this.category
    ? `Category ${this.category.code} ${this.category.name}`
    : 'Add a category';
  private readonly version = signal(this.category?.version ?? null);

  protected readonly fields: readonly Field[] = [
    mono('code', 'Code', '', 4, {
      placeholder: 'VD',
      help: 'A short code that names the category in the results, the reports and the action history, for example VD for Value Delivery. No two categories may have the same code.',
    }),
    line('name', 'Name', '', 8, {
      placeholder: 'Value Delivery',
      help: 'The name of the maturity category as the questionnaire, the radar chart and the reports show it.',
    }),
    area('description', 'Description', '', 12, {
      help: 'What the category is about. The questionnaire shows it above the questions of the category.',
    }),
    count('position', 'Position', '', 4, {
      min: 1,
      step: 1,
      hint: 'The questionnaire asks the categories from position 1 on',
      help: 'Where the category comes in the questionnaire and in the results. Categories with a lower position come first.',
    }),
    check('active', 'Active: asked in the questionnaire', '', 12, {
      help: 'Only active categories are asked in the questionnaire and shown in the results. Make a category inactive instead of deleting it when its questions were already answered.',
    }),
  ];

  protected readonly form = new FormGroup({
    code: text('', filled, matching(CODE_PATTERN, CODE_ERROR), max(CODE_MAX)),
    name: text('', filled, max(CATEGORY_NAME_MAX)),
    description: text('', max(CATEGORY_DESCRIPTION_MAX)),
    position: integer(null, 1, INT_MAX, Validators.required),
    active: flag(true),
  });
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  private readonly stale = `Not saved: someone else changed the category ${this.category?.code ?? ''} after you opened it.`;

  constructor() {
    this.form.reset(valuesOf(this.category, this.data.position));
  }

  protected save(): void {
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }
    const value = this.form.getRawValue();
    const request = {
      code: value.code.trim(),
      name: value.name.trim(),
      description: optional(value.description),
      position: value.position ?? this.data.position,
      active: value.active,
      version: this.version(),
    };
    this.saving.set(true);
    this.error.set(null);
    const saving = this.category
      ? this.api.changeCategory(this.category.id, request)
      : this.api.createCategory(request);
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
    const category = this.category;
    if (!category) {
      this.error.set(`Not added: ${errorMessage(refused)}`);
      return EMPTY;
    }
    return this.api.model().pipe(
      tap((model) => {
        this.data.reloaded?.(model);
        const current = model.categories.find((entry) => entry.id === category.id);
        if (!current) {
          this.error.set(
            `${this.stale} The category was deleted, so there is nothing to save. Close the dialog.`,
          );
        } else if (current.version !== this.version()) {
          this.version.set(current.version);
          this.form.reset(valuesOf(current, current.position));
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
