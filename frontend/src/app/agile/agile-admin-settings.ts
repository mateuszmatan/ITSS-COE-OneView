import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { Notifier } from '@common/core/notifier';
import { HasUnsavedChanges } from '@common/core/unsaved-changes';
import { formRevision } from '@common/shared/fields';
import {
  HTTP_URL_ERROR,
  failureText,
  filled,
  integer,
  max,
  optional,
  revalidateAll,
  saveFailure,
  text,
  url,
} from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { FORM_FIELD } from '@common/ui/form-field';
import { LoadError } from '@common/ui/load-error';
import { OvLoading, OvSpinner } from '@common/ui/loading';
import {
  EMAIL_MAX,
  INVITATION_TEXT_MAX,
  PORTAL_URL_MAX,
  deliveryModeText,
  testResultText,
} from './agile-admin-texts';
import { AgileApi } from './agile-api';
import { forbidden } from './agile-figures';
import { AgileSettings, DeliveryTestResult } from './agile-models';
import { AgileNoAccess } from './agile-no-access';
import { DELIVERIES, PENDING_CONFIRMATION } from './agile-product-rules';
import { AgileViewAs } from './agile-view-as';
import { AgileViewer } from './agile-viewer';

export const SETTINGS_SAVED =
  'The settings of Agile COE saved. They apply to the assessments started from now on.';
export const SETTINGS_INVALID = 'Nothing was saved: correct the marked values first.';
const SETTINGS_STALE =
  'Not saved: someone else saved the settings of Agile COE after you opened this page.';

function valuesOf(settings: AgileSettings) {
  return {
    participationThreshold: settings.participationThreshold,
    validityMonths: settings.validityMonths,
    reminderAfterDays: settings.reminderAfterDays,
    responseDays: settings.responseDays,
    coachEmail: settings.coachEmail ?? '',
    portalUrl: settings.portalUrl ?? '',
    invitationText: settings.invitationText,
  };
}

export function linkExample(portalUrl: string | null): string {
  const base = portalUrl ? portalUrl.replace(/\/+$/, '') : '';
  return `${base}/agile/questionnaire/<personal key>`;
}

@Component({
  selector: 'ov-agile-admin-settings',
  imports: [
    ReactiveFormsModule,
    FORM_FIELD,
    OvLoading,
    OvSpinner,
    LoadError,
    AgileViewAs,
    AgileNoAccess,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agile-admin-settings.html',
  styleUrl: './agile-admin.scss',
})
export class AgileAdminSettings implements HasUnsavedChanges {
  private readonly api = inject(AgileApi);
  private readonly notifier = inject(Notifier);
  private readonly viewer = inject(AgileViewer);
  private readonly injector = inject(Injector);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly accessResource = rxResource({
    params: () => ({ viewAs: this.viewer.viewAs() }),
    stream: () => this.api.access(),
  });
  private readonly modelResource = rxResource({ stream: () => this.api.model() });
  protected readonly settings = rxResource({
    params: () => ({ viewAs: this.viewer.viewAs() }),
    stream: () => this.api.settings(),
  });

  protected readonly access = computed(() =>
    this.accessResource.hasValue() ? this.accessResource.value() : null,
  );
  protected readonly model = computed(() =>
    this.modelResource.hasValue() ? this.modelResource.value() : null,
  );
  protected readonly denied = computed(() => forbidden(this.settings.error()));
  protected readonly shown = signal<AgileSettings | null>(null);
  protected readonly pending = PENDING_CONFIRMATION;
  protected readonly errorText = errorText;
  protected readonly urlError = HTTP_URL_ERROR;

  protected readonly form = new FormGroup({
    participationThreshold: integer(null, 1, 100, Validators.required),
    validityMonths: integer(null, 1, 60, Validators.required),
    reminderAfterDays: integer(null, 1, 90, Validators.required),
    responseDays: integer(null, 1, 180, Validators.required),
    coachEmail: text('', Validators.email, max(EMAIL_MAX)),
    portalUrl: url('', PORTAL_URL_MAX),
    invitationText: text('', max(INVITATION_TEXT_MAX)),
  });
  protected readonly saving = signal(false);
  protected readonly saveError = signal<string | null>(null);
  protected readonly conflict = signal(false);
  private readonly revision = formRevision(() => this.form);

  protected readonly linkHint = computed(() => {
    this.revision();
    const control = this.form.controls.portalUrl;
    const address = control.valid ? optional(control.value) : null;
    return `Personal links read ${linkExample(address)}`;
  });

  protected readonly testForm = new FormGroup({
    recipient: text('', filled, Validators.email, max(EMAIL_MAX)),
  });
  protected readonly testing = signal(false);
  protected readonly tested = signal<{
    result: DeliveryTestResult;
    recipient: string;
  } | null>(null);
  protected readonly testError = signal<string | null>(null);
  protected readonly testLook = computed(() => {
    const tested = this.tested();
    return tested
      ? {
          ...DELIVERIES[tested.result.delivery],
          text: testResultText(tested.result, tested.recipient),
        }
      : null;
  });
  protected readonly modeText = computed(() => {
    const settings = this.shown();
    return settings ? deliveryModeText(settings.delivery.mode) : '';
  });

  constructor() {
    effect(() => {
      if (this.settings.hasValue()) {
        this.show(this.settings.value());
      }
    });
  }

  hasUnsavedChanges(): boolean {
    return this.form.dirty;
  }

  protected save(): void {
    const settings = this.shown();
    this.saveError.set(null);
    this.conflict.set(false);
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.saving() || !settings) {
      return;
    }
    if (this.form.invalid) {
      this.saveError.set(SETTINGS_INVALID);
      this.reveal('.settings-form .ov-form-field.has-error');
      return;
    }
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.api
      .changeSettings({
        participationThreshold: value.participationThreshold ?? settings.participationThreshold,
        validityMonths: value.validityMonths ?? settings.validityMonths,
        reminderAfterDays: value.reminderAfterDays ?? settings.reminderAfterDays,
        responseDays: value.responseDays ?? settings.responseDays,
        coachEmail: optional(value.coachEmail),
        portalUrl: optional(value.portalUrl),
        invitationText: value.invitationText.trim(),
        version: settings.version,
      })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (saved) => {
          this.settings.set(saved);
          this.show(saved);
          this.notifier.success(SETTINGS_SAVED);
        },
        error: (error) => {
          const failure = saveFailure(this.form, error, SETTINGS_STALE);
          this.conflict.set(failure.conflict);
          this.saveError.set(failureText(failure));
          this.reveal(
            failure.conflict ? '.banner.conflict' : '.settings-form .ov-form-field.has-error',
          );
        },
      });
  }

  protected discard(): void {
    const settings = this.shown();
    if (settings) {
      this.show(settings);
    }
  }

  protected reload(): void {
    this.conflict.set(false);
    this.saveError.set(null);
    this.settings.reload();
  }

  protected test(): void {
    revalidateAll(this.testForm);
    this.testForm.markAllAsTouched();
    if (this.testForm.invalid || this.testing()) {
      return;
    }
    const recipient = this.testForm.controls.recipient.value.trim();
    this.testing.set(true);
    this.tested.set(null);
    this.testError.set(null);
    this.api
      .testDelivery(recipient)
      .pipe(finalize(() => this.testing.set(false)))
      .subscribe({
        next: (result) => this.tested.set({ result, recipient }),
        error: (error) =>
          this.testError.set(
            `The test was not made: ${failureText(saveFailure(this.testForm, error, errorMessage(error)))}`,
          ),
      });
  }

  private show(settings: AgileSettings): void {
    this.form.reset(valuesOf(settings));
    this.saveError.set(null);
    this.shown.set(settings);
  }

  private reveal(selector: string): void {
    afterNextRender(
      () =>
        this.host
          .querySelector(selector)
          ?.scrollIntoView?.({ behavior: 'smooth', block: 'center' }),
      { injector: this.injector },
    );
  }
}
