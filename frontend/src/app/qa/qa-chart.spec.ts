import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { chartOptions } from '@common/testing/highcharts';
import { qualityApplicationDashboard, qualityDashboard } from '../testing/fixtures';
import { QaChartView } from './qa-chart';
import { QaChart, executionTrends, placeholderFor, qualityByBusinessService } from './qa-charts';

describe('QaChartView', () => {
  let fixture: ComponentFixture<QaChartView>;

  beforeEach(() => {
    fixture = TestBed.createComponent(QaChartView);
  });

  async function render(chart: QaChart) {
    fixture.componentRef.setInput('chart', chart);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const table = (page: HTMLElement) =>
    [...page.querySelectorAll('table tr')].map((row) => [...row.children].map(text));

  it('draws the chart with its summary as the label and a legend that names every series', async () => {
    const page = await render(executionTrends(qualityDashboard()));

    const chart = page.querySelector('ov-chart')!;
    expect(chart.getAttribute('role')).toBe('img');
    expect(chart.getAttribute('aria-label')).toBe(
      '16,580 test executions in the last 30 days: 15,465 passed, 1,115 failed.',
    );
    expect(chartOptions(chart).series.map((series: { name: string }) => series.name)).toEqual([
      'Passed',
      'Failed',
    ]);
    expect([...page.querySelectorAll('.legend span')].map(text)).toEqual(['Passed', 'Failed']);
    expect(
      [...page.querySelectorAll('.legend .swatch')].map((swatch) => [...swatch.classList]),
    ).toEqual([
      ['swatch', 'passed'],
      ['swatch', 'failed'],
    ]);
  });

  it('gives the figures of the chart as a table for readers who do not see it', async () => {
    const page = await render(executionTrends(qualityDashboard()));

    expect(page.querySelector('table')?.parentElement?.classList).toContain('visually-hidden');
    expect(text(page.querySelector('caption'))).toBe('Test execution trends');
    expect(table(page)).toEqual([
      ['Day', 'Passed', 'Failed'],
      ['17 Nov', '380', '20'],
      ['24 Nov', '396', '14'],
      ['1 Dec', '384', '16'],
    ]);
  });

  it('writes percentages as such and a dash where a row has no value', async () => {
    const page = await render(qualityByBusinessService(qualityDashboard().businessServices));

    expect(table(page)).toEqual([
      ['Business service', 'Pass rate', 'Automation coverage'],
      ['Corporate Technology', '96%', '72.5%'],
      ['Fund Services', '85%', '55%'],
      ['No business service', '–', '–'],
    ]);
  });

  it('needs no legend for one series and redraws when the chart changes', async () => {
    const placeholder = placeholderFor('OPEN_DEFECTS', qualityApplicationDashboard());
    const page = await render((placeholder as { chart: QaChart }).chart);

    expect(page.querySelector('.legend')).toBeNull();
    expect(chartOptions(page.querySelector('ov-chart')).chart.height).toBe(170);

    await render(executionTrends(qualityDashboard()));

    expect(page.querySelector('.legend')).not.toBeNull();
    expect(chartOptions(page.querySelector('ov-chart')).chart.height).toBe(220);
  });
});
