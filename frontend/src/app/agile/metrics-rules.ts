import { formatDate } from '@angular/common';
import { optional } from '@common/shared/form-controls';
import { counted } from '@common/shared/formatting';
import { NONE } from './agile-figures';
import {
  AgileModel,
  AgileProductDashboard,
  BetterWhen,
  MetricStatus,
  MetricUse,
  MetricUseRequest,
  MetricsCatalogue,
} from './agile-models';
import { Reason, needs } from './agile-product-rules';

export type CatalogueMetric = MetricsCatalogue['metrics'][number];
export type MetricEvidence = MetricUse['evidence'][number];
export type Measurement = MetricUse['measurements'][number];
type MetricDescriptionKey = keyof CatalogueMetric['description'];
export type MetricGrouping = 'perspective' | 'category' | 'family';
type MetricTone = 'neutral' | 'warning' | 'success';
export type MetricUses = ReadonlyMap<string, MetricUse>;

export interface MetricGroup {
  key: string;
  name: string;
  question: string;
  has: (metric: CatalogueMetric) => boolean;
}

export interface GroupCount {
  total: number;
  implemented: number;
  planned: number;
}

interface MetricFilter {
  query: string;
  status: MetricStatus | null;
  group: MetricGroup | null;
}

export interface MetricValues {
  status: MetricStatus;
  owner: string;
  implementedSince: string;
  notes: string;
  evidence: MetricEvidence[];
  unit: string;
  target: number | null;
  betterWhen: BetterWhen | null;
}

interface MetricChange {
  delta: number;
  tone: 'good' | 'bad' | 'neutral';
}

interface Sparkline {
  width: number;
  height: number;
  points: string;
  last: { x: number; y: number };
  target: number | null;
}

export const METRIC_STATUSES: Record<MetricStatus, { label: string; tone: MetricTone }> = {
  NONE: { label: 'Not implemented', tone: 'neutral' },
  PLANNED: { label: 'Planned / in progress', tone: 'warning' },
  IMPLEMENTED: { label: 'Implemented', tone: 'success' },
};
export const METRIC_STATUS_KEYS: readonly MetricStatus[] = ['NONE', 'PLANNED', 'IMPLEMENTED'];

export const GROUPINGS: readonly { key: MetricGrouping; label: string }[] = [
  { key: 'perspective', label: 'Perspective' },
  { key: 'category', label: 'Maturity category' },
  { key: 'family', label: 'Family' },
];

export const BETTER_WHEN: Record<BetterWhen, string> = {
  LOWER: 'Lower is better',
  HIGHER: 'Higher is better',
};

export const NO_FAMILY = '-';
export const VALUES_BY_HAND = 'Values are entered by hand.';
export const NO_MATCH = 'No metrics match the selected filters.';
export const MEASUREMENTS_SHOWN = 8;
export const OWNER_MAX = 200;
export const NOTES_MAX = 4000;
export const UNIT_MAX = 50;
export const LABEL_MAX = 200;
export const EVIDENCE_URL_MAX = 2000;
export const EVIDENCE_URL = /^https?:\/\/\S+$/i;
export const EVIDENCE_URL_ERROR = 'An http or https address without spaces';
const LINK_TEXT_MAX = 38;

const CATEGORY_QUESTION = 'Maturity assessment category';
const FAMILY_QUESTION = 'Metrics family from the catalogue';
const OTHER_QUESTION = 'Metrics not belonging to a family';
const OTHER_METRICS = 'Other metrics';

const exact = new Intl.NumberFormat('en-GB', { maximumFractionDigits: 4 });
const signed = new Intl.NumberFormat('en-GB', {
  maximumFractionDigits: 4,
  signDisplay: 'exceptZero',
});

export function statusLabel(status: MetricStatus): string {
  return METRIC_STATUSES[status]?.label ?? status;
}

export function usesOf(uses: readonly MetricUse[]): MetricUses {
  return new Map(uses.map((use) => [use.metricCode, use]));
}

export function statusIn(uses: MetricUses, code: string): MetricStatus {
  return uses.get(code)?.status ?? 'NONE';
}

export function groupsOf(catalogue: MetricsCatalogue, grouping: MetricGrouping): MetricGroup[] {
  if (grouping === 'category') {
    return catalogue.categories.map((category) => ({
      key: category.key,
      name: category.name,
      question: CATEGORY_QUESTION,
      has: (metric) => metric.categories.includes(category.key),
    }));
  }
  if (grouping === 'family') {
    const known = new Set(catalogue.families.map((family) => family.key));
    return [
      ...catalogue.families.map((family) => ({
        key: family.key,
        name: family.name,
        question: FAMILY_QUESTION,
        has: (metric: CatalogueMetric) => metric.family === family.key,
      })),
      {
        key: NO_FAMILY,
        name: OTHER_METRICS,
        question: OTHER_QUESTION,
        has: (metric: CatalogueMetric) => !metric.family || !known.has(metric.family),
      },
    ];
  }
  return catalogue.perspectives.map((perspective) => ({
    key: perspective.key,
    name: perspective.name,
    question: perspective.question,
    has: (metric) => metric.perspectives.includes(perspective.key),
  }));
}

export function countOf(metrics: readonly CatalogueMetric[], uses: MetricUses): GroupCount {
  return metrics.reduce<GroupCount>(
    (count, metric) => {
      const status = statusIn(uses, metric.code);
      return {
        total: count.total + 1,
        implemented: count.implemented + (status === 'IMPLEMENTED' ? 1 : 0),
        planned: count.planned + (status === 'PLANNED' ? 1 : 0),
      };
    },
    { total: 0, implemented: 0, planned: 0 },
  );
}

export function groupCount(
  catalogue: MetricsCatalogue,
  group: MetricGroup,
  uses: MetricUses,
): GroupCount {
  return countOf(catalogue.metrics.filter(group.has), uses);
}

export function share(part: number, total: number): number {
  return total > 0 ? Math.round((part / total) * 100) : 0;
}

export function summaryText(count: GroupCount): string {
  return `${count.implemented} of ${count.total} catalogue metrics implemented, ${count.planned} planned`;
}

export function groupCountText(count: GroupCount): string {
  return `${count.implemented} of ${count.total} implemented · ${count.planned} planned`;
}

export function metricsInUse(catalogue: MetricsCatalogue, uses: MetricUses): CatalogueMetric[] {
  return catalogue.metrics
    .filter((metric) => statusIn(uses, metric.code) !== 'NONE')
    .sort((a, b) => a.code.localeCompare(b.code, 'en', { numeric: true }));
}

function namesOf(
  entries: readonly { key: string; name: string }[],
  keys: readonly string[],
): string[] {
  return keys.map((key) => entries.find((entry) => entry.key === key)?.name ?? key);
}

export function perspectiveNames(catalogue: MetricsCatalogue, metric: CatalogueMetric): string[] {
  return namesOf(catalogue.perspectives, metric.perspectives);
}

export function categoryNames(catalogue: MetricsCatalogue, metric: CatalogueMetric): string[] {
  return namesOf(catalogue.categories, metric.categories);
}

export function familyName(catalogue: MetricsCatalogue, metric: CatalogueMetric): string | null {
  if (!metric.family) {
    return null;
  }
  return catalogue.families.find((family) => family.key === metric.family)?.name ?? metric.family;
}

export function efficacyName(catalogue: MetricsCatalogue, metric: CatalogueMetric): string | null {
  if (!metric.efficacy) {
    return null;
  }
  return namesOf(catalogue.efficacy, [metric.efficacy])[0];
}

export function searchText(catalogue: MetricsCatalogue, metric: CatalogueMetric): string {
  return [
    metric.code,
    metric.title,
    metric.metricName,
    metric.alternativeNames,
    metric.levels,
    ...categoryNames(catalogue, metric),
    ...perspectiveNames(catalogue, metric),
  ]
    .filter((part): part is string => !!part)
    .join(' ')
    .toLowerCase();
}

export function filterMetrics(
  catalogue: MetricsCatalogue,
  uses: MetricUses,
  filter: MetricFilter,
): CatalogueMetric[] {
  const query = filter.query.trim().toLowerCase();
  return catalogue.metrics.filter(
    (metric) =>
      (!filter.group || filter.group.has(metric)) &&
      (!filter.status || statusIn(uses, metric.code) === filter.status) &&
      (!query || searchText(catalogue, metric).includes(query)),
  );
}

export function showingText(shown: number, total: number): string {
  return `Showing ${shown} of ${total} metrics`;
}

export function evidenceCountText(count: number): string {
  return counted(count, 'evidence link');
}

export function linkType(url: string | null | undefined): string {
  const address = (url ?? '').toLowerCase();
  if (address.includes('powerbi.com')) {
    return 'Power BI';
  }
  if (address.includes('grafana') || address.includes('/d-solo/')) {
    return 'Grafana';
  }
  if (address.includes('sonar')) {
    return 'SonarQube';
  }
  if (address.includes('jenkins')) {
    return 'Jenkins';
  }
  if (address.includes('confluence') || address.includes('/wiki/')) {
    return 'Confluence';
  }
  if (address.includes('jira') || address.includes('/browse/') || address.includes('rapidview')) {
    return 'Jira';
  }
  if (address.includes('forms.office.com') || address.includes('forms.microsoft.com')) {
    return 'Forms';
  }
  if (address.includes('sharepoint.com') || address.includes('onedrive')) {
    if (/:x:|\.xlsx|excel/.test(address)) {
      return 'Excel';
    }
    if (/:p:|\.pptx/.test(address)) {
      return 'PowerPoint';
    }
    return /:w:|\.docx/.test(address) ? 'Word' : 'SharePoint';
  }
  return 'Link';
}

function withParameter(url: string, parameter: string): string {
  const hash = url.indexOf('#');
  const address = hash < 0 ? url : url.slice(0, hash);
  const fragment = hash < 0 ? '' : url.slice(hash);
  return `${address}${address.includes('?') ? '&' : '?'}${parameter}${fragment}`;
}

function hostOf(address: string): string {
  try {
    return new URL(address).hostname.toLowerCase();
  } catch {
    return '';
  }
}

function onDomain(host: string, domain: string): boolean {
  return host === domain || host.endsWith(`.${domain}`);
}

function embeddable(address: string, type: string): boolean {
  const host = hostOf(address);
  switch (type) {
    case 'Power BI':
      return onDomain(host, 'powerbi.com');
    case 'Grafana':
      return (
        onDomain(host, 'bbh.com') && host.split('.').some((label) => label.startsWith('grafana'))
      );
    case 'Excel':
    case 'Word':
    case 'PowerPoint':
      return onDomain(host, 'sharepoint.com');
    default:
      return false;
  }
}

export function embedUrl(url: string | null | undefined): string | null {
  const address = url ?? '';
  if (!EVIDENCE_URL.test(address)) {
    return null;
  }
  const type = linkType(address);
  if (!embeddable(address, type)) {
    return null;
  }
  if (type === 'Power BI') {
    if (address.includes('reportEmbed')) {
      return address.includes('autoAuth') ? address : withParameter(address, 'autoAuth=true');
    }
    const report = /groups\/([^/]+)\/reports\/([^/?#]+)/i.exec(address);
    if (!report) {
      return null;
    }
    const group = report[1] !== 'me' ? `&groupId=${report[1]}` : '';
    return `https://app.powerbi.com/reportEmbed?reportId=${report[2]}${group}&autoAuth=true`;
  }
  if (type === 'Grafana') {
    return address.includes('kiosk') ? address : withParameter(address, 'kiosk');
  }
  if (type === 'Excel' || type === 'Word' || type === 'PowerPoint') {
    return /[?&]action=/i.test(address)
      ? address.replace(/([?&])action=[^&#]*/i, '$1action=embedview')
      : withParameter(address, 'action=embedview');
  }
  return null;
}

export function evidenceText(evidence: MetricEvidence): string {
  const label = evidence.label?.trim();
  if (label) {
    return label;
  }
  const address = evidence.url.replace(/^https?:\/\//i, '');
  return address.length > LINK_TEXT_MAX ? `${address.slice(0, LINK_TEXT_MAX)}…` : address;
}

export function measurementsOf(use: MetricUse | null | undefined): Measurement[] {
  return [...(use?.measurements ?? [])].sort((a, b) => a.date.localeCompare(b.date));
}

export function recentMeasurements(use: MetricUse | null | undefined): Measurement[] {
  return measurementsOf(use).reverse().slice(0, MEASUREMENTS_SHOWN);
}

export function olderText(use: MetricUse | null | undefined): string | null {
  const older = measurementsOf(use).length - MEASUREMENTS_SHOWN;
  return older > 0 ? `${counted(older, 'older measurement')} not listed` : null;
}

export function latestOf(use: MetricUse | null | undefined): Measurement | null {
  return measurementsOf(use).at(-1) ?? null;
}

export function changeOf(use: MetricUse | null | undefined): MetricChange | null {
  const measurements = measurementsOf(use);
  if (measurements.length < 2) {
    return null;
  }
  const delta =
    measurements[measurements.length - 1].value - measurements[measurements.length - 2].value;
  if (delta === 0) {
    return null;
  }
  const better = use?.betterWhen;
  const tone = !better ? 'neutral' : (better === 'HIGHER') === delta > 0 ? 'good' : 'bad';
  return { delta, tone };
}

export function numberText(value: number | null | undefined): string {
  return typeof value === 'number' ? exact.format(value) : NONE;
}

export function changeText(delta: number): string {
  return signed.format(delta);
}

export function valueText(
  value: number | null | undefined,
  unit: string | null | undefined,
): string {
  if (typeof value !== 'number') {
    return NONE;
  }
  return unit?.trim() ? `${numberText(value)} ${unit.trim()}` : numberText(value);
}

export function targetText(use: MetricUse | null | undefined): string {
  return valueText(use?.target, use?.unit);
}

export function betterText(betterWhen: BetterWhen | null | undefined): string {
  return betterWhen ? BETTER_WHEN[betterWhen] : '';
}

export function sparkline(
  measurements: readonly Measurement[],
  target: number | null | undefined,
  width = 140,
  height = 36,
): Sparkline | null {
  if (measurements.length === 0) {
    return null;
  }
  const values = measurements.map((measurement) => measurement.value);
  const goal = typeof target === 'number' ? target : null;
  const range = goal === null ? values : [...values, goal];
  let low = Math.min(...range);
  let high = Math.max(...range);
  if (high === low) {
    high += 1;
    low -= 1;
  }
  const x = (index: number) =>
    values.length === 1 ? width / 2 : 3 + (index * (width - 6)) / (values.length - 1);
  const y = (value: number) => height - 4 - ((value - low) / (high - low)) * (height - 8);
  const round = (value: number) => Math.round(value * 100) / 100;
  return {
    width,
    height,
    points: values.map((value, index) => `${round(x(index))},${round(y(value))}`).join(' '),
    last: { x: round(x(values.length - 1)), y: round(y(values[values.length - 1])) },
    target: goal === null ? null : round(y(goal)),
  };
}

export const DESCRIPTION_SECTIONS: readonly {
  key: MetricDescriptionKey;
  title: string;
  wide: boolean;
}[] = [
  { key: 'why', title: 'Why it matters?', wide: true },
  { key: 'level', title: 'Metric level', wide: false },
  { key: 'category', title: 'Metric category', wide: false },
  { key: 'use', title: 'Intended use', wide: true },
  { key: 'measure', title: 'How to measure', wide: true },
  { key: 'source', title: 'Data source', wide: false },
  { key: 'interpretation', title: 'Interpretation', wide: false },
  { key: 'risks', title: 'Risks', wide: true },
  { key: 'antiPatterns', title: 'Anti-patterns', wide: false },
  { key: 'other', title: 'Other', wide: false },
  { key: 'examples', title: 'Examples', wide: true },
];

export function hasContent(html: string | null | undefined): boolean {
  if (!html) {
    return false;
  }
  return (
    html
      .replace(/<[^>]+>/g, '')
      .replace(/&nbsp;| /g, ' ')
      .trim().length > 0 || /<img/i.test(html)
  );
}

export function valuesOf(use: MetricUse | null | undefined): MetricValues {
  return {
    status: use?.status ?? 'NONE',
    owner: use?.owner ?? '',
    implementedSince: use?.implementedSince ?? '',
    notes: use?.notes ?? '',
    evidence: (use?.evidence ?? []).map((evidence) => ({ ...evidence })),
    unit: use?.unit ?? '',
    target: use?.target ?? null,
    betterWhen: use?.betterWhen ?? null,
  };
}

export function requestOf(values: MetricValues, version: number | null): MetricUseRequest {
  return {
    status: values.status,
    owner: optional(values.owner),
    implementedSince: optional(values.implementedSince),
    notes: optional(values.notes),
    unit: optional(values.unit),
    target:
      typeof values.target === 'number' && Number.isFinite(values.target) ? values.target : null,
    betterWhen: values.betterWhen,
    evidence: values.evidence.map((evidence) => ({
      label: optional(evidence.label),
      url: evidence.url.trim(),
    })),
    version,
  };
}

export function manageReason(dashboard: AgileProductDashboard, model: AgileModel | null): Reason {
  return needs(dashboard, model, 'MANAGE_METRICS');
}

export function readOnlyText(reason: string): string {
  return `${reason} The metrics are shown read-only.`;
}

export function today(now: Date = new Date()): string {
  return formatDate(now, 'yyyy-MM-dd', 'en-US');
}
