import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, fieldOf, helpOf, inputOf, text, unexplained } from '@common/testing/dom';
import { assessmentView } from '../testing/fixtures';
import {
  AgileRequestDialog,
  AgileRequestDialogData,
  REQUEST_NOTE_MAX,
} from './agile-request-dialog';

describe('AgileRequestDialog', () => {
  let fixture: ComponentFixture<AgileRequestDialog>;
  let http: HttpTestingController;
  const close = vi.fn();
  const requested = assessmentView({
    id: 41,
    productId: 6,
    stage: 'REQUESTED',
    status: 'REQUESTED',
  });

  async function open(data: AgileRequestDialogData) {
    TestBed.configureTestingModule({
      imports: [AgileRequestDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: DIALOG_DATA, useValue: data },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileRequestDialog);
    await fixture.whenStable();
  }

  const ledger = (): AgileRequestDialogData => ({
    productId: 6,
    productName: 'Ledger',
    departmentName: 'Corporate Technology',
  });

  afterEach(() => {
    http.verify();
    close.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const note = () => inputOf(page(), 'Note') as unknown as HTMLTextAreaElement;

  async function type(value: string) {
    note().value = value;
    note().dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('says which product the assessment is asked for and what happens next', async () => {
    await open(ledger());

    expect(text(page().querySelector('h2'))).toBe('Request assessment');
    expect(text(page().querySelector('.intro'))).toBe(
      'You ask for an agile maturity assessment of Ledger (Corporate Technology). The request is recorded with your name and the time. A system owner of the product then starts the assessment and invites the team to the questionnaire.',
    );
    expect(note().value).toBe('');
    expect(unexplained(page())).toEqual([]);
    expect(helpOf(fieldOf(page(), 'Note')!)).toContain('An optional message for the system owner');
    expect(text(page().querySelector('ov-hint'))).toBe('Optional, at most 2000 characters');
    expect(text(page().querySelector('button[type=submit]'))).toBe('Request assessment');
    expect(buttonOf(page(), 'Cancel')).toBeDefined();
  });

  it('requests the assessment without a note', async () => {
    await open(ledger());

    await submit();

    const request = http.expectOne({ method: 'POST', url: '/api/agile/products/6/assessments' });
    expect(request.request.body).toEqual({ note: null });
    request.flush(requested, { status: 201, statusText: 'Created' });

    expect(close).toHaveBeenCalledWith(requested);
  });

  it('sends the note trimmed, and nothing for a note of blanks', async () => {
    await open({ productId: 6, productName: 'Ledger' });

    expect(text(page().querySelector('.intro'))).toContain('assessment of Ledger. The request');

    await type('  Before the next planning. ');
    await submit();
    const noted = http.expectOne({ method: 'POST', url: '/api/agile/products/6/assessments' });
    expect(noted.request.body).toEqual({ note: 'Before the next planning.' });
    noted.flush(requested);
    expect(close).toHaveBeenCalledTimes(1);

    await type('   ');
    await submit();
    const blank = http.expectOne({ method: 'POST', url: '/api/agile/products/6/assessments' });
    expect(blank.request.body).toEqual({ note: null });
    blank.flush(requested);
  });

  it('does not send a note that is too long', async () => {
    await open(ledger());

    await type('x'.repeat(REQUEST_NOTE_MAX + 1));
    await submit();

    http.expectNone('/api/agile/products/6/assessments');
    expect(text(fieldOf(page(), 'Note')?.querySelector('.invalid-feedback'))).toBe(
      'At most 2000 characters',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('stays open and says why when an assessment is already open', async () => {
    await open(ledger());

    await submit();
    http
      .expectOne({ method: 'POST', url: '/api/agile/products/6/assessments' })
      .flush(
        { detail: 'An assessment of Ledger is already open.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toBe(
      'An assessment of Ledger is already open.',
    );
    expect(close).not.toHaveBeenCalled();
    expect(page().querySelector<HTMLButtonElement>('button[type=submit]')!.disabled).toBe(false);
  });

  it('says which permission is missing when the portal refuses the request', async () => {
    await open(ledger());

    await submit();
    http.expectOne({ method: 'POST', url: '/api/agile/products/6/assessments' }).flush(
      {
        title: 'Forbidden',
        status: 403,
        detail: 'You need the permission Request assessment for Ledger.',
      },
      { status: 403, statusText: 'Forbidden' },
    );
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toBe(
      'You need the permission Request assessment for Ledger.',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('shows what the portal refuses about the note at the field', async () => {
    await open(ledger());

    await type('Soon, please.');
    await submit();
    http
      .expectOne({ method: 'POST', url: '/api/agile/products/6/assessments' })
      .flush(
        { errors: [{ field: 'note', message: 'must be at most 2000 characters' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(text(fieldOf(page(), 'Note')?.querySelector('.invalid-feedback'))).toBe(
      'must be at most 2000 characters',
    );
    expect(text(page().querySelector('[role=alert]'))).toBe(
      'The portal did not accept some values. They are marked in the form.',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('does not request twice while the first request is on its way', async () => {
    await open(ledger());

    await submit();
    expect(page().querySelector<HTMLButtonElement>('button[type=submit]')!.disabled).toBe(true);
    page().querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    http.expectOne({ method: 'POST', url: '/api/agile/products/6/assessments' }).flush(requested);
    expect(close).toHaveBeenCalledTimes(1);
  });
});
