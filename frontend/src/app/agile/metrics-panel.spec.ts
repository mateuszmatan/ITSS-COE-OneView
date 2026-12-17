import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { GlobalPositionStrategy } from '@angular/cdk/overlay';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Injector } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, inputOf, text } from '@common/testing/dom';
import { agileProductDashboard, fourMetricCatalogue, metricUse } from '../testing/fixtures';
import { MetricUse } from './agile-models';
import { AgileMetricPanel, MetricPanelData, PANEL_TABS, metricPanelConfig } from './metrics-panel';

const catalogue = fourMetricCatalogue();
const metric = (code: string) => catalogue.metrics.find((entry) => entry.code === code)!;

describe('AgileMetricPanel', () => {
  let fixture: ComponentFixture<AgileMetricPanel>;
  let http: HttpTestingController | undefined;
  const close = vi.fn();

  afterEach(() => {
    http?.verify();
    http = undefined;
    close.mockReset();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
  });

  async function open(data: Partial<MetricPanelData> = {}) {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useValue: {
            dashboard: agileProductDashboard({ permissions: ['VIEW_PRODUCT', 'MANAGE_METRICS'] }),
            catalogue,
            metric: metric('M07'),
            use: metricUse({ metricCode: 'M07' }),
            model: null,
            ...data,
          } satisfies MetricPanelData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileMetricPanel);
    fixture.detectChanges();
    await fixture.whenStable();
  }

  const page = () => fixture.nativeElement as HTMLElement;
  const tabs = () => [...page().querySelectorAll<HTMLButtonElement>('[role=tab]')];
  const implementation = () => page().querySelector<HTMLElement>('ov-agile-metric-implementation')!;

  it('names the metric with its number, status, family, names and perspectives', async () => {
    await open();

    expect(text(page().querySelector('.code'))).toBe('M07');
    expect(text(page().querySelector('.top ov-agile-metric-status'))).toBe('Implemented');
    expect(text(page().querySelector('.family'))).toBe('Flow metrics');
    expect(text(page().querySelector('h2'))).toBe('Lead Time');
    expect(text(page().querySelector('.metric-name'))).toBe('Metric name: Lead Time for Changes');
    expect(text(page().querySelector('.alternative-names'))).toBe(
      'Alternative names: Cycle time from commit',
    );
    expect([...page().querySelectorAll('.perspective')].map(text)).toEqual([
      'Flow & Speed',
      'Predictability',
    ]);
    expect(page().querySelector('.efficacy')).toBeNull();
    expect(page().querySelector('.proposed')).toBeNull();
  });

  it('leaves out a metric name equal to the title and shows the team efficacy and a proposed perspective', async () => {
    await open({ metric: metric('M20'), use: null });

    expect(page().querySelector('.metric-name')).toBeNull();
    expect(page().querySelector('.alternative-names')).toBeNull();
    expect(page().querySelector('.family')).toBeNull();
    expect(text(page().querySelector('.top ov-agile-metric-status'))).toBe('Not implemented');
    expect(text(page().querySelector('.efficacy'))).toBe('Team efficacy: Focus');
    expect(text(page().querySelector('.proposed'))).toBe('The perspectives are a proposal.');
  });

  it('has the tabs Implementation and Catalogue description and keeps unsaved changes between them', async () => {
    await open();

    expect(tabs().map(text)).toEqual(['Implementation', 'Catalogue description']);
    expect(PANEL_TABS.map((tab) => tab.key)).toEqual(['implementation', 'description']);
    const body = page().querySelector<HTMLElement>('[role=tabpanel]')!;
    expect(body.getAttribute('aria-labelledby')).toBe(tabs()[0].id);
    expect(implementation().style.display).toBe('');
    expect(page().querySelector('ov-agile-metric-description')).toBeNull();

    const owner = inputOf(page(), 'Owner');
    owner.value = 'Typed before';
    owner.dispatchEvent(new Event('input'));
    tabs()[1].click();
    await fixture.whenStable();

    expect(implementation().style.display).toBe('none');
    expect(text(page().querySelector('ov-agile-metric-description .section h4'))).toBe(
      'Why it matters?',
    );
    expect(body.getAttribute('aria-labelledby')).toBe(tabs()[1].id);

    tabs()[0].click();
    await fixture.whenStable();
    expect(inputOf(page(), 'Owner').value).toBe('Typed before');
  });

  it('opens on the catalogue description when asked to', async () => {
    await open({ tab: 'description' });

    expect(tabs()[1].getAttribute('aria-selected')).toBe('true');
    expect(page().querySelector('ov-agile-metric-description')).not.toBeNull();
  });

  it('passes every saved change on and shows the new status at once', async () => {
    const changed: MetricUse[] = [];
    await open({ use: null, metric: metric('M09'), changed: (use) => changed.push(use) });

    buttonOf(page(), 'Save changes').click();
    const saved = metricUse({ metricCode: 'M09', status: 'PLANNED', version: 0 });
    http!.expectOne({ method: 'PUT', url: '/api/agile/products/1/metrics/M09' }).flush(saved);
    await fixture.whenStable();

    expect(changed).toEqual([saved]);
    expect(text(page().querySelector('.top ov-agile-metric-status'))).toBe('Planned / in progress');
  });

  it('is read-only and says why without the permission Manage metrics', async () => {
    await open({ dashboard: agileProductDashboard({ permissions: ['VIEW_PRODUCT'] }) });

    expect(text(page().querySelector('.read-only'))).toBe(
      'You need the permission Manage metrics for CertScanner. The metrics are shown read-only.',
    );
    expect(buttonOf(page(), 'Save changes')).toBeUndefined();
  });

  it('closes with its Close button', async () => {
    await open();

    buttonOf(page(), 'Close').click();

    expect(close).toHaveBeenCalledTimes(1);
  });

  it('opens as a side panel on the right at full height', () => {
    const config = metricPanelConfig(TestBed.inject(Injector));

    expect(config.positionStrategy).toBeInstanceOf(GlobalPositionStrategy);
    expect(config).toEqual(
      expect.objectContaining({
        width: 'min(900px, 100vw)',
        maxWidth: '100vw',
        height: '100vh',
        maxHeight: '100vh',
        panelClass: 'ov-dialog',
      }),
    );
  });
});
