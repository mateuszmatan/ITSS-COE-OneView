import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  checkboxOf,
  choose,
  fieldOf,
  inputOf,
  optionsOf,
  selectOf,
  text,
  unexplained,
} from '@common/testing/dom';
import { agileCategory, agileModel, agileQuestion } from '../testing/fixtures';
import { AgileQuestion } from './agile-models';
import { AgileQuestionDialog, AgileQuestionDialogData } from './agile-question-dialog';

const categories = () => [
  agileCategory({ questions: [agileQuestion(), agileQuestion({ id: 102, position: 4 })] }),
  agileCategory({ id: 2, code: 'AR', name: 'Adaptability', position: 2, questions: [] }),
];
const LEVELS = [
  'Level 0 · Non-existent',
  'Level 1 · Just started',
  'Level 2 · Defined',
  'Level 3 · Maturing',
  'Level 4 · Seasoned',
];

describe('AgileQuestionDialog', () => {
  let fixture: ComponentFixture<AgileQuestionDialog>;
  let http: HttpTestingController;
  const close = vi.fn();
  const reloaded = vi.fn();

  async function open(question: AgileQuestion | null, categoryId = 1) {
    TestBed.configureTestingModule({
      imports: [AgileQuestionDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useValue: {
            question,
            categoryId,
            categories: categories(),
            levels: agileModel().levels,
            reloaded,
          } satisfies AgileQuestionDialogData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileQuestionDialog);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
    reloaded.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const alert = () => text(page().querySelector('.banner[role=alert]'));
  const labels = () =>
    [...page().querySelectorAll('ov-form-field ov-label, ov-checkbox label')].map(text);

  async function type(label: string, value: string) {
    const input = inputOf(page(), label);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('asks for the category, code, title, short title, help, the five level texts by their names and the rest', async () => {
    await open(null, 2);

    expect(text(page().querySelector('h2'))).toBe('Add a question to Adaptability');
    expect(labels()).toEqual([
      'Category',
      'Code',
      'Position',
      'Title',
      'Short title',
      "Within the team's control",
      'Help',
      ...LEVELS,
      'Recommendation',
      'Active: asked in the questionnaire',
    ]);
    expect(unexplained(page())).toEqual([]);
    expect(optionsOf(selectOf(page(), 'Category'))).toEqual([
      'VD · Value Delivery',
      'AR · Adaptability',
    ]);
    expect(selectOf(page(), 'Category').selectedIndex).toBe(1);
    expect(inputOf(page(), 'Position').value).toBe('1');
    expect(checkboxOf(page(), 'Active').checked).toBe(true);
    expect(checkboxOf(page(), "Within the team's control").checked).toBe(false);
  });

  it('adds a question with its five level texts, at the next position of the category chosen', async () => {
    await open(null, 2);

    choose(selectOf(page(), 'Category'), 'VD · Value Delivery');
    await fixture.whenStable();
    expect(inputOf(page(), 'Position').value).toBe('5');

    await type('Code', 'Q60');
    await type('Title', 'Does the team review its way of working?');
    await type('Help', ' ');
    for (const [level, label] of LEVELS.entries()) {
      await type(label, ` Text ${level} `);
    }
    checkboxOf(page(), "Within the team's control").click();
    await submit();

    const request = http.expectOne({ method: 'POST', url: '/api/agile/questions' });
    expect(request.request.body).toEqual({
      categoryId: 1,
      code: 'Q60',
      title: 'Does the team review its way of working?',
      shortTitle: null,
      help: null,
      levels: ['Text 0', 'Text 1', 'Text 2', 'Text 3', 'Text 4'],
      recommendation: null,
      teamControlled: true,
      position: 5,
      active: true,
      version: null,
    });
    const saved = agileQuestion({ id: 140, code: 'Q60' });
    request.flush(saved, { status: 201, statusText: 'Created' });

    expect(close).toHaveBeenCalledWith(saved);
  });

  it('needs every level text, and keeps a position chosen by hand', async () => {
    await open(null);

    await type('Position', '2');
    choose(selectOf(page(), 'Category'), 'AR · Adaptability');
    await fixture.whenStable();
    expect(inputOf(page(), 'Position').value).toBe('2');

    await type('Code', 'Q61');
    await type('Title', 'A question');
    await submit();

    expect(LEVELS.map((label) => text(fieldOf(page(), label)!.querySelector('ov-error')))).toEqual([
      'Required',
      'Required',
      'Required',
      'Required',
      'Required',
    ]);
    http.expectNone('/api/agile/questions');
  });

  it('changes a question with the version it was read at and maps the refused level texts', async () => {
    await open(agileQuestion());

    expect(text(page().querySelector('h2'))).toBe('Question Q10');
    expect(inputOf(page(), 'Title').value).toBe(
      'How often does the team deliver working software?',
    );
    expect(inputOf(page(), 'Level 4 · Seasoned').value).toBe('Delivery every sprint or more often');
    expect(inputOf(page(), 'Recommendation').value).toBe('Shorten the release cycle step by step.');
    expect(checkboxOf(page(), "Within the team's control").checked).toBe(true);

    checkboxOf(page(), 'Active').click();
    await type('Short title', 'Cadence');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/agile/questions/101' });
    expect(request.request.body).toMatchObject({
      categoryId: 1,
      code: 'Q10',
      shortTitle: 'Cadence',
      help: 'Think of the last three months.',
      active: false,
      position: 1,
      version: 1,
    });
    request.flush(
      { errors: [{ field: 'levels[2]', message: 'at most 1000 characters' }] },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();

    expect(alert()).toBe('The portal did not accept some values. They are marked in the form.');
    expect(text(fieldOf(page(), 'Level 2 · Defined')!.querySelector('ov-error'))).toBe(
      'at most 1000 characters',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('shows the changes of someone else when the version is stale, and a taken code as it is', async () => {
    await open(agileQuestion());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/questions/101' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    const theirs = agileModel();
    theirs.categories[0] = {
      ...theirs.categories[0],
      questions: [agileQuestion({ title: 'Their title', version: 3 })],
    };
    http.expectOne('/api/agile/model').flush(theirs);
    await fixture.whenStable();

    expect(reloaded).toHaveBeenCalledWith(theirs);
    expect(alert()).toBe(
      'Not saved: someone else changed the question Q10 after you opened it. The form now shows their changes: make your change again, then save.',
    );
    expect(inputOf(page(), 'Title').value).toBe('Their title');

    await type('Code', 'Q11');
    await submit();
    const again = http.expectOne({ method: 'PUT', url: '/api/agile/questions/101' });
    expect(again.request.body.version).toBe(3);
    again.flush(
      { detail: 'Question code Q11 is already used by Planning.' },
      { status: 409, statusText: 'Conflict' },
    );
    http.expectOne('/api/agile/model').flush(theirs);
    await fixture.whenStable();

    expect(alert()).toBe('Not saved: Question code Q11 is already used by Planning.');
  });

  it('says when a new question was refused', async () => {
    await open(null);

    await type('Code', 'Q10');
    await type('Title', 'Again');
    for (const label of LEVELS) {
      await type(label, 'x');
    }
    await submit();
    http
      .expectOne({ method: 'POST', url: '/api/agile/questions' })
      .flush(
        { detail: 'Question code Q10 is already used by Cadence.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(alert()).toBe('Not added: Question code Q10 is already used by Cadence.');
  });
});
