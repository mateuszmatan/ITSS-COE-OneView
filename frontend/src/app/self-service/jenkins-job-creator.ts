import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { catchError, concatMap, finalize, from, map, of } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { HTTP_URL, filled, max, optional, text } from '@common/shared/form-controls';
import { errorText } from '@common/shared/form-errors';
import { FORM_FIELD } from '@common/ui/form-field';
import { PipelineSetupApi } from '../core/api';
import { CreatedJenkinsJob, JobKind, PipelineType } from '../core/models';
import { ADMIN, ADMIN_JENKINS } from '../core/sections';
import { sharedJobReason } from '../products/jenkinsfile';
import { Choice, ChoiceTiles } from '../shared/choice-tiles';
import { matching } from '../shared/database-rules';
import { JenkinsJob, JobToCreate, jobPlace, jobsToCreate } from './self-service-model';

type Way = 'ONEVIEW' | 'MANUAL';

/** How far the creation of one job is: its job once created, the reason once it failed. */
interface JobState {
  state: 'CREATING' | 'CREATED' | 'FAILED';
  job?: CreatedJenkinsJob;
  reason?: string;
}

const JOB_KINDS: readonly { value: JobKind; label: string }[] = [
  { value: 'PIPELINE', label: 'Pipeline: builds one branch' },
  { value: 'MULTIBRANCH', label: 'Multibranch Pipeline: builds every branch with a Jenkinsfile' },
];

/**
 * The Jenkins jobs of the pipelines Self-service just saved: OneView creates them as its generic
 * user, or the user asks the Jenkins administrator for them. OneView creates new jobs only and
 * offers it only once an administrator set up the Jenkins automation.
 */
@Component({
  selector: 'ov-jenkins-job-creator',
  imports: [ReactiveFormsModule, RouterLink, FORM_FIELD, ChoiceTiles],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ov-choice-tiles
      label="Who creates the Jenkins jobs"
      [options]="ways()"
      [value]="way()"
      (valueChange)="chosen.set($event)"
    />
    @if (!ready()) {
      <p class="muted" data-testid="jobs-not-automated">
        OneView cannot create Jenkins jobs yet: an administrator sets its generic user under
        <a [routerLink]="jenkinsAutomation.path">{{ admin }}, {{ jenkinsAutomation.label }}</a
        >.
      </p>
    }

    @if (way() === 'ONEVIEW') {
      <p>
        OneView creates one job for each Jenkinsfile above, in the folders of its name, and sets it
        to look for changes of the sources, so every change starts the pipeline. It never changes a
        job that exists. Merge the Jenkinsfile first: a job finds nothing to run without it.
      </p>
      <form class="fields" [formGroup]="form" novalidate>
        <ov-form-field help="The Jenkins the jobs are created in.">
          <ov-label>Jenkins address</ov-label>
          <input
            ovInput
            formControlName="jenkinsUrl"
            placeholder="https://jenkins.bbh.com"
            required
          />
          <ov-error>{{ errorText(form.controls.jenkinsUrl) }}</ov-error>
        </ov-form-field>
        <ov-form-field
          help="A Pipeline job builds one branch of the repository. A Multibranch Pipeline job builds every branch that has a Jenkinsfile."
        >
          <ov-label>Kind of job</ov-label>
          <select ovInput formControlName="kind">
            @for (kind of kinds; track kind.value) {
              <option [ngValue]="kind.value">{{ kind.label }}</option>
            }
          </select>
        </ov-form-field>
        @if (form.controls.kind.value === 'PIPELINE') {
          <ov-form-field help="The branch of the repository a Pipeline job builds.">
            <ov-label>Branch</ov-label>
            <input ovInput formControlName="branch" placeholder="main" />
            <ov-hint>Left empty, the job builds main</ov-hint>
            <ov-error>{{ errorText(form.controls.branch) }}</ov-error>
          </ov-form-field>
        }
        <ov-form-field help="Where the Jenkinsfile is in the repository.">
          <ov-label>Jenkinsfile</ov-label>
          <input ovInput formControlName="scriptPath" placeholder="Jenkinsfile" />
          <ov-hint>Left empty, the Jenkinsfile in the top folder</ov-hint>
          <ov-error>{{ errorText(form.controls.scriptPath) }}</ov-error>
        </ov-form-field>
        <ov-form-field
          help="The ID of the credential in Jenkins with which the jobs check out the repositories."
        >
          <ov-label>Jenkins credential for the repositories</ov-label>
          <input ovInput formControlName="credentialsId" />
          <ov-hint>Left empty, the jobs check out without a credential</ov-hint>
          <ov-error>{{ errorText(form.controls.credentialsId) }}</ov-error>
        </ov-form-field>
      </form>
      <ul class="jobs">
        @for (job of rows(); track job.names) {
          @let state = stateOf(job);
          <li [attr.data-testid]="'job-' + job.names">
            <span>
              <strong>{{ job.names }}</strong>
              @if (job.path) {
                : <code>{{ job.path }}</code>
              }
            </span>
            @if (job.blocker) {
              <span class="muted">{{ job.blocker }}. Create this job in Jenkins yourself.</span>
            } @else {
              @if (state?.job; as created) {
                <span class="created" role="status">
                  <span class="tag new">Created</span>
                  <a [href]="created.jobUrl" target="_blank" rel="noopener">{{ created.jobUrl }}</a>
                  <span class="muted">
                    {{ created.trigger }} It reads {{ created.jenkinsfilePath }}.
                  </span>
                </span>
              } @else if (state?.reason; as reason) {
                <span class="failed" role="alert">{{ reason }}</span>
              } @else {
                <span class="muted" role="status">{{
                  state ? 'Creating…' : 'Not created yet'
                }}</span>
              }
            }
          </li>
        } @empty {
          <li class="muted">
            The pipelines could not be listed here, so there is no job to create.
          </li>
        }
      </ul>
      @if (pending().length) {
        <div>
          <button type="button" class="btn btn-primary" [disabled]="creating()" (click)="create()">
            {{ failed() ? 'Try the remaining jobs again' : 'Create the Jenkins jobs' }}
          </button>
        </div>
      }
    } @else {
      @if (shared()) {
        <p>
          Ask for one Pipeline job for each Jenkinsfile above, not one per service, that reads the
          Jenkinsfile from its repository (Pipeline script from SCM){{ sharedJobReason() }}. Use
          these names:
        </p>
      } @else {
        <p>
          Ask for a Pipeline job per service that reads the Jenkinsfile from the service's
          repository (Pipeline script from SCM), with these names:
        </p>
      }
      <ul class="job-names">
        @for (job of rows(); track job.names) {
          @if (job.path) {
            <li>
              {{ job.names }}: <code>{{ job.path }}</code>
            </li>
          }
        }
      </ul>
    }
  `,
  styleUrl: '../../common/shared/wizard.scss',
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: 10px;
    }

    p {
      margin: 0;
    }

    .jobs,
    .job-names {
      margin: 0;
      padding-left: 16px;
      list-style: square;
    }

    .jobs li {
      padding: 3px 0;

      > span {
        display: block;
      }
    }

    code,
    a {
      overflow-wrap: anywhere;
    }

    .created .tag {
      margin: 0 6px 0 0;
    }

    .failed {
      color: var(--ov-danger);
    }
  `,
})
export class JenkinsJobCreator {
  private readonly api = inject(PipelineSetupApi);
  private readonly destroyRef = inject(DestroyRef);

  readonly jobs = input.required<readonly JenkinsJob[]>();
  /** The type of the pipelines that were saved. */
  readonly pipeline = input.required<PipelineType>();
  /** Whether services share a Jenkins job. */
  readonly shared = input(false);
  /** Whether an administrator set up the Jenkins automation; null while that is not known. */
  readonly ready = input<boolean | null>(null);
  /** The Jenkins of the Library defaults, which the address starts with. */
  readonly jenkinsUrl = input<string | null>(null);
  /** The Bitbucket credential of the service template, which the credential starts with. */
  readonly credentialsId = input<string | null>(null);

  protected readonly admin = ADMIN.label;
  protected readonly jenkinsAutomation = ADMIN_JENKINS;
  protected readonly kinds = JOB_KINDS;
  protected readonly errorText = errorText;

  protected readonly chosen = signal<Way | null>(null);
  protected readonly way = computed<Way>(() =>
    this.ready() ? (this.chosen() ?? 'ONEVIEW') : 'MANUAL',
  );
  protected readonly ways = computed<Choice<Way>[]>(() => [
    {
      value: 'ONEVIEW',
      label: 'OneView creates the Jenkins jobs',
      description:
        'OneView creates the jobs as its generic user and sets them to start on every change of the sources.',
      ...(this.ready() ? {} : { disabled: true, note: 'Not set up in Admin' }),
    },
    {
      value: 'MANUAL',
      label: 'I ask my Jenkins administrator',
      description: 'You get the names of the jobs to ask for.',
    },
  ]);
  protected readonly sharedJobReason = computed(() => sharedJobReason(this.pipeline()));
  protected readonly rows = computed(() => jobsToCreate(this.jobs()));

  protected readonly form = new FormGroup({
    jenkinsUrl: text(
      '',
      filled,
      max(500),
      matching(HTTP_URL, 'Give the http or https address of Jenkins'),
    ),
    kind: new FormControl<JobKind>('PIPELINE', { nonNullable: true }),
    branch: text('', max(500)),
    scriptPath: text('', max(500)),
    credentialsId: text('', max(200)),
  });
  private readonly states = signal<ReadonlyMap<number, JobState>>(new Map());
  protected readonly creating = signal(false);
  /** The jobs OneView can create and has not created. */
  protected readonly pending = computed(() =>
    this.rows().filter((job) => !job.blocker && this.stateOf(job)?.state !== 'CREATED'),
  );
  protected readonly failed = computed(() =>
    this.rows().some((job) => this.stateOf(job)?.state === 'FAILED'),
  );

  constructor() {
    effect(() => this.suggest(this.form.controls.jenkinsUrl, this.jenkinsUrl()));
    effect(() => this.suggest(this.form.controls.credentialsId, this.credentialsId()));
  }

  protected stateOf(job: JobToCreate): JobState | undefined {
    return job.pipelineId === null ? undefined : this.states().get(job.pipelineId);
  }

  /** Creates the jobs that are not created yet, one after another, and keeps the answer for each. */
  protected create(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.creating()) {
      return;
    }
    const value = this.form.getRawValue();
    this.creating.set(true);
    from(this.pending())
      .pipe(
        concatMap((job) => {
          const id = job.pipelineId!;
          this.note(id, { state: 'CREATING' });
          return this.api
            .createJenkinsJob(id, {
              jenkinsUrl: value.jenkinsUrl.trim(),
              ...jobPlace(job.path),
              kind: value.kind,
              repositoryUrl: job.repository,
              branch: value.kind === 'PIPELINE' ? optional(value.branch) : null,
              scriptPath: optional(value.scriptPath),
              credentialsId: optional(value.credentialsId),
            })
            .pipe(
              map((created): JobState => ({ state: 'CREATED', job: created })),
              catchError((error) => of<JobState>({ state: 'FAILED', reason: errorMessage(error) })),
              map((state) => ({ id, state })),
            );
        }),
        finalize(() => this.creating.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(({ id, state }) => this.note(id, state));
  }

  private note(pipelineId: number, state: JobState): void {
    this.states.update((states) => new Map(states).set(pipelineId, state));
  }

  private suggest(control: FormControl<string>, value: string | null): void {
    if (value && !control.dirty && !control.value) {
      control.setValue(value);
    }
  }
}
