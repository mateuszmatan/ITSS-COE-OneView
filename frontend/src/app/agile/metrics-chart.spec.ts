import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { chartOptions } from '@common/testing/highcharts';
import { MetricChart, chartSummary, measurementChartOptions } from './metrics-chart';

const measurements = [
  { date: '2026-10-01', value: 7.5 },
  { date: '2026-11-01', value: 6 },
];

describe('MetricChart', () => {
  let fixture: ComponentFixture<MetricChart>;

  beforeEach(() => {
    fixture = TestBed.createComponent(MetricChart);
  });

  const page = () => fixture.nativeElement as HTMLElement;

  async function render(inputs: Record<string, unknown>) {
    Object.entries(inputs).forEach(([name, value]) => fixture.componentRef.setInput(name, value));
    await fixture.whenStable();
  }

  it('draws the measurements over time with the target as a line', async () => {
    await render({ measurements, target: 5, unit: 'days', caption: 'Measurements of Lead Time' });

    const chart = page().querySelector('ov-chart')!;
    const options = chartOptions(chart);
    expect(page().classList).toContain('ov-agile-metric-chart');
    expect(options.chart.type).toBe('line');
    expect(options.xAxis.type).toBe('datetime');
    expect(options.series[0].className).toBe('measurement');
    expect(options.series[0].data).toEqual([
      [Date.UTC(2026, 9, 1), 7.5],
      [Date.UTC(2026, 10, 1), 6],
    ]);
    expect(options.yAxis.plotLines).toEqual([
      expect.objectContaining({ value: 5, className: 'target' }),
    ]);
    expect(options.yAxis.plotLines[0].label.text).toBe('Target 5 days');
    expect(options.yAxis.softMin).toBe(5);
    expect(chart.getAttribute('aria-label')).toBe(
      '1 Oct 2026: 7.5 days; 1 Nov 2026: 6 days. Target 5 days',
    );
  });

  it('gives the measurements as a table for readers who do not see the chart', async () => {
    await render({ measurements, unit: 'days', caption: 'Measurements of Lead Time' });

    expect(page().querySelector('table')?.parentElement?.classList).toContain('visually-hidden');
    expect(text(page().querySelector('caption'))).toBe('Measurements of Lead Time');
    expect(
      [...page().querySelectorAll('tbody tr')].map((row) => [...row.children].map(text)),
    ).toEqual([
      ['1 Oct 2026', '7.5 days'],
      ['1 Nov 2026', '6 days'],
    ]);
  });

  it('says that there is nothing to draw without measurements', async () => {
    await render({ measurements: [], empty: 'No measurements yet. Add the first one below.' });

    expect(page().querySelector('ov-chart')).toBeNull();
    expect(text(page().querySelector('.chart-empty'))).toBe(
      'No measurements yet. Add the first one below.',
    );
  });

  it('leaves the target out when there is none and keeps the unit as plain text', () => {
    const options = measurementChartOptions(measurements, null, '<b>{x}</b>') as any;

    expect(options.yAxis.plotLines).toBeUndefined();
    expect(options.tooltip.pointFormat).toBe(
      '{series.name}: <b>{point.y}</b> &lt;b&gt;x&lt;/b&gt;<br/>',
    );
    expect(chartSummary(measurements, null, null)).toBe('1 Oct 2026: 7.5; 1 Nov 2026: 6');
  });
});
