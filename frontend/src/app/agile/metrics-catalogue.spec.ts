import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  buttonOf,
  choose,
  inputOf,
  optionsOf,
  selectOf,
  text,
  unexplained,
} from '@common/testing/dom';
import { fourMetricCatalogue, metricUse } from '../testing/fixtures';
import { MetricsCatalogueView } from './metrics-catalogue';
import { CatalogueMetric, groupsOf, usesOf } from './metrics-rules';

describe('MetricsCatalogueView', () => {
  let fixture: ComponentFixture<MetricsCatalogueView>;
  const catalogue = fourMetricCatalogue();
  const uses = usesOf([
    metricUse({ metricCode: 'M07', status: 'IMPLEMENTED' }),
    metricUse({
      metricCode: 'M09',
      status: 'PLANNED',
      evidence: [{ label: 'Board', url: 'https://tools.bbh.com/browse/CERT-1' }],
      measurements: [],
    }),
  ]);
  const team = groupsOf(catalogue, 'perspective').find((group) => group.key === 'team')!;

  beforeEach(async () => {
    fixture = TestBed.createComponent(MetricsCatalogueView);
    fixture.componentRef.setInput('catalogue', catalogue);
    fixture.componentRef.setInput('uses', uses);
    await fixture.whenStable();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const codes = () => [...page().querySelectorAll('.metric-card .code')].map(text);
  const showing = () => text(page().querySelector('.showing'));
  const card = (code: string) =>
    [...page().querySelectorAll<HTMLElement>('.metric-card')].find(
      (element) => text(element.querySelector('.code')) === code,
    )!;

  async function search(query: string) {
    const input = inputOf(page(), 'Search');
    input.value = query;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  it('shows a card for every metric of the catalogue with what the catalogue says of it', () => {
    expect(codes()).toEqual(['M01', 'M07', 'M09', 'M20']);
    expect(showing()).toBe('Showing 4 of 4 metrics');
    expect(page().querySelector('.showing')!.getAttribute('role')).toBe('status');

    const lead = card('M07');
    expect(text(lead.querySelector('ov-agile-metric-status'))).toBe('Implemented');
    expect(text(lead.querySelector('.family'))).toBe('Flow metrics');
    expect(text(lead.querySelector('.title'))).toBe('Lead Time');
    expect(text(lead.querySelector('.alternative'))).toBe(
      'Alternative names: Cycle time from commit',
    );
    expect([...lead.querySelectorAll('.perspective')].map(text)).toEqual([
      'Flow & Speed',
      'Predictability',
    ]);
    expect([...lead.querySelectorAll('.category')].map(text)).toEqual([
      'Value delivery',
      'Technical excellence',
    ]);
    expect(text(lead.querySelector('.level'))).toBe('Level: Team Product');
    expect(text(lead.querySelector('.evidence-count'))).toBe('1 evidence link');
    expect(lead.querySelector('ov-agile-metric-spark polyline')).not.toBeNull();
    expect(lead.getAttribute('aria-label')).toBe('Open Lead Time');

    const stability = card('M20');
    expect(text(stability.querySelector('ov-agile-metric-status'))).toBe('Not implemented');
    expect(stability.querySelector('.family')).toBeNull();
    expect(stability.querySelector('.alternative')).toBeNull();
    expect(text(stability.querySelector('.level'))).toBe('Level: –');
    expect(text(stability.querySelector('.evidence-count'))).toBe('0 evidence links');
    expect(stability.querySelector('ov-agile-metric-spark svg')).toBeNull();
    expect(unexplained(page())).toEqual([]);
  });

  it('searches number, title, names, level, categories and perspectives', async () => {
    await search('wip limit');
    expect(codes()).toEqual(['M09']);
    expect(showing()).toBe('Showing 1 of 4 metrics');

    await search('PREDICTABILITY');
    expect(codes()).toEqual(['M07']);

    await search('team empowerment');
    expect(codes()).toEqual(['M01', 'M20']);

    await search('no such metric');
    expect(codes()).toEqual([]);
    expect(text(page().querySelector('.no-match'))).toBe('No metrics match the selected filters.');
    expect(showing()).toBe('Showing 0 of 4 metrics');
  });

  it('filters by the status of the metric for the product', async () => {
    const status = selectOf(page(), 'Status');
    expect(optionsOf(status)).toEqual([
      'All statuses',
      'Not implemented',
      'Planned / in progress',
      'Implemented',
    ]);

    choose(status, 'Not implemented');
    await fixture.whenStable();
    expect(codes()).toEqual(['M01', 'M20']);

    choose(status, 'Planned / in progress');
    await fixture.whenStable();
    expect(codes()).toEqual(['M09']);

    choose(status, 'All statuses');
    await fixture.whenStable();
    expect(codes()).toEqual(['M01', 'M07', 'M09', 'M20']);
  });

  it('filters by the group chosen on a tile and lets the group filter go again', async () => {
    fixture.componentRef.setInput('group', team);
    await fixture.whenStable();

    expect(codes()).toEqual(['M01', 'M09', 'M20']);
    expect(text(page().querySelector('.group-filter'))).toBe('Team Efficacy Remove');

    const removed = vi.fn();
    fixture.componentInstance.group.subscribe(removed);
    buttonOf(page(), 'Remove the group filter Team Efficacy').click();
    await fixture.whenStable();

    expect(removed).toHaveBeenCalledWith(null);
    expect(page().querySelector('.group-filter')).toBeNull();
    expect(codes()).toHaveLength(4);
  });

  it('clears search, status and group at once', async () => {
    expect(page().querySelector('.clear')).toBeNull();
    fixture.componentRef.setInput('group', team);
    await search('team');
    choose(selectOf(page(), 'Status'), 'Not implemented');
    await fixture.whenStable();
    expect(codes()).toEqual(['M01', 'M20']);

    buttonOf(page(), 'Clear filters').click();
    await fixture.whenStable();

    expect(codes()).toEqual(['M01', 'M07', 'M09', 'M20']);
    expect(inputOf(page(), 'Search').value).toBe('');
    expect(selectOf(page(), 'Status').value).toBe('');
    expect(fixture.componentInstance.group()).toBeNull();
    expect(page().querySelector('.clear')).toBeNull();
  });

  it('opens a metric from its card', () => {
    const opened: CatalogueMetric[] = [];
    fixture.componentInstance.opened.subscribe((metric) => opened.push(metric));

    card('M09').click();

    expect(opened.map((metric) => metric.code)).toEqual(['M09']);
  });
});
