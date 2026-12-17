package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.in.web.AgileQuestionnaireController.AnswerRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileQuestionnaireController.CommentRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileQuestionnaireController.SubmissionRequest
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDeliveryUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileQuestionnaireUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.MyQuestionnaireView
import com.bbh.itss.coe.oneview.application.agile.port.in.QuestionnaireView
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion
import com.bbh.itss.coe.oneview.domain.agile.AgileReference
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification
import com.bbh.itss.coe.oneview.domain.agile.Questionnaire
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireSubmission
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireSubmission.Answer
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireSubmission.Comment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import groovy.json.JsonSlurper
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.bind.annotation.ResponseStatus
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.ORGANIZATION_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.SHARE_DETAILS
import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.TEAM_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.NOT_SURE
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.NO
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.YES
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.OPEN
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.PREVIEW

class AgileQuestionnaireControllerSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final String TOKEN = 'k3J9xQ2mZpL7vR4tN8wY1aB5cD6eF0gH-_iJkLmNoPq'
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final List<String> LEVELS = ['Not at all', 'Rarely', 'Sometimes', 'Mostly', 'Always']
    static final Questionnaire ASKED = Questionnaire.of(
            [new AgileCategory(1L, 'VD', 'Value Delivery', 'How value reaches the customer', 1, true, 0L)],
            [new AgileQuestion(10L, 1L, 'Q10', 'Custody wording', 'Goals', 'Think of the last quarter', LEVELS,
                    'Set goals', true, 1, true, 0L)])

    static final OutgoingNotification REACHED = new OutgoingNotification(null, null, [])

    AgileQuestionnaireUseCase questionnaires = Mock()
    AgileDeliveryUseCase deliveries = Mock()
    CurrentUserProvider users = Stub() {
        getCurrentUser() >> UserProfile.defaultAdmin()
    }
    def request = new MockHttpServletRequest()
    def controller = new AgileQuestionnaireController(questionnaires, new AgileViewer(users, request), deliveries)

    def "my questionnaires are the open invitations of the person viewed"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)
        questionnaires.mine(VIEWED) >> [new MyQuestionnaireView(TOKEN, 1L, 'Ledger', 'Ledger Squad', 'Custody',
                LocalDate.parse('2026-12-29'))]

        expect:
        json(controller.mine()) == [[token         : TOKEN, productId: 1, productName: 'Ledger', teamName: 'Ledger Squad',
                                     departmentName: 'Custody', dueOn: '2026-12-29']]
    }

    def "a personal link answers with the questionnaire of the product and everything the page asks with it"() {
        given:
        questionnaires.questionnaire(TOKEN) >> new QuestionnaireView(TOKEN, OPEN, 'Ledger', 'Ledger Squad', 'Custody',
                'IT Shared Services', LocalDate.parse('2026-12-29'), ASKED)

        when:
        def answer = json(controller.questionnaire(TOKEN))

        then:
        answer.keySet() == ['token', 'state', 'product', 'dueOn', 'respondentRoles', 'agreements', 'levels',
                            'categories'] as Set
        answer.token == TOKEN
        answer.state == 'OPEN'
        answer.product == [name: 'Ledger', teamName: 'Ledger Squad', departmentName: 'Custody',
                           pillar: 'IT Shared Services']
        answer.dueOn == '2026-12-29'
        answer.respondentRoles == AgileReference.RESPONDENT_ROLES
        answer.respondentRoles.size() == 12
        answer.agreements == [
                [key: 'TEAM_RESULTS', text: "I'd like to see the results of assessment for my team"],
                [key: 'ORGANIZATION_RESULTS', text: "I'd like to see the results of assessment for the whole organization"],
                [key: 'SHARE_DETAILS', text: "I'd like to share more details about my team's way of working"]]
        answer.levels*.level == [0, 1, 2, 3, 4]
        answer.levels*.label == ['Non-existent', 'Just started', 'Defined', 'Maturing', 'Seasoned']
        answer.levels*.name == AgileReference.LEVELS*.name()
        answer.levels.every { it.keySet() == ['level', 'name', 'label', 'description'] as Set }
        answer.categories == [[categoryId : 1, code: 'VD', name: 'Value Delivery',
                               description: 'How value reaches the customer',
                               questions  : [[questionId: 10, code: 'Q10', title: 'Custody wording',
                                              help      : 'Think of the last quarter', levels: LEVELS]]]]
    }

    def "the preview of a product has no token and is read as the person viewed"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)
        questionnaires.preview(VIEWED, 1L) >> new QuestionnaireView(null, PREVIEW, 'Ledger', null, null, null, null,
                ASKED)

        when:
        def answer = json(controller.preview(1L))

        then:
        answer.token == null
        answer.state == 'PREVIEW'
        answer.product == [name: 'Ledger', teamName: null, departmentName: null, pillar: null]
        answer.dueOn == null
        answer.categories*.code == ['VD']
    }

    def "a response is handed on as the respondent sent it and answered as completed"() {
        given:
        def sent = new SubmissionRequest(['Developer'], 'Custody IT',
                [(TEAM_RESULTS): YES, (ORGANIZATION_RESULTS): NO, (SHARE_DETAILS): NOT_SURE], null, 4,
                'More time for refinement', [new AnswerRequest(10L, 3), new AnswerRequest(11L, null), null],
                [new CommentRequest(1L, 'Clear goals'), null])

        when:
        def answer = controller.submit(TOKEN, sent)

        then:
        1 * questionnaires.submit(TOKEN, new QuestionnaireSubmission(['Developer'], 'Custody IT',
                [(TEAM_RESULTS): YES, (ORGANIZATION_RESULTS): NO, (SHARE_DETAILS): NOT_SURE], null, 4,
                'More time for refinement', [new Answer(10L, 3), new Answer(11L, null)],
                [new Comment(1L, 'Clear goals')])) >> [REACHED]

        then:
        1 * deliveries.deliver([REACHED])
        json(answer) == [state: 'COMPLETED']
        AgileQuestionnaireController.methods.find { it.name == 'submit' }.getAnnotation(ResponseStatus).value() ==
                HttpStatus.CREATED
    }

    def "a response without answers and comments hands on empty lists"() {
        when:
        controller.submit(TOKEN, new SubmissionRequest(null, null, null, null, null, null, null, null))

        then:
        1 * questionnaires.submit(TOKEN, { QuestionnaireSubmission submission ->
            submission.answers() == [] && submission.comments() == [] && submission.roles() == [] &&
                    submission.agreements() == [:]
        })
    }

    def "answering takes only the token and the answers and writes nothing to the action history"() {
        expect:
        AgileQuestionnaireController.declaredFields*.type.findAll { it == ActionRecorder } == []
        AgileQuestionnaireController.getMethod('submit', String, SubmissionRequest).parameterTypes as List ==
                [String, SubmissionRequest]
    }

    def "the response is read from the JSON the questionnaire page sends"() {
        given:
        def mapper = JsonMapper.builder().build()

        expect:
        mapper.readValue('''{"roles": ["Developer", "Tester"], "organization": null,
            "agreements": {"TEAM_RESULTS": "YES", "ORGANIZATION_RESULTS": "NO", "SHARE_DETAILS": "NOT_SURE"},
            "contact": "anna@bbh.com", "satisfaction": 4, "supportNeeds": "Pairing",
            "answers": [{"questionId": 10, "level": 3}, {"questionId": 11, "level": null}],
            "comments": [{"categoryId": 1, "text": "Clear goals"}]}''', SubmissionRequest) ==
                new SubmissionRequest(['Developer', 'Tester'], null,
                        [(TEAM_RESULTS): YES, (ORGANIZATION_RESULTS): NO, (SHARE_DETAILS): NOT_SURE], 'anna@bbh.com',
                        4, 'Pairing', [new AnswerRequest(10L, 3), new AnswerRequest(11L, null)],
                        [new CommentRequest(1L, 'Clear goals')])
    }

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
