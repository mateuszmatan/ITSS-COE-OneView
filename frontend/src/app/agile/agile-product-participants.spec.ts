import { Clipboard } from '@angular/cdk/clipboard';
import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import type { Mock } from 'vitest';
import { buttonOf, text, toast } from '@common/testing/dom';
import {
  agileModel,
  agileProductDashboard,
  assessmentView,
  completedAssessment,
  participant,
} from '../testing/fixtures';
import { AgileConfirmDialog } from './agile-confirm-dialog';
import { AgileInviteDialog } from './agile-invite-dialog';
import { AgilePermission, AgileProductDashboard, Participant } from './agile-models';
import { AgileProductParticipants, participationCards } from './agile-product-participants';

const LIST = '/api/agile/assessments/40/participants';
const MANAGER: AgilePermission[] = [
  'VIEW_PRODUCT',
  'VIEW_RESULTS',
  'MANAGE_PARTICIPANTS',
  'SEND_REMINDERS',
];
const NOW = new Date('2026-11-12T12:00:00Z');

const people = (): Participant[] => [
  participant({ link: '/agile/questionnaire/tok-one' }),
  participant({
    id: 502,
    email: 'dev.two@bbh.com',
    name: null,
    completedOn: '2026-11-06',
    reminders: 1,
    remindedAt: '2026-11-05T09:00:00Z',
  }),
  participant({
    id: 503,
    email: 'dev.three@bbh.com',
    name: 'Dev Three',
    invitedAt: '2026-11-10T09:00:00Z',
    link: 'https://portal.bbh.com/agile/questionnaire/tok-three',
  }),
];

describe('AgileProductParticipants', () => {
  let fixture: ComponentFixture<AgileProductParticipants>;
  let http: HttpTestingController;
  let changed: Mock<() => void>;

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(NOW);
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileProductParticipants);
    changed = vi.fn<() => void>();
    fixture.componentInstance.changed.subscribe(changed);
  });

  afterEach(() => {
    http.verify();
    vi.useRealTimers();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const rows = () => [...page().querySelectorAll<HTMLElement>('tbody tr.participant')];
  const words = (node: Node): string =>
    node.nodeType === Node.TEXT_NODE
      ? (node.textContent ?? '')
      : node.nodeType === Node.ELEMENT_NODE
        ? [...node.childNodes].map(words).join(' ')
        : '';
  const cells = (row: HTMLElement) =>
    [...row.querySelectorAll('td')].map((cell) => words(cell).replace(/\s+/g, ' ').trim());
  const dialogClosing = (...results: unknown[]) => {
    const open = vi.spyOn(TestBed.inject(Dialog), 'open');
    results.forEach((result) =>
      open.mockReturnValueOnce({ closed: of(result) } as unknown as DialogRef<unknown>),
    );
    return open;
  };

  function show(
    dashboard: AgileProductDashboard = agileProductDashboard({ permissions: MANAGER }),
    inputs: Record<string, unknown> = {},
  ) {
    fixture.componentRef.setInput('dashboard', dashboard);
    for (const [name, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(name, value);
    }
    fixture.detectChanges();
  }

  async function arrive() {
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  }

  async function load(
    dashboard?: AgileProductDashboard,
    list: Participant[] = people(),
    inputs: Record<string, unknown> = {},
  ) {
    show(dashboard, inputs);
    await arrive();
    http.expectOne(LIST).flush(list);
    await fixture.whenStable();
  }

  it('says that answers are anonymous and sums up the participation', async () => {
    await load();

    expect(text(page().querySelector('h2'))).toBe('Participants & responses');
    expect(text(page().querySelector('.anonymity'))).toBe(
      'Responses are anonymous: OneView only tracks whether someone completed the questionnaire, never which answers they gave.',
    );
    expect(text(page().querySelector('.card-header .muted'))).toBe(
      '5 of 10 invited people completed the questionnaire',
    );
    expect([...page().querySelectorAll('ov-kpi-cards .stat')].map(text)).toEqual([
      '10 Invited',
      '5 Completed',
      '5 Pending',
      '50% Participation rate 70% required',
    ]);
    const bar = page().querySelector('ov-progress-bar [role=progressbar]');
    expect(bar?.getAttribute('aria-valuetext')).toBe('50%, 70% required');
  });

  it('lists each invited person with invitation, status and reminders, and nothing about answers', async () => {
    await load();

    expect([...page().querySelectorAll('thead th')].map(text)).toEqual([
      'Person',
      'Invited',
      'Status',
      'Reminders',
      'Actions',
    ]);
    expect(rows().map(cells)).toEqual([
      [
        'Dev One dev.one@bbh.com',
        '4 Nov 2026',
        'Pending Reminder due',
        '0',
        'Remind Copy link Remove',
      ],
      ['dev.two@bbh.com', '4 Nov 2026', 'Completed 6 Nov 2026', '1 last 5 Nov 2026', ''],
      ['Dev Three dev.three@bbh.com', '10 Nov 2026', 'Pending', '0', 'Remind Copy link Remove'],
    ]);
    expect(text(page().querySelector('.due-note'))).toBe(
      'Reminder due for 1 person: no response 7 days after the invitation or the last reminder.',
    );
    expect(page().querySelector('.row-notes')).toBeNull();
  });

  it('reads nothing and says why when the user may not see the people', async () => {
    show(agileProductDashboard({ permissions: ['VIEW_PRODUCT'] }), { model: agileModel() });
    await arrive();

    http.expectNone(LIST);
    expect(text(page().querySelector('.list-blocked'))).toBe(
      'You need the permission View results or Manage participants for CertScanner.',
    );
    expect(buttonOf(page(), 'Invite participants').disabled).toBe(true);
    expect(text(page().querySelector('.invite .reason'))).toBe(
      'You need the permission Manage participants for CertScanner.',
    );
    expect(text(page().querySelector('.remind-all .reason'))).toBe(
      'You need the permission Send reminders for CertScanner.',
    );
  });

  it('says why a row action cannot be used', async () => {
    await load(
      agileProductDashboard({ permissions: ['VIEW_PRODUCT', 'VIEW_RESULTS'] }),
      [participant()],
      { model: agileModel() },
    );

    expect(buttonOf(page(), 'Remind dev.one@bbh.com').disabled).toBe(true);
    expect(buttonOf(page(), 'Copy the personal link of dev.one@bbh.com').disabled).toBe(true);
    expect(buttonOf(page(), 'Remove dev.one@bbh.com').disabled).toBe(true);
    const notes = page().querySelector<HTMLElement>('.row-notes')!;
    expect([...notes.querySelectorAll('li')].map(text)).toEqual([
      'Remind: You need the permission Send reminders for CertScanner.',
      'Copy link: You need the permission Manage participants for CertScanner.',
      'Remove: You need the permission Manage participants for CertScanner.',
    ]);
    expect(buttonOf(page(), 'Remind dev.one@bbh.com').getAttribute('aria-describedby')).toBe(
      notes.id,
    );
  });

  it('reminds one person and lets the page read everything again', async () => {
    await load();

    buttonOf(page(), 'Remind dev.one@bbh.com').click();
    fixture.detectChanges();
    expect(buttonOf(page(), 'Remind dev.three@bbh.com').disabled).toBe(true);
    const sent = http.expectOne({ method: 'POST', url: '/api/agile/assessments/40/reminders' });
    expect(sent.request.body).toEqual({ participantIds: [501] });
    sent.flush({ reminded: 1 });
    await fixture.whenStable();

    expect(changed).toHaveBeenCalledTimes(1);
    expect(text(toast())).toContain(
      'Reminder to dev.one@bbh.com recorded. The Notifications tab shows whether it was sent.',
    );
  });

  it('shows next to the list why a reminder was refused', async () => {
    await load();

    buttonOf(page(), 'Remind dev.one@bbh.com').click();
    http
      .expectOne('/api/agile/assessments/40/reminders')
      .flush(
        { detail: 'Reminders are sent only while the assessment is in progress.' },
        { status: 409, statusText: 'Conflict' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('.banner.danger'))).toBe(
      'dev.one@bbh.com: Reminders are sent only while the assessment is in progress.',
    );
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('reminds everybody pending at once', async () => {
    await load();

    const all = buttonOf(page(), 'Send reminder to everybody pending (5)');
    expect(text(page().querySelector('.remind-all .reason'))).toBe(
      'Remind the invited people who have not responded yet.',
    );
    all.click();
    const sent = http.expectOne('/api/agile/assessments/40/reminders');
    expect(sent.request.body).toEqual({ participantIds: null });
    sent.flush({ reminded: 5 });
    await fixture.whenStable();

    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('copies the personal link made absolute with the address of the page', async () => {
    await load();
    const copy = vi.spyOn(TestBed.inject(Clipboard), 'copy').mockReturnValue(true);

    buttonOf(page(), 'Copy the personal link of dev.one@bbh.com').click();
    await fixture.whenStable();

    expect(copy).toHaveBeenCalledWith(`${location.origin}/agile/questionnaire/tok-one`);
    expect(text(toast())).toContain(
      'The personal link of Dev One (dev.one@bbh.com) was copied to the clipboard.',
    );

    buttonOf(page(), 'Copy the personal link of dev.three@bbh.com').click();
    expect(copy).toHaveBeenLastCalledWith('https://portal.bbh.com/agile/questionnaire/tok-three');
  });

  it('shows the link to copy by hand when the browser does not allow copying', async () => {
    await load();
    vi.spyOn(TestBed.inject(Clipboard), 'copy').mockReturnValue(false);

    buttonOf(page(), 'Copy the personal link of dev.one@bbh.com').click();
    await fixture.whenStable();

    const fallback = page().querySelector<HTMLElement>('.copy-fallback')!;
    expect(text(fallback)).toContain('The personal link of Dev One (dev.one@bbh.com):');
    expect(fallback.querySelector('input')?.value).toBe(
      `${location.origin}/agile/questionnaire/tok-one`,
    );
    expect(toast()).toBeNull();
  });

  it('removes a person after the confirmation', async () => {
    await load();
    const open = dialogClosing(true);

    buttonOf(page(), 'Remove dev.three@bbh.com').click();
    await fixture.whenStable();

    expect(open.mock.calls[0][0]).toBe(AgileConfirmDialog);
    expect(open.mock.calls[0][1]?.data).toEqual(
      expect.objectContaining({
        title: 'Remove participant',
        message:
          'Dev Three (dev.three@bbh.com) is taken off the people invited to the assessment of CertScanner. The personal link stops working, and the participation rate is counted without this person.',
      }),
    );
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('invites more people through the dialog', async () => {
    await load();
    const open = dialogClosing({ added: 1, alreadyInvited: [], participants: [] });

    buttonOf(page(), 'Invite participants').click();
    await fixture.whenStable();

    expect(open.mock.calls[0][0]).toBe(AgileInviteDialog);
    expect(changed).toHaveBeenCalledTimes(1);
  });

  it('offers nothing to change once the questionnaire is closed', async () => {
    const dashboard = agileProductDashboard({
      current: completedAssessment({ id: 40 }),
      permissions: MANAGER,
    });
    await load(dashboard, [participant()]);

    expect(buttonOf(page(), 'Invite participants').disabled).toBe(true);
    expect(text(page().querySelector('.invite .reason'))).toBe(
      'People are invited only while the assessment is in progress.',
    );
    expect(text(page().querySelector('.remind-all .reason'))).toBe(
      'Reminders are sent only while the assessment is in progress.',
    );
    expect([...page().querySelectorAll('.row-notes li')].map(text)).toEqual([
      'Remind: Reminders are sent only while the assessment is in progress.',
      'Copy link: Personal links work only while the assessment is in progress.',
      'Remove: Invitations are taken back only while the assessment is in progress.',
    ]);
    expect(page().querySelector('.due')).toBeNull();
  });

  it('shows an earlier assessment read-only', async () => {
    const earlier = completedAssessment();
    show(agileProductDashboard({ permissions: MANAGER }), { assessment: earlier, readOnly: true });
    await arrive();
    http.expectOne('/api/agile/assessments/31/participants').flush([participant()]);
    await fixture.whenStable();

    expect(page().querySelector('.top-actions')).toBeNull();
    expect([...page().querySelectorAll('thead th')].map(text)).toEqual([
      'Person',
      'Invited',
      'Status',
      'Reminders',
    ]);
    expect(page().querySelector('button')).toBeNull();
  });

  it('says that nobody is invited before the assessment starts', async () => {
    show(
      agileProductDashboard({
        current: assessmentView({ stage: 'REQUESTED', invited: 0, responded: 0 }),
        permissions: MANAGER,
      }),
    );
    await arrive();

    http.expectNone(LIST);
    expect(text(page().querySelector('.not-started'))).toBe(
      'Nobody is invited yet: the people are invited when the assessment of CertScanner is started.',
    );
  });

  it('says that nobody is invited yet when the list is empty', async () => {
    await load(undefined, []);

    expect(text(page().querySelector('.empty'))).toBe('Nobody is invited yet.');
  });

  it('says what went wrong when the people cannot be read and reads them again', async () => {
    show();
    await arrive();
    http.expectOne(LIST).flush({ detail: 'Broken' }, { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error'))).toContain(
      'The participants could not be loaded. Broken',
    );
    buttonOf(page(), 'Try again').click();
    await arrive();
    http.expectOne(LIST).flush(people());
    await fixture.whenStable();
    expect(rows()).toHaveLength(3);
  });
});

describe('participationCards', () => {
  it('marks the rate green once the threshold is reached', () => {
    const cards = participationCards(
      assessmentView({ responded: 8, participationRate: 80, thresholdReached: true }),
    );

    expect(cards.map((card) => [card.label, card.value, card.tone])).toEqual([
      ['Invited', '10', undefined],
      ['Completed', '8', 'success'],
      ['Pending', '2', 'neutral'],
      ['Participation rate', '80%', 'success'],
    ]);
  });
});
