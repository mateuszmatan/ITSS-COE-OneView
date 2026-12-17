import { agileTotals } from '../testing/fixtures';
import {
  LATEST_PERIOD,
  NOT_MAPPED,
  NO_PILLAR,
  maturityKpis,
  periodChoices,
  periodLabel,
} from './agile-totals';

describe('agile totals', () => {
  const periods = [
    { key: 'LATEST', label: 'Latest assessment' },
    { key: '2026-H2', label: '2026 H2' },
  ];

  it('offers the periods of the dashboard, and the latest assessment before they are read', () => {
    expect(periodChoices(periods, 'LATEST')).toEqual(periods);
    expect(periodChoices(null, 'LATEST')).toEqual([LATEST_PERIOD]);
    expect(periodChoices([], 'LATEST')).toEqual([{ key: 'LATEST', label: 'Latest assessment' }]);
  });

  it('keeps the period of the address in the list when the dashboard does not know it', () => {
    expect(periodChoices(periods, '2025-H1')).toEqual([
      ...periods,
      { key: '2025-H1', label: '2025 H1' },
    ]);
    expect(periodChoices(undefined, '2026-H2')).toEqual([
      LATEST_PERIOD,
      { key: '2026-H2', label: '2026 H2' },
    ]);
  });

  it('labels a period and falls back to its key', () => {
    expect(periodLabel(periods, '2026-H2')).toBe('2026 H2');
    expect(periodLabel(periods, '2024-H1')).toBe('2024-H1');
  });

  it('turns the totals into the six key figures of the specification', () => {
    expect(maturityKpis(agileTotals(), 'bbh')).toEqual([
      { label: 'Total products', value: '12', hint: '1 not started' },
      { label: 'Assessments requested', value: '1', hint: 'waiting to be started' },
      { label: 'Assessments in progress', value: '4', hint: 'participation 64.5%' },
      { label: 'Completed assessments', value: '5', tone: 'success' },
      { label: 'Average agile maturity', value: '2.47', hint: 'Defined' },
      { label: 'Overdue assessments', value: '1', tone: 'danger' },
    ]);
  });

  it('names the key figures of a department as the specification does for Level 2', () => {
    expect(maturityKpis(agileTotals(), 'department').map((kpi) => kpi.label)).toEqual([
      'Total products',
      'Assessments requested',
      'In progress',
      'Completed assessments',
      'Average maturity',
      'Overdue assessments',
    ]);
  });

  it('says so when there are no results yet and does not alarm without overdue assessments', () => {
    const kpis = maturityKpis(
      agileTotals({
        overdue: 0,
        averageMaturity: null,
        maturityLabel: null,
        participationRate: null,
      }),
      'bbh',
    );

    expect(kpis[0].label).toBe('Total products');
    expect(kpis[2].hint).toBe('participation –');
    expect(kpis[4]).toEqual({
      label: 'Average agile maturity',
      value: '–',
      hint: 'No results yet',
    });
    expect(kpis[5]).toEqual({ label: 'Overdue assessments', value: '0', tone: 'info' });
  });

  it('has one wording for what is not assigned or mapped', () => {
    expect(NO_PILLAR).toBe('Not assigned');
    expect(NOT_MAPPED).toBe('Not mapped');
  });
});
