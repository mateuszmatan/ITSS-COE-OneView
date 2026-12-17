package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory;
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion;
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

import static com.bbh.itss.coe.oneview.adapter.out.persistence.AuditedEntity.current;

@Component
@RequiredArgsConstructor
class AgileModelPersistenceAdapter implements AgileModelRepositoryPort {

    private final AgileCategoryJpaRepository categories;
    private final AgileQuestionJpaRepository questions;
    private final AgileQuestionVariantJpaRepository variants;

    @Override
    public List<AgileCategory> findCategories() {
        return categories.findAllByOrderByPositionAscIdAsc().stream().map(AgileCategoryEntity::toDomain).toList();
    }

    @Override
    public Optional<AgileCategory> loadCategory(long id) {
        return categories.findById(id).map(AgileCategoryEntity::toDomain);
    }

    @Override
    public AgileCategory saveCategory(AgileCategory category) {
        AgileCategoryEntity entity = category.id() == null ? AgileCategoryEntity.create()
                : current(categories.findById(category.id()), category.version());
        entity.apply(category);
        return categories.saveAndFlush(entity).toDomain();
    }

    @Override
    public void deleteCategory(long id) {
        categories.findById(id).ifPresent(categories::delete);
    }

    @Override
    public boolean categoryHasResults(long id) {
        return categories.countResults(id) + categories.countComments(id) > 0;
    }

    @Override
    public List<AgileQuestion> findQuestions() {
        return questions.findAllByOrderByPositionAscIdAsc().stream().map(AgileQuestionEntity::toDomain).toList();
    }

    @Override
    public Optional<AgileQuestion> loadQuestion(long id) {
        return questions.findById(id).map(AgileQuestionEntity::toDomain);
    }

    @Override
    public AgileQuestion saveQuestion(AgileQuestion question) {
        AgileQuestionEntity entity = question.id() == null ? AgileQuestionEntity.create()
                : current(questions.findById(question.id()), question.version());
        entity.apply(question);
        return questions.saveAndFlush(entity).toDomain();
    }

    @Override
    public void deleteQuestion(long id) {
        variants.deleteAll(variants.findByQuestionIdOrderById(id));
        questions.findById(id).ifPresent(questions::delete);
    }

    @Override
    public boolean questionHasAnswers(long id) {
        return questions.countAnswers(id) > 0;
    }

    @Override
    public List<QuestionVariant> findVariants() {
        return variants.findAll().stream().map(AgileQuestionVariantEntity::toDomain).toList();
    }

    @Override
    public List<QuestionVariant> findVariantsOfQuestion(long questionId) {
        return variants.findByQuestionIdOrderById(questionId).stream().map(AgileQuestionVariantEntity::toDomain)
                .toList();
    }

    @Override
    public List<QuestionVariant> findVariantsOfDepartment(long departmentId) {
        return variants.findByDepartmentIdOrderById(departmentId).stream().map(AgileQuestionVariantEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<QuestionVariant> loadVariant(long questionId, long departmentId) {
        return variants.findByQuestionIdAndDepartmentId(questionId, departmentId)
                .map(AgileQuestionVariantEntity::toDomain);
    }

    @Override
    public QuestionVariant saveVariant(QuestionVariant variant) {
        AgileQuestionVariantEntity entity = variants
                .findByQuestionIdAndDepartmentId(variant.questionId(), variant.departmentId())
                .orElseGet(() -> new AgileQuestionVariantEntity(variant.questionId(), variant.departmentId()));
        entity.requireVersion(variant.version());
        entity.apply(variant);
        return variants.saveAndFlush(entity).toDomain();
    }

    @Override
    public void deleteVariant(long questionId, long departmentId) {
        variants.findByQuestionIdAndDepartmentId(questionId, departmentId).ifPresent(variants::delete);
    }
}
