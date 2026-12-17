import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { HttpErrorResponse } from '@angular/common/http';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { EMPTY, Observable, catchError, finalize, ignoreElements, tap, throwError } from 'rxjs';
import { errorMessage } from '../core/errors';
import { DIALOG } from '../ui/dialog';
import { FORM_FIELD, uniqueId } from '../ui/form-field';
import { failureText, max, optional, revalidateAll, saveFailure, text } from './form-controls';
import { errorText } from './form-errors';

export interface GroupingValue {
  value: string | null;
  version: number | null;
}

export interface GroupingTexts {
  title: string;
  label: string;
  help: string;
  placeholder: string;
  hint: string;
  suggestions: string;
  lead: string;
  stale: string;
  gone: string;
}

export interface GroupingDialogData<T> extends GroupingValue {
  texts: GroupingTexts;
  reach: string;
  field: string;
  max: number;
  suggestions: readonly string[];
  save: (value: string | null, version: number | null) => Observable<T>;
  reload: () => Observable<GroupingValue | null>;
}

@Component({
  selector: 'ov-grouping-dialog',
  imports: [ReactiveFormsModule, DIALOG, FORM_FIELD],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>{{ texts.title }}</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <div class="modal-body">
        <p class="intro">{{ data.reach }}</p>
        <ov-form-field class="full-width" [help]="texts.help">
          <ov-label>{{ texts.label }}</ov-label>
          <input
            ovInput
            [formControl]="control"
            [placeholder]="texts.placeholder"
            autocomplete="off"
            [attr.list]="suggestions.length ? listId : null"
          />
          <ov-hint>{{ texts.hint }}</ov-hint>
          <ov-error>{{ errorText(control) }}</ov-error>
        </ov-form-field>
        @if (suggestions.length) {
          <datalist [id]="listId">
            @for (suggestion of suggestions; track suggestion) {
              <option [value]="suggestion"></option>
            }
          </datalist>
          <div class="suggestions" role="group" [attr.aria-label]="texts.suggestions">
            <span class="muted">{{ texts.lead }}:</span>
            @for (suggestion of suggestions; track suggestion) {
              <button
                type="button"
                class="btn btn-link suggestion"
                [attr.aria-pressed]="control.value.trim() === suggestion"
                (click)="use(suggestion)"
              >
                {{ suggestion }}
              </button>
            }
          </div>
        }
        @if (error(); as message) {
          <div class="banner" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving()">Save</button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(480px, 84vw);
    }

    .intro {
      margin: 0 0 10px;
      color: var(--ov-muted);
    }

    .suggestions {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      gap: 2px 10px;
      margin-top: 8px;
      font-size: 12px;
    }

    .suggestion {
      padding: 0;
      font-size: 12px;

      &[aria-pressed='true'] {
        font-weight: 600;
        text-decoration: none;
      }
    }

    .banner {
      margin: 10px 0 0;
    }
  `,
})
export class GroupingDialog<T> {
  protected readonly data = inject<GroupingDialogData<T>>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<T, GroupingDialog<T>>>(DialogRef);

  protected readonly texts = this.data.texts;
  protected readonly suggestions = this.data.suggestions;
  protected readonly listId = uniqueId('ov-grouping');
  private readonly version = signal(this.data.version);

  protected readonly control = text(this.data.value, max(this.data.max));
  protected readonly form = new FormGroup<Record<string, FormControl<string>>>({
    [this.data.field]: this.control,
  });
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly errorText = errorText;

  protected use(suggestion: string): void {
    this.control.setValue(suggestion);
    this.control.markAsDirty();
  }

  protected save(): void {
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    this.data
      .save(optional(this.control.value), this.version())
      .pipe(
        catchError((error) =>
          error instanceof HttpErrorResponse && error.status === 409
            ? this.reload()
            : throwError(() => error),
        ),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: (saved) => this.dialogRef.close(saved),
        error: (error) =>
          this.error.set(failureText(saveFailure(this.form, error, this.texts.stale))),
      });
  }

  private reload(): Observable<never> {
    return this.data.reload().pipe(
      tap((current) => {
        if (!current) {
          this.error.set(`${this.texts.stale} ${this.texts.gone}`);
          return;
        }
        this.version.set(current.version);
        this.control.reset(current.value ?? '');
        this.error.set(
          `${this.texts.stale} The form now shows their value: make your change again, then save.`,
        );
      }),
      catchError((error) => {
        this.error.set(
          `${this.texts.stale} Their value could not be loaded: ${errorMessage(error)}`,
        );
        return EMPTY;
      }),
      ignoreElements(),
    );
  }
}
