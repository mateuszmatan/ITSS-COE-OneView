import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, text } from '../testing/dom';
import { OvTab, OvTabs } from './tabs';

@Component({
  imports: [OvTabs],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ov-tabs #bar [tabs]="tabs()" [(selected)]="selected" label="Product" name="product" />
    <div
      role="tabpanel"
      [id]="bar.panelId(selected())"
      [attr.aria-labelledby]="bar.tabId(selected())"
    >
      {{ selected() }}
    </div>
  `,
})
class Host {
  readonly tabs = signal<OvTab[]>([
    { key: 'overview', label: 'Overview' },
    { key: 'participants', label: 'Participants & responses', count: 12 },
    { key: 'reports', label: 'Reports', count: 0 },
  ]);
  readonly selected = signal('overview');
}

describe('OvTabs', () => {
  let fixture: ComponentFixture<Host>;

  beforeEach(async () => {
    fixture = TestBed.createComponent(Host);
    await fixture.whenStable();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const tabs = () => [...page().querySelectorAll<HTMLButtonElement>('[role=tab]')];
  const selected = () => fixture.componentInstance.selected();

  function press(label: string, key: string) {
    buttonOf(page(), label).dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true }));
  }

  it('lists the tabs with their counts and marks the chosen one for assistive technology', () => {
    const list = page().querySelector('ov-tabs')!;

    expect(list.getAttribute('role')).toBe('tablist');
    expect(list.getAttribute('aria-label')).toBe('Product');
    expect(tabs().map(text)).toEqual(['Overview', 'Participants & responses 12', 'Reports 0']);
    expect(tabs().map((tab) => tab.getAttribute('aria-selected'))).toEqual([
      'true',
      'false',
      'false',
    ]);
    expect(tabs().map((tab) => tab.getAttribute('tabindex'))).toEqual(['0', '-1', '-1']);
    expect(tabs()[0].id).toBe('product-tab-overview');
    expect(tabs()[0].getAttribute('aria-controls')).toBe('product-panel-overview');
    expect(page().querySelector('[role=tabpanel]')?.id).toBe('product-panel-overview');
  });

  it('opens the tab that is clicked', async () => {
    buttonOf(page(), 'Reports 0').click();
    await fixture.whenStable();

    expect(selected()).toBe('reports');
    expect(tabs()[2].classList).toContain('active');
    expect(page().querySelector('[role=tabpanel]')?.getAttribute('aria-labelledby')).toBe(
      'product-tab-reports',
    );
  });

  it('moves the choice and the focus with the arrow keys, Home and End, and wraps around', async () => {
    press('Overview', 'ArrowRight');
    await fixture.whenStable();

    expect(selected()).toBe('participants');
    expect(document.activeElement).toBe(tabs()[1]);

    press('Participants & responses 12', 'ArrowLeft');
    press('Overview', 'ArrowLeft');
    await fixture.whenStable();

    expect(selected()).toBe('reports');

    press('Reports 0', 'ArrowDown');
    await fixture.whenStable();

    expect(selected()).toBe('overview');

    press('Overview', 'End');
    await fixture.whenStable();

    expect(selected()).toBe('reports');

    press('Reports 0', 'Home');
    await fixture.whenStable();

    expect(selected()).toBe('overview');

    press('Overview', 'Enter');
    await fixture.whenStable();

    expect(selected()).toBe('overview');
  });

  it('keeps the first tab reachable when the chosen key is not a tab', async () => {
    fixture.componentInstance.selected.set('unknown');
    await fixture.whenStable();

    expect(tabs().map((tab) => tab.getAttribute('tabindex'))).toEqual(['0', '-1', '-1']);
    expect(tabs()[0].classList).toContain('active');
  });
});
