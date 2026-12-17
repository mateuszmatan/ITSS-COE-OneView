import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { GlobalPositionStrategy } from '@angular/cdk/overlay';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, text } from '@common/testing/dom';
import {
  agileModel,
  agileProductDashboard,
  fourMetricCatalogue,
  metricUse,
} from '../testing/fixtures';
import { AgileProductDashboard, MetricUse } from './agile-models';
import {
  AGILE_VIEW_AS_KEY,
  AgileViewer,
  VIEW_AS_HEADER,
  agileViewAsInterceptor,
} from './agile-viewer';
import { AgileMetricPanel, MetricPanelData } from './metrics-panel';
import { usesOf } from './metrics-rules';
import { AgileProductMetrics, rowsOf, tilesOf } from './metrics-tab';

const CATALOGUE = '/api/agile/metrics/catalogue';
const METRICS = '/api/agile/products/1/metrics';
const MANAGER = agileProductDashboard({ permissions: ['VIEW_PRODUCT', 'MANAGE_METRICS'] });
const catalogue = fourMetricCatalogue();
const inUse = () => [
  metricUse({ metricCode: 'M07', status: 'IMPLEMENTED' }),
  metricUse({
    metricCode: 'M09',
    status: 'PLANNED',
    owner: null,
    unit: null,
    target: null,
    betterWhen: null,
    evidence: [],
    measurements: [],
  }),
];

describe('AgileProductMetrics', () => {
  let fixture: ComponentFixture<AgileProductMetrics>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([agileViewAsInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileProductMetrics);
  });

  afterEach(() => {
    http.verify();
    vi.restoreAllMocks();
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
  });

  async function arrive() {
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  }

  async function show(dashboard: AgileProductDashboard = MANAGER, uses: MetricUse[] = inUse()) {
    fixture.componentRef.setInput('dashboard', dashboard);
    fixture.componentRef.setInput('model', agileModel());
    await arrive();
    http.expectOne(CATALOGUE).flush(catalogue);
    http.expectOne(METRICS).flush(uses);
    await fixture.whenStable();
  }

  const page = () => fixture.nativeElement as HTMLElement;
  const tiles = () => [...page().querySelectorAll<HTMLButtonElement>('button.tile')];
  const tile = (name: string) =>
    tiles().find((element) => text(element.querySelector('.tile-name')) === name)!;
  const tileNames = () => tiles().map((element) => text(element.querySelector('.tile-name')));
  const tileCounts = () => tiles().map((element) => text(element.querySelector('.tile-counts')));
  const cards = () => [...page().querySelectorAll('.metric-card .code')].map(text);
  const rows = () => [...page().querySelectorAll<HTMLElement>('tr.metric-row')];
  const cell = (row: HTMLElement, name: string) => row.querySelector<HTMLElement>(`td.${name}`)!;

  async function groupBy(label: string) {
    buttonOf(page(), label).click();
    await fixture.whenStable();
  }

  async function pick(name: string) {
    tile(name).click();
    await fixture.whenStable();
  }

  it('sums up how many catalogue metrics are implemented and planned', async () => {
    await show();

    expect(text(page().querySelector('.summary-text'))).toBe(
      '1 of 4 catalogue metrics implemented, 1 planned',
    );
    expect([...page().querySelectorAll('.legend span')].map(text)).toEqual([
      'Implemented',
      'Planned / in progress',
      'Not implemented',
    ]);
  });

  it('shows a tile per perspective with the share implemented and planned and the counts', async () => {
    await show();

    expect(tileNames()).toEqual([
      'Flow & Speed',
      'Predictability',
      'Quality & Stability',
      'Team Efficacy',
    ]);
    expect(tileCounts()).toEqual([
      '1 of 2 implemented · 1 planned',
      '1 of 1 implemented · 0 planned',
      '0 of 1 implemented · 0 planned',
      '0 of 3 implemented · 1 planned',
    ]);
    expect(tiles().map((element) => text(element.querySelector('.tile-figure')))).toEqual([
      '50% implemented',
      '100% implemented',
      '0% implemented',
      '0% implemented',
    ]);
    expect(text(tile('Flow & Speed').querySelector('.tile-question'))).toBe(
      'How smoothly and quickly does work move?',
    );
    const team = tile('Team Efficacy');
    expect(team.querySelector<HTMLElement>('.share .implemented')!.style.width).toBe('0%');
    expect(team.querySelector<HTMLElement>('.share .planned')!.style.width).toBe('33%');
    expect(
      tile('Flow & Speed').querySelector<HTMLElement>('.share .implemented')!.style.width,
    ).toBe('50%');
  });

  it('groups by maturity category and by family on request', async () => {
    await show();
    const toggles = [...page().querySelectorAll('.group-by [role=radio]')];
    expect(toggles.map(text)).toEqual(['Perspective', 'Maturity category', 'Family']);
    expect(toggles[0].getAttribute('aria-checked')).toBe('true');

    await groupBy('Maturity category');

    expect(tileNames()).toEqual(['Value delivery', 'Team empowerment', 'Technical excellence']);
    expect(tileCounts()).toEqual([
      '1 of 1 implemented · 0 planned',
      '0 of 2 implemented · 0 planned',
      '1 of 2 implemented · 1 planned',
    ]);
    expect(text(tile('Value delivery').querySelector('.tile-question'))).toBe(
      'Maturity assessment category',
    );

    await groupBy('Family');

    expect(tileNames()).toEqual(['Flow metrics', 'Other metrics']);
    expect(tileCounts()).toEqual([
      '1 of 2 implemented · 1 planned',
      '0 of 2 implemented · 0 planned',
    ]);
  });

  it('shows only the metrics of a chosen group in the catalogue until the group is chosen again', async () => {
    await show();
    expect(cards()).toEqual(['M01', 'M07', 'M09', 'M20']);

    await pick('Team Efficacy');

    expect(tile('Team Efficacy').getAttribute('aria-pressed')).toBe('true');
    expect(tile('Team Efficacy').classList).toContain('chosen');
    expect(tile('Flow & Speed').getAttribute('aria-pressed')).toBe('false');
    expect(cards()).toEqual(['M01', 'M09', 'M20']);
    expect(text(page().querySelector('.showing'))).toBe('Showing 3 of 4 metrics');
    expect(text(page().querySelector('.group-filter'))).toContain('Team Efficacy');

    await pick('Team Efficacy');

    expect(tile('Team Efficacy').getAttribute('aria-pressed')).toBe('false');
    expect(cards()).toEqual(['M01', 'M07', 'M09', 'M20']);
  });

  it('forgets the chosen group when the grouping changes', async () => {
    await show();
    await pick('Predictability');
    expect(cards()).toEqual(['M07']);

    await groupBy('Family');

    expect(tiles().some((element) => element.getAttribute('aria-pressed') === 'true')).toBe(false);
    expect(cards()).toEqual(['M01', 'M07', 'M09', 'M20']);
    expect(page().querySelector('.group-filter')).toBeNull();
  });

  it('drops the group filter when the catalogue removes it', async () => {
    await show();
    await pick('Flow & Speed');

    buttonOf(page(), 'Remove the group filter Flow & Speed').click();
    await fixture.whenStable();

    expect(tile('Flow & Speed').getAttribute('aria-pressed')).toBe('false');
    expect(cards()).toEqual(['M01', 'M07', 'M09', 'M20']);
  });

  it('lists the metrics in use with status, evidence, current value, target and trend', async () => {
    await show();

    expect(text(page().querySelector('.in-use h2'))).toBe('Metrics in use');
    expect(text(page().querySelector('.in-use .card-header .muted'))).toBe('2 of 4');
    expect(rows().map((row) => text(cell(row, 'metric').querySelector('.name')))).toEqual([
      'Lead Time',
      'Work in Progress',
    ]);

    const [lead, wip] = rows();
    expect([...cell(lead, 'metric').querySelectorAll('.perspective')].map(text)).toEqual([
      'Flow & Speed',
      'Predictability',
    ]);
    expect(text(lead.querySelector('ov-agile-metric-status'))).toBe('Implemented');
    const link = cell(lead, 'evidence').querySelector<HTMLAnchorElement>('a')!;
    expect(text(link)).toBe('Grafana Dashboard');
    expect(link.href).toBe('https://grafana.bbh.com/d/lead-time');
    expect(link.target).toBe('_blank');
    expect(text(cell(lead, 'value'))).toBe('6 days -1.5 on 1 Nov 2026');
    expect(cell(lead, 'value').querySelector('.change')!.classList).toContain('good');
    expect(text(cell(lead, 'target'))).toBe('5 days Lower is better');
    expect(cell(lead, 'trend').querySelector('polyline.values')).not.toBeNull();
    expect(cell(lead, 'trend').querySelector('line.target')).not.toBeNull();

    expect(text(wip.querySelector('ov-agile-metric-status'))).toBe('Planned / in progress');
    expect(text(cell(wip, 'evidence'))).toBe('No evidence linked');
    expect(text(cell(wip, 'value'))).toBe('–');
    expect(text(cell(wip, 'target'))).toBe('–');
    expect(text(cell(wip, 'trend'))).toBe('no data yet');
  });

  it('says when the product uses no metric of the catalogue yet', async () => {
    await show(MANAGER, [metricUse({ metricCode: 'M07', status: 'NONE' })]);

    expect(rows()).toHaveLength(0);
    expect(text(page().querySelector('.no-metrics'))).toBe(
      'CertScanner uses no metric of the catalogue yet. Open a metric in the catalogue below, ' +
        'mark how far the team has implemented it and link the evidence.',
    );
    expect(text(page().querySelector('.summary-text'))).toBe(
      '0 of 4 catalogue metrics implemented, 0 planned',
    );
    expect(text(page().querySelector('.catalogue .source'))).toBe(
      'Agile Community Working Groups - Metrics Catalogue v3',
    );
  });

  it('opens a metric in use in the side panel with its use', async () => {
    await show();
    const open = vi.spyOn(TestBed.inject(Dialog), 'open').mockReturnValue({} as DialogRef<unknown>);

    buttonOf(rows()[0], 'Lead Time').click();

    expect(open).toHaveBeenCalledTimes(1);
    expect(open.mock.calls[0][0]).toBe(AgileMetricPanel);
    const config = open.mock.calls[0][1]!;
    expect(config.positionStrategy).toBeInstanceOf(GlobalPositionStrategy);
    expect(config).toEqual(
      expect.objectContaining({
        width: 'min(900px, 100vw)',
        height: '100vh',
        panelClass: 'ov-dialog',
      }),
    );
    const data = config.data as MetricPanelData;
    expect(data.metric.code).toBe('M07');
    expect(data.use).toEqual(inUse()[0]);
    expect(data.catalogue).toEqual(catalogue);
    expect(data.dashboard).toBe(MANAGER);
    expect(data.model).toEqual(agileModel());
    expect(data.tab).toBe('implementation');
  });

  it('opens a metric of the catalogue that is not in use yet without a use', async () => {
    await show();
    const open = vi.spyOn(TestBed.inject(Dialog), 'open').mockReturnValue({} as DialogRef<unknown>);

    buttonOf(page(), 'Open Team Stability').click();

    const data = open.mock.calls[0][1]!.data as MetricPanelData;
    expect(data.metric.code).toBe('M20');
    expect(data.use).toBeNull();
  });

  it('shows what the panel saved at once without reading the metrics again', async () => {
    await show();
    const open = vi.spyOn(TestBed.inject(Dialog), 'open').mockReturnValue({} as DialogRef<unknown>);
    buttonOf(page(), 'Open Team Stability').click();
    const data = open.mock.calls[0][1]!.data as MetricPanelData;

    data.changed!(
      metricUse({ metricCode: 'M20', status: 'IMPLEMENTED', unit: null, target: null }),
    );
    data.changed!(metricUse({ metricCode: 'M09', status: 'NONE' }));
    await fixture.whenStable();

    expect(text(page().querySelector('.summary-text'))).toBe(
      '2 of 4 catalogue metrics implemented, 0 planned',
    );
    expect(rows().map((row) => text(cell(row, 'metric').querySelector('.name')))).toEqual([
      'Lead Time',
      'Team Stability',
    ]);
    expect(text(tile('Team Efficacy').querySelector('.tile-counts'))).toBe(
      '1 of 3 implemented · 0 planned',
    );
    http.expectNone(METRICS);
  });

  it('is read-only and says why without the permission Manage metrics', async () => {
    await show(agileProductDashboard());

    expect(text(page().querySelector('.read-only'))).toBe(
      'You need the permission Manage metrics for CertScanner. The metrics are shown read-only.',
    );
    expect(rows()).toHaveLength(2);
  });

  it('has no read-only note with the permission Manage metrics', async () => {
    await show();

    expect(page().querySelector('.read-only')).toBeNull();
  });

  it('says when the catalogue cannot be loaded and tries again', async () => {
    fixture.componentRef.setInput('dashboard', MANAGER);
    await arrive();
    http
      .expectOne(CATALOGUE)
      .flush({ message: 'Down' }, { status: 500, statusText: 'Server Error' });
    http.expectOne(METRICS).flush(inUse());
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toContain(
      'The metrics catalogue could not be loaded.',
    );
    expect(page().querySelector('.summary')).toBeNull();

    buttonOf(page(), 'Try again').click();
    await arrive();
    http.expectOne(CATALOGUE).flush(catalogue);
    http.expectOne(METRICS).flush(inUse());
    await fixture.whenStable();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(rows()).toHaveLength(2);
  });

  it('says when the metrics of the product cannot be loaded and tries again', async () => {
    fixture.componentRef.setInput('dashboard', MANAGER);
    await arrive();
    http.expectOne(CATALOGUE).flush(catalogue);
    http.expectOne(METRICS).flush({ message: 'Down' }, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toContain(
      'The metrics of CertScanner could not be loaded.',
    );

    buttonOf(page(), 'Try again').click();
    await arrive();
    http.expectNone(CATALOGUE);
    http.expectOne(METRICS).flush(inUse());
    await fixture.whenStable();

    expect(rows()).toHaveLength(2);
  });

  it('reads the metrics again for the person the administrator views Agile COE as', async () => {
    await show();

    TestBed.inject(AgileViewer).view('ann.lee@bbh.com');
    await arrive();

    const again = http.expectOne(METRICS);
    expect(again.request.headers.get(VIEW_AS_HEADER)).toBe('ann.lee@bbh.com');
    again.flush([]);
    http.expectNone(CATALOGUE);
    await fixture.whenStable();

    expect(rows()).toHaveLength(0);
  });

  it('builds the tiles and rows from the catalogue and the uses', () => {
    const uses = usesOf(inUse());

    expect(tilesOf(catalogue, 'family', uses).map((entry) => entry.planned)).toEqual([50, 0]);
    expect(rowsOf(catalogue, uses).map((row) => [row.metric.code, row.value, row.target])).toEqual([
      ['M07', '6 days', '5 days'],
      ['M09', '–', '–'],
    ]);
    expect(rowsOf(catalogue, uses)[1].better).toBe('');
    expect(rowsOf(catalogue, uses)[0].change).toEqual({ text: '-1.5', tone: 'good' });
  });
});
