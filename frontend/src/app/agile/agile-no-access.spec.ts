import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  CONTEXT_APPLICATION_KEY,
  CONTEXT_DEPARTMENT_KEY,
  OneViewContext,
} from '@common/context/oneview-context';
import { buttonOf, text } from '@common/testing/dom';
import { agileAccess, departmentHeadAccess } from '../testing/fixtures';
import { AgileAccess } from './agile-models';
import { AgileNoAccess, NO_ROLE_FOR_PAGE, deniedReason } from './agile-no-access';

const refused = (detail?: unknown) =>
  new HttpErrorResponse({
    status: 403,
    statusText: 'Forbidden',
    error: detail === undefined ? null : { title: 'Forbidden', status: 403, detail },
  });

describe('AgileNoAccess', () => {
  let fixture: ComponentFixture<AgileNoAccess>;
  let context: OneViewContext;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    context = TestBed.inject(OneViewContext);
    fixture = TestBed.createComponent(AgileNoAccess);
  });

  afterEach(() => {
    TestBed.inject(HttpTestingController).verify();
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const places = () => [...page().querySelectorAll('.places button')].map(text);

  async function show(error: unknown, access: AgileAccess | null = null) {
    fixture.componentRef.setInput('error', error);
    fixture.componentRef.setInput('access', access);
    await fixture.whenStable();
  }

  it('says that the user has no access and which permission is missing, in the words of the portal', async () => {
    await show(refused('You need the permission View executive dashboard.'));

    expect(page().querySelector('.no-access')?.getAttribute('role')).toBe('alert');
    expect(text(page().querySelector('h3'))).toBe('You do not have access');
    expect(text(page().querySelector('.reason'))).toBe(
      'You need the permission View executive dashboard.',
    );
    expect(page().querySelector('.places')).toBeNull();
    expect(text(page().querySelector('.hint'))).toBe(
      'An administrator of Agile COE gives people their roles in OneView Admin, under Roles and permissions.',
    );
  });

  it('offers the department a department head may open instead of all departments', async () => {
    await show(
      refused('You need the permission View executive dashboard.'),
      departmentHeadAccess(),
    );

    expect(text(page().querySelector('.hint'))).toBe('Your roles in Agile COE let you open:');
    expect(places()).toEqual(['Department Corporate Technology']);

    buttonOf(page(), 'Department Corporate Technology').click();

    expect(context.scope()).toEqual({ departmentId: 3, productId: null });
  });

  it('offers the products of the roles and all departments to an executive, but not where the user already is', async () => {
    context.choose(3);
    await show(
      refused('You need the permission View department dashboard for Corporate Technology.'),
      agileAccess({
        administrator: false,
        viewingAs: 'sam.owner@bbh.com',
        executive: true,
        roles: [
          { ...departmentHeadAccess().roles[0] },
          { ...departmentHeadAccess().roles[0], departmentId: 5, departmentName: null },
          {
            role: 'SYSTEM_OWNER',
            pillar: null,
            departmentId: null,
            departmentName: null,
            productId: 6,
            productName: 'Ledger',
            departmentDashboard: false,
          },
          {
            role: 'TEAM_OWNER',
            pillar: null,
            departmentId: null,
            departmentName: null,
            productId: 6,
            productName: 'Ledger',
            departmentDashboard: false,
          },
          {
            role: 'EXECUTIVE',
            pillar: 'Fund Services & ETF',
            departmentId: null,
            departmentName: null,
            productId: null,
            productName: null,
            departmentDashboard: true,
          },
        ],
      }),
    );

    expect(places()).toEqual(['All departments', 'Department 5', 'Product Ledger']);

    buttonOf(page(), 'Product Ledger').click();
    expect(context.scope()).toEqual({ departmentId: 3, productId: 6 });

    await fixture.whenStable();
    expect(places()).toEqual([
      'All departments',
      'Department Corporate Technology',
      'Department 5',
    ]);

    buttonOf(page(), 'All departments').click();
    expect(context.scope()).toEqual({ departmentId: null, productId: null });
  });

  it('opens a product in its own department once the bar knows it', async () => {
    context.refresh();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/departments').flush([{ id: 5, name: 'Fund Services' }]);
    http
      .expectOne('/api/products')
      .flush([
        { id: 6, code: 'LEDG', name: 'Ledger', departmentId: 5, departmentName: 'Fund Services' },
      ]);
    await show(
      refused('You need the permission View executive dashboard.'),
      departmentHeadAccess({
        roles: [
          {
            role: 'TEAM_MEMBER',
            pillar: null,
            departmentId: null,
            departmentName: null,
            productId: 6,
            productName: null,
            departmentDashboard: false,
          },
        ],
      }),
    );

    expect(places()).toEqual(['Product 6']);
    buttonOf(page(), 'Product 6').click();

    expect(context.scope()).toEqual({ departmentId: 5, productId: 6 });
  });

  it('offers the products of a department, not the department, to a role that may not open its dashboard', async () => {
    context.refresh();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('/api/departments').flush([
      { id: 5, name: 'Fund Services' },
      { id: 4, name: 'Custody' },
    ]);
    http.expectOne('/api/products').flush([
      {
        id: 1,
        code: 'ADX',
        name: 'Alts Data Explorer',
        departmentId: 5,
        departmentName: 'Fund Services',
      },
      {
        id: 2,
        code: 'FAH',
        name: 'Fund Accounting Hub',
        departmentId: 5,
        departmentName: 'Fund Services',
      },
      { id: 4, code: 'LEDG', name: 'Ledger', departmentId: 4, departmentName: 'Custody' },
    ]);
    context.choose(5);
    await show(
      refused(
        'You do not have access to this department. You need the permission View department dashboard.',
      ),
      departmentHeadAccess({
        roles: [
          {
            role: 'SYSTEM_OWNER',
            pillar: null,
            departmentId: 5,
            departmentName: 'Fund Services',
            productId: null,
            productName: null,
            departmentDashboard: false,
          },
        ],
      }),
    );

    expect(places()).toEqual(['Product Alts Data Explorer', 'Product Fund Accounting Hub']);
    buttonOf(page(), 'Product Fund Accounting Hub').click();
    expect(context.scope()).toEqual({ departmentId: 5, productId: 2 });
  });

  it('has a sentence of its own when the portal gives no reason', () => {
    expect(NO_ROLE_FOR_PAGE).toBe('Your roles in Agile COE do not cover this page.');
    expect(deniedReason(refused())).toBe(NO_ROLE_FOR_PAGE);
    expect(deniedReason(refused('   '))).toBe(NO_ROLE_FOR_PAGE);
    expect(deniedReason(refused(42))).toBe(NO_ROLE_FOR_PAGE);
    expect(deniedReason(new Error('refused'))).toBe(NO_ROLE_FOR_PAGE);
    expect(deniedReason(undefined)).toBe(NO_ROLE_FOR_PAGE);
    expect(deniedReason(refused('  You need the permission Request report for Ledger. '))).toBe(
      'You need the permission Request report for Ledger.',
    );
  });
});
