import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of } from 'rxjs';
import { buttonOf, choose, text } from '@common/testing/dom';
import {
  agileAccess,
  myQuestionnaire,
  questionnaireDraft,
  twoCategoryQuestionnaire,
} from '../testing/fixtures';
import { MyQuestionnaire, Questionnaire } from './agile-models';
import { AGILE_VIEW_AS_KEY, VIEW_AS_HEADER, agileViewAsInterceptor } from './agile-viewer';
import { QuestionnaireChoiceDialog } from './questionnaire-choice-dialog';
import { AgileQuestionnairePage, invitedText, productLine } from './questionnaire-page';
import { draftKey } from './questionnaire-rules';

@Component({ template: '' })
class Blank {}

const TOKEN = 'tok-5f2c9a7e41d84b0c93e6a1b2c3d4e5f6';
const LEDGER = 'tok-ledger-8d0e2b7c91f34a6e';
const ONE = `/api/agile/questionnaires/${TOKEN}`;
const MINE = '/api/agile/questionnaires/mine';

const ledger = (): MyQuestionnaire =>
  myQuestionnaire({
    token: LEDGER,
    productId: 6,
    productName: 'Ledger',
    teamName: 'Ledger Team',
    dueOn: '2026-12-20',
  });

describe('AgileQuestionnairePage', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    sessionStorage.removeItem(draftKey(TOKEN));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([agileViewAsInterceptor])),
        provideHttpClientTesting(),
        provideRouter(
          [
            { path: 'agile', component: Blank },
            { path: 'agile/questionnaire', component: AgileQuestionnairePage },
            { path: 'agile/questionnaire/:token', component: AgileQuestionnairePage },
          ],
          withComponentInputBinding(),
        ),
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    sessionStorage.removeItem(draftKey(TOKEN));
  });

  const page = () => harness.routeNativeElement as HTMLElement;
  const url = () => TestBed.inject(Router).url;
  const settle = () => harness.fixture.whenStable();
  const arrived = async () => {
    await new Promise<void>((resolve) => setTimeout(resolve));
    harness.detectChanges();
  };
  const viewedAs = (request: TestRequest) => request.request.headers.get(VIEW_AS_HEADER);
  const dialogClosing = (...results: unknown[]) => {
    const open = vi.spyOn(TestBed.inject(Dialog), 'open');
    results.forEach((result) =>
      open.mockReturnValueOnce({ closed: of(result) } as unknown as DialogRef<unknown>),
    );
    return open;
  };

  async function open(address: string) {
    harness = await RouterTestingHarness.create(address);
    harness.detectChanges();
  }

  async function answer(questionnaire: Questionnaire = twoCategoryQuestionnaire(), path = ONE) {
    http.expectOne(path).flush(questionnaire);
    await settle();
  }

  async function listMine(invitations: MyQuestionnaire[]) {
    await open('/agile/questionnaire');
    http.expectOne('/api/agile/access').flush(agileAccess());
    http.expectOne(MINE).flush(invitations);
    await arrived();
    await arrived();
  }

  it('shows the questionnaire of a personal link under its product and team, without any bar', async () => {
    await open(`/agile/questionnaire/${TOKEN}`);
    expect(page().querySelector('ov-loading')).not.toBeNull();
    await answer();

    expect(text(page().querySelector('h1'))).toBe('Agile maturity self-assessment');
    expect(text(page().querySelector('.page-subtitle'))).toBe(
      'CertScanner · team Cert Squad · Corporate Technology',
    );
    expect(text(page().querySelector('.deadline'))).toBe('Please answer by 18 Nov 2026.');
    const crumbs = page().querySelector<HTMLElement>('nav.breadcrumb')!;
    expect(crumbs.getAttribute('aria-label')).toBe('Breadcrumb');
    expect(text(crumbs.querySelector('a'))).toBe('Agile COE');
    expect(crumbs.querySelector('a')?.getAttribute('href')).toBe('/agile');
    expect(text(crumbs.querySelector('span:last-child'))).toBe('Questionnaire');
    expect(page().querySelector('ov-agile-questionnaire-form')).not.toBeNull();
    expect(page().querySelector('ov-agile-view-as')).toBeNull();
    expect(page().querySelector('ov-loading')).toBeNull();
  });

  it('thanks the person after the submit and says that the answers were recorded anonymously', async () => {
    sessionStorage.setItem(
      draftKey(TOKEN),
      JSON.stringify(questionnaireDraft({ page: 4, answers: { '11': 1, '12': 2, '21': null } })),
    );
    await open(`/agile/questionnaire/${TOKEN}`);
    await answer();

    buttonOf(page(), 'Submit answers').click();
    await settle();
    http
      .expectOne({ method: 'POST', url: `${ONE}/responses` })
      .flush({ state: 'COMPLETED' }, { status: 201, statusText: 'Created' });
    await settle();

    const thanks = page().querySelector<HTMLElement>('.thanks')!;
    expect(text(thanks.querySelector('h3'))).toBe('Thank you');
    expect(text(thanks.querySelector('p'))).toBe(
      'Your answers for team Cert Squad have been recorded anonymously. OneView keeps only that you completed the questionnaire, never which answers you gave. You can close this page.',
    );
    expect(thanks.querySelector('a')?.getAttribute('href')).toBe('/agile/questionnaire');
    expect(page().querySelector('ov-agile-questionnaire-form')).toBeNull();
    expect(sessionStorage.getItem(draftKey(TOKEN))).toBeNull();
  });

  it('says that the questionnaire was answered already and forgets what was kept of it', async () => {
    sessionStorage.setItem(draftKey(TOKEN), JSON.stringify(questionnaireDraft()));
    await open(`/agile/questionnaire/${TOKEN}`);
    await answer(twoCategoryQuestionnaire({ state: 'COMPLETED' }));

    expect(text(page().querySelector('.completed h3'))).toBe(
      'You have already answered this questionnaire',
    );
    expect(text(page().querySelector('.completed p'))).toBe(
      'Your answers for team Cert Squad were recorded anonymously. Every invited person answers once, and the answers cannot be changed afterwards. Thank you.',
    );
    expect(page().querySelector('.deadline')).toBeNull();
    expect(page().querySelector('ov-agile-questionnaire-form')).toBeNull();
    expect(sessionStorage.getItem(draftKey(TOKEN))).toBeNull();
  });

  it('says that the questionnaire is closed once the assessment takes no more responses', async () => {
    sessionStorage.setItem(draftKey(TOKEN), JSON.stringify(questionnaireDraft()));
    await open(`/agile/questionnaire/${TOKEN}`);
    await answer(
      twoCategoryQuestionnaire({
        state: 'CLOSED',
        product: { ...twoCategoryQuestionnaire().product, teamName: null },
      }),
    );

    expect(text(page().querySelector('.closed h3'))).toBe('This questionnaire is closed');
    expect(text(page().querySelector('.closed p'))).toBe(
      'The assessment of CertScanner no longer takes responses: its report was requested or the assessment was cancelled. Answers can no longer be given with this link.',
    );
    expect(text(page().querySelector('.page-subtitle'))).toBe('CertScanner · Corporate Technology');
    expect(sessionStorage.getItem(draftKey(TOKEN))).toBeNull();
  });

  it('says that a link is not known and leads to the questionnaires of the person', async () => {
    await open('/agile/questionnaire/not-a-token');
    http.expectOne('/api/agile/questionnaires/not-a-token').flush(
      {
        title: 'Not Found',
        status: 404,
        detail:
          'This questionnaire link is not known. Open the personal link of your invitation or ask for a new one.',
      },
      { status: 404, statusText: 'Not Found' },
    );
    await settle();

    const unknown = page().querySelector<HTMLElement>('.unknown-link')!;
    expect(text(unknown.querySelector('h3'))).toBe('Questionnaire not found');
    expect(text(unknown.querySelector('p'))).toBe(
      'This questionnaire link is not known. Open the personal link of your invitation or ask the system owner of your product for a new one.',
    );
    expect(unknown.querySelector('a')?.getAttribute('href')).toBe('/agile/questionnaire');
  });

  it('says when the questionnaire cannot be read and reads it again on request', async () => {
    await open(`/agile/questionnaire/${TOKEN}`);
    http.expectOne(ONE).flush(null, { status: 500, statusText: 'Server Error' });
    await settle();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toContain(
      'The questionnaire could not be loaded.',
    );
    buttonOf(page(), 'Try again').click();
    harness.detectChanges();
    await answer();
    expect(page().querySelector('ov-agile-questionnaire-form')).not.toBeNull();
  });

  it('reads the questionnaire again after the portal refused the answers as submitted already', async () => {
    sessionStorage.setItem(
      draftKey(TOKEN),
      JSON.stringify(questionnaireDraft({ page: 4, answers: { '11': 1, '12': 2, '21': 3 } })),
    );
    await open(`/agile/questionnaire/${TOKEN}`);
    await answer();

    buttonOf(page(), 'Submit answers').click();
    await settle();
    http
      .expectOne(`${ONE}/responses`)
      .flush(
        { title: 'Conflict', status: 409, detail: 'This questionnaire was already submitted.' },
        { status: 409, statusText: 'Conflict' },
      );
    await settle();
    expect(text(page().querySelector('.failure-text'))).toBe(
      'This questionnaire was already submitted.',
    );

    buttonOf(page(), 'Reload the questionnaire').click();
    harness.detectChanges();
    await answer(twoCategoryQuestionnaire({ state: 'COMPLETED' }));

    expect(text(page().querySelector('.completed h3'))).toBe(
      'You have already answered this questionnaire',
    );
  });

  it('explains what to do when no questionnaire waits for the person', async () => {
    await listMine([]);

    expect(text(page().querySelector('.page-subtitle'))).toBe(
      'The questionnaire of the agile maturity assessment',
    );
    expect(text(page().querySelector('.none h3'))).toBe('No questionnaire is waiting for you');
    expect(text(page().querySelector('.none p'))).toBe(
      'You are not invited to an open questionnaire of Agile COE. When a system owner invites you to the agile maturity assessment of a product, its questionnaire shows up here and you get a personal link to it. Each questionnaire is open until the report of its assessment is requested.',
    );
    expect(page().querySelector('ov-agile-view-as select')).not.toBeNull();
    expect(url()).toBe('/agile/questionnaire');
  });

  it('opens the only questionnaire that waits for the person', async () => {
    const dialog = vi.spyOn(TestBed.inject(Dialog), 'open');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate');
    await listMine([myQuestionnaire()]);

    expect(url()).toBe(`/agile/questionnaire/${TOKEN}`);
    expect(navigate).toHaveBeenCalledWith(['/agile/questionnaire', TOKEN], { replaceUrl: true });
    expect(dialog).not.toHaveBeenCalled();
    await answer();
    expect(page().querySelector('ov-agile-questionnaire-form')).not.toBeNull();
  });

  it('lets the person choose the product in a dialog when several questionnaires wait', async () => {
    const dialog = dialogClosing(ledger());
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate');
    await listMine([myQuestionnaire(), ledger()]);

    expect(dialog).toHaveBeenCalledTimes(1);
    expect(dialog.mock.calls[0][0]).toBe(QuestionnaireChoiceDialog);
    expect(dialog.mock.calls[0][1]?.data).toEqual({ invitations: [myQuestionnaire(), ledger()] });
    expect(url()).toBe(`/agile/questionnaire/${LEDGER}`);
    expect(navigate).toHaveBeenCalledWith(['/agile/questionnaire', LEDGER], { replaceUrl: false });
    await answer(
      twoCategoryQuestionnaire({ token: LEDGER }),
      `/api/agile/questionnaires/${LEDGER}`,
    );
    expect(page().querySelector('ov-agile-questionnaire-form')).not.toBeNull();
  });

  it('offers the choice again when the dialog was closed without one', async () => {
    const dialog = dialogClosing(undefined, myQuestionnaire());
    await listMine([myQuestionnaire(), ledger()]);

    expect(url()).toBe('/agile/questionnaire');
    expect(text(page().querySelector('.several p'))).toBe(
      'You are invited to the questionnaires of 2 products: CertScanner and Ledger. Choose the one you answer for now.',
    );

    buttonOf(page(), 'Choose a product').click();
    await arrived();

    expect(dialog).toHaveBeenCalledTimes(2);
    expect(url()).toBe(`/agile/questionnaire/${TOKEN}`);
    await answer();
  });

  it('reads the questionnaires of the person the administrator views Agile COE as', async () => {
    await open('/agile/questionnaire');
    http.expectOne('/api/agile/access').flush(agileAccess());
    const first = http.expectOne(MINE);
    expect(viewedAs(first)).toBeNull();
    first.flush([]);
    await settle();

    choose(page().querySelector<HTMLSelectElement>('ov-agile-view-as select')!, 'ann.lee@bbh.com');
    harness.detectChanges();
    await arrived();

    const again = http.expectOne(MINE);
    expect(viewedAs(again)).toBe('ann.lee@bbh.com');
    const access = http.expectOne('/api/agile/access');
    expect(viewedAs(access)).toBe('ann.lee@bbh.com');
    access.flush(agileAccess({ viewingAs: 'ann.lee@bbh.com', administrator: false }));
    again.flush([]);
    await settle();
    expect(page().querySelector('.none')).not.toBeNull();
  });

  it('says when the questionnaires of the person cannot be read and reads them again', async () => {
    await open('/agile/questionnaire');
    http.expectOne('/api/agile/access').flush(agileAccess());
    http.expectOne(MINE).flush(null, { status: 500, statusText: 'Server Error' });
    await settle();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toContain(
      'Your questionnaires could not be loaded.',
    );
    buttonOf(page(), 'Try again').click();
    harness.detectChanges();
    await arrived();
    http.expectOne(MINE).flush([]);
    await settle();
    expect(page().querySelector('.none')).not.toBeNull();
  });

  it('names the product, its team and department, and the products a person is invited to', () => {
    expect(productLine(twoCategoryQuestionnaire())).toBe(
      'CertScanner · team Cert Squad · Corporate Technology',
    );
    expect(invitedText([myQuestionnaire(), ledger(), ledger()])).toBe(
      'You are invited to the questionnaires of 3 products: CertScanner, Ledger and Ledger.',
    );
  });
});
