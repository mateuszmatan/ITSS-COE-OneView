import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  buttonOf,
  choose,
  fieldOf,
  inputOf,
  optionsOf,
  selectOf,
  text,
  unexplained,
} from '@common/testing/dom';
import {
  agileApplication,
  agileDepartments,
  agileModel,
  agileRoles,
  notInAgile,
  roleAssignment,
} from '../testing/fixtures';
import { RoleAssignment } from './agile-models';
import { AgileRoleDialog, AgileRoleDialogData, roleHint } from './agile-role-dialog';

describe('roleHint', () => {
  it('says what an administrator may do everywhere and in a scope, and where the others are set', () => {
    expect(roleHint('ADMIN', 'EVERYWHERE')).toBe(
      'An administrator everywhere has every permission and configures Agile COE',
    );
    expect(roleHint('ADMIN', 'DEPARTMENT')).toBe(
      'An administrator with a scope has every permission there, but does not configure Agile COE',
    );
    expect(roleHint('TEAM_OWNER', 'PRODUCT')).toBe(
      'The permissions of the role are set in the table of permissions on this page',
    );
    expect(roleHint(null, 'EVERYWHERE')).toBe(
      'The permissions of the role are set in the table of permissions on this page',
    );
  });
});

describe('AgileRoleDialog', () => {
  let fixture: ComponentFixture<AgileRoleDialog>;
  let http: HttpTestingController;
  const close = vi.fn();
  const reloaded = vi.fn();

  async function open(assignment: RoleAssignment | null, loaded = true) {
    TestBed.configureTestingModule({
      imports: [AgileRoleDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useValue: { assignment, model: agileModel(), reloaded } satisfies AgileRoleDialogData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileRoleDialog);
    fixture.detectChanges();
    if (loaded) {
      http.expectOne('/api/agile/departments').flush(agileDepartments());
      http.expectOne('/api/agile/applications').flush([notInAgile(), agileApplication()]);
    }
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
    reloaded.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const alert = () => text(page().querySelector('.banner:not(.load-error)[role=alert]'));
  const errorOf = (label: string) => text(fieldOf(page(), label)?.querySelector('ov-error'));

  async function type(label: string, value: string) {
    const input = inputOf(page(), label);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function pick(label: string, option: string) {
    choose(selectOf(page(), label), option);
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('gives a person a role everywhere', async () => {
    await open(null);

    expect(text(page().querySelector('h2'))).toBe('Give a person a role');
    expect(unexplained(page())).toEqual([]);
    expect(optionsOf(selectOf(page(), 'Role'))).toEqual([
      'Choose a role',
      'Administrator',
      'Executive / Pillar manager',
      'Department head',
      'System owner',
      'Team owner',
      'Team member',
      'Agile coach',
    ]);
    expect(optionsOf(selectOf(page(), 'Scope'))).toEqual([
      'Everywhere',
      'Pillar',
      'Department',
      'Product',
    ]);
    expect(fieldOf(page(), 'Pillar')).toBeNull();
    expect(text(page().querySelector('button[type=submit]'))).toBe('Add role');

    await type('E-mail', ' Kim.Ray@bbh.com ');
    await pick('Role', 'Executive / Pillar manager');
    await submit();

    const request = http.expectOne({ method: 'POST', url: '/api/agile/roles/assignments' });
    expect(request.request.body).toEqual({
      email: 'Kim.Ray@bbh.com',
      role: 'EXECUTIVE',
      pillar: null,
      departmentId: null,
      productId: null,
    });
    const saved = roleAssignment({
      id: 70,
      email: 'Kim.Ray@bbh.com',
      role: 'EXECUTIVE',
      departmentId: null,
      departmentName: null,
    });
    request.flush(saved, { status: 201, statusText: 'Created' });

    expect(close).toHaveBeenCalledWith(saved);
  });

  it('asks for the pillar, the department or the product that the scope names', async () => {
    await open(null);

    await type('E-mail', 'kim.ray');
    await pick('Scope', 'Pillar');
    await submit();

    expect(errorOf('E-mail')).toBe('Enter an e-mail address');
    expect(errorOf('Role')).toBe('Required');
    expect(errorOf('Pillar')).toBe('Choose the pillar');
    expect(optionsOf(selectOf(page(), 'Pillar'))).toEqual([
      'Choose a pillar',
      ...agileModel().pillars,
    ]);

    await pick('Scope', 'Department');
    await submit();
    expect(errorOf('Department')).toBe('Choose the department');
    expect(optionsOf(selectOf(page(), 'Department'))).toEqual([
      'Choose a department',
      'Corporate Technology',
      'Custody',
      'Fund Services',
    ]);

    await pick('Scope', 'Product');
    await submit();
    expect(errorOf('Product')).toBe('Choose the product');
    expect(optionsOf(selectOf(page(), 'Product'))).toEqual([
      'Choose a product',
      'CertScanner (CERT) · Corporate Technology',
      'PayHub (PAY) · Fund Services',
    ]);
    http.expectNone('/api/agile/roles/assignments');
    expect(close).not.toHaveBeenCalled();
  });

  it('sends only the scope chosen last', async () => {
    await open(null);

    await type('E-mail', 'sam.owner@bbh.com');
    await pick('Role', 'Team owner');
    await pick('Scope', 'Pillar');
    await pick('Pillar', 'Fund Services & ETF');
    await pick('Scope', 'Product');
    await pick('Product', 'PayHub (PAY) · Fund Services');
    await submit();

    expect(
      http.expectOne({ method: 'POST', url: '/api/agile/roles/assignments' }).request.body,
    ).toEqual({
      email: 'sam.owner@bbh.com',
      role: 'TEAM_OWNER',
      pillar: null,
      departmentId: null,
      productId: 2,
    });
  });

  it('says what an administrator may do in the scope chosen', async () => {
    await open(null);

    await pick('Role', 'Administrator');
    expect(text(fieldOf(page(), 'Role')?.querySelector('ov-hint'))).toBe(
      'An administrator everywhere has every permission and configures Agile COE',
    );

    await pick('Scope', 'Department');
    expect(text(fieldOf(page(), 'Role')?.querySelector('ov-hint'))).toBe(
      'An administrator with a scope has every permission there, but does not configure Agile COE',
    );
  });

  it('changes a role with the version it was read at', async () => {
    await open(roleAssignment());

    expect(text(page().querySelector('h2'))).toBe('Role of ann.lee@bbh.com');
    expect(inputOf(page(), 'E-mail').value).toBe('ann.lee@bbh.com');
    expect(selectOf(page(), 'Scope').selectedOptions[0].textContent?.trim()).toBe('Department');
    expect(selectOf(page(), 'Department').selectedOptions[0].textContent?.trim()).toBe(
      'Corporate Technology',
    );
    expect(text(page().querySelector('button[type=submit]'))).toBe('Save');

    await pick('Department', 'Fund Services');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/agile/roles/assignments/61' });
    expect(request.request.body).toEqual({
      email: 'ann.lee@bbh.com',
      role: 'DEPARTMENT_HEAD',
      pillar: null,
      departmentId: 5,
      productId: null,
      version: 0,
    });
    const saved = roleAssignment({ departmentId: 5, departmentName: 'Fund Services', version: 1 });
    request.flush(saved);

    expect(close).toHaveBeenCalledWith(saved);
  });

  it('keeps a pillar that no department has any more', async () => {
    await open(
      roleAssignment({
        role: 'EXECUTIVE',
        pillar: 'Wealth',
        departmentId: null,
        departmentName: null,
      }),
    );

    expect(selectOf(page(), 'Pillar').selectedOptions[0].textContent?.trim()).toBe('Wealth');
    expect(optionsOf(selectOf(page(), 'Pillar')).at(-1)).toBe('Wealth');
  });

  it('says that the person already has the role', async () => {
    await open(null);
    await type('E-mail', 'ann.lee@bbh.com');
    await pick('Role', 'Agile coach');
    await submit();

    http
      .expectOne({ method: 'POST', url: '/api/agile/roles/assignments' })
      .flush(
        { detail: 'ann.lee@bbh.com already is Agile coach everywhere.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(alert()).toBe('Not added: ann.lee@bbh.com already is Agile coach everywhere.');
    expect(close).not.toHaveBeenCalled();
  });

  it('shows the changes of someone else when the version is stale, and says when the role was removed', async () => {
    await open(roleAssignment());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/roles/assignments/61' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    const theirs = agileRoles();
    theirs.assignments[0] = roleAssignment({ role: 'SYSTEM_OWNER', version: 3 });
    http.expectOne('/api/agile/roles').flush(theirs);
    await fixture.whenStable();

    expect(reloaded).toHaveBeenCalledWith(theirs);
    expect(alert()).toBe(
      'Not saved: someone else changed the role of ann.lee@bbh.com after you opened it. The form now shows their changes: make your change again, then save.',
    );
    expect(selectOf(page(), 'Role').selectedOptions[0].textContent?.trim()).toBe('System owner');

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/roles/assignments/61' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    http.expectOne('/api/agile/roles').flush(agileRoles({ assignments: [] }));
    await fixture.whenStable();

    expect(alert()).toBe(
      'Not saved: someone else changed the role of ann.lee@bbh.com after you opened it. The role was removed, so there is nothing to save. Close the dialog.',
    );
  });

  it('shows the reason of the server when the version is current', async () => {
    await open(roleAssignment());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/roles/assignments/61' })
      .flush(
        { detail: 'ann.lee@bbh.com already is Department head of Corporate Technology.' },
        { status: 409, statusText: 'Conflict' },
      );
    http
      .expectOne('/api/agile/roles')
      .flush({ detail: 'Timeout' }, { status: 504, statusText: 'Gateway Timeout' });
    await fixture.whenStable();

    expect(alert()).toBe(
      'Not saved: ann.lee@bbh.com already is Department head of Corporate Technology. The current roles could not be loaded: Timeout',
    );
  });

  it('marks the fields the portal refused', async () => {
    await open(null);
    await type('E-mail', 'kim.ray@bbh.com');
    await pick('Role', 'Team member');
    await submit();

    http
      .expectOne({ method: 'POST', url: '/api/agile/roles/assignments' })
      .flush(
        { errors: [{ field: 'email', message: 'enter a person of BBH' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(alert()).toBe('The portal did not accept some values. They are marked in the form.');
    expect(errorOf('E-mail')).toBe('enter a person of BBH');
  });

  it('says when the departments and products could not be read and reads them again', async () => {
    await open(null, false);
    const products = http.expectOne('/api/agile/applications');
    http
      .expectOne('/api/agile/departments')
      .flush(
        { detail: 'You need the permission Configure Agile COE.' },
        { status: 403, statusText: 'Forbidden' },
      );
    expect(products.cancelled).toBe(true);
    await fixture.whenStable();

    expect(text(page().querySelector('.load-error .banner-text'))).toBe(
      'The departments and products could not be loaded. You need the permission Configure Agile COE.',
    );

    buttonOf(page(), 'Try again').click();
    http.expectOne('/api/agile/departments').flush(agileDepartments());
    http.expectOne('/api/agile/applications').flush([agileApplication()]);
    await fixture.whenStable();

    expect(page().querySelector('.load-error')).toBeNull();
    await pick('Scope', 'Product');
    expect(optionsOf(selectOf(page(), 'Product'))).toEqual([
      'Choose a product',
      'CertScanner (CERT) · Corporate Technology',
    ]);
  });
});
