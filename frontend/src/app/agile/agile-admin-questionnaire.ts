import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Dialog } from '@angular/cdk/dialog';
import { rxResource } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';
import { Notifier } from '@common/core/notifier';
import { counted } from '@common/shared/formatting';
import { LoadError } from '@common/ui/load-error';
import { OvLoading } from '@common/ui/loading';
import {
  IDENTITY_NOTE,
  byPosition,
  categorySavedText,
  configureNeeded,
  nextPosition,
  questionSavedText,
  questionsSummary,
  wordingSavedText,
  wordingsText,
} from './agile-admin-texts';
import { AgileApi } from './agile-api';
import { AgileCategoryDialog, AgileCategoryDialogData } from './agile-category-dialog';
import { AgileConfirmDialog, AgileConfirmDialogData } from './agile-confirm-dialog';
import { AgileCategory, AgileQuestion } from './agile-models';
import { AgileQuestionDialog, AgileQuestionDialogData } from './agile-question-dialog';
import { AgileViewAs } from './agile-view-as';
import { AgileViewer } from './agile-viewer';
import { AgileWordingDialog, AgileWordingDialogData, WordingChange } from './agile-wording-dialog';

@Component({
  selector: 'ov-agile-admin-questionnaire',
  imports: [OvLoading, LoadError, AgileViewAs],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './agile-admin-questionnaire.html',
  styleUrl: './agile-admin.scss',
})
export class AgileAdminQuestionnaire {
  private readonly api = inject(AgileApi);
  private readonly dialog = inject(Dialog);
  private readonly notifier = inject(Notifier);
  private readonly viewer = inject(AgileViewer);

  protected readonly accessResource = rxResource({
    params: () => ({ viewAs: this.viewer.viewAs() }),
    stream: () => this.api.access(),
  });
  protected readonly modelResource = rxResource({ stream: () => this.api.model() });

  protected readonly access = computed(() =>
    this.accessResource.hasValue() ? this.accessResource.value() : null,
  );
  protected readonly model = computed(() =>
    this.modelResource.hasValue() ? this.modelResource.value() : null,
  );
  protected readonly readOnly = computed(() => {
    const access = this.access();
    return access && !access.configure ? configureNeeded(this.model()) : null;
  });
  protected readonly locked = computed(() => this.access()?.configure !== true);

  protected readonly categories = computed(() =>
    byPosition(this.model()?.categories ?? []).map((category) => ({
      ...category,
      questions: byPosition(category.questions),
    })),
  );
  protected readonly summary = computed(() => questionsSummary(this.categories()));
  protected readonly identityNote = IDENTITY_NOTE;
  protected readonly wordings = wordingsText;
  protected readonly questionCount = (category: AgileCategory) =>
    counted(category.questions.length, 'question');

  protected addCategory(): void {
    this.editCategory(null);
  }

  protected editCategory(category: AgileCategory | null): void {
    if (this.locked()) {
      return;
    }
    this.dialog
      .open<AgileCategory, AgileCategoryDialogData, AgileCategoryDialog>(AgileCategoryDialog, {
        data: {
          category,
          position: nextPosition(this.categories()),
          reloaded: (model) => this.modelResource.set(model),
        },
      })
      .closed.pipe(filter((saved): saved is AgileCategory => !!saved))
      .subscribe((saved) => {
        this.modelResource.reload();
        this.notifier.success(categorySavedText(saved, category === null));
      });
  }

  protected deleteCategory(category: AgileCategory): void {
    if (this.locked()) {
      return;
    }
    this.confirm(
      {
        title: `Delete the category ${category.code}?`,
        message: `${category.name} is deleted from the questionnaire. Only a category without questions can be deleted; a category that has results stays and can be made inactive instead.`,
        confirmLabel: 'Delete category',
        keepLabel: 'Keep it',
        danger: true,
        run: () => this.api.deleteCategory(category.id),
      },
      `Category ${category.code} ${category.name} deleted.`,
    );
  }

  protected addQuestion(category: AgileCategory): void {
    this.editQuestion(null, category.id);
  }

  protected editQuestion(question: AgileQuestion | null, categoryId: number): void {
    const model = this.model();
    if (this.locked() || !model) {
      return;
    }
    this.dialog
      .open<AgileQuestion, AgileQuestionDialogData, AgileQuestionDialog>(AgileQuestionDialog, {
        data: {
          question,
          categoryId,
          categories: this.categories(),
          levels: model.levels,
          reloaded: (current) => this.modelResource.set(current),
        },
      })
      .closed.pipe(filter((saved): saved is AgileQuestion => !!saved))
      .subscribe((saved) => {
        this.modelResource.reload();
        this.notifier.success(questionSavedText(saved, question === null));
      });
  }

  protected deleteQuestion(question: AgileQuestion): void {
    if (this.locked()) {
      return;
    }
    this.confirm(
      {
        title: `Delete the question ${question.code}?`,
        message: `"${question.title}" is deleted from the questionnaire, with the wordings of the departments. A question that has answers cannot be deleted; make it inactive instead, so that earlier results stay as they are.`,
        confirmLabel: 'Delete question',
        keepLabel: 'Keep it',
        danger: true,
        run: () => this.api.deleteQuestion(question.id),
      },
      `Question ${question.code} deleted.`,
    );
  }

  protected word(question: AgileQuestion): void {
    const model = this.model();
    if (this.locked() || !model) {
      return;
    }
    this.dialog
      .open<WordingChange, AgileWordingDialogData, AgileWordingDialog>(AgileWordingDialog, {
        data: { question, levels: model.levels },
      })
      .closed.pipe(filter((change): change is WordingChange => !!change))
      .subscribe((change) => {
        this.modelResource.reload();
        this.notifier.success(wordingSavedText(question, change.department, change.removed));
      });
  }

  private confirm(data: AgileConfirmDialogData, done: string): void {
    this.dialog
      .open<boolean, AgileConfirmDialogData, AgileConfirmDialog>(AgileConfirmDialog, { data })
      .closed.pipe(filter((confirmed) => confirmed === true))
      .subscribe(() => {
        this.modelResource.reload();
        this.notifier.success(done);
      });
  }
}
