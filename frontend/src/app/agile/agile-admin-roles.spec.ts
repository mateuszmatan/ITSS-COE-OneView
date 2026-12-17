import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import {
  buttonOf,
  choose,
  gridColumn,
  gridHeaders,
  gridRows,
  settleGrid,
  text,
  toast,
} from '@common/testing/dom';
import {
  agileAccess,
  agileModel,
  agileRoles,
  departmentHeadAccess,
  permissionMatrix,
  roleAssignment,
} from '../testing/fixtures';
import { AgileAdminRoles } from './agile-admin-roles';
import { AgileConfirmDialog, AgileConfirmDialogData } from './agile-confirm-dialog';
import { AgileRoles } from './agile-models';
import { AgileRoleDialog, AgileRoleDialogData } from './agile-role-dialog';
import { AGILE_VIEW_AS_KEY } from './agile-viewer';

const people = () =>
  agileRoles({
    assignments: [
      ...agileRoles().assignments,
      roleAssignment({
        id: 63,
        email: 'bea.fox@bbh.com',
        role: 'TEAM_OWNER',
        departmentId: null,
        departmentName: null,
        productId: 1,
        productName: 'CertScanner',
      }),
      roleAssignment({
        id: 64,
        email: 'Ann.Lee@bbh.com',
        role: 'EXECUTIVE',
        pillar: 'Corporate Technology',
        departmentId: null,
        departmentName: null,
      }),
    ],
    matrix: permissionMatrix([{ role: 'TEAM_OWNER', permission: 'VIEW_REPORTS', allowed: true }]),
  });

describe('AgileAdminRoles', () => {
  let fixture: ComponentFixture<AgileAdminRoles>;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      imports: [AgileAdminRoles],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileAdminRoles);
  });

  afterEach(() => {
    http.verify();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const matrix = () => page().querySelector<HTMLElement>('table.permissions')!;
  const box = (label: string) =>
    [...matrix().querySelectorAll<HTMLInputElement>('input[type=checkbox]')].find((input) => {
      const name = input.getAttribute('aria-label') ?? '';
      return name === label || name.startsWith(`${label}, `);
    })!;
  const differences = () =>
    [...page().querySelectorAll('.differences li')].map((entry) => text(entry));
  const unsaved = () => text(page().querySelector('.save-bar .muted'));
  const dialogClosing = (...results: unknown[]) => {
    const open = vi.spyOn(TestBed.inject(Dialog), 'open');
    results.forEach((result) =>
      open.mockReturnValueOnce({ closed: of(result) } as unknown as DialogRef<unknown>),
    );
    return open;
  };

  async function load(roles: AgileRoles = people()) {
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/agile/access' }).flush(agileAccess());
    http.expectOne({ method: 'GET', url: '/api/agile/model' }).flush(agileModel());
    http.expectOne({ method: 'GET', url: '/api/agile/roles' }).flush(roles);
    await fixture.whenStable();
    await settleGrid();
  }

  async function tick(label: string) {
    box(label).click();
    await fixture.whenStable();
  }

  it('lists the roles of people by person and role, with their scope', async () => {
    await load();

    expect(text(page().querySelector('.assignments h2'))).toBe('Roles of people');
    expect(text(page().querySelector('.assignments .summary'))).toBe('4 roles of 3 people');
    expect(gridHeaders(page())).toEqual(['Person', 'Role', 'Scope', '']);
    expect(gridColumn(page(), 'email')).toEqual([
      'Ann.Lee@bbh.com',
      'ann.lee@bbh.com',
      'bea.fox@bbh.com',
      'joe.coach@bbh.com',
    ]);
    expect(gridColumn(page(), 'role')).toEqual([
      'Executive / Pillar manager',
      'Department head',
      'Team owner',
      'Agile coach',
    ]);
    expect(gridColumn(page(), 'scope')).toEqual([
      'Pillar Corporate Technology',
      'Department Corporate Technology',
      'Product CertScanner',
      'Everywhere',
    ]);
    expect(gridColumn(page(), 'actions')).toEqual(Array(4).fill('Edit Remove'));
  });

  it('shows the permissions of the roles as a table, with the entries that differ from the default marked', async () => {
    await load();

    expect(text(page().querySelector('.matrix h2'))).toBe('Permissions of the roles');
    expect(text(page().querySelector('.matrix .summary'))).toBe('1 entry differs from the default');
    expect(text(page().querySelector('.provisional'))).toBe(
      'Provisional: the permissions of the roles are pending confirmation by the Agile COE.',
    );
    expect([...matrix().querySelectorAll('thead th')].map(text)).toEqual([
      'Permission',
      'Administrator',
      'Executive / Pillar manager',
      'Department head',
      'System owner',
      'Team owner',
      'Team member',
      'Agile coach',
    ]);
    const rows = [...matrix().querySelectorAll('tbody tr')];
    expect(rows.map((row) => text(row.querySelector('th')))).toEqual([
      'View executive dashboard',
      'View department dashboard',
      'View product',
      'View results',
      'View reports',
      'Request assessment Ask for an assessment of a product.',
      'Start assessment',
      'Manage participants',
      'Send reminders',
      'Request report',
      'Review assessment',
      'Manage metrics',
      'Configure Agile COE Change the set-up of Agile COE in OneView Admin.',
    ]);
    expect(
      [...rows[5].querySelectorAll<HTMLInputElement>('input')].map((input) => input.checked),
    ).toEqual([true, true, true, true, false, false, true]);

    const admin = box('Administrator: Configure Agile COE');
    expect(admin.checked).toBe(true);
    expect(admin.disabled).toBe(true);
    expect(admin.getAttribute('aria-label')).toBe('Administrator: Configure Agile COE, fixed');
    expect(admin.getAttribute('title')).toBe('Fixed: an administrator has every permission');
    expect(box('Agile coach: Configure Agile COE').checked).toBe(false);

    const differing = box('Team owner: View reports');
    expect(differing.checked).toBe(true);
    expect(differing.getAttribute('aria-label')).toBe(
      'Team owner: View reports, differs from the default',
    );
    expect(differing.closest('td')?.classList).toContain('differs');
    expect(text(differing.closest('td'))).toBe('*');
    expect(matrix().querySelectorAll('td.differs')).toHaveLength(1);
    expect(differences()).toEqual([
      'Team owner · View reports: allowed, by default not allowed Back to the default',
    ]);
    expect(buttonOf(page(), 'Save permissions').disabled).toBe(true);
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);
  });

  it('changes permissions, puts an entry back to the default and saves only what changed', async () => {
    await load();

    await tick('Team member: Request assessment');

    const ticked = box('Team member: Request assessment');
    expect(ticked.checked).toBe(true);
    expect(ticked.closest('td')?.classList).toContain('unsaved');
    expect(ticked.closest('td')?.classList).toContain('differs');
    expect(unsaved()).toBe('1 unsaved change');
    expect(differences()).toEqual([
      'Team owner · View reports: allowed, by default not allowed Back to the default',
      'Team member · Request assessment: allowed, by default not allowed Not saved Back to the default',
    ]);
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(true);

    buttonOf(page(), 'Back to the default: Team owner: View reports').click();
    await fixture.whenStable();

    expect(box('Team owner: View reports').checked).toBe(false);
    expect(box('Team owner: View reports').closest('td')?.classList).toContain('unsaved');
    expect(unsaved()).toBe('2 unsaved changes');
    expect(text(page().querySelector('.matrix .summary'))).toBe('1 entry differs from the default');

    buttonOf(page(), 'Save permissions').click();
    const request = http.expectOne({ method: 'PUT', url: '/api/agile/roles/matrix' });
    expect(request.request.body).toEqual({
      entries: [
        { role: 'TEAM_OWNER', permission: 'VIEW_REPORTS', allowed: false },
        { role: 'TEAM_MEMBER', permission: 'REQUEST_ASSESSMENT', allowed: true },
      ],
    });
    fixture.detectChanges();
    expect(box('Team member: Request assessment').disabled).toBe(true);
    expect(buttonOf(page(), 'Save permissions').disabled).toBe(true);
    request.flush({
      ...people(),
      matrix: permissionMatrix([
        { role: 'TEAM_MEMBER', permission: 'REQUEST_ASSESSMENT', allowed: true },
      ]),
    });
    await fixture.whenStable();

    expect(text(toast())).toContain(
      'The permissions of the roles saved. 1 entry differs from the default.',
    );
    expect(matrix().querySelectorAll('td.unsaved')).toHaveLength(0);
    expect(box('Team member: Request assessment').checked).toBe(true);
    expect(differences()).toEqual([
      'Team member · Request assessment: allowed, by default not allowed Back to the default',
    ]);
    expect(page().querySelector('.save-bar .muted')).toBeNull();
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);
  });

  it('counts no change when an entry is ticked back as it was saved, and discards changes', async () => {
    await load();

    await tick('System owner: Start assessment');
    expect(unsaved()).toBe('1 unsaved change');
    await tick('System owner: Start assessment');
    expect(page().querySelector('.save-bar .muted')).toBeNull();
    expect(buttonOf(page(), 'Discard changes').disabled).toBe(true);

    await tick('Executive / Pillar manager: View product');
    await tick('Agile coach: Review assessment');
    expect(unsaved()).toBe('2 unsaved changes');

    buttonOf(page(), 'Discard changes').click();
    await fixture.whenStable();

    expect(box('Executive / Pillar manager: View product').checked).toBe(true);
    expect(box('Agile coach: Review assessment').checked).toBe(true);
    expect(matrix().querySelectorAll('td.unsaved')).toHaveLength(0);
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);
  });

  it('says why the permissions were not saved and keeps the changes', async () => {
    await load();
    await tick('Team member: View results');

    buttonOf(page(), 'Save permissions').click();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/roles/matrix' })
      .flush(
        { detail: 'The database is not reachable.' },
        { status: 502, statusText: 'Bad Gateway' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('.save-error'))).toBe(
      'Not saved: The database is not reachable.',
    );
    expect(box('Team member: View results').checked).toBe(true);
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(true);
    expect(toast()).toBeNull();
  });

  it('gives a person a role in a dialog and lists it', async () => {
    await load();
    const saved = roleAssignment({
      id: 70,
      email: 'kim.ray@bbh.com',
      role: 'SYSTEM_OWNER',
      departmentId: 5,
      departmentName: 'Fund Services',
    });
    const open = dialogClosing(saved);

    buttonOf(page(), 'Add a role').click();
    await fixture.whenStable();
    await settleGrid();

    expect(open.mock.calls[0][0]).toBe(AgileRoleDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      assignment: null,
      model: agileModel(),
      reloaded: expect.any(Function),
    } satisfies AgileRoleDialogData);
    expect(text(toast())).toContain(
      'Role given: kim.ray@bbh.com as System owner, department Fund Services.',
    );
    expect(gridColumn(page(), 'email')).toEqual([
      'Ann.Lee@bbh.com',
      'ann.lee@bbh.com',
      'bea.fox@bbh.com',
      'joe.coach@bbh.com',
      'kim.ray@bbh.com',
    ]);
    expect(text(page().querySelector('.assignments .summary'))).toBe('5 roles of 4 people');
    http.expectNone('/api/agile/roles');
  });

  it('edits a role and shows the roles the dialog loaded on the way', async () => {
    await load();
    const open = dialogClosing(
      roleAssignment({
        id: 62,
        email: 'joe.coach@bbh.com',
        role: 'AGILE_COACH',
        pillar: 'Other',
        departmentId: null,
        departmentName: null,
        version: 1,
      }),
      undefined,
    );

    buttonOf(page(), 'Edit the role of joe.coach@bbh.com').click();
    await fixture.whenStable();
    await settleGrid();

    expect((open.mock.calls[0][1]?.data as AgileRoleDialogData).assignment?.id).toBe(62);
    expect(text(toast())).toContain('Role saved: joe.coach@bbh.com as Agile coach, pillar Other.');
    expect(gridColumn(page(), 'scope')).toEqual([
      'Pillar Corporate Technology',
      'Department Corporate Technology',
      'Product CertScanner',
      'Pillar Other',
    ]);

    buttonOf(page(), 'Edit the role of bea.fox@bbh.com').click();
    (open.mock.calls[1][1]?.data as AgileRoleDialogData).reloaded?.(agileRoles());
    await fixture.whenStable();
    await settleGrid();

    expect(gridColumn(page(), 'email')).toEqual(['ann.lee@bbh.com', 'joe.coach@bbh.com']);
  });

  it('asks before a role is removed and takes it from the list', async () => {
    await load();
    const open = dialogClosing(true);

    buttonOf(page(), 'Remove the role of joe.coach@bbh.com').click();
    await fixture.whenStable();
    await settleGrid();

    expect(open.mock.calls[0][0]).toBe(AgileConfirmDialog);
    const data = open.mock.calls[0][1]?.data as AgileConfirmDialogData;
    expect(data).toEqual({
      title: 'Remove the role?',
      message:
        'joe.coach@bbh.com as Agile coach, everywhere. The person loses the permissions of this role at once.',
      confirmLabel: 'Remove role',
      keepLabel: 'Keep it',
      danger: true,
      run: expect.any(Function),
    });
    data.run().subscribe();
    http.expectOne({ method: 'DELETE', url: '/api/agile/roles/assignments/62' }).flush(null);

    expect(text(toast())).toContain('Role removed: joe.coach@bbh.com as Agile coach, everywhere.');
    expect(gridRows(page())).toHaveLength(3);
  });

  it('says that nobody has a role yet', async () => {
    await load(agileRoles({ assignments: [] }));
    const open = dialogClosing(undefined);

    expect(text(page().querySelector('.empty-state h3'))).toBe('Nobody has a role yet');
    expect(page().querySelector('ov-grid')).toBeNull();
    expect(text(page().querySelector('.assignments .summary'))).toBe('0 roles of 0 people');
    expect(page().querySelector('table.permissions')).not.toBeNull();

    buttonOf(page().querySelector('.empty-state')!, 'Add a role').click();

    expect(open.mock.calls[0][0]).toBe(AgileRoleDialog);
  });

  it('says that the user has no access when the portal refuses, and reads again for the administrator', async () => {
    await load();

    choose(page().querySelector<HTMLSelectElement>('ov-agile-view-as select')!, 'ann.lee@bbh.com');
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(departmentHeadAccess());
    http
      .expectOne('/api/agile/roles')
      .flush(
        { title: 'Forbidden', status: 403, detail: 'You need the permission Configure Agile COE.' },
        { status: 403, statusText: 'Forbidden' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('ov-agile-no-access h3'))).toBe('You do not have access');
    expect(text(page().querySelector('ov-agile-no-access .reason'))).toBe(
      'You need the permission Configure Agile COE.',
    );
    expect(page().querySelector('.assignments')).toBeNull();
    expect(page().querySelector('table.permissions')).toBeNull();
    expect(page().querySelector('ov-load-error')).toBeNull();

    buttonOf(page(), 'Back to administrator').click();
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    http.expectOne('/api/agile/roles').flush(people());
    await fixture.whenStable();
    await settleGrid();

    expect(page().querySelector('ov-agile-no-access')).toBeNull();
    expect(gridRows(page())).toHaveLength(4);
  });

  it('shows that the roles are being read, says why they could not be read and reads them again', async () => {
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    http.expectOne('/api/agile/model').flush(agileModel());
    const roles = http.expectOne('/api/agile/roles');
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();

    expect(page().querySelector('ov-loading')).not.toBeNull();
    expect(buttonOf(page(), 'Add a role').disabled).toBe(true);

    roles.flush(
      { detail: 'The database is not reachable.' },
      { status: 502, statusText: 'Bad Gateway' },
    );
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toBe(
      'The roles could not be loaded. The database is not reachable.',
    );
    expect(page().querySelector('table.permissions')).toBeNull();

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    http.expectOne('/api/agile/roles').flush(people());
    await fixture.whenStable();
    await settleGrid();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(gridRows(page())).toHaveLength(4);
  });
});
