import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import {
  CONTEXT_APPLICATION_KEY,
  CONTEXT_DEPARTMENT_KEY,
  OneViewContext,
} from '@common/context/oneview-context';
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
  agileApplication,
  agileModel,
  departmentHeadAccess,
  notInAgile,
} from '../testing/fixtures';
import { AgileAdminTeams } from './agile-admin-teams';
import { AgileAccess, AgileApplication } from './agile-models';
import { AgileTeamDialog, AgileTeamDialogData } from './agile-team-dialog';
import { AGILE_VIEW_AS_KEY } from './agile-viewer';

const ledger = () =>
  agileApplication({
    productId: 6,
    code: 'LEDG',
    name: 'Ledger',
    apolloId: null,
    departmentId: 5,
    departmentName: 'Fund Services',
    pillar: 'Fund Services & ETF',
    enabled: false,
    teamName: 'Ledger Team',
    framework: 'SAFE',
    coach: null,
    coachEmail: null,
    status: 'NOT_STARTED',
    version: 2,
  });
const teams = () => [agileApplication(), ledger(), notInAgile()];

describe('AgileAdminTeams', () => {
  let fixture: ComponentFixture<AgileAdminTeams>;
  let http: HttpTestingController;
  let context: OneViewContext;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      imports: [AgileAdminTeams],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    context = TestBed.inject(OneViewContext);
    fixture = TestBed.createComponent(AgileAdminTeams);
  });

  afterEach(() => {
    http.verify();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    localStorage.removeItem(CONTEXT_DEPARTMENT_KEY);
    localStorage.removeItem(CONTEXT_APPLICATION_KEY);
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

  async function load(
    applications: AgileApplication[] = teams(),
    access: AgileAccess = agileAccess(),
  ) {
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/agile/access' }).flush(access);
    http.expectOne({ method: 'GET', url: '/api/agile/model' }).flush(agileModel());
    http.expectOne({ method: 'GET', url: '/api/agile/applications' }).flush(applications);
    await fixture.whenStable();
    await settleGrid();
  }

  it('lists every product of the catalog with its team and how it takes part', async () => {
    await load();

    expect(text(page().querySelector('h2'))).toBe('Teams');
    expect(summary()).toBe('BBH · 1 of 3 products take part');
    expect(text(page().querySelector('.section-help'))).toContain(
      'The pillar is the one of its department; change it on the Departments tab.',
    );
    expect(gridHeaders(page())).toEqual([
      'Product',
      'Team',
      'Way of working',
      'Agile coach',
      'Apollo ID',
      'Pillar',
      'Status',
      'Takes part',
      '',
    ]);
    expect(gridColumn(page(), 'name')).toEqual(['CertScanner CERT', 'Ledger LEDG', 'PayHub PAY']);
    expect(gridColumn(page(), 'team')).toEqual(['Cert Squad', 'Ledger Team', '']);
    expect(gridColumn(page(), 'framework')).toEqual(['Scrum', 'SAFe', 'Not set']);
    expect(
      gridRows(page()).map((row) => text(gridCell(row, 'coach').querySelector('.coach'))),
    ).toEqual(['Joe Coach', '', '']);
    expect(
      gridRows(page()).map((row) => text(gridCell(row, 'coach').querySelector('.coach-email'))),
    ).toEqual(['joe.coach@bbh.com', '', '']);
    expect(gridColumn(page(), 'apolloId')).toEqual(['APM0012345', 'Not mapped', 'Not mapped']);
    expect(gridColumn(page(), 'pillar')).toEqual([
      'Corporate Technology',
      'Fund Services & ETF',
      'Not assigned',
    ]);
    expect(gridColumn(page(), 'status')).toEqual(['In progress', '', '']);
    expect(gridColumn(page(), 'enabled')).toEqual([
      'Takes part',
      'Does not take part',
      'Not set up',
    ]);
    expect(
      gridRows(page()).map((entry) => gridCell(entry, 'enabled').querySelector('.chip')?.className),
    ).toEqual(['chip success', 'chip neutral', 'chip neutral']);
    expect(gridColumn(page(), 'actions')).toEqual(['Edit', 'Edit', 'Set up']);
    expect(page().querySelector('.read-only')).toBeNull();
  });

  it('lists only the products of the business service or the application chosen above', async () => {
    context.choose(5);
    await load();

    expect(gridColumn(page(), 'name')).toEqual(['Ledger LEDG', 'PayHub PAY']);
    expect(summary()).toBe('Fund Services · 0 of 2 products take part');

    context.choose(3, 1);
    await fixture.whenStable();
    await settleGrid();

    expect(gridColumn(page(), 'name')).toEqual(['CertScanner CERT']);
    expect(summary()).toBe('CertScanner · 1 of 1 product takes part');
  });

  it('says that there are no products yet, in all of BBH or in what is chosen above', async () => {
    await load([]);

    expect(text(page().querySelector('.empty-state h3'))).toBe('No products yet');
    expect(text(page().querySelector('.empty-state p'))).toBe(
      'Every product of the catalog has a team here. Add products on the Products tab.',
    );
    expect(page().querySelector('ov-grid')).toBeNull();

    context.choose(4);
    await fixture.whenStable();

    expect(text(page().querySelector('.empty-state h3'))).toBe(
      'No products in the chosen business service yet',
    );
  });

  it('sets up a team in a dialog and shows what was saved', async () => {
    await load();
    const saved = notInAgile({
      enabled: true,
      setUp: true,
      teamName: 'Pay Crew',
      framework: 'KANBAN',
      version: 0,
    });
    const open = dialogClosing(saved);

    buttonOf(row('PayHub'), 'Set up the team of PayHub').click();
    await fixture.whenStable();
    await settleGrid();

    expect(open.mock.calls[0][0]).toBe(AgileTeamDialog);
    expect(open.mock.calls[0][1]?.data).toEqual({
      application: notInAgile(),
      frameworks: agileModel().frameworks,
      reloaded: expect.any(Function),
    });
    expect(text(toast())).toContain('The team of PayHub saved. It takes part in Agile COE.');
    expect(text(gridCell(row('PayHub'), 'team'))).toBe('Pay Crew');
    expect(text(gridCell(row('PayHub'), 'framework'))).toBe('Kanban');
    expect(text(gridCell(row('PayHub'), 'enabled'))).toBe('Takes part');
    expect(text(gridCell(row('PayHub'), 'actions'))).toBe('Edit');
    expect(summary()).toBe('BBH · 2 of 3 products take part');
    http.expectNone('/api/agile/applications');
  });

  it('opens the dialog of a team from the name of its product too, and says when the product no longer takes part', async () => {
    await load();
    const open = dialogClosing(agileApplication({ enabled: false, version: 2 }));

    buttonOf(row('CertScanner'), 'Open the team of CertScanner').click();
    await fixture.whenStable();
    await settleGrid();

    expect((open.mock.calls[0][1]?.data as AgileTeamDialogData).application).toEqual(
      agileApplication(),
    );
    expect(text(toast())).toContain(
      'The team of CertScanner saved. It does not take part in Agile COE.',
    );
    expect(text(gridCell(row('CertScanner'), 'enabled'))).toBe('Does not take part');
    expect(text(gridCell(row('CertScanner'), 'status'))).toBe('');
    expect(summary()).toBe('BBH · 0 of 3 products take part');
  });

  it('shows what the dialog saved or loaded on the way, also when it closes unsaved', async () => {
    await load();
    const open = dialogClosing(undefined);

    buttonOf(row('CertScanner'), 'Edit the team of CertScanner').click();
    await fixture.whenStable();
    const data = open.mock.calls[0][1]?.data as AgileTeamDialogData;
    data.reloaded?.(agileApplication({ apolloId: 'APM0099999', teamName: 'Scanner Squad' }));
    await fixture.whenStable();
    await settleGrid();

    expect(text(gridCell(row('CertScanner'), 'apolloId'))).toBe('APM0099999');
    expect(text(gridCell(row('CertScanner'), 'team'))).toBe('Scanner Squad');
    expect(toast()).toBeNull();
  });

  it('shows the teams to who may not configure, says why they cannot be changed and opens no dialog', async () => {
    await load(teams(), departmentHeadAccess({ viewingAs: null, people: [] }));
    const open = dialogClosing(agileApplication());

    expect(text(page().querySelector('.read-only'))).toBe(
      'You see the teams but cannot change them. You need the permission Configure Agile COE.',
    );
    expect(page().querySelector('.read-only')?.getAttribute('role')).toBe('status');
    expect(gridRows(page())).toHaveLength(3);
    const edit = buttonOf(row('CertScanner'), 'Edit the team of CertScanner');
    const name = buttonOf(row('CertScanner'), 'Open the team of CertScanner');
    expect(edit.disabled).toBe(true);
    expect(edit.getAttribute('title')).toBe('You need the permission Configure Agile COE.');
    expect(name.disabled).toBe(true);
    expect(name.getAttribute('title')).toBe('You need the permission Configure Agile COE.');

    edit.click();
    name.click();

    expect(open).not.toHaveBeenCalled();
    expect(page().querySelector('ov-agile-view-as .view-as')).toBeNull();
  });

  it('says the status is not available for a team outside what the viewer may see', async () => {
    const outside = agileApplication({ coach: null, coachEmail: null, status: null });
    await load([outside], departmentHeadAccess({ viewingAs: null, people: [] }));

    expect(text(row('CertScanner').querySelector('.not-available'))).toBe('Not available to you');
    expect(row('CertScanner').querySelector('ov-assessment-status')).toBeNull();
  });

  it('lets nothing be changed before it is known what the user may do', async () => {
    fixture.detectChanges();
    http.expectOne('/api/agile/model').flush(agileModel());
    http.expectOne('/api/agile/applications').flush(teams());
    const access = http.expectOne('/api/agile/access');
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();
    await settleGrid();

    expect(page().querySelector('ov-loading')).not.toBeNull();
    expect(page().querySelector('.read-only')).toBeNull();
    expect(buttonOf(row('CertScanner'), 'Edit the team of CertScanner').disabled).toBe(true);

    access.flush(agileAccess());
    await fixture.whenStable();

    expect(page().querySelector('ov-loading')).toBeNull();
    expect(buttonOf(row('CertScanner'), 'Edit the team of CertScanner').disabled).toBe(false);
  });

  it('says when the roles of the user could not be read and keeps the teams locked until they are', async () => {
    fixture.detectChanges();
    http.expectOne('/api/agile/model').flush(agileModel());
    http.expectOne('/api/agile/applications').flush(teams());
    http
      .expectOne('/api/agile/access')
      .flush(
        { detail: 'The database is not reachable.' },
        { status: 502, statusText: 'Bad Gateway' },
      );
    await fixture.whenStable();
    await settleGrid();

    expect(text(page().querySelector('.access-error .banner-text'))).toBe(
      'Your roles in Agile COE could not be loaded. The database is not reachable.',
    );
    expect(text(page().querySelector('.access-error .detail'))).toBe(
      'Nothing can be changed until they are known.',
    );
    expect(buttonOf(row('CertScanner'), 'Edit the team of CertScanner').disabled).toBe(true);

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    await fixture.whenStable();
    await settleGrid();

    expect(page().querySelector('.access-error')).toBeNull();
    expect(buttonOf(row('CertScanner'), 'Edit the team of CertScanner').disabled).toBe(false);
  });

  it('lets the administrator view the teams as a person and reads only the access again', async () => {
    await load();

    choose(page().querySelector<HTMLSelectElement>('ov-agile-view-as select')!, 'ann.lee@bbh.com');
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(departmentHeadAccess());
    await fixture.whenStable();
    await settleGrid();

    http.expectNone('/api/agile/applications');
    expect(text(page().querySelector('.read-only'))).toContain(
      'You need the permission Configure Agile COE.',
    );
    expect(buttonOf(row('PayHub'), 'Set up the team of PayHub').disabled).toBe(true);
    expect(buttonOf(page(), 'Back to administrator')).toBeDefined();

    buttonOf(page(), 'Back to administrator').click();
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    await fixture.whenStable();

    expect(page().querySelector('.read-only')).toBeNull();
    expect(buttonOf(row('PayHub'), 'Set up the team of PayHub').disabled).toBe(false);
  });

  it('says why the teams could not be read and reads them again on request', async () => {
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    http.expectOne('/api/agile/model').flush(agileModel());
    http
      .expectOne('/api/agile/applications')
      .flush(
        { detail: 'The database is not reachable.' },
        { status: 502, statusText: 'Bad Gateway' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toBe(
      'The teams could not be loaded. The database is not reachable.',
    );
    expect(page().querySelector('.summary')).toBeNull();

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    http.expectOne('/api/agile/applications').flush(teams());
    await fixture.whenStable();
    await settleGrid();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(gridRows(page())).toHaveLength(3);
  });
});
