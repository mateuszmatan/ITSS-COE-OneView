import { Agreement, AgreementKey, Questionnaire, QuestionnaireResponse } from './agile-models';

type QuestionnaireCategory = Questionnaire['categories'][number];
type StepKind = 'intro' | 'about' | 'category' | 'submit';
export type TextField = 'organization' | 'contact' | 'supportNeeds';

export interface QuestionnaireStep {
  key: string;
  kind: StepKind;
  label: string;
  category: QuestionnaireCategory | null;
  first: number;
  required: readonly string[];
}

export interface QuestionnaireDraft {
  page: number;
  roles: string[];
  organization: string;
  agreements: Partial<Record<AgreementKey, Agreement>>;
  contact: string;
  satisfaction: number | null;
  supportNeeds: string;
  answers: Record<string, number | null>;
  comments: Record<string, string>;
}

interface QuestionnaireProgress {
  answered: number;
  required: number;
  percent: number;
}

export const QUESTIONNAIRE_PATH = '/agile/questionnaire';
const QUESTIONNAIRE_DRAFT_KEY = 'oneview.agile.questionnaire.';
export const ORGANIZATION_MAX = 200;
export const CONTACT_MAX = 320;
export const TEXT_MAX = 4000;
const LEVEL_COUNT = 5;
const MINUTES_PER_QUESTION = 1.5;
export const I_DONT_KNOW = "I don't know";
export const ROLES = 'roles';
export const ORGANIZATION = 'organization';
export const CONTACT = 'contact';
export const SATISFACTION = 'satisfaction';
export const SUPPORT_NEEDS = 'supportNeeds';
export const AGREEMENT_CHOICES: readonly { value: Agreement; label: string }[] = [
  { value: 'YES', label: 'Yes' },
  { value: 'NO', label: 'No' },
  { value: 'NOT_SURE', label: 'Not sure' },
];

export const SATISFACTION_CHOICES: readonly { value: number; label: string }[] = [
  { value: 1, label: 'Not at all, unhappy' },
  { value: 2, label: 'Rather unhappy' },
  { value: 3, label: 'Neither happy nor unhappy' },
  { value: 4, label: 'Rather happy' },
  { value: 5, label: "It's perfect, very happy" },
];

const AGREEMENTS: readonly Agreement[] = AGREEMENT_CHOICES.map((choice) => choice.value);
const ANSWER = /^answers\[(\d+)\]$/;
const COMMENT = /^comments\[(\d+)\]$/;
const AGREEMENT = /^agreements\.([A-Z_]+)$/;
const ROLE = /^roles\[\d+\]$/;

export const answerField = (questionId: number) => `answers[${questionId}]`;
export const commentField = (categoryId: number) => `comments[${categoryId}]`;
export const agreementField = (key: AgreementKey) => `agreements.${key}`;
export const questionnaireLink = (token: string) => [QUESTIONNAIRE_PATH, token];
export const draftKey = (token: string) => `${QUESTIONNAIRE_DRAFT_KEY}${token}`;

export function emptyDraft(): QuestionnaireDraft {
  return {
    page: 0,
    roles: [],
    organization: '',
    agreements: {},
    contact: '',
    satisfaction: null,
    supportNeeds: '',
    answers: {},
    comments: {},
  };
}

export function questionCount(questionnaire: Questionnaire): number {
  return questionnaire.categories.reduce((sum, category) => sum + category.questions.length, 0);
}

export function estimatedMinutes(questions: number): number {
  return Math.max(5, Math.ceil((questions * MINUTES_PER_QUESTION) / 5) * 5);
}

export function stepsOf(questionnaire: Questionnaire): QuestionnaireStep[] {
  let first = 1;
  const categories = questionnaire.categories.map((category): QuestionnaireStep => {
    const step: QuestionnaireStep = {
      key: `category-${category.categoryId}`,
      kind: 'category',
      label: category.name,
      category,
      first,
      required: category.questions.map((question) => answerField(question.questionId)),
    };
    first += category.questions.length;
    return step;
  });
  return [
    { key: 'intro', kind: 'intro', label: 'Introduction', category: null, first: 0, required: [] },
    {
      key: 'about',
      kind: 'about',
      label: 'About you',
      category: null,
      first: 0,
      required: [
        ROLES,
        ...questionnaire.agreements.map((agreement) => agreementField(agreement.key)),
        SATISFACTION,
        SUPPORT_NEEDS,
      ],
    },
    ...categories,
    { key: 'submit', kind: 'submit', label: 'Submit', category: null, first: 0, required: [] },
  ];
}

function has(record: object, key: string): boolean {
  return Object.prototype.hasOwnProperty.call(record, key);
}

export function isAnswered(field: string, draft: QuestionnaireDraft): boolean {
  if (field === ROLES) {
    return draft.roles.length > 0;
  }
  if (field === SATISFACTION) {
    return draft.satisfaction !== null;
  }
  if (field === SUPPORT_NEEDS) {
    return draft.supportNeeds.trim() !== '';
  }
  const answer = ANSWER.exec(field);
  if (answer) {
    return has(draft.answers, answer[1]);
  }
  const agreement = AGREEMENT.exec(field);
  if (agreement) {
    return !!draft.agreements[agreement[1] as AgreementKey];
  }
  return true;
}

export function missingIn(step: QuestionnaireStep, draft: QuestionnaireDraft): string[] {
  return step.required.filter((field) => !isAnswered(field, draft));
}

export function answeredIn(step: QuestionnaireStep, draft: QuestionnaireDraft): number {
  return step.required.length - missingIn(step, draft).length;
}

export function stepComplete(step: QuestionnaireStep, draft: QuestionnaireDraft): boolean {
  return missingIn(step, draft).length === 0;
}

export function blockingStep(
  steps: readonly QuestionnaireStep[],
  target: number,
  draft: QuestionnaireDraft,
): number | null {
  const index = steps.slice(0, target).findIndex((step) => !stepComplete(step, draft));
  return index < 0 ? null : index;
}

export function stepStatus(step: QuestionnaireStep, draft: QuestionnaireDraft): string {
  return step.required.length
    ? `${answeredIn(step, draft)} of ${step.required.length} answered`
    : '';
}

export function progressOf(
  steps: readonly QuestionnaireStep[],
  draft: QuestionnaireDraft,
): QuestionnaireProgress {
  const required = steps.reduce((sum, step) => sum + step.required.length, 0);
  const answered = steps.reduce((sum, step) => sum + answeredIn(step, draft), 0);
  return {
    answered,
    required,
    percent: required ? Math.round((answered / required) * 1000) / 10 : 100,
  };
}

export function answersText(progress: QuestionnaireProgress): string {
  return `${progress.answered} of ${progress.required} required answers given`;
}

export function progressText(
  steps: readonly QuestionnaireStep[],
  draft: QuestionnaireDraft,
): string {
  const step = steps[draft.page];
  return `Page ${draft.page + 1} of ${steps.length}: ${step.label}. ${answersText(progressOf(steps, draft))}.`;
}

export function missingText(count: number): string {
  return `Please answer all required questions (${count} missing).`;
}

export function missingError(field: string): string {
  if (field === ROLES) {
    return 'Choose at least one role.';
  }
  if (field === SATISFACTION) {
    return 'Choose a value from 1 to 5.';
  }
  if (AGREEMENT.test(field)) {
    return 'Choose Yes, No or Not sure.';
  }
  if (ANSWER.test(field)) {
    return `Choose one of the answers or ${I_DONT_KNOW}.`;
  }
  return 'Answer this question.';
}

export function problemField(field: string): string {
  return ROLE.test(field) ? ROLES : field;
}

export function stepOfField(steps: readonly QuestionnaireStep[], field: string): number {
  const about = steps.findIndex((step) => step.kind === 'about');
  if ([ROLES, ORGANIZATION, CONTACT, SATISFACTION, SUPPORT_NEEDS].includes(field)) {
    return about;
  }
  if (AGREEMENT.test(field)) {
    return about;
  }
  const answer = ANSWER.exec(field);
  const comment = COMMENT.exec(field);
  const index = steps.findIndex(
    (step) =>
      !!step.category &&
      ((!!answer &&
        step.category.questions.some((question) => question.questionId === Number(answer[1]))) ||
        (!!comment && step.category.categoryId === Number(comment[1]))),
  );
  return index < 0 ? steps.length - 1 : index;
}

export function fieldLabel(questionnaire: Questionnaire, field: string): string {
  const named: Record<string, string> = {
    [ROLES]: 'Your role',
    [ORGANIZATION]: 'Your organization',
    [CONTACT]: 'Your contact',
    [SATISFACTION]: 'How happy you are with the way of working of your team',
    [SUPPORT_NEEDS]: 'Areas where you or your team could use support',
  };
  if (named[field]) {
    return named[field];
  }
  const agreement = AGREEMENT.exec(field);
  if (agreement) {
    return (
      questionnaire.agreements.find((entry) => entry.key === agreement[1])?.text ?? agreement[1]
    );
  }
  const answer = ANSWER.exec(field);
  if (answer) {
    const steps = stepsOf(questionnaire);
    for (const step of steps) {
      const index =
        step.category?.questions.findIndex((entry) => entry.questionId === Number(answer[1])) ?? -1;
      if (index >= 0) {
        return `Question ${step.first + index}: ${step.category!.questions[index].title}`;
      }
    }
    return `Question ${answer[1]}`;
  }
  const comment = COMMENT.exec(field);
  if (comment) {
    const category = questionnaire.categories.find(
      (entry) => entry.categoryId === Number(comment[1]),
    );
    return `Comments on ${category?.name ?? `category ${comment[1]}`}`;
  }
  return field;
}

function optional(value: string): string | null {
  const trimmed = value.trim();
  return trimmed ? trimmed : null;
}

export function responseOf(
  questionnaire: Questionnaire,
  draft: QuestionnaireDraft,
): QuestionnaireResponse {
  const agreements = Object.fromEntries(
    questionnaire.agreements.map((agreement) => [
      agreement.key,
      draft.agreements[agreement.key] ?? null,
    ]),
  ) as unknown as QuestionnaireResponse['agreements'];
  return {
    roles: questionnaire.respondentRoles.filter((role) => draft.roles.includes(role)),
    organization: optional(draft.organization),
    agreements,
    contact: optional(draft.contact),
    satisfaction: draft.satisfaction ?? 0,
    supportNeeds: draft.supportNeeds.trim(),
    answers: questionnaire.categories.flatMap((category) =>
      category.questions.map((question) => ({
        questionId: question.questionId,
        level: draft.answers[String(question.questionId)] ?? null,
      })),
    ),
    comments: questionnaire.categories
      .map((category) => ({
        categoryId: category.categoryId,
        text: (draft.comments[String(category.categoryId)] ?? '').trim(),
      }))
      .filter((comment) => comment.text !== ''),
  };
}

function textOf(value: unknown, max: number): string {
  return typeof value === 'string' ? value.slice(0, max) : '';
}

function recordOf(value: unknown): Record<string, unknown> {
  return value && typeof value === 'object' && !Array.isArray(value)
    ? (value as Record<string, unknown>)
    : {};
}

function isLevel(value: unknown): value is number | null {
  return (
    value === null ||
    (typeof value === 'number' && Number.isInteger(value) && value >= 0 && value < LEVEL_COUNT)
  );
}

export function restoredDraft(raw: unknown, questionnaire: Questionnaire): QuestionnaireDraft {
  const stored = recordOf(raw);
  const steps = stepsOf(questionnaire);
  const roles = Array.isArray(stored['roles']) ? stored['roles'] : [];
  const agreements = recordOf(stored['agreements']);
  const answers = recordOf(stored['answers']);
  const comments = recordOf(stored['comments']);
  const satisfaction = stored['satisfaction'];
  const draft: QuestionnaireDraft = {
    page: 0,
    roles: questionnaire.respondentRoles.filter((role) => roles.includes(role)),
    organization: textOf(stored['organization'], ORGANIZATION_MAX),
    agreements: Object.fromEntries(
      questionnaire.agreements
        .filter((agreement) => AGREEMENTS.includes(agreements[agreement.key] as Agreement))
        .map((agreement) => [agreement.key, agreements[agreement.key] as Agreement]),
    ),
    contact: textOf(stored['contact'], CONTACT_MAX),
    satisfaction:
      typeof satisfaction === 'number' &&
      SATISFACTION_CHOICES.some((choice) => choice.value === satisfaction)
        ? satisfaction
        : null,
    supportNeeds: textOf(stored['supportNeeds'], TEXT_MAX),
    answers: Object.fromEntries(
      questionnaire.categories.flatMap((category) =>
        category.questions
          .map((question): [string, unknown] => [
            String(question.questionId),
            answers[String(question.questionId)],
          ])
          .filter((entry): entry is [string, number | null] => isLevel(entry[1])),
      ),
    ),
    comments: Object.fromEntries(
      questionnaire.categories
        .map((category): [string, string] => [
          String(category.categoryId),
          textOf(comments[String(category.categoryId)], TEXT_MAX),
        ])
        .filter(([, comment]) => comment !== ''),
    ),
  };
  const page = stored['page'];
  const wanted =
    typeof page === 'number' && Number.isInteger(page)
      ? Math.min(Math.max(page, 0), steps.length - 1)
      : 0;
  return { ...draft, page: blockingStep(steps, wanted, draft) ?? wanted };
}

export function readDraft(token: string | null, questionnaire: Questionnaire): QuestionnaireDraft {
  if (!token) {
    return emptyDraft();
  }
  try {
    const stored = sessionStorage.getItem(draftKey(token));
    return stored ? restoredDraft(JSON.parse(stored), questionnaire) : emptyDraft();
  } catch {
    return emptyDraft();
  }
}

export function keepDraft(token: string, draft: QuestionnaireDraft): void {
  try {
    sessionStorage.setItem(draftKey(token), JSON.stringify(draft));
  } catch {
    return;
  }
}

export function forgetDraft(token: string): void {
  try {
    sessionStorage.removeItem(draftKey(token));
  } catch {
    return;
  }
}

export function teamText(product: Questionnaire['product']): string {
  return product.teamName ? `team ${product.teamName}` : product.name;
}

export function problemsText(count: number): string {
  return count === 1
    ? 'The portal did not accept one answer. Correct it and submit again.'
    : `The portal did not accept ${count} answers. Correct them and submit again.`;
}
