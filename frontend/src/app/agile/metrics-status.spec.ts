import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { MetricStatus } from './agile-models';
import { MetricStatusChip } from './metrics-status';

describe('MetricStatusChip', () => {
  let fixture: ComponentFixture<MetricStatusChip>;

  beforeEach(() => {
    fixture = TestBed.createComponent(MetricStatusChip);
  });

  it.each([
    ['NONE', 'Not implemented', 'chip neutral'],
    ['PLANNED', 'Planned / in progress', 'chip warning'],
    ['IMPLEMENTED', 'Implemented', 'chip success'],
  ])('shows %s as %s in the tone of the status', async (status, label, classes) => {
    fixture.componentRef.setInput('status', status as MetricStatus);
    await fixture.whenStable();

    const chip = (fixture.nativeElement as HTMLElement).querySelector('.chip')!;
    expect(text(chip)).toBe(label);
    expect(chip.className).toBe(classes);
  });
});
