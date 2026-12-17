package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.AgileCategory;
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion;
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant;

import java.util.List;
import java.util.Optional;

public interface AgileModelRepositoryPort {

    List<AgileCategory> findCategories();

    Optional<AgileCategory> loadCategory(long id);

    AgileCategory saveCategory(AgileCategory category);

    void deleteCategory(long id);

    boolean categoryHasResults(long id);

    List<AgileQuestion> findQuestions();

    Optional<AgileQuestion> loadQuestion(long id);

    AgileQuestion saveQuestion(AgileQuestion question);

    void deleteQuestion(long id);

    boolean questionHasAnswers(long id);

    List<QuestionVariant> findVariants();

    List<QuestionVariant> findVariantsOfQuestion(long questionId);

    List<QuestionVariant> findVariantsOfDepartment(long departmentId);

    Optional<QuestionVariant> loadVariant(long questionId, long departmentId);

    QuestionVariant saveVariant(QuestionVariant variant);

    void deleteVariant(long questionId, long departmentId);
}
