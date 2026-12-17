import {
  agileDepartmentDashboard,
  agileExecutiveDashboard,
  agileProductRow,
  categoryAverages,
  statusCounts,
} from '../testing/fixtures';
import {
  agileChartOptions,
  categoryComparison,
  chartValue,
  completionTrend,
  maturityByDepartment,
  maturityDistribution,
  legendOf,
  maturityByProduct,
  maturityOverview,
  statusClass,
  statusDistribution,
} from './agile-charts';

describe('agile charts', () => {
  describe('Assessment status distribution', () => {
    const chart = statusDistribution(statusCounts());

    it('has a column for each of the eight statuses, in the order of the lifecycle', () => {
      expect(chart.title).toBe('Assessment status distribution');
      expect(chart.kind).toBe('column');
      expect(chart.scale).toBe('count');
      expect(chart.categoryLabel).toBe('Assessment status');
      expect(chart.categories).toEqual([
        'Not started',
        'Requested',
        'In progress',
        'Ready for review',
        'Report requested',
        'Under review',
        'Completed',
        'Overdue',
      ]);
      expect(chart.series).toEqual([
        {
          name: 'Products',
          className: 'products',
          data: [1, 1, 2, 1, 0, 1, 5, 1],
          pointClasses: [
            'not-started',
            'requested',
            'in-progress',
            'ready-for-review',
            'report-requested',
            'under-review',
            'completed',
            'overdue',
          ],
        },
      ]);
    });

    it('says the same in words and is never empty', () => {
      expect(chart.summary).toBe(
        'Not started: 1, Requested: 1, In progress: 2, Ready for review: 1, Report requested: 0, Under review: 1, Completed: 5, Overdue: 1',
      );
      expect(chart.empty).toBeNull();
      expect(statusDistribution(statusCounts({})).empty).toBeNull();
    });

    it('colours each column by its status', () => {
      const options = agileChartOptions(chart) as {
        series: { data: { y: number; className: string }[] }[];
      };

      expect(options.series[0].data[3]).toEqual({ y: 1, className: 'ready-for-review' });
      expect(options.series[0].data[7]).toEqual({ y: 1, className: 'overdue' });
      expect(statusClass('REPORT_REQUESTED')).toBe('report-requested');
    });
  });

  describe('Maturity distribution across products', () => {
    const chart = maturityDistribution(agileExecutiveDashboard().maturityDistribution);

    it('counts the products with a result at each maturity level', () => {
      expect(chart.title).toBe('Maturity distribution across products');
      expect(chart.kind).toBe('column');
      expect(chart.scale).toBe('count');
      expect(chart.categoryLabel).toBe('Maturity level');
      expect(chart.categories).toEqual([
        'Non-existent',
        'Just started',
        'Defined',
        'Maturing',
        'Seasoned',
      ]);
      expect(chart.series).toEqual([
        { name: 'Products', className: 'products', data: [0, 1, 3, 1, 0] },
      ]);
      expect(chart.summary).toBe(
        'Products by maturity level: Non-existent: 0, Just started: 1, Defined: 3, Maturing: 1, Seasoned: 0',
      );
      expect(chart.empty).toBeNull();
    });

    it('says when no product has results yet', () => {
      const none = maturityDistribution(
        agileExecutiveDashboard().maturityDistribution.map((entry) => ({ ...entry, products: 0 })),
      );

      expect(none.empty).toBe('No assessment in this scope has results yet.');
    });
  });

  describe('Maturity by department', () => {
    const chart = maturityByDepartment(agileExecutiveDashboard().maturityByDepartment);

    it('has a bar for every department on the scale of the maturity model', () => {
      expect(chart.title).toBe('Agile maturity by department');
      expect(chart.kind).toBe('bar');
      expect(chart.scale).toBe('maturity');
      expect(chart.categories).toEqual(['Corporate Technology', 'Fund Services', 'No department']);
      expect(chart.series).toEqual([
        { name: 'Average maturity', className: 'maturity', data: [2.61, 2.2, null] },
      ]);
      expect(chart.summary).toBe(
        'Corporate Technology: 2.61; Fund Services: 2.20; No department: –',
      );
      expect(chart.empty).toBeNull();
    });

    it('says when no department has results yet', () => {
      expect(
        maturityByDepartment([{ departmentId: 3, name: 'Corporate Technology', average: null }])
          .empty,
      ).toBe('No assessment in this scope has results yet.');
      expect(maturityByDepartment([]).empty).toBe('No assessment in this scope has results yet.');
    });

    it('grows with the number of departments and ends at four', () => {
      const few = agileChartOptions(chart) as {
        chart: { type: string; height: number };
        yAxis: Record<string, unknown>;
        tooltip: { pointFormat: string };
      };
      const many = agileChartOptions(
        maturityByDepartment(
          Array.from({ length: 12 }, (_, index) => ({
            departmentId: index,
            name: `Department ${index}`,
            average: 2,
          })),
        ),
      ) as { chart: { height: number } };

      expect(few.chart).toEqual({ type: 'bar', height: 230, spacing: [10, 8, 8, 4] });
      expect(few.yAxis).toEqual({ min: 0, max: 4, tickInterval: 1, title: { text: null } });
      expect(few.tooltip.pointFormat).toBe('{series.name}: {point.y:.2f}<br/>');
      expect(many.chart.height).toBe(396);
    });
  });

  describe('Completion trends', () => {
    const chart = completionTrend(agileExecutiveDashboard().completionTrend);

    it('shows the assessments requested and completed in each month', () => {
      expect(chart.title).toBe('Assessment completion trends');
      expect(chart.kind).toBe('column');
      expect(chart.categoryLabel).toBe('Month');
      expect(chart.categories).toEqual(['Sep 2026', 'Oct 2026', 'Nov 2026']);
      expect(chart.series).toEqual([
        { name: 'Requested', className: 'requested', data: [2, 3, 1] },
        { name: 'Completed', className: 'completed', data: [0, 2, 3] },
      ]);
      expect(chart.summary).toBe('6 assessments requested and 5 completed in the last 3 months.');
      expect(chart.empty).toBeNull();
    });

    it('says when nothing happened in the months shown', () => {
      const quiet = completionTrend([
        { month: '2026-10', requested: 0, completed: 0 },
        { month: '2026-11', requested: 0, completed: 0 },
      ]);

      expect(quiet.empty).toBe('No assessment was requested or completed in the last 2 months.');
    });

    it('counts in whole products', () => {
      const options = agileChartOptions(chart) as {
        chart: { type: string; height: number };
        xAxis: { categories: string[] };
        yAxis: Record<string, unknown>;
        tooltip: { pointFormat: string };
        series: unknown[];
      };

      expect(options.chart.type).toBe('column');
      expect(options.chart.height).toBe(230);
      expect(options.xAxis.categories).toEqual(['Sep 2026', 'Oct 2026', 'Nov 2026']);
      expect(options.yAxis).toEqual({
        min: 0,
        minRange: 2,
        allowDecimals: false,
        title: { text: null },
      });
      expect(options.tooltip.pointFormat).toBe('{series.name}: {point.y}<br/>');
      expect(options.series).toEqual([
        { name: 'Requested', className: 'requested', data: [2, 3, 1] },
        { name: 'Completed', className: 'completed', data: [0, 2, 3] },
      ]);
    });
  });

  describe('Maturity by product', () => {
    const chart = maturityByProduct(agileDepartmentDashboard().products);

    it('has a bar for every product and tells preliminary results from final ones', () => {
      expect(chart.title).toBe('Maturity by product');
      expect(chart.kind).toBe('bar');
      expect(chart.scale).toBe('maturity');
      expect(chart.categoryLabel).toBe('Product');
      expect(chart.categories).toEqual(['CertScanner', 'Ledger', 'Vault']);
      expect(chart.series).toEqual([
        {
          name: 'Maturity',
          className: 'maturity',
          data: [2.61, 2.19, null],
          pointClasses: ['final', 'preliminary', 'final'],
        },
      ]);
      expect(chart.summary).toBe('CertScanner: 2.61; Ledger: 2.19 (preliminary); Vault: –');
      expect(chart.empty).toBeNull();
      expect(legendOf(chart)).toEqual([
        { className: 'final', label: 'Final, the assessment is completed' },
        { className: 'preliminary', label: 'Preliminary, the report is not final yet' },
      ]);
    });

    it('needs no legend while no result is preliminary', () => {
      expect(legendOf(maturityByProduct([agileProductRow()]))).toEqual([]);
      expect(
        legendOf(maturityByProduct([agileProductRow({ maturity: null, preliminary: true })])),
      ).toEqual([]);
    });

    it('says when no product has results yet', () => {
      expect(
        maturityByProduct([agileProductRow({ maturity: null, maturityLabel: null })]).empty,
      ).toBe('No assessment in this scope has results yet.');
    });
  });

  describe('radar charts', () => {
    it('draws the average of every category for Agile maturity overview', () => {
      const radar = maturityOverview(categoryAverages());

      expect(radar.title).toBe('Agile maturity overview');
      expect(radar.axes).toEqual([
        { label: 'Value Delivery', value: 2.6 },
        { label: 'Adaptability & Responsiveness to Change', value: 2.1 },
        { label: 'Team Empowerment', value: 3.05 },
        { label: 'Organizational & Leadership Support', value: 1.75 },
        { label: 'Technical Excellence', value: 2.4 },
        { label: 'Continuous Improvements', value: 2.9 },
      ]);
      expect(radar.seriesLabel).toBe('Average maturity');
      expect(radar.comparisonLabel).toBeNull();
      expect(radar.summary).toBe(
        'Average maturity of each category on the scale 0 to 4. Value Delivery: 2.60; Adaptability & Responsiveness to Change: 2.10; Team Empowerment: 3.05; Organizational & Leadership Support: 1.75; Technical Excellence: 2.40; Continuous Improvements: 2.90',
      );
      expect(radar.empty).toBeNull();
    });

    it('compares a department with all of BBH for Maturity category comparison', () => {
      const radar = categoryComparison(categoryAverages(true), 'Corporate Technology');

      expect(radar.title).toBe('Maturity category comparison');
      expect(radar.axes[0]).toEqual({ label: 'Value Delivery', value: 2.6, comparison: 2.4 });
      expect(radar.axes).toHaveLength(6);
      expect(radar.seriesLabel).toBe('Corporate Technology');
      expect(radar.comparisonLabel).toBe('BBH');
      expect(radar.summary).toContain(
        'Average maturity of each category of Corporate Technology against all of BBH, on the scale 0 to 4. Value Delivery: 2.60 against 2.40;',
      );
      expect(radar.empty).toBeNull();
    });

    it('says when there is nothing to draw', () => {
      const none = categoryAverages().map((category) => ({ ...category, average: null }));

      expect(maturityOverview(none).empty).toBe('No assessment in this scope has results yet.');
      expect(maturityOverview([]).empty).toBe('No assessment in this scope has results yet.');
      expect(categoryComparison(none, 'Custody').empty).toBe(
        'No assessment in this scope has results yet.',
      );
      expect(
        categoryComparison(
          none.map((category) => ({ ...category, comparison: 2 })),
          'Custody',
        ).empty,
      ).toBeNull();
    });
  });

  it('writes a value of a chart as a count or as a score', () => {
    const counts = statusDistribution(statusCounts());
    const scores = maturityByProduct(agileDepartmentDashboard().products);

    expect(chartValue(counts, 1200)).toBe('1,200');
    expect(chartValue(counts, null)).toBe('–');
    expect(chartValue(scores, 2.6)).toBe('2.60');
    expect(chartValue(scores, undefined)).toBe('–');
  });
});
