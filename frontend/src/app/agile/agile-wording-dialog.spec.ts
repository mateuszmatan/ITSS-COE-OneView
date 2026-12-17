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
import { agileDepartments, agileModel, agileQuestion, questionVariant } from '../testing/fixtures';
import { QuestionVariant } from './agile-models';
import { AgileWordingDialog, AgileWordingDialogData, NO_OWN_TEXT } from './agile-wording-dialog';

describe('AgileWordingDialog', () => {
  let fixture: ComponentFixture<AgileWordingDialog>;
  let http: HttpTestingController;
  const close = vi.fn();

  async function open(variants: QuestionVariant[] = [questionVariant()]) {
    TestBed.configureTestingModule({
      imports: [AgileWordingDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useValue: {
            question: agileQuestion(),
            levels: agileModel().levels,
          } satisfies AgileWordingDialogData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileWordingDialog);
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/agile/departments' }).flush(agileDepartments());
    http.expectOne({ method: 'GET', url: '/api/agile/questions/101/variants' }).flush(variants);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const alert = () => text(page().querySelector('.banner[role=alert]'));
  const department = () => selectOf(page(), 'Department');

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

  it('opens the department that has its own wording, with the common texts as placeholders', async () => {
    await open();

    expect(text(page().querySelector('h2'))).toBe('Department wording of Q10');
    expect(text(page().querySelector('.intro'))).toContain(
      'It stays the same question Q10, so the answers of every department are counted together and stay comparable.',
    );
    expect(unexplained(page())).toEqual([]);
    expect(optionsOf(department())).toEqual([
      'Choose a department',
      'Corporate Technology · own wording',
      'Custody',
      'Fund Services',
    ]);
    expect(department().value).toBe('3');
    expect(text(fieldOf(page(), 'Department')!.querySelector('ov-hint'))).toBe(
      '1 department has a wording of its own',
    );
    expect(inputOf(page(), 'Title').value).toBe('How often does the team release to production?');
    expect(inputOf(page(), 'Help').value).toBe('');
    expect(inputOf(page(), 'Help').placeholder).toBe('Think of the last three months.');
    expect(inputOf(page(), 'Level 0 · Non-existent').placeholder).toBe('No regular delivery');
    expect(inputOf(page(), 'Level 4 · Seasoned').value).toBe(
      'A release every sprint or more often',
    );
    expect(buttonOf(page(), 'Remove the wording')).toBeTruthy();
  });

  it('saves the texts of the department, empty ones as the common text, with the version', async () => {
    await open();

    await type('Level 2 · Defined', ' Releases every quarter ');
    await type('Title', '');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/agile/questions/101/variants/3' });
    expect(request.request.body).toEqual({
      title: null,
      help: null,
      levels: [null, null, 'Releases every quarter', null, 'A release every sprint or more often'],
      version: 1,
    });
    request.flush(questionVariant({ version: 2 }));

    expect(close).toHaveBeenCalledWith({ department: 'Corporate Technology', removed: false });
  });

  it('gives a department without a wording one of its own', async () => {
    await open([]);

    expect(department().value).toBe('');
    expect(page().querySelector('ov-fields')).toBeNull();
    expect(buttonOf(page(), 'Remove the wording')).toBeUndefined();
    expect(page().querySelector<HTMLButtonElement>('button[type=submit]')!.disabled).toBe(true);

    choose(department(), 'Custody');
    await fixture.whenStable();
    await submit();
    expect(alert()).toBe(NO_OWN_TEXT);

    await type('Help', 'Count the releases to production.');
    await submit();
    const request = http.expectOne({ method: 'PUT', url: '/api/agile/questions/101/variants/4' });
    expect(request.request.body).toEqual({
      title: null,
      help: 'Count the releases to production.',
      levels: [null, null, null, null, null],
      version: null,
    });
    request.flush(questionVariant({ departmentId: 4, departmentName: 'Custody' }));

    expect(close).toHaveBeenCalledWith({ department: 'Custody', removed: false });
  });

  it('removes the wording of a department', async () => {
    await open();

    buttonOf(page(), 'Remove the wording').click();
    http
      .expectOne({ method: 'DELETE', url: '/api/agile/questions/101/variants/3' })
      .flush(null, { status: 204, statusText: 'No Content' });

    expect(close).toHaveBeenCalledWith({ department: 'Corporate Technology', removed: true });
  });

  it('shows the wording of someone else when the version is stale', async () => {
    await open();

    await type('Help', 'Mine');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/questions/101/variants/3' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    http
      .expectOne('/api/agile/questions/101/variants')
      .flush([questionVariant({ help: 'Theirs', version: 5 })]);
    await fixture.whenStable();

    expect(alert()).toBe(
      'Not saved: someone else changed the wording of Q10 for Corporate Technology after you opened it. The form now shows their wording: make your change again, then save.',
    );
    expect(inputOf(page(), 'Help').value).toBe('Theirs');

    await submit();
    expect(
      http.expectOne({ method: 'PUT', url: '/api/agile/questions/101/variants/3' }).request.body
        .version,
    ).toBe(5);
  });

  it('says when the wordings could not be read and reads them again', async () => {
    TestBed.configureTestingModule({
      imports: [AgileWordingDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useValue: { question: agileQuestion(), levels: [] } satisfies AgileWordingDialogData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileWordingDialog);
    fixture.detectChanges();
    const variants = http.expectOne('/api/agile/questions/101/variants');
    http.expectOne('/api/agile/departments').flush(
      { detail: 'You need the permission Configure Agile COE.' },
      {
        status: 403,
        statusText: 'Forbidden',
      },
    );
    expect(variants.cancelled).toBe(true);
    await fixture.whenStable();

    expect(text(page().querySelector('.load-error .banner-text'))).toBe(
      'The wordings could not be loaded. You need the permission Configure Agile COE.',
    );

    buttonOf(page(), 'Try again').click();
    http.expectOne('/api/agile/departments').flush(agileDepartments());
    http.expectOne('/api/agile/questions/101/variants').flush([]);
    await fixture.whenStable();

    expect(page().querySelector('.load-error')).toBeNull();
    expect(optionsOf(department())).toHaveLength(4);
  });

  it('marks a level text the portal refused', async () => {
    await open();

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/agile/questions/101/variants/3' })
      .flush(
        { errors: [{ field: 'levels[4]', message: 'at most 1000 characters' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(text(fieldOf(page(), 'Level 4 · Seasoned')!.querySelector('ov-error'))).toBe(
      'at most 1000 characters',
    );
    expect(close).not.toHaveBeenCalled();
  });
});
