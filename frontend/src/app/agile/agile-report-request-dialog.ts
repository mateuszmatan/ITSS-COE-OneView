import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import {
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { finalize } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import {
  failureText,
  filled,
  max,
  optional,
  revalidateAll,
  saveFailure,
  text,
} from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { DIALOG } from '@common/ui/dialog';
import { FORM_FIELD } from '@common/ui/form-field';
import { OvLoading } from '@common/ui/loading';
import { AgileApi } from './agile-api';
import { StaleAction, staleAction } from './agile-confirm-dialog';
import { AgileDocuments } from './agile-downloads';
import { AssessmentView, ReportRequestPreview } from './agile-models';
import { EMAIL_MAX, REPORT_NOTE_MAX, SUBJECT_MAX } from './agile-product-rules';

export interface AgileReportRequestDialogData {
  assessment: AssessmentView;
  productName: string;
  again: boolean;
}

export const DRAFTS_ON_REQUEST =
  'The draft summary and the other attachments are generated when the report is requested: requesting it closes the questionnaire and keeps the results as they are then.';

export function participationText(preview: ReportRequestPreview): string {
  const rate = preview.participationRate === null ? '' : ` (${preview.participationRate}%)`;
  return `${preview.responded} of ${preview.invited} invited people responded${rate}.`;
}

export function reportRequestIntro(data: AgileReportRequestDialogData): string {
  return data.again
    ? `The report request of ${data.productName} goes to the agile coaches once more, with the three files built from the responses.`
    : `The questionnaire of ${data.productName} closes and its results are kept as they are now. The request goes to the agile coaches with three files built from the responses: the processed data (Excel), a draft summary brief (Word) and a draft report (PowerPoint).`;
}

export const COPY_TO_MAX = 2000;

export const copyAddresses: ValidatorFn = (control) => {
  const wrong = String(control.value ?? '')
    .split(/[\s;,]+/)
    .filter((address) => address !== '')
    .filter((address) => Validators.email(new FormControl(address)) !== null);
  return wrong.length ? { rule: `Not an e-mail address: ${wrong.join(', ')}` } : null;
};

@Component({
  selector: 'ov-agile-report-request-dialog',
  imports: [ReactiveFormsModule, DIALOG, FORM_FIELD, OvLoading, AgileDocuments],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>{{ data.again ? 'Send the report request again' : 'Request report' }}</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="send()" novalidate>
      <div class="modal-body">
        <p class="intro">{{ intro }}</p>
        @if (loadError(); as message) {
          <div class="banner danger load-error" role="alert">{{ message }}</div>
        } @else if (!preview()) {
          <ov-loading class="loading" />
        }
        <div class="form-fields">
          <ov-form-field
            class="span-6"
            help="Who prepares the report: the agile coach of the team, otherwise the agile coaches of the Agile COE settings."
          >
            <ov-label>To</ov-label>
            <input ovInput type="email" formControlName="recipient" autocomplete="off" />
            <ov-error>{{ errorText(form.controls.recipient) }}</ov-error>
          </ov-form-field>
          <ov-form-field
            class="span-6"
            help="Who gets a copy of the request, at first the owner of the assessment. Separate several addresses with ; or a comma. Leave it empty for no copy."
          >
            <ov-label>Cc</ov-label>
            <input ovInput type="text" formControlName="copyTo" autocomplete="off" />
            <ov-error>{{ errorText(form.controls.copyTo) }}</ov-error>
          </ov-form-field>
          <ov-form-field class="span-12" help="The subject of the request as the coaches get it.">
            <ov-label>Subject</ov-label>
            <input ovInput formControlName="subject" />
            <ov-error>{{ errorText(form.controls.subject) }}</ov-error>
          </ov-form-field>
          <ov-form-field
            class="span-12"
            help="An optional message for the agile coaches, for example what the team wants to discuss. It is added to the request."
          >
            <ov-label>Note for the agile coaches</ov-label>
            <textarea ovInput rows="3" formControlName="note"></textarea>
            <ov-hint>Optional, at most {{ noteMax }} characters</ov-hint>
            <ov-error>{{ errorText(form.controls.note) }}</ov-error>
          </ov-form-field>
        </div>
        @if (preview(); as shown) {
          <p class="participation">{{ participationText(shown) }}</p>
        }
        <h3 class="part">Attachments</h3>
        <ov-agile-documents
          label="Attachments"
          [assessmentId]="data.assessment.id"
          [names]="preview()?.documents ?? null"
          [blocked]="data.again ? null : draftsOnRequest"
        />
        @if (data.again) {
          <p class="hint">
            Download an attachment to check it before you send the request again. The drafts are
            built from the responses kept when the report was first requested, and an agile coach
            reviews them.
          </p>
        }
        @if (error(); as message) {
          <div class="banner danger send-error" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving() || !preview()">
          {{ data.again ? 'Send the request again' : 'Request report' }}
        </button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(720px, 86vw);
    }

    .intro,
    .hint {
      margin: 0 0 10px;
      color: var(--ov-muted);
    }

    .hint {
      margin-top: 6px;
      font-size: 12px;
    }

    .loading {
      margin-bottom: 8px;
    }

    .part {
      margin: 4px 0 6px;
      font-size: 14px;
    }

    .participation {
      margin: 0 0 10px;
    }

    .banner {
      margin: 10px 0 0;
    }
  `,
})
export class AgileReportRequestDialog {
  protected readonly data = inject<AgileReportRequestDialogData>(DIALOG_DATA);
  private readonly dialogRef =
    inject<DialogRef<AssessmentView | StaleAction, AgileReportRequestDialog>>(DialogRef);
  private readonly api = inject(AgileApi);

  protected readonly intro = reportRequestIntro(this.data);
  protected readonly draftsOnRequest = DRAFTS_ON_REQUEST;
  protected readonly participationText = participationText;
  protected readonly noteMax = REPORT_NOTE_MAX;
  protected readonly form = new FormGroup({
    recipient: text('', filled, Validators.email, max(EMAIL_MAX)),
    copyTo: text('', copyAddresses, max(COPY_TO_MAX)),
    subject: text('', max(SUBJECT_MAX)),
    note: text('', max(REPORT_NOTE_MAX)),
  });
  protected readonly preview = signal<ReportRequestPreview | null>(null);
  protected readonly loadError = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly errorText = errorText;

  constructor() {
    this.api.reportRequestPreview(this.data.assessment.id).subscribe({
      next: (preview) => {
        this.preview.set(preview);
        this.form.patchValue({
          recipient: preview.recipient ?? '',
          copyTo: preview.copyTo ?? '',
          subject: preview.subject,
        });
      },
      error: (error) => this.loadError.set(errorMessage(error)),
    });
  }

  protected send(): void {
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving() || !this.preview()) {
      return;
    }
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.error.set(null);
    this.api
      .requestReport(this.data.assessment.id, {
        recipient: value.recipient.trim(),
        copyTo: optional(value.copyTo),
        subject: optional(value.subject),
        note: optional(value.note),
        version: this.data.assessment.version,
      })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (requested) => this.dialogRef.close(requested),
        error: (error) => {
          const stale = staleAction(error);
          if (stale) {
            this.dialogRef.close(stale);
          } else {
            this.error.set(failureText(saveFailure(this.form, error, errorMessage(error))));
          }
        },
      });
  }
}
