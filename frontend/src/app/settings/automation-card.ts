import {
  ChangeDetectionStrategy,
  Component,
  ViewEncapsulation,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormGroup, ReactiveFormsModule } from '@angular/forms';
import { Observable, finalize } from 'rxjs';
import { Notifier } from '@common/core/notifier';
import { failureText, saveFailure } from '@common/shared/form-controls';
import { RelativeTimePipe } from '@common/shared/formatting';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { GenericUserAccount } from '../core/models';

/** The settings of an automation as OneView stores them. */
export interface StoredAutomation extends GenericUserAccount {
  version: number;
  updatedAt: string | null;
}

export interface AutomationOptions<S extends StoredAutomation, R> {
  /** The name of the automation as its Admin page shows it, for example "Jenkins automation". */
  name: string;
  /** What OneView does by itself with the automation, for example "create Jenkins jobs". */
  purpose: string;
  form: FormGroup;
  load(): Observable<S>;
  update(request: R): Observable<S>;
  /** What the form shows for the stored settings. */
  shown(stored: S): Record<string, unknown>;
  /** What is saved: the form at the version the page read. */
  request(version: number): R;
  /** Called after a save, for what the new settings make stale. */
  saved?(): void;
}

/**
 * Loads the settings of an automation into its form and saves them. A save that meets a newer
 * version saves nothing and says so. Create it in an injection context.
 */
export class AutomationEditor<S extends StoredAutomation, R> {
  private readonly notifier = inject(Notifier);

  readonly stored;
  readonly saving = signal(false);
  readonly saveError = signal<string | null>(null);

  constructor(readonly options: AutomationOptions<S, R>) {
    this.stored = rxResource({ stream: () => options.load() });
    effect(() => {
      if (this.stored.hasValue()) {
        this.show(this.stored.value());
      }
    });
  }

  /** The stored settings, once they are read. */
  value(): S | null {
    return this.stored.hasValue() ? this.stored.value() : null;
  }

  hasUnsavedChanges(): boolean {
    return this.options.form.dirty;
  }

  save(): void {
    const { form, name, purpose } = this.options;
    const stored = this.value();
    form.markAllAsTouched();
    if (form.invalid || this.saving() || !stored) {
      return;
    }
    this.saving.set(true);
    this.saveError.set(null);
    this.options
      .update(this.options.request(stored.version))
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (saved) => {
          this.stored.set(saved);
          this.options.saved?.();
          this.notifier.success(
            saved.ready
              ? `${name} saved. OneView can now ${purpose} by itself.`
              : `${name} saved. It is not complete yet, so OneView cannot ${purpose} by itself.`,
          );
        },
        error: (error) =>
          this.saveError.set(
            failureText(
              saveFailure(
                form,
                error,
                `Someone else saved the ${name} after you opened this page, so nothing was saved. Reload the page and make your changes again.`,
              ),
            ),
          ),
      });
  }

  discard(): void {
    const stored = this.value();
    if (stored) {
      this.show(stored);
    }
    this.saveError.set(null);
  }

  private show(stored: S): void {
    this.options.form.reset(this.options.shown(stored));
  }
}

/**
 * The card of an automation on its Admin page: its name and state, what is still needed, the form
 * with its fields and, below the form, the check of the connection. Its styles reach the fields the
 * page puts into it, so they are not encapsulated.
 */
@Component({
  selector: 'ov-automation-card',
  imports: [ReactiveFormsModule, OvLoading, LoadError, RelativeTimePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card automation">
      <header class="list-header">
        <div class="list-title">
          <h2>{{ editor().options.name }}</h2>
          @if (editor().value(); as stored) {
            <span class="tag" [class.new]="stored.ready" data-testid="automation-state">{{
              stored.ready ? 'Ready' : 'Not set up'
            }}</span>
            @if (stored.updatedAt; as saved) {
              <span class="summary">Last saved {{ saved | relative }}</span>
            }
          }
        </div>
      </header>
      <p class="section-help"><ng-content select="[automationIntro]" /></p>

      @if (editor().stored.isLoading()) {
        <ov-loading />
      }
      @if (editor().stored.error(); as error) {
        <ov-load-error
          [what]="'The ' + editor().options.name"
          [error]="error"
          (retry)="editor().stored.reload()"
        />
      } @else if (editor().value(); as stored) {
        @if (!stored.ready) {
          <div class="banner info" role="status">
            <div class="banner-text">
              Still needed before OneView can {{ editor().options.purpose }} by itself:
              {{ stored.missing.join(', ') }}.
            </div>
          </div>
        }
        <form [formGroup]="editor().options.form" (ngSubmit)="editor().save()" novalidate>
          <ng-content />
          @if (editor().saveError(); as message) {
            <div class="banner danger" role="alert">{{ message }}</div>
          }
          <div class="form-actions">
            <button
              type="submit"
              class="btn btn-primary"
              [disabled]="editor().saving() || !editor().options.form.dirty"
            >
              Save
            </button>
            <button
              type="button"
              class="btn btn-link"
              [disabled]="editor().saving() || !editor().options.form.dirty"
              (click)="editor().discard()"
            >
              Discard changes
            </button>
          </div>
        </form>

        <h3>Check the connection</h3>
        <ng-content select="[automationCheck]" />
      }
    </section>
  `,
  encapsulation: ViewEncapsulation.None,
  styles: `
    ov-automation-card {
      .automation,
      form {
        display: flex;
        flex-direction: column;
        gap: 10px;
      }

      .automation {
        padding: 16px 20px;
      }

      h3 {
        margin: 8px 0 0;
        font-size: 14px;
      }

      .fields {
        display: grid;
        grid-template-columns: repeat(3, minmax(0, 1fr));
        gap: 10px 14px;
        max-width: 1000px;
      }

      .section-help,
      .banner {
        margin: 0;
      }

      @media (max-width: 900px) {
        .fields {
          grid-template-columns: minmax(0, 1fr);
        }
      }
    }
  `,
})
export class AutomationCard {
  readonly editor = input.required<AutomationEditor<StoredAutomation, unknown>>();
}
