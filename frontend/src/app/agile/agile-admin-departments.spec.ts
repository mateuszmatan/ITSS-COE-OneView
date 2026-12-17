import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { GroupingDialog, GroupingDialogData } from '@common/shared/grouping-dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import {
  buttonOf,
  choose,
  gridCell,
  gridColumn,
  gridHeaders,
  gridRows,
  settleGrid,
  text,
  toast,
} from '@common/testing/dom';
import {
  agileAccess,
  agileDepartment,
  agileDepartments,
  agileModel,
  departmentHeadAccess,
} from '../testing/fixtures';
import { AgileAdminDepartments, pillarChoices } from './agile-admin-departments';
import { AgileDepartment } from './agile-models';
import { AGILE_VIEW_AS_KEY } from './agile-viewer';

describe('AgileAdminDepartments', () => {
  let fixture: ComponentFixture<AgileAdminDepartments>;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      imports: [AgileAdminDepartments],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileAdminDepartments);
  });

  afterEach(() => {
    http.verify();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const row = (name: string) =>
    gridRows(page()).find((entry) => text(entry.querySelector('.name')) === name)!;
  const summary = () => text(page().querySelector('.summary'));
  const dialogClosing = (...results: unknown[]) => {
    const open = vi.spyOn(TestBed.inject(Dialog), 'open');
    results.forEach((result) =>
      open.mockReturnValueOnce({ closed: of(result) } as unknown as DialogRef<unknown>),
    );
    return open;
  };

  async function load(departments: AgileDepartment[] = agileDepartments()) {
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/agile/access' }).flush(agileAccess());
    http.expectOne({ method: 'GET', url: '/api/agile/model' }).flush(agileModel());
    http.expectOne({ method: 'GET', url: '/api/agile/departments' }).flush(departments);
    await fixture.whenStable();
    await settleGrid();
  }

  it('lists every department with its pillar and its products', async () => {
    await load();

    expect(text(page().querySelector('h2'))).toBe('Departments and their pillar');
    expect(summary()).toBe('2 of 3 departments have a pillar');
    expect(text(page().querySelector('.section-help'))).toContain(
      'A department of Agile COE is a business service of the Catalog; departments themselves are added and renamed there.',
    );
    expect(gridHeaders(page())).toEqual(['Department', 'Pillar', 'Products', '']);
    expect(gridColumn(page(), 'name')).toEqual([
      'Corporate Technology',
      'Custody',
      'Fund Services',
    ]);
    expect(gridColumn(page(), 'pillar')).toEqual([
      'Corporate Technology',
      'Not assigned',
      'Fund Services & ETF',
    ]);
    expect(gridCell(row('Custody'), 'pillar').querySelector('.muted')).not.toBeNull();
    expect(gridColumn(page(), 'productCount')).toEqual(['1', '0', '2']);
    expect(gridColumn(page(), 'actions')).toEqual(['Change pillar', 'Set pillar', 'Change pillar']);
  });

  it('sets the pillar of a department in a dialog, offering the pillars of BBH and those in use', async () => {
    await load([
      ...agileDepartments(),
      agileDepartment({ departmentId: 8, name: 'Markets', pillar: 'Markets Technology' }),
    ]);
    const saved = { ...agileDepartments()[1], pillar: 'IT Shared Services', version: 0 };
    const open = dialogClosing(saved);

    buttonOf(row('Custody'), 'Set the pillar of Custody').click();
    await fixture.whenStable();
    await settleGrid();

    expect(open.mock.calls[0][0]).toBe(GroupingDialog);
    expect(open.mock.calls[0][1]?.data).toMatchObject({
      texts: { title: 'Pillar of Custody', label: 'Pillar' },
      field: 'pillar',
      value: null,
      version: null,
      suggestions: [
        'IT Shared Services',
        'Custody & Markets & AI Lab',
        'Fund Services & ETF',
        'Capital Partners Technology',
        'Corporate Technology',
        'Other',
        'Markets Technology',
      ],
    });
    expect(text(toast())).toContain(
      'Custody saved. It belongs to the pillar IT Shared Services now.',
    );
    expect(text(gridCell(row('Custody'), 'pillar'))).toBe('IT Shared Services');
    expect(text(gridCell(row('Custody'), 'actions'))).toBe('Change pillar');
    expect(summary()).toBe('4 of 4 departments have a pillar');
    http.expectNone('/api/agile/departments');
  });

  it('says that a department belongs to no pillar once it was taken out', async () => {
    await load();
    dialogClosing(agileDepartment({ pillar: null, version: 2 }));

    buttonOf(row('Corporate Technology'), 'Change the pillar of Corporate Technology').click();
    await fixture.whenStable();
    await settleGrid();

    expect(text(toast())).toContain('Corporate Technology saved. It belongs to no pillar now.');
    expect(text(gridCell(row('Corporate Technology'), 'pillar'))).toBe('Not assigned');
    expect(summary()).toBe('1 of 3 departments have a pillar');
  });

  it('shows what someone else saved once the dialog loaded it, also when it closes unsaved', async () => {
    await load();
    const open = dialogClosing(undefined);

    buttonOf(row('Custody'), 'Set the pillar of Custody').click();
    await fixture.whenStable();
    const data = open.mock.calls[0][1]?.data as GroupingDialogData<AgileDepartment>;
    const current = vi.fn();
    data.reload().subscribe(current);
    http
      .expectOne({ method: 'GET', url: '/api/agile/departments' })
      .flush([agileDepartment(), { ...agileDepartments()[1], pillar: 'Other', version: 0 }]);
    await fixture.whenStable();
    await settleGrid();

    expect(current).toHaveBeenCalledWith({ value: 'Other', version: 0 });
    expect(gridColumn(page(), 'pillar')).toEqual(['Corporate Technology', 'Other']);
    expect(toast()).toBeNull();
    http.expectNone('/api/agile/departments');
  });

  it('says that there are no departments yet and where they are added', async () => {
    await load([]);

    expect(text(page().querySelector('.empty-state h3'))).toBe('No departments yet');
    expect(text(page().querySelector('.empty-state p'))).toBe(
      'Add the business services of BBH in the Catalog; they are listed here at once.',
    );
    expect(text(page().querySelector('.empty-state a'))).toBe('Open Business Services');
    expect(page().querySelector('.empty-state a')?.getAttribute('href')).toBe('/admin/departments');
    expect(summary()).toBe('0 of 0 departments have a pillar');
    expect(page().querySelector('ov-grid')).toBeNull();
  });

  it('says that the user has no access when the portal refuses, and reads again for the administrator', async () => {
    await load();

    choose(page().querySelector<HTMLSelectElement>('ov-agile-view-as select')!, 'ann.lee@bbh.com');
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(departmentHeadAccess());
    http
      .expectOne('/api/agile/departments')
      .flush(
        { title: 'Forbidden', status: 403, detail: 'You need the permission Configure Agile COE.' },
        { status: 403, statusText: 'Forbidden' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('ov-agile-no-access h3'))).toBe('You do not have access');
    expect(text(page().querySelector('ov-agile-no-access .reason'))).toBe(
      'You need the permission Configure Agile COE.',
    );
    expect(page().querySelector('.departments')).toBeNull();
    expect(page().querySelector('ov-load-error')).toBeNull();

    buttonOf(page(), 'Back to administrator').click();
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    http.expectOne('/api/agile/departments').flush(agileDepartments());
    await fixture.whenStable();
    await settleGrid();

    expect(page().querySelector('ov-agile-no-access')).toBeNull();
    expect(gridRows(page())).toHaveLength(3);
  });

  it('says why the departments could not be read and reads them again on request', async () => {
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    http.expectOne('/api/agile/model').flush(agileModel());
    http
      .expectOne('/api/agile/departments')
      .flush(
        { detail: 'The database is not reachable.' },
        { status: 502, statusText: 'Bad Gateway' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toBe(
      'The departments could not be loaded. The database is not reachable.',
    );
    expect(page().querySelector('.summary')).toBeNull();

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    http.expectOne('/api/agile/departments').flush(agileDepartments());
    await fixture.whenStable();
    await settleGrid();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(gridRows(page())).toHaveLength(3);
  });
});

describe('pillarChoices', () => {
  it('offers the pillars of BBH first, then the others in use, each once', () => {
    expect(
      pillarChoices(
        ['IT Shared Services', 'Other'],
        [
          agileDepartment({ pillar: 'markets' }),
          agileDepartment({ pillar: 'Other' }),
          agileDepartment({ pillar: null }),
          agileDepartment({ pillar: 'Banking' }),
          agileDepartment({ pillar: 'markets' }),
        ],
      ),
    ).toEqual(['IT Shared Services', 'Other', 'Banking', 'markets']);
    expect(pillarChoices([], [])).toEqual([]);
  });
});
