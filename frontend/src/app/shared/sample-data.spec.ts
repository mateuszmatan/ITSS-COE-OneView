import { ChangeDetectionStrategy, Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { SampleData } from './sample-data';

@Component({
  imports: [SampleData],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ov-sample-data class="plain" />
    <ov-sample-data class="explained"
      >The charts of Grafana show what Grafana holds.</ov-sample-data
    >
  `,
})
class Host {}

describe('SampleData', () => {
  it('says that the figures are examples and not production metrics', async () => {
    const fixture = TestBed.createComponent(Host);
    await fixture.whenStable();
    const banner = (fixture.nativeElement as HTMLElement).querySelector('.plain')!;

    expect(banner.classList).toContain('banner');
    expect(banner.getAttribute('role')).toBe('note');
    expect(text(banner)).toBe(
      'Sample data. These figures are examples that show how the page works; they are not production metrics.',
    );
    expect(banner.querySelector('.more')?.childNodes).toHaveLength(0);
  });

  it('adds the line of the page that shows it', async () => {
    const fixture = TestBed.createComponent(Host);
    await fixture.whenStable();
    const banner = (fixture.nativeElement as HTMLElement).querySelector('.explained')!;

    expect(text(banner)).toBe(
      'Sample data. These figures are examples that show how the page works; they are not production metrics. The charts of Grafana show what Grafana holds.',
    );
    expect(text(banner.querySelector('.more'))).toBe(
      'The charts of Grafana show what Grafana holds.',
    );
  });
});
