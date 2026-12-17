import { questionnaireDraft, twoCategoryQuestionnaire } from '../testing/fixtures';
import {
  QuestionnaireDraft,
  answerField,
  answeredIn,
  blockingStep,
  draftKey,
  emptyDraft,
  estimatedMinutes,
  fieldLabel,
  forgetDraft,
  isAnswered,
  keepDraft,
  missingError,
  missingIn,
  missingText,
  problemField,
  problemsText,
  progressOf,
  progressText,
  questionCount,
  questionnaireLink,
  readDraft,
  responseOf,
  restoredDraft,
  stepComplete,
  stepOfField,
  stepStatus,
  stepsOf,
  teamText,
} from './questionnaire-rules';

const TOKEN = 'tok-5f2c9a7e41d84b0c93e6a1b2c3d4e5f6';
const twoCategories = twoCategoryQuestionnaire;
const aboutDone = (overrides: Partial<QuestionnaireDraft> = {}) =>
  questionnaireDraft({ page: 0, ...overrides });

describe('questionnaire rules', () => {
  afterEach(() => sessionStorage.removeItem(draftKey(TOKEN)));

  it('has an introduction, a page about the person, one page per category and a submit page', () => {
    const steps = stepsOf(twoCategories());

    expect(steps.map((step) => [step.kind, step.label, step.first, step.required])).toEqual([
      ['intro', 'Introduction', 0, []],
      [
        'about',
        'About you',
        0,
        [
          'roles',
          'agreements.TEAM_RESULTS',
          'agreements.ORGANIZATION_RESULTS',
          'agreements.SHARE_DETAILS',
          'satisfaction',
          'supportNeeds',
        ],
      ],
      ['category', 'Value Delivery', 1, ['answers[11]', 'answers[12]']],
      ['category', 'Team Empowerment', 3, ['answers[21]']],
      ['submit', 'Submit', 0, []],
    ]);
    expect(questionCount(twoCategories())).toBe(3);
  });

  it('counts "I don\'t know" as an answer and blank text as none', () => {
    const draft = aboutDone({ answers: { '11': null, '12': 3 }, supportNeeds: '   ' });
    const empty = emptyDraft();

    expect(isAnswered(answerField(11), draft)).toBe(true);
    expect(isAnswered(answerField(12), draft)).toBe(true);
    expect(isAnswered(answerField(21), draft)).toBe(false);
    expect(isAnswered('supportNeeds', draft)).toBe(false);
    expect(isAnswered('roles', empty)).toBe(false);
    expect(isAnswered('agreements.TEAM_RESULTS', empty)).toBe(false);
    expect(isAnswered('satisfaction', empty)).toBe(false);
    expect(isAnswered('organization', empty)).toBe(true);
  });

  it('lists what is missing on a page and counts what is answered', () => {
    const [, about, value] = stepsOf(twoCategories());
    const draft = aboutDone({ roles: [], satisfaction: null, answers: { '12': 0 } });

    expect(missingIn(about, draft)).toEqual(['roles', 'satisfaction']);
    expect(answeredIn(about, draft)).toBe(4);
    expect(stepStatus(about, draft)).toBe('4 of 6 answered');
    expect(missingIn(value, draft)).toEqual(['answers[11]']);
    expect(stepStatus(value, draft)).toBe('1 of 2 answered');
    expect(stepComplete(value, aboutDone({ answers: { '11': 1, '12': null } }))).toBe(true);
    expect(stepStatus(stepsOf(twoCategories())[0], draft)).toBe('');
  });

  it('names the first incomplete page before a target, so that nobody skips ahead', () => {
    const steps = stepsOf(twoCategories());

    expect(blockingStep(steps, 1, emptyDraft())).toBeNull();
    expect(blockingStep(steps, 2, emptyDraft())).toBe(1);
    expect(blockingStep(steps, 4, aboutDone({ answers: { '11': 1 } }))).toBe(2);
    expect(blockingStep(steps, 4, aboutDone({ answers: { '11': 1, '12': 2, '21': null } }))).toBe(
      null,
    );
  });

  it('measures the progress over every required answer and says it as text', () => {
    const steps = stepsOf(twoCategories());
    const draft = aboutDone({ page: 2, answers: { '11': 1 } });

    expect(progressOf(steps, draft)).toEqual({ answered: 7, required: 9, percent: 77.8 });
    expect(progressOf(steps, emptyDraft())).toEqual({ answered: 0, required: 9, percent: 0 });
    expect(progressText(steps, draft)).toBe(
      'Page 3 of 5: Value Delivery. 7 of 9 required answers given.',
    );
  });

  it('says how many questions are missing and what each one needs', () => {
    expect(missingText(3)).toBe('Please answer all required questions (3 missing).');
    expect(missingError('roles')).toBe('Choose at least one role.');
    expect(missingError('satisfaction')).toBe('Choose a value from 1 to 5.');
    expect(missingError('agreements.SHARE_DETAILS')).toBe('Choose Yes, No or Not sure.');
    expect(missingError('answers[11]')).toBe("Choose one of the answers or I don't know.");
    expect(missingError('supportNeeds')).toBe('Answer this question.');
  });

  it('estimates the time at about one and a half minutes a question, in steps of five minutes', () => {
    expect(estimatedMinutes(38)).toBe(60);
    expect(estimatedMinutes(6)).toBe(10);
    expect(estimatedMinutes(1)).toBe(5);
  });

  it('builds the response of the contract: every question, the roles in their order, trimmed texts', () => {
    const draft = aboutDone({
      roles: ['Tester', 'Developer'],
      organization: '  ',
      contact: ' ann.lee@bbh.com ',
      supportNeeds: '  More time for test automation. ',
      answers: { '11': 3, '12': null, '21': 0 },
      comments: { '1': ' Releases take too long. ', '2': '   ' },
    });

    expect(responseOf(twoCategories(), draft)).toEqual({
      roles: ['Developer', 'Tester'],
      organization: null,
      agreements: { TEAM_RESULTS: 'YES', ORGANIZATION_RESULTS: 'NOT_SURE', SHARE_DETAILS: 'NO' },
      contact: 'ann.lee@bbh.com',
      satisfaction: 4,
      supportNeeds: 'More time for test automation.',
      answers: [
        { questionId: 11, level: 3 },
        { questionId: 12, level: null },
        { questionId: 21, level: 0 },
      ],
      comments: [{ categoryId: 1, text: 'Releases take too long.' }],
    });
  });

  it('restores only what still fits the questionnaire and never a page beyond an incomplete one', () => {
    const restored = restoredDraft(
      {
        page: 9,
        roles: ['Developer', 'Astronaut'],
        organization: 'x'.repeat(250),
        agreements: { TEAM_RESULTS: 'YES', ORGANIZATION_RESULTS: 'MAYBE', OTHER: 'NO' },
        contact: 42,
        satisfaction: 7,
        supportNeeds: 'Coaching',
        answers: { '11': 2, '12': null, '21': 5, '99': 1, '13': 'x' },
        comments: { '1': 'Fine', '7': 'Gone' },
      },
      twoCategories(),
    );

    expect(restored).toEqual({
      page: 1,
      roles: ['Developer'],
      organization: 'x'.repeat(200),
      agreements: { TEAM_RESULTS: 'YES' },
      contact: '',
      satisfaction: null,
      supportNeeds: 'Coaching',
      answers: { '11': 2, '12': null },
      comments: { '1': 'Fine' },
    });
    expect(
      restoredDraft({ ...aboutDone(), page: 3, answers: { '11': 1, '12': 1 } }, twoCategories())
        .page,
    ).toBe(3);
    expect(restoredDraft('nonsense', twoCategories())).toEqual(emptyDraft());
    expect(restoredDraft({ ...aboutDone(), page: -2 }, twoCategories()).page).toBe(0);
  });

  it('keeps the answers of one link in the session storage and forgets them on request', () => {
    const draft = aboutDone({ page: 2, answers: { '11': 4 } });

    expect(readDraft(TOKEN, twoCategories())).toEqual(emptyDraft());
    keepDraft(TOKEN, draft);

    expect(JSON.parse(sessionStorage.getItem('oneview.agile.questionnaire.' + TOKEN)!)).toEqual(
      draft,
    );
    expect(readDraft(TOKEN, twoCategories())).toEqual(draft);
    expect(readDraft('another-token', twoCategories())).toEqual(emptyDraft());
    expect(readDraft(null, twoCategories())).toEqual(emptyDraft());

    forgetDraft(TOKEN);
    expect(sessionStorage.getItem(draftKey(TOKEN))).toBeNull();
  });

  it('starts empty when the stored answers cannot be read', () => {
    sessionStorage.setItem(draftKey(TOKEN), '{broken');

    expect(readDraft(TOKEN, twoCategories())).toEqual(emptyDraft());
  });

  it('finds the page and the name of a field the portal refused', () => {
    const q = twoCategories();
    const steps = stepsOf(q);

    expect(problemField('roles[2]')).toBe('roles');
    expect(problemField('answers[11]')).toBe('answers[11]');
    expect(stepOfField(steps, 'roles')).toBe(1);
    expect(stepOfField(steps, 'agreements.SHARE_DETAILS')).toBe(1);
    expect(stepOfField(steps, 'contact')).toBe(1);
    expect(stepOfField(steps, 'answers[21]')).toBe(3);
    expect(stepOfField(steps, 'comments[1]')).toBe(2);
    expect(stepOfField(steps, 'answers[99]')).toBe(4);
    expect(fieldLabel(q, 'roles')).toBe('Your role');
    expect(fieldLabel(q, 'supportNeeds')).toBe('Areas where you or your team could use support');
    expect(fieldLabel(q, 'agreements.TEAM_RESULTS')).toBe(
      "I'd like to see the results of assessment for my team",
    );
    expect(fieldLabel(q, 'answers[12]')).toBe(
      'Question 2: How does the team learn what its users need?',
    );
    expect(fieldLabel(q, 'answers[21]')).toBe('Question 3: Who decides how the team works?');
    expect(fieldLabel(q, 'answers[99]')).toBe('Question 99');
    expect(fieldLabel(q, 'comments[2]')).toBe('Comments on Team Empowerment');
    expect(fieldLabel(q, 'comments[8]')).toBe('Comments on category 8');
    expect(fieldLabel(q, 'something')).toBe('something');
  });

  it('names the team or else the product, the link of a token and the refused answers', () => {
    expect(teamText(twoCategories().product)).toBe('team Cert Squad');
    expect(teamText({ ...twoCategories().product, teamName: null })).toBe('CertScanner');
    expect(questionnaireLink(TOKEN)).toEqual(['/agile/questionnaire', TOKEN]);
    expect(problemsText(1)).toBe(
      'The portal did not accept one answer. Correct it and submit again.',
    );
    expect(problemsText(2)).toBe(
      'The portal did not accept 2 answers. Correct them and submit again.',
    );
  });
});
