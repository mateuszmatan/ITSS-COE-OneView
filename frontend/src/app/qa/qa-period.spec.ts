import { ChangeDetectionStrategy, Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { buttonOf, helpOf, text } from '@common/testing/dom';
import { rangeOf } from './qa-figures';
import { QaPeriod } from './qa-period';

@Component({
  imports: [QaPeriod],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<ov-qa-period [range]="range" />`,
})
class Host {
  range = rangeOf(null);
}

describe('QaPeriod', () => {
  let harness: RouterTestingHarness;
  let fixture: ComponentFixture<unknown>;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideRouter([{ path: 'qa', component: Host }])],
    });
    harness = await RouterTestingHarness.create('/qa?view=wide');
    fixture = harness.fixture;
  });

  const page = () => harness.routeNativeElement as HTMLElement;
  const toggles = () => [...page().querySelectorAll<HTMLButtonElement>('button[role=radio]')];

  it('offers the five periods under the label Time period, the chosen one checked', async () => {
    await fixture.whenStable();

    expect(text(page().querySelector('.period-label'))).toBe('Time period');
    expect(toggles().map(text)).toEqual(['7 days', '30 days', '90 days', '180 days', '365 days']);
    expect(toggles().map((toggle) => toggle.getAttribute('aria-checked'))).toEqual([
      'false',
      'true',
      'false',
      'false',
      'false',
    ]);
    const group = page().querySelector('ov-toggle-group')!;
    expect(group.getAttribute('role')).toBe('radiogroup');
    expect(text(document.getElementById(group.getAttribute('aria-labelledby')!))).toBe(
      'Time period',
    );
    expect(helpOf(page())).toContain('How far back the figures');
  });

  it('writes the chosen period to the address and keeps what else is there', async () => {
    await fixture.whenStable();

    buttonOf(page(), '90 days').click();
    await fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/qa?view=wide&range=90d');
  });
});
