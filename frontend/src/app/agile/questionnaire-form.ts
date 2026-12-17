import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  effect,
  inject,
  input,
  linkedSignal,
  output,
  signal,
} from '@angular/core';
import { finalize } from 'rxjs';
import { errorMessage, fieldProblems } from '@common/core/errors';
import { uniqueId } from '@common/ui/form-field';
import { OvSpinner } from '@common/ui/loading';
import { ProgressBar } from '../shared/progress-bar';
import { AgileApi } from './agile-api';
import { dayText } from './agile-figures';
import { Agreement, AgreementKey, Questionnaire } from './agile-models';
import {
  AGREEMENT_CHOICES,
  CONTACT,
  CONTACT_MAX,
  I_DONT_KNOW,
  ORGANIZATION,
  ORGANIZATION_MAX,
  QuestionnaireDraft,
  QuestionnaireStep,
  ROLES,
  SATISFACTION,
  SATISFACTION_CHOICES,
  SUPPORT_NEEDS,
  TEXT_MAX,
  TextField,
  agreementField,
  answerField,
  answeredIn,
  answersText,
  blockingStep,
  commentField,
  estimatedMinutes,
  fieldLabel,
  forgetDraft,
  keepDraft,
  missingError,
  missingIn,
  missingText,
  problemField,
  problemsText,
  progressOf,
  progressText,
  questionCount,
  readDraft,
  responseOf,
  stepComplete,
  stepOfField,
  stepStatus,
  stepsOf,
} from './questionnaire-rules';

interface SubmitFailure {
  text: string;
  reload: boolean;
}

interface StepEntry {
  step: QuestionnaireStep;
  index: number;
  status: string;
  complete: boolean;
  blocked: boolean;
}

interface CategorySummary {
  key: string;
  name: string;
  answered: number;
  questions: number;
  unknown: number;
}

const STEP_HEADINGS: Record<string, string> = {
  intro: 'Your voice matters. Help us improve our agile practices',
  about: 'About you',
  submit: 'Ready to submit',
};

export function summaryOf(
  steps: readonly QuestionnaireStep[],
  draft: QuestionnaireDraft,
): CategorySummary[] {
  return steps
    .filter((step) => step.category !== null)
    .map((step) => ({
      key: step.key,
      name: step.label,
      answered: answeredIn(step, draft),
      questions: step.required.length,
      unknown: step.category!.questions.filter(
        (question) => draft.answers[String(question.questionId)] === null,
      ).length,
    }));
}

export function summaryText(summary: CategorySummary): string {
  const unknown = summary.unknown ? `, ${summary.unknown} with "${I_DONT_KNOW}"` : '';
  return `${summary.answered} of ${summary.questions} answered${unknown}`;
}

@Component({
  selector: 'ov-agile-questionnaire-form',
  imports: [ProgressBar, OvSpinner],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './questionnaire-form.html',
  styleUrl: './questionnaire-form.scss',
})
export class AgileQuestionnaireForm {
  readonly questionnaire = input.required<Questionnaire>();
  readonly submitted = output<void>();
  readonly reload = output<void>();

  private readonly api = inject(AgileApi);
  private readonly injector = inject(Injector);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly ids = uniqueId('ov-questionnaire');
  protected readonly iDontKnow = I_DONT_KNOW;
  protected readonly agreementChoices = AGREEMENT_CHOICES;
  protected readonly satisfactionChoices = SATISFACTION_CHOICES;
  protected readonly organizationMax = ORGANIZATION_MAX;
  protected readonly contactMax = CONTACT_MAX;
  protected readonly textMax = TEXT_MAX;
  protected readonly rolesField = ROLES;
  protected readonly organizationField = ORGANIZATION;
  protected readonly contactField = CONTACT;
  protected readonly satisfactionField = SATISFACTION;
  protected readonly supportField = SUPPORT_NEEDS;
  protected readonly agreementField = agreementField;
  protected readonly answerField = answerField;
  protected readonly commentField = commentField;
  protected readonly summaryText = summaryText;

  protected readonly steps = computed(() => stepsOf(this.questionnaire()));
  protected readonly draft = linkedSignal<Questionnaire, QuestionnaireDraft>({
    source: this.questionnaire,
    computation: (questionnaire) => readDraft(questionnaire.token, questionnaire),
  });
  protected readonly step = computed(() => this.steps()[this.draft().page]);
  protected readonly heading = computed(() => {
    const step = this.step();
    return STEP_HEADINGS[step.kind] ?? step.label;
  });
  protected readonly sending = signal(false);
  protected readonly failure = signal<SubmitFailure | null>(null);
  protected readonly problems = signal<Readonly<Record<string, string>>>({});
  private readonly checked = signal<ReadonlySet<number>>(new Set());
  private finished = false;

  protected readonly progress = computed(() => progressOf(this.steps(), this.draft()));
  protected readonly answers = computed(() => answersText(this.progress()));
  protected readonly progressSentence = computed(() => progressText(this.steps(), this.draft()));
  protected readonly questions = computed(() => questionCount(this.questionnaire()));
  protected readonly minutes = computed(() => estimatedMinutes(this.questions()));
  protected readonly dueText = computed(() => dayText(this.questionnaire().dueOn));
  protected readonly summary = computed(() => summaryOf(this.steps(), this.draft()));

  protected readonly entries = computed<StepEntry[]>(() => {
    const steps = this.steps();
    const draft = this.draft();
    return steps.map((step, index) => ({
      step,
      index,
      status: stepStatus(step, draft),
      complete: step.required.length > 0 && stepComplete(step, draft),
      blocked: index > draft.page && blockingStep(steps, index, draft) !== null,
    }));
  });

  private readonly flagged = computed(() => {
    const steps = this.steps();
    const draft = this.draft();
    const fields = new Set<string>();
    for (const index of this.checked()) {
      const step = steps[index];
      if (step) {
        missingIn(step, draft).forEach((field) => fields.add(field));
      }
    }
    return fields;
  });

  protected readonly missingMessage = computed(() => {
    if (!this.checked().has(this.draft().page)) {
      return null;
    }
    const missing = missingIn(this.step(), this.draft()).length;
    return missing ? missingText(missing) : null;
  });

  protected readonly problemList = computed(() =>
    Object.entries(this.problems()).map(([field, message]) => ({
      field,
      label: fieldLabel(this.questionnaire(), field),
      message,
    })),
  );

  constructor() {
    effect(() => {
      const token = this.questionnaire().token;
      const draft = this.draft();
      if (token && !this.finished) {
        keepDraft(token, draft);
      }
    });
  }

  protected fieldId(field: string): string {
    return `${this.ids}-${field.replace(/[^A-Za-z0-9]+/g, '-')}`;
  }

  protected errorOf(field: string): string | null {
    return this.problems()[field] ?? (this.flagged().has(field) ? missingError(field) : null);
  }

  protected describedBy(field: string, help: boolean): string | null {
    const ids = [
      help ? `${this.fieldId(field)}-help` : null,
      this.errorOf(field) ? `${this.fieldId(field)}-error` : null,
    ].filter(Boolean);
    return ids.length ? ids.join(' ') : null;
  }

  protected answerOf(questionId: number): number | null | undefined {
    const answers = this.draft().answers;
    const key = String(questionId);
    return Object.prototype.hasOwnProperty.call(answers, key) ? answers[key] : undefined;
  }

  protected commentOf(categoryId: number): string {
    return this.draft().comments[String(categoryId)] ?? '';
  }

  protected answer(questionId: number, level: number | null): void {
    this.change(answerField(questionId), (draft) => ({
      ...draft,
      answers: { ...draft.answers, [String(questionId)]: level },
    }));
  }

  protected toggleRole(role: string, chosen: boolean): void {
    this.change(ROLES, (draft) => ({
      ...draft,
      roles: chosen
        ? [...draft.roles.filter((entry) => entry !== role), role]
        : draft.roles.filter((entry) => entry !== role),
    }));
  }

  protected write(field: TextField, value: string): void {
    this.change(field, (draft) => ({ ...draft, [field]: value }));
  }

  protected agree(key: AgreementKey, value: Agreement): void {
    this.change(agreementField(key), (draft) => ({
      ...draft,
      agreements: { ...draft.agreements, [key]: value },
    }));
  }

  protected rate(value: number): void {
    this.change(SATISFACTION, (draft) => ({ ...draft, satisfaction: value }));
  }

  protected comment(categoryId: number, text: string): void {
    this.change(commentField(categoryId), (draft) => ({
      ...draft,
      comments: { ...draft.comments, [String(categoryId)]: text },
    }));
  }

  protected previous(): void {
    this.go(this.draft().page - 1);
  }

  protected next(): void {
    this.go(this.draft().page + 1);
  }

  protected go(target: number): void {
    const steps = this.steps();
    const draft = this.draft();
    if (target < 0 || target >= steps.length || target === draft.page) {
      return;
    }
    if (target > draft.page) {
      const blocking = blockingStep(steps, target, draft);
      if (blocking !== null) {
        this.stop(blocking);
        return;
      }
    }
    this.turn(target);
    this.focus('.step-heading');
  }

  protected show(field: string): void {
    this.turn(stepOfField(this.steps(), field));
    this.reveal(field);
  }

  protected submit(): void {
    const steps = this.steps();
    const blocking = blockingStep(steps, steps.length - 1, this.draft());
    if (blocking !== null) {
      this.stop(blocking);
      return;
    }
    const questionnaire = this.questionnaire();
    const token = questionnaire.token;
    if (!token || this.sending()) {
      return;
    }
    this.sending.set(true);
    this.failure.set(null);
    this.problems.set({});
    this.api
      .submitQuestionnaire(token, responseOf(questionnaire, this.draft()))
      .pipe(finalize(() => this.sending.set(false)))
      .subscribe({
        next: () => {
          this.finished = true;
          forgetDraft(token);
          this.submitted.emit();
        },
        error: (error: unknown) => {
          const problems = fieldProblems(error);
          if (problems.length) {
            this.problems.set(
              Object.fromEntries(
                problems.map((problem) => [problemField(problem.field), problem.message]),
              ),
            );
            this.failure.set({ text: problemsText(problems.length), reload: true });
          } else {
            this.failure.set({
              text: errorMessage(error),
              reload: error instanceof HttpErrorResponse && error.status === 409,
            });
          }
          this.focus('.failure');
        },
      });
  }

  private change(field: string, update: (draft: QuestionnaireDraft) => QuestionnaireDraft): void {
    this.draft.update(update);
    if (this.problems()[field] !== undefined) {
      this.problems.update((problems) =>
        Object.fromEntries(Object.entries(problems).filter(([key]) => key !== field)),
      );
    }
  }

  private turn(page: number): void {
    this.draft.update((draft) => ({ ...draft, page }));
  }

  private stop(index: number): void {
    const [first] = missingIn(this.steps()[index], this.draft());
    this.checked.update((checked) => new Set([...checked, index]));
    if (index !== this.draft().page) {
      this.turn(index);
    }
    this.reveal(first);
  }

  private reveal(field: string): void {
    afterNextRender(
      () => {
        const target = this.host.querySelector<HTMLElement>(`#${this.fieldId(field)}`);
        const control =
          target?.querySelector<HTMLElement>('input:checked') ??
          target?.querySelector<HTMLElement>('input, textarea') ??
          null;
        if (control) {
          control.focus();
        } else {
          this.host.querySelector<HTMLElement>('.step-heading')?.focus();
        }
      },
      { injector: this.injector },
    );
  }

  private focus(selector: string): void {
    afterNextRender(() => this.host.querySelector<HTMLElement>(selector)?.focus(), {
      injector: this.injector,
    });
  }
}
