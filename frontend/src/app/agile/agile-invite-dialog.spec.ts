import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { fieldOf, inputOf, text, unexplained } from '@common/testing/dom';
import { assessmentView, participant } from '../testing/fixtures';
import { InvitedParticipants } from './agile-models';
import { AgileInviteDialog, nobodyNewText } from './agile-invite-dialog';

describe('AgileInviteDialog', () => {
  let fixture: ComponentFixture<AgileInviteDialog>;
  let http: HttpTestingController;
  const close = vi.fn();

  async function open() {
    TestBed.configureTestingModule({
      imports: [AgileInviteDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useValue: {
            assessment: assessmentView(),
            productName: 'CertScanner',
            message: 'Please fill in the questionnaire.',
          },
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileInviteDialog);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const field = (label: string) => inputOf(page(), label);

  async function type(label: string, value: string) {
    field(label).value = value;
    field(label).dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  const invited = (overrides: Partial<InvitedParticipants> = {}): InvitedParticipants => ({
    added: 2,
    alreadyInvited: [],
    participants: [participant()],
    ...overrides,
  });

  it('asks for the people and starts the message as the invitation text', async () => {
    await open();

    expect(text(page().querySelector('h2'))).toBe('Invite participants');
    expect(text(page().querySelector('.intro'))).toContain('assessment of CertScanner');
    expect(field('Message').value).toBe('Please fill in the questionnaire.');
    expect(unexplained(page())).toEqual([]);
    expect(text(page().querySelector('button[type=submit]'))).toBe('Invite participants');
  });

  it('needs at least one address', async () => {
    await open();

    await submit();

    http.expectNone('/api/agile/assessments/40/participants');
    expect(text(fieldOf(page(), 'People to invite')?.querySelector('.invalid-feedback'))).toBe(
      'Enter at least one e-mail address',
    );
  });

  it('invites the people parsed from the field with the message', async () => {
    await open();

    await type('People to invite', 'new.one@bbh.com, New Two <new.two@bbh.com>');
    expect(text(page().querySelector('.people-count'))).toBe('2 valid e-mail addresses');
    await submit();

    const request = http.expectOne({
      method: 'POST',
      url: '/api/agile/assessments/40/participants',
    });
    expect(request.request.body).toEqual({
      participants: [
        { email: 'new.one@bbh.com', name: null },
        { email: 'new.two@bbh.com', name: 'New Two' },
      ],
      message: 'Please fill in the questionnaire.',
    });
    request.flush(invited());
    expect(close).toHaveBeenCalledWith(invited());
  });

  it('stays open and says so when everybody was invited already', async () => {
    await open();

    await type('People to invite', 'dev.one@bbh.com');
    await submit();
    http
      .expectOne('/api/agile/assessments/40/participants')
      .flush(invited({ added: 0, alreadyInvited: ['dev.one@bbh.com'], participants: [] }));
    await fixture.whenStable();

    expect(close).not.toHaveBeenCalled();
    expect(text(page().querySelector('.banner.danger'))).toBe(
      'Nobody new was invited: dev.one@bbh.com is already invited.',
    );
  });

  it('shows the answer of the portal when inviting is refused', async () => {
    await open();

    await type('People to invite', 'dev.one@bbh.com');
    await submit();
    http
      .expectOne('/api/agile/assessments/40/participants')
      .flush(
        { detail: 'People are invited only while the assessment is in progress.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('.banner.danger'))).toBe(
      'People are invited only while the assessment is in progress.',
    );
  });
});

describe('nobodyNewText', () => {
  it('names who was invited already', () => {
    expect(nobodyNewText([])).toBe('Nobody new was invited.');
    expect(nobodyNewText(['a@bbh.com', 'b@bbh.com'])).toBe(
      'Nobody new was invited: a@bbh.com and b@bbh.com are already invited.',
    );
  });
});
