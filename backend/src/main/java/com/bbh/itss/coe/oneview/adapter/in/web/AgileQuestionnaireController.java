package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.adapter.in.web.AgileModelController.AgreementResponse;
import com.bbh.itss.coe.oneview.adapter.in.web.AgileModelController.LevelResponse;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDeliveryUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileQuestionnaireUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.MyQuestionnaireView;
import com.bbh.itss.coe.oneview.application.agile.port.in.QuestionnaireView;
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion;
import com.bbh.itss.coe.oneview.domain.agile.AgileReference;
import com.bbh.itss.coe.oneview.domain.agile.Agreement;
import com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion;
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireCategory;
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState;
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireSubmission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.springframework.http.HttpStatus.CREATED;

@RestController
@RequestMapping("/api/agile")
@RequiredArgsConstructor
public class AgileQuestionnaireController {

    private final AgileQuestionnaireUseCase questionnaires;
    private final AgileViewer viewers;
    private final AgileDeliveryUseCase deliveries;

    @GetMapping("/questionnaires/mine")
    public List<MyQuestionnaireResponse> mine() {
        return questionnaires.mine(viewers.current()).stream().map(MyQuestionnaireResponse::of).toList();
    }

    @GetMapping("/questionnaires/{token}")
    public QuestionnaireResponse questionnaire(@PathVariable String token) {
        return QuestionnaireResponse.of(questionnaires.questionnaire(token));
    }

    @PostMapping("/questionnaires/{token}/responses")
    @ResponseStatus(CREATED)
    public SubmittedResponse submit(@PathVariable String token, @RequestBody SubmissionRequest request) {
        deliveries.deliver(questionnaires.submit(token, request.submission()));
        return new SubmittedResponse(QuestionnaireState.COMPLETED);
    }

    @GetMapping("/products/{productId}/questionnaire")
    public QuestionnaireResponse preview(@PathVariable long productId) {
        return QuestionnaireResponse.of(questionnaires.preview(viewers.current(), productId));
    }

    public record MyQuestionnaireResponse(String token, long productId, String productName, String teamName,
                                          String departmentName, LocalDate dueOn) {

        static MyQuestionnaireResponse of(MyQuestionnaireView view) {
            return new MyQuestionnaireResponse(view.token(), view.productId(), view.productName(), view.teamName(),
                    view.departmentName(), view.dueOn());
        }
    }

    public record QuestionnaireProductResponse(String name, String teamName, String departmentName, String pillar) {
    }

    public record QuestionResponse(long questionId, String code, String title, String help, List<String> levels) {

        static QuestionResponse of(AgileQuestion question) {
            return new QuestionResponse(question.id(), question.code(), question.title(), question.help(),
                    question.levels());
        }
    }

    public record CategoryResponse(long categoryId, String code, String name, String description,
                                   List<QuestionResponse> questions) {

        static CategoryResponse of(QuestionnaireCategory entry) {
            return new CategoryResponse(entry.category().id(), entry.category().code(), entry.category().name(),
                    entry.category().description(), entry.questions().stream().map(QuestionResponse::of).toList());
        }
    }

    public record QuestionnaireResponse(String token, QuestionnaireState state, QuestionnaireProductResponse product,
                                        LocalDate dueOn, List<String> respondentRoles,
                                        List<AgreementResponse> agreements, List<LevelResponse> levels,
                                        List<CategoryResponse> categories) {

        static QuestionnaireResponse of(QuestionnaireView view) {
            return new QuestionnaireResponse(view.token(), view.state(),
                    new QuestionnaireProductResponse(view.productName(), view.teamName(), view.departmentName(),
                            view.pillar()),
                    view.dueOn(), AgileReference.RESPONDENT_ROLES,
                    Arrays.stream(AgreementQuestion.values()).map(AgreementResponse::of).toList(),
                    AgileReference.LEVELS.stream().map(LevelResponse::of).toList(),
                    view.questionnaire().categories().stream().map(CategoryResponse::of).toList());
        }
    }

    public record AnswerRequest(Long questionId, Integer level) {
    }

    public record CommentRequest(Long categoryId, String text) {
    }

    public record SubmissionRequest(List<String> roles, String organization,
                                    Map<AgreementQuestion, Agreement> agreements, String contact,
                                    Integer satisfaction, String supportNeeds, List<AnswerRequest> answers,
                                    List<CommentRequest> comments) {

        QuestionnaireSubmission submission() {
            return new QuestionnaireSubmission(roles, organization, agreements, contact, satisfaction, supportNeeds,
                    emptyIfNull(answers).stream()
                            .map(answer -> answer == null ? null
                                    : new QuestionnaireSubmission.Answer(answer.questionId(), answer.level()))
                            .toList(),
                    emptyIfNull(comments).stream()
                            .map(comment -> comment == null ? null
                                    : new QuestionnaireSubmission.Comment(comment.categoryId(), comment.text()))
                            .toList());
        }
    }

    public record SubmittedResponse(QuestionnaireState state) {
    }
}
