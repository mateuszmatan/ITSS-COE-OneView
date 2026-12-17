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
import com.bbh.itss.coe.oneview.domain.agile.AnonymousResponse
import com.bbh.itss.coe.oneview.domain.agile.AssessmentOpening
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStage
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus
import com.bbh.itss.coe.oneview.domain.agile.CategorySnapshot
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.domain.agile.Invitee
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.MaturityScale
import com.bbh.itss.coe.oneview.domain.agile.Participant
import com.bbh.itss.coe.oneview.domain.agile.Participation
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.Person
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant
import com.bbh.itss.coe.oneview.domain.agile.RandomKeys
import com.bbh.itss.coe.oneview.domain.agile.ResponseAnswer
import com.bbh.itss.coe.oneview.domain.agile.ResponseComment
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.SCRUM
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.DEPARTMENT_HEAD
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_OWNER
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.YES
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.UNDER_REVIEW
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.READY_FOR_REVIEW
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.RECORDED
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.ASSESSMENT_REQUEST
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.INVITATION
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REMINDER
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.THRESHOLD_REACHED
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileAssessmentServiceSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final LocalDate TODAY = LocalDate.parse('2026-12-16')
    static final String PORTAL = 'https://oneview.bbh.com'
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer OWNER = viewer('owner@bbh.com')
    static final Viewer SECOND_OWNER = viewer('deputy@bbh.com')
    static final Viewer TEAM_LEAD = viewer('lead@bbh.com')
    static final Viewer HEAD = viewer('head@bbh.com')
    static final Viewer COACH = viewer('coach@bbh.com')
    static final Viewer STRANGER = viewer('stranger@bbh.com')
    static final ProductSummary LEDGER = new ProductSummary(1L, 'LEDGER', 'Ledger', null, null, 3L, 'Custody', null,
            'APM-0001')
    static final ProductSummary FUNDS = new ProductSummary(2L, 'FUND', 'Fund Admin', null, null, 5L, 'AI Lab', null,
            null)
    static final AgileSettings SETTINGS = new AgileSettings(70, 6, 7, 14, 'agilecoreteam@bbh.com', PORTAL,
            'Please take part.', 1L)
    static final AgileProfile PROFILE = new AgileProfile(1L, true, 'Ledger Squad', SCRUM, 'Ada Lovelace',
            'ada@bbh.com', 4L, null)
    static final AgileCategory DELIVERY = new AgileCategory(1L, 'VD', 'Value Delivery', null, 1, true, 0L)
    static final AgileCategory TEAM = new AgileCategory(2L, 'TE', 'Team Empowerment', null, 2, true, 0L)
    static final List<AgileQuestion> QUESTIONS = [question(10L, 1L, 'Q10', 1), question(11L, 1L, 'Q11', 2),
                                                  question(20L, 2L, 'Q20', 1)]
    static final List<RoleAssignment> ASSIGNMENTS = [
            new RoleAssignment(1L, OWNER.email(), SYSTEM_OWNER, null, null, 1L, 0L),
            new RoleAssignment(2L, SECOND_OWNER.email(), SYSTEM_OWNER, null, 3L, null, 0L),
            new RoleAssignment(3L, 'other.owner@bbh.com', SYSTEM_OWNER, null, null, 2L, 0L),
            new RoleAssignment(4L, TEAM_LEAD.email(), TEAM_OWNER, null, null, 1L, 0L),
            new RoleAssignment(5L, HEAD.email(), DEPARTMENT_HEAD, null, 3L, null, 0L),
            new RoleAssignment(6L, COACH.email(), AGILE_COACH, null, null, null, 0L)]

    def store = new AssessmentStore()
    NotificationDeliveryPort delivery = Mock()
    AgileModelRepositoryPort model = Stub() {
        findCategories() >> [TEAM, DELIVERY]
        findQuestions() >> QUESTIONS
        findVariantsOfDepartment(3L) >> [new QuestionVariant(10L, 3L, 'Custody wording', null, [], 0L)]
    }
    AgileRepositoryPort repository = Stub() {
        loadSettings() >> Optional.of(SETTINGS)
        loadProfile(1L) >> Optional.of(PROFILE)
        loadProfile(2L) >> Optional.empty()
        loadDepartment(3L) >> Optional.of(new AgileDepartment(3L, 'IT Shared Services', 0L))
        loadDepartment(5L) >> Optional.empty()
    }
    AgileAccessRepositoryPort roles = Stub() {
        findAssignments() >> ASSIGNMENTS
        findAssignmentsOf(_) >> { String email -> ASSIGNMENTS.findAll { it.email() == email } }
        loadMatrix() >> PermissionMatrix.DEFAULT
    }
    ProductRepositoryPort products = Stub() {
        summaries() >> [LEDGER, FUNDS]
    }
    DepartmentRepositoryPort departments = Stub()
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC)
    def service = new AgileAssessmentService(store, store, model, repository, roles, store, products,
            departments, clock)
    def deliveries = new AgileDeliveryService(store, delivery, repository, roles, store, products, departments, clock)

    def setup() {
        delivery.deliver(*_) >> DeliveryReceipt.recorded()
    }

    def "a system owner requests an assessment and every system owner of the product hears about it"() {
        when:
        def requested = service.request(OWNER, 1L, '  Before the next PI  ')
        def view = requested.value()

        then:
        0 * delivery.deliver(*_)
        requested.outgoing()*.notification() == store.notifications
        with(view.assessment()) {
            stage() == REQUESTED
            productId() == 1L
            requestedAt() == NOW
            requestedBy() == OWNER.email()
            requestNote() == 'Before the next PI'
            thresholdPercent() == 70
        }
        view.status() == AssessmentStatus.REQUESTED
        view.participation() == Participation.NONE
        !view.resultsVisible()
        store.assessments.size() == 1
        store.notifications.size() == 1
        with(store.notifications[0]) {
            kind() == ASSESSMENT_REQUEST
            productId() == 1L
            assessmentId() == view.assessment().id()
            recipient() == 'deputy@bbh.com; owner@bbh.com'
            subject() == 'Assessment request: Agile maturity self-assessment - Ledger Squad'
            body().contains('owner@bbh.com requested an Agile maturity self-assessment of Ledger (team Ledger Squad).')
            body().contains('Note: Before the next PI')
            delivery() == RECORDED
            deliveryDetail() == DeliveryReceipt.PENDING
            createdAt() == NOW
            createdBy() == OWNER.email()
        }

        when:
        def outcome = deliveries.deliver(requested.outgoing())

        then:
        outcome.recorded() == 1
        store.notifications[0].delivery() == RECORDED
        store.notifications[0].deliveryDetail() == DeliveryReceipt.NOT_CONFIGURED
    }

    def "a request nobody can be told about is stored without a notification"() {
        given:
        AgileAccessRepositoryPort noOwners = Stub() {
            findAssignments() >> []
            findAssignmentsOf(_) >> []
            loadMatrix() >> PermissionMatrix.DEFAULT
        }
        def quiet = new AgileAssessmentService(store, store, model, repository, noOwners, store, products,
                departments, clock)

        when:
        quiet.request(ADMINISTRATOR, 1L, null)

        then:
        store.assessments.size() == 1
        store.notifications.empty
        0 * delivery.deliver(*_)
    }

    def "a product that does not take part is not assessed"() {
        when:
        service.request(ADMINISTRATOR, 2L, null)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'Fund Admin does not take part in Agile COE.'
        store.assessments.isEmpty()
    }

    def "a #which locks the product before it looks for an open assessment, so a second one waits and is refused"() {
        when:
        action.call(service)

        then:
        store.calls.contains('lock product 1')
        store.calls.indexOf('lock product 1') < store.calls.indexOf('find assessments of product 1')

        when: 'the second one comes after the first committed'
        action.call(service)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'An assessment of Ledger is already open.'
        store.assessments.size() == 1

        where:
        which     | action
        'request' | { AgileAssessmentService it -> it.request(HEAD, 1L, null) }
        'start'   | { AgileAssessmentService it -> it.start(OWNER, 1L, new AssessmentOpening(null, null, null), []) }
    }

    def "a product with an open assessment gets no second one"() {
        given:
        store.add(assessment(stage: IN_PROGRESS))

        when:
        service.request(HEAD, 1L, null)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'An assessment of Ledger is already open.'
        store.assessments.size() == 1
    }

    def "a person without the permission to request is told which permission is missing"() {
        when:
        service.request(TEAM_LEAD, 1L, null)

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You need the permission Request assessment for Ledger.'
        store.assessments.isEmpty()
    }

    def "an unknown product is not found"() {
        when:
        service.request(ADMINISTRATOR, 99L, null)

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == 'Product 99 does not exist'
    }

    def "starting without a request creates the assessment, starts it with the defaults and invites the people"() {
        when:
        def started = service.start(OWNER, 1L, new AssessmentOpening(null, null, null),
                [new Person('Anna Kowalska <Anna.Kowalska@bbh.com>', null), new Person('jan.nowak@bbh.com', 'Jan')])

        then:
        started.created()
        with(started.assessment().assessment()) {
            stage() == IN_PROGRESS
            requestedBy() == OWNER.email()
            startedBy() == OWNER.email()
            startedAt() == NOW
            ownerEmail() == OWNER.email()
            dueOn() == TODAY.plusDays(14)
            invitationText() == 'Please take part.'
            thresholdPercent() == 70
        }
        started.assessment().participation() == new Participation(2, 0)
        store.participants.values()*.email() == ['anna.kowalska@bbh.com', 'jan.nowak@bbh.com']
        store.participants.values()*.name() == ['Anna Kowalska', 'Jan']
        store.participants.values().every { it.token() ==~ RandomKeys.TOKEN_PATTERN && it.invitedAt() == NOW }
        store.participants.values()*.token().unique().size() == 2
        store.notifications*.kind() == [INVITATION, INVITATION]
        store.notifications*.recipient() == ['anna.kowalska@bbh.com', 'jan.nowak@bbh.com']
        store.notifications.every { it.createdBy() == OWNER.email() }
        store.notifications[0].subject() == 'Invitation: Agile maturity self-assessment - Ledger Squad'
        store.notifications[0].body() == 'Please take part.\n\nYour personal survey link:\n' +
                '[personal link, sent only to the participant]\n\nPlease complete the survey by 30 Dec 2026.'
        started.outgoing()[0].message().text() == 'Please take part.\n\nYour personal survey link:\n' + PORTAL +
                '/agile/questionnaire/' + store.participants.values()[0].token() +
                '\n\nPlease complete the survey by 30 Dec 2026.'
        store.notifications.every { !it.body().contains('/agile/questionnaire/') }
    }

    def "starting a requested assessment keeps the request and takes the choices of the person"() {
        given:
        def requested = store.add(assessment(stage: REQUESTED, thresholdPercent: 50))

        when:
        def started = service.start(OWNER, 1L, new AssessmentOpening(TODAY.plusDays(3), 'Lead@BBH.com', 'Hi team'), [])

        then:
        !started.created()
        with(started.assessment().assessment()) {
            id() == requested.id()
            requestedBy() == requested.requestedBy()
            stage() == IN_PROGRESS
            dueOn() == TODAY.plusDays(3)
            ownerEmail() == 'lead@bbh.com'
            invitationText() == 'Hi team'
            thresholdPercent() == 70
        }
        store.assessments.size() == 1
        store.participants.isEmpty()
        0 * delivery.deliver(*_)
    }

    def "an assessment that is already running is not started again"() {
        given:
        store.add(assessment(stage: IN_PROGRESS))

        when:
        service.start(OWNER, 1L, new AssessmentOpening(null, null, null), [])

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'An assessment of Ledger is already open.'
    }

    def "a wrong due day and wrong addresses are refused together and nothing starts"() {
        given:
        store.add(assessment(stage: REQUESTED))

        when:
        service.start(OWNER, 1L, new AssessmentOpening(TODAY.minusDays(1), null, null),
                [new Person('anna.kowalska@bbh.com', null), new Person('jan.nowak', null), null])

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [
                new FieldProblem('dueOn', 'must be today or later'),
                new FieldProblem('participants[1].email', 'jan.nowak is not an e-mail address such as name@bbh.com'),
                new FieldProblem('participants[2].email', Invitee.MISSING)]
        store.assessments.values()*.stage() == [REQUESTED]
        store.participants.isEmpty()
    }

    def "starting is for people with the permission to start: #who"() {
        when:
        service.start(person, 1L, new AssessmentOpening(null, null, null), [])

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == message

        where:
        who               | person    || message
        'a team owner'    | TEAM_LEAD || 'You need the permission Start assessment for Ledger.'
        'an agile coach'  | COACH     || 'You need the permission Start assessment for Ledger.'
        'a stranger'      | STRANGER  || 'You do not have access to this product. You need the permission Start assessment.'
    }

    def "a requested assessment is cancelled by whoever may request one"() {
        given:
        def requested = store.add(assessment(stage: REQUESTED))

        when:
        def cancelled = service.cancel(HEAD, requested.id(), requested.version())

        then:
        cancelled.assessment().stage() == CANCELLED
        cancelled.assessment().cancelledAt() == NOW
        cancelled.status() == NOT_STARTED
        store.assessments[requested.id()].stage() == CANCELLED
    }

    def "an assessment in progress is cancelled only by whoever may start one"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))

        when:
        service.cancel(HEAD, running.id(), running.version())

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You need the permission Start assessment for Ledger.'

        when:
        def cancelled = service.cancel(OWNER, running.id(), running.version())

        then:
        cancelled.assessment().stage() == CANCELLED
    }

    def "cancelling with an old version or after completion is a conflict"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        def completed = store.add(assessment(stage: COMPLETED, requestedAt: NOW.minusSeconds(9000)))

        when:
        service.cancel(OWNER, running.id(), running.version() + 1)

        then:
        def stale = thrown(IllegalStateException)
        stale.message == STALE_VERSION

        when:
        service.cancel(OWNER, completed.id(), completed.version())

        then:
        def late = thrown(IllegalStateException)
        late.message == 'The assessment is completed and can no longer be cancelled.'
    }

    def "an unknown assessment is not found"() {
        when:
        service.cancel(OWNER, 404L, 0L)

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == 'Assessment 404 does not exist'
    }

    def "more people are invited with the message given and the ones already invited are listed"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS, dueOn: null, invitationText: 'Stored text'))
        store.invite(running.id(), 'anna.kowalska@bbh.com')

        when:
        def invited = service.invite(OWNER, running.id(), [new Person('Anna.Kowalska@bbh.com; eva@bbh.com', null),
                                                          new Person('eva@bbh.com', 'Eva')], '  Join us  ')

        then:
        invited.added() == 1
        invited.alreadyInvited() == ['anna.kowalska@bbh.com', 'eva@bbh.com']
        invited.participants()*.participant()*.email() == ['anna.kowalska@bbh.com', 'eva@bbh.com']
        invited.participants().every { it.link() == PORTAL + '/agile/questionnaire/' + it.participant().token() }
        store.notifications.size() == 1
        store.notifications[0].body() == 'Join us\n\nYour personal survey link:\n' +
                '[personal link, sent only to the participant]'
        invited.outgoing()[0].message().text() ==
                'Join us\n\nYour personal survey link:\n' + invited.participants()[1].link()
    }

    def "without a message the invitation of the assessment and else the one of the settings is used"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS, invitationText: text))

        when:
        service.invite(OWNER, running.id(), [new Person('eva@bbh.com', null)], ' ')

        then:
        store.notifications[0].body().startsWith(expected + '\n\nYour personal survey link:')

        where:
        text          || expected
        'Stored text' || 'Stored text'
        null          || 'Please take part.'
    }

    def "people are invited only while the assessment is in progress"() {
        given:
        def requested = store.add(assessment(stage: REQUESTED))

        when:
        service.invite(OWNER, requested.id(), [new Person('eva@bbh.com', null)], null)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'People are invited only while the assessment is in progress.'
        store.participants.isEmpty()
    }

    def "an invitation needs people and a message that fits"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))

        when:
        service.invite(OWNER, running.id(), people, message)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == expected

        where:
        people                           | message     || expected
        []                               | null        || [new FieldProblem('participants', 'enter at least one e-mail address')]
        null                             | null        || [new FieldProblem('participants', 'enter at least one e-mail address')]
        [new Person('eva@bbh.com', null)] | 'x' * 4001 || [new FieldProblem('message', 'is too long: it may take at most 4000 bytes')]
    }

    def "a team owner may not invite people"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))

        when:
        service.invite(TEAM_LEAD, running.id(), [new Person('eva@bbh.com', null)], null)

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You need the permission Manage participants for Ledger.'
    }

    def "the participants are shown with their personal link only to those who manage them and only while pending"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        store.invite(running.id(), 'anna@bbh.com', TODAY)
        store.invite(running.id(), 'jan@bbh.com')

        expect:
        service.participants(OWNER, running.id())*.link() == [null, PORTAL + '/agile/questionnaire/token-jan@bbh.com']
        service.participants(COACH, running.id())*.link() == [null, null]
        service.participants(COACH, running.id())*.participant()*.email() == ['anna@bbh.com', 'jan@bbh.com']
        service.participants(viewer('jan@bbh.com'), running.id()) == []
    }

    def "no personal link is answered once the questionnaire of the assessment is closed"() {
        given:
        def closed = store.add(assessment(stage: stage))
        store.invite(closed.id(), 'jan@bbh.com')

        expect:
        service.participants(OWNER, closed.id())*.link() == [null]
        service.participants(OWNER, closed.id())*.participant()*.email() == ['jan@bbh.com']

        where:
        stage << [REPORT_REQUESTED, UNDER_REVIEW, COMPLETED, CANCELLED]
    }

    def "a stranger does not see who was invited"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))

        when:
        service.participants(STRANGER, running.id())

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You do not have access to this product. You need the permission View product.'
    }

    def "#action locks the assessment before anything else, as a submit and the report request do"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        def pending = store.invite(running.id(), 'jan@bbh.com')
        store.calls.clear()

        when:
        change(service, running.id(), pending.id())

        then:
        store.calls[0] == "lock assessment ${running.id()}".toString()
        !store.calls.contains("load assessment ${running.id()}".toString())

        where:
        action       | change
        'invite'     | { svc, id, participantId -> svc.invite(OWNER, id, [new Person('eva@bbh.com', null)], null) }
        'take back'  | { svc, id, participantId -> svc.removeParticipant(OWNER, id, participantId) }
        'remind'     | { svc, id, participantId -> svc.remind(OWNER, id, null) }
    }

    def "a pending invitation is taken back"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        def pending = store.invite(running.id(), 'jan@bbh.com')

        when:
        service.removeParticipant(OWNER, running.id(), pending.id())

        then:
        store.participants.isEmpty()
    }

    def "taking back an invitation that makes the threshold reached marks it and tells the owner"() {
        given: '3 of 5 responded, which is 60%'
        def running = store.add(assessment(stage: IN_PROGRESS))
        ['anna', 'jan', 'eva'].each { store.invite(running.id(), "$it@bbh.com", TODAY) }
        def left = store.invite(running.id(), 'piet@bbh.com')
        store.invite(running.id(), 'kim@bbh.com')

        when: 'one who left the team is taken back, so 3 of 4 responded, which is 75%'
        service.removeParticipant(OWNER, running.id(), left.id())

        then:
        store.assessments[running.id()].thresholdReachedAt() == NOW
        store.notifications.size() == 1
        with(store.notifications[0]) {
            kind() == THRESHOLD_REACHED
            assessmentId() == running.id()
            recipient() == 'owner@bbh.com'
            body().startsWith('Good news! 3 of 4 invited people (75%) completed the survey - the required 70% ' +
                    'threshold has been reached.')
        }
    }

    def "taking back invitations that leave fewer than three responses reaches nothing and tells nobody"() {
        given: '2 of 4 responded'
        def running = store.add(assessment(stage: IN_PROGRESS))
        ['anna', 'jan'].each { store.invite(running.id(), "$it@bbh.com", TODAY) }
        def left = store.invite(running.id(), 'piet@bbh.com')
        def gone = store.invite(running.id(), 'kim@bbh.com')

        when: 'both pending are taken back, so 2 of 2 responded, which is 100%'
        service.removeParticipant(OWNER, running.id(), left.id())
        service.removeParticipant(OWNER, running.id(), gone.id())

        then:
        store.assessments[running.id()].thresholdReachedAt() == null
        store.notifications.isEmpty()
        service.product(OWNER, 1L).current().status() == AssessmentStatus.IN_PROGRESS
    }

    def "taking back an invitation below the threshold tells nobody"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        store.invite(running.id(), 'anna@bbh.com', TODAY)
        def left = store.invite(running.id(), 'piet@bbh.com')
        ['jan', 'eva', 'kim'].each { store.invite(running.id(), "$it@bbh.com") }

        when:
        service.removeParticipant(OWNER, running.id(), left.id())

        then:
        store.assessments[running.id()].thresholdReachedAt() == null
        store.notifications.isEmpty()
    }

    def "an invitation is not taken back #reason"() {
        given:
        def assessment = store.add(assessment(stage: stage))
        def participant = store.invite(assessment.id(), 'jan@bbh.com', completedOn)

        when:
        service.removeParticipant(OWNER, assessment.id(), participant.id())

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == message
        store.participants.size() == 1

        where:
        reason                          | stage            | completedOn || message
        'from a person who responded'   | IN_PROGRESS      | TODAY       || 'A person who has responded stays a participant of the assessment.'
        'after the report was requested' | REPORT_REQUESTED | null        || 'Invitations are taken back only while the assessment is in progress.'
    }

    def "an invitation of another assessment is not found"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        def other = store.add(assessment(stage: COMPLETED, requestedAt: NOW.minusSeconds(9000)))
        def elsewhere = store.invite(other.id(), 'jan@bbh.com')

        when:
        service.removeParticipant(OWNER, running.id(), elsewhere.id())

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == "Participant ${elsewhere.id()} does not exist"
    }

    def "everybody pending is reminded when nobody is chosen"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS, dueOn: LocalDate.parse('2027-01-05')))
        store.invite(running.id(), 'anna@bbh.com', TODAY)
        def jan = store.invite(running.id(), 'jan@bbh.com')
        def eva = store.invite(running.id(), 'eva@bbh.com')

        when:
        def reminded = service.remind(TEAM_LEAD, running.id(), null)

        then:
        reminded.value() == 2
        reminded.outgoing()*.notification() == store.notifications
        store.participants[jan.id()].reminders() == 1
        store.participants[jan.id()].remindedAt() == NOW
        store.participants[eva.id()].reminders() == 1
        store.notifications*.kind() == [REMINDER, REMINDER]
        store.notifications*.recipient() == ['jan@bbh.com', 'eva@bbh.com']
        store.notifications.every { it.createdBy() == TEAM_LEAD.email() }
        store.notifications[0].subject() == 'Reminder: Agile maturity self-assessment - Ledger Squad'
        store.notifications[0].body().contains('for team Ledger Squad by 05 Jan 2027.')
        store.notifications[0].body().endsWith('Your personal survey link:\n[personal link, sent only to the participant]')
        reminded.outgoing()[0].message().text().endsWith(PORTAL + '/agile/questionnaire/token-jan@bbh.com')
    }

    def "only the chosen people who have not responded are reminded"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        def anna = store.invite(running.id(), 'anna@bbh.com', TODAY)
        def jan = store.invite(running.id(), 'jan@bbh.com')
        store.invite(running.id(), 'eva@bbh.com')

        expect:
        service.remind(OWNER, running.id(), [jan.id(), anna.id()]).value() == 1
        store.notifications*.recipient() == ['jan@bbh.com']
    }

    def "a reminder to somebody who was not invited is refused before anybody is reminded"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        def jan = store.invite(running.id(), 'jan@bbh.com')

        when:
        service.remind(OWNER, running.id(), [jan.id(), 999L])

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('participantIds[1]', 'choose a person invited to this assessment')]
        store.notifications.isEmpty()
        store.participants[jan.id()].reminders() == 0
    }

    def "reminders are sent only while the assessment is in progress and only by those who may send them"() {
        given:
        def requested = store.add(assessment(stage: REQUESTED))

        when:
        service.remind(OWNER, requested.id(), null)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'Reminders are sent only while the assessment is in progress.'

        when:
        service.remind(HEAD, requested.id(), null)

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You need the permission Send reminders for Ledger.'
    }

    def "results stay hidden while the questionnaire is open, also when everybody responded: #responded of 3"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        ['anna', 'jan', 'eva'].eachWithIndex { name, index ->
            store.invite(running.id(), "$name@bbh.com", index < responded ? TODAY : null)
        }

        when:
        service.results(viewer, running.id())

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'Results are shown once the report is requested. Requesting the report closes the ' +
                'questionnaire, so nobody can work out one person\'s answers from changes in the results.'

        where:
        responded | viewer
        1         | OWNER
        3         | OWNER
        3         | COACH
    }

    def "results are computed from the responses with the wording of the department and the texts only for coaches"() {
        given:
        def running = store.add(assessment(stage: REPORT_REQUESTED))
        store.invite(running.id(), 'anna@bbh.com', TODAY)
        store.invite(running.id(), 'jan@bbh.com', TODAY)
        respond(running.id(), 1L, [2, 3, null], 4)
        respond(running.id(), 2L, [4, 1, 2], 3)

        when:
        def results = service.results(person, running.id())

        then:
        results.assessment() == running
        results.participation() == new Participation(2, 2)
        results.score().responses() == 2
        results.score().categories()*.category()*.code() == ['VD', 'TE']
        results.score().questions()*.question()*.title() == ['Custody wording', 'Question Q11', 'Question Q20']
        results.score().questions()[0].average() == 3.0d
        results.score().satisfaction() == 3.5d
        results.previous() == null
        results.texts() == texts

        where:
        person | texts
        OWNER  | false
        COACH  | true
    }

    def "the previous assessment with a snapshot is part of the results"() {
        given:
        def snapshot = new AssessmentSnapshot(8, 2.4d, 3.1d, [])
        def earlier = store.add(assessment(stage: COMPLETED, requestedAt: NOW.minusSeconds(90_000), snapshot: snapshot))
        def closed = store.add(assessment(stage: REPORT_REQUESTED))

        expect:
        service.results(HEAD, closed.id()).previous() == earlier
        service.results(HEAD, closed.id()).participation() == Participation.NONE
    }

    def "results of an assessment with a snapshot keep the categories and questions it was taken with"() {
        given: 'since the snapshot Q11 and the category OLD were deactivated, TE and Q12 were added'
        def retired = new AgileCategory(3L, 'OLD', 'Retired practices', null, 3, false, 0L)
        def added = new AgileCategory(2L, 'TE', 'Team Empowerment', null, 2, true, 0L)
        def today = [question(10L, 1L, 'Q10', 1), new AgileQuestion(11L, 1L, 'Q11', 'Question Q11', null, null,
                             ['Not at all', 'Rarely', 'Sometimes', 'Mostly', 'Always'], null, true, 2, false, 0L),
                     question(12L, 1L, 'Q12', 3), question(20L, 2L, 'Q20', 1), question(30L, 3L, 'Q30', 1)]
        AgileModelRepositoryPort changed = Stub() {
            findCategories() >> [added, retired, DELIVERY]
            findQuestions() >> today
            findVariantsOfDepartment(3L) >> [new QuestionVariant(10L, 3L, 'Custody wording', null, [], 0L)]
        }
        def closed = store.add(assessment(stage: REPORT_REQUESTED, snapshot: new AssessmentSnapshot(2, 2.25d, 3.5d,
                [new CategorySnapshot(1L, 2.5d, 0d), new CategorySnapshot(3L, 2.0d, 0d)])))
        [[3, 2, 2], [2, 2, 2]].eachWithIndex { levels, index ->
            store.saveResponse(new AnonymousResponse(index + 1L, closed.id(), ['Developer'], null, YES, YES, YES,
                    null, 4, 'Nothing', [new ResponseAnswer(10L, levels[0]), new ResponseAnswer(11L, levels[1]),
                                          new ResponseAnswer(30L, levels[2])], []))
        }
        def service = new AgileAssessmentService(store, store, changed, repository, roles, store,
                products, departments, clock)

        when:
        def score = service.results(COACH, closed.id()).score()

        then:
        score.categories()*.category()*.code() == ['VD', 'OLD']
        score.questions()*.question()*.code() == ['Q10', 'Q11', 'Q30']
        score.questions()[0].question().title() == 'Custody wording'
        score.questions()*.average() == [2.5d, 2.0d, 2.0d]
        score.categories()*.average() == [2.5d, 2.0d]
        score.overall() == 2.25d
        score.overall() == MaturityScale.mean(score.categories()*.average())
    }

    def "the results are for people who may view them"() {
        given:
        def closed = store.add(assessment(stage: REPORT_REQUESTED))

        when:
        service.results(STRANGER, closed.id())

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You do not have access to this product. You need the permission View results.'
    }

    def "the product page shows the current assessment, the whole history, the settings and the permissions"() {
        given:
        def completed = store.add(assessment(stage: COMPLETED, requestedAt: NOW.minusSeconds(900_000),
                validUntil: LocalDate.parse('2027-03-01')))
        def cancelled = store.add(assessment(stage: CANCELLED, requestedAt: NOW.minusSeconds(1000)))
        def running = store.add(assessment(stage: IN_PROGRESS, requestedAt: NOW.minusSeconds(2000)))
        store.reportCounts[completed.id()] = 2
        store.invite(running.id(), OWNER.email(), TODAY)
        store.invite(running.id(), 'jan@bbh.com')

        when:
        def page = service.product(OWNER, 1L)

        then:
        with(page.product()) {
            productId() == 1L
            name() == 'Ledger'
            pillar() == 'IT Shared Services'
            profile() == PROFILE
            status() == AssessmentStatus.IN_PROGRESS
        }
        page.current().assessment() == running
        page.current().participation() == new Participation(2, 1)
        page.current().responsesNeeded() == 1
        page.current().overallScore() == null
        page.history()*.assessment()*.id() == [cancelled.id(), running.id(), completed.id()]
        page.history()*.status() == [NOT_STARTED, AssessmentStatus.IN_PROGRESS,
                                     AssessmentStatus.COMPLETED]
        page.history()*.reports() == [0, 0, 2]
        page.nextAssessmentDueOn() == LocalDate.parse('2027-03-01')
        page.settings() == SETTINGS
        page.myInvitation().email() == OWNER.email()
        page.myInvitation().completed()
        page.permissions() as List == PermissionMatrix.DEFAULT.permissions(SYSTEM_OWNER) as List
    }

    def "once the threshold is reached the report can be requested, but the product page shows no scores while the questionnaire is open"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        ['anna', 'jan', 'eva'].each { store.invite(running.id(), "$it@bbh.com", TODAY) }
        respond(running.id(), 1L, [2, 2, 4], 3)
        respond(running.id(), 2L, [2, 2, 4], 3)
        respond(running.id(), 3L, [2, 2, 4], 3)

        when:
        def page = service.product(COACH, 1L)

        then:
        page.product().status() == READY_FOR_REVIEW
        !page.current().resultsVisible()
        page.current().overallScore() == null
        page.current().satisfaction() == null
        page.myInvitation() == null
    }

    def "the scores of a closed assessment are shown only to people who may view results"() {
        given:
        def closed = store.add(assessment(stage: REPORT_REQUESTED,
                snapshot: new AssessmentSnapshot(9, 2.45d, 3.9d, [])))
        store.invite(closed.id(), 'jan@bbh.com', TODAY)

        when:
        def member = service.product(viewer('jan@bbh.com'), 1L)
        def head = service.product(HEAD, 1L)

        then:
        member.current().resultsVisible()
        member.current().overallScore() == null
        member.current().satisfaction() == null
        head.current().overallScore() == 2.45d
        head.current().satisfaction() == 3.9d
    }

    def "a stored snapshot is shown instead of computing the scores again"() {
        given:
        store.add(assessment(stage: REPORT_REQUESTED, snapshot: new AssessmentSnapshot(9, 2.45d, 3.9d, [])))

        when:
        def page = service.product(COACH, 1L)

        then:
        page.current().overallScore() == 2.45d
        page.current().satisfaction() == 3.9d
    }

    def "a completed assessment followed by a newer completed one stays completed in the history"() {
        given:
        def older = store.add(assessment(stage: COMPLETED, requestedAt: NOW.minusSeconds(400 * 86_400L),
                validUntil: TODAY.minusDays(30)))
        def newer = store.add(assessment(stage: COMPLETED, requestedAt: NOW.minusSeconds(100 * 86_400L),
                validUntil: TODAY.plusDays(80)))

        when:
        def page = service.product(OWNER, 1L)

        then:
        page.history().collect { [it.assessment().id(), it.status()] } ==
                [[newer.id(), AssessmentStatus.COMPLETED], [older.id(), AssessmentStatus.COMPLETED]]
    }

    def "a current completed assessment past its validity is overdue"() {
        given:
        store.add(assessment(stage: COMPLETED, validUntil: TODAY.minusDays(1)))

        expect:
        service.product(OWNER, 1L).history()*.status() == [AssessmentStatus.OVERDUE]
    }

    def "a product without assessments is not started and a person invited to it sees it as a team member"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))
        store.invite(running.id(), 'jan@bbh.com')

        when:
        def page = service.product(viewer('Jan@BBH.com'), 1L)

        then:
        page.permissions() as List == [VIEW_PRODUCT]
        page.myInvitation().token() == 'token-jan@bbh.com'

        when:
        def empty = service.product(ADMINISTRATOR, 2L)

        then:
        empty.product().status() == NOT_STARTED
        empty.current() == null
        empty.history() == []
        empty.nextAssessmentDueOn() == null
        empty.myInvitation() == null
    }

    def "a stranger does not open the product page"() {
        when:
        service.product(STRANGER, 1L)

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You do not have access to this product. You need the permission View product.'
    }

    def "the notifications of a product are read by those who manage participants or review assessments"() {
        given:
        service.request(OWNER, 1L, null)

        expect:
        service.notifications(OWNER, 1L)*.kind() == [ASSESSMENT_REQUEST]
        service.notifications(COACH, 1L)*.kind() == [ASSESSMENT_REQUEST]
        service.notifications(ADMINISTRATOR, 2L) == []

        when:
        service.notifications(TEAM_LEAD, 1L)

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You need the permission Manage participants or Review assessment for Ledger.'
    }

    def "the subject of an action names the product and the department"() {
        given:
        def running = store.add(assessment(stage: IN_PROGRESS))

        expect:
        service.subjectOfProduct(1L).with { [assessmentId(), productId(), productName(), departmentId()] } ==
                [null, 1L, 'Ledger', 3L]
        service.subjectOfAssessment(running.id()).with { [assessmentId(), productId(), productName()] } ==
                [running.id(), 1L, 'Ledger']
    }

    private void respond(long assessmentId, long id, List<Integer> levels, int satisfaction) {
        store.saveResponse(new AnonymousResponse(id, assessmentId, ['Developer'], null, YES, YES, YES, null,
                satisfaction, 'Nothing',
                [new ResponseAnswer(10L, levels[0]), new ResponseAnswer(11L, levels[1]),
                 new ResponseAnswer(20L, levels[2])],
                [new ResponseComment(1L, 'Clear goals')]))
    }

    static MaturityAssessment assessment(Map values) {
        MaturityAssessment.request(1L, 'requester@bbh.com', null,
                values.containsKey('thresholdPercent') ? values.thresholdPercent as int : 70,
                values.containsKey('requestedAt') ? values.requestedAt as Instant : NOW.minusSeconds(60))
                .withStage(values.stage as AssessmentStage)
                .withOwnerEmail('owner@bbh.com')
                .withDueOn(values.containsKey('dueOn') ? values.dueOn as LocalDate : TODAY.plusDays(10))
                .withInvitationText(values.invitationText as String)
                .withValidUntil(values.validUntil as LocalDate)
                .withSnapshot(values.snapshot as AssessmentSnapshot)
    }

    static Viewer viewer(String email) {
        new Viewer(email, email, false)
    }

    private static AgileQuestion question(long id, long categoryId, String code, int position) {
        new AgileQuestion(id, categoryId, code, "Question $code", null, null,
                ['Not at all', 'Rarely', 'Sometimes', 'Mostly', 'Always'], null, true, position, true, 0L)
    }
}
