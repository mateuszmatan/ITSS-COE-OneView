import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { QualityStatus } from './qa-models';
import { QualityStatusChip } from './quality-status';

describe('QualityStatusChip', () => {
  let fixture: ComponentFixture<QualityStatusChip>;

  beforeEach(() => {
    fixture = TestBed.createComponent(QualityStatusChip);
  });

  async function chip(status: QualityStatus) {
    fixture.componentRef.setInput('status', status);
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).querySelector('.chip')!;
  }

  it('shows every quality status as a chip with its text and its tone', async () => {
    const shown: [string, string[]][] = [];
    for (const status of ['ON_TARGET', 'NEEDS_ATTENTION', 'AT_RISK', 'NO_DATA'] as const) {
      const element = await chip(status);
      shown.push([text(element), [...element.classList].sort()]);
    }

    expect(shown).toEqual([
      ['On target', ['chip', 'status', 'success']],
      ['Needs attention', ['chip', 'status', 'warning']],
      ['At risk', ['chip', 'danger', 'status']],
      ['No data', ['chip', 'neutral', 'status']],
    ]);
  });
});
