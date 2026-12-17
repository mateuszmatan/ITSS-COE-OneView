import { Option, figure } from '@common/shared/formatting';
import { QualityChartCategory, QualityRange, QualityStatus } from './qa-models';

export { notFound } from '@common/core/errors';
export { figure, percentText as percent } from '@common/shared/formatting';

export const DEFAULT_RANGE: QualityRange = '30d';

export const QUALITY_RANGES: readonly Option<QualityRange>[] = (
  ['7d', '30d', '90d', '180d', '365d'] as const
).map((value) => ({ value, label: `${value.slice(0, -1)} days` }));

export function rangeOf(value: string | null | undefined): QualityRange {
  return QUALITY_RANGES.find((range) => range.value === value)?.value ?? DEFAULT_RANGE;
}

export function periodText(range: QualityRange): string {
  return `the last ${range.slice(0, -1)} days`;
}

type StatusTone = 'success' | 'warning' | 'danger' | 'neutral';

const QUALITY_STATUS: Record<QualityStatus, { label: string; tone: StatusTone }> = {
  ON_TARGET: { label: 'On target', tone: 'success' },
  NEEDS_ATTENTION: { label: 'Needs attention', tone: 'warning' },
  AT_RISK: { label: 'At risk', tone: 'danger' },
  NO_DATA: { label: 'No data', tone: 'neutral' },
};

export function statusLook(status: QualityStatus): { label: string; tone: StatusTone } {
  return QUALITY_STATUS[status] ?? QUALITY_STATUS.NO_DATA;
}

export const QUALITY_CATEGORIES: readonly { key: QualityChartCategory; title: string }[] = [
  { key: 'TEST_EXECUTION', title: 'Test execution' },
  { key: 'AUTOMATED_TESTING', title: 'Automated testing' },
  { key: 'MANUAL_TESTING', title: 'Manual testing' },
  { key: 'QUALITY_ISSUES', title: 'Quality issues' },
];

export function hours(value: number | null | undefined): string {
  return typeof value === 'number' ? `${figure(value)} h` : '–';
}
