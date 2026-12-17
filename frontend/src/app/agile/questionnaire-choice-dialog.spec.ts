import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, text } from '@common/testing/dom';
import { myQuestionnaire } from '../testing/fixtures';
import { MyQuestionnaire } from './agile-models';
import {
  QuestionnaireChoiceData,
  QuestionnaireChoiceDialog,
  choiceIntro,
} from './questionnaire-choice-dialog';

const invitations = (): MyQuestionnaire[] => [
  myQuestionnaire(),
  myQuestionnaire({
    token: 'tok-ledger',
    productId: 6,
    productName: 'Ledger',
    teamName: null,
    departmentName: null,
    dueOn: null,
  }),
];

describe('QuestionnaireChoiceDialog', () => {
  let fixture: ComponentFixture<QuestionnaireChoiceDialog>;
  const close = vi.fn();

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [QuestionnaireChoiceDialog],
      providers: [
        {
          provide: DIALOG_DATA,
          useValue: { invitations: invitations() } satisfies QuestionnaireChoiceData,
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    fixture = TestBed.createComponent(QuestionnaireChoiceDialog);
    await fixture.whenStable();
  });

  afterEach(() => close.mockReset());

  const page = () => fixture.nativeElement as HTMLElement;
  const choices = () => [...page().querySelectorAll<HTMLElement>('.choice')];

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('lists every invitation with its product, team, department and deadline', () => {
    expect(text(page().querySelector('h2'))).toBe('Choose a product');
    expect(text(page().querySelector('.intro'))).toBe(choiceIntro(2));
    expect(choiceIntro(2)).toBe(
      'You are invited to the questionnaires of 2 products. Choose the product you answer for now; the others stay open for you until their deadline.',
    );
    expect(
      choices().map((choice) => [
        text(choice.querySelector('label')),
        [...choice.querySelectorAll('.details > div')].map(text),
      ]),
    ).toEqual([
      [
        'CertScanner',
        ['Team: Cert Squad', 'Department: Corporate Technology', 'Deadline: 18 Nov 2026'],
      ],
      ['Ledger', ['Team: not set', 'Department: No department', 'Deadline: none']],
    ]);
    const radio = choices()[0].querySelector('input')!;
    expect(radio.type).toBe('radio');
    expect(page().querySelector(`label[for="${radio.id}"]`)).not.toBeNull();
    expect(radio.getAttribute('aria-describedby')).toBe(choices()[0].querySelector('dl')!.id);
  });

  it('asks for a choice before it opens anything', async () => {
    await submit();

    expect(close).not.toHaveBeenCalled();
    const error = page().querySelector<HTMLElement>('.choice-error')!;
    expect(text(error)).toBe('Choose the product you answer for.');
    expect(error.getAttribute('role')).toBe('alert');
    expect(page().querySelector('fieldset')?.getAttribute('aria-describedby')).toBe(error.id);

    choices()[1].querySelector('input')!.click();
    await fixture.whenStable();
    expect(page().querySelector('.choice-error')).toBeNull();
  });

  it('opens the questionnaire of the product chosen', async () => {
    choices()[1].querySelector('input')!.click();
    await fixture.whenStable();

    expect(choices()[1].classList).toContain('chosen');
    await submit();

    expect(close).toHaveBeenCalledWith(invitations()[1]);
  });

  it('closes without a choice on Cancel', () => {
    buttonOf(page(), 'Cancel').click();

    expect(close).toHaveBeenCalledTimes(1);
    expect(close.mock.calls[0][0]).toBeFalsy();
  });
});
