import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { ProgressBar } from './progress-bar';

describe('ProgressBar', () => {
  let fixture: ComponentFixture<ProgressBar>;

  beforeEach(() => {
    fixture = TestBed.createComponent(ProgressBar);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const bar = () => page().querySelector<HTMLElement>('[role=progressbar]')!;
  const fill = () => page().querySelector<HTMLElement>('.fill')!;

  async function render(inputs: Record<string, unknown>) {
    Object.entries(inputs).forEach(([name, value]) => fixture.componentRef.setInput(name, value));
    await fixture.whenStable();
  }

  it('fills the bar to the value and says it in words', async () => {
    await render({ value: 45.26, label: 'Participation of Ledger' });

    expect(bar().getAttribute('aria-label')).toBe('Participation of Ledger');
    expect(bar().getAttribute('aria-valuemin')).toBe('0');
    expect(bar().getAttribute('aria-valuemax')).toBe('100');
    expect(bar().getAttribute('aria-valuenow')).toBe('45.3');
    expect(bar().getAttribute('aria-valuetext')).toBe('45.3%');
    expect(fill().style.width).toBe('45.3%');
    expect(fill().className).toBe('fill info');
    expect(text(page().querySelector('.value'))).toBe('45.3%');
    expect(page().querySelector('.threshold')).toBeNull();
    expect(page().querySelector('.threshold-label')).toBeNull();
  });

  it('marks the threshold on the bar and names it next to the value', async () => {
    await render({
      value: 72,
      threshold: 70,
      thresholdLabel: '70% needed to request a report',
      tone: 'success',
    });

    expect(page().querySelector<HTMLElement>('.threshold')?.style.left).toBe('70%');
    expect(text(page().querySelector('.threshold-label'))).toBe('70% needed to request a report');
    expect(bar().getAttribute('aria-valuetext')).toBe('72%, 70% needed to request a report');
    expect(fill().className).toBe('fill success');
  });

  it('keeps the bar within its ends and says when there is no value', async () => {
    await render({ value: 140, threshold: -5 });

    expect(fill().style.width).toBe('100%');
    expect(page().querySelector<HTMLElement>('.threshold')?.style.left).toBe('0%');

    await render({ value: null });

    expect(fill().style.width).toBe('0%');
    expect(bar().getAttribute('aria-valuenow')).toBeNull();
    expect(text(page().querySelector('.value'))).toBe('No value yet');
  });
});
