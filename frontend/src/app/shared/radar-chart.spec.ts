import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import {
  RadarAxis,
  RadarChart,
  radarPoint,
  radarPolygon,
  radarValue,
  wrapped,
} from './radar-chart';

describe('RadarChart', () => {
  let fixture: ComponentFixture<RadarChart>;

  const categories: RadarAxis[] = [
    { label: 'Value Delivery', value: 2.21, comparison: 2.5 },
    { label: 'Adaptability', value: 3, comparison: 2 },
    { label: 'Team Empowerment', value: 4, comparison: 3 },
    { label: 'Technical Excellence', value: 1, comparison: null },
    { label: 'Collaboration', value: null, comparison: 2 },
    { label: 'Continuous Improvements', value: 1.79, comparison: 2.25 },
  ];

  async function render(axes: RadarAxis[], inputs: Record<string, unknown> = {}) {
    fixture = TestBed.createComponent(RadarChart);
    fixture.componentRef.setInput('axes', axes);
    fixture.componentRef.setInput('label', 'Maturity by category of Ledger');
    Object.entries(inputs).forEach(([name, value]) => fixture.componentRef.setInput(name, value));
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const rows = (page: HTMLElement) =>
    [...page.querySelectorAll('tbody tr')].map((row) => [...row.children].map(text));

  it('places the first axis at the top and the others clockwise around the centre', () => {
    expect(radarPoint(0, 4, 100)).toEqual({ x: 220, y: 65 });
    expect(radarPoint(1, 4, 100)).toEqual({ x: 320, y: 165 });
    expect(radarPoint(2, 4, 100)).toEqual({ x: 220, y: 265 });
    expect(radarPoint(3, 4, 100)).toEqual({ x: 120, y: 165 });
    expect(radarPolygon([4, 2, null, 8], 4)).toBe('220,57 274,165 220,165 112,165');
  });

  it('breaks long names into lines and writes the figures with at most two decimals', () => {
    expect(wrapped('Continuous Improvements')).toEqual(['Continuous', 'Improvements']);
    expect(wrapped('Value Delivery')).toEqual(['Value Delivery']);
    expect(radarValue(2.214)).toBe('2.21');
    expect(radarValue(3)).toBe('3');
    expect(radarValue(null)).toBe('No data');
  });

  it('draws a ring for every level, a spoke and a name for every axis and one polygon for the series', async () => {
    const page = await render(categories.map(({ label, value }) => ({ label, value })));
    const svg = page.querySelector('svg')!;

    expect(svg.getAttribute('role')).toBe('img');
    expect(svg.getAttribute('aria-label')).toBe('Maturity by category of Ledger');
    expect(svg.querySelectorAll('.ring')).toHaveLength(4);
    expect([...svg.querySelectorAll('.level')].map(text)).toEqual(['1', '2', '3', '4']);
    expect(svg.querySelectorAll('.spoke')).toHaveLength(6);
    expect(
      [...svg.querySelectorAll('.axis-label')].map((name) =>
        [...name.querySelectorAll('tspan')].map(text).join(' '),
      ),
    ).toEqual([
      'Value Delivery',
      'Adaptability',
      'Team Empowerment',
      'Technical Excellence',
      'Collaboration',
      'Continuous Improvements',
    ]);
    expect(svg.querySelectorAll('.axis-label')[5].querySelectorAll('tspan')).toHaveLength(2);
    expect(svg.querySelectorAll('polygon.series')).toHaveLength(1);
    expect(svg.querySelector('.series.current')?.getAttribute('points')).toBe(
      radarPolygon([2.21, 3, 4, 1, null, 1.79], 4),
    );
    expect(svg.querySelectorAll('.dot')).toHaveLength(5);
    expect(page.querySelector('.legend')).toBeNull();
  });

  it('draws the comparison as a second polygon and names both in a legend', async () => {
    const page = await render(categories, {
      seriesLabel: 'Ledger',
      comparisonLabel: 'All products of BBH',
    });

    expect(page.querySelectorAll('polygon.series')).toHaveLength(2);
    expect(page.querySelector('.series.comparison')?.getAttribute('points')).toBe(
      radarPolygon([2.5, 2, 3, null, 2, 2.25], 4),
    );
    expect([...page.querySelectorAll('.legend span')].map(text)).toEqual([
      'Ledger',
      'All products of BBH',
    ]);
  });

  it('gives the same figures as a table that only assistive technology reads', async () => {
    const page = await render(categories, { axisLabel: 'Maturity category' });
    const table = page.querySelector('table')!;

    expect(table.parentElement?.classList).toContain('visually-hidden');
    expect(text(table.querySelector('caption'))).toBe('Maturity by category of Ledger');
    expect([...table.querySelectorAll('thead th')].map(text)).toEqual([
      'Maturity category',
      'Current',
      'Comparison',
    ]);
    expect(rows(page)).toEqual([
      ['Value Delivery', '2.21', '2.5'],
      ['Adaptability', '3', '2'],
      ['Team Empowerment', '4', '3'],
      ['Technical Excellence', '1', 'No data'],
      ['Collaboration', 'No data', '2'],
      ['Continuous Improvements', '1.79', '2.25'],
    ]);
  });

  it('scales the polygon to the highest level it is given', async () => {
    const page = await render(
      [
        { label: 'One', value: 5 },
        { label: 'Two', value: 10 },
        { label: 'Three', value: 20 },
      ],
      { max: 10 },
    );

    expect(page.querySelectorAll('.ring')).toHaveLength(10);
    expect(page.querySelector('.series.current')?.getAttribute('points')).toBe(
      radarPolygon([5, 10, 10], 10),
    );
  });

  it('shows the table instead of a chart when there are fewer than three axes', async () => {
    const page = await render([
      { label: 'Value Delivery', value: 2 },
      { label: 'Adaptability', value: 3 },
    ]);

    expect(page.querySelector('svg')).toBeNull();
    expect(page.querySelector('table')?.parentElement?.classList).not.toContain('visually-hidden');
    expect(rows(page)).toEqual([
      ['Value Delivery', '2'],
      ['Adaptability', '3'],
    ]);
  });
});
