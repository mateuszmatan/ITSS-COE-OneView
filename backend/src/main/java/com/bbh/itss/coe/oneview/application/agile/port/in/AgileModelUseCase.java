package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileCategory;
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion;
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant;
import com.bbh.itss.coe.oneview.domain.agile.Questionnaire;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.util.List;

public interface AgileModelUseCase {

    AgileModelView model();

    Questionnaire questionnaire(Long departmentId);

    AgileCategoryView category(Viewer viewer, long id);

    AgileCategoryView createCategory(Viewer viewer, AgileCategory.Draft draft);

    AgileCategoryView changeCategory(Viewer viewer, long id, Long version, AgileCategory.Draft draft);

    void deleteCategory(Viewer viewer, long id);

    AgileQuestionView question(Viewer viewer, long id);

    AgileQuestionView createQuestion(Viewer viewer, AgileQuestion.Draft draft);

    AgileQuestionView changeQuestion(Viewer viewer, long id, Long version, AgileQuestion.Draft draft);

    void deleteQuestion(Viewer viewer, long id);

    List<QuestionVariantView> variants(Viewer viewer, long questionId);

    QuestionVariantView changeVariant(Viewer viewer, long questionId, long departmentId, Long version,
                                      QuestionVariant.Wording wording);

    void deleteVariant(Viewer viewer, long questionId, long departmentId);
}
