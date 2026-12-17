import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { HttpErrorResponse } from '@angular/common/http';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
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
import { Field, Fields, check, choice, line, mono } from '@common/shared/fields';
import {
  VALUES_NOT_ACCEPTED,
  applyFieldProblems,
  failureText,
  flag,
  max,
  optional,
  revalidateAll,
  saveFailure,
  text,
} from '@common/shared/form-controls';
import { DIALOG } from '@common/ui/dialog';
import { APOLLO_ID, APOLLO_ID_ERROR, APOLLO_ID_MAX } from '../qa/qa-admin-texts';
import { matching } from '../shared/database-rules';
import {
  AGILE_APOLLO_ID_HELP,
  AGILE_APOLLO_ID_HINT,
  COACH_EMAIL_MAX,
  COACH_MAX,
  TEAM_NAME_MAX,
} from './agile-admin-texts';
import { AgileApi } from './agile-api';
import { AgileApplication, AgileFramework, AgileModel, ProductApolloId } from './agile-models';
import { FRAMEWORKS } from './assessment-status';

export interface AgileTeamDialogData {
  application: AgileApplication;
  frameworks: AgileModel['frameworks'];
  reloaded?: (current: AgileApplication) => void;
}

const APOLLO_ID_SAVED = 'The Apollo ID was saved; the rest was not.';

@Component({
  selector: 'ov-agile-team-dialog',
  imports: [ReactiveFormsModule, DIALOG, Fields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>{{ title() }}</h2>
    </div>
    <form [formGroup]="form" (ngSubmit)="save()" novalidate>
      <div class="modal-body">
        <p class="intro">
          The team that builds {{ application.name }} ({{ application.code }}) of
          {{ application.departmentName ?? 'no department' }}. Fields left empty are not set.
        </p>
        <div class="form-fields">
          <ov-fields [group]="form" [fields]="fields" />
        </div>
        @if (error(); as message) {
          <div class="banner" role="alert">{{ message }}</div>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary" [disabled]="saving()">
          {{ setUp() ? 'Save' : 'Set up' }}
        </button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(620px, 86vw);
    }

    .intro {
      margin: 0 0 8px;
      color: var(--ov-muted);
    }

    .banner {
      margin: 10px 0 0;
    }
  `,
})
export class AgileTeamDialog {
  private readonly data = inject<AgileTeamDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<AgileApplication, AgileTeamDialog>>(DialogRef);
  private readonly api = inject(AgileApi);

  protected readonly application = this.data.application;
  private readonly current = signal(this.application);
  protected readonly setUp = computed(() => this.current().setUp);
  protected readonly title = computed(() =>
    this.setUp()
      ? `The team of ${this.application.name}`
      : `Set up the team of ${this.application.name}`,
  );
  protected readonly fields: readonly Field[] = [
    check('enabled', 'Takes part in Agile COE', '', 12, {
      help: 'A product that takes part can be assessed and is counted in the dashboards of its department and of BBH. A product that does not take part is in no dashboard, and its own page says so.',
    }),
    line('teamName', 'Team', '', 6, {
      placeholder: 'Cert Squad',
      help: 'The name of the team that builds and runs the product. The questionnaire and the reports of an assessment carry it.',
    }),
    mono('apolloId', 'Apollo ID', '', 6, {
      placeholder: 'APM0012345',
      hint: AGILE_APOLLO_ID_HINT,
      help: AGILE_APOLLO_ID_HELP,
    }),
    choice(
      'framework',
      'Way of working',
      [
        { value: null, label: 'Not set' },
        ...(this.data.frameworks.length ? this.data.frameworks : FRAMEWORKS).map((framework) => ({
          value: framework.key,
          label: framework.label,
        })),
      ],
      '',
      6,
      { help: 'The agile framework the team follows, for example Scrum or Kanban.' },
    ),
    line('coach', 'Agile coach', '', 6, {
      placeholder: 'Joe Coach',
      help: 'The agile coach who supports the team and reviews its assessments.',
    }),
    line('coachEmail', 'Coach e-mail', '', 12, {
      type: 'email',
      placeholder: 'joe.coach@bbh.com',
      hint: 'Leave it empty to use the address of the agile coaches from the settings',
      help: 'The e-mail address of the agile coach of this team. The request for the report of an assessment is addressed to it; without one, the request goes to the address of the agile coaches in the settings of Agile COE.',
    }),
  ];

  private readonly values = valuesOf(this.application);
  protected readonly form = new FormGroup({
    enabled: flag(this.values.enabled),
    teamName: text(this.values.teamName, max(TEAM_NAME_MAX)),
    apolloId: text(this.values.apolloId, matching(APOLLO_ID, APOLLO_ID_ERROR), max(APOLLO_ID_MAX)),
    framework: new FormControl<AgileFramework | null>(this.values.framework),
    coach: text(this.values.coach, max(COACH_MAX)),
    coachEmail: text(this.values.coachEmail, Validators.email, max(COACH_EMAIL_MAX)),
  });
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  private readonly stale = `Not saved: someone else changed the team of ${this.application.name} after you opened it.`;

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

  private change(mapped: boolean): Observable<AgileApplication> {
    const value = this.form.getRawValue();
    return this.api
      .changeApplication(this.application.productId, {
        enabled: value.enabled,
        teamName: optional(value.teamName),
        framework: value.framework,
        coach: optional(value.coach),
        coachEmail: optional(value.coachEmail),
        version: this.current().version,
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

function valuesOf(application: AgileApplication) {
  return {
    enabled: application.setUp ? application.enabled : true,
    teamName: application.teamName ?? '',
    apolloId: application.apolloId ?? '',
    framework: application.framework,
    coach: application.coach ?? '',
    coachEmail: application.coachEmail ?? '',
  };
}
