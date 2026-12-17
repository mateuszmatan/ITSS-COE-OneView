import { Clipboard } from '@angular/cdk/clipboard';
import { DOCUMENT } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { errorMessage } from '@common/core/errors';
import { Notifier } from '@common/core/notifier';
import { counted } from '@common/shared/formatting';
import { uniqueId } from '@common/ui/form-field';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { KpiCards, KpiItem } from '../shared/kpi-cards';
import { ProgressBar } from '../shared/progress-bar';
import { AgileApi } from './agile-api';
import { staleAction } from './agile-confirm-dialog';
import { dayText, figure, percentText } from './agile-figures';
import { held } from './agile-held';
import { AgileModel, AgileProductDashboard, AssessmentView, Participant } from './agile-models';
import { AgileProductActions } from './agile-product-actions';
import {
  ANONYMITY_NOTE,
  READ_ONLY,
  completedText,
  copyReason,
  inviteReason,
  participantsReason,
  pending,
  personName,
  personalLink,
  remindAllReason,
  remindReason,
  reminderDue,
  removeReason,
} from './agile-product-rules';

export function participationCards(assessment: AssessmentView): KpiItem[] {
  return [
    { label: 'Invited', value: figure(assessment.invited) },
    { label: 'Completed', value: figure(assessment.responded), tone: 'success' },
    { label: 'Pending', value: figure(pending(assessment)), tone: 'neutral' },
    {
      label: 'Participation rate',
      value: percentText(assessment.participationRate),
      hint: `${assessment.thresholdPercent}% required`,
      tone: assessment.thresholdReached ? 'success' : 'info',
    },
  ];
}

@Component({
  selector: 'ov-agile-product-participants',
  imports: [OvLoading, LoadError, KpiCards, ProgressBar],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styleUrl: './agile-product-tabs.scss',
  template: `
    @let d = dashboard();
    <section class="card participants">
      <header class="card-header">
        <h2>Participants & responses</h2>
        @if (started(); as assessment) {
          <span class="muted">{{ completed() }}</span>
        }
      </header>
      <p class="section-help anonymity">{{ anonymity }}</p>
      @if (started(); as assessment) {
        <ov-kpi-cards [items]="cards()" label="Participation" />
        <ov-progress-bar
          label="Completed responses"
          [value]="assessment.participationRate ?? 0"
          [threshold]="assessment.thresholdPercent"
          [thresholdLabel]="assessment.thresholdPercent + '% required'"
          [tone]="assessment.thresholdReached ? 'success' : 'info'"
        />
        @if (!readOnly()) {
          <ul class="action-list top-actions">
            <li class="action invite">
              <button
                type="button"
                class="btn btn-outline-primary"
                [disabled]="inviteBlocked() !== null"
                [attr.aria-describedby]="ids + '-invite'"
                (click)="invite()"
              >
                Invite participants
              </button>
              <p class="reason" [class.blocked]="!!inviteBlocked()" [id]="ids + '-invite'">
                {{ inviteBlocked() ?? 'Invite more people by e-mail.' }}
              </p>
            </li>
            <li class="action remind-all">
              <button
                type="button"
                class="btn btn-outline-primary"
                [disabled]="remindAllBlocked() !== null || busy()"
                [attr.aria-describedby]="ids + '-remind'"
                (click)="remindAll()"
              >
                {{ remindAllLabel() }}
              </button>
              <p class="reason" [class.blocked]="!!remindAllBlocked()" [id]="ids + '-remind'">
                {{ remindAllBlocked() ?? 'Remind the invited people who have not responded yet.' }}
              </p>
            </li>
          </ul>
        }
        @if (error(); as message) {
          <div class="banner danger" role="alert">{{ message }}</div>
        }
        @if (fallback(); as copy) {
          <div class="banner info copy-fallback" role="status">
            <span class="banner-text">
              The browser did not allow copying. The personal link of {{ copy.who }}:
              <input
                class="form-control form-control-sm"
                readonly
                [value]="copy.link"
                aria-label="Personal link"
              />
            </span>
          </div>
        }

        @if (listBlocked(); as reason) {
          <p class="locked list-blocked">{{ reason }}</p>
        } @else if (resource.error(); as failure) {
          <ov-load-error what="The participants" [error]="failure" (retry)="resource.reload()" />
        } @else if (people(); as list) {
          @if (resource.isLoading()) {
            <ov-loading />
          }
          @if (list.length === 0) {
            <p class="empty">Nobody is invited yet.</p>
          } @else {
            @if (due() > 0) {
              <p class="reason due-note">
                Reminder due for {{ dueText() }}: no response {{ reminderDays() }} after the
                invitation or the last reminder.
              </p>
            }
            @if (rowNotes().length) {
              <ul class="row-notes" [id]="ids + '-rows'">
                @for (note of rowNotes(); track note) {
                  <li class="reason blocked">{{ note }}</li>
                }
              </ul>
            }
            <div class="table-scroll">
              <table class="plain" aria-label="Invited people">
                <thead>
                  <tr>
                    <th scope="col">Person</th>
                    <th scope="col">Invited</th>
                    <th scope="col">Status</th>
                    <th scope="col" class="number">Reminders</th>
                    @if (!readOnly()) {
                      <th scope="col"><span class="visually-hidden">Actions</span></th>
                    }
                  </tr>
                </thead>
                <tbody>
                  @for (person of list; track person.id) {
                    <tr class="participant">
                      <td class="person">
                        @if (person.name) {
                          <strong>{{ person.name }}</strong>
                        }
                        <span class="detail email">{{ person.email }}</span>
                      </td>
                      <td class="nowrap">{{ dayText(person.invitedAt) }}</td>
                      <td class="status">
                        @if (person.completedOn) {
                          <span class="chip success">Completed</span>
                          <span class="detail">{{ dayText(person.completedOn) }}</span>
                        } @else {
                          <span class="chip neutral">Pending</span>
                          @if (isDue(person)) {
                            <span class="chip warning due">Reminder due</span>
                          }
                        }
                      </td>
                      <td class="number">
                        {{ person.reminders }}
                        @if (person.remindedAt) {
                          <span class="detail">last {{ dayText(person.remindedAt) }}</span>
                        }
                      </td>
                      @if (!readOnly()) {
                        <td class="nowrap row-actions">
                          @if (!person.completedOn) {
                            <button
                              type="button"
                              class="btn btn-link remind"
                              [attr.aria-label]="'Remind ' + person.email"
                              [attr.aria-describedby]="remindBlocked() ? ids + '-rows' : null"
                              [disabled]="remindBlocked() !== null || busyRow() !== null"
                              (click)="remind(person)"
                            >
                              Remind
                            </button>
                            <button
                              type="button"
                              class="btn btn-link copy"
                              [attr.aria-label]="'Copy the personal link of ' + person.email"
                              [attr.aria-describedby]="person.link ? null : ids + '-rows'"
                              [disabled]="!person.link"
                              (click)="copy(person)"
                            >
                              Copy link
                            </button>
                            <button
                              type="button"
                              class="btn btn-link danger remove"
                              [attr.aria-label]="'Remove ' + person.email"
                              [attr.aria-describedby]="removeBlocked() ? ids + '-rows' : null"
                              [disabled]="removeBlocked() !== null"
                              (click)="remove(person)"
                            >
                              Remove
                            </button>
                          }
                        </td>
                      }
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
        } @else {
          <ov-loading />
        }
      } @else {
        <p class="empty not-started">
          Nobody is invited yet: the people are invited when the assessment of
          {{ d.product.name }} is started.
        </p>
      }
    </section>
  `,
  styles: `
    .top-actions {
      margin: 12px 0 4px;
    }

    .row-notes {
      margin: 8px 0 4px;
      padding-left: 18px;
    }

    .due-note {
      margin-top: 8px;
    }

    .copy-fallback input {
      margin-top: 4px;
    }

    .row-actions .btn-link {
      padding: 0 6px;
    }
  `,
})
export class AgileProductParticipants {
  readonly dashboard = input.required<AgileProductDashboard>();
  readonly assessment = input<AssessmentView | null>(null);
  readonly readOnly = input(false);
  readonly model = input<AgileModel | null>(null);
  readonly changed = output<void>();

  private readonly api = inject(AgileApi);
  private readonly actions = inject(AgileProductActions);
  private readonly clipboard = inject(Clipboard);
  private readonly notifier = inject(Notifier);
  private readonly document = inject(DOCUMENT);

  protected readonly anonymity = ANONYMITY_NOTE;
  protected readonly dayText = dayText;
  protected readonly ids = uniqueId('ov-agile-participants');
  protected readonly busy = signal(false);
  protected readonly busyRow = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly fallback = signal<{ who: string; link: string } | null>(null);

  protected readonly shown = computed(() => this.assessment() ?? this.dashboard().current);
  protected readonly started = computed(() => {
    const shown = this.shown();
    return shown && shown.stage !== 'REQUESTED' ? shown : null;
  });
  protected readonly listBlocked = computed(() =>
    participantsReason(this.dashboard(), this.model()),
  );

  protected readonly resource = rxResource({
    params: () => {
      const started = this.started();
      return started && this.listBlocked() === null
        ? { id: started.id, dashboard: this.dashboard() }
        : undefined;
    },
    stream: ({ params }) => this.api.participants(params.id),
  });
  protected readonly people = held<Participant[]>(
    () => String(this.started()?.id ?? ''),
    () => (this.resource.hasValue() ? this.resource.value() : undefined),
  );

  protected readonly cards = computed(() => {
    const started = this.started();
    return started ? participationCards(started) : [];
  });
  protected readonly completed = computed(() => {
    const started = this.started();
    return started ? completedText(started.responded, started.invited) : '';
  });
  protected readonly inviteBlocked = computed(() =>
    this.readOnly() ? READ_ONLY : inviteReason(this.dashboard(), this.started(), this.model()),
  );
  protected readonly remindAllBlocked = computed(() =>
    this.readOnly() ? READ_ONLY : remindAllReason(this.dashboard(), this.started(), this.model()),
  );
  protected readonly remindAllLabel = computed(() => {
    const started = this.started();
    const waiting = started?.stage === 'IN_PROGRESS' ? pending(started) : 0;
    return waiting > 0
      ? `Send reminder to everybody pending (${waiting})`
      : 'Send reminder to everybody pending';
  });
  protected readonly remindBlocked = computed(() =>
    remindReason(this.dashboard(), this.started(), this.model()),
  );
  protected readonly removeBlocked = computed(() =>
    removeReason(this.dashboard(), this.started(), this.model()),
  );
  protected readonly rowNotes = computed(() => {
    const waiting = (this.people() ?? []).filter((person) => !person.completedOn);
    if (waiting.length === 0) {
      return [];
    }
    const copy = waiting
      .map((person) => copyReason(this.dashboard(), this.started(), person, this.model()))
      .find((reason) => reason !== null);
    return [
      this.remindBlocked() ? `Remind: ${this.remindBlocked()}` : null,
      copy ? `Copy link: ${copy}` : null,
      this.removeBlocked() ? `Remove: ${this.removeBlocked()}` : null,
    ].filter((note): note is string => note !== null);
  });
  protected readonly due = computed(
    () => (this.people() ?? []).filter((person) => this.isDue(person)).length,
  );
  protected readonly dueText = computed(() => counted(this.due(), 'person', 'people'));
  protected readonly reminderDays = computed(() =>
    counted(this.dashboard().settings.reminderAfterDays, 'day'),
  );

  protected isDue(person: Participant): boolean {
    return reminderDue(person, this.started(), this.dashboard().settings.reminderAfterDays);
  }

  protected invite(): void {
    const started = this.started();
    if (!started || this.inviteBlocked() !== null) {
      return;
    }
    this.error.set(null);
    this.actions.invite(this.dashboard(), started).subscribe(() => this.changed.emit());
  }

  protected remindAll(): void {
    const started = this.started();
    if (!started || this.remindAllBlocked() !== null || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.actions
      .remind(this.dashboard(), started, null)
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => this.changed.emit(),
        error: (error) => {
          this.error.set(errorMessage(error));
          if (staleAction(error)) {
            this.changed.emit();
          }
        },
      });
  }

  protected remind(person: Participant): void {
    const started = this.started();
    if (!started || this.remindBlocked() !== null || this.busyRow() !== null) {
      return;
    }
    this.busyRow.set(person.id);
    this.error.set(null);
    this.actions
      .remind(this.dashboard(), started, person)
      .pipe(finalize(() => this.busyRow.set(null)))
      .subscribe({
        next: () => this.changed.emit(),
        error: (error) => {
          this.error.set(`${person.email}: ${errorMessage(error)}`);
          if (staleAction(error)) {
            this.changed.emit();
          }
        },
      });
  }

  protected copy(person: Participant): void {
    if (!person.link) {
      return;
    }
    const link = personalLink(person.link, this.document.location.origin);
    const who = personName(person);
    this.fallback.set(null);
    if (this.clipboard.copy(link)) {
      this.notifier.success(`The personal link of ${who} was copied to the clipboard.`);
    } else {
      this.fallback.set({ who, link });
    }
  }

  protected remove(person: Participant): void {
    const started = this.started();
    if (!started || this.removeBlocked() !== null) {
      return;
    }
    this.error.set(null);
    this.actions.remove(this.dashboard(), started, person).subscribe(() => this.changed.emit());
  }
}
