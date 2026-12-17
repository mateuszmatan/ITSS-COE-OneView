import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, text } from '@common/testing/dom';
import {
  agileModel,
  agileProductDashboard,
  assessmentView,
  completedAssessment,
  maturityResults,
} from '../testing/fixtures';
import { AgilePermission, AgileProductDashboard, MaturityResults } from './agile-models';
import {
  AgileProductResults,
  LEVEL_LABELS,
  answerCount,
  changeText,
  distributionRows,
  levelLegend,
  previousText,
  radarAxes,
  satisfactionRows,
  scoreWidth,
  unknownText,
} from './agile-product-results';

const RESULTS = '/api/agile/assessments/40/results';
const requested = (permissions?: AgilePermission[]) =>
  agileProductDashboard({
    status: 'REPORT_REQUESTED',
    current: assessmentView({
      stage: 'REPORT_REQUESTED',
      status: 'REPORT_REQUESTED',
      thresholdReached: true,
      responded: 7,
      participationRate: 70,
      reportRequestedAt: '2026-11-12T08:00:00Z',
      resultsVisible: true,
      overallScore: 2.21,
      overallLabel: 'Defined',
      satisfaction: 3.4,
    }),
    ...(permissions ? { permissions } : {}),
  });
const COACH: AgilePermission[] = ['VIEW_PRODUCT', 'VIEW_RESULTS', 'REVIEW_ASSESSMENT'];

const withQuestions = (): MaturityResults => {
  const results = maturityResults();
  const [first, ...rest] = results.categories;
  return {
    ...results,
    categories: [
      {
        ...first,
        previousAverage: 2.4,
        unknownShare: 30,
        uncertain: true,
        questions: [
          {
            questionId: 101,
            code: 'Q10',
            title: 'How often does the team deliver working software?',
            shortTitle: 'Delivery cadence',
            average: 3.2,
            label: 'Maturing',
            unknownShare: 30,
            uncertain: true,
            counts: [0, 0, 1, 3, 1, 2],
          },
          {
            questionId: 102,
            code: 'Q11',
            title: 'Releases',
            shortTitle: null,
            average: null,
            label: null,
            unknownShare: 0,
            uncertain: false,
            counts: [0, 0, 0, 0, 0, 0],
          },
        ],
      },
      { ...rest[0], previousAverage: 2.3 },
      ...rest.slice(1),
    ],
    previous: {
      assessmentId: 31,
      completedAt: '2026-05-20T16:00:00Z',
      overall: 2.61,
      overallLabel: 'Defined',
    },
  };
};

describe('AgileProductResults', () => {
  let fixture: ComponentFixture<AgileProductResults>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileProductResults);
  });

  afterEach(() => http.verify());

  const page = () => fixture.nativeElement as HTMLElement;
  const tableRows = (selector: string) =>
    [...page().querySelectorAll<HTMLElement>(`${selector} tbody tr`)].map((row) =>
      [...row.querySelectorAll('th, td')].map(text),
    );

  function show(
    dashboard: AgileProductDashboard = requested(),
    inputs: Record<string, unknown> = {},
  ) {
    fixture.componentRef.setInput('dashboard', dashboard);
    for (const [name, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(name, value);
    }
    fixture.detectChanges();
  }

  async function arrive() {
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  }

  async function load(
    results: MaturityResults = maturityResults(),
    dashboard?: AgileProductDashboard,
    inputs: Record<string, unknown> = { model: agileModel() },
  ) {
    show(dashboard, inputs);
    await arrive();
    http.expectOne(RESULTS).flush(results);
    await fixture.whenStable();
  }

  it('keeps the results locked while the questionnaire is open, even with the threshold reached', async () => {
    show(
      agileProductDashboard({
        current: assessmentView({ thresholdReached: true, responded: 7, participationRate: 70 }),
        status: 'READY_FOR_REVIEW',
      }),
    );
    await arrive();

    http.expectNone(RESULTS);
    expect(text(page().querySelector('h2'))).toBe('Maturity results');
    expect(text(page().querySelector('.results-locked'))).toBe(
      "Results are shown once the report is requested. Requesting the report closes the questionnaire, so nobody can work out one person's answers from changes in the results.",
    );
  });

  it('says why the results are not shown without the permission or before the start', async () => {
    show(agileProductDashboard({ permissions: ['VIEW_PRODUCT'] }));
    await arrive();
    expect(text(page().querySelector('.results-locked'))).toBe(
      'You need the permission View results for CertScanner.',
    );

    show(agileProductDashboard({ current: assessmentView({ stage: 'REQUESTED' }) }));
    await arrive();
    expect(text(page().querySelector('.results-locked'))).toBe(
      'CertScanner has no results yet: the questionnaire opens when an assessment is started.',
    );
    http.expectNone(RESULTS);
  });

  it('shows the answer of the portal as the locked state when it refuses', async () => {
    show();
    await arrive();
    http.expectOne(RESULTS).flush(
      {
        detail:
          'Results are shown once at least 70% of the invited people have responded. This protects the anonymity of early respondents.',
      },
      { status: 409, statusText: 'Conflict' },
    );
    await fixture.whenStable();

    expect(text(page().querySelector('.results-locked'))).toContain('Results are shown once');
    expect(page().querySelector('ov-load-error')).toBeNull();
  });

  it('says what went wrong otherwise and reads again', async () => {
    show();
    await arrive();
    http.expectOne(RESULTS).flush({ detail: 'Broken' }, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error'))).toContain(
      'The maturity results could not be loaded. Broken',
    );
    buttonOf(page(), 'Try again').click();
    await arrive();
    http.expectOne(RESULTS).flush(maturityResults());
    await fixture.whenStable();
    expect(page().querySelector('.overall')).not.toBeNull();
  });

  it('marks results as preliminary and shows the overall maturity with the level legend', async () => {
    await load();

    const overall = page().querySelector<HTMLElement>('.overall')!;
    expect(text(overall.querySelector('h2'))).toBe('Maturity results Preliminary');
    expect(text(overall.querySelector('.responses'))).toBe('5 of 10 invited people responded');
    expect(text(overall.querySelector('.preliminary-note'))).toBe(
      'Preliminary: the report is not final until an agile coach uploads it; the figures come from the responses collected when the report was requested.',
    );
    expect(text(overall.querySelector('.overall-score'))).toBe('2.21');
    expect(text(overall.querySelector('.overall-label'))).toBe('Defined');
    expect(
      [...overall.querySelectorAll('.levels li')].map((entry) => [
        text(entry.querySelector('strong')),
        text(entry.querySelector('.detail')),
      ]),
    ).toEqual([
      ['0 Non-existent', 'Not started.'],
      ['1 Just started', 'First practices.'],
      ['2 Defined', 'A process is in place.'],
      ['3 Maturing', 'The process is measured.'],
      ['4 Seasoned', 'The team improves itself.'],
    ]);
    expect(overall.querySelector('.levels li .swatch')?.className).toBe('swatch level-0');
  });

  it('drops the preliminary mark once the assessment is completed', async () => {
    show(agileProductDashboard({ current: completedAssessment({ id: 40 }) }));
    await arrive();
    http.expectOne(RESULTS).flush(maturityResults({ preliminary: false }));
    await fixture.whenStable();

    expect(page().querySelector('.overall .chip')).toBeNull();
    expect(page().querySelector('.preliminary-note')).toBeNull();
  });

  it('draws the categories on a radar with the previous assessment as second series', async () => {
    await load(withQuestions());

    const radar = page().querySelector<HTMLElement>('.radar ov-radar-chart')!;
    expect([...radar.querySelectorAll('.legend span')].map(text)).toEqual([
      'This assessment',
      'Previous assessment',
    ]);
    expect(radar.querySelector('polygon.comparison')).not.toBeNull();
    expect(text(page().querySelector('.previous'))).toBe(
      'Previous assessment, completed on 20 May 2026: 2.61 Defined',
    );
  });

  it('says when there is nothing to compare with', async () => {
    await load();

    expect(page().querySelector('.radar polygon.comparison')).toBeNull();
    expect(text(page().querySelector('.radar .hint'))).toBe(
      'There is no earlier assessment to compare with.',
    );
  });

  it('lists the categories with average, level, uncertainty and change against the previous assessment', async () => {
    await load(withQuestions());

    expect(tableRows('.categories').slice(0, 3)).toEqual([
      ['Value Delivery', '2.60', 'Defined', '30%', '2.40', '+0.20'],
      ['Adaptability & Responsiveness to Change', '2.10', 'Defined', '10%', '2.30', '−0.20'],
      ['Team Empowerment', '3.05', 'Defined', '10%', '–', '–'],
    ]);
    const marked = page().querySelector<HTMLElement>('.categories tbody tr .chip.danger')!;
    expect(text(marked)).toBe('30%');
    expect(page().querySelector('.categories tbody tr .change')?.className).toContain('up');
  });

  it('marks as uncertain what the portal says is uncertain, with the limit the portal answers', async () => {
    const results = withQuestions();
    await load({
      ...results,
      uncertainPercent: 40,
      categories: results.categories.map((category) => ({
        ...category,
        uncertain: false,
        questions: category.questions.map((question) => ({ ...question, uncertain: false })),
      })),
    });

    expect(page().querySelector('.chip.danger')).toBeNull();
    expect(text(page().querySelector('.categories .hint'))).toContain(
      'Shares of "I don\'t know" from 40% are marked',
    );
  });

  it('shows every question on a bar of 0 to 4 and marks a high share of "I don\'t know"', async () => {
    await load(withQuestions());

    const group = page().querySelector<HTMLElement>('.question-group')!;
    expect(text(group.querySelector('h3'))).toBe('Value Delivery 2.60 Defined');
    expect(
      [...group.querySelectorAll('tbody tr')].map((row) =>
        [...row.querySelectorAll('td')].map(text),
      ),
    ).toEqual([
      [
        'Delivery cadence How often does the team deliver working software?',
        '3.20',
        'Maturing',
        '30%',
        '7',
      ],
      ['Releases', '–', '–', '0%', '0'],
    ]);
    const bars = [...group.querySelectorAll<HTMLElement>('.bar i')];
    expect(bars[0].style.width).toBe('80%');
    expect(bars[0].className).toBe('level-3');
    expect(bars[1].style.width).toBe('0%');
    expect(text(group.querySelector('td.unknown.high .chip.danger'))).toBe('30%');
    expect(text(page().querySelector('.categories .hint'))).toContain(
      'Shares of "I don\'t know" from 25% are marked',
    );
  });

  it('distributes the questions over the five levels and counts the "I don\'t know" answers', async () => {
    await load();

    expect(tableRows('.distribution')).toEqual([
      ['0 Non-existent', '', '0 questions'],
      ['1 Just started', '', '1 question'],
      ['2 Defined', '', '4 questions'],
      ['3 Maturing', '', '1 question'],
      ['4 Seasoned', '', '0 questions'],
    ]);
    expect(text(page().querySelector('.unknown-total'))).toBe(
      '3 answers of 30 were "I don\'t know" (10%).',
    );
  });

  it('shows the satisfaction with its distribution and the support topics', async () => {
    await load();

    expect(text(page().querySelector('.satisfaction-score'))).toBe('3.40');
    expect(tableRows('.satisfaction table[aria-label="Satisfaction answers"]')).toEqual([
      ['1 of 5', '', '0 answers'],
      ['2 of 5', '', '1 answer'],
      ['3 of 5', '', '1 answer'],
      ['4 of 5', '', '2 answers'],
      ['5 of 5', '', '1 answer'],
    ]);
    expect(tableRows('.topics')).toEqual([['Testing', '2 mentions', '40%']]);
  });

  it('says when nobody asked for support', async () => {
    await load(maturityResults({ supportTopics: [] }));

    expect(text(page().querySelector('.no-topics'))).toBe('Nobody asked for support on a topic.');
  });

  it('shows the anonymous comments and support requests to the coach only', async () => {
    await load(maturityResults(), requested(COACH));

    const coach = page().querySelector<HTMLElement>('.coach')!;
    expect(text(coach.querySelector('h2'))).toBe('Comments and support requests');
    expect([...coach.querySelectorAll('.comments li')].map(text)).toEqual([
      'Value Delivery Releases take too long.',
    ]);
    expect([...coach.querySelectorAll('.support-texts li')].map(text)).toEqual([
      'More time for test automation.',
    ]);
    expect(page().querySelector('.coach-only')).toBeNull();
  });

  it('shows the texts whenever the answer carries them, since the portal decides who reads them', async () => {
    await load(maturityResults());

    expect([...page().querySelectorAll('.coach .comments li')].map(text)).toEqual([
      'Value Delivery Releases take too long.',
    ]);
    expect(page().querySelector('.coach-only')).toBeNull();
  });

  it('says to the coach that the answer has no texts', async () => {
    await load(maturityResults({ comments: [], supportTexts: [] }), requested(COACH));

    expect([...page().querySelectorAll('.coach .empty')].map(text)).toEqual([
      'No comments.',
      'No support requests.',
    ]);
  });

  it('tells others that the texts are for the coaches', async () => {
    await load(maturityResults({ comments: [], supportTexts: [] }));

    expect(page().querySelector('.coach')).toBeNull();
    expect(text(page().querySelector('.coach-only'))).toBe(
      'The anonymous comments and support requests are shown to agile coaches only.',
    );
  });

  it('reads the results of an earlier assessment when one is shown', async () => {
    show(agileProductDashboard(), { assessment: completedAssessment() });
    await arrive();

    http
      .expectOne('/api/agile/assessments/31/results')
      .flush(maturityResults({ assessmentId: 31, preliminary: false }));
    await fixture.whenStable();
    expect(page().querySelector('.overall .chip')).toBeNull();
  });
});

describe('results helpers', () => {
  it('writes the change against the previous assessment', () => {
    expect(changeText(2.6, 2.4)).toBe('+0.20');
    expect(changeText(2.1, 2.3)).toBe('−0.20');
    expect(changeText(2, 2)).toBe('No change');
    expect(changeText(null, 2)).toBe('–');
    expect(changeText(2, null)).toBe('–');
  });

  it('takes the levels from the model and falls back to the labels of the results', () => {
    expect(levelLegend(agileModel(), maturityResults()).map((entry) => entry.description)).toEqual([
      'Not started.',
      'First practices.',
      'A process is in place.',
      'The process is measured.',
      'The team improves itself.',
    ]);
    expect(levelLegend(null, maturityResults())).toEqual(
      LEVEL_LABELS.map((label, level) => ({ level, label, description: null })),
    );
    expect(levelLegend(null, maturityResults({ distribution: [] }))[4]).toEqual({
      level: 4,
      label: 'Seasoned',
      description: null,
    });
  });

  it('turns the categories into radar axes with the previous averages', () => {
    expect(radarAxes(withQuestions()).slice(0, 2)).toEqual([
      { label: 'Value Delivery', value: 2.6, comparison: 2.4 },
      { label: 'Adaptability & Responsiveness to Change', value: 2.1, comparison: 2.3 },
    ]);
  });

  it('sizes bars and counts answers', () => {
    expect(scoreWidth(2)).toBe(50);
    expect(scoreWidth(5)).toBe(100);
    expect(scoreWidth(null)).toBe(0);
    expect(answerCount(withQuestions().categories[0].questions[0])).toBe(7);
  });

  it('scales the distributions to the largest count', () => {
    expect(distributionRows(maturityResults()).map((row) => row.width)).toEqual([
      0, 25, 100, 25, 0,
    ]);
    expect(satisfactionRows(maturityResults()).map((row) => row.width)).toEqual([
      0, 50, 50, 100, 50,
    ]);
    expect(
      satisfactionRows(maturityResults({ satisfactionDistribution: [0, 0, 0, 0, 0] })).map(
        (row) => row.width,
      ),
    ).toEqual([0, 0, 0, 0, 0]);
  });

  it('counts the "I don\'t know" answers and names the previous assessment', () => {
    expect(unknownText(maturityResults({ unknown: { answers: 0, total: 0, share: 0 } }))).toBe(
      'No answers yet.',
    );
    expect(unknownText(maturityResults({ unknown: { answers: 1, total: 4, share: 25 } }))).toBe(
      '1 answer of 4 were "I don\'t know" (25%).',
    );
    expect(previousText(maturityResults())).toBeNull();
    expect(
      previousText(
        maturityResults({
          previous: { assessmentId: 31, completedAt: null, overall: null, overallLabel: null },
        }),
      ),
    ).toBe('Previous assessment, earlier: –');
  });
});
