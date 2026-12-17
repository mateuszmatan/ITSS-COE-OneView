import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable, finalize } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { DIALOG } from '@common/ui/dialog';

export const RELOADED = 'The page now shows the current state of the assessment.';

export interface StaleAction {
  stale: string;
}

export function staleAction(error: unknown): StaleAction | null {
  return error instanceof HttpErrorResponse && error.status === 409
    ? { stale: `${errorMessage(error)} ${RELOADED}` }
    : null;
}

export function isStale(value: unknown): value is StaleAction {
  return !!value && typeof value === 'object' && 'stale' in value;
}

export interface AgileConfirmDialogData {
  title: string;
  message: string;
  confirmLabel: string;
  keepLabel: string;
  danger?: boolean;
  reloadsOnConflict?: boolean;
  run: () => Observable<unknown>;
}

@Component({
  selector: 'ov-agile-confirm-dialog',
  imports: [DIALOG],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>{{ data.title }}</h2>
    </div>
    <div class="modal-body">
      <p class="message">{{ data.message }}</p>
      @if (error(); as message) {
        <div class="banner danger" role="alert">{{ message }}</div>
      }
    </div>
    <div class="modal-footer">
      <button type="button" class="btn btn-link" ovDialogClose>{{ data.keepLabel }}</button>
      <button
        type="button"
        class="btn confirm"
        [class.btn-primary]="!data.danger"
        [class.btn-danger]="data.danger"
        [disabled]="running()"
        (click)="confirm()"
      >
        {{ data.confirmLabel }}
      </button>
    </div>
  `,
  styles: `
    .modal-body {
      width: min(520px, 86vw);
    }

    .message {
      margin: 0;
      white-space: pre-line;
    }

    .banner {
      margin: 10px 0 0;
    }
  `,
})
export class AgileConfirmDialog {
  protected readonly data = inject<AgileConfirmDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<true | StaleAction, AgileConfirmDialog>>(DialogRef);

  protected readonly running = signal(false);
  protected readonly error = signal<string | null>(null);

  protected confirm(): void {
    if (this.running()) {
      return;
    }
    this.running.set(true);
    this.error.set(null);
    this.data
      .run()
      .pipe(finalize(() => this.running.set(false)))
      .subscribe({
        next: () => this.dialogRef.close(true),
        error: (error) => {
          const stale = this.data.reloadsOnConflict ? staleAction(error) : null;
          if (stale) {
            this.dialogRef.close(stale);
          } else {
            this.error.set(errorMessage(error));
          }
        },
      });
  }
}
