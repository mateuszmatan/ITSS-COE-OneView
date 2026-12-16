import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { HttpErrorResponse } from '@angular/common/http';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { EMPTY, Observable, catchError, finalize, ignoreElements, tap, throwError } from 'rxjs';
import { PipelinesApi } from '../core/api';
import { errorMessage, fieldProblems } from '@common/core/errors';
import {
  GateStep,
  PIPELINE_TYPES,
  Pipeline,
  PipelineRequest,
  PipelineType,
  gateSteps,
} from '../core/models';
import { pipelineName } from '../pipelines/pipeline-texts';
import { Field, Fields, area, choice, mono } from '@common/shared/fields';
import {
  applyFieldProblems,
  commaItems,
  joinWords,
  max,
  setEnabled,
  text,
} from '@common/shared/form-controls';
import { agentLabels } from '../shared/build-options';
import { DIALOG } from '@common/ui/dialog';
import { OvSpinner } from '@common/ui/loading';

export interface PipelineDialogData {
  pipeline: Pipeline;
}

export const JENKINS_JOB = /^(https?:\/\/\S+|[^\s:?#][^:?#]*)$/;
export const JOB_PATH = /^(?!.*\.\.)[A-Za-z0-9._ /-]+$/;
const JOB_PATH_ERROR = "A job path such as DevSecOps/CERT/backend-api-extended, without '..'";
const STALE =
  'Not saved: someone else changed the settings of this pipeline after you opened them. ' +
  'The form now shows their settings: make your change again, then save.';

function settingsOf(pipeline: Pipeline) {
  return {
    agentLabels: joinWords(pipeline.agentLabels, ', '),
    jenkinsJob: pipeline.jenkinsJob ?? '',
    extendedPipelineJob: pipeline.extendedPipelineJob ?? '',
    securityPipelineJob: pipeline.securityPipelineJob ?? '',
    description: pipeline.description ?? '',
    optionalSteps: pipeline.optionalSteps ?? [],
  };
}

const ofType = (type: PipelineType, steps: readonly GateStep[]): GateStep[] =>
  gateSteps(type)
    .map((step) => step.value)
    .filter((step) => steps.includes(step));

@Component({
  selector: 'ov-pipeline-dialog',
  imports: [ReactiveFormsModule, DIALOG, OvSpinner, Fields],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './pipeline-dialog.html',
  styleUrl: './pipeline-dialog.scss',
})
export class PipelineDialog {
  protected readonly data = inject<PipelineDialogData>(DIALOG_DATA);
  private readonly dialogRef = inject<DialogRef<Pipeline, PipelineDialog>>(DialogRef);
  private readonly api = inject(PipelinesApi);

  protected readonly pipeline = this.data.pipeline;
  protected readonly title = `Settings of the pipeline ${pipelineName(this.pipeline)}`;
  private readonly type = this.pipeline.type;
  private readonly types = PIPELINE_TYPES.filter((type) => type.value === this.type);

  private readonly stored = settingsOf(this.pipeline);
  private version = this.pipeline.version;

  protected readonly form = new FormGroup({
    type: new FormControl<PipelineType>(
      { value: this.type, disabled: true },
      { nonNullable: true },
    ),
    agentLabels: agentLabels(this.stored.agentLabels),
    jenkinsJob: text(this.stored.jenkinsJob, Validators.pattern(JENKINS_JOB), max(1000)),
    extendedPipelineJob: text(
      this.stored.extendedPipelineJob,
      Validators.pattern(JOB_PATH),
      max(500),
    ),
    securityPipelineJob: text(
      this.stored.securityPipelineJob,
      Validators.pattern(JOB_PATH),
      max(500),
    ),
    description: text(this.stored.description, max(1000)),
    optionalSteps: new FormControl<GateStep[]>(ofType(this.type, this.stored.optionalSteps), {
      nonNullable: true,
    }),
  });

  protected readonly saving = signal(false);

  protected readonly error = signal<string | null>(null);

  protected readonly fields: Field[] = this.settingFields();

  private settingFields(): Field[] {
    const job = (
      key: string,
      label: string,
      code: string,
      example: string,
      hint: string,
      help: string,
    ) => mono(key, label, code, 12, { placeholder: example, hint, help, error: JOB_PATH_ERROR });
    return [
      choice('type', 'Pipeline type', this.types, '', 12, {
        hint: this.types[0]?.description ?? '',
        help: 'Sets the library entry point the Jenkinsfile calls, and with it the stages that run. A service has at most one pipeline of each type.',
      }),
      mono('agentLabels', 'Jenkins agents', 'pipeline.agentNames', 12, {
        placeholder: 'linux-agent, linux && docker',
        hint: 'separated by commas; the first is the default',
        help: 'Jenkins agent labels or label expressions the pipeline may run on. A run uses the one chosen in its AGENT_NAME parameter.',
      }),
      {
        ...job(
          'jenkinsJob',
          'Jenkins job',
          '',
          'DevSecOps/CERT/backend-api-full',
          'Where the pipeline runs in Jenkins: the path of its job, which the portal links under the ' +
            'Jenkins URL on the Library defaults page, or the full address of the job',
          'The portal links the pipeline and its runs to this job. When several pipelines write metrics with the same project tag, it also tells their runs apart.',
        ),
        error: 'A job path such as DevSecOps/CERT/backend-api-full, or an http or https URL',
      },
      ...(this.type === 'SECURITY'
        ? [
            job(
              'extendedPipelineJob',
              'Extended pipeline job',
              'jenkins.pipeline.extendedPipeline',
              'CERT/backend-api-extended',
              'Optional. The Extended pipeline this pipeline starts after its scans',
              'Started when a run succeeds or is unstable and its RUN_EXTENDED_PIPELINE parameter is ticked, on the same AGENT_NAME. The Security pipeline does not wait for it.',
            ),
          ]
        : []),
      ...(this.type === 'EXTENDED'
        ? [
            job(
              'securityPipelineJob',
              'Security pipeline job',
              'pipeline.securityPipeline',
              'CERT/backend-api-security',
              'The Security pipeline whose build this pipeline deploys and tests',
              'The Extended pipeline takes the build tags and the release gate result from the last successful build of this job.',
            ),
          ]
        : []),
      choice(
        'optionalSteps',
        'Steps a pipeline of its own design may leave out',
        gateSteps(this.type),
        'pipeline.optionalSteps',
        12,
        {
          multiple: true,
          hint: 'Optional. Only a Jenkinsfile built with devSecOpsStepApi reads it',
          help: 'The release gate of a pipeline built with devSecOpsStepApi refuses the release to Nexus and the deployment to the higher test region while a step of the pipeline type has not run in the build. The steps chosen here may be left out, for example when another job runs the performance tests. To choose several steps, hold Ctrl (Cmd on a Mac) and click. The five pipelines of the library run every step and do not read this setting.',
        },
      ),
      area('description', 'Description', '', 12, {
        placeholder: 'Nightly security scan of the develop branch',
        hint: "Optional. Shown on the pipeline's page.",
        help: 'A note for the people who run or look after the pipeline, such as its purpose or schedule. It is not part of the configuration Jenkins receives.',
      }),
    ];
  }

  constructor() {
    setEnabled(this.form.controls.extendedPipelineJob, this.type === 'SECURITY');
    setEnabled(this.form.controls.securityPipelineJob, this.type === 'EXTENDED');
  }

  protected save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.saving()) {
      return;
    }
    const value = this.form.getRawValue();
    const request: PipelineRequest = {
      type: value.type,
      agentLabels: commaItems(value.agentLabels),
      extendedPipelineJob:
        value.type === 'SECURITY' ? value.extendedPipelineJob.trim() || null : null,
      securityPipelineJob:
        value.type === 'EXTENDED' ? value.securityPipelineJob.trim() || null : null,
      jenkinsJob: value.jenkinsJob.trim() || null,
      description: value.description.trim() || null,
      version: this.version,
      optionalSteps: ofType(value.type, value.optionalSteps),
    };
    this.saving.set(true);
    this.error.set(null);
    this.api
      .update(this.pipeline.id, request)
      .pipe(
        catchError((error) =>
          error instanceof HttpErrorResponse && error.status === 409
            ? this.reload(this.pipeline.id)
            : throwError(() => error),
        ),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: (saved) => this.dialogRef.close(saved),
        error: (error) => {
          const problems = fieldProblems(error);
          const unmatched = applyFieldProblems(this.form, problems);
          this.error.set(
            problems.length
              ? unmatched.map((problem) => problem.message).join('; ') || null
              : errorMessage(error),
          );
        },
      });
  }

  private reload(id: number): Observable<never> {
    return this.api.get(id).pipe(
      tap((current) => {
        this.version = current.version;
        this.form.reset(settingsOf(current));
        this.error.set(STALE);
      }),
      catchError((error) => {
        this.error.set(
          'Not saved: someone else changed the settings of this pipeline after you opened them, ' +
            `and the current settings could not be loaded. ${errorMessage(error)}`,
        );
        return EMPTY;
      }),
      ignoreElements(),
    );
  }
}
