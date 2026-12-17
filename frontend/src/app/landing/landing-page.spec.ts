import { Component } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import {
  CONTEXT_APPLICATION_KEY,
  CONTEXT_DEPARTMENT_KEY,
  OneViewContext,
} from '@common/context/oneview-context';
import { text } from '@common/testing/dom';
import {
  agileSummary,
  monitoringOverview,
  productHealth,
  qualitySummary,
} from '../testing/fixtures';
import { LandingPage, agileFigures, devSecOpsFigures, qualityFigures } from './landing-page';

@Component({ template: '' })
class Blank {}

describe('LandingPage', () => {
  let fixture: ComponentFixture<LandingPage>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [LandingPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: '**', component: Blank }]),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(LandingPage);
  });

  afterEach(() => {
    http.verify();
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const cards = () => [...page().querySelectorAll<HTMLAnchorElement>('a.area-card')];
  const figures = (card: HTMLElement) => [...card.querySelectorAll('.area-figures li')].map(text);
  const payHub = productHealth({
    productId: 2,
    code: 'PAY',
    name: 'PayHub',
    departmentId: 5,
    statusCounts: { UNSTABLE: 1, SUCCESS: 1 },
  });

  const sample = (card: HTMLElement) => text(card.querySelector('.area-sample'));

  async function load(scope = '', quality = qualitySummary(), agile = agileSummary()) {
    fixture.detectChanges();
    http
      .expectOne('/api/monitoring/products')
      .flush(monitoringOverview({ products: [productHealth(), payHub] }));
    http.expectOne(`/api/qa/summary${scope}`).flush(quality);
    http.expectOne(`/api/agile/summary${scope}`).flush(agile);
    await fixture.whenStable();
  }

  it('names OneView and says what it is for', async () => {
    await load();

    expect(text(page().querySelector('h1'))).toBe('ITSS COE OneView');
    expect(text(page().querySelector('.page-description'))).toContain(
      'Choose where you want to go',
    );
  });

  it('has one card for every area, linked to it', async () => {
    await load();

    expect(cards().map((card) => text(card.querySelector('h2')))).toEqual([
      'DevSecOps',
      'QM Metrics',
      'Agile COE',
    ]);
    expect(cards().map((card) => card.getAttribute('href'))).toEqual([
      '/monitoring',
      '/qa',
      '/agile',
    ]);
    expect(cards().every((card) => text(card.querySelector('.area-description')).length > 0)).toBe(
      true,
    );
    expect(cards().map((card) => text(card.querySelector('.area-open')))).toEqual([
      'Open DevSecOps',
      'Open QM Metrics',
      'Open Agile COE',
    ]);
  });

  it('lists the sections of an area that has several', async () => {
    await load();
    const sections = (card: HTMLElement) =>
      [...card.querySelectorAll('.area-sections li')].map(text);

    expect(sections(cards()[0])).toEqual([
      'Pipelines',
      'Self-service',
      'Pipeline Monitoring',
      'OWASP SAMM',
    ]);
    expect(sections(cards()[1])).toEqual([]);
    expect(sections(cards()[2])).toEqual([]);
  });

  it('sums up every area for the whole of BBH', async () => {
    await load();

    expect(text(page().querySelector('.scope-note'))).toBe(
      'The figures on the cards are for the whole of BBH. Choose a business service or an application above to see only theirs.',
    );
    expect(figures(cards()[0])).toEqual(['5 pipelines', '3 passed', '2 failed or with warnings']);
    expect(figures(cards()[1])).toEqual([
      '3 applications take part',
      '68.1% automation coverage',
      '58 open defects',
      '1 not set up',
    ]);
    expect(figures(cards()[2])).toEqual([
      '12 products take part',
      '2.47 average maturity, Defined',
      '5 assessments completed',
      '4 in progress',
      '1 overdue',
      '2 do not take part',
    ]);
  });

  it('labels the figures of QM Metrics as sample data, and only those', async () => {
    await load();

    expect(sample(cards()[1])).toBe(
      'Sample data: these figures are examples, not production metrics.',
    );
    expect(cards()[0].querySelector('.area-sample')).toBeNull();
    expect(cards()[2].querySelector('.area-sample')).toBeNull();
  });

  it('labels the figures of Agile COE as sample data when they count sample products', async () => {
    await load('', qualitySummary(), agileSummary({ sample: true }));

    expect(sample(cards()[2])).toBe(
      'Sample data: these figures are examples, not production metrics.',
    );
    expect(cards()[0].querySelector('.area-sample')).toBeNull();
  });

  it('sums up the chosen business service and shows the chosen application alone', async () => {
    const context = TestBed.inject(OneViewContext);
    context.refresh();
    http.expectOne('/api/departments').flush([
      { id: 3, name: 'Corporate Technology' },
      { id: 5, name: 'Fund Services' },
    ]);
    http.expectOne('/api/products').flush([
      {
        id: 1,
        code: 'CERT',
        name: 'CertScanner',
        departmentId: 3,
        departmentName: 'Corporate Technology',
      },
    ]);
    context.choose(5);
    await load(
      '?departmentId=5',
      qualitySummary({
        applications: 0,
        notSetUp: 1,
        automationCoverage: null,
        openDefects: 0,
        status: 'NO_DATA',
      }),
      agileSummary({
        products: 1,
        notTakingPart: 1,
        inProgress: 1,
        completed: 0,
        overdue: 0,
        averageMaturity: null,
        maturityLabel: null,
      }),
    );

    expect(text(page().querySelector('.scope-note'))).toBe(
      'The figures on the cards are for Fund Services. Choose All business services above to see the whole of BBH.',
    );
    expect(figures(cards()[0])).toEqual(['2 pipelines', '1 passed', '1 failed or with warnings']);
    expect(figures(cards()[1])).toEqual(['0 applications take part', '1 not set up']);
    expect(figures(cards()[2])).toEqual([
      '1 product takes part',
      '– average maturity',
      '0 assessments completed',
      '1 in progress',
      '1 does not take part',
    ]);

    context.choose(3, 1);
    fixture.detectChanges();
    expect(text(cards()[1].querySelector('.area-figures-note'))).toBe('Reading the figures…');
    expect(text(cards()[2].querySelector('.area-figures-note'))).toBe('Reading the figures…');
    http.expectOne('/api/qa/summary?departmentId=3&productId=1').flush(
      qualitySummary({
        applications: 1,
        notSetUp: 0,
        automationCoverage: 80,
        openDefects: 1,
        status: 'ON_TARGET',
      }),
    );
    http.expectOne('/api/agile/summary?departmentId=3&productId=1').flush(
      agileSummary({
        products: 1,
        notTakingPart: 0,
        inProgress: 0,
        completed: 1,
        overdue: 0,
        averageMaturity: 2.61,
      }),
    );
    await fixture.whenStable();

    expect(text(page().querySelector('.scope-note'))).toContain('are for CertScanner.');
    expect(figures(cards()[1])).toEqual([
      'On target quality status',
      '80% automation coverage',
      '1 open defect',
    ]);
    expect(sample(cards()[1])).toContain('Sample data');
    expect(figures(cards()[2])).toEqual(['Completed assessment', '2.61 agile maturity, Defined']);
  });

  it('says when the figures of an area could not be read', async () => {
    fixture.detectChanges();
    http
      .expectOne('/api/monitoring/products')
      .flush(null, { status: 500, statusText: 'Server Error' });
    expect(text(cards()[1].querySelector('.area-figures-note'))).toBe('Reading the figures…');
    http.expectOne('/api/qa/summary').flush(null, { status: 503, statusText: 'Unavailable' });
    http.expectOne('/api/agile/summary').flush(null, { status: 502, statusText: 'Bad Gateway' });
    await fixture.whenStable();

    expect(text(cards()[0].querySelector('.area-figures-note'))).toBe(
      'The figures could not be read just now.',
    );
    expect(text(cards()[1].querySelector('.area-figures-note'))).toBe(
      'The figures could not be read just now.',
    );
    expect(figures(cards()[1])).toEqual([]);
    expect(cards()[1].querySelector('.area-sample')).toBeNull();
    expect(text(cards()[2].querySelector('.area-figures-note'))).toBe(
      'The figures could not be read just now.',
    );
    expect(figures(cards()[2])).toEqual([]);
  });

  it('opens the area of the card that is clicked', async () => {
    await load();

    cards()[1].click();
    await fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/qa');
  });

  it('sums up the products that take part in Agile COE and leaves out what there is nothing to say about', () => {
    expect(
      agileFigures(agileSummary({ overdue: 0, notTakingPart: 0, completed: 1 }), false),
    ).toEqual([
      { value: '12', label: 'products take part' },
      { value: '2.47', label: 'average maturity, Defined' },
      { value: '1', label: 'assessment completed' },
      { value: '4', label: 'in progress' },
    ]);
    expect(
      agileFigures(
        agileSummary({
          products: 0,
          notTakingPart: 3,
          inProgress: 0,
          completed: 0,
          overdue: 0,
          averageMaturity: null,
          maturityLabel: null,
        }),
        false,
      ),
    ).toEqual([
      { value: '0', label: 'products take part' },
      { value: '3', label: 'do not take part' },
    ]);
  });

  it('says where the assessment of one product stands, or that the product does not take part', () => {
    const one = (overrides: Parameters<typeof agileSummary>[0]) =>
      agileSummary({
        products: 1,
        notTakingPart: 0,
        inProgress: 0,
        completed: 0,
        overdue: 0,
        averageMaturity: null,
        maturityLabel: null,
        ...overrides,
      });

    expect(agileFigures(one({ products: 0, notTakingPart: 1 }), true)).toEqual([
      { value: 'Does not take part', label: 'in Agile COE' },
    ]);
    expect(agileFigures(one({}), true)).toEqual([{ value: 'Not assessed', label: 'yet' }]);
    expect(agileFigures(one({ inProgress: 1 }), true)).toEqual([
      { value: 'In progress', label: 'assessment' },
    ]);
    expect(
      agileFigures(one({ overdue: 1, averageMaturity: 1.9, maturityLabel: 'Defined' }), true),
    ).toEqual([
      { value: 'Overdue', label: 'assessment' },
      { value: '1.90', label: 'agile maturity, Defined' },
    ]);
    expect(agileFigures(one({ completed: 1, averageMaturity: 3.05 }), true)).toEqual([
      { value: 'Completed', label: 'assessment' },
      { value: '3.05', label: 'agile maturity' },
    ]);
    expect(devSecOpsFigures([productHealth({ statusCounts: { SUCCESS: 1 } })])[0]).toEqual({
      value: '1',
      label: 'pipeline',
    });
  });

  it('says that an application does not take part instead of showing figures of nothing', () => {
    const none = qualitySummary({
      applications: 0,
      notSetUp: 1,
      automationCoverage: null,
      openDefects: 0,
      status: 'NO_DATA',
    });

    expect(qualityFigures(none, true)).toEqual([
      { value: 'Does not take part', label: 'in QM Metrics' },
    ]);
    expect(qualityFigures(none, false)).toEqual([
      { value: '0', label: 'applications take part' },
      { value: '1', label: 'not set up' },
    ]);
    expect(qualityFigures(qualitySummary({ applications: 1, notSetUp: 0 }), false)).toEqual([
      { value: '1', label: 'application takes part' },
      { value: '68.1%', label: 'automation coverage' },
      { value: '58', label: 'open defects' },
    ]);
    expect(
      qualityFigures(qualitySummary({ applications: 1, automationCoverage: null }), true),
    ).toEqual([
      { value: 'At risk', label: 'quality status' },
      { value: '–', label: 'automation coverage' },
      { value: '58', label: 'open defects' },
    ]);
  });
});
