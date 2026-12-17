import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { DIALOG } from '@common/ui/dialog';
import { uniqueId } from '@common/ui/form-field';
import { dayText } from './agile-figures';
import { MyQuestionnaire } from './agile-models';

export interface QuestionnaireChoiceData {
  invitations: MyQuestionnaire[];
}

const CHOOSE_PRODUCT = 'Choose the product you answer for.';
const NO_TEAM = 'not set';
const NO_DEADLINE = 'none';

export function choiceIntro(count: number): string {
  return `You are invited to the questionnaires of ${count} products. Choose the product you answer for now; the others stay open for you until their deadline.`;
}

@Component({
  selector: 'ov-agile-questionnaire-choice-dialog',
  imports: [DIALOG],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="modal-header">
      <h2 ovDialogTitle>Choose a product</h2>
    </div>
    <form novalidate (submit)="open($event)">
      <div class="modal-body">
        <p class="intro">{{ intro }}</p>
        <fieldset class="choices" [attr.aria-describedby]="error() ? ids + '-error' : null">
          <legend class="visually-hidden">Product</legend>
          @for (invitation of data.invitations; track invitation.token) {
            <div class="choice" [class.chosen]="chosen() === invitation">
              <input
                class="form-check-input"
                type="radio"
                [name]="ids"
                [id]="ids + '-' + $index"
                [checked]="chosen() === invitation"
                [attr.aria-describedby]="ids + '-' + $index + '-details'"
                (change)="choose(invitation)"
              />
              <label class="form-check-label" [for]="ids + '-' + $index">
                <strong class="product">{{ invitation.productName }}</strong>
              </label>
              <dl class="details" [id]="ids + '-' + $index + '-details'">
                <div>
                  <dt>Team:</dt>
                  &ngsp;
                  <dd class="team">{{ invitation.teamName ?? noTeam }}</dd>
                </div>
                &ngsp;
                <div>
                  <dt>Department:</dt>
                  &ngsp;
                  <dd class="department">{{ invitation.departmentName ?? 'No department' }}</dd>
                </div>
                &ngsp;
                <div>
                  <dt>Deadline:</dt>
                  &ngsp;
                  <dd class="deadline">
                    {{ invitation.dueOn ? dayText(invitation.dueOn) : noDeadline }}
                  </dd>
                </div>
              </dl>
            </div>
          }
        </fieldset>
        @if (error()) {
          <p class="choice-error" role="alert" [id]="ids + '-error'">{{ chooseText }}</p>
        }
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-link" ovDialogClose>Cancel</button>
        <button type="submit" class="btn btn-primary">Open questionnaire</button>
      </div>
    </form>
  `,
  styles: `
    .modal-body {
      width: min(620px, 86vw);
    }

    .intro {
      margin: 0 0 10px;
      color: var(--ov-muted);
    }

    .choices {
      display: grid;
      gap: 6px;
      margin: 0;
      padding: 0;
      border: 0;
    }

    .choice {
      display: grid;
      grid-template-columns: auto minmax(0, 1fr);
      gap: 2px 10px;
      padding: 8px 10px;
      border: 1px solid var(--ov-border);

      &.chosen {
        border-color: var(--ov-navy);
        background: var(--ov-info-bg);
      }

      &:focus-within {
        outline: 2px solid var(--ov-navy);
        outline-offset: 1px;
      }

      .form-check-input {
        margin: 3px 0 0;
      }

      label {
        cursor: pointer;
      }
    }

    .details {
      display: flex;
      flex-wrap: wrap;
      grid-column: 2;
      gap: 2px 16px;
      margin: 0;
      font-size: 12px;

      div {
        display: flex;
        gap: 4px;
      }

      dt {
        color: var(--ov-muted);
        font-weight: 400;
      }

      dd {
        margin: 0;
      }
    }

    .choice-error {
      margin: 8px 0 0;
    }
  `,
})
export class QuestionnaireChoiceDialog {
  protected readonly data = inject<QuestionnaireChoiceData>(DIALOG_DATA);
  private readonly dialogRef =
    inject<DialogRef<MyQuestionnaire, QuestionnaireChoiceDialog>>(DialogRef);

  protected readonly ids = uniqueId('ov-questionnaire-choice');
  protected readonly intro = choiceIntro(this.data.invitations.length);
  protected readonly chooseText = CHOOSE_PRODUCT;
  protected readonly noTeam = NO_TEAM;
  protected readonly noDeadline = NO_DEADLINE;
  protected readonly dayText = dayText;
  protected readonly chosen = signal<MyQuestionnaire | null>(null);
  protected readonly error = signal(false);

  protected choose(invitation: MyQuestionnaire): void {
    this.chosen.set(invitation);
    this.error.set(false);
  }

  protected open(event: Event): void {
    event.preventDefault();
    const chosen = this.chosen();
    if (chosen) {
      this.dialogRef.close(chosen);
    } else {
      this.error.set(true);
    }
  }
}
