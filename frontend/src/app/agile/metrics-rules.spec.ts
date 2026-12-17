import { agileProductDashboard, fourMetricCatalogue, metricUse } from '../testing/fixtures';
import {
  GROUPINGS,
  MEASUREMENTS_SHOWN,
  NO_FAMILY,
  betterText,
  categoryNames,
  changeOf,
  changeText,
  DESCRIPTION_SECTIONS,
  countOf,
  embedUrl,
  evidenceCountText,
  evidenceText,
  familyName,
  filterMetrics,
  groupCount,
  groupCountText,
  groupsOf,
  hasContent,
  latestOf,
  linkType,
  manageReason,
  measurementsOf,
  metricsInUse,
  numberText,
  olderText,
  perspectiveNames,
  readOnlyText,
  recentMeasurements,
  requestOf,
  searchText,
  share,
  showingText,
  sparkline,
  statusIn,
  statusLabel,
  summaryText,
  targetText,
  today,
  usesOf,
  valueText,
  valuesOf,
} from './metrics-rules';

const catalogue = fourMetricCatalogue();
const uses = usesOf([
  metricUse({ metricCode: 'M07', status: 'IMPLEMENTED' }),
  metricUse({ metricCode: 'M09', status: 'PLANNED', evidence: [], measurements: [] }),
  metricUse({ metricCode: 'M20', status: 'NONE', evidence: [], measurements: [] }),
]);
const metric = (code: string) => catalogue.metrics.find((entry) => entry.code === code)!;
const days = (...values: number[]) =>
  values.map((value, index) => ({ date: `2026-0${index + 1}-01`, value }));

describe('metrics rules', () => {
  it('labels the three statuses of a metric as the contract does', () => {
    expect(
      ['NONE', 'PLANNED', 'IMPLEMENTED'].map((status) => statusLabel(status as never)),
    ).toEqual(['Not implemented', 'Planned / in progress', 'Implemented']);
    expect(statusIn(uses, 'M07')).toBe('IMPLEMENTED');
    expect(statusIn(uses, 'M01')).toBe('NONE');
    expect(GROUPINGS.map((grouping) => grouping.label)).toEqual([
      'Perspective',
      'Maturity category',
      'Family',
    ]);
  });

  it('groups the catalogue by perspective, maturity category and family and counts each group', () => {
    const counted = (grouping: 'perspective' | 'category' | 'family') =>
      groupsOf(catalogue, grouping).map((group) => [
        group.name,
        group.question,
        groupCount(catalogue, group, uses),
      ]);

    expect(counted('perspective')).toEqual([
      [
        'Flow & Speed',
        'How smoothly and quickly does work move?',
        { total: 2, implemented: 1, planned: 1 },
      ],
      ['Predictability', 'Do we deliver what we plan?', { total: 1, implemented: 1, planned: 0 }],
      ['Quality & Stability', 'Is what we ship solid?', { total: 1, implemented: 0, planned: 0 }],
      [
        'Team Efficacy',
        'Does the team have focus, autonomy and stability?',
        { total: 3, implemented: 0, planned: 1 },
      ],
    ]);
    expect(counted('category')).toEqual([
      ['Value delivery', 'Maturity assessment category', { total: 1, implemented: 1, planned: 0 }],
      [
        'Team empowerment',
        'Maturity assessment category',
        { total: 2, implemented: 0, planned: 0 },
      ],
      [
        'Technical excellence',
        'Maturity assessment category',
        { total: 2, implemented: 1, planned: 1 },
      ],
    ]);
    expect(counted('family')).toEqual([
      [
        'Flow metrics',
        'Metrics family from the catalogue',
        { total: 2, implemented: 1, planned: 1 },
      ],
      [
        'Other metrics',
        'Metrics not belonging to a family',
        { total: 2, implemented: 0, planned: 0 },
      ],
    ]);
    expect(groupsOf(catalogue, 'family').at(-1)!.key).toBe(NO_FAMILY);
  });

  it('puts a metric of an unknown family among the other metrics', () => {
    const odd = fourMetricCatalogue({
      metrics: [{ ...metric('M07'), family: 'retired' }],
    });

    expect(groupsOf(odd, 'family').map((group) => groupCount(odd, group, uses).total)).toEqual([
      0, 1,
    ]);
  });

  it('sums up the catalogue and a group in words and shares', () => {
    const all = countOf(catalogue.metrics, uses);

    expect(summaryText(all)).toBe('1 of 4 catalogue metrics implemented, 1 planned');
    expect(groupCountText({ total: 3, implemented: 0, planned: 1 })).toBe(
      '0 of 3 implemented · 1 planned',
    );
    expect(share(1, 3)).toBe(33);
    expect(share(2, 3)).toBe(67);
    expect(share(0, 0)).toBe(0);
  });

  it('counts only codes of the catalogue', () => {
    const stray = usesOf([metricUse({ metricCode: 'X99', status: 'IMPLEMENTED' })]);

    expect(countOf(catalogue.metrics, stray)).toEqual({ total: 4, implemented: 0, planned: 0 });
    expect(metricsInUse(catalogue, stray)).toEqual([]);
  });

  it('lists the metrics in use, planned or implemented, by number', () => {
    const later = usesOf([
      metricUse({ metricCode: 'M20', status: 'PLANNED' }),
      metricUse({ metricCode: 'M07', status: 'IMPLEMENTED' }),
      metricUse({ metricCode: 'M01', status: 'NONE' }),
    ]);

    expect(metricsInUse(catalogue, later).map((entry) => entry.code)).toEqual(['M07', 'M20']);
  });

  it('names perspectives, categories, the family and keeps unknown keys readable', () => {
    expect(perspectiveNames(catalogue, metric('M09'))).toEqual(['Flow & Speed', 'Team Efficacy']);
    expect(categoryNames(catalogue, metric('M07'))).toEqual([
      'Value delivery',
      'Technical excellence',
    ]);
    expect(familyName(catalogue, metric('M07'))).toBe('Flow metrics');
    expect(familyName(catalogue, metric('M01'))).toBeNull();
    expect(perspectiveNames(catalogue, { ...metric('M01'), perspectives: ['new'] })).toEqual([
      'new',
    ]);
  });

  it('searches number, title, names, level, category and perspective names', () => {
    const found = (query: string) =>
      filterMetrics(catalogue, uses, { query, status: null, group: null }).map((m) => m.code);

    expect(searchText(catalogue, metric('M09'))).toContain('wip limit');
    expect(found('m09')).toEqual(['M09']);
    expect(found('lead time')).toEqual(['M07']);
    expect(found('Lead Time for Changes')).toEqual(['M07']);
    expect(found('cycle time')).toEqual(['M07']);
    expect(found('team product')).toEqual(['M01', 'M07']);
    expect(found('empowerment')).toEqual(['M01', 'M20']);
    expect(found('predictability')).toEqual(['M07']);
    expect(found('  ')).toEqual(['M01', 'M07', 'M09', 'M20']);
    expect(found('nothing like this')).toEqual([]);
  });

  it('filters by status and group together with the search', () => {
    const team = groupsOf(catalogue, 'perspective').find((group) => group.key === 'team')!;
    const shown = (status: 'NONE' | 'PLANNED' | 'IMPLEMENTED' | null, query = '') =>
      filterMetrics(catalogue, uses, { query, status, group: team }).map((m) => m.code);

    expect(shown(null)).toEqual(['M01', 'M09', 'M20']);
    expect(shown('NONE')).toEqual(['M01', 'M20']);
    expect(shown('PLANNED')).toEqual(['M09']);
    expect(shown('IMPLEMENTED')).toEqual([]);
    expect(shown('NONE', 'stability')).toEqual(['M01', 'M20']);
    expect(shown('NONE', 'team stability')).toEqual(['M20']);
    expect(showingText(2, 33)).toBe('Showing 2 of 33 metrics');
  });

  it.each([
    ['https://app.powerbi.com/groups/me/reports/abc', 'Power BI'],
    ['https://grafana.bbh.com/d/lead-time', 'Grafana'],
    ['https://monitor.bbh.com/d-solo/x?panelId=2', 'Grafana'],
    ['https://sonar.bbh.com/dashboard?id=cert', 'SonarQube'],
    ['https://jenkins.bbh.com/job/cert', 'Jenkins'],
    ['https://tools.bbh.com/confluence/spaces/DW', 'Confluence'],
    ['https://tools.bbh.com/browse/CERT-1', 'Jira'],
    ['https://forms.office.com/r/abc', 'Forms'],
    ['https://bbh.sharepoint.com/:x:/r/sites/team/book.xlsx', 'Excel'],
    ['https://bbh.sharepoint.com/:p:/r/sites/team/deck', 'PowerPoint'],
    ['https://bbh.sharepoint.com/:w:/r/sites/team/brief', 'Word'],
    ['https://bbh.sharepoint.com/sites/team', 'SharePoint'],
    ['https://example.com/report', 'Link'],
  ])('names the kind of %s as %s', (url, type) => {
    expect(linkType(url)).toBe(type);
  });

  it.each([
    [
      'https://app.powerbi.com/groups/7f1/reports/9ab/ReportSection',
      'https://app.powerbi.com/reportEmbed?reportId=9ab&groupId=7f1&autoAuth=true',
    ],
    [
      'https://app.powerbi.com/groups/me/reports/9ab?ctid=1',
      'https://app.powerbi.com/reportEmbed?reportId=9ab&autoAuth=true',
    ],
    [
      'https://app.powerbi.com/reportEmbed?reportId=9ab',
      'https://app.powerbi.com/reportEmbed?reportId=9ab&autoAuth=true',
    ],
    [
      'https://app.powerbi.com/reportEmbed?reportId=9ab&autoAuth=true',
      'https://app.powerbi.com/reportEmbed?reportId=9ab&autoAuth=true',
    ],
    ['https://grafana.bbh.com/d/lead-time', 'https://grafana.bbh.com/d/lead-time?kiosk'],
    [
      'https://grafana.bbh.com/d/lead-time?var-team=cert#panel',
      'https://grafana.bbh.com/d/lead-time?var-team=cert&kiosk#panel',
    ],
    ['https://grafana.bbh.com/d/lead-time?kiosk', 'https://grafana.bbh.com/d/lead-time?kiosk'],
    ['https://grafana-prod.bbh.com/d/lead-time', 'https://grafana-prod.bbh.com/d/lead-time?kiosk'],
    [
      'https://bbh.sharepoint.com/:x:/r/sites/team/book.xlsx?d=1&action=default&web=1',
      'https://bbh.sharepoint.com/:x:/r/sites/team/book.xlsx?d=1&action=embedview&web=1',
    ],
    [
      'https://bbh.sharepoint.com/:p:/r/sites/team/deck.pptx',
      'https://bbh.sharepoint.com/:p:/r/sites/team/deck.pptx?action=embedview',
    ],
  ])('previews %s inline as %s', (url, embedded) => {
    expect(embedUrl(url)).toBe(embedded);
  });

  it.each([
    'https://app.powerbi.com/home',
    'https://bbh.sharepoint.com/sites/team',
    'https://tools.bbh.com/browse/CERT-1',
    'javascript:alert(1)//grafana',
    'ftp://grafana.bbh.com/d/x',
    'https://login.example.net/grafana-sso',
    'https://grafana.attacker.example/login',
    'https://grafana-sso.evil.net/d/x',
    'https://grafana.bbh.com.evil.net/d/x',
    'https://grafana.example.com/d/sample-adx/releases',
    'https://monitor.example.net/d-solo/x?panelId=2',
    'https://example.net/app.powerbi.com/groups/7f1/reports/9ab',
    'https://powerbi.com.example.net/groups/7f1/reports/9ab',
    'https://example.net/bbh.sharepoint.com/:x:/r/sites/team/book.xlsx',
    '',
  ])('has no inline preview for %s', (url) => {
    expect(embedUrl(url)).toBeNull();
  });

  it('shows the label of evidence or its shortened address', () => {
    expect(evidenceText({ label: ' Lead time ', url: 'https://grafana.bbh.com/d/x' })).toBe(
      'Lead time',
    );
    expect(evidenceText({ label: null, url: 'https://grafana.bbh.com/d/x' })).toBe(
      'grafana.bbh.com/d/x',
    );
    expect(
      evidenceText({ label: '', url: 'https://grafana.bbh.com/d/a-very-long-dashboard-address' }),
    ).toBe('grafana.bbh.com/d/a-very-long-dashboar…');
    expect(evidenceCountText(1)).toBe('1 evidence link');
    expect(evidenceCountText(0)).toBe('0 evidence links');
  });

  it('orders measurements oldest first and lists the latest eight newest first', () => {
    const use = metricUse({
      measurements: [
        { date: '2026-03-01', value: 3 },
        { date: '2026-01-01', value: 1 },
        ...Array.from({ length: 9 }, (_, index) => ({
          date: `2026-04-${String(index + 10)}`,
          value: index,
        })),
      ],
    });

    expect(
      measurementsOf(use)
        .slice(0, 2)
        .map((m) => m.date),
    ).toEqual(['2026-01-01', '2026-03-01']);
    expect(recentMeasurements(use)).toHaveLength(MEASUREMENTS_SHOWN);
    expect(recentMeasurements(use)[0].date).toBe('2026-04-18');
    expect(olderText(use)).toBe('3 older measurements not listed');
    expect(olderText(metricUse())).toBeNull();
    expect(latestOf(use)?.date).toBe('2026-04-18');
    expect(latestOf(null)).toBeNull();
  });

  it('says whether the last change is good, bad or neither by the better direction', () => {
    expect(changeOf(metricUse({ betterWhen: 'LOWER', measurements: days(7.5, 6) }))).toEqual({
      delta: -1.5,
      tone: 'good',
    });
    expect(changeOf(metricUse({ betterWhen: 'HIGHER', measurements: days(7.5, 6) }))?.tone).toBe(
      'bad',
    );
    expect(changeOf(metricUse({ betterWhen: 'HIGHER', measurements: days(1, 2) }))?.tone).toBe(
      'good',
    );
    expect(changeOf(metricUse({ betterWhen: null, measurements: days(1, 2) }))?.tone).toBe(
      'neutral',
    );
    expect(changeOf(metricUse({ measurements: days(2, 2) }))).toBeNull();
    expect(changeOf(metricUse({ measurements: days(2) }))).toBeNull();
    expect(changeText(-1.5)).toBe('-1.5');
    expect(changeText(0.30000000000000004)).toBe('+0.3');
  });

  it('writes values, targets and the better direction with their unit', () => {
    expect(numberText(1234.56789)).toBe('1,234.5679');
    expect(valueText(6, 'days')).toBe('6 days');
    expect(valueText(80, ' ')).toBe('80');
    expect(valueText(null, 'days')).toBe('–');
    expect(targetText(metricUse())).toBe('5 days');
    expect(targetText(metricUse({ target: null }))).toBe('–');
    expect(betterText('LOWER')).toBe('Lower is better');
    expect(betterText(null)).toBe('');
  });

  it('draws a sparkline that fits the values and the target', () => {
    const line = sparkline(days(10, 20), 30, 100, 40)!;

    expect(line.points).toBe('3,36 97,20');
    expect(line.last).toEqual({ x: 97, y: 20 });
    expect(line.target).toBe(4);
    expect(sparkline(days(5), null, 100, 40)).toEqual({
      width: 100,
      height: 40,
      points: '50,20',
      last: { x: 50, y: 20 },
      target: null,
    });
    expect(sparkline([], 5)).toBeNull();
  });

  it('turns a use into form values and the values into the body of the save', () => {
    const values = valuesOf(
      metricUse({
        owner: null,
        notes: 'Weekly',
        evidence: [{ label: null, url: 'https://grafana.bbh.com/d/x' }],
      }),
    );

    expect(values).toEqual({
      status: 'IMPLEMENTED',
      owner: '',
      implementedSince: '2026-06-01',
      notes: 'Weekly',
      evidence: [{ label: null, url: 'https://grafana.bbh.com/d/x' }],
      unit: 'days',
      target: 5,
      betterWhen: 'LOWER',
    });
    expect(valuesOf(null).status).toBe('NONE');
    expect(
      requestOf(
        {
          ...values,
          owner: '  Scrum master ',
          implementedSince: '',
          unit: ' ',
          target: Number.NaN,
          evidence: [{ label: ' ', url: ' https://grafana.bbh.com/d/x ' }],
        },
        3,
      ),
    ).toEqual({
      status: 'IMPLEMENTED',
      owner: 'Scrum master',
      implementedSince: null,
      notes: 'Weekly',
      unit: null,
      target: null,
      betterWhen: 'LOWER',
      evidence: [{ label: null, url: 'https://grafana.bbh.com/d/x' }],
      version: 3,
    });
  });

  it('knows which catalogue sections have content', () => {
    expect(hasContent('<p>&nbsp;</p>')).toBe(false);
    expect(hasContent('<p>\u00a0</p>')).toBe(false);
    expect(hasContent('')).toBe(false);
    expect(hasContent(null)).toBe(false);
    expect(hasContent('<p><img src="data:image/png;base64,x"></p>')).toBe(true);
    expect(hasContent('<ul><li>Team</li></ul>')).toBe(true);
    expect(DESCRIPTION_SECTIONS.map((section) => section.title)).toEqual([
      'Why it matters?',
      'Metric level',
      'Metric category',
      'Intended use',
      'How to measure',
      'Data source',
      'Interpretation',
      'Risks',
      'Anti-patterns',
      'Other',
      'Examples',
    ]);
  });

  it('allows editing only with the permission Manage metrics and says why otherwise', () => {
    const editor = agileProductDashboard({ permissions: ['VIEW_PRODUCT', 'MANAGE_METRICS'] });
    const viewer = agileProductDashboard({ permissions: ['VIEW_PRODUCT'] });

    expect(manageReason(editor, null)).toBeNull();
    expect(manageReason(viewer, null)).toBe(
      'You need the permission Manage metrics for CertScanner.',
    );
    expect(readOnlyText('You need it.')).toBe('You need it. The metrics are shown read-only.');
  });

  it('writes today as a date of the form', () => {
    expect(today(new Date(2026, 11, 3, 23, 30))).toBe('2026-12-03');
  });
});
