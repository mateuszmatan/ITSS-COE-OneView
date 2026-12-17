import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, text } from '@common/testing/dom';
import { questionnaireDraft, twoCategoryQuestionnaire } from '../testing/fixtures';
import { Questionnaire } from './agile-models';
import { AgileQuestionnaireForm, summaryOf, summaryText } from './questionnaire-form';
import { QuestionnaireDraft, draftKey, stepsOf } from './questionnaire-rules';

const TOKEN = 'tok-5f2c9a7e41d84b0c93e6a1b2c3d4e5f6';
const SUBMIT = `/api/agile/questionnaires/${TOKEN}/responses`;

describe('AgileQuestionnaireForm', () => {
  let fixture: ComponentFixture<AgileQuestionnaireForm>;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.removeItem(draftKey(TOKEN));
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.removeItem(draftKey(TOKEN));
  });

  async function render(questionnaire: Questionnaire = twoCategoryQuestionnaire()) {
    fixture = TestBed.createComponent(AgileQuestionnaireForm);
    fixture.componentRef.setInput('questionnaire', questionnaire);
    await fixture.whenStable();
  }

  async function resume(draft: QuestionnaireDraft) {
    sessionStorage.setItem(draftKey(TOKEN), JSON.stringify(draft));
    await render();
  }

  const page = () => fixture.nativeElement as HTMLElement;
  const heading = () => text(page().querySelector('.step-heading'));
  const stored = () => JSON.parse(sessionStorage.getItem(draftKey(TOKEN)) ?? 'null');
  const steps = () => [...page().querySelectorAll<HTMLButtonElement>('nav.steps .step-link')];
  const step = (label: string) => steps().find((entry) => text(entry).startsWith(label))!;
  const alertText = () => text(page().querySelector('.missing-note'));
  const marked = () =>
    [...page().querySelectorAll<HTMLElement>('.missing')].map((element) =>
      text(element.querySelector('legend, .question-title')),
    );

  async function press(label: string) {
    buttonOf(page(), label).click();
    await fixture.whenStable();
  }

  async function goTo(label: string) {
    step(label).click();
    await fixture.whenStable();
  }

  function question(start: string): HTMLElement {
    return [...page().querySelectorAll<HTMLElement>('.question')].find((element) =>
      text(element.querySelector('legend, .question-title')).startsWith(start),
    )!;
  }

  function option(element: ParentNode, label: string): HTMLInputElement {
    const found = [...element.querySelectorAll<HTMLElement>('.option')].find(
      (entry) => text(entry.querySelector('label')) === label,
    );
    return found!.querySelector('input')!;
  }

  async function pick(element: ParentNode, label: string) {
    option(element, label).click();
    await fixture.whenStable();
  }

  async function type(element: ParentNode, value: string) {
    const field = element.querySelector<HTMLInputElement | HTMLTextAreaElement>('input, textarea')!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function answerAboutYou() {
    await pick(question('1. What is your role'), 'Developer');
    const agreements = question('3. Which of the following');
    for (const fieldset of [...agreements.querySelectorAll<HTMLElement>('fieldset.agreement')]) {
      await pick(fieldset, 'Yes');
    }
    await pick(question('5. How happy'), '4 Rather happy');
    await type(question('6. Do you find'), 'Knowledge sharing');
  }

  it('opens on the introduction that explains anonymity, the time it takes and "I don\'t know"', async () => {
    await render();

    expect(heading()).toBe('Your voice matters. Help us improve our agile practices');
    const intro = text(page().querySelector('.intro'));
    expect(intro).toContain('The questionnaire is anonymous.');
    expect(intro).toContain('never which answers you gave');
    expect(intro).toContain('Answer for CertScanner and the way of working of team Cert Squad.');
    expect(intro).toContain(
      `Choose "I don't know" only if you really cannot choose any of the other answers.`,
    );
    expect(intro).toContain(
      'Estimated time: about 5 minutes · 3 maturity questions in 2 categories. Please answer by 18 Nov 2026.',
    );
    expect(steps().map(text)).toEqual([
      'Introduction',
      'About you 0 of 6 answered',
      'Value Delivery 0 of 2 answered',
      'Team Empowerment 0 of 1 answered',
      'Submit',
    ]);
    expect(step('Introduction').getAttribute('aria-current')).toBe('step');
    expect(text(page().querySelector('.progress-text'))).toBe(
      'Page 1 of 5: Introduction. 0 of 9 required answers given.',
    );
    expect(page().querySelector('.progress-text')?.getAttribute('role')).toBe('status');
    expect(page().querySelector('[role=progressbar]')?.getAttribute('aria-valuetext')).toBe(
      '0%, 0 of 9 required answers given',
    );
    expect(page().querySelector('.previous')).toBeNull();
    expect(text(page().querySelector('.step-nav'))).toBe('Page 1 of 5 Start');
  });

  it('asks about the person with a legend for every question and a label for every input', async () => {
    await render();
    await press('Start');

    expect(heading()).toBe('About you');
    expect(document.activeElement).toBe(page().querySelector('.step-heading'));
    expect(
      [...page().querySelectorAll('.question > legend, .question > .question-title')].map(text),
    ).toEqual([
      '1. What is your role (formal or informal)? * (required)',
      '2. What is your organization, if it applies (for example Transfer Agency, Enterprise Portal)?',
      '3. Which of the following do you agree with? *',
      '4. If you marked above that you would like to see results or talk more about the assessment, leave your full name or another contact.',
      '5. How happy are you with the current way of working of your team? *',
      '6. Do you find any areas in which you or your team could use some support? *',
    ]);
    expect([...question('1. What is your role').querySelectorAll('label')].map(text)).toEqual([
      'Business Analyst',
      'Developer',
      'Product Owner',
      'Tester',
    ]);
    expect(
      [...page().querySelectorAll('fieldset.agreement')].map((fieldset) => [
        text(fieldset.querySelector('legend')),
        [...fieldset.querySelectorAll('label')].map(text),
      ]),
    ).toEqual([
      ["I'd like to see the results of assessment for my team", ['Yes', 'No', 'Not sure']],
      [
        "I'd like to see the results of assessment for the whole organization",
        ['Yes', 'No', 'Not sure'],
      ],
      ["I'd like to share more details about my team's way of working", ['Yes', 'No', 'Not sure']],
    ]);
    expect([...question('5. How happy').querySelectorAll('label')].map(text)).toEqual([
      '1 Not at all, unhappy',
      '2 Rather unhappy',
      '3 Neither happy nor unhappy',
      '4 Rather happy',
      "5 It's perfect, very happy",
    ]);
    for (const input of [...page().querySelectorAll<HTMLElement>('input, textarea')]) {
      expect(page().querySelector(`label[for="${input.id}"]`)).not.toBeNull();
    }
    expect(text(question('4. If you marked').querySelector('.help'))).toBe(
      'Optional. What you write here is kept with your answers, so leave it empty to stay anonymous.',
    );
    expect(step('About you').getAttribute('aria-current')).toBe('step');
    expect(text(page().querySelector('.step-nav'))).toBe('Previous Page 2 of 5 Next');
  });

  it('marks what is missing on Next, puts the focus on the first one and says how many are missing', async () => {
    await render();
    await press('Start');
    await press('Next');

    expect(heading()).toBe('About you');
    expect(alertText()).toBe('Please answer all required questions (6 missing).');
    expect(page().querySelector('.missing-note')?.getAttribute('role')).toBe('alert');
    expect(marked()).toEqual([
      '1. What is your role (formal or informal)? * (required)',
      "I'd like to see the results of assessment for my team",
      "I'd like to see the results of assessment for the whole organization",
      "I'd like to share more details about my team's way of working",
      '5. How happy are you with the current way of working of your team? *',
      '6. Do you find any areas in which you or your team could use some support? *',
    ]);
    const roles = question('1. What is your role');
    expect(document.activeElement).toBe(roles.querySelector('input'));
    const error = roles.querySelector<HTMLElement>('.question-error')!;
    expect(text(error)).toBe('Choose at least one role.');
    expect(roles.getAttribute('aria-describedby')).toContain(error.id);
    expect(text(question('5. How happy').querySelector('.question-error'))).toBe(
      'Choose a value from 1 to 5.',
    );

    await pick(roles, 'Developer');

    expect(alertText()).toBe('Please answer all required questions (5 missing).');
    expect(roles.classList).not.toContain('missing');
    expect(roles.querySelector('.question-error')).toBeNull();
  });

  it('goes on once the page is complete and shows every question of a category with its answers', async () => {
    await render();
    await press('Start');
    await answerAboutYou();
    await press('Next');

    expect(heading()).toBe('Value Delivery');
    expect(page().querySelector('.missing-note')).toBeNull();
    expect(text(page().querySelector('.description'))).toBe(
      'How the team delivers value to its users.',
    );
    const first = question('1. How often');
    expect(first.tagName).toBe('FIELDSET');
    expect(text(first.querySelector('legend'))).toBe(
      '1. How often does the team deliver working software? *',
    );
    expect([...first.querySelectorAll('label')].map(text)).toEqual([
      'No regular delivery',
      'Delivery a few times a year',
      'Delivery every quarter',
      'Delivery every month',
      'Delivery every sprint or more often',
      "I don't know",
    ]);
    expect(
      [...first.querySelectorAll<HTMLInputElement>('input')].map((input) => input.type),
    ).toEqual(Array(6).fill('radio'));
    const second = question('2. How does');
    expect(text(second.querySelector('.help'))).toBe('Think of the last three months.');
    expect(second.getAttribute('aria-describedby')).toBe(second.querySelector('.help')!.id);
    expect(text(question('Comments on Value Delivery').querySelector('.help'))).toContain(
      'The agile coaches read them without knowing who wrote them.',
    );
    expect(step('About you').classList).toContain('complete');
    expect(text(step('About you'))).toBe('About you 6 of 6 answered');
    expect(text(page().querySelector('.progress-text'))).toBe(
      'Page 3 of 5: Value Delivery. 6 of 9 required answers given.',
    );

    await pick(first, "I don't know");
    await pick(second, 'Delivery every month');

    expect(text(step('Value Delivery'))).toBe('Value Delivery 2 of 2 answered');
    expect(option(first, "I don't know").checked).toBe(true);
    await press('Next');
    expect(heading()).toBe('Team Empowerment');
    expect(text(question('3. Who decides').querySelector('legend'))).toBe(
      '3. Who decides how the team works? *',
    );
  });

  it('lets the user go back freely but not skip ahead past an incomplete page', async () => {
    await resume(questionnaireDraft({ page: 2 }));

    expect(heading()).toBe('Value Delivery');
    expect(step('Team Empowerment').getAttribute('aria-disabled')).toBe('true');
    expect(step('Submit').getAttribute('aria-disabled')).toBe('true');
    expect(step('Introduction').getAttribute('aria-disabled')).toBeNull();

    await goTo('Submit');

    expect(heading()).toBe('Value Delivery');
    expect(alertText()).toBe('Please answer all required questions (2 missing).');
    expect(document.activeElement).toBe(option(question('1. How often'), 'No regular delivery'));

    await goTo('Introduction');
    expect(heading()).toBe('Your voice matters. Help us improve our agile practices');

    await goTo('Team Empowerment');
    expect(heading()).toBe('Value Delivery');
    expect(marked()).toEqual([
      '1. How often does the team deliver working software? *',
      '2. How does the team learn what its users need? *',
    ]);

    await press('Previous');
    expect(heading()).toBe('About you');
    await goTo('Value Delivery');
    expect(heading()).toBe('Value Delivery');
  });

  it('keeps the answers of the link in this browser tab and comes back to them on the same page', async () => {
    await render();
    await press('Start');
    await answerAboutYou();
    await type(question('2. What is your organization'), 'Transfer Agency');
    await press('Next');
    await pick(question('1. How often'), 'Delivery every quarter');
    await type(question('Comments on Value Delivery'), 'Releases take too long.');

    expect(stored()).toEqual({
      page: 2,
      roles: ['Developer'],
      organization: 'Transfer Agency',
      agreements: { TEAM_RESULTS: 'YES', ORGANIZATION_RESULTS: 'YES', SHARE_DETAILS: 'YES' },
      contact: '',
      satisfaction: 4,
      supportNeeds: 'Knowledge sharing',
      answers: { '11': 2 },
      comments: { '1': 'Releases take too long.' },
    });

    fixture.destroy();
    await render();

    expect(heading()).toBe('Value Delivery');
    expect(option(question('1. How often'), 'Delivery every quarter').checked).toBe(true);
    expect(
      question('Comments on Value Delivery').querySelector<HTMLTextAreaElement>('textarea')!.value,
    ).toBe('Releases take too long.');
  });

  it('sums up the answers before the submit and posts the response of the contract', async () => {
    await resume(
      questionnaireDraft({
        page: 4,
        roles: ['Tester', 'Developer'],
        contact: ' ann.lee@bbh.com ',
        answers: { '11': 3, '12': null, '21': 0 },
        comments: { '2': 'We decide together.' },
      }),
    );
    const submitted = vi.fn();
    fixture.componentInstance.submitted.subscribe(submitted);

    expect(heading()).toBe('Ready to submit');
    expect(text(page().querySelector('.confirmation'))).toBe(
      'Thank you for your time. Your answers are submitted anonymously: only the fact that you completed the questionnaire is recorded.',
    );
    expect([...page().querySelectorAll('.summary li')].map(text)).toEqual([
      `Value Delivery 2 of 2 answered, 1 with "I don't know"`,
      'Team Empowerment 1 of 1 answered',
    ]);
    expect(text(page().querySelector('.progress-text'))).toBe(
      'Page 5 of 5: Submit. 9 of 9 required answers given.',
    );

    await press('Submit answers');
    const sent = http.expectOne({ method: 'POST', url: SUBMIT });
    expect(buttonOf(page(), 'Submit answers').disabled).toBe(true);
    expect(page().querySelector('.submit ov-spinner')).not.toBeNull();
    expect(sent.request.body).toEqual({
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
      comments: [{ categoryId: 2, text: 'We decide together.' }],
    });

    sent.flush({ state: 'COMPLETED' }, { status: 201, statusText: 'Created' });
    await fixture.whenStable();

    expect(submitted).toHaveBeenCalledTimes(1);
    expect(sessionStorage.getItem(draftKey(TOKEN))).toBeNull();
  });

  it('leads back to a page that became incomplete before the answers can be submitted', async () => {
    await resume(questionnaireDraft({ page: 4, answers: { '11': 1, '12': 2, '21': 3 } }));

    await goTo('About you');
    await pick(question('1. What is your role'), 'Developer');
    expect(step('Submit').getAttribute('aria-disabled')).toBe('true');
    await goTo('Submit');

    http.expectNone(SUBMIT);
    expect(heading()).toBe('About you');
    expect(alertText()).toBe('Please answer all required questions (1 missing).');
    expect(document.activeElement).toBe(question('1. What is your role').querySelector('input'));
  });

  it('shows the answers the portal refused at their questions and leads to each of them', async () => {
    await resume(questionnaireDraft({ page: 4, answers: { '11': 3, '12': null, '21': 0 } }));

    await press('Submit answers');
    http.expectOne(SUBMIT).flush(
      {
        title: 'Bad Request',
        status: 400,
        errors: [
          { field: 'answers[21]', message: "choose a level from 0 to 4 or I don't know" },
          { field: 'roles[0]', message: 'choose one of the roles of the questionnaire' },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();

    const failure = page().querySelector<HTMLElement>('.failure')!;
    expect(failure.getAttribute('role')).toBe('alert');
    expect(document.activeElement).toBe(failure);
    expect(text(failure.querySelector('.failure-text'))).toBe(
      'The portal did not accept 2 answers. Correct them and submit again.',
    );
    expect([...failure.querySelectorAll('.problems li')].map(text)).toEqual([
      "Question 3: Who decides how the team works?: choose a level from 0 to 4 or I don't know",
      'Your role: choose one of the roles of the questionnaire',
    ]);
    expect(sessionStorage.getItem(draftKey(TOKEN))).not.toBeNull();

    await press('Question 3: Who decides how the team works?');

    expect(heading()).toBe('Team Empowerment');
    const refused = question('3. Who decides');
    expect(text(refused.querySelector('.question-error'))).toBe(
      "choose a level from 0 to 4 or I don't know",
    );
    expect(document.activeElement).toBe(option(refused, 'No regular delivery'));

    await pick(refused, 'Delivery every month');
    expect(refused.querySelector('.question-error')).toBeNull();

    await goTo('About you');
    expect(text(question('1. What is your role').querySelector('.question-error'))).toBe(
      'choose one of the roles of the questionnaire',
    );
  });

  it('shows a refusal of the portal and offers to read the questionnaire again', async () => {
    await resume(questionnaireDraft({ page: 4, answers: { '11': 3, '12': null, '21': 0 } }));
    const reload = vi.fn();
    fixture.componentInstance.reload.subscribe(reload);

    await press('Submit answers');
    http
      .expectOne(SUBMIT)
      .flush(
        { title: 'Conflict', status: 409, detail: 'This questionnaire was already submitted.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('.failure-text'))).toBe(
      'This questionnaire was already submitted.',
    );
    expect(page().querySelector('.problems')).toBeNull();
    await press('Reload the questionnaire');
    expect(reload).toHaveBeenCalledTimes(1);
  });

  it('says when the answers could not be sent and keeps them for another try', async () => {
    await resume(questionnaireDraft({ page: 4, answers: { '11': 3, '12': null, '21': 0 } }));

    await press('Submit answers');
    http.expectOne(SUBMIT).flush(null, { status: 0, statusText: 'Unknown Error' });
    await fixture.whenStable();

    expect(text(page().querySelector('.failure-text'))).toBe(
      'The portal cannot be reached. Check your network connection and try again.',
    );
    expect(page().querySelector('.reload')).toBeNull();
    expect(stored().answers).toEqual({ '11': 3, '12': null, '21': 0 });

    await press('Submit answers');
    http.expectOne(SUBMIT).flush({ state: 'COMPLETED' }, { status: 201, statusText: 'Created' });
    await fixture.whenStable();
    expect(page().querySelector('.failure')).toBeNull();
  });

  it('counts per category how many questions are answered and how many with "I don\'t know"', () => {
    const summary = summaryOf(
      stepsOf(twoCategoryQuestionnaire()),
      questionnaireDraft({ answers: { '11': null, '12': null } }),
    );

    expect(summary.map(summaryText)).toEqual([
      `2 of 2 answered, 2 with "I don't know"`,
      '0 of 1 answered',
    ]);
  });
});
