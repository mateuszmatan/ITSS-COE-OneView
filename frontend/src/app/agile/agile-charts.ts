import { RadarAxis } from '../shared/radar-chart';
import { MAX_MATURITY, figure, monthLabel, scoreText } from './agile-figures';
import {
  AgileExecutiveDashboard,
  AgileProductRow,
  CategoryAverage,
  MaturityCount,
  StatusCount,
} from './agile-models';
import { statusLabel } from './assessment-status';

interface AgileSeries {
  name: string;
  className: string;
  data: (number | null)[];
  pointClasses?: string[];
}

interface LegendEntry {
  className: string;
  label: string;
}

export interface AgileChart {
  title: string;
  kind: 'column' | 'bar';
  scale: 'count' | 'maturity';
  categoryLabel: string;
  categories: string[];
  series: AgileSeries[];
  summary: string;
  empty: string | null;
  legend?: LegendEntry[];
}

interface AgileRadar {
  title: string;
  axes: RadarAxis[];
  seriesLabel: string;
  comparisonLabel: string | null;
  summary: string;
  empty: string | null;
}

const BAR_ROW = 28;
const CHART_HEIGHT = 230;
const NO_RESULTS = 'No assessment in this scope has results yet.';

export function statusClass(status: string): string {
  return status.toLowerCase().replace(/_/g, '-');
}

export function chartValue(chart: AgileChart, value: number | null | undefined): string {
  return chart.scale === 'maturity' ? scoreText(value) : figure(value);
}

export function agileChartOptions(chart: AgileChart): Record<string, unknown> {
  const across = chart.kind === 'bar';
  const maturity = chart.scale === 'maturity';
  return {
    chart: {
      type: chart.kind,
      height: across
        ? Math.max(CHART_HEIGHT, chart.categories.length * BAR_ROW + 60)
        : CHART_HEIGHT,
      spacing: [10, 8, 8, 4],
    },
    xAxis: { categories: chart.categories, tickLength: 0 },
    yAxis: {
      min: 0,
      ...(maturity
        ? { max: MAX_MATURITY, tickInterval: 1 }
        : { minRange: 2, allowDecimals: false }),
      title: { text: null },
    },
    tooltip: {
      shared: true,
      headerFormat: '<b>{point.key}</b><br/>',
      pointFormat: `{series.name}: {point.y${maturity ? ':.2f' : ''}}<br/>`,
    },
    plotOptions: { series: { animation: false, borderWidth: 0, maxPointWidth: 26 } },
    series: chart.series.map(({ name, className, data, pointClasses }) => ({
      name,
      className,
      data: pointClasses ? data.map((y, index) => ({ y, className: pointClasses[index] })) : data,
    })),
  };
}

export function statusDistribution(counts: readonly StatusCount[]): AgileChart {
  return {
    title: 'Assessment status distribution',
    kind: 'column',
    scale: 'count',
    categoryLabel: 'Assessment status',
    categories: counts.map((entry) => statusLabel(entry.status)),
    series: [
      {
        name: 'Products',
        className: 'products',
        data: counts.map((entry) => entry.products),
        pointClasses: counts.map((entry) => statusClass(entry.status)),
      },
    ],
    summary: counts
      .map((entry) => `${statusLabel(entry.status)}: ${figure(entry.products)}`)
      .join(', '),
    empty: null,
  };
}

export function maturityDistribution(counts: readonly MaturityCount[]): AgileChart {
  return {
    title: 'Maturity distribution across products',
    kind: 'column',
    scale: 'count',
    categoryLabel: 'Maturity level',
    categories: counts.map((entry) => entry.label),
    series: [
      { name: 'Products', className: 'products', data: counts.map((entry) => entry.products) },
    ],
    summary: `Products by maturity level: ${counts
      .map((entry) => `${entry.label}: ${figure(entry.products)}`)
      .join(', ')}`,
    empty: counts.some((entry) => entry.products > 0) ? null : NO_RESULTS,
  };
}

export function maturityByDepartment(
  rows: AgileExecutiveDashboard['maturityByDepartment'],
): AgileChart {
  return {
    title: 'Agile maturity by department',
    kind: 'bar',
    scale: 'maturity',
    categoryLabel: 'Department',
    categories: rows.map((row) => row.name),
    series: [
      { name: 'Average maturity', className: 'maturity', data: rows.map((row) => row.average) },
    ],
    summary: rows.map((row) => `${row.name}: ${scoreText(row.average)}`).join('; '),
    empty: rows.some((row) => row.average !== null) ? null : NO_RESULTS,
  };
}

export function completionTrend(points: AgileExecutiveDashboard['completionTrend']): AgileChart {
  const requested = points.reduce((sum, point) => sum + point.requested, 0);
  const completed = points.reduce((sum, point) => sum + point.completed, 0);
  return {
    title: 'Assessment completion trends',
    kind: 'column',
    scale: 'count',
    categoryLabel: 'Month',
    categories: points.map((point) => monthLabel(point.month)),
    series: [
      { name: 'Requested', className: 'requested', data: points.map((point) => point.requested) },
      { name: 'Completed', className: 'completed', data: points.map((point) => point.completed) },
    ],
    summary: `${figure(requested)} assessments requested and ${figure(completed)} completed in the last ${points.length} months.`,
    empty:
      requested + completed > 0
        ? null
        : `No assessment was requested or completed in the last ${points.length} months.`,
  };
}

export function maturityByProduct(rows: readonly AgileProductRow[]): AgileChart {
  return {
    title: 'Maturity by product',
    kind: 'bar',
    scale: 'maturity',
    categoryLabel: 'Product',
    categories: rows.map((row) => row.name),
    series: [
      {
        name: 'Maturity',
        className: 'maturity',
        data: rows.map((row) => row.maturity),
        pointClasses: rows.map((row) => (row.preliminary ? 'preliminary' : 'final')),
      },
    ],
    summary: rows
      .map(
        (row) =>
          `${row.name}: ${scoreText(row.maturity)}${row.maturity !== null && row.preliminary ? ' (preliminary)' : ''}`,
      )
      .join('; '),
    empty: rows.some((row) => row.maturity !== null) ? null : NO_RESULTS,
    legend: rows.some((row) => row.maturity !== null && row.preliminary)
      ? [
          { className: 'final', label: 'Final, the assessment is completed' },
          { className: 'preliminary', label: 'Preliminary, the report is not final yet' },
        ]
      : [],
  };
}

export function legendOf(chart: AgileChart): LegendEntry[] {
  return (
    chart.legend ??
    (chart.series.length > 1
      ? chart.series.map((series) => ({ className: series.className, label: series.name }))
      : [])
  );
}

export function maturityOverview(categories: readonly CategoryAverage[]): AgileRadar {
  return {
    title: 'Agile maturity overview',
    axes: categories.map((category) => ({ label: category.name, value: category.average })),
    seriesLabel: 'Average maturity',
    comparisonLabel: null,
    summary: `Average maturity of each category on the scale 0 to ${MAX_MATURITY}. ${categories
      .map((category) => `${category.name}: ${scoreText(category.average)}`)
      .join('; ')}`,
    empty: categories.some((category) => category.average !== null) ? null : NO_RESULTS,
  };
}

export function categoryComparison(
  categories: readonly CategoryAverage[],
  department: string,
): AgileRadar {
  return {
    title: 'Maturity category comparison',
    axes: categories.map((category) => ({
      label: category.name,
      value: category.average,
      comparison: category.comparison,
    })),
    seriesLabel: department,
    comparisonLabel: 'BBH',
    summary: `Average maturity of each category of ${department} against all of BBH, on the scale 0 to ${MAX_MATURITY}. ${categories
      .map(
        (category) =>
          `${category.name}: ${scoreText(category.average)} against ${scoreText(category.comparison)}`,
      )
      .join('; ')}`,
    empty: categories.some((category) => category.average !== null || category.comparison !== null)
      ? null
      : NO_RESULTS,
  };
}
