import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { chartOptions } from '@common/testing/highcharts';
import {
  agileDepartmentDashboard,
  agileExecutiveDashboard,
  statusCounts,
} from '../testing/fixtures';
import { AgileChartView } from './agile-chart';
import {
  AgileChart,
  completionTrend,
  maturityByDepartment,
  maturityByProduct,
  statusDistribution,
} from './agile-charts';

describe('AgileChartView', () => {
  let fixture: ComponentFixture<AgileChartView>;

  beforeEach(() => {
    fixture = TestBed.createComponent(AgileChartView);
  });

  async function render(chart: AgileChart) {
    fixture.componentRef.setInput('chart', chart);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const table = (page: HTMLElement) =>
    [...page.querySelectorAll('table tr')].map((row) => [...row.children].map(text));

  it('draws the chart with its summary as the label and a legend that names both series', async () => {
    const page = await render(completionTrend(agileExecutiveDashboard().completionTrend));

    const chart = page.querySelector('ov-chart')!;
    expect(page.classList).toContain('ov-agile-chart');
    expect(chart.getAttribute('role')).toBe('img');
    expect(chart.getAttribute('aria-label')).toBe(
      '6 assessments requested and 5 completed in the last 3 months.',
    );
    expect(chartOptions(chart).chart.type).toBe('column');
    expect(chartOptions(chart).series.map((series: { name: string }) => series.name)).toEqual([
      'Requested',
      'Completed',
    ]);
    expect([...page.querySelectorAll('.legend span')].map(text)).toEqual([
      'Requested',
      'Completed',
    ]);
    expect(
      [...page.querySelectorAll('.legend .swatch')].map((swatch) => [...swatch.classList]),
    ).toEqual([
      ['swatch', 'requested'],
      ['swatch', 'completed'],
    ]);
  });

  it('gives the figures of the chart as a table for readers who do not see it', async () => {
    const page = await render(completionTrend(agileExecutiveDashboard().completionTrend));

    expect(page.querySelector('table')?.parentElement?.classList).toContain('visually-hidden');
    expect(text(page.querySelector('caption'))).toBe('Assessment completion trends');
    expect(table(page)).toEqual([
      ['Month', 'Requested', 'Completed'],
      ['Sep 2026', '2', '0'],
      ['Oct 2026', '3', '2'],
      ['Nov 2026', '1', '3'],
    ]);
  });

  it('needs no legend for one series and writes scores with two decimals', async () => {
    const page = await render(maturityByDepartment(agileExecutiveDashboard().maturityByDepartment));

    expect(page.querySelector('.legend')).toBeNull();
    expect(table(page)).toEqual([
      ['Department', 'Average maturity'],
      ['Corporate Technology', '2.61'],
      ['Fund Services', '2.20'],
      ['No department', '–'],
    ]);
  });

  it('tells final from preliminary maturity in the legend of the products', async () => {
    const page = await render(maturityByProduct(agileDepartmentDashboard().products));

    expect([...page.querySelectorAll('.legend span')].map(text)).toEqual([
      'Final, the assessment is completed',
      'Preliminary, the report is not final yet',
    ]);
    expect(
      [...page.querySelectorAll('.legend .swatch')].map((swatch) => [...swatch.classList]),
    ).toEqual([
      ['swatch', 'final'],
      ['swatch', 'preliminary'],
    ]);
    expect(chartOptions(page.querySelector('ov-chart')).chart.type).toBe('bar');
    expect(table(page)).toEqual([
      ['Product', 'Maturity'],
      ['CertScanner', '2.61'],
      ['Ledger', '2.19'],
      ['Vault', '–'],
    ]);
  });

  it('lists all eight statuses of the distribution, also those without a product', async () => {
    const page = await render(statusDistribution(statusCounts({ COMPLETED: 2 })));

    expect(table(page)).toEqual([
      ['Assessment status', 'Products'],
      ['Not started', '0'],
      ['Requested', '0'],
      ['In progress', '0'],
      ['Ready for review', '0'],
      ['Report requested', '0'],
      ['Under review', '0'],
      ['Completed', '2'],
      ['Overdue', '0'],
    ]);
  });

  it('says why there is nothing to draw instead of an empty chart, and draws once there is', async () => {
    const page = await render(
      maturityByDepartment([{ departmentId: 3, name: 'Corporate Technology', average: null }]),
    );

    expect(text(page.querySelector('.chart-empty'))).toBe(
      'No assessment in this scope has results yet.',
    );
    expect(page.querySelector('ov-chart')).toBeNull();
    expect(page.querySelector('table')).toBeNull();

    await render(maturityByDepartment(agileExecutiveDashboard().maturityByDepartment));

    expect(page.querySelector('.chart-empty')).toBeNull();
    expect(chartOptions(page.querySelector('ov-chart')).xAxis.categories).toEqual([
      'Corporate Technology',
      'Fund Services',
      'No department',
    ]);
  });
});
