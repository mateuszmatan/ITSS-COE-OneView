package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.AssessmentRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.InviteRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.PersonRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.RemindRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.StartRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.VersionRequest
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionLogUseCase
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileApplicationView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAssessmentUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDeliveryUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileProductView
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentStart
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentSubject
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentView
import com.bbh.itss.coe.oneview.application.agile.port.in.InvitationView
import com.bbh.itss.coe.oneview.application.agile.port.in.MaturityResultsView
import com.bbh.itss.coe.oneview.application.agile.port.in.Notified
import com.bbh.itss.coe.oneview.application.agile.port.in.ParticipantView
import com.bbh.itss.coe.oneview.domain.agile.AdxSample
import com.bbh.itss.coe.oneview.domain.agile.AgileNotification
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings
import com.bbh.itss.coe.oneview.domain.agile.AssessmentOpening
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus
import com.bbh.itss.coe.oneview.domain.agile.CategorySnapshot
import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification
import com.bbh.itss.coe.oneview.domain.agile.Participant
import com.bbh.itss.coe.oneview.domain.agile.Participation
import com.bbh.itss.coe.oneview.domain.agile.Person
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import groovy.json.JsonSlurper
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.bind.annotation.ResponseStatus
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.SCRUM
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.MANAGE_PARTICIPANTS
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.READY_FOR_REVIEW
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.DOCX
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.XLSX
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.INVITATION
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.THRESHOLD_REACHED
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.FAILED
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.RECORDED

class AgileAssessmentControllerSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final String LINK = 'https://oneview.bbh.com/agile/questionnaire/token-9'
    static final String FOR_ASSESSMENT = ' for the assessment in Agile COE'
    static final Instant REQUESTED_AT = Instant.parse('2026-12-14T09:00:00Z')
    static final Instant STARTED_AT = Instant.parse('2026-12-15T10:00:00Z')
    static final LocalDate DUE = LocalDate.parse('2026-12-29')
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final AssessmentSubject LEDGER = new AssessmentSubject(null, 1L, 'Ledger', 3L)
    static final AssessmentSubject RUNNING = new AssessmentSubject(7L, 1L, 'Ledger', 3L)
    static final MaturityAssessment REQUEST = MaturityAssessment.request(1L, 'owner@bbh.com', 'Before the PI', 70,
            REQUESTED_AT).withId(7L).withVersion(0L)
    static final MaturityAssessment STARTED = REQUEST.withStage(IN_PROGRESS).withStartedAt(STARTED_AT)
            .withStartedBy('owner@bbh.com').withOwnerEmail('lead@bbh.com').withDueOn(DUE)
            .withInvitationText('Please take part.').withVersion(1L)
    static final AgileSettings SETTINGS = new AgileSettings(70, 6, 7, 14, 'agilecoreteam@bbh.com',
            'https://oneview.bbh.com', 'Please take part.', 2L)
    static final AgileProfile PROFILE = new AgileProfile(1L, true, 'Ledger Squad', SCRUM, 'Ada Lovelace',
            'ada@bbh.com', 4L, null)

    static final OutgoingNotification OUT = new OutgoingNotification(null, null, [])

    AgileAssessmentUseCase assessments = Mock()
    ActionLogUseCase actionLog = Mock()
    AgileDeliveryUseCase deliveries = Mock() {
        deliver(_) >> { arguments -> new DeliveryOutcome(arguments[0].collect { DeliveryReceipt.sent() }) }
    }
    UserProfile user = UserProfile.defaultAdmin()
    CurrentUserProvider users = Stub() {
        getCurrentUser() >> user
    }
    def request = new MockHttpServletRequest()
    def controller = new AgileAssessmentController(assessments, new AgileViewer(users, request),
            new ActionRecorder(actionLog, users), deliveries)

    def "the product page answers with the product, its status, the current assessment, the history and what the person may do"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)
        def current = new AssessmentView(STARTED, READY_FOR_REVIEW, new Participation(3, 3), true, 2.234d, 3.5d, 0)
        def cancelled = new AssessmentView(REQUEST.withId(5L).withStage(CANCELLED)
                .withCancelledAt(REQUESTED_AT.minusSeconds(60)), NOT_STARTED, Participation.NONE, false, null, null, 0)
        assessments.product(VIEWED, 1L) >> new AgileProductView(application(READY_FOR_REVIEW), current,
                [current, cancelled], LocalDate.parse('2027-06-15'), SETTINGS,
                participant(9L, ANNA, null), [VIEW_PRODUCT, VIEW_RESULTS] as Set)

        when:
        def answer = json(controller.product(1L))

        then:
        answer.keySet() == ['product', 'status', 'current', 'history', 'nextAssessmentDueOn', 'settings',
                            'myQuestionnaire', 'permissions'] as Set
        answer.product == [productId : 1, name: 'Ledger', code: 'LEDGER', apolloId: 'APM-0001', departmentId: 3,
                           departmentName: 'Custody', pillar: 'IT Shared Services', enabled: true,
                           teamName  : 'Ledger Squad', framework: 'SCRUM', coach: 'Ada Lovelace',
                           coachEmail: 'ada@bbh.com', sample: false]
        answer.status == 'READY_FOR_REVIEW'
        answer.current == [
                id                : 7, productId: 1, stage: 'IN_PROGRESS', status: 'READY_FOR_REVIEW',
                requestedAt       : '2026-12-14T09:00:00Z', requestedBy: 'owner@bbh.com', requestNote: 'Before the PI',
                startedAt         : '2026-12-15T10:00:00Z', startedBy: 'owner@bbh.com', ownerEmail: 'lead@bbh.com',
                dueOn             : '2026-12-29', invitationText: 'Please take part.', thresholdPercent: 70,
                minimumResponses  : 3, invited: 3, responded: 3, participationRate: 100.0, thresholdReached: true,
                responsesNeeded   : 0, thresholdReachedAt: null, reportRequestedAt: null, reportRequestedBy: null,
                reportRecipient   : null, reportNote: null, reviewStartedAt: null, reviewer: null,
                completedAt       : null, validUntil: null, cancelledAt: null, resultsVisible: true,
                preliminary       : true, overallScore: 2.23, overallLabel: 'Defined', satisfaction: 3.5,
                reports           : 0, version: 1]
        answer.history*.id == [7, 5]
        answer.history[1].stage == 'CANCELLED'
        answer.history[1].status == 'NOT_STARTED'
        answer.history[1].cancelledAt == '2026-12-14T08:59:00Z'
        answer.history[1].participationRate == null
        answer.history[1].overallScore == null
        answer.history[1].overallLabel == null
        answer.nextAssessmentDueOn == '2027-06-15'
        answer.settings == [participationThreshold: 70, minimumResponses: 3, validityMonths: 6, validityConfirmed: false,
                            reminderAfterDays     : 7, responseDays: 14, coachEmail: 'agilecoreteam@bbh.com',
                            invitationText        : 'Please take part.']
        answer.myQuestionnaire == [token: 'token-9', completed: false]
        answer.permissions as Set == ['VIEW_PRODUCT', 'VIEW_RESULTS'] as Set
    }

    def "a product without assessments has no current one and the person was not invited"() {
        given:
        assessments.product(ADMINISTRATOR, 1L) >> new AgileProductView(application(NOT_STARTED), null, [], null,
                AgileSettings.INITIAL, null, [VIEW_PRODUCT] as Set)

        when:
        def answer = json(controller.product(1L))

        then:
        answer.status == 'NOT_STARTED'
        answer.current == null
        answer.history == []
        answer.nextAssessmentDueOn == null
        answer.myQuestionnaire == null
    }

    def "a product of the sample data is marked as such"() {
        given:
        assessments.product(ADMINISTRATOR, 1L) >> new AgileProductView(new AgileApplicationView(1L, 'SAMPLE-ADX',
                'Sample Alts Data Explorer (ADX)', null, 3L, 'Custody', null, PROFILE, NOT_STARTED), null, [], null,
                AgileSettings.INITIAL, null, [VIEW_PRODUCT] as Set)

        expect:
        json(controller.product(1L)).product.sample == true
    }

    def "a request is passed on with its note, answered with the new assessment and recorded"() {
        when:
        def answer = controller.request(1L, new AssessmentRequest('Before the PI'))

        then:
        1 * assessments.subjectOfProduct(1L) >> LEDGER
        1 * assessments.request(ADMINISTRATOR, 1L, 'Before the PI') >> new Notified(view(REQUEST, REQUESTED), [OUT])

        then:
        1 * deliveries.deliver([OUT]) >> new DeliveryOutcome([DeliveryReceipt.sent()])

        then:
        1 * actionLog.record(record('REQUEST_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT')
                .done('Requested an assessment in Agile COE; 1 notification sent'))
        answer.assessment().status() == REQUESTED
        answer.assessment().requestNote() == 'Before the PI'
        json(answer).status == 'REQUESTED'
        json(answer).delivery == [sent: 1, recorded: 0, failed: 0, detail: null]
        created('request')
    }

    def "a request without a body has no note"() {
        when:
        controller.request(1L, null)

        then:
        1 * assessments.subjectOfProduct(1L) >> LEDGER
        1 * assessments.request(ADMINISTRATOR, 1L, null) >> new Notified(view(REQUEST, REQUESTED), [])
        1 * actionLog.record(record('REQUEST_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT')
                .done('Requested an assessment in Agile COE'))
    }

    def "a refused request is recorded as failed with the reason"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.request(1L, new AssessmentRequest(null))

        then:
        1 * assessments.subjectOfProduct(1L) >> LEDGER
        1 * assessments.request(VIEWED, 1L, null) >> { throw failure }
        1 * actionLog.record(record('REQUEST_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT').failed(failure.message))
        thrown(failure.class)

        where:
        failure << [new AccessDeniedException('You need the permission Request assessment for Ledger.'),
                    new IllegalStateException('An assessment of Ledger is already open.')]
    }

    def "a request for an unknown product is not found and nothing is recorded"() {
        when:
        controller.request(99L, null)

        then:
        1 * assessments.subjectOfProduct(99L) >> { throw new NoSuchElementException('Product 99 does not exist') }
        0 * assessments.request(*_)
        0 * actionLog._
        thrown(NoSuchElementException)
    }

    def "starting #what answers #status and records the people invited and the due day"() {
        given:
        def people = [new PersonRequest('Anna@bbh.com', 'Anna'), new PersonRequest('jan@bbh.com', null)]

        when:
        def answer = controller.start(1L, new StartRequest(DUE, 'lead@bbh.com', 'Hi team', people))

        then:
        1 * assessments.subjectOfProduct(1L) >> LEDGER
        1 * assessments.start(ADMINISTRATOR, 1L, new AssessmentOpening(DUE, 'lead@bbh.com', 'Hi team'),
                [new Person('Anna@bbh.com', 'Anna'), new Person('jan@bbh.com', null)]) >>
                new AssessmentStart(new AssessmentView(STARTED, AssessmentStatus.IN_PROGRESS,
                        new Participation(2, 0), false, null, null, 0), created, [OUT, OUT])
        1 * actionLog.record(record('START_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT')
                .done('Started the assessment in Agile COE with 2 people invited, responses due on 2026-12-29; ' +
                        '2 notifications: 2 sent'))
        answer.statusCode.value() == status
        answer.body.assessment().stage() == IN_PROGRESS
        answer.body.assessment().invited() == 2
        json(answer.body).invited == 2
        json(answer.body).delivery == [sent: 2, recorded: 0, failed: 0, detail: null]

        where:
        what                         | created || status
        'without a request'          | true    || 201
        'the requested assessment'   | false   || 200
    }

    def "starting without people invites nobody"() {
        when:
        controller.start(1L, new StartRequest(null, null, null, null))

        then:
        1 * assessments.subjectOfProduct(1L) >> LEDGER
        1 * assessments.start(ADMINISTRATOR, 1L, new AssessmentOpening(null, null, null), []) >>
                new AssessmentStart(new AssessmentView(STARTED, AssessmentStatus.IN_PROGRESS, new Participation(1, 0),
                        false, null, null, 0), false, [])
        1 * actionLog.record(record('START_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT')
                .done('Started the assessment in Agile COE with 1 person invited, responses due on 2026-12-29'))
    }

    def "cancelling passes the version on and records the cancellation"() {
        when:
        def answer = controller.cancel(7L, new VersionRequest(1L))

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * assessments.cancel(ADMINISTRATOR, 7L, 1L) >> view(STARTED.withStage(CANCELLED).withVersion(2L),
                NOT_STARTED)
        1 * actionLog.record(record('CANCEL_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT')
                .done('Cancelled the assessment in Agile COE'))
        answer.stage() == CANCELLED
        answer.version() == 2L
    }

    def "cancelling without a body has no version"() {
        when:
        controller.cancel(7L, null)

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * assessments.cancel(ADMINISTRATOR, 7L, null) >> { throw new IllegalStateException('stale') }
        1 * actionLog.record(record('CANCEL_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT').failed('stale'))
        thrown(IllegalStateException)
    }

    def "the participants answer with their progress and the personal link where the service gives one"() {
        given:
        assessments.participants(ADMINISTRATOR, 7L) >> [
                new ParticipantView(participant(9L, 'anna@bbh.com', null), LINK),
                new ParticipantView(participant(10L, 'jan@bbh.com', LocalDate.parse('2026-12-16'))
                        .reminded(Instant.parse('2026-12-16T08:00:00Z')), null)]

        expect:
        json(controller.participants(7L)) == [
                [id        : 9, email: 'anna@bbh.com', name: 'Name of anna@bbh.com', invitedAt: '2026-12-15T10:00:00Z',
                 completedOn: null, reminders: 0, remindedAt: null,
                 link      : LINK],
                [id        : 10, email: 'jan@bbh.com', name: 'Name of jan@bbh.com', invitedAt: '2026-12-15T10:00:00Z',
                 completedOn: '2026-12-16', reminders: 1, remindedAt: '2026-12-16T08:00:00Z', link: null]]
    }

    def "inviting more people answers how many were added, who was invited already and everybody invited"() {
        given:
        def people = [new PersonRequest('anna@bbh.com', null), new PersonRequest('jan@bbh.com; eva@bbh.com', null)]

        when:
        def answer = json(controller.invite(7L, new InviteRequest(people, 'Join us')))

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * assessments.invite(ADMINISTRATOR, 7L, [new Person('anna@bbh.com', null),
                                                   new Person('jan@bbh.com; eva@bbh.com', null)], 'Join us') >>
                new InvitationView(2, ['anna@bbh.com'],
                        [new ParticipantView(participant(9L, 'anna@bbh.com', null), null)], [OUT, OUT])

        then:
        1 * deliveries.deliver([OUT, OUT]) >> new DeliveryOutcome([DeliveryReceipt.sent(),
                                                                   DeliveryReceipt.failed('Not sent: timeout')])

        then:
        1 * actionLog.record(record('INVITE_AGILE_PARTICIPANTS', 'AGILE_PARTICIPANTS')
                .done('Invited 2 people to the assessment in Agile COE, 1 person already invited; ' +
                        '2 notifications: 1 sent; 1 not delivered: Not sent: timeout'))
        answer.delivery == [sent: 1, recorded: 0, failed: 1, detail: 'Not sent: timeout']
        answer.added == 2
        answer.alreadyInvited == ['anna@bbh.com']
        answer.participants*.email == ['anna@bbh.com']
    }

    def "inviting without anybody already invited does not mention them"() {
        when:
        controller.invite(7L, new InviteRequest(null, null))

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * assessments.invite(ADMINISTRATOR, 7L, [], null) >> new InvitationView(1, [], [], [OUT])
        1 * deliveries.deliver([OUT]) >> new DeliveryOutcome([DeliveryReceipt.recorded()])
        1 * actionLog.record(record('INVITE_AGILE_PARTICIPANTS', 'AGILE_PARTICIPANTS')
                .done('Invited 1 person to the assessment in Agile COE; 1 notification recorded, not sent ' +
                        'because no delivery address is configured'))
    }

    def "taking an invitation back answers nothing and is recorded #told"() {
        when:
        controller.removeParticipant(7L, 9L)

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * assessments.removeParticipant(ADMINISTRATOR, 7L, 9L) >> outgoing
        1 * actionLog.record(record('REMOVE_AGILE_PARTICIPANT', 'AGILE_PARTICIPANTS')
                .done('Took back an invitation to the assessment in Agile COE' + told))
        AgileAssessmentController.getMethod('removeParticipant', long, long).getAnnotation(ResponseStatus).value() ==
                HttpStatus.NO_CONTENT

        where:
        outgoing || told
        []       || ''
        [OUT]    || '; 1 notification sent'
    }

    def "reminders go to #who and the number reminded is answered and recorded"() {
        when:
        def answer = json(controller.remind(7L, body))

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * assessments.remind(ADMINISTRATOR, 7L, ids) >> new Notified(reminded, [OUT] * reminded)
        1 * actionLog.record(record('REMIND_AGILE_PARTICIPANTS', 'AGILE_PARTICIPANTS').done(details))
        answer == [reminded: reminded, delivery: [sent: reminded, recorded: 0, failed: 0, detail: null]]

        where:
        who                              | body                         | ids       | reminded || details
        'everybody pending without body' | null                         | null      | 3        || 'Sent 3 reminders' + FOR_ASSESSMENT
        'everybody pending'              | new RemindRequest(null)      | null      | 1        || 'Sent 1 reminder' + FOR_ASSESSMENT
        'the people chosen'              | new RemindRequest([9L, 10L]) | [9L, 10L] | 2        || 'Sent 2 reminders' + FOR_ASSESSMENT
        'nobody pending'                 | new RemindRequest(null)      | null      | 0        || 'Sent 0 reminders' + FOR_ASSESSMENT
    }

    def "reminders that were not all sent are recorded as recorded, with what happened to them"() {
        when:
        def answer = json(controller.remind(7L, null))

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * assessments.remind(ADMINISTRATOR, 7L, null) >> new Notified(2, [OUT, OUT])
        1 * deliveries.deliver([OUT, OUT]) >> new DeliveryOutcome(receipts)
        1 * actionLog.record(record('REMIND_AGILE_PARTICIPANTS', 'AGILE_PARTICIPANTS').done(details))
        answer.delivery == delivery

        where:
        receipts                                                   || details                                                                                                              | delivery
        [DeliveryReceipt.recorded(), DeliveryReceipt.recorded()]   || 'Recorded 2 reminders' + FOR_ASSESSMENT + ' (2 recorded, not sent because no delivery address is configured)'     | [sent: 0, recorded: 2, failed: 0, detail: null]
        [DeliveryReceipt.sent(), DeliveryReceipt.failed('Not sent: timeout')] || 'Recorded 2 reminders' + FOR_ASSESSMENT + ' (1 sent; 1 not delivered: Not sent: timeout)'                  | [sent: 1, recorded: 0, failed: 1, detail: 'Not sent: timeout']
    }

    def "the results of the ADX sample answer with rounded scores, shares in percent and the texts for reviewers"() {
        given:
        def questionnaire = AdxSample.questionnaire()
        def score = MaturityScore.of(questionnaire, AdxSample.responses(questionnaire))
        def previous = REQUEST.withId(3L).withStage(COMPLETED).withCompletedAt(Instant.parse('2026-06-30T12:00:00Z'))
                .withSnapshot(new AssessmentSnapshot(12, 1.954d, 3.1d, [new CategorySnapshot(1L, 1.876d, 0.1d)]))
        assessments.results(ADMINISTRATOR, 7L) >> new MaturityResultsView(STARTED, new Participation(25, 21), score,
                previous, texts)

        when:
        def answer = json(controller.results(7L))

        then:
        answer.keySet() == ['assessmentId', 'preliminary', 'responses', 'invited', 'overall', 'overallLabel',
                            'satisfaction', 'satisfactionDistribution', 'categories', 'distribution', 'unknown',
                            'previous', 'supportTopics', 'comments', 'supportTexts', 'uncertainPercent'] as Set
        answer.uncertainPercent == 25.0
        answer.assessmentId == 7
        answer.preliminary
        answer.responses == 21
        answer.invited == 25
        answer.overall == 2.23
        answer.overallLabel == 'Defined'
        answer.satisfaction == 3.52
        answer.satisfactionDistribution.sum() == 21
        answer.satisfactionDistribution.size() == 5
        answer.categories*.code == ['VD', 'AR', 'TE', 'OL', 'TX', 'CI']
        answer.categories[0].keySet() == ['categoryId', 'code', 'name', 'average', 'label', 'unknownShare',
                                          'previousAverage', 'questions', 'uncertain'] as Set
        answer.categories.every { it.uncertain == (it.unknownShare >= 25) }
        answer.categories[0].average == 2.21
        answer.categories[0].previousAverage == 1.88
        answer.categories[1].previousAverage == null
        answer.categories[5].average == 1.79
        answer.categories.every { it.unknownShare >= 0 && it.unknownShare <= 100 }
        answer.categories[0].questions[0].keySet() == ['questionId', 'code', 'title', 'shortTitle', 'average',
                                                       'label', 'unknownShare', 'counts', 'uncertain'] as Set
        answer.categories.collectMany { it.questions }.every { it.uncertain == (it.unknownShare >= 25) }
        answer.categories.collectMany { it.questions }.any { it.uncertain }
        answer.categories[0].questions[0].counts.size() == 6
        answer.categories.collectMany { it.questions }.every { (it.unknownShare as BigDecimal).scale() <= 1 }
        answer.distribution == [[level: 0, label: 'Non-existent', questions: 0],
                                [level: 1, label: 'Just started', questions: 4],
                                [level: 2, label: 'Defined', questions: 25],
                                [level: 3, label: 'Maturing', questions: 8],
                                [level: 4, label: 'Seasoned', questions: 1]]
        answer.unknown == [answers: 160, total: 798, share: 20.1]
        answer.previous == [assessmentId: 3, completedAt: '2026-06-30T12:00:00Z', overall: 1.95,
                            overallLabel: 'Defined']
        answer.supportTopics.every { it.keySet() == ['name', 'count', 'share'] as Set }
        answer.supportTopics*.count.sum() >= 1
        (answer.comments.size() > 0) == texts
        (answer.supportTexts.size() > 0) == texts
        answer.comments.every { it.keySet() == ['category', 'text'] as Set }

        where:
        texts << [true, false]
    }

    def "results without a previous snapshot have no comparison"() {
        given:
        def questionnaire = AdxSample.questionnaire()
        assessments.results(ADMINISTRATOR, 7L) >> new MaturityResultsView(STARTED.withStage(COMPLETED),
                new Participation(1, 0), MaturityScore.of(questionnaire, []), null, false)

        when:
        def answer = json(controller.results(7L))

        then:
        !answer.preliminary
        answer.responses == 0
        answer.overall == null
        answer.overallLabel == null
        answer.satisfaction == null
        answer.satisfactionDistribution == [0, 0, 0, 0, 0]
        answer.previous == null
        answer.categories.every { it.previousAverage == null && it.average == null && it.unknownShare == 0 }
        answer.unknown == [answers: 0, total: 0, share: 0.0]
        answer.supportTopics == []
    }

    def "the notifications of a product answer with what was sent to whom and how it was delivered"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)
        assessments.notifications(VIEWED, 1L) >> [
                new AgileNotification(12L, 1L, 7L, THRESHOLD_REACHED, 'lead@bbh.com', null, 'Ledger Squad: 70%',
                        'Good news!', [], RECORDED, 'Recorded, not sent: no delivery address is configured.',
                        Instant.parse('2026-12-16T10:00:00Z'), null),
                new AgileNotification(11L, 1L, 7L, INVITATION, 'anna@bbh.com', 'coach@bbh.com', 'Invitation',
                        'Hi', [XLSX, DOCX], FAILED, 'Timeout', Instant.parse('2026-12-15T10:00:00Z'), 'owner@bbh.com')]

        expect:
        json(controller.notifications(1L)) == [
                [id         : 12, assessmentId: 7, kind: 'THRESHOLD_REACHED', recipient: 'lead@bbh.com', copyTo: null,
                 subject    : 'Ledger Squad: 70%', body: 'Good news!', attachments: [], delivery: 'RECORDED',
                 deliveryDetail: 'Recorded, not sent: no delivery address is configured.',
                 createdAt  : '2026-12-16T10:00:00Z', createdBy: null],
                [id         : 11, assessmentId: 7, kind: 'INVITATION', recipient: 'anna@bbh.com',
                 copyTo     : 'coach@bbh.com', subject: 'Invitation', body: 'Hi', attachments: ['XLSX', 'DOCX'],
                 delivery   : 'FAILED', deliveryDetail: 'Timeout', createdAt: '2026-12-15T10:00:00Z',
                 createdBy  : 'owner@bbh.com']]
    }

    def "reading answers nothing to the action history"() {
        given:
        assessments.participants(*_) >> []
        assessments.notifications(*_) >> []

        when:
        controller.participants(7L)
        controller.notifications(1L)

        then:
        0 * actionLog._
    }

    def "the requests are read from the JSON the page sends"() {
        given:
        def mapper = JsonMapper.builder().build()

        expect:
        mapper.readValue('{"note": "Before the PI"}', AssessmentRequest) == new AssessmentRequest('Before the PI')
        mapper.readValue('''{"dueOn": "2026-12-29", "ownerEmail": "lead@bbh.com", "invitationText": null,
            "participants": [{"email": "anna@bbh.com", "name": "Anna"}]}''', StartRequest) ==
                new StartRequest(DUE, 'lead@bbh.com', null, [new PersonRequest('anna@bbh.com', 'Anna')])
        mapper.readValue('{"participants": [{"email": "jan@bbh.com", "name": null}], "message": "Hi"}',
                InviteRequest) == new InviteRequest([new PersonRequest('jan@bbh.com', null)], 'Hi')
        mapper.readValue('{"participantIds": null}', RemindRequest) == new RemindRequest(null)
        mapper.readValue('{"participantIds": [9, 10]}', RemindRequest) == new RemindRequest([9L, 10L])
        mapper.readValue('{"version": 3}', VersionRequest) == new VersionRequest(3L)
    }

    private ActionRecord record(String type, String resource) {
        ActionRecord.of(type, resource, 'Ledger', 3L).withProductId(1L).withUser(user)
    }

    private static boolean created(String method) {
        AgileAssessmentController.methods.find { it.name == method }.getAnnotation(ResponseStatus).value() ==
                HttpStatus.CREATED
    }

    private static AgileApplicationView application(status) {
        new AgileApplicationView(1L, 'LEDGER', 'Ledger', 'APM-0001', 3L, 'Custody', 'IT Shared Services', PROFILE,
                status)
    }

    private static AssessmentView view(MaturityAssessment assessment, status) {
        new AssessmentView(assessment, status, Participation.NONE, false, null, null, 0)
    }

    private static Participant participant(long id, String email, LocalDate completedOn) {
        new Participant(id, 7L, email, 'Name of ' + email, 'token-' + id, STARTED_AT, completedOn, 0, null)
    }

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
