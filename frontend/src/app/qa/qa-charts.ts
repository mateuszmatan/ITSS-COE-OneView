import { figure, hours, percent, periodText } from './qa-figures';
import {
  DefectSeverity,
  QualityApplicationDashboard,
  QualityApplicationRow,
  QualityBusinessServiceRow,
  QualityChart,
  QualityRange,
  QualityTotals,
  QualityTrendPoint,
} from './qa-models';

interface QaSeries {
  name: string;
  className: string;
  type?: 'line' | 'column';
  data: (number | null)[];
  pointClasses?: string[];
  lower?: boolean;
}

export interface QaChart {
  title: string;
  kind: 'column' | 'bar' | 'line';
  categoryLabel: string;
  categories: string[];
  series: QaSeries[];
  stacked?: boolean;
  percent?: boolean;
  compact?: boolean;
  summary: string;
}

export type QaPlaceholder =
  | { kind: 'chart'; chart: QaChart }
  | { kind: 'figure'; value: string; caption: string }
  | { kind: 'none'; text: string };

interface Period {
  range: QualityRange;
  trend: QualityTrendPoint[];
  totals: QualityTotals;
}

type Reading = [name: string, className: string, read: (point: QualityTrendPoint) => number | null];

const BAR_ROW = 28;
const CHART_HEIGHT = 220;
const COMPACT_HEIGHT = 170;
const LABELS = 8;
const COMPACT_LABELS = 5;
const MARKED_POINTS = 14;
const BAR_VALUE_TICK_PIXELS = 110;

const dayFormat = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric',
  month: 'short',
  timeZone: 'UTC',
});
const monthFormat = new Intl.DateTimeFormat('en-GB', {
  month: 'short',
  year: 'numeric',
  timeZone: 'UTC',
});

export function bucketLabel(date: string, range: QualityRange): string {
  const start = new Date(`${date}T00:00:00Z`);
  return range === '365d' ? monthFormat.format(start) : dayFormat.format(start);
}

export function bucketName(range: QualityRange): string {
  return range === '365d' ? 'Month' : range === '90d' || range === '180d' ? 'Week from' : 'Day';
}

export function chartOptions(chart: QaChart): Record<string, unknown> {
  const across = chart.kind === 'bar';
  const height = chart.compact ? COMPACT_HEIGHT : CHART_HEIGHT;
  const split = chart.series.some((series) => series.lower);
  const axis = {
    min: 0,
    ...(chart.percent
      ? { max: 100, labels: { format: '{value}%' } }
      : { minRange: 2, allowDecimals: false }),
    title: { text: null },
    reversedStacks: false,
    ...(across ? { tickPixelInterval: BAR_VALUE_TICK_PIXELS } : {}),
  };
  return {
    chart: {
      type: chart.kind,
      height: across ? Math.max(height, chart.categories.length * BAR_ROW + 60) : height,
      spacing: [10, 8, 8, 4],
    },
    xAxis: {
      categories: chart.categories,
      tickLength: 0,
      labels: {
        step: across
          ? 1
          : Math.max(
              1,
              Math.ceil(chart.categories.length / (chart.compact ? COMPACT_LABELS : LABELS)),
            ),
      },
    },
    yAxis: split
      ? [
          { ...axis, height: '56%' },
          { ...axis, top: '70%', height: '30%', offset: 0, tickAmount: 2 },
        ]
      : axis,
    tooltip: {
      shared: true,
      headerFormat: '<b>{point.key}</b><br/>',
      pointFormat: `{series.name}: {point.y}${chart.percent ? '%' : ''}<br/>`,
    },
    plotOptions: {
      series: {
        animation: false,
        borderWidth: 0,
        maxPointWidth: 26,
        marker: { enabled: chart.categories.length <= MARKED_POINTS, radius: 3 },
        ...(chart.stacked ? { stacking: 'normal' } : {}),
      },
    },
    series: chart.series.map(({ name, className, type, data, pointClasses, lower }) => ({
      name,
      className,
      ...(type ? { type } : {}),
      ...(split ? { yAxis: lower ? 1 : 0 } : {}),
      data: pointClasses ? data.map((y, index) => ({ y, className: pointClasses[index] })) : data,
    })),
  };
}

function overTime(
  title: string,
  kind: QaChart['kind'],
  period: Period,
  readings: readonly Reading[],
  summary: string,
  extra: Partial<QaChart> = {},
): QaChart {
  return {
    title,
    kind,
    categoryLabel: bucketName(period.range),
    categories: period.trend.map((point) => bucketLabel(point.date, period.range)),
    series: readings.map(([name, className, read]) => ({
      name,
      className,
      data: period.trend.map(read),
    })),
    summary,
    ...extra,
  };
}

const PASSED: Reading = ['Passed', 'passed', (point) => point.passed];
const FAILED: Reading = ['Failed', 'failed', (point) => point.failed];
const AUTOMATED: Reading = ['Automated', 'automated', (point) => point.automatedExecutions];
const MANUAL: Reading = ['Manual', 'manual', (point) => point.manualExecutions];
const NEW: Reading = ['New defects', 'new-defects', (point) => point.newDefects];
const RESOLVED: Reading = [
  'Resolved defects',
  'resolved-defects',
  (point) => point.resolvedDefects,
];
const OPEN: Reading = ['Open defects', 'open-defects', (point) => point.openDefects];

function sum(points: readonly QualityTrendPoint[], read: (point: QualityTrendPoint) => number) {
  return points.reduce((total, point) => total + read(point), 0);
}

function resultsSummary(period: Period): string {
  const { totals } = period;
  return `${figure(totals.testExecutions)} test executions in ${periodText(period.range)}: ${figure(totals.passed)} passed, ${figure(totals.failed)} failed.`;
}

function activitySummary(period: Period): string {
  const { totals } = period;
  return `${figure(totals.automatedExecutions)} automated and ${figure(totals.manualExecutions)} manual test executions in ${periodText(period.range)}.`;
}

function defectSummary(period: Period): string {
  const { totals, trend } = period;
  return `${figure(totals.openDefects)} open defects, ${figure(totals.criticalDefects)} of them critical; ${figure(sum(trend, (point) => point.newDefects))} new and ${figure(sum(trend, (point) => point.resolvedDefects))} resolved in ${periodText(period.range)}.`;
}

export function executionTrends(period: Period): QaChart {
  return overTime(
    'Test execution trends',
    'column',
    period,
    [PASSED, FAILED],
    resultsSummary(period),
    { stacked: true },
  );
}

export function manualVsAutomated(period: Period): QaChart {
  return overTime(
    'Manual vs automated testing',
    'line',
    period,
    [AUTOMATED, MANUAL],
    activitySummary(period),
  );
}

export function defectTrends(period: Period): QaChart {
  const chart = overTime(
    'Defect trends',
    'column',
    period,
    [OPEN, NEW, RESOLVED],
    defectSummary(period),
  );
  const [open, ...flow] = chart.series;
  return {
    ...chart,
    series: [{ ...open, type: 'line' }, ...flow.map((series) => ({ ...series, lower: true }))],
  };
}

export function qualityByBusinessService(rows: readonly QualityBusinessServiceRow[]): QaChart {
  return {
    title: 'Quality overview by business service',
    kind: 'bar',
    categoryLabel: 'Business service',
    categories: rows.map((row) => row.name),
    series: [
      { name: 'Pass rate', className: 'pass-rate', data: rows.map((row) => row.totals.passRate) },
      {
        name: 'Automation coverage',
        className: 'coverage',
        data: rows.map((row) => row.totals.automationCoverage),
      },
    ],
    percent: true,
    summary: rows
      .map(
        (row) =>
          `${row.name}: pass rate ${percent(row.totals.passRate)}, automation coverage ${percent(row.totals.automationCoverage)}`,
      )
      .join('; '),
  };
}

export function testingActivity(period: Period): QaChart {
  return overTime(
    'Testing activity over time',
    'column',
    period,
    [AUTOMATED, MANUAL],
    activitySummary(period),
    { stacked: true },
  );
}

function byApplication(
  title: string,
  rows: readonly QualityApplicationRow[],
  series: readonly [string, string, (totals: QualityTotals) => number][],
  summary: (row: QualityApplicationRow) => string,
): QaChart {
  return {
    title,
    kind: 'bar',
    categoryLabel: 'Application',
    categories: rows.map((row) => row.name),
    series: series.map(([name, className, read]) => ({
      name,
      className,
      data: rows.map((row) => read(row.totals)),
    })),
    stacked: true,
    summary: rows.map(summary).join('; '),
  };
}

export function automationVsManual(rows: readonly QualityApplicationRow[]): QaChart {
  return byApplication(
    'Automation vs manual testing',
    rows,
    [
      ['Automated', 'automated', (totals) => totals.automatedExecutions],
      ['Manual', 'manual', (totals) => totals.manualExecutions],
    ],
    (row) =>
      `${row.name}: ${figure(row.totals.automatedExecutions)} automated, ${figure(row.totals.manualExecutions)} manual`,
  );
}

export function defectsByApplication(rows: readonly QualityApplicationRow[]): QaChart {
  return byApplication(
    'Defects by application',
    rows,
    [
      ['Critical', 'critical', (totals) => totals.criticalDefects],
      [
        'Other open defects',
        'other-defects',
        (totals) => Math.max(0, totals.openDefects - totals.criticalDefects),
      ],
    ],
    (row) =>
      `${row.name}: ${figure(row.totals.openDefects)} open, ${figure(row.totals.criticalDefects)} critical`,
  );
}

export function testResults(rows: readonly QualityApplicationRow[]): QaChart {
  return byApplication(
    'Test results overview',
    rows,
    [
      ['Passed', 'passed', (totals) => totals.passed],
      ['Failed', 'failed', (totals) => totals.failed],
    ],
    (row) =>
      `${row.name}: ${figure(row.totals.passed)} passed, ${figure(row.totals.failed)} failed`,
  );
}

const SEVERITIES: Record<DefectSeverity, string> = {
  CRITICAL: 'Critical',
  HIGH: 'High',
  MEDIUM: 'Medium',
  LOW: 'Low',
};

function placeholderChart(chart: QaChart): QaPlaceholder {
  return { kind: 'chart', chart: { ...chart, compact: true } };
}

export function placeholderFor(
  chart: QualityChart,
  dashboard: QualityApplicationDashboard,
): QaPlaceholder {
  const { totals, range } = dashboard;
  const trend = (
    title: string,
    kind: QaChart['kind'],
    readings: readonly Reading[],
    summary: string,
    extra: Partial<QaChart> = {},
  ) => placeholderChart(overTime(title, kind, dashboard, readings, summary, extra));

  switch (chart) {
    case 'TEST_EXECUTION_TRENDS':
      return trend(
        'Test execution trends',
        'line',
        [
          [
            'Test executions',
            'executions',
            (point) => point.automatedExecutions + point.manualExecutions,
          ],
        ],
        resultsSummary(dashboard),
      );
    case 'PASSED_VS_FAILED':
      return placeholderChart({
        title: 'Passed vs failed tests',
        kind: 'bar',
        categoryLabel: 'Period',
        categories: [periodText(range)],
        series: [
          { name: 'Passed', className: 'passed', data: [totals.passed] },
          { name: 'Failed', className: 'failed', data: [totals.failed] },
        ],
        stacked: true,
        summary: `${figure(totals.passed)} passed and ${figure(totals.failed)} failed tests in ${periodText(range)}; pass rate ${percent(totals.passRate)}.`,
      });
    case 'EXECUTION_HISTORY':
      return trend(
        'Test execution history',
        'column',
        [PASSED, FAILED],
        resultsSummary(dashboard),
        { stacked: true },
      );
    case 'AUTOMATED_EXECUTIONS':
      return trend(
        'Automated test executions',
        'column',
        [AUTOMATED],
        `${figure(totals.automatedExecutions)} automated test executions in ${periodText(range)}.`,
      );
    case 'AUTOMATION_COVERAGE':
      return trend(
        'Automation coverage',
        'line',
        [['Automation coverage', 'coverage', (point) => point.automationCoverage]],
        `${percent(totals.automationCoverage)} of the ${figure(totals.testCases)} test cases are automated.`,
        { percent: true },
      );
    case 'AUTOMATION_TRENDS':
      return trend('Automation trends', 'line', [AUTOMATED, MANUAL], activitySummary(dashboard));
    case 'MANUAL_EXECUTIONS':
      return trend(
        'Manual test executions',
        'column',
        [MANUAL],
        `${figure(totals.manualExecutions)} manual test executions in ${periodText(range)}.`,
      );
    case 'MANUAL_TEST_CASES':
      return totals.automationCoverage === null
        ? {
            kind: 'none',
            text: 'The sample figures do not say how many of the test cases are manual.',
          }
        : {
            kind: 'figure',
            value: figure(Math.round((totals.testCases * (100 - totals.automationCoverage)) / 100)),
            caption: `manual test cases of ${figure(totals.testCases)}; ${percent(totals.automationCoverage)} are automated`,
          };
    case 'MANUAL_TESTING_TRENDS':
      return trend(
        'Manual testing trends',
        'line',
        [MANUAL],
        `${figure(totals.manualExecutions)} manual test executions in ${periodText(range)}.`,
      );
    case 'MANUAL_HOURS_SAVED':
      return {
        kind: 'figure',
        value: hours(totals.manualHoursSaved),
        caption: `of manual testing saved by automation in ${periodText(range)}`,
      };
    case 'OPEN_DEFECTS':
      return trend('Open defects', 'line', [OPEN], defectSummary(dashboard));
    case 'DEFECT_SEVERITY':
      return placeholderChart({
        title: 'Defect severity distribution',
        kind: 'column',
        categoryLabel: 'Severity',
        categories: dashboard.defectsBySeverity.map((entry) => SEVERITIES[entry.severity]),
        series: [
          {
            name: 'Open defects',
            className: 'severity',
            data: dashboard.defectsBySeverity.map((entry) => entry.count),
            pointClasses: dashboard.defectsBySeverity.map((entry) => entry.severity.toLowerCase()),
          },
        ],
        summary: dashboard.defectsBySeverity
          .map((entry) => `${figure(entry.count)} ${SEVERITIES[entry.severity].toLowerCase()}`)
          .join(', '),
      });
    case 'DEFECT_TRENDS':
      return trend('Defect trends', 'column', [NEW, RESOLVED], defectSummary(dashboard));
    default:
      return {
        kind: 'none',
        text: 'The sample source has no figures for this chart. It appears once a Grafana panel is configured for it.',
      };
  }
}
