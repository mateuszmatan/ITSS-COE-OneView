import {
  qualityApplicationDashboard,
  qualityBusinessServiceDashboard,
  qualityDashboard,
  qualityTotals,
} from '../testing/fixtures';
import {
  QaChart,
  QaPlaceholder,
  automationVsManual,
  bucketLabel,
  bucketName,
  chartOptions,
  defectTrends,
  defectsByApplication,
  executionTrends,
  manualVsAutomated,
  placeholderFor,
  qualityByBusinessService,
  testResults,
  testingActivity,
} from './qa-charts';
import { QualityChart } from './qa-models';

const CHARTS: QualityChart[] = [
  'TEST_EXECUTION_TRENDS',
  'PASSED_VS_FAILED',
  'EXECUTION_HISTORY',
  'AUTOMATED_EXECUTIONS',
  'AUTOMATION_COVERAGE',
  'AUTOMATION_TRENDS',
  'MANUAL_EXECUTIONS',
  'MANUAL_TEST_CASES',
  'MANUAL_TESTING_TRENDS',
  'MANUAL_HOURS_SAVED',
  'OPEN_DEFECTS',
  'DEFECT_SEVERITY',
  'DEFECT_TRENDS',
  'CODE_QUALITY',
];

function stepOf(chart: QaChart): number {
  return (chartOptions(chart) as { xAxis: { labels: { step: number } } }).xAxis.labels.step;
}

function charted(placeholder: QaPlaceholder) {
  if (placeholder.kind !== 'chart') {
    throw new Error(`Expected a chart, got ${placeholder.kind}`);
  }
  return placeholder.chart;
}

describe('quality charts', () => {
  const dashboard = qualityDashboard();
  const service = qualityBusinessServiceDashboard();
  const application = qualityApplicationDashboard();

  it('labels a bucket by its day, and by its month over a year', () => {
    expect(bucketLabel('2026-12-01', '30d')).toBe('1 Dec');
    expect(bucketLabel('2026-11-17', '90d')).toBe('17 Nov');
    expect(bucketLabel('2026-12-01', '365d')).toBe('Dec 2026');
    expect(['7d', '30d', '90d', '180d', '365d'].map((range) => bucketName(range as '7d'))).toEqual([
      'Day',
      'Day',
      'Week from',
      'Week from',
      'Month',
    ]);
  });

  it('draws the four charts of all business services from the dashboard', () => {
    const executions = executionTrends(dashboard);
    expect(executions).toMatchObject({
      title: 'Test execution trends',
      kind: 'column',
      stacked: true,
      categoryLabel: 'Day',
      categories: ['17 Nov', '24 Nov', '1 Dec'],
      series: [
        { name: 'Passed', className: 'passed', data: [380, 396, 384] },
        { name: 'Failed', className: 'failed', data: [20, 14, 16] },
      ],
      summary: '16,580 test executions in the last 30 days: 15,465 passed, 1,115 failed.',
    });

    expect(manualVsAutomated(dashboard)).toMatchObject({
      title: 'Manual vs automated testing',
      kind: 'line',
      series: [
        { name: 'Automated', className: 'automated', data: [280, 300, 300] },
        { name: 'Manual', className: 'manual', data: [120, 110, 100] },
      ],
      summary: '11,820 automated and 4,760 manual test executions in the last 30 days.',
    });

    const defects = defectTrends(dashboard);
    expect(defects.title).toBe('Defect trends');
    expect(defects.series).toEqual([
      { name: 'Open defects', className: 'open-defects', data: [41, 39, 37], type: 'line' },
      { name: 'New defects', className: 'new-defects', data: [6, 4, 5], lower: true },
      { name: 'Resolved defects', className: 'resolved-defects', data: [3, 6, 7], lower: true },
    ]);
    expect(defects.summary).toBe(
      '58 open defects, 5 of them critical; 15 new and 16 resolved in the last 30 days.',
    );

    expect(qualityByBusinessService(dashboard.businessServices)).toEqual({
      title: 'Quality overview by business service',
      kind: 'bar',
      categoryLabel: 'Business service',
      categories: ['Corporate Technology', 'Fund Services', 'No business service'],
      series: [
        { name: 'Pass rate', className: 'pass-rate', data: [96, 85, null] },
        { name: 'Automation coverage', className: 'coverage', data: [72.5, 55, null] },
      ],
      percent: true,
      summary:
        'Corporate Technology: pass rate 96%, automation coverage 72.5%; Fund Services: pass rate 85%, automation coverage 55%; No business service: pass rate –, automation coverage –',
    });
  });

  it('draws the four charts of a business service, three of them by application', () => {
    expect(testingActivity(service)).toMatchObject({
      title: 'Testing activity over time',
      kind: 'column',
      stacked: true,
      series: [
        { name: 'Automated', className: 'automated', data: [280, 300, 300] },
        { name: 'Manual', className: 'manual', data: [120, 110, 100] },
      ],
    });
    expect(automationVsManual(service.applications)).toEqual({
      title: 'Automation vs manual testing',
      kind: 'bar',
      categoryLabel: 'Application',
      categories: ['CertScanner', 'Ledger'],
      series: [
        { name: 'Automated', className: 'automated', data: [6560, 2800] },
        { name: 'Manual', className: 'manual', data: [1640, 1480] },
      ],
      stacked: true,
      summary: 'CertScanner: 6,560 automated, 1,640 manual; Ledger: 2,800 automated, 1,480 manual',
    });
    expect(defectsByApplication(service.applications)).toMatchObject({
      title: 'Defects by application',
      series: [
        { name: 'Critical', className: 'critical', data: [0, 2] },
        { name: 'Other open defects', className: 'other-defects', data: [12, 23] },
      ],
      summary: 'CertScanner: 12 open, 0 critical; Ledger: 25 open, 2 critical',
    });
    expect(testResults(service.applications)).toMatchObject({
      title: 'Test results overview',
      series: [
        { name: 'Passed', className: 'passed', data: [8036, 3944] },
        { name: 'Failed', className: 'failed', data: [164, 336] },
      ],
      summary: 'CertScanner: 8,036 passed, 164 failed; Ledger: 3,944 passed, 336 failed',
    });
  });

  it('turns a chart into options of one axis: stacked columns, lines or percentages', () => {
    const stacked = chartOptions(executionTrends(dashboard)) as any;
    expect(stacked.chart).toMatchObject({ type: 'column', height: 220 });
    expect(stacked.xAxis.categories).toEqual(['17 Nov', '24 Nov', '1 Dec']);
    expect(Array.isArray(stacked.yAxis)).toBe(false);
    expect(stacked.yAxis).toMatchObject({ min: 0, allowDecimals: false, reversedStacks: false });
    expect(stacked.plotOptions.series.stacking).toBe('normal');
    expect(stacked.tooltip.shared).toBe(true);
    expect(stacked.series).toEqual([
      { name: 'Passed', className: 'passed', data: [380, 396, 384] },
      { name: 'Failed', className: 'failed', data: [20, 14, 16] },
    ]);

    const lines = chartOptions(manualVsAutomated(dashboard)) as any;
    expect(lines.chart.type).toBe('line');
    expect(lines.plotOptions.series.stacking).toBeUndefined();

    expect(lines.series.every((series: { yAxis?: number }) => series.yAxis === undefined)).toBe(
      true,
    );

    const share = chartOptions(qualityByBusinessService(dashboard.businessServices)) as any;
    expect(share.chart.type).toBe('bar');
    expect(share.yAxis).toMatchObject({ min: 0, max: 100, labels: { format: '{value}%' } });
    expect(share.tooltip.pointFormat).toBe('{series.name}: {point.y}%<br/>');
  });

  it('keeps the open defects and the far smaller new and resolved ones on scales of their own', () => {
    const defects = chartOptions(defectTrends(dashboard)) as any;

    expect(defects.yAxis).toHaveLength(2);
    expect(defects.yAxis[0]).toMatchObject({ min: 0, height: '56%' });
    expect(defects.yAxis[1]).toMatchObject({ min: 0, top: '70%', height: '30%' });
    expect(
      defects.series.map((series: { name: string; type?: string; yAxis: number }) => [
        series.name,
        series.type ?? 'column',
        series.yAxis,
      ]),
    ).toEqual([
      ['Open defects', 'line', 0],
      ['New defects', 'column', 1],
      ['Resolved defects', 'column', 1],
    ]);
  });

  it('grows a bar chart with its rows and thins the labels of a long period', () => {
    const rows = Array.from({ length: 12 }, (_, index) => ({
      departmentId: index + 1,
      name: `Service ${index + 1}`,
      lineOfBusiness: null,
      totals: qualityTotals(),
    }));
    const tall = chartOptions(qualityByBusinessService(rows)) as any;
    expect(tall.chart.height).toBe(12 * 28 + 60);
    expect(tall.xAxis.labels.step).toBe(1);
    expect(tall.yAxis.tickPixelInterval).toBe(110);
    expect(
      (chartOptions(executionTrends(dashboard)) as any).yAxis.tickPixelInterval,
    ).toBeUndefined();

    const trend = Array.from({ length: 30 }, (_, index) => ({
      ...dashboard.trend[0],
      date: `2026-11-${String(index + 1).padStart(2, '0')}`,
    }));
    const long = chartOptions(executionTrends({ ...dashboard, trend })) as any;
    expect(long.xAxis.labels.step).toBe(4);
    expect(long.plotOptions.series.marker.enabled).toBe(false);
    expect(stepOf(executionTrends(dashboard))).toBe(1);

    const small = charted(placeholderFor('OPEN_DEFECTS', { ...application, trend }));
    expect(chartOptions(small)).toMatchObject({
      chart: { height: 170 },
      xAxis: { labels: { step: 6 } },
    });
  });

  it('has a placeholder for each of the fourteen charts of an application', () => {
    const kinds = CHARTS.map((chart) => placeholderFor(chart, application).kind);

    expect(kinds).toEqual([
      'chart',
      'chart',
      'chart',
      'chart',
      'chart',
      'chart',
      'chart',
      'figure',
      'chart',
      'figure',
      'chart',
      'chart',
      'chart',
      'none',
    ]);
  });

  it('draws the placeholders of an application from its own sample figures', () => {
    const trends = charted(placeholderFor('TEST_EXECUTION_TRENDS', application));
    expect(trends).toMatchObject({
      kind: 'line',
      compact: true,
      categories: ['17 Nov', '24 Nov', '1 Dec'],
      series: [{ name: 'Test executions', className: 'executions', data: [400, 410, 400] }],
      summary: '8,200 test executions in the last 30 days: 8,036 passed, 164 failed.',
    });

    expect(charted(placeholderFor('PASSED_VS_FAILED', application))).toMatchObject({
      kind: 'bar',
      stacked: true,
      categories: ['the last 30 days'],
      series: [
        { name: 'Passed', className: 'passed', data: [8036] },
        { name: 'Failed', className: 'failed', data: [164] },
      ],
      summary: '8,036 passed and 164 failed tests in the last 30 days; pass rate 98%.',
    });

    expect(charted(placeholderFor('AUTOMATION_COVERAGE', application))).toMatchObject({
      kind: 'line',
      percent: true,
      series: [{ name: 'Automation coverage', className: 'coverage', data: [70, 71.5, 72.5] }],
      summary: '80% of the 1,200 test cases are automated.',
    });

    const severity = charted(placeholderFor('DEFECT_SEVERITY', application));
    expect(severity.categories).toEqual(['Critical', 'High', 'Medium', 'Low']);
    expect(severity.series).toEqual([
      {
        name: 'Open defects',
        className: 'severity',
        data: [0, 2, 6, 4],
        pointClasses: ['critical', 'high', 'medium', 'low'],
      },
    ]);
    expect(severity.summary).toBe('0 critical, 2 high, 6 medium, 4 low');
    expect((chartOptions(severity) as any).series[0].data).toEqual([
      { y: 0, className: 'critical' },
      { y: 2, className: 'high' },
      { y: 6, className: 'medium' },
      { y: 4, className: 'low' },
    ]);

    expect(
      charted(placeholderFor('DEFECT_TRENDS', application)).series.map((series) => series.name),
    ).toEqual(['New defects', 'Resolved defects']);
    expect(charted(placeholderFor('OPEN_DEFECTS', application)).series[0].data).toEqual([
      41, 39, 37,
    ]);
  });

  it('shows a figure where the sample has one number, and says so where it has none', () => {
    expect(placeholderFor('MANUAL_HOURS_SAVED', application)).toEqual({
      kind: 'figure',
      value: '1,093 h',
      caption: 'of manual testing saved by automation in the last 30 days',
    });
    expect(placeholderFor('MANUAL_TEST_CASES', application)).toEqual({
      kind: 'figure',
      value: '240',
      caption: 'manual test cases of 1,200; 80% are automated',
    });
    expect(
      placeholderFor('MANUAL_TEST_CASES', {
        ...application,
        totals: { ...application.totals, automationCoverage: null },
      }),
    ).toEqual({
      kind: 'none',
      text: 'The sample figures do not say how many of the test cases are manual.',
    });
    expect(placeholderFor('CODE_QUALITY', application)).toEqual({
      kind: 'none',
      text: 'The sample source has no figures for this chart. It appears once a Grafana panel is configured for it.',
    });
  });
});
