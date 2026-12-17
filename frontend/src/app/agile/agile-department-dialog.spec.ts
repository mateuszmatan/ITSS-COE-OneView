import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { inject } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { GroupingDialog } from '@common/shared/grouping-dialog';
import { buttonOf, fieldOf, helpOf, inputOf, text, unexplained } from '@common/testing/dom';
import { agileDepartment, agileDepartments } from '../testing/fixtures';
import { AgileApi } from './agile-api';
import { departmentDialog } from './agile-department-dialog';
import { AgileDepartment } from './agile-models';

describe('departmentDialog in the grouping dialog', () => {
  let fixture: ComponentFixture<GroupingDialog<AgileDepartment>>;
  let http: HttpTestingController;
  const close = vi.fn();
  const reloaded = vi.fn();
  const custody = () => agileDepartments()[1];

  async function open(
    department: AgileDepartment,
    pillars = ['IT Shared Services', 'Corporate Technology'],
  ) {
    TestBed.configureTestingModule({
      imports: [GroupingDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useFactory: () => departmentDialog(inject(AgileApi), { department, pillars, reloaded }),
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent<GroupingDialog<AgileDepartment>>(GroupingDialog);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
    reloaded.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const field = () => inputOf(page(), 'Pillar');
  const suggestions = () => [...page().querySelectorAll<HTMLButtonElement>('.suggestion')];
  const alert = () => text(page().querySelector('[role=alert]'));

  async function type(value: string) {
    field().value = value;
    field().dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('offers the pillars of BBH and saves the one chosen', async () => {
    await open(custody());

    expect(text(page().querySelector('h2'))).toBe('Pillar of Custody');
    expect(text(page().querySelector('.intro'))).toBe(
      'Custody has no products in the catalog yet. Every product added to it shows this pillar in Agile COE.',
    );
    expect(field().value).toBe('');
    expect(unexplained(page())).toEqual([]);
    expect(helpOf(fieldOf(page(), 'Pillar')!)).toContain(
      'write it the same way for every department that belongs to it',
    );
    expect(text(page().querySelector('ov-hint'))).toBe(
      'Leave it empty when the department belongs to no pillar',
    );
    expect(suggestions().map(text)).toEqual(['IT Shared Services', 'Corporate Technology']);
    expect(
      [...page().querySelectorAll<HTMLOptionElement>('datalist option')].map(
        (option) => option.value,
      ),
    ).toEqual(['IT Shared Services', 'Corporate Technology']);
    expect(field().getAttribute('list')).toBe(page().querySelector('datalist')?.id);
    expect(page().querySelector('.suggestions')?.getAttribute('aria-label')).toBe('Pillars of BBH');

    buttonOf(page(), 'IT Shared Services').click();
    await fixture.whenStable();
    expect(field().value).toBe('IT Shared Services');
    expect(suggestions().map((button) => button.getAttribute('aria-pressed'))).toEqual([
      'true',
      'false',
    ]);
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/agile/departments/4' });
    expect(request.request.body).toEqual({ pillar: 'IT Shared Services', version: null });
    const saved = { ...custody(), pillar: 'IT Shared Services', version: 0 };
    request.flush(saved);

    expect(close).toHaveBeenCalledWith(saved);
  });

  it('saves a pillar of its own trimmed, with the version it was read at', async () => {
    await open(agileDepartment(), []);

    expect(text(page().querySelector('.intro'))).toBe(
      'Corporate Technology has 1 product in the catalog. It shows this pillar in Agile COE.',
    );
    expect(field().value).toBe('Corporate Technology');
    expect(page().querySelector('.suggestions')).toBeNull();
    expect(page().querySelector('datalist')).toBeNull();
    expect(field().hasAttribute('list')).toBe(false);

    await type('  Markets ');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/agile/departments/3' });
    expect(request.request.body).toEqual({ pillar: 'Markets', version: 1 });
    request.flush(agileDepartment({ pillar: 'Markets', version: 2 }));

    expect(close).toHaveBeenCalledWith(agileDepartment({ pillar: 'Markets', version: 2 }));
  });

  it('takes a department out of its pillar when the field is emptied', async () => {
    await open(agileDepartment());

    await type('   ');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/agile/departments/3' });
    expect(request.request.body).toEqual({ pillar: null, version: 1 });
    request.flush(agileDepartment({ pillar: null, version: 2 }));

    expect(close).toHaveBeenCalled();
  });

  it('does not send a name that is too long, and shows what the portal refuses at the field', async () => {
    await open(agileDepartment());

    await type('x'.repeat(201));
    await submit();
    http.expectNone('/api/agile/departments/3');
    expect(text(fieldOf(page(), 'Pillar')?.querySelector('.invalid-feedback'))).toBe(
      'At most 200 characters',
    );

    await type('Markets');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/departments/3' })
      .flush(
        { errors: [{ field: 'pillar', message: 'must be at most 200 characters' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(text(fieldOf(page(), 'Pillar')?.querySelector('.invalid-feedback'))).toBe(
      'must be at most 200 characters',
    );
    expect(alert()).toBe('The portal did not accept some values. They are marked in the form.');
    expect(close).not.toHaveBeenCalled();
  });

  it('shows what someone else saved in the meantime and saves again with their version', async () => {
    await open(agileDepartment());

    await type('Markets');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/departments/3' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    const theirs = [
      agileDepartment({ pillar: 'Other', version: 2 }),
      ...agileDepartments().slice(1),
    ];
    http.expectOne({ method: 'GET', url: '/api/agile/departments' }).flush(theirs);
    await fixture.whenStable();

    expect(alert()).toBe(
      'Not saved: someone else changed the pillar of Corporate Technology after you opened it. The form now shows their value: make your change again, then save.',
    );
    expect(field().value).toBe('Other');
    expect(reloaded).toHaveBeenCalledWith(theirs);
    expect(close).not.toHaveBeenCalled();

    await type('Markets');
    await submit();
    const again = http.expectOne({ method: 'PUT', url: '/api/agile/departments/3' });
    expect(again.request.body).toEqual({ pillar: 'Markets', version: 2 });
    again.flush(agileDepartment({ pillar: 'Markets', version: 3 }));

    expect(close).toHaveBeenCalled();
  });

  it('says when the department is gone or their value could not be loaded', async () => {
    await open(agileDepartment());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/departments/3' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    http
      .expectOne({ method: 'GET', url: '/api/agile/departments' })
      .flush(agileDepartments().slice(1));
    await fixture.whenStable();

    expect(alert()).toBe(
      'Not saved: someone else changed the pillar of Corporate Technology after you opened it. Corporate Technology is no longer a department of the catalog, so there is nothing to save.',
    );
    expect(reloaded).toHaveBeenCalledWith(agileDepartments().slice(1));

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/departments/3' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    http
      .expectOne({ method: 'GET', url: '/api/agile/departments' })
      .flush({ detail: 'down' }, { status: 503, statusText: 'Service Unavailable' });
    await fixture.whenStable();

    expect(alert()).toBe(
      'Not saved: someone else changed the pillar of Corporate Technology after you opened it. Their value could not be loaded: down',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('says why the pillar could not be saved', async () => {
    await open(agileDepartment());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/departments/3' })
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
