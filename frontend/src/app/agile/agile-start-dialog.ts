import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { FormGroup, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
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
import { dayText } from './agile-figures';
import { AgileProductDashboard, AssessmentView } from './agile-models';
import { AgilePeople, parsePeople, peopleRule } from './agile-people';
import { EMAIL_MAX, INVITATION_TEXT_MAX, dueDate } from './agile-product-rules';

export interface AgileStartDialogData {
  productId: number;
  productName: string;
  requested: AssessmentView | null;
  settings: AgileProductDashboard['settings'];
  ownerEmail: string | null;
  today?: Date;
}

function notBefore(day: string): ValidatorFn {
  return (control) =>
    control.value && String(control.value) < day ? { rule: 'Choose today or a later day' } : null;
}

export function startIntro(data: AgileStartDialogData): string {
  const opening = data.requested
    ? `You start the assessment of ${data.productName} that ${data.requested.requestedBy} requested on ${dayText(data.requested.requestedAt)}.`
    : `You start a new assessment of ${data.productName}.`;
  return `${opening} Its questionnaire opens for responses, and everybody you invite gets a notification with a personal link. The answers stay anonymous. You can also invite people later.`;
}

@Component({
  selector: 'ov-agile-start-dialog',
  imports: [ReactiveFormsModule, DIALOG, FORM_FIELD, AgilePeople],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>Start assessment</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="start()" novalidate>
      <div class="modal-body">
        <p class="intro">{{ intro }}</p>
        <div class="form-fields">
          <ov-form-field
            class="span-6"
            help="The day by which the invited people should answer. Reminders name it, and an assessment that waits for responses after this day is shown as overdue."
          >
            <ov-label>Response deadline</ov-label>
            <input ovInput type="date" formControlName="dueOn" [min]="today" />
            <ov-hint>{{ responseDays }} days from today unless you choose another day</ov-hint>
            <ov-error>{{ errorText(form.controls.dueOn) }}</ov-error>
          </ov-form-field>
          <ov-form-field
            class="span-6"
            help="The person who looks after this assessment. OneView tells this person when enough people have responded and copies the person on the report request. Empty means you."
          >
            <ov-label>Assessment owner e-mail</ov-label>
            <input
              ovInput
              type="email"
              formControlName="ownerEmail"
              placeholder="name@bbh.com"
              autocomplete="email"
            />
            <ov-hint>Receives the "threshold reached" notification</ov-hint>
            <ov-error>{{ errorText(form.controls.ownerEmail) }}</ov-error>
          </ov-form-field>
          <ov-agile-people class="span-12" [control]="form.controls.participants" />
          <ov-form-field
            class="span-12"
            help="The text of the invitation. Every invited person gets it with a personal link to the questionnaire. It starts as the text of the Agile COE settings."
          >
            <ov-label>Invitation text</ov-label>
            <textarea ovInput rows="7" formControlName="invitationText"></textarea>
            <ov-hint>At most {{ textMax }} characters</ov-hint>
            <ov-error>{{ errorText(form.controls.invitationText) }}</ov-error>
          </ov-form-field>
        </div>
        @if (error(); as message) {
          <div class="banner danger" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving()">
          Start assessment
        </button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(680px, 86vw);
    }

    .intro {
      margin: 0 0 10px;
      color: var(--ov-muted);
    }

    .banner {
      margin: 10px 0 0;
    }
  `,
})
export class AgileStartDialog {
  protected readonly data = inject<AgileStartDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<AssessmentView, AgileStartDialog>>(DialogRef);
  private readonly api = inject(AgileApi);

  private readonly now = this.data.today ?? new Date();
  protected readonly today = dueDate(this.now, 0);
  protected readonly responseDays = this.data.settings.responseDays;
  protected readonly textMax = INVITATION_TEXT_MAX;
  protected readonly intro = startIntro(this.data);
  protected readonly form = new FormGroup({
    dueOn: text(dueDate(this.now, this.data.settings.responseDays), notBefore(this.today)),
    ownerEmail: text(this.data.ownerEmail ?? '', Validators.email, max(EMAIL_MAX)),
    invitationText: text(this.data.settings.invitationText, max(INVITATION_TEXT_MAX)),
    participants: text('', peopleRule(false)),
  });
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly errorText = errorText;

  protected start(): void {
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.error.set(null);
    this.api
      .startAssessment(this.data.productId, {
        dueOn: optional(value.dueOn),
        ownerEmail: optional(value.ownerEmail),
        invitationText: optional(value.invitationText),
        participants: parsePeople(value.participants).people,
      })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (started) => this.dialogRef.close(started),
        error: (error) =>
          this.error.set(failureText(saveFailure(this.form, error, errorMessage(error)))),
      });
  }
}
