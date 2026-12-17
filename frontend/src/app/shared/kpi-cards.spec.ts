import { ComponentFixture, TestBed } from '@angular/core/testing';
import { text } from '@common/testing/dom';
import { KpiCards, KpiItem } from './kpi-cards';

describe('KpiCards', () => {
  let fixture: ComponentFixture<KpiCards>;

  async function render(items: KpiItem[]) {
    fixture = TestBed.createComponent(KpiCards);
    fixture.componentRef.setInput('items', items);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('shows every figure as a card with its value, its label and its hint', async () => {
    const page = await render([
      { label: 'Total applications', value: 12 },
      { label: 'Open defects', value: '1,204', hint: '3 critical', tone: 'danger' },
      { label: 'Test automation coverage', value: '–', tone: 'neutral' },
    ]);

    const cards = [...page.querySelectorAll('.stats > .stat')];
    expect(cards.map((card) => text(card.querySelector('strong')))).toEqual(['12', '1,204', '–']);
    expect(cards.map((card) => text(card.querySelector('span')))).toEqual([
      'Total applications',
      'Open defects',
      'Test automation coverage',
    ]);
    expect(cards.map((card) => text(card.querySelector('.hint')))).toEqual(['', '3 critical', '']);
    expect(cards.map(text)).toEqual([
      '12 Total applications',
      '1,204 Open defects 3 critical',
      '– Test automation coverage',
    ]);
    expect(cards.map((card) => card.className)).toEqual([
      'stat info',
      'stat danger',
      'stat neutral',
    ]);
  });

  it('names the group of figures for assistive technology', async () => {
    const page = await render([{ label: 'Applications', value: 2, tone: 'warning' }]);

    expect(page.querySelector('.stats')?.getAttribute('role')).toBe('group');
    expect(page.querySelector('.stats')?.getAttribute('aria-label')).toBe('Key figures');

    fixture.componentRef.setInput('label', 'Quality of Custody');
    await fixture.whenStable();

    expect(page.querySelector('.stats')?.getAttribute('aria-label')).toBe('Quality of Custody');
    expect(page.querySelector('.stat')?.classList).toContain('warning');
  });
});
