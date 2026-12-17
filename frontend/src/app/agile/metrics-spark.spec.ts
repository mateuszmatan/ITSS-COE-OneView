import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { MetricSpark } from './metrics-spark';

describe('MetricSpark', () => {
  let fixture: ComponentFixture<MetricSpark>;

  beforeEach(() => {
    fixture = TestBed.createComponent(MetricSpark);
  });

  const page = () => fixture.nativeElement as HTMLElement;

  async function render(inputs: Record<string, unknown>) {
    Object.entries(inputs).forEach(([name, value]) => fixture.componentRef.setInput(name, value));
    await fixture.whenStable();
  }

  it('draws the measurements as a line that ends in a dot, with the target as a dashed line', async () => {
    await render({
      measurements: [
        { date: '2026-01-01', value: 10 },
        { date: '2026-02-01', value: 20 },
      ],
      target: 30,
      width: 100,
      height: 40,
    });

    const svg = page().querySelector('svg')!;
    expect(page().getAttribute('aria-hidden')).toBe('true');
    expect(svg.getAttribute('viewBox')).toBe('0 0 100 40');
    expect(svg.querySelector('polyline')!.getAttribute('points')).toBe('3,36 97,20');
    expect(svg.querySelector('circle')!.getAttribute('cx')).toBe('97');
    expect(svg.querySelector('line.target')!.getAttribute('y1')).toBe('4');
  });

  it('draws no target line without a target', async () => {
    await render({ measurements: [{ date: '2026-01-01', value: 3 }], target: null });

    expect(page().querySelector('polyline')).not.toBeNull();
    expect(page().querySelector('line.target')).toBeNull();
  });

  it('draws nothing without measurements and says so only when asked to', async () => {
    await render({ measurements: [] });
    expect(page().querySelector('svg')).toBeNull();
    expect(text(page())).toBe('');

    await render({ showEmpty: true });
    expect(text(page().querySelector('.no-data'))).toBe('no data yet');
  });
});
