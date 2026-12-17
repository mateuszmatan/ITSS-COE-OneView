import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { checkboxOf, fieldOf, inputOf, text, unexplained } from '@common/testing/dom';
import { agileCategory, agileModel } from '../testing/fixtures';
import { AgileCategoryDialog, AgileCategoryDialogData } from './agile-category-dialog';
import { AgileCategory } from './agile-models';

describe('AgileCategoryDialog', () => {
  let fixture: ComponentFixture<AgileCategoryDialog>;
  let http: HttpTestingController;
  const close = vi.fn();
  const reloaded = vi.fn();

  async function open(category: AgileCategory | null, position = 7) {
    TestBed.configureTestingModule({
      imports: [AgileCategoryDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useValue: { category, position, reloaded } satisfies AgileCategoryDialogData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileCategoryDialog);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
    reloaded.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const alert = () => text(page().querySelector('.banner[role=alert]'));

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

  it('adds a category at the next position, active by default', async () => {
    await open(null);

    expect(text(page().querySelector('h2'))).toBe('Add a category');
    expect(unexplained(page())).toEqual([]);
    expect(inputOf(page(), 'Position').value).toBe('7');
    expect(checkboxOf(page(), 'Active: asked in the questionnaire').checked).toBe(true);
    expect(text(page().querySelector('button[type=submit]'))).toBe('Add category');

    await type('Code', ' CX ');
    await type('Name', 'Customer Focus');
    await type('Description', '  ');
    await submit();

    const request = http.expectOne({ method: 'POST', url: '/api/agile/categories' });
    expect(request.request.body).toEqual({
      code: 'CX',
      name: 'Customer Focus',
      description: null,
      position: 7,
      active: true,
      version: null,
    });
    const saved = agileCategory({ id: 9, code: 'CX', name: 'Customer Focus', questions: [] });
    request.flush(saved, { status: 201, statusText: 'Created' });

    expect(close).toHaveBeenCalledWith(saved);
  });

  it('checks the code, the name and the position before anything is sent', async () => {
    await open(null);

    await type('Code', 'V D');
    await type('Position', '0');
    await submit();

    expect(text(fieldOf(page(), 'Code')!.querySelector('ov-error'))).toBe(
      'Letters, digits and . _ - only, starting with a letter or a digit',
    );
    expect(text(fieldOf(page(), 'Name')!.querySelector('ov-error'))).toBe('Required');
    expect(text(fieldOf(page(), 'Position')!.querySelector('ov-error'))).toBe('At least 1');
    http.expectNone('/api/agile/categories');
    expect(close).not.toHaveBeenCalled();
  });

  it('changes a category with the version it was read at', async () => {
    await open(agileCategory());

    expect(text(page().querySelector('h2'))).toBe('Category VD Value Delivery');
    expect(inputOf(page(), 'Code').value).toBe('VD');
    expect(inputOf(page(), 'Description').value).toBe('How the team delivers value to its users.');

    checkboxOf(page(), 'Active: asked in the questionnaire').click();
    await type('Position', '3');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/agile/categories/1' });
    expect(request.request.body).toEqual({
      code: 'VD',
      name: 'Value Delivery',
      description: 'How the team delivers value to its users.',
      position: 3,
      active: false,
      version: 1,
    });
    request.flush(agileCategory({ position: 3, active: false, version: 2 }));

    expect(close).toHaveBeenCalledWith(agileCategory({ position: 3, active: false, version: 2 }));
  });

  it('marks the fields the portal refused', async () => {
    await open(agileCategory());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/categories/1' })
      .flush(
        { errors: [{ field: 'name', message: 'enter the name' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(alert()).toBe('The portal did not accept some values. They are marked in the form.');
    expect(text(fieldOf(page(), 'Name')!.querySelector('ov-error'))).toBe('enter the name');
    expect(close).not.toHaveBeenCalled();
  });

  it('says that a code is taken, and shows the changes of someone else when the version is stale', async () => {
    await open(agileCategory());

    await type('Code', 'AR');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/categories/1' })
      .flush(
        { detail: 'Category code AR is already used by Adaptability.' },
        { status: 409, statusText: 'Conflict' },
      );
    http.expectOne('/api/agile/model').flush(agileModel());
    await fixture.whenStable();

    expect(alert()).toBe('Not saved: Category code AR is already used by Adaptability.');
    expect(reloaded).toHaveBeenCalledWith(agileModel());

    await type('Code', 'VD2');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/categories/1' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    const theirs = agileModel();
    theirs.categories[0] = { ...theirs.categories[0], name: 'Value', version: 4 };
    http.expectOne('/api/agile/model').flush(theirs);
    await fixture.whenStable();

    expect(alert()).toBe(
      'Not saved: someone else changed the category VD after you opened it. The form now shows their changes: make your change again, then save.',
    );
    expect(inputOf(page(), 'Name').value).toBe('Value');
    expect(inputOf(page(), 'Code').value).toBe('VD');

    await submit();
    expect(
      http.expectOne({ method: 'PUT', url: '/api/agile/categories/1' }).request.body.version,
    ).toBe(4);
  });

  it('says when the category was deleted meanwhile', async () => {
    await open(agileCategory({ id: 99 }));

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/categories/99' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    http.expectOne('/api/agile/model').flush(agileModel());
    await fixture.whenStable();

    expect(alert()).toContain('The category was deleted, so there is nothing to save.');
  });

  it('says what a new category was refused for', async () => {
    await open(null);
    await type('Code', 'VD');
    await type('Name', 'Value');
    await submit();
    http
      .expectOne({ method: 'POST', url: '/api/agile/categories' })
      .flush(
        { detail: 'Category code VD is already used by Value Delivery.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(alert()).toBe('Not added: Category code VD is already used by Value Delivery.');
  });
});
