import { Dialog } from '@angular/cdk/dialog';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  linkedSignal,
  untracked,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { filter } from 'rxjs';
import { listed } from '@common/shared/formatting';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import { AGILE_MATURITY } from '../core/sections';
import { AgileApi } from './agile-api';
import { dayText, notFound } from './agile-figures';
import { held } from './agile-held';
import { AgileAccess, MyQuestionnaire, Questionnaire } from './agile-models';
import { AgileViewAs } from './agile-view-as';
import { AgileViewer } from './agile-viewer';
import { QuestionnaireChoiceData, QuestionnaireChoiceDialog } from './questionnaire-choice-dialog';
import { AgileQuestionnaireForm } from './questionnaire-form';
import {
  QUESTIONNAIRE_PATH,
  forgetDraft,
  questionnaireLink,
  teamText,
} from './questionnaire-rules';

const QUESTIONNAIRE_HEADING = 'Agile maturity self-assessment';
const UNKNOWN_LINK =
  'This questionnaire link is not known. Open the personal link of your invitation or ask the system owner of your product for a new one.';

export function productLine(questionnaire: Questionnaire): string {
  const product = questionnaire.product;
  return [
    product.name,
    product.teamName ? `team ${product.teamName}` : null,
    product.departmentName,
  ]
    .filter(Boolean)
    .join(' · ');
}

export function invitedText(invitations: readonly MyQuestionnaire[]): string {
  return `You are invited to the questionnaires of ${invitations.length} products: ${listed(
    invitations.map((invitation) => invitation.productName),
  )}.`;
}

@Component({
  selector: 'ov-agile-questionnaire-page',
  imports: [RouterLink, OvLoading, LoadError, AgileViewAs, AgileQuestionnaireForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './questionnaire-page.html',
  styleUrl: './questionnaire-page.scss',
})
export class AgileQuestionnairePage {
  readonly token = input<string>();

  private readonly api = inject(AgileApi);
  private readonly viewer = inject(AgileViewer);
  private readonly dialog = inject(Dialog);
  private readonly router = inject(Router);

  protected readonly section = AGILE_MATURITY;
  protected readonly heading = QUESTIONNAIRE_HEADING;
  protected readonly unknownLink = UNKNOWN_LINK;
  protected readonly path = QUESTIONNAIRE_PATH;
  protected readonly teamText = teamText;
  protected readonly productLine = productLine;
  protected readonly dayText = dayText;

  protected readonly chosenToken = computed(() => this.token()?.trim() || null);
  protected readonly done = linkedSignal({ source: this.chosenToken, computation: () => false });

  protected readonly questionnaire = rxResource({
    params: () => {
      const token = this.chosenToken();
      return token ? { token } : undefined;
    },
    stream: ({ params }) => this.api.questionnaire(params.token),
  });
  protected readonly invitations = rxResource({
    params: () => (this.chosenToken() ? undefined : { viewAs: this.viewer.viewAs() }),
    stream: () => this.api.myQuestionnaires(),
  });
  private readonly accessResource = rxResource({
    params: () => (this.chosenToken() ? undefined : { viewAs: this.viewer.viewAs() }),
    stream: () => this.api.access(),
  });

  protected readonly access = held<AgileAccess>(
    () => '',
    () => (this.accessResource.hasValue() ? this.accessResource.value() : undefined),
  );
  protected readonly shown = computed(() =>
    this.chosenToken() && this.questionnaire.hasValue() ? this.questionnaire.value() : null,
  );
  protected readonly answeredFor = computed(() => {
    const shown = this.shown();
    return shown ? teamText(shown.product) : 'the team';
  });
  protected readonly unknown = computed(() => notFound(this.questionnaire.error()));
  protected readonly invited = computed(() =>
    this.invitations.hasValue() ? invitedText(this.invitations.value()) : '',
  );

  constructor() {
    effect(() => {
      const questionnaire = this.shown();
      if (questionnaire?.token && questionnaire.state !== 'OPEN') {
        forgetDraft(questionnaire.token);
      }
    });
    effect(() => {
      if (this.chosenToken() || !this.invitations.hasValue()) {
        return;
      }
      const invitations = this.invitations.value();
      untracked(() => {
        if (invitations.length === 1) {
          this.open(invitations[0], true);
        } else if (invitations.length > 1) {
          this.choose(invitations);
        }
      });
    });
  }

  protected chooseAgain(): void {
    if (this.invitations.hasValue()) {
      this.choose(this.invitations.value());
    }
  }

  protected finished(): void {
    this.done.set(true);
  }

  private choose(invitations: MyQuestionnaire[]): void {
    this.dialog
      .open<MyQuestionnaire, QuestionnaireChoiceData, QuestionnaireChoiceDialog>(
        QuestionnaireChoiceDialog,
        { data: { invitations } },
      )
      .closed.pipe(filter((chosen): chosen is MyQuestionnaire => !!chosen))
      .subscribe((chosen) => this.open(chosen, false));
  }

  private open(invitation: MyQuestionnaire, replaceUrl: boolean): void {
    this.router.navigate(questionnaireLink(invitation.token), { replaceUrl });
  }
}
