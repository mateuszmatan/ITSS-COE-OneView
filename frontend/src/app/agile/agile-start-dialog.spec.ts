import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, fieldOf, helpOf, inputOf, text, unexplained } from '@common/testing/dom';
import { agileProductDashboard, assessmentView } from '../testing/fixtures';
import { AgileStartDialog, AgileStartDialogData, startIntro } from './agile-start-dialog';

const TODAY = new Date(2026, 11, 16, 9, 0);

describe('AgileStartDialog', () => {
  let fixture: ComponentFixture<AgileStartDialog>;
  let http: HttpTestingController;
  const close = vi.fn();
  const requested = assessmentView({ id: 41, stage: 'REQUESTED', status: 'REQUESTED' });
  const started = assessmentView({ id: 41, invited: 2, responded: 0 });

  const data = (overrides: Partial<AgileStartDialogData> = {}): AgileStartDialogData => ({
    productId: 1,
    productName: 'CertScanner',
    requested,
    settings: agileProductDashboard().settings,
    ownerEmail: 'sam.owner@bbh.com',
    today: TODAY,
    ...overrides,
  });

  async function open(overrides: Partial<AgileStartDialogData> = {}) {
    TestBed.configureTestingModule({
      imports: [AgileStartDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: DIALOG_DATA, useValue: data(overrides) },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileStartDialog);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const field = (label: string) => inputOf(page(), label);
  const problem = (label: string) =>
    text(fieldOf(page(), label)?.querySelector('.invalid-feedback'));

  async function type(label: string, value: string) {
    field(label).value = value;
    field(label).dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('starts from the deadline of the settings, the e-mail of the user and the invitation text of the settings', async () => {
    await open();

    expect(text(page().querySelector('h2'))).toBe('Start assessment');
    expect(text(page().querySelector('.intro'))).toBe(
      'You start the assessment of CertScanner that ann.lee@bbh.com requested on 2 Nov 2026. Its questionnaire opens for responses, and everybody you invite gets a notification with a personal link. The answers stay anonymous. You can also invite people later.',
    );
    expect(field('Response deadline').value).toBe('2026-12-30');
    expect(field('Response deadline').min).toBe('2026-12-16');
    expect(text(fieldOf(page(), 'Response deadline')?.querySelector('ov-hint'))).toBe(
      '14 days from today unless you choose another day',
    );
    expect(field('Assessment owner e-mail').value).toBe('sam.owner@bbh.com');
    expect(field('Invitation text').value).toBe('Please fill in the questionnaire.');
    expect(field('People to invite').value).toBe('');
    expect(text(page().querySelector('.people-count'))).toBe('0 valid e-mail addresses');
    expect(unexplained(page())).toEqual([]);
    expect(helpOf(fieldOf(page(), 'Assessment owner e-mail')!)).toContain('Empty means you.');
    expect(buttonOf(page(), 'Cancel')).toBeDefined();
  });

  it('names a new assessment when none was requested', () => {
    expect(startIntro(data({ requested: null }))).toContain(
      'You start a new assessment of CertScanner.',
    );
  });

  it('parses the people like the mockup, counts them live and starts the assessment', async () => {
    await open();

    await type('People to invite', 'Dev One <Dev.One@bbh.com>; dev.two@bbh.com\ndev.one@bbh.com');
    expect(text(page().querySelector('.people-count'))).toBe('2 valid e-mail addresses');
    await type('Invitation text', '  Please answer by Friday.  ');
    await submit();

    const request = http.expectOne({
      method: 'POST',
      url: '/api/agile/products/1/assessments/start',
    });
    expect(request.request.body).toEqual({
      dueOn: '2026-12-30',
      ownerEmail: 'sam.owner@bbh.com',
      invitationText: 'Please answer by Friday.',
      participants: [
        { email: 'dev.one@bbh.com', name: 'Dev One' },
        { email: 'dev.two@bbh.com', name: null },
      ],
    });
    request.flush(started);
    expect(close).toHaveBeenCalledWith(started);
  });

  it('starts without people and sends empty fields as nothing', async () => {
    await open({ ownerEmail: null });

    await type('Response deadline', '');
    await type('Invitation text', '   ');
    await submit();

    const request = http.expectOne('/api/agile/products/1/assessments/start');
    expect(request.request.body).toEqual({
      dueOn: null,
      ownerEmail: null,
      invitationText: null,
      participants: [],
    });
    request.flush(started);
  });

  it('sends nothing while an entry is not an e-mail address and names the entry', async () => {
    await open();

    await type('People to invite', 'dev.one@bbh.com\nDev Two');
    expect([...page().querySelectorAll('.people-invalid .entry')].map(text)).toEqual(['Dev Two']);
    await submit();

    http.expectNone('/api/agile/products/1/assessments/start');
    expect(problem('People to invite')).toBe(
      'Correct or remove what is not an e-mail address: Dev Two',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('refuses a deadline in the past and an owner that is not an e-mail address', async () => {
    await open();

    await type('Response deadline', '2026-12-15');
    await type('Assessment owner e-mail', 'sam owner');
    await submit();

    http.expectNone('/api/agile/products/1/assessments/start');
    expect(problem('Response deadline')).toBe('Choose today or a later day');
    expect(problem('Assessment owner e-mail')).toBe('Enter an e-mail address');
  });

  it('marks the fields the portal refused, also one person of the list', async () => {
    await open();

    await type('People to invite', 'dev.one@bbh.com');
    await submit();
    http.expectOne('/api/agile/products/1/assessments/start').flush(
      {
        detail: 'Validation failed',
        errors: [
          { field: 'dueOn', message: 'must be today or later' },
          { field: 'participants[0].email', message: 'must be a well-formed email address' },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();

    expect(problem('Response deadline')).toBe('must be today or later');
    expect(problem('People to invite')).toBe('must be a well-formed email address');
    expect(text(page().querySelector('.banner.danger'))).toBe(
      'The portal did not accept some values. They are marked in the form.',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('shows why the portal refused to start', async () => {
    await open();

    await submit();
    http
      .expectOne('/api/agile/products/1/assessments/start')
      .flush(
        { detail: 'You need the permission Start assessment for CertScanner.' },
        { status: 403, statusText: 'Forbidden' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('.banner.danger'))).toBe(
      'You need the permission Start assessment for CertScanner.',
    );
    expect(page().querySelector<HTMLButtonElement>('button[type=submit]')!.disabled).toBe(false);
  });
});
