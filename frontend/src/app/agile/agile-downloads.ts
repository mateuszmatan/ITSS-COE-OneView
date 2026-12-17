import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { Observable, catchError, finalize, map, of, switchMap } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { uniqueId } from '@common/ui/form-field';
import { AgileApi } from './agile-api';
import { AgileDownload, DocumentKind } from './agile-models';
import { DOCUMENT_KINDS, Reason, documentLabel } from './agile-product-rules';

export function saveFile(file: AgileDownload): void {
  const url = URL.createObjectURL(file.content);
  const link = document.createElement('a');
  link.href = url;
  link.download = file.fileName;
  link.rel = 'noopener';
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url));
}

export function openFile(file: AgileDownload): boolean {
  const url = URL.createObjectURL(file.content);
  const opened = window.open(url, '_blank');
  if (!opened) {
    URL.revokeObjectURL(url);
    saveFile(file);
    return false;
  }
  opened.opener = null;
  setTimeout(() => URL.revokeObjectURL(url), 60_000);
  return true;
}

function blobText(blob: Blob): Observable<string> {
  return new Observable<string>((subscriber) => {
    const reader = new FileReader();
    reader.onload = () => {
      subscriber.next(String(reader.result ?? ''));
      subscriber.complete();
    };
    reader.onerror = () => subscriber.error(reader.error);
    reader.readAsText(blob);
  });
}

export function downloadFailure(error: unknown): Observable<string> {
  if (error instanceof HttpErrorResponse && error.error instanceof Blob) {
    return blobText(error.error).pipe(
      map((body) =>
        errorMessage(
          new HttpErrorResponse({
            error: body,
            status: error.status,
            statusText: error.statusText,
          }),
        ),
      ),
      catchError(() => of(errorMessage(error))),
    );
  }
  return of(errorMessage(error));
}

export function fetched(
  download: Observable<AgileDownload>,
  use: (file: AgileDownload) => void,
): Observable<string | null> {
  return download.pipe(
    map((file) => {
      use(file);
      return null;
    }),
    catchError((error) => downloadFailure(error)),
  );
}

@Component({
  selector: 'ov-agile-documents',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="documents" role="group" [attr.aria-label]="label()">
      @for (kind of kinds(); track kind) {
        <button
          type="button"
          class="btn btn-outline-primary document"
          [class]="kind.toLowerCase()"
          [disabled]="blocked() !== null || busy() !== null"
          [attr.aria-describedby]="blocked() ? reasonId : null"
          (click)="fetch(kind)"
        >
          {{ nameOf(kind) }}
        </button>
      }
    </div>
    @if (blocked(); as reason) {
      <p class="reason" [id]="reasonId">{{ reason }}</p>
    }
    @if (error(); as message) {
      <div class="banner danger" role="alert">{{ message }}</div>
    }
  `,
  styles: `
    :host {
      display: block;
    }

    .documents {
      display: flex;
      flex-wrap: wrap;
      gap: 6px;
    }

    .document {
      white-space: normal;
      text-align: left;
    }

    .reason {
      margin: 4px 0 0;
      color: var(--ov-muted);
      font-size: 12px;
    }

    .banner {
      margin: 8px 0 0;
    }
  `,
})
export class AgileDocuments {
  readonly assessmentId = input.required<number>();
  readonly kinds = input<readonly DocumentKind[]>(DOCUMENT_KINDS);
  readonly names = input<readonly { kind: DocumentKind; fileName: string }[] | null>(null);
  readonly blocked = input<Reason>(null);
  readonly label = input('Generated drafts');

  private readonly api = inject(AgileApi);

  protected readonly reasonId = uniqueId('ov-agile-documents-reason');
  protected readonly busy = signal<DocumentKind | null>(null);
  protected readonly error = signal<string | null>(null);

  protected nameOf(kind: DocumentKind): string {
    return this.names()?.find((entry) => entry.kind === kind)?.fileName ?? documentLabel(kind);
  }

  protected fetch(kind: DocumentKind): void {
    if (this.blocked() !== null || this.busy() !== null) {
      return;
    }
    this.busy.set(kind);
    this.error.set(null);
    of(kind)
      .pipe(
        switchMap((chosen) => fetched(this.api.document(this.assessmentId(), chosen), saveFile)),
        finalize(() => this.busy.set(null)),
      )
      .subscribe((failure) => this.error.set(failure));
  }
}
