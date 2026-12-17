import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { buttonOf, text } from '@common/testing/dom';
import {
  agileProductDashboard,
  completedAssessment,
  questionnaire,
  twoCategoryQuestionnaire,
} from '../testing/fixtures';
import { AgileProductDashboard, Questionnaire } from './agile-models';
import {
  AgileProductQuestionnaire,
  WORDING_NOTE,
  levelName,
  openText,
  scaleText,
  wordingText,
} from './agile-product-questionnaire';
import {
  AGILE_VIEW_AS_KEY,
  AgileViewer,
  VIEW_AS_HEADER,
  agileViewAsInterceptor,
} from './agile-viewer';

const PREVIEW = '/api/agile/products/1/questionnaire';
const TOKEN = 'tok-5f2c9a7e41d84b0c93e6a1b2c3d4e5f6';

const preview = (overrides: Partial<Questionnaire> = {}) =>
  twoCategoryQuestionnaire({ token: null, state: 'PREVIEW', ...overrides });

describe('AgileProductQuestionnaire', () => {
  let fixture: ComponentFixture<AgileProductQuestionnaire>;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([agileViewAsInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileProductQuestionnaire);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const panels = () => [...page().querySelectorAll<HTMLElement>('ov-panel')];

  async function arrive() {
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  }

  async function show(dashboard: AgileProductDashboard = agileProductDashboard()) {
    fixture.componentRef.setInput('dashboard', dashboard);
    fixture.detectChanges();
    await arrive();
  }

  async function load(
    dashboard: AgileProductDashboard = agileProductDashboard(),
    answer: Questionnaire = preview(),
  ) {
    await show(dashboard);
    http.expectOne(PREVIEW).flush(answer);
    await fixture.whenStable();
  }

  it('lists the categories of the questionnaire with their number of questions', async () => {
    await show();
    expect(page().querySelector('ov-loading')).not.toBeNull();
    http.expectOne(PREVIEW).flush(preview());
    await fixture.whenStable();

    expect(text(page().querySelector('.preview h2'))).toBe('Questionnaire');
    expect(text(page().querySelector('.size'))).toBe('2 categories · 3 questions');
    expect(text(page().querySelector('.state'))).toBe(
      'The questionnaire is open for responses until 18 Nov 2026.',
    );
    expect(
      panels().map((panel) => [
        text(panel.querySelector('.category-name')),
        text(panel.querySelector('.panel-description')),
      ]),
    ).toEqual([
      ['Value Delivery', '2 questions'],
      ['Team Empowerment', '1 question'],
    ]);
    expect(page().querySelector('.question-list')).toBeNull();
  });

  it('says that the wording can differ per department while the questions stay comparable', async () => {
    await load();

    const wording = page().querySelector('.wording')!;
    expect(text(wording.querySelector('p'))).toBe(WORDING_NOTE);
    expect(text(wording.querySelector('.wording-of'))).toBe(
      'Shown in the wording of Corporate Technology, as the team of CertScanner sees it.',
    );
    expect(page().querySelector('.wording')?.getAttribute('role')).toBe('note');
    expect(text(page().querySelector('.scale'))).toBe(scaleText(preview()));
  });

  it('opens a category to the questions and the answers in the wording of the department', async () => {
    await load();

    const header = panels()[0].querySelector<HTMLButtonElement>('button.accordion-button')!;
    expect(header.getAttribute('aria-expanded')).toBe('false');
    header.click();
    await fixture.whenStable();

    expect(header.getAttribute('aria-expanded')).toBe('true');
    const shown = panels()[0];
    expect(text(shown.querySelector('.description'))).toBe(
      'How the team delivers value to its users.',
    );
    expect(shown.querySelector('ol.question-list')?.getAttribute('start')).toBe('1');
    const questions = [...shown.querySelectorAll<HTMLElement>('li.question')];
    expect(questions.map((question) => text(question.querySelector('.title')))).toEqual([
      'How often does the team deliver working software?',
      'How does the team learn what its users need?',
    ]);
    expect(text(questions[0].querySelector('.code'))).toBe('Q10');
    expect(text(questions[1].querySelector('.help'))).toBe('Think of the last three months.');
    expect([...questions[0].querySelectorAll('.levels li')].map(text)).toEqual([
      '0 · Non-existent No regular delivery',
      '1 · Just started Delivery a few times a year',
      '2 · Defined Delivery every quarter',
      '3 · Maturing Delivery every month',
      '4 · Seasoned Delivery every sprint or more often',
      "Not counted I don't know",
    ]);

    panels()[1].querySelector<HTMLButtonElement>('button.accordion-button')!.click();
    await fixture.whenStable();
    expect(panels()[1].querySelector('ol.question-list')?.getAttribute('start')).toBe('3');
  });

  it('offers the own questionnaire of the user while it is not completed', async () => {
    await load(agileProductDashboard({ myQuestionnaire: { token: TOKEN, completed: false } }));

    expect(text(page().querySelector('.mine-text'))).toBe(
      'You are invited to answer the questionnaire of this assessment.',
    );
    const link = page().querySelector<HTMLAnchorElement>('a.open-mine')!;
    expect(text(link)).toBe('Open my questionnaire');
    expect(link.getAttribute('href')).toBe(`/agile/questionnaire/${TOKEN}`);
  });

  it('thanks the user who completed the questionnaire instead of offering it again', async () => {
    await load(agileProductDashboard({ myQuestionnaire: { token: TOKEN, completed: true } }));

    expect(page().querySelector('a.open-mine')).toBeNull();
    expect(page().querySelector('.mine')?.classList).toContain('done');
    expect(text(page().querySelector('.mine-text'))).toBe(
      'You completed the questionnaire of this assessment. Your answers were recorded anonymously. Thank you.',
    );
  });

  it('has nothing to open for a user who is not invited', async () => {
    await load();

    expect(page().querySelector('.mine')).toBeNull();
  });

  it('says that the questionnaire is not open outside an assessment in progress', async () => {
    await load(
      agileProductDashboard({ status: 'COMPLETED', current: completedAssessment() }),
      preview({ dueOn: null }),
    );

    expect(text(page().querySelector('.state'))).toBe(
      'The questionnaire is not open for responses: it opens when an assessment of the product is started and closes when its report is requested.',
    );
  });

  it('says that a category has no question yet', async () => {
    await load(agileProductDashboard(), preview({ categories: [] }));

    expect(text(page().querySelector('.categories .empty'))).toBe(
      'The questionnaire has no active question yet.',
    );
  });

  it('says when the questionnaire cannot be read and reads it again on request', async () => {
    await show();
    http.expectOne(PREVIEW).flush(null, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toContain(
      'The questionnaire could not be loaded.',
    );
    buttonOf(page(), 'Try again').click();
    await arrive();
    http.expectOne(PREVIEW).flush(preview());
    await fixture.whenStable();
    expect(panels()).toHaveLength(2);
  });

  it('reads the wording again for the person the administrator views Agile COE as', async () => {
    await load();

    TestBed.inject(AgileViewer).view('ann.lee@bbh.com');
    await arrive();

    const again = http.expectOne(PREVIEW);
    expect(again.request.headers.get(VIEW_AS_HEADER)).toBe('ann.lee@bbh.com');
    again.flush(preview());
    await fixture.whenStable();
  });

  it('reads the wording once per product, not on every reading of the product', async () => {
    await load();

    fixture.componentRef.setInput('dashboard', agileProductDashboard());
    await arrive();

    http.expectNone(PREVIEW);
  });

  it('names the wording, the state, the scale and the levels in words', () => {
    const noDepartment = agileProductDashboard({
      product: { ...agileProductDashboard().product, departmentName: null, departmentId: null },
    });

    expect(wordingText(noDepartment)).toBe(
      'Shown in the common wording: CertScanner belongs to no department.',
    );
    expect(openText(agileProductDashboard(), preview({ dueOn: null }))).toBe(
      'The questionnaire is open for responses until 18 Nov 2026.',
    );
    expect(
      openText(
        agileProductDashboard({ current: { ...agileProductDashboard().current!, dueOn: null } }),
        preview({ dueOn: null }),
      ),
    ).toBe('The questionnaire is open for responses.');
    expect(scaleText(questionnaire())).toBe(
      `Every question is answered with one of five answers, from Non-existent (0) to Seasoned (4), or with "I don't know". Before the categories, each person says what their role is, which results they would like to see, how happy they are with the way of working of the team (1 to 5) and where the team could use support. The answers are anonymous.`,
    );
    expect(scaleText(questionnaire({ levels: [] }))).toContain('on a five-point scale');
    expect(levelName(questionnaire(), 2)).toBe('2 · Defined');
    expect(levelName(questionnaire({ levels: [] }), 2)).toBe('2');
  });
});
