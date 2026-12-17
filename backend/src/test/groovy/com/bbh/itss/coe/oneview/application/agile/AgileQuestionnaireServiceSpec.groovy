package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationDeliveryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory
import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStage
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.Participant
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireSubmission
import com.bbh.itss.coe.oneview.domain.agile.ResponseAnswer
import com.bbh.itss.coe.oneview.domain.agile.ResponseComment
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.SCRUM
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.NOT_SURE
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.NO
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.YES
import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.ORGANIZATION_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.SHARE_DETAILS
import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.TEAM_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.THRESHOLD_REACHED
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.CLOSED
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.OPEN
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.PREVIEW

class AgileQuestionnaireServiceSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final LocalDate TODAY = LocalDate.parse('2026-12-16')
    static final Viewer OWNER = new Viewer('owner@bbh.com', 'owner@bbh.com', false)
    static final Viewer ANNA = new Viewer('anna@bbh.com', 'anna@bbh.com', false)
    static final Viewer STRANGER = new Viewer('stranger@bbh.com', 'stranger@bbh.com', false)
    static final ProductSummary LEDGER = new ProductSummary(1L, 'LEDGER', 'Ledger', null, null, 3L, 'Custody', null,
            null)
    static final ProductSummary ARCHIVE = new ProductSummary(2L, 'ARCH', 'Archive', null, null, null, null, null, null)
    static final AgileCategory DELIVERY = new AgileCategory(1L, 'VD', 'Value Delivery', null, 1, true, 0L)
    static final AgileCategory RETIRED = new AgileCategory(2L, 'OLD', 'Retired', null, 2, false, 0L)
    static final List<AgileQuestion> QUESTIONS = [question(10L, 1L, 'Q10', 1, true), question(11L, 1L, 'Q11', 2, true),
                                                  question(12L, 1L, 'Q12', 3, false), question(20L, 2L, 'Q20', 1, true)]
    static final Map AGREEMENTS = [(TEAM_RESULTS): YES, (ORGANIZATION_RESULTS): NO, (SHARE_DETAILS): NOT_SURE]
    static final QuestionnaireSubmission ANSWERED = new QuestionnaireSubmission(['Developer'], 'Custody IT', AGREEMENTS,
            null, 4, 'More time for refinement', [new QuestionnaireSubmission.Answer(10L, 3),
                                                  new QuestionnaireSubmission.Answer(11L, null)],
            [new QuestionnaireSubmission.Comment(1L, 'Clear goals')])

    def store = new AssessmentStore()
    NotificationDeliveryPort delivery = Mock()
    AgileModelRepositoryPort model = Stub() {
        findCategories() >> [RETIRED, DELIVERY]
        findQuestions() >> QUESTIONS
        findVariantsOfDepartment(3L) >> [new QuestionVariant(11L, 3L, 'Custody wording', 'Custody help',
                [null, 'Custody rarely'], 0L)]
    }
    AgileRepositoryPort repository = Stub() {
        loadSettings() >> Optional.of(AgileSettings.INITIAL)
        loadProfile(1L) >> Optional.of(new AgileProfile(1L, true, 'Ledger Squad', SCRUM, null, null, 0L, null))
        loadProfile(2L) >> Optional.of(new AgileProfile(2L, true, null, null, null, null, 0L, null))
        loadDepartment(3L) >> Optional.of(new AgileDepartment(3L, 'IT Shared Services', 0L))
    }
    AgileAccessRepositoryPort roles = Stub() {
        findAssignments() >> [new RoleAssignment(1L, OWNER.email(), SYSTEM_OWNER, null, null, 1L, 0L)]
        findAssignmentsOf(OWNER.email()) >> [new RoleAssignment(1L, OWNER.email(), SYSTEM_OWNER, null, null, 1L, 0L)]
        findAssignmentsOf(_) >> []
        loadMatrix() >> PermissionMatrix.DEFAULT
    }
    ProductRepositoryPort products = Stub() {
        summaries() >> [LEDGER, ARCHIVE]
    }
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC)
    def service = new AgileQuestionnaireService(store, store, model, repository, roles, store, products,
            Stub(DepartmentRepositoryPort), clock)
    def deliveries = new AgileDeliveryService(store, delivery, repository, roles, store, products, Stub(DepartmentRepositoryPort), clock)

    def setup() {
        delivery.deliver(*_) >> DeliveryReceipt.recorded()
    }

    def "a personal link opens the questionnaire of the product in the wording of its department"() {
        given:
        def running = store.add(assessment(1L, IN_PROGRESS))
        store.invite(running.id(), 'anna@bbh.com')

        when:
        def view = service.questionnaire('token-anna@bbh.com')

        then:
        view.token() == 'token-anna@bbh.com'
        view.state() == OPEN
        view.productName() == 'Ledger'
        view.teamName() == 'Ledger Squad'
        view.departmentName() == 'Custody'
        view.pillar() == 'IT Shared Services'
        view.dueOn() == TODAY.plusDays(10)
        view.questionnaire().categories()*.category()*.code() == ['VD']
        view.questionnaire().questions()*.code() == ['Q10', 'Q11']
        view.questionnaire().questions()[1].title() == 'Custody wording'
        view.questionnaire().questions()[1].help() == 'Custody help'
        view.questionnaire().questions()[1].levels()[0..1] == ['Not at all', 'Custody rarely']
    }

    def "the questionnaire of a product without department has the common wording"() {
        given:
        def running = store.add(assessment(2L, IN_PROGRESS))
        store.invite(running.id(), 'anna@bbh.com')

        when:
        def view = service.questionnaire('token-anna@bbh.com')

        then:
        view.teamName() == null
        view.departmentName() == null
        view.pillar() == null
        view.questionnaire().questions()*.title() == ['Question Q10', 'Question Q11']
    }

    def "the link of an assessment in stage #stage is #state"() {
        given:
        def assessment = store.add(assessment(1L, stage))
        store.invite(assessment.id(), 'anna@bbh.com', completedOn)

        expect:
        service.questionnaire('token-anna@bbh.com').state() == state

        where:
        stage            | completedOn || state
        IN_PROGRESS      | null        || OPEN
        IN_PROGRESS      | TODAY       || com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.COMPLETED
        REPORT_REQUESTED | null        || CLOSED
        REPORT_REQUESTED | TODAY       || com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.COMPLETED
        COMPLETED        | null        || CLOSED
        AssessmentStage.CANCELLED | null || CLOSED
    }

    def "an unknown link is not found and tells the person what to do"() {
        when:
        service.questionnaire('nobody')

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == 'This questionnaire link is not known. Open the personal link of your invitation or ask ' +
                'for a new one.'
    }

    def "the preview shows what the team of a product is asked, without a token"() {
        given:
        store.add(assessment(1L, IN_PROGRESS))

        when:
        def preview = service.preview(OWNER, 1L)

        then:
        preview.token() == null
        preview.state() == PREVIEW
        preview.dueOn() == TODAY.plusDays(10)
        preview.questionnaire().questions()[1].title() == 'Custody wording'
    }

    def "the preview of a product without a running assessment has no due day"() {
        given:
        store.add(assessment(1L, REQUESTED))

        expect:
        service.preview(OWNER, 1L).dueOn() == null
    }

    def "the preview is for people who may view the product"() {
        when:
        service.preview(STRANGER, 1L)

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You do not have access to this product. You need the permission View product.'
    }

    def "my questionnaires are the open invitations of running assessments, the earliest due first"() {
        given:
        def later = store.add(assessment(1L, IN_PROGRESS).withDueOn(TODAY.plusDays(20)))
        def sooner = store.add(assessment(2L, IN_PROGRESS).withDueOn(TODAY.plusDays(5)))
        def closed = store.add(assessment(1L, REPORT_REQUESTED).withRequestedAt(NOW.minusSeconds(90_000)))
        def answered = store.add(assessment(2L, COMPLETED).withRequestedAt(NOW.minusSeconds(90_000)))
        store.saveParticipant(participant(later.id(), 'Anna@bbh.com', 'later', null))
        store.saveParticipant(participant(sooner.id(), 'anna@bbh.com', 'sooner', null))
        store.saveParticipant(participant(closed.id(), 'anna@bbh.com', 'closed', null))
        store.saveParticipant(participant(answered.id(), 'anna@bbh.com', 'answered', TODAY))
        store.saveParticipant(participant(later.id(), 'jan@bbh.com', 'jan', null))

        when:
        def mine = service.mine(new Viewer('ANNA@bbh.com', 'Anna', false))

        then:
        mine*.token() == ['sooner', 'later']
        mine[0].productId() == 2L
        mine[0].productName() == 'Archive'
        mine[0].dueOn() == TODAY.plusDays(5)
        mine[1].teamName() == 'Ledger Squad'
        mine[1].departmentName() == 'Custody'
    }

    def "a response is stored anonymously and the person is marked as having responded today"() {
        given:
        def running = store.add(assessment(1L, IN_PROGRESS))
        def anna = store.invite(running.id(), 'anna@bbh.com')
        store.invite(running.id(), 'jan@bbh.com')
        store.invite(running.id(), 'eva@bbh.com')

        when:
        service.submit('token-anna@bbh.com', ANSWERED)

        then:
        store.participants[anna.id()].completedOn() == TODAY
        store.responses.size() == 1
        def response = store.responses.values().first()
        response.id() > 0
        response.assessmentId() == running.id()
        response.answers() == [new ResponseAnswer(10L, 3), new ResponseAnswer(11L, null)]
        response.comments() == [new ResponseComment(1L, 'Clear goals')]
        response.satisfaction() == 4
        !response.toString().contains('anna')
        !response.toString().contains('token')
        store.notifications.isEmpty()
        0 * delivery.deliver(*_)
    }

    def "a response locks its assessment before it reads the stage, so it is refused once the report request closed it"() {
        given:
        def running = store.add(assessment(1L, IN_PROGRESS))
        def anna = store.invite(running.id(), 'anna@bbh.com')
        store.calls.clear()

        when:
        service.submit('token-anna@bbh.com', ANSWERED)

        then:
        store.calls.findAll { it.contains('assessment ' + running.id()) }.first() == "lock assessment ${running.id()}"
        store.calls.indexOf("lock assessment ${running.id()}".toString()) <
                store.calls.indexOf("complete participant ${anna.id()}".toString())
    }

    def "a response id that is taken already is drawn again"() {
        given:
        def running = store.add(assessment(1L, IN_PROGRESS))
        store.invite(running.id(), 'anna@bbh.com')
        store.idsTaken = 2

        when:
        service.submit('token-anna@bbh.com', ANSWERED)

        then:
        store.askedForIds.size() == 3
        store.askedForIds.unique(false).size() == 3
        store.responses.keySet() as List == [store.askedForIds.last()]
    }

    def "the same link answers only once"() {
        given:
        def running = store.add(assessment(1L, IN_PROGRESS))
        store.invite(running.id(), 'anna@bbh.com')
        store.invite(running.id(), 'jan@bbh.com')
        service.submit('token-anna@bbh.com', ANSWERED)

        when:
        service.submit('token-anna@bbh.com', ANSWERED)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'This questionnaire was already submitted.'
        store.responses.size() == 1
    }

    def "a response that arrives while another one of the same person is stored is refused"() {
        given:
        def running = store.add(assessment(1L, IN_PROGRESS))
        def anna = store.invite(running.id(), 'anna@bbh.com')
        store.completionLost = true

        when:
        service.submit('token-anna@bbh.com', ANSWERED)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'This questionnaire was already submitted.'
        store.responses.isEmpty()
        !store.participants[anna.id()].completed()
    }

    def "an assessment in stage #stage takes no responses"() {
        given:
        def assessment = store.add(assessment(1L, stage))
        store.invite(assessment.id(), 'anna@bbh.com')

        when:
        service.submit('token-anna@bbh.com', ANSWERED)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'This assessment no longer takes responses.'
        store.responses.isEmpty()

        where:
        stage << [REPORT_REQUESTED, COMPLETED, AssessmentStage.CANCELLED]
    }

    def "an incomplete response is refused and the person may still respond"() {
        given:
        def running = store.add(assessment(1L, IN_PROGRESS))
        def anna = store.invite(running.id(), 'anna@bbh.com')

        when:
        service.submit('token-anna@bbh.com', new QuestionnaireSubmission(['Developer'], null, AGREEMENTS, null, 4,
                'Nothing', [new QuestionnaireSubmission.Answer(10L, 3)], []))

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems()*.field() == ['answers[11]']
        store.responses.isEmpty()
        !store.participants[anna.id()].completed()
    }

    def "an unknown link cannot respond"() {
        when:
        service.submit('nobody', ANSWERED)

        then:
        thrown(NoSuchElementException)
        store.responses.isEmpty()
    }

    def "the owner hears once, from nobody, when the response that reaches the threshold arrives"() {
        given:
        def running = store.add(assessment(1L, IN_PROGRESS))
        ['anna', 'jan', 'eva', 'piet'].each { store.invite(running.id(), "$it@bbh.com") }

        when:
        def first = service.submit('token-anna@bbh.com', ANSWERED)
        def second = service.submit('token-jan@bbh.com', ANSWERED)

        then:
        first == []
        second == []
        store.notifications.isEmpty()
        store.assessments[running.id()].thresholdReachedAt() == null

        when:
        def reaching = service.submit('token-eva@bbh.com', ANSWERED)

        then:
        0 * delivery.deliver(*_)
        reaching*.notification() == store.notifications
        store.notifications.size() == 1
        with(store.notifications[0]) {
            kind() == THRESHOLD_REACHED
            productId() == 1L
            assessmentId() == running.id()
            recipient() == 'owner@bbh.com'
            subject() == 'Ledger Squad: 75% of invited people completed the Agile maturity survey'
            body().startsWith('Good news! 3 of 4 invited people (75%) completed the survey - the required 70% ' +
                    'threshold has been reached.')
            createdBy() == null
            createdAt() == NOW
        }
        store.assessments[running.id()].thresholdReachedAt() == NOW

        when:
        service.submit('token-piet@bbh.com', ANSWERED)

        then:
        store.notifications.size() == 1
        store.responses.size() == 4
    }

    def "the threshold is reached only with the third response, also when fewer people were invited"() {
        given:
        def running = store.add(assessment(1L, IN_PROGRESS))
        ['anna', 'jan'].each { store.invite(running.id(), "$it@bbh.com") }

        when:
        service.submit('token-anna@bbh.com', ANSWERED)
        service.submit('token-jan@bbh.com', ANSWERED)

        then: '2 of 2 is full participation, but fewer than three responses'
        store.assessments[running.id()].thresholdReachedAt() == null
        store.notifications.isEmpty()
    }

    def "an assessment without an owner reaches the threshold without telling anybody"() {
        given:
        def running = store.add(assessment(1L, IN_PROGRESS).withOwnerEmail(null))
        store.invite(running.id(), 'anna@bbh.com')
        store.invite(running.id(), 'jan@bbh.com', TODAY)
        store.invite(running.id(), 'eva@bbh.com', TODAY)

        when:
        service.submit('token-anna@bbh.com', ANSWERED)

        then:
        store.assessments[running.id()].thresholdReachedAt() == NOW
        store.notifications.isEmpty()
        0 * delivery.deliver(*_)
    }

    static MaturityAssessment assessment(long productId, AssessmentStage stage) {
        MaturityAssessment.request(productId, 'owner@bbh.com', null, 70, NOW.minusSeconds(60))
                .withStage(stage)
                .withOwnerEmail('owner@bbh.com')
                .withDueOn(TODAY.plusDays(10))
    }

    static Participant participant(long assessmentId, String email, String token, LocalDate completedOn) {
        new Participant(null, assessmentId, email.toLowerCase(), null, token, NOW, completedOn, 0, null)
    }

    private static AgileQuestion question(long id, long categoryId, String code, int position, boolean active) {
        new AgileQuestion(id, categoryId, code, "Question $code", null, null,
                ['Not at all', 'Rarely', 'Sometimes', 'Mostly', 'Always'], null, true, position, active, 0L)
    }
}
