import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { FormGroup, ReactiveFormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { errorMessage, fieldProblems } from '@common/core/errors';
import {
  failureText,
  max,
  optional,
  revalidateAll,
  saveFailure,
  text,
} from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { counted } from '@common/shared/formatting';
import { DIALOG } from '@common/ui/dialog';
import { FORM_FIELD } from '@common/ui/form-field';
import { AgileApi } from './agile-api';
import { AgileProductDashboard, AssessmentView, ReportView } from './agile-models';
import {
  PENDING_CONFIRMATION,
  REPORT_NOTE_MAX,
  fileProblem,
  sizeText,
} from './agile-product-rules';

export interface AgileUploadDialogData {
  assessment: AssessmentView;
  productName: string;
  settings: AgileProductDashboard['settings'];
}

export const REPORT_FILE_ACCEPT = '.pdf,.pptx,.docx,.xlsx';

export function uploadIntro(data: AgileUploadDialogData): string {
  if (data.assessment.stage === 'COMPLETED' || data.assessment.reports > 0) {
    return `The file is added to the final reports of ${data.productName} as a new version. The earlier versions stay in the history.`;
  }
  const validity = counted(data.settings.validityMonths, 'month');
  const provisional = data.settings.validityConfirmed
    ? ''
    : ` (provisional, ${PENDING_CONFIRMATION})`;
  return `The first final report completes the assessment of ${data.productName}. The assessment is then valid for ${validity}${provisional}.`;
}

@Component({
  selector: 'ov-agile-upload-dialog',
  imports: [ReactiveFormsModule, DIALOG, FORM_FIELD],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>Upload final report</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="upload()" novalidate>
      <div class="modal-body">
        <p class="intro">{{ intro }}</p>
        <ov-form-field
          class="full-width file-field"
          help="The final maturity report as the agile coach delivers it to the team: a PDF, PowerPoint, Word or Excel file of at most 20 MB."
        >
          <ov-label>Final report</ov-label>
          <input
            ovInput
            type="file"
            [accept]="accept"
            [class.is-invalid]="shownProblem() !== null"
            (change)="choose($event)"
          />
          <ov-hint>PDF, PowerPoint (.pptx), Word (.docx) or Excel (.xlsx), at most 20 MB</ov-hint>
        </ov-form-field>
        @if (file(); as chosen) {
          <p class="chosen">{{ chosen.name }}, {{ size() }}</p>
        }
        @if (shownProblem(); as problem) {
          <p class="file-problem" role="alert">{{ problem }}</p>
        }
        <ov-form-field
          class="full-width"
          help="An optional remark kept with the file, for example what changed against an earlier version."
        >
          <ov-label>Note</ov-label>
          <textarea ovInput rows="3" formControlName="note"></textarea>
          <ov-hint>Optional, at most {{ noteMax }} characters</ov-hint>
          <ov-error>{{ errorText(form.controls.note) }}</ov-error>
        </ov-form-field>
        @if (error(); as message) {
          <div class="banner danger" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving()">Upload</button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(560px, 86vw);
    }

    .intro {
      margin: 0 0 10px;
      color: var(--ov-muted);
    }

    .chosen,
    .file-problem {
      margin: -4px 0 10px;
      font-size: 12px;
    }

    .file-problem {
      color: var(--ov-danger);
    }

    .banner {
      margin: 10px 0 0;
    }
  `,
})
export class AgileUploadDialog {
  protected readonly data = inject<AgileUploadDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<ReportView, AgileUploadDialog>>(DialogRef);
  private readonly api = inject(AgileApi);

  protected readonly intro = uploadIntro(this.data);
  protected readonly accept = REPORT_FILE_ACCEPT;
  protected readonly noteMax = REPORT_NOTE_MAX;
  protected readonly form = new FormGroup({ note: text('', max(REPORT_NOTE_MAX)) });
  protected readonly file = signal<File | null>(null);
  private readonly tried = signal(false);
  private readonly refused = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly errorText = errorText;

  protected readonly size = computed(() => sizeText(this.file()?.size ?? 0));
  protected readonly problem = computed(() => fileProblem(this.file()));
  protected readonly shownProblem = computed(() => {
    const problem = this.problem();
    if (problem && (this.tried() || this.file() !== null)) {
      return problem;
    }
    return this.refused();
  });

  protected choose(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.file.set(input.files?.item(0) ?? null);
    this.refused.set(null);
  }

  protected upload(): void {
    this.tried.set(true);
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    const file = this.file();
    if (!file || this.problem() !== null || this.form.invalid || this.saving()) {
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    this.api
      .uploadReport(this.data.assessment.id, file, optional(this.form.controls.note.value))
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (report) => this.dialogRef.close(report),
        error: (error) => {
          const onFile = fieldProblems(error).filter((problem) => problem.field === 'file');
          this.refused.set(onFile.map((problem) => problem.message).join('; ') || null);
          const failure = saveFailure(this.form, error, errorMessage(error));
          this.error.set(
            failureText({
              ...failure,
              unmatched: failure.unmatched.filter((problem) => problem.field !== 'file'),
            }),
          );
        },
      });
  }
}
