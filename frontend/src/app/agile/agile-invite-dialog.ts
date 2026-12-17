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
import { listed } from '@common/shared/formatting';
import { DIALOG } from '@common/ui/dialog';
import { FORM_FIELD } from '@common/ui/form-field';
import { AgileApi } from './agile-api';
import { AssessmentView, InvitedParticipants } from './agile-models';
import { AgilePeople, parsePeople, peopleRule } from './agile-people';
import { INVITATION_TEXT_MAX } from './agile-product-rules';

export interface AgileInviteDialogData {
  assessment: AssessmentView;
  productName: string;
  message: string;
}

export function nobodyNewText(alreadyInvited: readonly string[]): string {
  if (alreadyInvited.length === 0) {
    return 'Nobody new was invited.';
  }
  return `Nobody new was invited: ${listed(alreadyInvited)} ${alreadyInvited.length === 1 ? 'is' : 'are'} already invited.`;
}

@Component({
  selector: 'ov-agile-invite-dialog',
  imports: [ReactiveFormsModule, DIALOG, FORM_FIELD, AgilePeople],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>Invite participants</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="invite()" novalidate>
      <div class="modal-body">
        <p class="intro">
          The people you add to the assessment of {{ data.productName }} get the same notification
          with a personal link to the questionnaire. People who are invited already are left out.
        </p>
        <ov-agile-people [control]="form.controls.participants" />
        <ov-form-field
          class="full-width"
          help="The text the new people get with their personal link. It starts as the invitation text of this assessment."
        >
          <ov-label>Message</ov-label>
          <textarea ovInput rows="7" formControlName="message"></textarea>
          <ov-hint>At most {{ textMax }} characters</ov-hint>
          <ov-error>{{ errorText(form.controls.message) }}</ov-error>
        </ov-form-field>
        @if (error(); as message) {
          <div class="banner danger" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving()">
          Invite participants
        </button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(620px, 86vw);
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
export class AgileInviteDialog {
  protected readonly data = inject<AgileInviteDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<InvitedParticipants, AgileInviteDialog>>(DialogRef);
  private readonly api = inject(AgileApi);

  protected readonly textMax = INVITATION_TEXT_MAX;
  protected readonly form = new FormGroup({
    participants: text('', peopleRule(true)),
    message: text(this.data.message, max(INVITATION_TEXT_MAX)),
  });
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly errorText = errorText;

  protected invite(): void {
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.error.set(null);
    this.api
      .inviteParticipants(this.data.assessment.id, {
        participants: parsePeople(value.participants).people,
        message: optional(value.message),
      })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (invited) =>
          invited.added === 0
            ? this.error.set(nobodyNewText(invited.alreadyInvited))
            : this.dialogRef.close(invited),
        error: (error) =>
          this.error.set(failureText(saveFailure(this.form, error, errorMessage(error)))),
      });
  }
}
