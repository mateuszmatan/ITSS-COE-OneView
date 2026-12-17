import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { HttpErrorResponse } from '@angular/common/http';
import { FormGroup, ReactiveFormsModule } from '@angular/forms';
import {
  EMPTY,
  Observable,
  catchError,
  finalize,
  ignoreElements,
  of,
  switchMap,
  tap,
  throwError,
} from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { Field, Fields, check, count, line, mono } from '@common/shared/fields';
import {
  HTTP_URL_ERROR,
  VALUES_NOT_ACCEPTED,
  applyFieldProblems,
  flag,
  integer,
  max,
  optional,
  revalidateAll,
  saveFailure,
  failureText,
  text,
  url,
} from '@common/shared/form-controls';
import { DIALOG } from '@common/ui/dialog';
import { matching } from '../shared/database-rules';
import {
  APOLLO_ID,
  APOLLO_ID_ERROR,
  APOLLO_ID_HELP,
  APOLLO_ID_HINT,
  APOLLO_ID_MAX,
} from './qa-admin-texts';
import { QualityApi } from './qa-api';
import { ProductApolloId, QualityApplication, QualityTargets } from './qa-models';
import { TARGET_FIELDS, targetText } from './quality-texts';

export interface QualityApplicationDialogData {
  application: QualityApplication;
  bbhTargets: QualityTargets;
  reloaded?: (current: QualityApplication) => void;
}

const PROFILE_FIELDS: readonly Field[] = [
  check('enabled', 'Takes part in QM Metrics', '', 12, {
    help: 'An application that takes part has its own dashboard in QM Metrics and is counted in the figures of its business service and of BBH.',
  }),
  check('visible', 'Visible in QM Metrics', '', 12, {
    help: 'A hidden application is in no dashboard and in no figure of QM Metrics, and its own dashboard cannot be opened. Its set-up, its targets and its Apollo ID are kept. Hide an application that must not be shown, for example one that is being retired.',
  }),
  mono('apolloId', 'Apollo ID', '', 6, {
    placeholder: 'APM0012345',
    hint: APOLLO_ID_HINT,
    help: APOLLO_ID_HELP,
  }),
  line('qaLead', 'QA lead', '', 6, {
    placeholder: 'Ann Lee',
    help: 'The person who leads the quality assurance of the application and answers for its targets.',
  }),
  mono('sonarProjectKey', 'SonarQube project key', '', 6, {
    placeholder: 'com.bbh:cert-scanner',
    help: 'The key of the SonarQube project that holds the code quality and coverage of the application.',
  }),
  mono('defectProjectKey', 'Defect project key', '', 6, {
    placeholder: 'CERT',
    help: 'The project of the defect tracker, for example the Jira project, that holds the defects of the application.',
  }),
  line('dashboardUrl', 'Grafana dashboard', '', 12, {
    placeholder: 'https://grafana.bbh.com/d/cert-quality',
    error: HTTP_URL_ERROR,
    hint: 'Only when the application has a dashboard of its own',
    help: 'The address of the Grafana dashboard that holds the quality charts of this application alone. Leave it empty to use the default quality dashboard set on the Grafana panels tab. A chart with a dashboard of its own keeps that one.',
  }),
];

const APOLLO_ID_SAVED = 'The Apollo ID was saved; the rest was not.';

@Component({
  selector: 'ov-quality-application-dialog',
  imports: [ReactiveFormsModule, DIALOG, Fields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>{{ title() }}</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <div class="modal-body">
        <p class="intro">
          {{ application.name }} ({{ application.code }}) of
          {{ application.departmentName ?? 'no business service' }}. Fields left empty are not set.
        </p>
        <div class="form-fields">
          <ov-fields [group]="form" [fields]="profileFields" />
        </div>
        <h3 class="sub-heading">Own quality targets</h3>
        <p class="section-help">
          Leave a target empty to use the BBH target; when BBH changes it, the application follows.
        </p>
        <div class="form-fields">
          <ov-fields [group]="form.controls.targets" [fields]="targetFields" />
        </div>
        @if (error(); as message) {
          <div class="banner" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving()">
          {{ version() === null ? 'Set up' : 'Save' }}
        </button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(720px, 86vw);
    }

    .intro {
      margin: 0 0 8px;
      color: var(--ov-muted);
    }

    .sub-heading {
      margin: 14px 0 2px;
      font-size: 14px;
    }

    .banner {
      margin: 10px 0 0;
    }
  `,
})
export class QualityApplicationDialog {
  private readonly data = inject<QualityApplicationDialogData>(DIALOG_DATA);
  private readonly dialogRef =
    inject<DialogRef<QualityApplication, QualityApplicationDialog>>(DialogRef);
  private readonly api = inject(QualityApi);

  protected readonly application = this.data.application;
  private readonly current = signal(this.application);
  protected readonly version = computed(() => this.current().version);
  protected readonly title = computed(() =>
    this.version() === null
      ? `Set up ${this.application.name} in QM Metrics`
      : `${this.application.name} in QM Metrics`,
  );
  protected readonly profileFields = PROFILE_FIELDS;
  protected readonly targetFields: readonly Field[] = TARGET_FIELDS.map((field) =>
    count(field.key, field.input, '', 4, {
      min: field.min,
      max: field.max,
      step: 1,
      help: `${field.help} Leave it empty to use the BBH target.`,
      hint: `BBH target: ${targetText(field, this.data.bbhTargets[field.key])}`,
    }),
  );

  private readonly values = valuesOf(this.application);
  protected readonly form = new FormGroup({
    enabled: flag(this.values.enabled),
    visible: flag(this.values.visible),
    apolloId: text(this.values.apolloId, matching(APOLLO_ID, APOLLO_ID_ERROR), max(APOLLO_ID_MAX)),
    qaLead: text(this.values.qaLead, max(200)),
    sonarProjectKey: text(this.values.sonarProjectKey, max(400)),
    defectProjectKey: text(this.values.defectProjectKey, max(100)),
    dashboardUrl: url(this.values.dashboardUrl, 1000),
    targets: new FormGroup({
      coveragePercent: integer(this.values.targets.coveragePercent, 0, 100),
      passRatePercent: integer(this.values.targets.passRatePercent, 0, 100),
      maxCriticalDefects: integer(this.values.targets.maxCriticalDefects, 0, TARGET_FIELDS[2].max),
    }),
  });
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  private readonly stale = `Not saved: someone else changed ${this.application.name} after you opened it.`;

  protected save(): void {
    revalidateAll(this.form);
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }
    const apolloId = optional(this.form.controls.apolloId.value);
    const mapped = apolloId !== this.current().apolloId;
    this.saving.set(true);
    this.error.set(null);
    const mapping: Observable<unknown> = mapped ? this.mapApolloId(apolloId) : of(null);
    mapping
      .pipe(
        switchMap(() => this.change(mapped)),
        finalize(() => this.saving.set(false)),
      )
      .subscribe((saved) => this.dialogRef.close(saved));
  }

  private mapApolloId(apolloId: string | null): Observable<ProductApolloId> {
    return this.api.changeApolloId(this.application.productId, apolloId).pipe(
      tap((saved) => {
        this.current.update((application) => ({ ...application, apolloId: saved.apolloId }));
        this.data.reloaded?.(this.current());
      }),
      catchError((error) => {
        this.error.set(this.apolloIdProblem(error));
        return EMPTY;
      }),
    );
  }

  private apolloIdProblem(error: unknown): string {
    if (error instanceof HttpErrorResponse && error.status === 409) {
      applyFieldProblems(this.form, [{ field: 'apolloId', message: errorMessage(error) }]);
      return VALUES_NOT_ACCEPTED;
    }
    const failure = saveFailure(this.form, error, '');
    return failure.message === VALUES_NOT_ACCEPTED
      ? failureText(failure)
      : `The Apollo ID could not be saved, so nothing was saved. ${failureText(failure)}`;
  }

  private change(mapped: boolean): Observable<QualityApplication> {
    const value = this.form.getRawValue();
    return this.api
      .change(this.application.productId, {
        enabled: value.enabled,
        visible: value.visible,
        qaLead: optional(value.qaLead),
        sonarProjectKey: optional(value.sonarProjectKey),
        defectProjectKey: optional(value.defectProjectKey),
        dashboardUrl: optional(value.dashboardUrl),
        targets: value.targets,
        version: this.version(),
      })
      .pipe(
        catchError((error) =>
          error instanceof HttpErrorResponse && error.status === 409
            ? this.reload(mapped)
            : throwError(() => error),
        ),
        catchError((error) => {
          this.error.set(partly(mapped, failureText(saveFailure(this.form, error, this.stale))));
          return EMPTY;
        }),
      );
  }

  private reload(mapped: boolean): Observable<never> {
    return this.api.application(this.application.productId).pipe(
      tap((current) => {
        this.current.set(current);
        this.form.reset(valuesOf(current));
        this.data.reloaded?.(current);
        this.error.set(
          partly(
            mapped,
            `${this.stale} The form now shows their changes: make your change again, then save.`,
          ),
        );
      }),
      catchError((error) => {
        this.error.set(
          partly(mapped, `${this.stale} Their changes could not be loaded: ${errorMessage(error)}`),
        );
        return EMPTY;
      }),
      ignoreElements(),
    );
  }
}

function partly(mapped: boolean, message: string): string {
  return mapped ? `${APOLLO_ID_SAVED} ${message}` : message;
}

function valuesOf(application: QualityApplication) {
  return {
    enabled: application.version === null ? true : application.enabled,
    visible: application.visible,
    apolloId: application.apolloId ?? '',
    qaLead: application.qaLead ?? '',
    sonarProjectKey: application.sonarProjectKey ?? '',
    defectProjectKey: application.defectProjectKey ?? '',
    dashboardUrl: application.dashboardUrl ?? '',
    targets: { ...application.targets },
  };
}
