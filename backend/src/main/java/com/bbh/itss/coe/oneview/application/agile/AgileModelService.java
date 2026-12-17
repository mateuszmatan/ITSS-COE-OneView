package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileCategoryView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileModelUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileModelView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileQuestionView;
import com.bbh.itss.coe.oneview.application.agile.port.in.QuestionVariantView;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory;
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion;
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant;
import com.bbh.itss.coe.oneview.domain.agile.Questionnaire;
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireCategory;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import com.bbh.itss.coe.oneview.domain.catalog.Department;

import java.util.List;
import java.util.Map;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static java.lang.String.CASE_INSENSITIVE_ORDER;
import static java.util.Comparator.comparing;
import static java.util.Comparator.nullsLast;
import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

@UseCase
public class AgileModelService implements AgileModelUseCase {

    private final AgileModelRepositoryPort model;
    private final DepartmentRepositoryPort departments;
    private final AgileDirectory directory;

    public AgileModelService(AgileModelRepositoryPort model, AgileRepositoryPort repository,
                             AgileAccessRepositoryPort roles, AssessmentLookupPort assessments,
                             ProductRepositoryPort products, DepartmentRepositoryPort departments) {
        this.model = model;
        this.departments = departments;
        this.directory = new AgileDirectory(repository, roles, assessments, products, departments);
    }

    @Override
    @ReadOnly
    public AgileModelView model() {
        Map<Long, Long> variants = variantsPerQuestion();
        return new AgileModelView(Questionnaire.of(model.findCategories(), model.findQuestions()).categories()
                .stream().map(entry -> view(entry, variants)).toList(), directory.pillars());
    }

    @Override
    @ReadOnly
    public Questionnaire questionnaire(Long departmentId) {
        Questionnaire asked = Questionnaire.of(model.findCategories(), model.findQuestions()).active();
        return departmentId == null ? asked
                : asked.forDepartment(departmentId, model.findVariantsOfDepartment(departmentId));
    }

    @Override
    @ReadOnly
    public AgileCategoryView category(Viewer viewer, long id) {
        directory.access(viewer).requireConfigure();
        return view(storedCategory(id));
    }

    @Override
    public AgileCategoryView createCategory(Viewer viewer, AgileCategory.Draft draft) {
        directory.access(viewer).requireConfigure();
        return new AgileCategoryView(model.saveCategory(AgileCategory.create(draft, model.findCategories())),
                List.of());
    }

    @Override
    public AgileCategoryView changeCategory(Viewer viewer, long id, Long version, AgileCategory.Draft draft) {
        directory.access(viewer).requireConfigure();
        return view(model.saveCategory(storedCategory(id).change(version, draft, model.findCategories())));
    }

    @Override
    public void deleteCategory(Viewer viewer, long id) {
        directory.access(viewer).requireConfigure();
        AgileCategory category = storedCategory(id);
        if (model.findQuestions().stream().anyMatch(question -> category.id().equals(question.categoryId()))) {
            throw new IllegalStateException(AgileCategory.HAS_QUESTIONS);
        }
        if (model.categoryHasResults(id)) {
            throw new IllegalStateException(AgileCategory.HAS_RESULTS);
        }
        model.deleteCategory(id);
    }

    @Override
    @ReadOnly
    public AgileQuestionView question(Viewer viewer, long id) {
        directory.access(viewer).requireConfigure();
        return view(storedQuestion(id));
    }

    @Override
    public AgileQuestionView createQuestion(Viewer viewer, AgileQuestion.Draft draft) {
        directory.access(viewer).requireConfigure();
        return new AgileQuestionView(model.saveQuestion(
                AgileQuestion.create(draft, model.findCategories(), model.findQuestions())), 0);
    }

    @Override
    public AgileQuestionView changeQuestion(Viewer viewer, long id, Long version, AgileQuestion.Draft draft) {
        directory.access(viewer).requireConfigure();
        return view(model.saveQuestion(
                storedQuestion(id).change(version, draft, model.findCategories(), model.findQuestions())));
    }

    @Override
    public void deleteQuestion(Viewer viewer, long id) {
        directory.access(viewer).requireConfigure();
        storedQuestion(id);
        if (model.questionHasAnswers(id)) {
            throw new IllegalStateException(AgileQuestion.HAS_ANSWERS);
        }
        model.deleteQuestion(id);
    }

    @Override
    @ReadOnly
    public List<QuestionVariantView> variants(Viewer viewer, long questionId) {
        directory.access(viewer).requireConfigure();
        storedQuestion(questionId);
        Map<Long, String> names = departments.findAll().stream().collect(toMap(Department::id, Department::name));
        return model.findVariantsOfQuestion(questionId).stream()
                .map(variant -> new QuestionVariantView(variant, names.get(variant.departmentId())))
                .sorted(comparing(QuestionVariantView::departmentName, nullsLast(CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    @Override
    public QuestionVariantView changeVariant(Viewer viewer, long questionId, long departmentId, Long version,
                                             QuestionVariant.Wording wording) {
        directory.access(viewer).requireConfigure();
        storedQuestion(questionId);
        Department department = directory.department(departmentId);
        QuestionVariant current = model.loadVariant(questionId, departmentId)
                .orElse(QuestionVariant.none(questionId, departmentId));
        return new QuestionVariantView(model.saveVariant(current.change(version, wording)), department.name());
    }

    @Override
    public void deleteVariant(Viewer viewer, long questionId, long departmentId) {
        directory.access(viewer).requireConfigure();
        storedQuestion(questionId);
        directory.department(departmentId);
        model.deleteVariant(questionId, departmentId);
    }

    private AgileCategory storedCategory(long id) {
        return model.loadCategory(id).orElseThrow(() -> notFound("Category", id));
    }

    private AgileQuestion storedQuestion(long id) {
        return model.loadQuestion(id).orElseThrow(() -> notFound("Question", id));
    }

    private Map<Long, Long> variantsPerQuestion() {
        return model.findVariants().stream().collect(groupingBy(QuestionVariant::questionId, counting()));
    }

    private AgileCategoryView view(AgileCategory category) {
        Map<Long, Long> variants = variantsPerQuestion();
        return new AgileCategoryView(category, model.findQuestions().stream()
                .filter(question -> category.id().equals(question.categoryId()))
                .sorted(AgileQuestion.BY_POSITION)
                .map(question -> view(question, variants))
                .toList());
    }

    private AgileQuestionView view(AgileQuestion question) {
        return new AgileQuestionView(question, model.findVariantsOfQuestion(question.id()).size());
    }

    private static AgileCategoryView view(QuestionnaireCategory entry, Map<Long, Long> variants) {
        return new AgileCategoryView(entry.category(),
                entry.questions().stream().map(question -> view(question, variants)).toList());
    }

    private static AgileQuestionView view(AgileQuestion question, Map<Long, Long> variants) {
        return new AgileQuestionView(question, Math.toIntExact(variants.getOrDefault(question.id(), 0L)));
    }
}
