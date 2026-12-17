import { ChangeDetectionStrategy, Component, computed, effect, input, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, ValidatorFn } from '@angular/forms';
import { counted } from '@common/shared/formatting';
import { errorText } from '@common/shared/form-errors';
import { FORM_FIELD } from '@common/ui/form-field';
import { Person } from './agile-models';
import { EMAIL_MAX } from './agile-product-rules';

interface ParsedPeople {
  people: Person[];
  invalid: string[];
}

export const PERSON_NAME_MAX = 200;
const PEOPLE_PLACEHOLDER = 'anna.kowalska@bbh.com\nJohn Smith <john.smith@bbh.com>';
export const PEOPLE_HINT =
  'One address per line, or separated by commas or semicolons. "Name <e-mail>" works too.';

const SEPARATORS = /[\n;,]+/;
const ADDRESS = /([A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,})/;
const QUOTES = /[<>"]/g;

export function parsePeople(text: string | null | undefined): ParsedPeople {
  const people: Person[] = [];
  const invalid: string[] = [];
  const seen = new Set<string>();
  for (const part of (text ?? '').split(SEPARATORS)) {
    const entry = part.trim();
    if (!entry) {
      continue;
    }
    const match = ADDRESS.exec(part);
    if (!match || match[1].length > EMAIL_MAX) {
      invalid.push(entry);
      continue;
    }
    const email = match[1].toLowerCase();
    if (seen.has(email)) {
      continue;
    }
    seen.add(email);
    const name = part.replace(match[0], '').replace(QUOTES, '').trim();
    people.push({ email, name: name || null });
  }
  return { people, invalid };
}

export function validCountText(count: number): string {
  return counted(count, 'valid e-mail address', 'valid e-mail addresses');
}

export function peopleRule(required: boolean): ValidatorFn {
  return (control) => {
    const { people, invalid } = parsePeople(control.value);
    if (invalid.length) {
      return {
        rule: `Correct or remove what is not an e-mail address: ${invalid.join('; ')}`,
      };
    }
    if (required && people.length === 0) {
      return { rule: 'Enter at least one e-mail address' };
    }
    const long = people.find((person) => (person.name?.length ?? 0) > PERSON_NAME_MAX);
    return long
      ? { rule: `The name given for ${long.email} is longer than ${PERSON_NAME_MAX} characters` }
      : null;
  };
}

@Component({
  selector: 'ov-agile-people',
  imports: [ReactiveFormsModule, FORM_FIELD],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ov-form-field [help]="help()">
      <ov-label>{{ label() }}</ov-label>
      <textarea ovInput rows="5" [formControl]="control()" [placeholder]="placeholder"></textarea>
      <ov-hint>{{ hint }}</ov-hint>
      <ov-error>{{ errorText(control()) }}</ov-error>
    </ov-form-field>
    <p class="people-count" aria-live="polite">{{ count() }}</p>
    @if (parsed().invalid.length) {
      <p class="people-invalid">
        Not an e-mail address:
        @for (entry of parsed().invalid; track $index) {
          <span class="entry">{{ entry }}</span>
        }
      </p>
    }
  `,
  styles: `
    :host {
      display: block;
    }

    .people-count,
    .people-invalid {
      margin: -4px 0 8px;
      font-size: 12px;
    }

    .people-count {
      color: var(--ov-muted);
    }

    .people-invalid {
      color: var(--ov-danger);

      .entry {
        display: inline-block;
        margin: 0 0 0 6px;
        padding: 0 4px;
        background: var(--ov-danger-bg);
        font-family: var(--ov-mono);
        font-size: 11.5px;
      }
    }
  `,
})
export class AgilePeople {
  readonly control = input.required<FormControl<string>>();
  readonly label = input('People to invite');
  readonly help = input(
    'The e-mail addresses of the people who answer the questionnaire. Each person gets a personal link; the answers stay anonymous.',
  );

  protected readonly placeholder = PEOPLE_PLACEHOLDER;
  protected readonly hint = PEOPLE_HINT;
  protected readonly errorText = errorText;
  private readonly value = signal('');

  protected readonly parsed = computed(() => parsePeople(this.value()));
  protected readonly count = computed(() => validCountText(this.parsed().people.length));

  constructor() {
    effect((onCleanup) => {
      const control = this.control();
      this.value.set(control.value);
      const watching = control.valueChanges.subscribe((value) => this.value.set(value));
      onCleanup(() => watching.unsubscribe());
    });
  }
}
