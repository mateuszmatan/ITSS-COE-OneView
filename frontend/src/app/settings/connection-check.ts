import { ChangeDetectionStrategy, Component, effect, input, signal } from '@angular/core';
import { ReactiveFormsModule } from '@angular/forms';
import { Observable, catchError, finalize, of } from 'rxjs';
import { HTTP_URL, text } from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { FORM_FIELD } from '@common/ui/form-field';
import { OvLoading } from '@common/ui/loading';
import { ConnectionCheck } from '../core/models';
import { matching } from '../shared/database-rules';

/**
 * Tries a stored generic user against an address and shows the answer of OneView. The check
 * changes nothing anywhere; it uses what is stored, so it waits for unsaved changes to be saved.
 */
@Component({
  selector: 'ov-connection-check',
  imports: [ReactiveFormsModule, FORM_FIELD, OvLoading],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="check">
      <ov-form-field [help]="help()">
        <ov-label>{{ label() }}</ov-label>
        <input ovInput [formControl]="address" [placeholder]="placeholder()" />
        <ov-error>{{ errorText(address) }}</ov-error>
      </ov-form-field>
      <button
        type="button"
        class="btn btn-outline-primary"
        [disabled]="checking() || !ready()"
        (click)="check()"
      >
        Check the connection
      </button>
    </div>
    @if (checking()) {
      <ov-loading />
    }
    @if (checked(); as result) {
      <div
        class="banner"
        [class.success]="result.ok"
        [class.danger]="!result.ok"
        role="status"
        data-testid="check-result"
      >
        {{ result.message }}
      </div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 10px;
    }

    .check {
      display: flex;
      align-items: flex-end;
      gap: 12px;
      max-width: 700px;

      ov-form-field {
        flex: 1;
      }
    }

    .banner {
      margin: 0;
    }
  `,
})
export class ConnectionCheckField {
  /** What the address is the address of, as the label of its field, for example "Jenkins address". */
  readonly label = input.required<string>();
  readonly help = input.required<string>();
  readonly placeholder = input('');
  /** The address the field starts with, until the user types one. */
  readonly suggested = input<string | null>(null);
  /** Whether a generic user is stored and no change of it waits to be saved. */
  readonly ready = input.required<boolean>();
  /** Runs the check against the address. */
  readonly run = input.required<(address: string) => Observable<ConnectionCheck>>();

  protected readonly errorText = errorText;
  protected readonly address = text(
    '',
    matching(HTTP_URL, 'Give an address that starts with http:// or https://'),
  );
  protected readonly checking = signal(false);
  protected readonly checked = signal<ConnectionCheck | null>(null);

  constructor() {
    effect(() => {
      const suggested = this.suggested();
      if (suggested && !this.address.dirty && !this.address.value) {
        this.address.setValue(suggested);
      }
    });
  }

  /** Forgets the last answer, which a change of the stored settings makes stale. */
  clear(): void {
    this.checked.set(null);
  }

  protected check(): void {
    this.address.markAsTouched();
    const address = this.address.value.trim();
    if (!address) {
      this.checked.set({ ok: false, message: 'Enter an address first.' });
      return;
    }
    if (this.address.invalid || this.checking()) {
      return;
    }
    this.checking.set(true);
    this.checked.set(null);
    this.run()(address)
      .pipe(
        catchError(() =>
          of({ ok: false, message: 'OneView could not run the check. Try again in a moment.' }),
        ),
        finalize(() => this.checking.set(false)),
      )
      .subscribe((result) => this.checked.set(result));
  }
}
