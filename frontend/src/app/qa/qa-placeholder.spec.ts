import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { text } from '@common/testing/dom';
import { chartOptions } from '@common/testing/highcharts';
import { qualityApplicationDashboard } from '../testing/fixtures';
import { placeholderFor } from './qa-charts';
import { QualityChart } from './qa-models';
import { QaPlaceholderView } from './qa-placeholder';

describe('QaPlaceholderView', () => {
  let fixture: ComponentFixture<QaPlaceholderView>;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    fixture = TestBed.createComponent(QaPlaceholderView);
  });

  async function render(chart: QualityChart) {
    fixture.componentRef.setInput(
      'placeholder',
      placeholderFor(chart, qualityApplicationDashboard()),
    );
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('says that the chart is a placeholder and where the administrator sets the panel', async () => {
    const page = await render('EXECUTION_HISTORY');

    expect(text(page.querySelector('.placeholder-label'))).toBe(
      'Placeholder: no Grafana panel is configured for this chart',
    );
    expect(text(page.querySelector('.placeholder-hint'))).toBe(
      'For the administrator: set the panel of this chart under Admin, QM Metrics, Grafana panels.',
    );
    expect(page.querySelector('.placeholder-hint a')?.getAttribute('href')).toBe('/admin/qa');
    const chart = page.querySelector('ov-chart');
    expect(chartOptions(chart).series.map((series: { name: string }) => series.name)).toEqual([
      'Passed',
      'Failed',
    ]);
    expect(chartOptions(chart).chart.height).toBe(170);
  });

  it('shows one sample figure with what it counts instead of a chart of one number', async () => {
    const page = await render('MANUAL_HOURS_SAVED');

    expect(page.querySelector('ov-chart')).toBeNull();
    expect(text(page.querySelector('.placeholder-figure strong'))).toBe('1,093 h');
    expect(text(page.querySelector('.placeholder-figure span'))).toBe(
      'of manual testing saved by automation in the last 30 days',
    );
    expect(text(page.querySelector('.placeholder-label'))).toContain('Placeholder');
  });

  it('says so when the sample has no figures for the chart', async () => {
    const page = await render('CODE_QUALITY');

    expect(page.querySelector('ov-chart')).toBeNull();
    expect(page.querySelector('.placeholder-figure')).toBeNull();
    expect(text(page.querySelector('.placeholder-none'))).toBe(
      'The sample source has no figures for this chart. It appears once a Grafana panel is configured for it.',
    );
    expect(text(page.querySelector('.placeholder-hint'))).toContain('For the administrator');
  });

  it('centres a sample figure and the note of no figures in the height of the panel', async () => {
    for (const [kind, selector] of [
      ['MANUAL_HOURS_SAVED', '.placeholder-figure'],
      ['CODE_QUALITY', '.placeholder-none'],
    ] as const) {
      const page = await render(kind);
      const style = getComputedStyle(page.querySelector(selector)!);

      expect([style.display, style.flexGrow, style.justifyContent]).toEqual([
        'flex',
        '1',
        'center',
      ]);
    }
  });
});
