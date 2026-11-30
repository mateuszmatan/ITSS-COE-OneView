import { ChangeDetectionStrategy, Component, inject, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormGroup, ReactiveFormsModule } from '@angular/forms';
import { catchError, of } from 'rxjs';
import { HasUnsavedChanges } from '@common/core/unsaved-changes';
import { max, optional, text } from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { FORM_FIELD } from '@common/ui/form-field';
import { JenkinsAutomationApi, SettingsApi } from '../core/api';
import {
  DEFAULT_JENKINS_LIBRARY,
  JenkinsAutomation,
  JenkinsAutomationRequest,
} from '../core/models';
import { SELF_SERVICE } from '../core/sections';
import { AutomationCard, AutomationEditor } from './automation-card';
import { ConnectionCheckField } from './connection-check';
import {
  GenericUserFields,
  genericUserControls,
  genericUserRequest,
  genericUserValue,
} from './generic-user-fields';
import { matching } from '../shared/database-rules';

/**
 * Admin, Jenkins automation: the generic user with which OneView creates the Jenkins job of a
 * pipeline, and what every job it creates gets.
 */
@Component({
  selector: 'ov-jenkins-automation-page',
  imports: [
    ReactiveFormsModule,
    FORM_FIELD,
    AutomationCard,
    GenericUserFields,
    ConnectionCheckField,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ov-automation-card [editor]="editor">
      <ng-container automationIntro>
        With a generic user, {{ selfService }} offers to create the Jenkins job of a new pipeline
        (OneView creates the Jenkins job). OneView creates new jobs only: it never changes a job
        that exists. Without a generic user that choice is switched off and people create their jobs
        themselves.
      </ng-container>

      <h3>Generic user and its secret</h3>
      <ov-generic-user-fields
        [controls]="form.controls"
        [oisApiKeySet]="editor.value()?.oisApiKeySet ?? false"
        userHelp="The technical account OneView signs in with to Jenkins. It needs the permissions Job/Create and Job/Read in the folders it creates jobs in."
      />

      <h3>Jobs OneView creates</h3>
      <div class="fields">
        <ov-form-field
          help="How often a job OneView creates looks for changes of the sources, as a Jenkins schedule. A Multibranch Pipeline job scans its branches at the interval of its minutes."
        >
          <ov-label>Looks for changes</ov-label>
          <input ovInput [formControl]="form.controls.pollSchedule" placeholder="H/5 * * * *" />
          <ov-hint>H/5 * * * * is every five minutes</ov-hint>
          <ov-error>{{ errorText(form.controls.pollSchedule) }}</ov-error>
        </ov-form-field>
      </div>

      <h3>DevSecOps library of a Multibranch Pipeline job</h3>
      <p class="section-help">
        Optional. With the Git repository of the library, a Multibranch Pipeline job that OneView
        creates carries the library itself, under the name every Jenkinsfile loads ({{
          library()
        }}). A Pipeline job always uses the library registered in Jenkins under that name.
      </p>
      <div class="fields">
        <ov-form-field help="The Git address of the DevSecOps library.">
          <ov-label>Library repository</ov-label>
          <input ovInput [formControl]="form.controls.libraryRepositoryUrl" />
          <ov-error>{{ errorText(form.controls.libraryRepositoryUrl) }}</ov-error>
        </ov-form-field>
        <ov-form-field help="The branch or tag of the library the jobs load.">
          <ov-label>Library version</ov-label>
          <input ovInput [formControl]="form.controls.libraryVersion" placeholder="main" />
          <ov-error>{{ errorText(form.controls.libraryVersion) }}</ov-error>
        </ov-form-field>
        <ov-form-field
          help="The ID of the credential in Jenkins with which a job checks out the library."
        >
          <ov-label>Jenkins credential for the library</ov-label>
          <input ovInput [formControl]="form.controls.libraryCredentialsId" />
          <ov-error>{{ errorText(form.controls.libraryCredentialsId) }}</ov-error>
        </ov-form-field>
      </div>

      <ng-container automationCheck>
        <p class="section-help">
          Fetches the secret from OIS and signs in to Jenkins with it. It changes nothing. Save your
          changes first: the check uses what is stored.
        </p>
        <ov-connection-check
          label="Jenkins address"
          help="The Jenkins to sign in to."
          placeholder="https://jenkins.bbh.com"
          [suggested]="settings()?.platform?.jenkinsUrl ?? null"
          [ready]="(editor.value()?.ready ?? false) && !form.dirty"
          [run]="check"
        />
      </ng-container>
    </ov-automation-card>
  `,
})
export class JenkinsAutomationPage implements HasUnsavedChanges {
  private readonly api = inject(JenkinsAutomationApi);
  private readonly connection = viewChild(ConnectionCheckField);

  protected readonly selfService = SELF_SERVICE.label;
  protected readonly errorText = errorText;
  protected readonly settings = toSignal(
    inject(SettingsApi)
      .get()
      .pipe(catchError(() => of(null))),
    { initialValue: null },
  );
  protected readonly library = () =>
    this.settings()?.platform.jenkinsLibrary ?? DEFAULT_JENKINS_LIBRARY;

  protected readonly form = new FormGroup({
    ...genericUserControls(),
    pollSchedule: text(
      '',
      matching(/^[A-Za-z0-9 */,@()-]{1,100}$/, 'Give a Jenkins schedule such as H/5 * * * *'),
    ),
    libraryRepositoryUrl: text(
      '',
      max(1000),
      matching(
        /^(https?|ssh):\/\/[^\s$`"\\]+$/,
        'Give the http, https or ssh address of the repository',
      ),
    ),
    libraryVersion: text('', max(200)),
    libraryCredentialsId: text('', max(200)),
  });
  protected readonly editor = new AutomationEditor<JenkinsAutomation, JenkinsAutomationRequest>({
    name: 'Jenkins automation',
    purpose: 'create Jenkins jobs',
    form: this.form,
    load: () => this.api.get(),
    update: (request) => this.api.update(request),
    shown: (stored) => ({
      ...genericUserValue(stored),
      pollSchedule: stored.pollSchedule,
      libraryRepositoryUrl: stored.libraryRepositoryUrl ?? '',
      libraryVersion: stored.libraryVersion,
      libraryCredentialsId: stored.libraryCredentialsId ?? '',
    }),
    request: (version) => {
      const value = this.form.getRawValue();
      return {
        ...genericUserRequest(version, value),
        pollSchedule: value.pollSchedule.trim(),
        libraryRepositoryUrl: optional(value.libraryRepositoryUrl),
        libraryVersion: value.libraryVersion.trim(),
        libraryCredentialsId: optional(value.libraryCredentialsId),
      };
    },
    saved: () => this.connection()?.clear(),
  });
  protected readonly check = (jenkinsUrl: string) => this.api.check(jenkinsUrl);

  hasUnsavedChanges(): boolean {
    return this.editor.hasUnsavedChanges();
  }
}
