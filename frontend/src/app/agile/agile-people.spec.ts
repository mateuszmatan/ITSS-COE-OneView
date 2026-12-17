import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormControl } from '@angular/forms';
import { fieldOf, helpOf, inputOf, text, unexplained } from '@common/testing/dom';
import {
  AgilePeople,
  PEOPLE_HINT,
  PERSON_NAME_MAX,
  parsePeople,
  peopleRule,
  validCountText,
} from './agile-people';

describe('parsePeople', () => {
  it('reads addresses separated by new lines, commas and semicolons, in lower case and once each', () => {
    expect(
      parsePeople(
        'anna.kowalska@bbh.com\nJohn.Smith@BBH.com; dev.one@bbh.com,\n\n ANNA.KOWALSKA@bbh.com ',
      ),
    ).toEqual({
      people: [
        { email: 'anna.kowalska@bbh.com', name: null },
        { email: 'john.smith@bbh.com', name: null },
        { email: 'dev.one@bbh.com', name: null },
      ],
      invalid: [],
    });
  });

  it('keeps the name written before the address', () => {
    expect(
      parsePeople('John Smith <john.smith@bbh.com>\n"Anna Kowalska" <anna@bbh.com>').people,
    ).toEqual([
      { email: 'john.smith@bbh.com', name: 'John Smith' },
      { email: 'anna@bbh.com', name: 'Anna Kowalska' },
    ]);
  });

  it("accepts apostrophes, plus signs and sub-domains like the mockup's parser", () => {
    expect(parsePeople("o'neil+qa@mail.bbh.co.uk").people).toEqual([
      { email: "o'neil+qa@mail.bbh.co.uk", name: null },
    ]);
  });

  it('collects what is not an e-mail address', () => {
    expect(parsePeople('john smith\nanna@bbh\n@bbh.com\nok@bbh.com')).toEqual({
      people: [{ email: 'ok@bbh.com', name: null }],
      invalid: ['john smith', 'anna@bbh', '@bbh.com'],
    });
  });

  it('refuses an address longer than the column', () => {
    const long = `${'a'.repeat(320)}@bbh.com`;

    expect(parsePeople(long)).toEqual({ people: [], invalid: [long] });
  });

  it('reads nothing from an empty field', () => {
    expect(parsePeople('')).toEqual({ people: [], invalid: [] });
    expect(parsePeople(null)).toEqual({ people: [], invalid: [] });
    expect(parsePeople(' \n ; , ')).toEqual({ people: [], invalid: [] });
  });
});

describe('validCountText', () => {
  it('counts the valid addresses', () => {
    expect(validCountText(0)).toBe('0 valid e-mail addresses');
    expect(validCountText(1)).toBe('1 valid e-mail address');
    expect(validCountText(12)).toBe('12 valid e-mail addresses');
  });
});

describe('peopleRule', () => {
  const check = (value: string, required = false) => peopleRule(required)(new FormControl(value));

  it('names every entry that is not an e-mail address', () => {
    expect(check('anna@bbh.com\njohn smith; x@y')).toEqual({
      rule: 'Correct or remove what is not an e-mail address: john smith; x@y',
    });
  });

  it('asks for at least one address only where one is required', () => {
    expect(check('', true)).toEqual({ rule: 'Enter at least one e-mail address' });
    expect(check('')).toBeNull();
    expect(check('anna@bbh.com', true)).toBeNull();
  });

  it('refuses a name longer than the column', () => {
    expect(check(`${'N'.repeat(PERSON_NAME_MAX + 1)} <anna@bbh.com>`)).toEqual({
      rule: 'The name given for anna@bbh.com is longer than 200 characters',
    });
  });
});

@Component({
  imports: [AgilePeople],
  template: `<ov-agile-people [control]="control()" />`,
})
class Host {
  readonly control = signal(
    new FormControl('', { nonNullable: true, validators: peopleRule(true) }),
  );
}

describe('AgilePeople', () => {
  let fixture: ComponentFixture<Host>;

  beforeEach(async () => {
    fixture = TestBed.createComponent(Host);
    await fixture.whenStable();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const area = () => inputOf(page(), 'People to invite') as unknown as HTMLTextAreaElement;

  async function type(value: string) {
    area().value = value;
    area().dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  it('explains the field and shows the format in its hint', () => {
    expect(unexplained(page())).toEqual([]);
    expect(helpOf(fieldOf(page(), 'People to invite')!)).toContain('personal link');
    expect(text(page().querySelector('ov-hint'))).toBe(PEOPLE_HINT);
    expect(area().placeholder).toBe('anna.kowalska@bbh.com\nJohn Smith <john.smith@bbh.com>');
    expect(text(page().querySelector('.people-count'))).toBe('0 valid e-mail addresses');
    expect(page().querySelector('.people-count')?.getAttribute('aria-live')).toBe('polite');
  });

  it('counts the valid addresses while typing and lists what is not an address', async () => {
    await type('anna@bbh.com, John <john@bbh.com>\nnot an address; x@y');

    expect(text(page().querySelector('.people-count'))).toBe('2 valid e-mail addresses');
    expect([...page().querySelectorAll('.people-invalid .entry')].map(text)).toEqual([
      'not an address',
      'x@y',
    ]);

    await type('anna@bbh.com');

    expect(text(page().querySelector('.people-count'))).toBe('1 valid e-mail address');
    expect(page().querySelector('.people-invalid')).toBeNull();
  });

  it('follows a value set from outside and another control', async () => {
    fixture.componentInstance.control().setValue('a@bbh.com;b@bbh.com');
    await fixture.whenStable();
    expect(text(page().querySelector('.people-count'))).toBe('2 valid e-mail addresses');

    fixture.componentInstance.control.set(new FormControl('c@bbh.com', { nonNullable: true }));
    await fixture.whenStable();
    expect(text(page().querySelector('.people-count'))).toBe('1 valid e-mail address');
    expect(area().value).toBe('c@bbh.com');
  });

  it('shows the rule of the control once the field is touched', async () => {
    await type('john smith');
    area().dispatchEvent(new Event('blur'));
    await fixture.whenStable();

    expect(text(fieldOf(page(), 'People to invite')?.querySelector('.invalid-feedback'))).toBe(
      'Correct or remove what is not an e-mail address: john smith',
    );
  });
});
