package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileCategoryView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileModelUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileModelView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileQuestionView;
import com.bbh.itss.coe.oneview.application.agile.port.in.QuestionVariantView;
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory;
import com.bbh.itss.coe.oneview.domain.agile.AgileFramework;
import com.bbh.itss.coe.oneview.domain.agile.AgilePermission;
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion;
import com.bbh.itss.coe.oneview.domain.agile.AgileReference;
import com.bbh.itss.coe.oneview.domain.agile.AgileRole;
import com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus;
import com.bbh.itss.coe.oneview.domain.agile.MaturityLevel;
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

import static org.apache.commons.lang3.StringUtils.firstNonBlank;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@RequestMapping("/api/agile")
@RequiredArgsConstructor
public class AgileModelController {

    private static final String CATEGORY = "AGILE_CATEGORY";
    private static final String QUESTION = "AGILE_QUESTION";
    private static final String WORDING = "AGILE_QUESTION_WORDING";
    private static final String QUESTIONNAIRE = " of the questionnaire of Agile COE";
    private static final String NEW_CATEGORY = "New category";
    private static final String NEW_QUESTION = "New question";

    private final AgileModelUseCase model;
    private final AgileViewer viewers;
    private final ActionRecorder actions;

    @GetMapping("/model")
    public ModelResponse model() {
        return ModelResponse.of(model.model());
    }

    @PostMapping("/categories")
    @ResponseStatus(CREATED)
    public CategoryResponse createCategory(@RequestBody CategoryRequest request) {
        Viewer viewer = viewers.current();
        return CategoryResponse.of(actions.record(
                ActionRecord.of("CREATE_AGILE_CATEGORY", CATEGORY,
                        firstNonBlank(request.name(), request.code(), NEW_CATEGORY), null),
                () -> model.createCategory(viewer, request.draft()),
                (action, saved) -> action.withResourceName(saved.category().name())
                        .done("Added as " + describe(saved.category()))));
    }

    @PutMapping("/categories/{id}")
    public CategoryResponse changeCategory(@PathVariable long id, @RequestBody CategoryRequest request) {
        Viewer viewer = viewers.current();
        AgileCategoryView current = model.category(viewer, id);
        return CategoryResponse.of(actions.record(
                ActionRecord.of("UPDATE_AGILE_CATEGORY", CATEGORY, current.category().name(), null),
                () -> model.changeCategory(viewer, id, request.version(), request.draft()),
                (action, saved) -> action.withResourceName(saved.category().name())
                        .done("Is " + describe(saved.category()))));
    }

    @DeleteMapping("/categories/{id}")
    @ResponseStatus(NO_CONTENT)
    public void deleteCategory(@PathVariable long id) {
        Viewer viewer = viewers.current();
        AgileCategoryView current = model.category(viewer, id);
        actions.record(ActionRecord.of("DELETE_AGILE_CATEGORY", CATEGORY, current.category().name(), null),
                () -> model.deleteCategory(viewer, id),
                "Removed the category " + current.category().code() + " from the questionnaire of Agile COE");
    }

    @PostMapping("/questions")
    @ResponseStatus(CREATED)
    public QuestionResponse createQuestion(@RequestBody QuestionRequest request) {
        Viewer viewer = viewers.current();
        return QuestionResponse.of(actions.record(
                ActionRecord.of("CREATE_AGILE_QUESTION", QUESTION,
                        firstNonBlank(request.title(), request.code(), NEW_QUESTION), null),
                () -> model.createQuestion(viewer, request.draft()),
                (action, saved) -> action.withResourceName(saved.question().title())
                        .done("Added as " + describe(saved.question()))));
    }

    @PutMapping("/questions/{id}")
    public QuestionResponse changeQuestion(@PathVariable long id, @RequestBody QuestionRequest request) {
        Viewer viewer = viewers.current();
        AgileQuestionView current = model.question(viewer, id);
        return QuestionResponse.of(actions.record(
                ActionRecord.of("UPDATE_AGILE_QUESTION", QUESTION, current.question().title(), null),
                () -> model.changeQuestion(viewer, id, request.version(), request.draft()),
                (action, saved) -> action.withResourceName(saved.question().title())
                        .done("Is " + describe(saved.question()))));
    }

    @DeleteMapping("/questions/{id}")
    @ResponseStatus(NO_CONTENT)
    public void deleteQuestion(@PathVariable long id) {
        Viewer viewer = viewers.current();
        AgileQuestionView current = model.question(viewer, id);
        actions.record(ActionRecord.of("DELETE_AGILE_QUESTION", QUESTION, current.question().title(), null),
                () -> model.deleteQuestion(viewer, id),
                "Removed the question " + current.question().code() + " from the questionnaire of Agile COE");
    }

    @GetMapping("/questions/{id}/variants")
    public List<VariantResponse> variants(@PathVariable long id) {
        return model.variants(viewers.current(), id).stream().map(VariantResponse::of).toList();
    }

    @PutMapping("/questions/{id}/variants/{departmentId}")
    public VariantResponse changeVariant(@PathVariable long id, @PathVariable long departmentId,
                                         @RequestBody VariantRequest request) {
        Viewer viewer = viewers.current();
        AgileQuestionView current = model.question(viewer, id);
        return VariantResponse.of(actions.record(
                ActionRecord.of("UPDATE_AGILE_QUESTION_WORDING", WORDING, current.question().title(), departmentId),
                () -> model.changeVariant(viewer, id, departmentId, request.version(), request.wording()),
                (action, saved) -> action.done("The department has its own " + ownTexts(saved.variant())
                        + " of the question " + current.question().code() + " in Agile COE")));
    }

    @DeleteMapping("/questions/{id}/variants/{departmentId}")
    @ResponseStatus(NO_CONTENT)
    public void deleteVariant(@PathVariable long id, @PathVariable long departmentId) {
        Viewer viewer = viewers.current();
        AgileQuestionView current = model.question(viewer, id);
        actions.record(
                ActionRecord.of("DELETE_AGILE_QUESTION_WORDING", WORDING, current.question().title(), departmentId),
                () -> model.deleteVariant(viewer, id, departmentId),
                "The department reads the common wording of the question " + current.question().code()
                        + " in Agile COE");
    }

    private static String describe(AgileCategory category) {
        return "category " + category.code() + " at position " + category.position() + QUESTIONNAIRE
                + asked(category.active());
    }

    private static String describe(AgileQuestion question) {
        return "question " + question.code() + " at position " + question.position() + " of its category"
                + QUESTIONNAIRE + asked(question.active());
    }

    private static String asked(boolean active) {
        return active ? "" : ", not asked for now";
    }

    private static String ownTexts(QuestionVariant variant) {
        List<String> texts = variant.ownTexts();
        return texts.size() == 1 ? texts.get(0)
                : String.join(", ", texts.subList(0, texts.size() - 1)) + " and " + texts.get(texts.size() - 1);
    }

    public record KeyResponse<K extends Enum<K>>(K key, String label) {
    }

    public record AgreementResponse(AgreementQuestion key, String text) {

        static AgreementResponse of(AgreementQuestion question) {
            return new AgreementResponse(question, question.text());
        }
    }

    public record LevelResponse(int level, String name, String label, String description) {

        static LevelResponse of(MaturityLevel level) {
            return new LevelResponse(level.level(), level.name(), level.label(), level.description());
        }
    }

    public record PermissionResponse(AgilePermission key, String label, String description) {
    }

    public record ModelResponse(List<LevelResponse> levels, List<CategoryResponse> categories,
                                List<String> respondentRoles, List<AgreementResponse> agreements,
                                List<String> pillars, List<KeyResponse<AgileFramework>> frameworks,
                                List<KeyResponse<AssessmentStatus>> statuses, List<KeyResponse<AgileRole>> roles,
                                List<PermissionResponse> permissions) {

        static ModelResponse of(AgileModelView view) {
            return new ModelResponse(AgileReference.LEVELS.stream().map(LevelResponse::of).toList(),
                    view.categories().stream().map(CategoryResponse::of).toList(),
                    AgileReference.RESPONDENT_ROLES,
                    Arrays.stream(AgreementQuestion.values()).map(AgreementResponse::of).toList(),
                    view.pillars(),
                    Arrays.stream(AgileFramework.values())
                            .map(framework -> new KeyResponse<>(framework, framework.label())).toList(),
                    Arrays.stream(AssessmentStatus.values())
                            .map(status -> new KeyResponse<>(status, status.label())).toList(),
                    Arrays.stream(AgileRole.values()).map(role -> new KeyResponse<>(role, role.label())).toList(),
                    Arrays.stream(AgilePermission.values())
                            .map(permission -> new PermissionResponse(permission, permission.label(),
                                    permission.description()))
                            .toList());
        }
    }

    public record CategoryRequest(String code, String name, String description, Integer position, Boolean active,
                                  Long version) {

        AgileCategory.Draft draft() {
            return new AgileCategory.Draft(code, name, description, position, active);
        }
    }

    public record CategoryResponse(long id, String code, String name, String description, int position,
                                   boolean active, long version, List<QuestionResponse> questions) {

        static CategoryResponse of(AgileCategoryView view) {
            AgileCategory category = view.category();
            return new CategoryResponse(category.id(), category.code(), category.name(), category.description(),
                    category.position(), category.active(), category.version(),
                    view.questions().stream().map(QuestionResponse::of).toList());
        }
    }

    public record QuestionRequest(Long categoryId, String code, String title, String shortTitle, String help,
                                  List<String> levels, String recommendation, Boolean teamControlled,
                                  Integer position, Boolean active, Long version) {

        AgileQuestion.Draft draft() {
            return new AgileQuestion.Draft(categoryId, code, title, shortTitle, help, levels, recommendation,
                    teamControlled, position, active);
        }
    }

    public record QuestionResponse(long id, long categoryId, String code, String title, String shortTitle,
                                   String help, List<String> levels, String recommendation, boolean teamControlled,
                                   int position, boolean active, int variants, long version) {

        static QuestionResponse of(AgileQuestionView view) {
            AgileQuestion question = view.question();
            return new QuestionResponse(question.id(), question.categoryId(), question.code(), question.title(),
                    question.shortTitle(), question.help(), question.levels(), question.recommendation(),
                    question.teamControlled(), question.position(), question.active(), view.variants(),
                    question.version());
        }
    }

    public record VariantRequest(String title, String help, List<String> levels, Long version) {

        QuestionVariant.Wording wording() {
            return new QuestionVariant.Wording(title, help, levels);
        }
    }

    public record VariantResponse(long questionId, long departmentId, String departmentName, String title,
                                  String help, List<String> levels, Long version) {

        static VariantResponse of(QuestionVariantView view) {
            QuestionVariant variant = view.variant();
            return new VariantResponse(variant.questionId(), variant.departmentId(), view.departmentName(),
                    variant.title(), variant.help(), variant.levels(), variant.version());
        }
    }
}
