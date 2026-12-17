import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { FormGroup, ReactiveFormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import {
  failureText,
  max,
  optional,
  revalidateAll,
  saveFailure,
  text,
} from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { DIALOG } from '@common/ui/dialog';
import { FORM_FIELD } from '@common/ui/form-field';
import { AgileApi } from './agile-api';
import { AssessmentView } from './agile-models';

export interface AgileRequestDialogData {
  productId: number;
  productName: string;
  departmentName?: string | null;
}

export const REQUEST_NOTE_MAX = 2000;

@Component({
  selector: 'ov-agile-request-dialog',
  imports: [ReactiveFormsModule, DIALOG, FORM_FIELD],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>Request assessment</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="request()" novalidate>
      <div class="modal-body">
        <p class="intro">
          You ask for an agile maturity assessment of <strong>{{ data.productName }}</strong
          >{{ ofDepartment }}. The request is recorded with your name and the time. A system owner
          of the product then starts the assessment and invites the team to the questionnaire.
        </p>
        <ov-form-field
          class="full-width"
          help="An optional message for the system owner who starts the assessment, for example why the assessment is asked for now or by when it is needed. It is kept with the request."
        >
          <ov-label>Note</ov-label>
          <textarea
            ovInput
            rows="4"
            formControlName="note"
            placeholder="Please assess the team before the next planning."
          ></textarea>
          <ov-hint>Optional, at most {{ noteMax }} characters</ov-hint>
          <ov-error>{{ errorText(form.controls.note) }}</ov-error>
        </ov-form-field>
        @if (error(); as message) {
          <div class="banner" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving()">
          Request assessment
        </button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(520px, 86vw);
    }

    .intro {
      margin: 0 0 10px;
      color: var(--ov-muted);

      strong {
        color: var(--ov-text);
      }
    }

    .banner {
      margin: 10px 0 0;
    }
  `,
})
export class AgileRequestDialog {
  protected readonly data = inject<AgileRequestDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<AssessmentView, AgileRequestDialog>>(DialogRef);
  private readonly api = inject(AgileApi);

  protected readonly ofDepartment = this.data.departmentName
    ? ` (${this.data.departmentName})`
    : '';
  protected readonly noteMax = REQUEST_NOTE_MAX;
  protected readonly form = new FormGroup({ note: text('', max(REQUEST_NOTE_MAX)) });
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly errorText = errorText;

  protected request(): void {
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    this.api
      .requestAssessment(this.data.productId, optional(this.form.controls.note.value))
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (requested) => this.dialogRef.close(requested),
        error: (error) =>
          this.error.set(failureText(saveFailure(this.form, error, errorMessage(error)))),
      });
  }
}
