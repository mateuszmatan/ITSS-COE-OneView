package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.agile.AgileNotification
import com.bbh.itss.coe.oneview.domain.agile.AnonymousResponse
import com.bbh.itss.coe.oneview.domain.agile.AssessmentOpening
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus
import com.bbh.itss.coe.oneview.domain.agile.CategorySnapshot
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.domain.agile.DocumentKind
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.NotificationMessage
import com.bbh.itss.coe.oneview.domain.agile.Participant
import com.bbh.itss.coe.oneview.domain.agile.Participation
import com.bbh.itss.coe.oneview.domain.agile.ResponseAnswer
import com.bbh.itss.coe.oneview.domain.agile.ResponseComment
import com.bbh.itss.coe.oneview.domain.agile.ScoredResponse
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings
import com.bbh.itss.coe.oneview.domain.catalog.Product
import com.bbh.itss.coe.oneview.domain.catalog.ServiceDraft
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import spock.lang.Specification

import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.Agreement.NOT_SURE
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.NO
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.YES
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.INVITATION
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REMINDER
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.THRESHOLD_REACHED
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION
import static com.bbh.itss.coe.oneview.support.CatalogFixtures.details
import static com.bbh.itss.coe.oneview.support.Fixtures.settings
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:agile-assessment-adapter;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa'])
@AutoConfigureTestDatabase(replace = NONE)
@Import([DepartmentPersistenceAdapter, ProductPersistenceAdapter, AgileModelPersistenceAdapter,
        AgileAssessmentPersistenceAdapter, AgileNotificationPersistenceAdapter, AgileAssessmentLookupAdapter])
class AgileAssessmentPersistenceAdapterSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00.123456Z')
    static final LocalDate TODAY = LocalDate.parse('2026-12-16')
    static final AgileSettings SETTINGS = new AgileSettings(70, 6, 7, 14, null, null, 'Please take part.', null)

    @Autowired
    AgileAssessmentPersistenceAdapter assessments

    @Autowired
    AgileNotificationPersistenceAdapter notifications

    @Autowired
    AgileAssessmentLookupAdapter lookup

    @Autowired
    AgileModelPersistenceAdapter model

    @Autowired
    ProductPersistenceAdapter products

    @Autowired
    TestEntityManager entities

    @Autowired
    JdbcTemplate jdbc

    def "an assessment keeps every step of its life and its version grows with every change"() {
        given:
        def ledger = product('LEDGER')
        def requested = assessments.saveAssessment(MaturityAssessment.request(ledger, 'Anna@bbh.com',
                'Before the PI', 70, NOW))

        when:
        def started = assessments.saveAssessment(requested.start('owner@bbh.com', NOW.plusSeconds(60), TODAY,
                new AssessmentOpening(TODAY.plusDays(10), 'lead@bbh.com', 'Hi team'), SETTINGS)
                .withReportRequestedAt(NOW.plusSeconds(120)).withReportRequestedBy('owner@bbh.com')
                .withReportRecipient('coach@bbh.com').withReportNote('Please review')
                .withReviewStartedAt(NOW.plusSeconds(180)).withReviewer('coach@bbh.com')
                .withCompletedAt(NOW.plusSeconds(240)).withValidUntil(TODAY.plusMonths(6))
                .withThresholdReachedAt(NOW.plusSeconds(90)))
        entities.clear()

        then:
        requested.id() != null
        requested.version() == 0L
        started.version() == 1L
        assessments.loadAssessment(requested.id()).get() == started
        with(started) {
            productId() == ledger
            stage() == IN_PROGRESS
            requestedAt() == NOW
            requestedBy() == 'anna@bbh.com'
            requestNote() == 'Before the PI'
            startedAt() == NOW.plusSeconds(60)
            startedBy() == 'owner@bbh.com'
            ownerEmail() == 'lead@bbh.com'
            dueOn() == TODAY.plusDays(10)
            invitationText() == 'Hi team'
            thresholdPercent() == 70
            thresholdReachedAt() == NOW.plusSeconds(90)
            reportRequestedAt() == NOW.plusSeconds(120)
            reportRequestedBy() == 'owner@bbh.com'
            reportRecipient() == 'coach@bbh.com'
            reportNote() == 'Please review'
            reviewStartedAt() == NOW.plusSeconds(180)
            reviewer() == 'coach@bbh.com'
            completedAt() == NOW.plusSeconds(240)
            validUntil() == TODAY.plusMonths(6)
            cancelledAt() == null
            snapshot() == null
        }
    }

    def "a change made from an old version is refused"() {
        given:
        def requested = assessments.saveAssessment(MaturityAssessment.request(product('LEDGER'), 'anna@bbh.com', null,
                70, NOW))
        assessments.saveAssessment(requested.withRequestNote('First'))

        when:
        assessments.saveAssessment(requested.withRequestNote('Second'))

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == STALE_VERSION
    }

    def "the snapshot of an assessment is kept with one row per category, at six decimals"() {
        given:
        def categories = model.findCategories()*.id()
        def snapshot = new AssessmentSnapshot(21, 2.453125d, 3.523810d,
                [new CategorySnapshot(categories[0], 1.796296d, 0.123457d), new CategorySnapshot(categories[1], null, 0d)])
        def requested = assessments.saveAssessment(MaturityAssessment.request(product('LEDGER'), 'anna@bbh.com', null,
                70, NOW))

        when:
        def saved = assessments.saveAssessment(requested.withStage(COMPLETED).withSnapshot(snapshot))
        entities.clear()

        then:
        def loaded = assessments.loadAssessment(saved.id()).get()
        loaded.snapshot().responses() == 21
        loaded.snapshot().overall() == 2.453125d
        loaded.snapshot().satisfaction() == 3.52381d
        loaded.snapshot().categories() as Set == snapshot.categories() as Set
        jdbc.queryForList('SELECT CATEGORY_ID, AVERAGE_SCORE, UNKNOWN_SHARE FROM AGL_ASSESSMENT_CATEGORY ' +
                'WHERE ASSESSMENT_ID = ? ORDER BY CATEGORY_ID', saved.id())*.AVERAGE_SCORE*.toString() ==
                ['1.796296', null]
        jdbc.queryForObject('SELECT OVERALL_SCORE FROM AGL_MATURITY_ASSESSMENT WHERE ID = ?', BigDecimal,
                saved.id()) == 2.453125G
    }

    def "a snapshot value with more than six decimals is kept at six"() {
        given:
        def requested = assessments.saveAssessment(MaturityAssessment.request(product('LEDGER'), 'anna@bbh.com', null,
                70, NOW))

        when:
        def saved = assessments.saveAssessment(requested.withStage(COMPLETED)
                .withSnapshot(new AssessmentSnapshot(9, 97 / 54 as double, null, [])))
        entities.clear()

        then:
        assessments.loadAssessment(saved.id()).get().snapshot().overall() == 1.796296d
    }

    def "the assessments of a product come newest first"() {
        given:
        def productId = product('LEDGER')
        def old = assessments.saveAssessment(MaturityAssessment.request(productId, 'a@bbh.com', null, 70,
                NOW.minusSeconds(600)).withStage(COMPLETED))
        def newer = assessments.saveAssessment(MaturityAssessment.request(productId, 'a@bbh.com', null, 70, NOW))
        assessments.saveAssessment(MaturityAssessment.request(product('FUNDS'), 'a@bbh.com', null, 70, NOW))

        expect:
        assessments.findAssessments(productId)*.id() == [newer.id(), old.id()]
        assessments.loadAssessment(-1L).empty
    }

    def "the threshold is marked as reached only once"() {
        given:
        def assessment = assessments.saveAssessment(MaturityAssessment.request(product('LEDGER'), 'a@bbh.com', null,
                70, NOW).withStage(IN_PROGRESS))

        expect:
        assessments.markThresholdReached(assessment.id(), NOW.plusSeconds(5))
        !assessments.markThresholdReached(assessment.id(), NOW.plusSeconds(10))
        assessments.loadAssessment(assessment.id()).get().thresholdReachedAt() == NOW.plusSeconds(5)
    }

    def "participants are found by assessment, by address and by token, and complete only once"() {
        given:
        def assessment = running(product('LEDGER'))
        def anna = assessments.saveParticipant(invite(assessment.id(), 'anna@bbh.com', 'Anna', 'token-anna'))
        def jan = assessments.saveParticipant(invite(assessment.id(), 'jan@bbh.com', null, 'token-jan'))

        when:
        def completed = assessments.markCompleted(anna.id(), TODAY)
        def again = assessments.markCompleted(anna.id(), TODAY.plusDays(1))
        def reminded = assessments.saveParticipant(assessments.findParticipant('token-jan').get()
                .reminded(NOW.plusSeconds(30)))
        entities.clear()

        then:
        completed
        !again
        assessments.findParticipants(assessment.id())*.email() == ['anna@bbh.com', 'jan@bbh.com']
        assessments.findParticipants(assessment.id())[0] == new Participant(anna.id(), assessment.id(), 'anna@bbh.com',
                'Anna', 'token-anna', NOW, TODAY, 0, null)
        reminded == new Participant(jan.id(), assessment.id(), 'jan@bbh.com', null, 'token-jan', NOW, null, 1,
                NOW.plusSeconds(30))
        assessments.findInvitations(' Jan@BBH.com ')*.id() == [jan.id()]
        assessments.findInvitations(null) == []
        assessments.findParticipant('unknown').empty
        assessments.participation([assessment.id(), -1L]) == [(assessment.id()): new Participation(2, 1)]
        assessments.participation([]) == [:]
    }

    def "an invitation taken back is gone and an unknown one is not found"() {
        given:
        def assessment = running(product('LEDGER'))
        def jan = assessments.saveParticipant(invite(assessment.id(), 'jan@bbh.com', null, 'token-jan'))

        when:
        assessments.deleteParticipant(jan.id())
        assessments.deleteParticipant(-1L)

        then:
        assessments.findParticipants(assessment.id()) == []

        when:
        assessments.saveParticipant(jan)

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == "Participant ${jan.id()} does not exist"
    }

    def "the uploaded reports of assessments are counted"() {
        given:
        def first = running(product('LEDGER'))
        def second = running(product('FUNDS'))
        2.times { report(first.id()) }

        expect:
        assessments.reports([first.id(), second.id()]) == [(first.id()): 2]
        assessments.reports([]) == [:]
    }

    def "a response keeps its answers, including I don't know, its comments and nothing else"() {
        given:
        def assessment = running(product('LEDGER'))
        def questions = model.findQuestions()*.id().sort()
        def categories = model.findCategories()*.id().sort()
        def response = new AnonymousResponse(4_611_686_018_427_387_904L, assessment.id(), ['Developer', 'Tester'],
                'Custody IT', YES, NO, NOT_SURE, 'anna@bbh.com', 4, 'More time for refinement',
                [new ResponseAnswer(questions[0], 3), new ResponseAnswer(questions[1], null),
                 new ResponseAnswer(questions[2], 0)],
                [new ResponseComment(categories[0], 'Clear goals'), new ResponseComment(categories[2], 'Pairing')])

        when:
        assessments.saveResponse(response)
        entities.clear()

        then:
        assessments.responseExists(response.id())
        !assessments.responseExists(1L)
        assessments.findResponses(assessment.id()) == [new ScoredResponse(4, 'More time for refinement',
                response.answers(), response.comments())]
        entities.find(AgileResponseEntity, response.id()).toDomain() == response
        jdbc.queryForList('SELECT QUESTION_ID, ANSWER_LEVEL FROM AGL_RESPONSE_ANSWER ORDER BY QUESTION_ID')*.ANSWER_LEVEL ==
                [3, null, 0]
        jdbc.queryForMap('SELECT RESPONDENT_ROLES, WANTS_TEAM_RESULTS, WANTS_TO_SHARE_DETAILS FROM AGL_RESPONSE') ==
                [RESPONDENT_ROLES: 'Developer\nTester', WANTS_TEAM_RESULTS: 'YES', WANTS_TO_SHARE_DETAILS: 'NOT_SURE']
    }

    def "nothing stored links a response to the person who gave it"() {
        given:
        def assessment = running(product('LEDGER'))
        def anna = assessments.saveParticipant(invite(assessment.id(), 'anna@bbh.com', 'Anna', 'token-anna'))
        assessments.markCompleted(anna.id(), TODAY)
        def question = model.findQuestions()*.id().min()
        assessments.saveResponse(new AnonymousResponse(77_777L, assessment.id(), ['Developer'], null, YES, YES, YES,
                null, 5, 'Nothing', [new ResponseAnswer(question, 2)], []))
        entities.clear()

        expect: 'the response tables have no column for a person, a link, a token or a time'
        columns('AGL_RESPONSE') == ['ID', 'ASSESSMENT_ID', 'ORGANIZATION', 'RESPONDENT_ROLES', 'WANTS_TEAM_RESULTS',
                                    'WANTS_ORGANIZATION_RESULTS', 'WANTS_TO_SHARE_DETAILS', 'CONTACT', 'SATISFACTION',
                                    'SUPPORT_NEEDS']
        columns('AGL_RESPONSE_ANSWER') == ['RESPONSE_ID', 'QUESTION_ID', 'ANSWER_LEVEL']
        columns('AGL_RESPONSE_COMMENT') == ['RESPONSE_ID', 'CATEGORY_ID', 'COMMENT_TEXT']

        and: 'no foreign key joins a response and a participant'
        foreignKeys('AGL_RESPONSE%') == [['AGL_RESPONSE', 'AGL_MATURITY_ASSESSMENT'],
                                         ['AGL_RESPONSE_ANSWER', 'AGL_QUESTION'],
                                         ['AGL_RESPONSE_ANSWER', 'AGL_RESPONSE'],
                                         ['AGL_RESPONSE_COMMENT', 'AGL_CATEGORY'],
                                         ['AGL_RESPONSE_COMMENT', 'AGL_RESPONSE']] as Set
        foreignKeys('AGL_PARTICIPANT') == [['AGL_PARTICIPANT', 'AGL_MATURITY_ASSESSMENT']] as Set

        and: 'the participant keeps only the day of the response'
        jdbc.queryForObject('SELECT COMPLETED_ON FROM AGL_PARTICIPANT', LocalDate) == TODAY

        and: 'the mapped response has no field that could hold the person'
        AgileResponseEntity.declaredFields.findAll { !it.synthetic }*.name.sort() ==
                ['answers', 'assessmentId', 'comments', 'contact', 'fresh', 'id', 'organization', 'organizationResults',
                 'roles', 'satisfaction', 'shareDetails', 'supportNeeds', 'teamResults']
    }

    def "notifications of a product are read newest first, at most as many as asked for"() {
        given:
        def productId = product('LEDGER')
        def assessment = running(productId)
        def first = notifications.saveNotification(AgileNotification.of(productId, assessment.id(),
                new NotificationMessage(INVITATION, ['anna@bbh.com'], [], 'Invitation', 'Body ' * 2000),
                [DocumentKind.XLSX, DocumentKind.PPTX], DeliveryReceipt.recorded(), NOW, 'owner@bbh.com'))
        def second = notifications.saveNotification(AgileNotification.of(productId, assessment.id(),
                new NotificationMessage(REMINDER, ['anna@bbh.com', 'jan@bbh.com'], ['coach@bbh.com'], 'Reminder',
                        'Please respond.'), [], DeliveryReceipt.failed('Timeout'), NOW.plusSeconds(1), 'owner@bbh.com'))
        def third = notifications.saveNotification(AgileNotification.of(productId, assessment.id(),
                new NotificationMessage(THRESHOLD_REACHED, ['owner@bbh.com'], [], 'Reached', 'Good news!'), [],
                DeliveryReceipt.sent(), NOW.plusSeconds(1), null))
        notifications.saveNotification(AgileNotification.of(product('FUNDS'), null,
                new NotificationMessage(REMINDER, ['x@bbh.com'], [], 'Other', 'Other'), [], DeliveryReceipt.recorded(),
                NOW, null))
        entities.clear()

        when:
        def found = notifications.findNotifications(productId, 200)

        then:
        found*.id() == [third.id(), second.id(), first.id()]
        found[2] == first
        first.id() != null
        found[2].body().length() == 10_000
        found[2].attachments() == [DocumentKind.XLSX, DocumentKind.PPTX]
        found[1].recipient() == 'anna@bbh.com; jan@bbh.com'
        found[1].copyTo() == 'coach@bbh.com'
        found[1].deliveryDetail() == 'Timeout'
        found[0].createdBy() == null
        found[0].attachments() == []
        notifications.findNotifications(productId, 2)*.id() == [third.id(), second.id()]
        notifications.findNotifications(productId, 0)*.id() == [third.id()]
    }

    def "the status of a product is the one of its current assessment and people invited to one take part in it"() {
        given:
        def ledger = product('LEDGER')
        def funds = product('FUNDS')
        def cancelledOnly = product('ARCH')
        def running = running(ledger)
        def anna = assessments.saveParticipant(invite(running.id(), 'anna@bbh.com', null, 'token-anna'))
        assessments.saveParticipant(invite(running.id(), 'jan@bbh.com', null, 'token-jan'))
        def eva = assessments.saveParticipant(invite(running.id(), 'eva@bbh.com', null, 'token-eva'))
        assessments.markCompleted(anna.id(), TODAY)
        assessments.markCompleted(eva.id(), TODAY)
        assessments.saveAssessment(MaturityAssessment.request(ledger, 'a@bbh.com', null, 70, NOW.minusSeconds(900))
                .withStage(COMPLETED).withValidUntil(TODAY.minusDays(1)))
        assessments.saveAssessment(MaturityAssessment.request(funds, 'a@bbh.com', null, 70, NOW.minusSeconds(900))
                .withStage(COMPLETED).withValidUntil(TODAY.minusDays(1)))
        assessments.saveAssessment(MaturityAssessment.request(funds, 'a@bbh.com', null, 70, NOW)
                .withStage(CANCELLED))
        assessments.saveAssessment(MaturityAssessment.request(cancelledOnly, 'a@bbh.com', null, 70, NOW)
                .withStage(CANCELLED))
        entities.clear()

        expect:
        lookup.statusOfProducts(TODAY) == [(ledger): AssessmentStatus.IN_PROGRESS, (funds): AssessmentStatus.OVERDUE]

        when: 'the third of three responds'
        assessments.markCompleted(assessments.findParticipant('token-jan').get().id(), TODAY)

        then:
        lookup.statusOfProducts(TODAY)[ledger] == AssessmentStatus.READY_FOR_REVIEW
        lookup.participatedProducts(' ANNA@bbh.com ') == [ledger] as Set
        lookup.participatedProducts('nobody@bbh.com') == [] as Set
        lookup.participatedProducts(null) == [] as Set
    }

    def "a requested assessment due in the past is overdue"() {
        given:
        def ledger = product('LEDGER')
        assessments.saveAssessment(MaturityAssessment.request(ledger, 'a@bbh.com', null, 70, NOW)
                .withStage(REQUESTED).withDueOn(TODAY.minusDays(1)))

        expect:
        lookup.statusOfProducts(TODAY) == [(ledger): AssessmentStatus.OVERDUE]
    }

    private MaturityAssessment running(long productId) {
        assessments.saveAssessment(MaturityAssessment.request(productId, 'a@bbh.com', null, 70, NOW)
                .withStage(IN_PROGRESS).withDueOn(TODAY.plusDays(10)))
    }

    private long product(String code) {
        products.save(Product.create(details(code: code, name: code.toLowerCase().capitalize()),
                [new ServiceDraft(null, 'api', null, settings())], products)).id()
    }

    private void report(long assessmentId) {
        jdbc.update('INSERT INTO AGL_REPORT (ASSESSMENT_ID, FILE_NAME, CONTENT_TYPE, FILE_SIZE, CONTENT, UPLOADED_BY, ' +
                "UPLOADED_AT) VALUES (?, 'report.pdf', 'application/pdf', 3, X'010203', 'coach@bbh.com', " +
                'CURRENT_TIMESTAMP)', assessmentId)
    }

    private List<String> columns(String table) {
        jdbc.queryForList('SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = ? ' +
                'ORDER BY ORDINAL_POSITION', String, table)
    }

    private Set<List<String>> foreignKeys(String tables) {
        jdbc.queryForList('SELECT TC.TABLE_NAME, UC.TABLE_NAME AS REFERENCED FROM ' +
                'INFORMATION_SCHEMA.REFERENTIAL_CONSTRAINTS RC ' +
                'JOIN INFORMATION_SCHEMA.TABLE_CONSTRAINTS TC ON TC.CONSTRAINT_NAME = RC.CONSTRAINT_NAME ' +
                'JOIN INFORMATION_SCHEMA.TABLE_CONSTRAINTS UC ON UC.CONSTRAINT_NAME = RC.UNIQUE_CONSTRAINT_NAME ' +
                'WHERE TC.TABLE_NAME LIKE ?', tables).collect { [it.TABLE_NAME, it.REFERENCED] } as Set
    }

    private static Participant invite(long assessmentId, String email, String name, String token) {
        new Participant(null, assessmentId, email, name, token, NOW, null, 0, null)
    }
}
