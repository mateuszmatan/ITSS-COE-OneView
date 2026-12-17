import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import {
  checkboxOf,
  choose,
  fieldOf,
  helpOf,
  inputOf,
  optionsOf,
  selectOf,
  text,
  unexplained,
} from '@common/testing/dom';
import { agileApplication, agileModel, notInAgile } from '../testing/fixtures';
import { AGILE_APOLLO_ID_HELP, AGILE_APOLLO_ID_HINT } from './agile-admin-texts';
import { AgileApplication, AgileModel } from './agile-models';
import { AgileTeamDialog, AgileTeamDialogData } from './agile-team-dialog';

describe('AgileTeamDialog', () => {
  let fixture: ComponentFixture<AgileTeamDialog>;
  let http: HttpTestingController;
  const close = vi.fn();
  const reloaded = vi.fn();

  async function open(
    application: AgileApplication,
    frameworks: AgileModel['frameworks'] = agileModel().frameworks,
  ) {
    TestBed.configureTestingModule({
      imports: [AgileTeamDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useValue: { application, frameworks, reloaded } satisfies AgileTeamDialogData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileTeamDialog);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
    reloaded.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const alert = () => text(page().querySelector('[role=alert]'));
  const invalid = (label: string) =>
    text(fieldOf(page(), label)?.querySelector('.invalid-feedback'));

  async function type(label: string, value: string) {
    const input = inputOf(page(), label);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('sets up the team of a product that never took part', async () => {
    await open(notInAgile());

    expect(text(page().querySelector('h2'))).toBe('Set up the team of PayHub');
    expect(text(page().querySelector('.intro'))).toBe(
      'The team that builds PayHub (PAY) of Fund Services. Fields left empty are not set.',
    );
    expect(unexplained(page())).toEqual([]);
    expect(checkboxOf(page(), 'Takes part in Agile COE').checked).toBe(true);
    expect(inputOf(page(), 'Team').value).toBe('');
    expect(inputOf(page(), 'Apollo ID').value).toBe('');
    expect(optionsOf(selectOf(page(), 'Way of working'))).toEqual([
      'Not set',
      'Scrum',
      'Kanban',
      'SAFe',
      'Other',
    ]);
    expect(text(page().querySelector('button[type=submit]'))).toBe('Set up');

    await type('Team', '  Pay Crew ');
    choose(selectOf(page(), 'Way of working'), 'Kanban');
    await type('Agile coach', 'Joe Coach');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/agile/applications/2' });
    expect(request.request.body).toEqual({
      enabled: true,
      teamName: 'Pay Crew',
      framework: 'KANBAN',
      coach: 'Joe Coach',
      coachEmail: null,
      version: null,
    });
    const saved = notInAgile({
      enabled: true,
      setUp: true,
      teamName: 'Pay Crew',
      framework: 'KANBAN',
      coach: 'Joe Coach',
      version: 0,
    });
    request.flush(saved);

    expect(close).toHaveBeenCalledWith(saved);
    http.expectNone('/api/products/2/apollo-id');
  });

  it('shows the team as it is and saves what was changed with the version it was read at', async () => {
    await open(agileApplication());

    expect(text(page().querySelector('h2'))).toBe('The team of CertScanner');
    expect(text(page().querySelector('button[type=submit]'))).toBe('Save');
    expect(checkboxOf(page(), 'Takes part in Agile COE').checked).toBe(true);
    expect(inputOf(page(), 'Team').value).toBe('Cert Squad');
    expect(inputOf(page(), 'Apollo ID').value).toBe('APM0012345');
    expect(selectOf(page(), 'Way of working').selectedOptions[0].textContent?.trim()).toBe('Scrum');
    expect(inputOf(page(), 'Agile coach').value).toBe('Joe Coach');
    expect(inputOf(page(), 'Coach e-mail').value).toBe('joe.coach@bbh.com');

    checkboxOf(page(), 'Takes part in Agile COE').click();
    await type('Team', '');
    choose(selectOf(page(), 'Way of working'), 'Not set');
    await type('Coach e-mail', ' ');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/agile/applications/1' });
    expect(request.request.body).toEqual({
      enabled: false,
      teamName: null,
      framework: null,
      coach: 'Joe Coach',
      coachEmail: null,
      version: 1,
    });
    const saved = agileApplication({
      enabled: false,
      teamName: null,
      framework: null,
      coachEmail: null,
      version: 2,
    });
    request.flush(saved);

    expect(close).toHaveBeenCalledWith(saved);
    http.expectNone('/api/products/1/apollo-id');
  });

  it('keeps a product out of Agile COE that was set up not to take part, and names a product without a department', async () => {
    await open(
      notInAgile({ setUp: true, departmentId: null, departmentName: null, version: 3 }),
      [],
    );

    expect(text(page().querySelector('h2'))).toBe('The team of PayHub');
    expect(text(page().querySelector('.intro'))).toBe(
      'The team that builds PayHub (PAY) of no department. Fields left empty are not set.',
    );
    expect(checkboxOf(page(), 'Takes part in Agile COE').checked).toBe(false);
    expect(optionsOf(selectOf(page(), 'Way of working'))).toEqual([
      'Not set',
      'Scrum',
      'Kanban',
      'SAFe',
      'Other',
    ]);
  });

  it('explains that the Apollo ID is the identifier shared with DevSecOps and QM Metrics', async () => {
    await open(agileApplication());

    const field = fieldOf(page(), 'Apollo ID')!;
    expect(text(field.querySelector('ov-hint'))).toBe(AGILE_APOLLO_ID_HINT);
    expect(AGILE_APOLLO_ID_HINT).toBe(
      'The identifier shared with DevSecOps and QM Metrics; a change here shows there too',
    );
    expect(helpOf(field)).toBe(AGILE_APOLLO_ID_HELP);
    expect(AGILE_APOLLO_ID_HELP).toContain('it is stored once, with the product');
    expect(text(fieldOf(page(), 'Coach e-mail')?.querySelector('ov-hint'))).toBe(
      'Leave it empty to use the address of the agile coaches from the settings',
    );
  });

  it('maps the Apollo ID through the catalog first, then saves the rest', async () => {
    await open(agileApplication());

    await type('Apollo ID', ' APM0099999 ');
    await submit();

    const mapping = http.expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' });
    expect(mapping.request.body).toEqual({ apolloId: 'APM0099999' });
    http.expectNone('/api/agile/applications/1');
    mapping.flush({ productId: 1, apolloId: 'APM0099999' });

    expect(reloaded).toHaveBeenCalledWith(agileApplication({ apolloId: 'APM0099999' }));
    const request = http.expectOne({ method: 'PUT', url: '/api/agile/applications/1' });
    expect(request.request.body).toEqual({
      enabled: true,
      teamName: 'Cert Squad',
      framework: 'SCRUM',
      coach: 'Joe Coach',
      coachEmail: 'joe.coach@bbh.com',
      version: 1,
    });
    const saved = agileApplication({ apolloId: 'APM0099999', version: 2 });
    request.flush(saved);

    expect(close).toHaveBeenCalledWith(saved);
  });

  it('takes the Apollo ID away when the field is emptied', async () => {
    await open(agileApplication());

    await type('Apollo ID', '  ');
    await submit();

    const mapping = http.expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' });
    expect(mapping.request.body).toEqual({ apolloId: null });
    mapping.flush({ productId: 1, apolloId: null });
    http
      .expectOne({ method: 'PUT', url: '/api/agile/applications/1' })
      .flush(agileApplication({ apolloId: null, version: 2 }));

    expect(close).toHaveBeenCalledWith(agileApplication({ apolloId: null, version: 2 }));
  });

  it('does not send values the portal cannot take', async () => {
    await open(agileApplication());

    await type('Team', 'x'.repeat(201));
    await type('Apollo ID', 'APM/1');
    await type('Agile coach', 'x'.repeat(201));
    await type('Coach e-mail', 'joe.coach');
    await submit();

    http.expectNone('/api/products/1/apollo-id');
    http.expectNone('/api/agile/applications/1');
    expect(invalid('Team')).toBe('At most 200 characters');
    expect(invalid('Apollo ID')).toBe(
      'Letters, digits and . _ : - only, starting with a letter or a digit',
    );
    expect(invalid('Agile coach')).toBe('At most 200 characters');
    expect(invalid('Coach e-mail')).not.toBe('');
    expect(close).not.toHaveBeenCalled();
  });

  it('shows at the field what the catalog says about the Apollo ID, and saves nothing then', async () => {
    await open(agileApplication());

    await type('Apollo ID', 'APM0099999');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' })
      .flush(
        { errors: [{ field: 'apolloId', message: 'must be at most 100 characters' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(invalid('Apollo ID')).toBe('must be at most 100 characters');
    expect(alert()).toBe('The portal did not accept some values. They are marked in the form.');
    http.expectNone('/api/agile/applications/1');

    await type('Apollo ID', 'APM0000002');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' })
      .flush(
        { detail: 'Apollo ID APM0000002 is already used by PayHub' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(invalid('Apollo ID')).toBe('Apollo ID APM0000002 is already used by PayHub');
    expect(alert()).toBe('The portal did not accept some values. They are marked in the form.');
    http.expectNone('/api/agile/applications/1');
    expect(reloaded).not.toHaveBeenCalled();
    expect(close).not.toHaveBeenCalled();
  });

  it('says that nothing was saved when the catalog cannot take the Apollo ID at all', async () => {
    await open(agileApplication());

    await type('Apollo ID', 'APM0099999');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' })
      .flush({ detail: 'Product 1 does not exist' }, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(alert()).toBe(
      'The Apollo ID could not be saved, so nothing was saved. Product 1 does not exist',
    );
    http.expectNone('/api/agile/applications/1');
    expect(close).not.toHaveBeenCalled();
    expect(page().querySelector<HTMLButtonElement>('button[type=submit]')?.disabled).toBe(false);
  });

  it('says that the Apollo ID was saved when the rest was not, and does not send it again', async () => {
    await open(agileApplication());

    await type('Apollo ID', 'APM0099999');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' })
      .flush({ productId: 1, apolloId: 'APM0099999' });
    http
      .expectOne({ method: 'PUT', url: '/api/agile/applications/1' })
      .flush(
        { errors: [{ field: 'coachEmail', message: 'is not an address of BBH' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(alert()).toBe(
      'The Apollo ID was saved; the rest was not. The portal did not accept some values. They are marked in the form.',
    );
    expect(invalid('Coach e-mail')).toBe('is not an address of BBH');
    expect(reloaded).toHaveBeenCalledWith(agileApplication({ apolloId: 'APM0099999' }));
    expect(close).not.toHaveBeenCalled();

    await type('Coach e-mail', 'bea.lane@bbh.com');
    await submit();
    http.expectNone('/api/products/1/apollo-id');
    const again = http.expectOne({ method: 'PUT', url: '/api/agile/applications/1' });
    expect(again.request.body).toMatchObject({ coachEmail: 'bea.lane@bbh.com', version: 1 });
    again.flush(
      agileApplication({ apolloId: 'APM0099999', coachEmail: 'bea.lane@bbh.com', version: 2 }),
    );

    expect(close).toHaveBeenCalled();
  });

  it('shows what someone else saved in the meantime and saves again with their version', async () => {
    await open(agileApplication());

    await type('Team', 'Cert Crew');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/applications/1' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    const theirs = agileApplication({ teamName: 'Scanner Squad', enabled: false, version: 4 });
    http.expectOne({ method: 'GET', url: '/api/agile/applications/1' }).flush(theirs);
    await fixture.whenStable();

    expect(alert()).toBe(
      'Not saved: someone else changed the team of CertScanner after you opened it. The form now shows their changes: make your change again, then save.',
    );
    expect(inputOf(page(), 'Team').value).toBe('Scanner Squad');
    expect(checkboxOf(page(), 'Takes part in Agile COE').checked).toBe(false);
    expect(reloaded).toHaveBeenCalledWith(theirs);
    expect(close).not.toHaveBeenCalled();

    await type('Team', 'Cert Crew');
    await submit();
    const again = http.expectOne({ method: 'PUT', url: '/api/agile/applications/1' });
    expect(again.request.body).toMatchObject({
      enabled: false,
      teamName: 'Cert Crew',
      version: 4,
    });
    again.flush(agileApplication({ teamName: 'Cert Crew', enabled: false, version: 5 }));

    expect(close).toHaveBeenCalled();
  });

  it('says both when the Apollo ID was saved and someone else changed the rest', async () => {
    await open(agileApplication());

    await type('Apollo ID', 'APM0099999');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/products/1/apollo-id' })
      .flush({ productId: 1, apolloId: 'APM0099999' });
    http
      .expectOne({ method: 'PUT', url: '/api/agile/applications/1' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    const theirs = agileApplication({ apolloId: 'APM0099999', coach: 'Bea Lane', version: 3 });
    http.expectOne({ method: 'GET', url: '/api/agile/applications/1' }).flush(theirs);
    await fixture.whenStable();

    expect(alert()).toBe(
      'The Apollo ID was saved; the rest was not. Not saved: someone else changed the team of CertScanner after you opened it. The form now shows their changes: make your change again, then save.',
    );
    expect(inputOf(page(), 'Apollo ID').value).toBe('APM0099999');
    expect(inputOf(page(), 'Agile coach').value).toBe('Bea Lane');
    expect(reloaded).toHaveBeenLastCalledWith(theirs);

    await submit();
    http.expectNone('/api/products/1/apollo-id');
    const again = http.expectOne({ method: 'PUT', url: '/api/agile/applications/1' });
    expect(again.request.body).toMatchObject({ coach: 'Bea Lane', version: 3 });
    again.flush(agileApplication({ apolloId: 'APM0099999', coach: 'Bea Lane', version: 4 }));

    expect(close).toHaveBeenCalled();
  });

  it('says when their changes could not be loaded', async () => {
    await open(agileApplication());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/applications/1' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    http
      .expectOne({ method: 'GET', url: '/api/agile/applications/1' })
      .flush({ detail: 'down' }, { status: 503, statusText: 'Service Unavailable' });
    await fixture.whenStable();

    expect(alert()).toBe(
      'Not saved: someone else changed the team of CertScanner after you opened it. Their changes could not be loaded: down',
    );
    expect(reloaded).not.toHaveBeenCalled();
    expect(close).not.toHaveBeenCalled();
  });

  it('says why the team could not be saved', async () => {
    await open(agileApplication());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/applications/1' })
      .flush(
        { title: 'Forbidden', status: 403, detail: 'You need the permission Configure Agile COE.' },
        { status: 403, statusText: 'Forbidden' },
      );
    await fixture.whenStable();

    expect(alert()).toBe('You need the permission Configure Agile COE.');
    expect(close).not.toHaveBeenCalled();
    expect(page().querySelector<HTMLButtonElement>('button[type=submit]')?.disabled).toBe(false);
  });
});
