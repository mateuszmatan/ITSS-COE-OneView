import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { catalogueMetric, fourMetricCatalogue } from '../testing/fixtures';
import { MetricDescription, descriptionOf } from './metrics-description';

describe('MetricDescription', () => {
  let fixture: ComponentFixture<MetricDescription>;
  const catalogue = fourMetricCatalogue();

  beforeEach(() => {
    fixture = TestBed.createComponent(MetricDescription);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const section = (key: string) => page().querySelector<HTMLElement>(`[data-key="${key}"]`)!;

  async function render(code: string) {
    fixture.componentRef.setInput('catalogue', catalogue);
    fixture.componentRef.setInput(
      'metric',
      catalogue.metrics.find((metric) => metric.code === code),
    );
    await fixture.whenStable();
  }

  it('shows the sections of the catalogue in their order, with a dash where a section is empty', async () => {
    await render('M07');

    expect([...page().querySelectorAll('.section h4')].map(text)).toEqual([
      'Why it matters?',
      'Metric level',
      'Metric category',
      'Intended use',
      'How to measure',
      'Data source',
      'Interpretation',
      'Risks',
      'Anti-patterns',
      'Other',
      'Examples',
    ]);
    expect(text(section('why').querySelector('.html'))).toBe(
      'Shows how long a change takes to reach the users.',
    );
    expect(section('other').querySelector('.html')).toBeNull();
    expect(text(section('other').querySelector('.nothing'))).toBe('–');
    expect(section('why').classList).toContain('wide');
    expect(section('level').classList).not.toContain('wide');
    expect(text(page().querySelector('.source'))).toBe(
      'From the Agile Community Working Groups - Metrics Catalogue v3.',
    );
  });

  it('keeps the lists, links, marks and figures of the catalogue HTML', async () => {
    await render('M07');

    expect([...section('risks').querySelectorAll('li')].map((item) => item.className)).toEqual([
      '',
      'nested',
    ]);
    const mark = section('source').querySelector('span.mark.yes')!;
    expect(text(mark)).toBe('Yes');
    expect(mark.getAttribute('title')).toBe('possible');
    const link = section('examples').querySelector('a')!;
    expect(link.getAttribute('href')).toBe(
      'https://tools.bbh.com/confluence/spaces/DW/pages/1/Lead+Time',
    );
    expect(link.getAttribute('target')).toBe('_blank');
    const figure = section('examples').querySelector('img.figure')!;
    expect(figure.getAttribute('src')).toBe('data:image/png;base64,iVBORw0KGgo=');
    expect(figure.getAttribute('alt')).toBe('Lead time chart');
  });

  it('removes scripts and script addresses through Angular sanitising', async () => {
    const unsafe = catalogueMetric({
      description: {
        ...catalogueMetric().description,
        why: '<p onclick="alert(1)">Why</p><script>alert(2)</script><a href="javascript:alert(3)">Go</a>',
      },
    });
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    fixture.componentRef.setInput('catalogue', catalogue);
    fixture.componentRef.setInput('metric', unsafe);
    await fixture.whenStable();

    const why = section('why').querySelector('.html')!;
    expect(why.querySelector('script')).toBeNull();
    expect(why.querySelector('p')!.getAttribute('onclick')).toBeNull();
    expect(why.querySelector('a')!.getAttribute('href')).toMatch(/^unsafe:/);
    warn.mockRestore();
  });

  it('starts with the description of the family of the metric', async () => {
    await render('M09');

    const family = page().querySelector('details.family')!;
    expect(text(family.querySelector('summary'))).toBe('Flow metrics family description');
    expect([...family.querySelectorAll('h4')].map(text)).toEqual(['Why it matters']);
    expect(text(family.querySelector('.html'))).toBe('Flow metrics show how work moves.');
  });

  it('adds the appendix of a metric as its last section and leaves out a family it has not', async () => {
    await render('M09');
    expect(text(page().querySelector('.section:last-of-type h4'))).toBe(
      'Additional metrics for WIP',
    );
    expect(text(section('appendix').querySelector('.html'))).toBe('Age of the work items.');

    await render('M01');
    expect(page().querySelector('details.family')).toBeNull();
    expect(page().querySelector('[data-key="appendix"]')).toBeNull();
  });

  it('builds the sections of a metric as plain data', () => {
    const sections = descriptionOf(catalogue.metrics[2]);

    expect(sections).toHaveLength(12);
    expect(sections.at(-1)).toEqual({
      key: 'appendix',
      title: 'Additional metrics for WIP',
      wide: true,
      html: '<p>Age of the work items.</p>',
    });
  });
});
