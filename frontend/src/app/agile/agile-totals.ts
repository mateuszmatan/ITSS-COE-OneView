import { KpiItem } from '../shared/kpi-cards';
import { DEFAULT_PERIOD, figure, percentText, scoreText } from './agile-figures';
import { AgilePeriod, AgileTotals } from './agile-models';

export const LATEST_PERIOD: AgilePeriod = { key: DEFAULT_PERIOD, label: 'Latest assessment' };
export const NO_PILLAR = 'Not assigned';
export const NOT_MAPPED = 'Not mapped';

export function periodChoices(
  known: readonly AgilePeriod[] | null | undefined,
  chosen: string,
): AgilePeriod[] {
  const periods = known?.length ? [...known] : [LATEST_PERIOD];
  return periods.some((period) => period.key === chosen)
    ? periods
    : [...periods, { key: chosen, label: chosen.replace('-', ' ') }];
}

export function periodLabel(periods: readonly AgilePeriod[], key: string): string {
  return periods.find((period) => period.key === key)?.label ?? key;
}

export function maturityKpis(totals: AgileTotals, level: 'bbh' | 'department'): KpiItem[] {
  const bbh = level === 'bbh';
  return [
    {
      label: 'Total products',
      value: figure(totals.products),
      hint: `${figure(totals.notStarted)} not started`,
    },
    {
      label: 'Assessments requested',
      value: figure(totals.requested),
      hint: 'waiting to be started',
    },
    {
      label: bbh ? 'Assessments in progress' : 'In progress',
      value: figure(totals.inProgress),
      hint: `participation ${percentText(totals.participationRate)}`,
    },
    { label: 'Completed assessments', value: figure(totals.completed), tone: 'success' },
    {
      label: bbh ? 'Average agile maturity' : 'Average maturity',
      value: scoreText(totals.averageMaturity),
      hint: totals.maturityLabel ?? 'No results yet',
    },
    {
      label: 'Overdue assessments',
      value: figure(totals.overdue),
      tone: totals.overdue > 0 ? 'danger' : 'info',
    },
  ];
}
