import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  buttonOf,
  choose,
  fieldOf,
  inputOf,
  selectOf,
  text,
  toast,
  unexplained,
} from '@common/testing/dom';
import { chartOptions } from '@common/testing/highcharts';
import { fourMetricCatalogue, metricUse } from '../testing/fixtures';
import { MetricUse } from './agile-models';
import { MEASURED_AT_ONCE, MetricImplementation } from './metrics-implementation';
import { today } from './metrics-rules';

const URL = '/api/agile/products/1/metrics/M07';
const lead = fourMetricCatalogue().metrics[1];

describe('MetricImplementation', () => {
  let fixture: ComponentFixture<MetricImplementation>;
  let http: HttpTestingController;
  let changed: MetricUse[];

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(MetricImplementation);
    changed = [];
    fixture.componentInstance.changed.subscribe((use) => changed.push(use));
  });

  afterEach(() => {
    http.verify();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const statuses = () => [...page().querySelectorAll<HTMLButtonElement>('button[role=radio]')];
  const checked = () =>
    statuses()
      .filter((button) => button.getAttribute('aria-checked') === 'true')
      .map(text);
  const evidence = () =>
    [...page().querySelectorAll('.evidence-row ov-agile-metric-evidence')].map(text);
  const rows = () =>
    [...page().querySelectorAll('tr.measurement')].map((row) =>
      [...row.querySelectorAll('td')].slice(0, 2).map(text),
    );

  async function render(use: MetricUse | null = metricUse(), blocked: string | null = null) {
    fixture.componentRef.setInput('productId', 1);
    fixture.componentRef.setInput('productName', 'CertScanner');
    fixture.componentRef.setInput('metric', lead);
    fixture.componentRef.setInput('use', use);
    fixture.componentRef.setInput('blocked', blocked);
    fixture.detectChanges();
    await fixture.whenStable();
  }

  async function type(label: string, value: string) {
    const input = inputOf(page(), label);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function settle() {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('shows how the team implemented the metric, its evidence and its values', async () => {
    await render(
      metricUse({
        notes: 'Measured every sprint.',
        evidence: [
          { label: 'Dashboard', url: 'https://grafana.bbh.com/d/lead-time' },
          { label: null, url: 'https://tools.bbh.com/browse/CERT-1' },
        ],
      }),
    );

    expect(statuses().map(text)).toEqual([
      'Not implemented',
      'Planned / in progress',
      'Implemented',
    ]);
    expect(checked()).toEqual(['Implemented']);
    expect(inputOf(page(), 'Owner').value).toBe('sam.owner@bbh.com');
    expect(inputOf(page(), 'Implemented since').value).toBe('2026-06-01');
    expect(inputOf(page(), 'Notes').value).toBe('Measured every sprint.');
    expect(evidence()).toEqual(['Grafana Dashboard', 'Jira tools.bbh.com/browse/CERT-1']);
    expect(text(page().querySelector('.current'))).toBe('6 days on 1 Nov 2026 -1.5');
    expect(page().querySelector('.change')!.className).toContain('good');
    expect(text(page().querySelector('.by-hand'))).toBe('Values are entered by hand.');
    expect(inputOf(page(), 'Unit').value).toBe('days');
    expect(inputOf(page(), 'Target').value).toBe('5');
    expect(text(selectOf(page(), 'Better when').selectedOptions[0])).toBe('Lower is better');
    expect(text(page().querySelector('.target-note'))).toBe('Target 5 days, lower is better.');
    expect(
      chartOptions(page().querySelector('ov-agile-metric-chart ov-chart')).series[0].data,
    ).toHaveLength(2);
    expect(rows()).toEqual([
      ['1 Nov 2026', '6 days'],
      ['1 Oct 2026', '7.5 days'],
    ]);
    expect(text(page().querySelector('.add-measurement .hint'))).toBe(MEASURED_AT_ONCE);
    expect(unexplained(page())).toEqual([]);
    expect(text(page().querySelector('.save-state'))).toBe('');
  });

  it('lists the last eight measurements, newest first, and counts the older ones', async () => {
    const measurements = Array.from({ length: 10 }, (_, index) => ({
      date: `2026-0${Math.floor(index / 5) + 1}-${String(10 + index)}`,
      value: index,
    }));
    await render(metricUse({ measurements }));

    expect(rows()).toHaveLength(8);
    expect(rows()[0]).toEqual(['19 Feb 2026', '9 days']);
    expect(text(page().querySelector('.older'))).toBe('2 older measurements not listed');
  });

  it('saves the status, details, evidence and value settings with the version it read', async () => {
    await render();

    statuses()[1].click();
    await type('Owner', '  Scrum master ');
    await type('Notes', 'Weekly in the review.');
    await type('Unit', 'working days');
    await type('Target', '4');
    choose(selectOf(page(), 'Better when'), 'Not set');
    await settle();
    expect(text(page().querySelector('.save-state'))).toBe('Unsaved changes');

    buttonOf(page(), 'Save changes').click();
    const sent = http.expectOne({ method: 'PUT', url: URL });
    expect(sent.request.body).toEqual({
      status: 'PLANNED',
      owner: 'Scrum master',
      implementedSince: '2026-06-01',
      notes: 'Weekly in the review.',
      unit: 'working days',
      target: 4,
      betterWhen: null,
      evidence: [{ label: 'Dashboard', url: 'https://grafana.bbh.com/d/lead-time' }],
      version: 2,
    });
    const saved = metricUse({ status: 'PLANNED', owner: 'Scrum master', version: 3 });
    sent.flush(saved);
    await settle();

    expect(changed).toEqual([saved]);
    expect(text(toast())).toContain('Lead Time of CertScanner saved.');
    expect(text(page().querySelector('.save-state'))).toBe('');
    expect(inputOf(page(), 'Owner').value).toBe('Scrum master');

    buttonOf(page(), 'Save changes').click();
    expect(http.expectOne({ method: 'PUT', url: URL }).request.body.version).toBe(3);
  });

  it('saves a metric the team never used with no version', async () => {
    await render(null);

    expect(checked()).toEqual(['Not implemented']);
    expect(page().querySelector('.current')).toBeNull();
    expect(text(page().querySelector('.no-evidence'))).toContain('No evidence yet.');
    expect(text(page().querySelector('ov-agile-metric-chart'))).toBe(
      'No measurements yet. Add the first one below.',
    );

    buttonOf(page(), 'Save changes').click();
    expect(http.expectOne({ method: 'PUT', url: URL }).request.body).toEqual({
      status: 'NONE',
      owner: null,
      implementedSince: null,
      notes: null,
      unit: null,
      target: null,
      betterWhen: null,
      evidence: [],
      version: null,
    });
  });

  it('fills in today as the day since when it is implemented, unless a day is given', async () => {
    await render(metricUse({ status: 'PLANNED', implementedSince: null }));
    expect(inputOf(page(), 'Implemented since').value).toBe('');

    statuses()[2].click();
    await settle();
    expect(inputOf(page(), 'Implemented since').value).toBe(today());

    await type('Implemented since', '2026-03-01');
    statuses()[1].click();
    statuses()[2].click();
    await settle();
    expect(inputOf(page(), 'Implemented since').value).toBe('2026-03-01');
  });

  it('links evidence with a valid address and marks a metric not implemented yet as planned', async () => {
    await render(metricUse({ status: 'NONE', evidence: [] }));

    buttonOf(page(), 'Link evidence').click();
    await settle();
    expect(text(fieldOf(page(), 'Address')!.querySelector('ov-error'))).toBe('Required');

    await type('Address', 'grafana.bbh.com/d/x');
    buttonOf(page(), 'Link evidence').click();
    await settle();
    expect(text(fieldOf(page(), 'Address')!.querySelector('ov-error'))).toBe(
      'An http or https address without spaces',
    );
    expect(evidence()).toEqual([]);

    await type('Label', 'Lead time board');
    await type('Address', ' https://grafana.bbh.com/d/x ');
    buttonOf(page(), 'Link evidence').click();
    await settle();

    expect(evidence()).toEqual(['Grafana Lead time board']);
    expect(checked()).toEqual(['Planned / in progress']);
    expect(inputOf(page(), 'Address').value).toBe('');
    expect(inputOf(page(), 'Label').value).toBe('');
    expect(text(page().querySelector('.save-state'))).toBe('Unsaved changes');

    buttonOf(page(), 'Save changes').click();
    const body = http.expectOne({ method: 'PUT', url: URL }).request.body;
    expect(body.status).toBe('PLANNED');
    expect(body.evidence).toEqual([
      { label: 'Lead time board', url: 'https://grafana.bbh.com/d/x' },
    ]);
  });

  it('removes evidence and previews only the links that can be embedded', async () => {
    await render(
      metricUse({
        evidence: [
          { label: 'Board', url: 'https://tools.bbh.com/browse/CERT-1' },
          { label: 'Dashboard', url: 'https://grafana.bbh.com/d/lead-time' },
        ],
      }),
    );

    expect(buttonOf(page(), 'Preview Board')).toBeUndefined();
    const preview = buttonOf(page(), 'Preview Dashboard');
    expect(preview.getAttribute('aria-expanded')).toBe('false');
    preview.click();
    await settle();
    expect(page().querySelector('ov-agile-metric-preview iframe')!.getAttribute('src')).toBe(
      'https://grafana.bbh.com/d/lead-time?kiosk',
    );
    expect(buttonOf(page(), 'Hide the preview of Dashboard').getAttribute('aria-expanded')).toBe(
      'true',
    );

    buttonOf(page(), 'Remove the evidence Board').click();
    await settle();
    expect(evidence()).toEqual(['Grafana Dashboard']);
    expect(page().querySelector('ov-agile-metric-preview iframe')).not.toBeNull();

    buttonOf(page(), 'Hide preview').click();
    await settle();
    expect(page().querySelector('ov-agile-metric-preview')).toBeNull();

    buttonOf(page(), 'Save changes').click();
    expect(http.expectOne({ method: 'PUT', url: URL }).request.body.evidence).toEqual([
      { label: 'Dashboard', url: 'https://grafana.bbh.com/d/lead-time' },
    ]);
  });

  it('shows the changes of someone who saved first and says so after a conflict', async () => {
    await render();
    await type('Owner', 'Me');

    buttonOf(page(), 'Save changes').click();
    http
      .expectOne({ method: 'PUT', url: URL })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    const theirs = metricUse({ metricCode: 'M07', owner: 'Them', version: 7 });
    http
      .expectOne('/api/agile/products/1/metrics')
      .flush([metricUse({ metricCode: 'M01' }), theirs]);
    await settle();

    expect(text(page().querySelector('.save-error'))).toBe(
      'Not saved: someone else changed Lead Time of CertScanner after you opened it. The panel now shows their changes: make your change again, then save.',
    );
    expect(inputOf(page(), 'Owner').value).toBe('Them');
    expect(changed).toEqual([theirs]);

    buttonOf(page(), 'Save changes').click();
    expect(http.expectOne({ method: 'PUT', url: URL }).request.body.version).toBe(7);
  });

  it('marks the fields the portal did not accept', async () => {
    await render();

    buttonOf(page(), 'Save changes').click();
    http
      .expectOne({ method: 'PUT', url: URL })
      .flush(
        { errors: [{ field: 'unit', message: 'must be at most 50 characters' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await settle();

    expect(text(fieldOf(page(), 'Unit')!.querySelector('ov-error'))).toBe(
      'must be at most 50 characters',
    );
    expect(text(page().querySelector('.save-error'))).toBe(
      'The portal did not accept some values. They are marked in the form.',
    );
  });

  it('adds and deletes measurements at once and keeps the unsaved changes of the form', async () => {
    await render();
    await type('Owner', 'Not saved yet');

    buttonOf(page(), 'Add measurement').click();
    await settle();
    expect(text(fieldOf(page(), 'Value')!.querySelector('ov-error'))).toBe('Enter a number');
    http.expectNone(`${URL}/measurements/${today()}`);

    await type('Measured on', '2026-12-01');
    await type('Value', '4.5');
    buttonOf(page(), 'Add measurement').click();
    const added = http.expectOne({ method: 'PUT', url: `${URL}/measurements/2026-12-01` });
    expect(added.request.body).toEqual({ value: 4.5 });
    const withPoint = metricUse({
      version: 3,
      measurements: [...metricUse().measurements, { date: '2026-12-01', value: 4.5 }],
    });
    added.flush(withPoint);
    await settle();

    expect(rows()[0]).toEqual(['1 Dec 2026', '4.5 days']);
    expect(text(page().querySelector('.measure-note'))).toBe('Measurement of 1 Dec 2026 saved.');
    expect(inputOf(page(), 'Value').value).toBe('');
    expect(inputOf(page(), 'Owner').value).toBe('Not saved yet');
    expect(changed).toEqual([withPoint]);

    buttonOf(page(), 'Delete the measurement of 1 Oct 2026').click();
    const deleted = http.expectOne({ method: 'DELETE', url: `${URL}/measurements/2026-10-01` });
    deleted.flush(metricUse({ version: 4, measurements: [{ date: '2026-12-01', value: 4.5 }] }));
    await settle();
    expect(rows()).toEqual([['1 Dec 2026', '4.5 days']]);
    expect(text(page().querySelector('.measure-note'))).toBe('Measurement of 1 Oct 2026 deleted.');

    buttonOf(page(), 'Save changes').click();
    const body = http.expectOne({ method: 'PUT', url: URL }).request.body;
    expect(body.owner).toBe('Not saved yet');
    expect(body.version).toBe(4);
  });

  it('says why a measurement could not be saved', async () => {
    await render();

    await type('Value', '3');
    buttonOf(page(), 'Add measurement').click();
    http
      .expectOne({ method: 'PUT', url: `${URL}/measurements/${today()}` })
      .flush(
        { detail: 'You need the permission Manage metrics for CertScanner.' },
        { status: 403, statusText: 'Forbidden' },
      );
    await settle();

    expect(text(page().querySelector('.measure-error'))).toBe(
      'You need the permission Manage metrics for CertScanner.',
    );
    expect(changed).toEqual([]);
  });

  it('shows everything read-only with the reason when the permission is missing', async () => {
    const reason = 'You need the permission Manage metrics for CertScanner.';
    await render(
      metricUse({ evidence: [{ label: 'Dashboard', url: 'https://grafana.bbh.com/d/x' }] }),
      reason,
    );

    expect(text(page().querySelector('.read-only'))).toBe(
      `${reason} The metrics are shown read-only.`,
    );
    expect(statuses().every((button) => button.disabled)).toBe(true);
    expect(inputOf(page(), 'Owner').disabled).toBe(true);
    expect(inputOf(page(), 'Notes').disabled).toBe(true);
    expect(selectOf(page(), 'Better when').disabled).toBe(true);
    expect(buttonOf(page(), 'Remove the evidence Dashboard')).toBeUndefined();
    expect(buttonOf(page(), 'Link evidence')).toBeUndefined();
    expect(buttonOf(page(), 'Save changes')).toBeUndefined();
    expect(buttonOf(page(), 'Add measurement')).toBeUndefined();
    expect(buttonOf(page(), 'Delete the measurement of 1 Nov 2026')).toBeUndefined();
    expect(page().querySelector('.add-measurement')).toBeNull();
    expect(rows()).toHaveLength(2);

    buttonOf(page(), 'Preview Dashboard').click();
    await settle();
    expect(page().querySelector('ov-agile-metric-preview iframe')).not.toBeNull();
  });
});
