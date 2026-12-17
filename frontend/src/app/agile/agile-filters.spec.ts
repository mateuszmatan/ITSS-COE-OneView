import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ChangeDetectionStrategy, Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import {
  CONTEXT_APPLICATION_KEY,
  CONTEXT_DEPARTMENT_KEY,
  OneViewContext,
} from '@common/context/oneview-context';
import { choose, fieldOf, optionsOf, selectOf, text, unexplained } from '@common/testing/dom';
import { agileExecutiveDashboard } from '../testing/fixtures';
import { AgileFilters, DepartmentChoice } from './agile-filters';
import { AgilePeriod, AssessmentStatus } from './agile-models';

const dashboard = agileExecutiveDashboard();

@Component({
  imports: [AgileFilters],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ov-agile-filters
      [periods]="periods()"
      [period]="period()"
      [status]="status()"
      [pillars]="pillars()"
      [pillar]="pillar()"
      [departments]="departments()"
    >
      <button type="button" class="extra">Refresh</button>
    </ov-agile-filters>
  `,
})
class Host {
  readonly periods = signal<AgilePeriod[]>(dashboard.periods);
  readonly period = signal('LATEST');
  readonly status = signal<AssessmentStatus | null>(null);
  readonly pillars = signal<string[] | null>(dashboard.pillars);
  readonly pillar = signal<string | null>(null);
  readonly departments = signal<DepartmentChoice[] | null>(dashboard.departments);
}

describe('AgileFilters', () => {
  let harness: RouterTestingHarness;
  let fixture: ComponentFixture<unknown>;
  let host: Host;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([{ path: 'agile', component: Host }]),
      ],
    });
    harness = await RouterTestingHarness.create('/agile?tab=results');
    fixture = harness.fixture;
    host = harness.routeDebugElement!.componentInstance as Host;
    await fixture.whenStable();
  });

  afterEach(() => {
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => harness.routeNativeElement as HTMLElement;
  const filters = () => page().querySelector<HTMLElement>('ov-agile-filters')!;
  const labels = () => [...filters().querySelectorAll('ov-label')].map(text);
  const url = () => TestBed.inject(Router).url;

  it('has the four filters of the specification, each explained, and what the page adds', () => {
    expect(filters().getAttribute('role')).toBe('group');
    expect(filters().getAttribute('aria-label')).toBe('Filters');
    expect(labels()).toEqual(['Pillar', 'Department', 'Assessment period', 'Assessment status']);
    expect(unexplained(page())).toEqual([]);
    expect(text(filters().querySelector('.extra'))).toBe('Refresh');
  });

  it('lists the pillars, the half-years and all eight statuses', () => {
    expect(optionsOf(selectOf(page(), 'Pillar'))).toEqual([
      'All pillars',
      'Corporate Technology',
      'Fund Services & ETF',
    ]);
    expect(optionsOf(selectOf(page(), 'Assessment period'))).toEqual([
      'Latest assessment',
      '2026 H2',
      '2026 H1',
    ]);
    expect(optionsOf(selectOf(page(), 'Assessment status'))).toEqual([
      'All statuses',
      'Not started',
      'Requested',
      'In progress',
      'Ready for review',
      'Report requested',
      'Under review',
      'Completed',
      'Overdue',
    ]);
    expect(selectOf(page(), 'Pillar').value).toBe('');
    expect(selectOf(page(), 'Assessment period').value).toBe('LATEST');
    expect(selectOf(page(), 'Assessment status').value).toBe('');
  });

  it('writes the pillar, the period and the status to the address and keeps what else is there', async () => {
    choose(selectOf(page(), 'Pillar'), 'Fund Services & ETF');
    await fixture.whenStable();
    expect(url()).toBe('/agile?tab=results&pillar=Fund%20Services%20%26%20ETF');

    choose(selectOf(page(), 'Assessment period'), '2026 H1');
    await fixture.whenStable();
    expect(url()).toBe('/agile?tab=results&pillar=Fund%20Services%20%26%20ETF&period=2026-H1');

    choose(selectOf(page(), 'Assessment status'), 'Ready for review');
    await fixture.whenStable();
    expect(url()).toBe(
      '/agile?tab=results&pillar=Fund%20Services%20%26%20ETF&period=2026-H1&status=READY_FOR_REVIEW',
    );
  });

  it('takes a filter out of the address when it is set back to all, and the latest assessment needs none', async () => {
    await harness.navigateByUrl(
      '/agile?pillar=Corporate%20Technology&period=2026-H2&status=OVERDUE',
    );
    await fixture.whenStable();

    choose(selectOf(page(), 'Pillar'), 'All pillars');
    await fixture.whenStable();
    expect(url()).toBe('/agile?period=2026-H2&status=OVERDUE');

    choose(selectOf(page(), 'Assessment period'), 'Latest assessment');
    await fixture.whenStable();
    expect(url()).toBe('/agile?status=OVERDUE');

    choose(selectOf(page(), 'Assessment status'), 'All statuses');
    await fixture.whenStable();
    expect(url()).toBe('/agile');
  });

  it('shows what is chosen', async () => {
    host.pillar.set('Fund Services & ETF');
    host.period.set('2026-H2');
    host.status.set('COMPLETED');
    await fixture.whenStable();

    expect(selectOf(page(), 'Pillar').value).toBe('Fund Services & ETF');
    expect(selectOf(page(), 'Assessment period').value).toBe('2026-H2');
    expect(selectOf(page(), 'Assessment status').value).toBe('COMPLETED');
  });

  it('opens the department chosen, and lists only real departments', () => {
    const context = TestBed.inject(OneViewContext);
    const department = selectOf(page(), 'Department');

    expect(optionsOf(department)).toEqual([
      'All departments',
      'Corporate Technology',
      'Fund Services',
    ]);

    choose(department, 'All departments');
    expect(context.scope()).toEqual({ departmentId: null, productId: null });

    choose(department, 'Fund Services');
    expect(context.scope()).toEqual({ departmentId: 5, productId: null });
    expect(url()).toBe('/agile?tab=results');
  });

  it('leaves the pillar and the department out on the page of one department', async () => {
    host.pillars.set(null);
    host.departments.set(null);
    await fixture.whenStable();

    expect(labels()).toEqual(['Assessment period', 'Assessment status']);
    expect(fieldOf(page(), 'Pillar')).toBeNull();
    expect(fieldOf(page(), 'Department')).toBeNull();
  });
});
