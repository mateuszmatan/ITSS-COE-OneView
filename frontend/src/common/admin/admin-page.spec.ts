import { Component, input } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Route, Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { AdminArea } from '../core/sections';
import { text } from '../testing/dom';
import { AdminPage, adminParts } from './admin-page';

const DEVSECOPS_ADMIN: AdminArea = {
  section: {
    path: '/admin',
    label: 'Admin',
    heading: 'DevSecOps Admin',
    description:
      'Set up the portal for everyone: business services, products and their services, what a new service gets, and the settings every pipeline shares.',
  },
  tabs: [
    { path: '/admin/departments', label: 'Business Services' },
    { path: '/admin/products', label: 'Products' },
    { path: '/admin/template', label: 'Service template' },
    { path: '/admin/settings', label: 'Library defaults' },
  ],
};

const BEADLE_ADMINISTRATION: AdminArea = {
  section: {
    path: '/beadle/admin',
    label: 'Admin',
    heading: 'Beadle Admin',
    description:
      "Departments, products and each product's change template: the answers every new change of the product starts with.",
  },
  tabs: [
    { path: '/beadle/admin/departments', label: 'Departments' },
    { path: '/beadle/admin/products', label: 'Products' },
  ],
};

const GROUPED_ADMIN: AdminArea = {
  section: {
    path: '/grouped/admin',
    label: 'Admin',
    heading: 'Grouped Admin',
    description: 'Tabs of several areas.',
  },
  tabs: [
    { path: '/grouped/admin/departments', label: 'Business Services', group: 'Catalog' },
    { path: '/grouped/admin/products', label: 'Products', group: 'Catalog' },
    { path: '/grouped/admin/template', label: 'Service template', group: 'DevSecOps' },
    { path: '/grouped/admin/quality', label: 'Applications and targets', group: 'QM Metric Tool' },
    { path: '/grouped/admin/jenkins', label: 'Jenkins automation', group: 'DevSecOps' },
  ],
};

@Component({ template: '<p class="tab-content">{{ tab() }}</p>' })
class TabContent {
  readonly tab = input('');
}

function adminRoute(area: AdminArea): Route {
  return {
    path: area.section.path.slice(1),
    component: AdminPage,
    data: { area },
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'products' },
      ...area.tabs.map((tab) => ({
        path: tab.path.split('/').at(-1),
        component: TabContent,
        data: { tab: tab.label },
      })),
    ],
  };
}

describe('AdminPage', () => {
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(
          [
            adminRoute(DEVSECOPS_ADMIN),
            adminRoute(BEADLE_ADMINISTRATION),
            adminRoute(GROUPED_ADMIN),
          ],
          withComponentInputBinding(),
        ),
      ],
    });
    harness = await RouterTestingHarness.create();
  });

  const page = () => harness.routeNativeElement!;
  const tabs = () => [...page().querySelectorAll<HTMLAnchorElement>('nav.tab-bar a')];
  const tab = (label: string) => tabs().find((link) => text(link) === label)!;
  const active = () =>
    tabs()
      .filter((link) => link.classList.contains('active'))
      .map(text);
  const current = () =>
    tabs()
      .filter((link) => link.getAttribute('aria-current') === 'page')
      .map(text);

  it('shows the heading, the description and the tabs of DevSecOps Admin', async () => {
    await harness.navigateByUrl('/admin/departments');

    expect(text(page().querySelector('h1'))).toBe('DevSecOps Admin');
    expect(text(page().querySelector('.page-header .page-description'))).toBe(
      'Set up the portal for everyone: business services, products and their services, what a new service gets, and the settings every pipeline shares.',
    );
    expect(page().querySelector('nav.tab-bar')?.getAttribute('aria-label')).toBe('DevSecOps Admin');
    expect(tabs().map(text)).toEqual([
      'Business Services',
      'Products',
      'Service template',
      'Library defaults',
    ]);
    expect(tabs().map((link) => link.getAttribute('href'))).toEqual([
      '/admin/departments',
      '/admin/products',
      '/admin/template',
      '/admin/settings',
    ]);
    expect(text(page().querySelector('.tab-content'))).toBe('Business Services');
    expect(page().querySelector('svg-icon')).toBeNull();
  });

  it.each([
    ['/admin/departments', 'Business Services'],
    ['/admin/products', 'Products'],
    ['/admin/template', 'Service template'],
    ['/admin/settings', 'Library defaults'],
  ])('marks the tab of %s as the current page', async (url, label) => {
    await harness.navigateByUrl(url);

    expect(active()).toEqual([label]);
    expect(current()).toEqual([label]);
    expect(text(page().querySelector('.tab-content'))).toBe(label);
  });

  it('opens on the products tab', async () => {
    await harness.navigateByUrl('/admin');

    expect(TestBed.inject(Router).url).toBe('/admin/products');
    expect(active()).toEqual(['Products']);
  });

  it('moves the mark to the tab that is clicked', async () => {
    await harness.navigateByUrl('/admin/products');

    tab('Library defaults').click();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/admin/settings');
    expect(active()).toEqual(['Library defaults']);
    expect(current()).toEqual(['Library defaults']);
    expect(text(page().querySelector('h1'))).toBe('DevSecOps Admin');
    expect(text(page().querySelector('.tab-content'))).toBe('Library defaults');
  });

  describe('with parts', () => {
    const parts = () => [...page().querySelectorAll<HTMLAnchorElement>('nav.part-bar a')];
    const openParts = () =>
      parts()
        .filter((link) => link.classList.contains('active'))
        .map(text);

    it('shows the parts first and below them only the pages of the part that is open', async () => {
      await harness.navigateByUrl('/grouped/admin/jenkins');

      expect(page().querySelector('nav.part-bar')?.getAttribute('aria-label')).toBe(
        'Grouped Admin',
      );
      expect(parts().map(text)).toEqual(['Catalog', 'DevSecOps', 'QM Metric Tool']);
      expect(parts().map((link) => link.getAttribute('href'))).toEqual([
        '/grouped/admin/departments',
        '/grouped/admin/template',
        '/grouped/admin/quality',
      ]);
      expect(openParts()).toEqual(['DevSecOps']);
      expect(parts().map((link) => link.getAttribute('aria-current'))).toEqual([
        null,
        'true',
        null,
      ]);
      expect(page().querySelector('nav.tab-bar')?.getAttribute('aria-label')).toBe('DevSecOps');
      expect(tabs().map(text)).toEqual(['Service template', 'Jenkins automation']);
      expect(active()).toEqual(['Jenkins automation']);
      expect(current()).toEqual(['Jenkins automation']);
    });

    it('opens a part on its first page and shows the pages of that part', async () => {
      await harness.navigateByUrl('/grouped/admin/jenkins');

      parts()[0].click();
      await harness.fixture.whenStable();

      expect(TestBed.inject(Router).url).toBe('/grouped/admin/departments');
      expect(openParts()).toEqual(['Catalog']);
      expect(tabs().map(text)).toEqual(['Business Services', 'Products']);
      expect(active()).toEqual(['Business Services']);
      expect(text(page().querySelector('.tab-content'))).toBe('Business Services');
    });

    it('shows no second level for a part with a single page', async () => {
      await harness.navigateByUrl('/grouped/admin/quality?search=ledger');

      expect(openParts()).toEqual(['QM Metric Tool']);
      expect(page().querySelector('nav.tab-bar')).toBeNull();
      expect(text(page().querySelector('.tab-content'))).toBe('Applications and targets');
    });

    it('shows no parts for an area whose tabs name none', async () => {
      await harness.navigateByUrl('/admin/products');

      expect(page().querySelector('nav.part-bar')).toBeNull();
      expect(page().querySelector('nav.tab-bar')?.classList.contains('second-level')).toBe(false);
    });

    it('puts the tabs of one group in one part and makes a tab without a group a part of its own', () => {
      expect(
        adminParts([
          { path: '/a', label: 'A' },
          { path: '/b', label: 'B', group: 'One' },
          { path: '/c', label: 'C', group: 'Two' },
          { path: '/d', label: 'D', group: 'One' },
        ]).map((part) => [part.label, part.path, part.tabs.map((tab) => tab.label)]),
      ).toEqual([
        ['A', '/a', ['A']],
        ['One', '/b', ['B', 'D']],
        ['Two', '/c', ['C']],
      ]);
      expect(adminParts([{ path: '/a', label: 'A' }])).toEqual([]);
    });
  });

  it('shows another admin area under its own path', async () => {
    await harness.navigateByUrl('/beadle/admin');

    expect(TestBed.inject(Router).url).toBe('/beadle/admin/products');
    expect(text(page().querySelector('h1'))).toBe('Beadle Admin');
    expect(text(page().querySelector('.page-description'))).toBe(
      "Departments, products and each product's change template: the answers every new change of the product starts with.",
    );
    expect(tabs().map(text)).toEqual(['Departments', 'Products']);
    expect(tabs().map((link) => link.getAttribute('href'))).toEqual([
      '/beadle/admin/departments',
      '/beadle/admin/products',
    ]);
    expect(active()).toEqual(['Products']);
  });
});
