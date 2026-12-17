import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { buttonOf, choose, text, toast } from '@common/testing/dom';
import {
  agileAccess,
  agileCategory,
  agileModel,
  agileQuestion,
  departmentHeadAccess,
} from '../testing/fixtures';
import { AgileAdminQuestionnaire } from './agile-admin-questionnaire';
import { AgileCategoryDialog, AgileCategoryDialogData } from './agile-category-dialog';
import { AgileConfirmDialog, AgileConfirmDialogData } from './agile-confirm-dialog';
import { AgileAccess, AgileModel } from './agile-models';
import { AgileQuestionDialog, AgileQuestionDialogData } from './agile-question-dialog';
import { AGILE_VIEW_AS_KEY } from './agile-viewer';
import { AgileWordingDialog, AgileWordingDialogData } from './agile-wording-dialog';

const backlog = () =>
  agileQuestion({
    id: 102,
    code: 'Q11',
    title: 'Does the team refine its backlog?',
    shortTitle: 'Backlog refinement',
    position: 2,
    teamControlled: false,
    active: false,
    variants: 2,
  });
const questionnaire = () =>
  agileModel({
    categories: [
      agileCategory({
        id: 2,
        code: 'AR',
        name: 'Adaptability & Responsiveness to Change',
        description: null,
        position: 2,
        active: false,
        questions: [],
      }),
      agileCategory({
        questions: [backlog(), agileQuestion({ variants: 1, shortTitle: null })],
      }),
    ],
  });

describe('AgileAdminQuestionnaire', () => {
  let fixture: ComponentFixture<AgileAdminQuestionnaire>;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      imports: [AgileAdminQuestionnaire],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileAdminQuestionnaire);
  });

  afterEach(() => {
    TestBed.inject(Dialog).closeAll();
    http.verify();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const categories = () => [...page().querySelectorAll<HTMLElement>('section.category')];
  const category = (name: string) =>
    categories().find((section) => text(section.querySelector('h2')).endsWith(name))!;
  const rows = (section: HTMLElement) => [
    ...section.querySelectorAll<HTMLElement>('tbody tr.question'),
  ];
  const cells = (row: HTMLElement) => [...row.querySelectorAll('td')].map(text);
  const dialogClosing = (...results: unknown[]) => {
    const open = vi.spyOn(TestBed.inject(Dialog), 'open');
    results.forEach((result) =>
      open.mockReturnValueOnce({ closed: of(result) } as unknown as DialogRef<unknown>),
    );
    return open;
  };

  async function load(model: AgileModel = questionnaire(), access: AgileAccess = agileAccess()) {
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/agile/access' }).flush(access);
    http.expectOne({ method: 'GET', url: '/api/agile/model' }).flush(model);
    await fixture.whenStable();
  }

  async function reloaded(model: AgileModel = questionnaire()) {
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/agile/model' }).flush(model);
    await fixture.whenStable();
  }

  it('lists the categories in their order with their questions and says that questions keep their identity', async () => {
    await load();

    expect(text(page().querySelector('h2'))).toBe('Questionnaire');
    expect(text(page().querySelector('.questionnaire .summary'))).toBe(
      '2 categories, 2 questions · 1 active category with 1 question asked',
    );
    expect(text(page().querySelector('.identity'))).toBe(
      'Questions keep their identity: a new wording, a wording of a department or another position leaves the code and the question the same, so the results of earlier assessments and of every department stay comparable. A question that has answers cannot be deleted; make it inactive instead.',
    );
    expect(categories().map((section) => text(section.querySelector('h2')))).toEqual([
      '1. Value Delivery',
      '2. Adaptability & Responsiveness to Change',
    ]);
    const delivery = category('Value Delivery');
    expect(text(delivery.querySelector('.code'))).toBe('VD');
    expect(text(delivery.querySelector('.chip'))).toBe('Active');
    expect(text(delivery.querySelector('.list-title .summary'))).toBe('2 questions');
    expect(text(delivery.querySelector('.description'))).toBe(
      'How the team delivers value to its users.',
    );
    expect([...delivery.querySelectorAll('thead th')].map(text)).toEqual([
      '#',
      'Code',
      'Question',
      'Team controlled',
      'Active',
      'Department wordings',
      'Actions',
    ]);
    expect(rows(delivery).map(cells)).toEqual([
      [
        '1',
        'Q10',
        'How often does the team deliver working software?',
        'Yes',
        'Active',
        '1 department',
        'Edit Department wording Delete',
      ],
      [
        '2',
        'Q11',
        'Does the team refine its backlog? Short: Backlog refinement',
        'No',
        'Inactive',
        '2 departments',
        'Edit Department wording Delete',
      ],
    ]);
    expect(rows(delivery)[1].classList).toContain('inactive');

    const adaptability = category('Adaptability & Responsiveness to Change');
    expect(adaptability.classList).toContain('inactive');
    expect(text(adaptability.querySelector('.chip'))).toBe('Inactive');
    expect(text(adaptability.querySelector('.list-title .summary'))).toBe('0 questions');
    expect(text(adaptability.querySelector('.no-questions'))).toBe(
      'No questions in this category yet.',
    );
    expect(adaptability.querySelector('.description')).toBeNull();
    expect(page().querySelector('.read-only')).toBeNull();
  });

  it('says that there are no categories yet', async () => {
    await load(agileModel({ categories: [] }));
    const open = dialogClosing(undefined);

    expect(text(page().querySelector('.empty-state h3'))).toBe('No categories yet');
    expect(text(page().querySelector('.empty-state p'))).toBe(
      'Add the maturity categories first, then the questions of each of them.',
    );
    expect(categories()).toEqual([]);

    buttonOf(page().querySelector('.empty-state')!, 'Add category').click();

    expect(open.mock.calls[0][0]).toBe(AgileCategoryDialog);
    expect((open.mock.calls[0][1]?.data as AgileCategoryDialogData).position).toBe(1);
  });

  it('adds a category at the next position and shows the questionnaire as it is now', async () => {
    await load();
    const saved = agileCategory({ id: 9, code: 'FL', name: 'Flow', position: 3, questions: [] });
    const open = dialogClosing(saved);

    buttonOf(page(), 'Add category').click();

    expect(open.mock.calls[0][0]).toBe(AgileCategoryDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      category: null,
      position: 3,
      reloaded: expect.any(Function),
    });
    const model = questionnaire();
    await reloaded({ ...model, categories: [...model.categories, saved] });

    expect(text(toast())).toContain('Category added: FL Flow.');
    expect(categories().map((section) => text(section.querySelector('h2')))).toEqual([
      '1. Value Delivery',
      '2. Adaptability & Responsiveness to Change',
      '3. Flow',
    ]);
  });

  it('edits a category and shows what the dialog loaded on the way, also when it closes unsaved', async () => {
    await load();
    const open = dialogClosing(undefined);

    buttonOf(page(), 'Edit the category Value Delivery').click();
    const data = open.mock.calls[0][1]?.data as AgileCategoryDialogData;
    expect(data.category?.code).toBe('VD');
    expect(data.category?.questions.map((question) => question.code)).toEqual(['Q10', 'Q11']);
    data.reloaded?.(
      agileModel({ categories: [agileCategory({ name: 'Delivery of value', questions: [] })] }),
    );
    await fixture.whenStable();

    expect(categories().map((section) => text(section.querySelector('h2')))).toEqual([
      '1. Delivery of value',
    ]);
    expect(toast()).toBeNull();
  });

  it('adds a question to a category and edits one, with the levels of the model', async () => {
    await load();
    const added = agileQuestion({ id: 103, code: 'Q12', title: 'Is the work visible?' });
    const open = dialogClosing(added, agileQuestion({ title: 'How often is software delivered?' }));

    buttonOf(page(), 'Add a question to Value Delivery').click();

    expect(open.mock.calls[0][0]).toBe(AgileQuestionDialog);
    const data = open.mock.calls[0][1]?.data as AgileQuestionDialogData;
    expect(data.question).toBeNull();
    expect(data.categoryId).toBe(1);
    expect(data.categories.map((entry) => entry.code)).toEqual(['VD', 'AR']);
    expect(data.levels).toEqual(agileModel().levels);
    await reloaded();
    expect(text(toast())).toContain('Question added: Q12 Is the work visible?');

    buttonOf(page(), 'Edit the question Q11').click();

    const edited = open.mock.calls[1][1]?.data as AgileQuestionDialogData;
    expect(edited.question).toEqual(backlog());
    expect(edited.categoryId).toBe(1);
    await reloaded();
    expect(text(toast())).toContain('Question saved: Q10 How often is software delivered?');
  });

  it('opens the wording of a department of a question and says what changed', async () => {
    await load();
    const open = dialogClosing(
      { department: 'Custody', removed: false },
      { department: 'Fund Services', removed: true },
    );

    buttonOf(page(), 'Department wording of the question Q10').click();

    expect(open.mock.calls[0][0]).toBe(AgileWordingDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      question: agileQuestion({ variants: 1, shortTitle: null }),
      levels: agileModel().levels,
    } satisfies AgileWordingDialogData);
    await reloaded();
    expect(text(toast())).toContain('Custody reads its own wording of Q10 now.');
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());

    buttonOf(page(), 'Department wording of the question Q11').click();
    await reloaded();

    expect(text(toast())).toContain('Fund Services reads the common wording of Q11 again.');
  });

  it('asks before a question or a category is deleted and deletes it', async () => {
    await load();
    const open = dialogClosing(true, true);

    buttonOf(page(), 'Delete the question Q11').click();

    expect(open.mock.calls[0][0]).toBe(AgileConfirmDialog);
    const question = open.mock.calls[0][1]?.data as AgileConfirmDialogData;
    expect(question).toEqual({
      title: 'Delete the question Q11?',
      message:
        '"Does the team refine its backlog?" is deleted from the questionnaire, with the wordings of the departments. A question that has answers cannot be deleted; make it inactive instead, so that earlier results stay as they are.',
      confirmLabel: 'Delete question',
      keepLabel: 'Keep it',
      danger: true,
      run: expect.any(Function),
    });
    question.run().subscribe();
    http.expectOne({ method: 'DELETE', url: '/api/agile/questions/102' }).flush(null);
    await reloaded();
    expect(text(toast())).toContain('Question Q11 deleted.');

    buttonOf(page(), 'Delete the category Adaptability & Responsiveness to Change').click();

    const deleted = open.mock.calls[1][1]?.data as AgileConfirmDialogData;
    expect(deleted.title).toBe('Delete the category AR?');
    expect(deleted.confirmLabel).toBe('Delete category');
    deleted.run().subscribe();
    http.expectOne({ method: 'DELETE', url: '/api/agile/categories/2' }).flush(null);
    await reloaded();
    expect(text(toast())).toContain('Category AR Adaptability & Responsiveness to Change deleted.');
  });

  it('shows why the server keeps a category and leaves the questionnaire as it is', async () => {
    await load();

    buttonOf(page(), 'Delete the category Value Delivery').click();
    await fixture.whenStable();
    const dialog = document.querySelector<HTMLElement>('ov-agile-confirm-dialog')!;
    expect(text(dialog.querySelector('h2'))).toBe('Delete the category VD?');

    buttonOf(dialog, 'Delete category').click();
    http
      .expectOne({ method: 'DELETE', url: '/api/agile/categories/1' })
      .flush(
        { detail: 'The category has questions; move or delete them first.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();
    TestBed.tick();

    expect(text(dialog.querySelector('.banner[role=alert]'))).toBe(
      'The category has questions; move or delete them first.',
    );
    expect(toast()).toBeNull();
    http.expectNone('/api/agile/model');
  });

  it('shows the questionnaire to who may not configure and opens no dialog', async () => {
    await load(questionnaire(), departmentHeadAccess({ viewingAs: null, people: [] }));
    const open = dialogClosing(undefined);

    expect(text(page().querySelector('.read-only'))).toBe(
      'You see the questionnaire but cannot change it. You need the permission Configure Agile COE.',
    );
    const buttons = [
      buttonOf(page(), 'Add category'),
      buttonOf(page(), 'Add a question to Value Delivery'),
      buttonOf(page(), 'Edit the category Value Delivery'),
      buttonOf(page(), 'Delete the category Value Delivery'),
      buttonOf(page(), 'Edit the question Q10'),
      buttonOf(page(), 'Department wording of the question Q10'),
      buttonOf(page(), 'Delete the question Q10'),
    ];
    expect(buttons.map((button) => button.disabled)).toEqual(Array(7).fill(true));
    expect(buttons[0].getAttribute('title')).toBe('You need the permission Configure Agile COE.');

    buttons.forEach((button) => button.click());

    expect(open).not.toHaveBeenCalled();
    expect(rows(category('Value Delivery'))).toHaveLength(2);
  });

  it('lets nothing be changed before it is known what the user may do', async () => {
    fixture.detectChanges();
    http.expectOne('/api/agile/model').flush(questionnaire());
    const access = http.expectOne('/api/agile/access');
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();

    expect(page().querySelector('ov-loading')).not.toBeNull();
    expect(page().querySelector('.read-only')).toBeNull();
    expect(buttonOf(page(), 'Edit the question Q10').disabled).toBe(true);

    access.flush(agileAccess());
    await fixture.whenStable();

    expect(page().querySelector('ov-loading')).toBeNull();
    expect(buttonOf(page(), 'Edit the question Q10').disabled).toBe(false);
  });

  it('says when the roles of the user could not be read and keeps everything locked until they are', async () => {
    fixture.detectChanges();
    http.expectOne('/api/agile/model').flush(questionnaire());
    http
      .expectOne('/api/agile/access')
      .flush(
        { detail: 'The database is not reachable.' },
        { status: 502, statusText: 'Bad Gateway' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('.access-error .banner-text'))).toBe(
      'Your roles in Agile COE could not be loaded. The database is not reachable.',
    );
    expect(text(page().querySelector('.access-error .detail'))).toBe(
      'Nothing can be changed until they are known.',
    );
    expect(categories()).toHaveLength(2);
    expect(buttonOf(page(), 'Edit the question Q10').disabled).toBe(true);

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    await fixture.whenStable();

    expect(page().querySelector('.access-error')).toBeNull();
    expect(buttonOf(page(), 'Edit the question Q10').disabled).toBe(false);
  });

  it('lets the administrator view the questionnaire as a person', async () => {
    await load();

    choose(page().querySelector<HTMLSelectElement>('ov-agile-view-as select')!, 'ann.lee@bbh.com');
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(departmentHeadAccess());
    await fixture.whenStable();

    http.expectNone('/api/agile/model');
    expect(text(page().querySelector('.read-only'))).toContain(
      'You need the permission Configure Agile COE.',
    );
    expect(buttonOf(page(), 'Add category').disabled).toBe(true);
  });

  it('says why the questionnaire could not be read and reads it again on request', async () => {
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    http
      .expectOne('/api/agile/model')
      .flush(
        { detail: 'The database is not reachable.' },
        { status: 502, statusText: 'Bad Gateway' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toBe(
      'The questionnaire could not be loaded. The database is not reachable.',
    );
    expect(page().querySelector('.questionnaire .summary')).toBeNull();
    expect(buttonOf(page(), 'Add category').disabled).toBe(true);

    buttonOf(page(), 'Try again').click();
    await reloaded();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(categories()).toHaveLength(2);
  });
});
