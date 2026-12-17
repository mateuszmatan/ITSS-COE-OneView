package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot
import com.bbh.itss.coe.oneview.domain.agile.CategorySnapshot
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.Participation
import org.hibernate.SessionFactory
import org.hibernate.stat.Statistics
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import spock.lang.Specification

import java.sql.Date
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:agile-dashboard-adapter;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa',
        'spring.jpa.properties.hibernate.generate_statistics=true'])
@AutoConfigureTestDatabase(replace = NONE)
@Import([AgileDashboardPersistenceAdapter, AgileAssessmentPersistenceAdapter])
class AgileDashboardPersistenceAdapterSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final LocalDate TODAY = LocalDate.parse('2026-12-16')
    static final long FIRST_PRODUCT = 50_000L
    static final long FIRST_ASSESSMENT = 80_000L

    @Autowired
    AgileDashboardPersistenceAdapter dashboards

    @Autowired
    AgileAssessmentPersistenceAdapter assessments

    @Autowired
    TestEntityManager entities

    @Autowired
    JdbcTemplate jdbc

    def "every assessment that was not cancelled is read with its snapshot"() {
        given:
        def categories = categoryIds()
        def ledger = product(1, 'LEDGER')
        def funds = product(2, 'FUNDS')
        def completed = assessments.saveAssessment(MaturityAssessment.request(ledger, 'owner@bbh.com', null, 70,
                NOW.minusSeconds(86_400 * 90)).withStage(COMPLETED).withCompletedAt(NOW.minusSeconds(86_400 * 30))
                .withValidUntil(TODAY.plusMonths(5))
                .withSnapshot(new AssessmentSnapshot(9, 2.37d, 3.52d, [new CategorySnapshot(categories[0], 2.21d, 0.125d),
                                                                      new CategorySnapshot(categories[1], null, 1d)])))
        def running = assessments.saveAssessment(MaturityAssessment.request(ledger, 'owner@bbh.com', null, 70, NOW)
                .withStage(IN_PROGRESS).withDueOn(TODAY.plusDays(14)))
        def cancelled = assessments.saveAssessment(MaturityAssessment.request(funds, 'owner@bbh.com', null, 70, NOW)
                .withStage(CANCELLED).withCancelledAt(NOW))
        entities.clear()

        when:
        def found = dashboards.findAssessmentsNotCancelled()

        then:
        found.collectEntries { [(it.id()): it] } == [(completed.id()): completed, (running.id()): running]
        found.find { it.id() == completed.id() }.snapshot() == new AssessmentSnapshot(9, 2.37d, 3.52d,
                [new CategorySnapshot(categories[0], 2.21d, 0.125d), new CategorySnapshot(categories[1], null, 1d)]
                        .sort { it.categoryId() })
        found.find { it.id() == running.id() }.snapshot() == null
        !found*.id().contains(cancelled.id())
    }

    def "the participation of every assessment is counted by the database"() {
        given:
        def ledger = product(3, 'PAYMENTS')
        def first = assessments.saveAssessment(MaturityAssessment.request(ledger, 'owner@bbh.com', null, 70, NOW)
                .withStage(IN_PROGRESS))
        def second = assessments.saveAssessment(MaturityAssessment.request(ledger, 'owner@bbh.com', null, 70,
                NOW.plusSeconds(60)).withStage(REPORT_REQUESTED))
        participants(first.id(), 4, 3)
        participants(second.id(), 2, 0)

        when:
        def participation = dashboards.findParticipation()

        then:
        participation[first.id()] == new Participation(4, 3)
        participation[second.id()] == new Participation(2, 0)
    }

    def "a portfolio of a few hundred products with their assessments is read with one statement per kind of data"() {
        given:
        def categories = categoryIds()
        int products = 300
        (1..products).each { product(100 + it, "PRODUCT-$it".toString()) }
        List<Object[]> rows = []
        List<Object[]> scores = []
        (1..products).each { int index ->
            long productId = FIRST_PRODUCT + 100 + index
            long completedId = FIRST_ASSESSMENT + index * 3
            rows << assessmentRow(completedId, productId, 'COMPLETED', NOW.minusSeconds(86_400 * 200), 2.0d + (index % 3))
            categories.each { categoryId -> scores << ([completedId, categoryId, 2.5d, 0.1d] as Object[]) }
            rows << assessmentRow(completedId + 1, productId, index % 2 == 0 ? 'IN_PROGRESS' : 'CANCELLED', NOW, null)
        }
        jdbc.batchUpdate('INSERT INTO AGL_MATURITY_ASSESSMENT (ID, PRODUCT_ID, STAGE, REQUESTED_AT, REQUESTED_BY, ' +
                'THRESHOLD_PERCENT, COMPLETED_AT, VALID_UNTIL, RESPONSE_COUNT, OVERALL_SCORE, SATISFACTION_SCORE, ' +
                'CREATED_AT, UPDATED_AT) VALUES (?, ?, ?, ?, ?, 70, ?, ?, ?, ?, ?, ?, ?)', rows)
        jdbc.batchUpdate('INSERT INTO AGL_ASSESSMENT_CATEGORY (ASSESSMENT_ID, CATEGORY_ID, AVERAGE_SCORE, ' +
                'UNKNOWN_SHARE) VALUES (?, ?, ?, ?)', scores)
        (1..products).each { int index -> participants(FIRST_ASSESSMENT + index * 3, 5, index % 6) }
        entities.clear()
        Statistics statistics = entities.entityManager.entityManagerFactory.unwrap(SessionFactory).statistics
        statistics.clear()

        when:
        def found = dashboards.findAssessmentsNotCancelled().findAll { it.id() >= FIRST_ASSESSMENT }
        def statementsForAssessments = statistics.prepareStatementCount
        statistics.clear()
        def participation = dashboards.findParticipation()
        def statementsForParticipation = statistics.prepareStatementCount

        then:
        statementsForAssessments == 1
        statementsForParticipation == 1
        found.size() == products + products.intdiv(2)
        found.count { it.stage() == COMPLETED } == products
        found.findAll { it.stage() == COMPLETED }.every { it.snapshot().categories().size() == categories.size() }
        found.findAll { it.stage() == COMPLETED }*.snapshot()*.overall() as Set == [2.0d, 3.0d, 4.0d] as Set
        found.findAll { it.stage() == IN_PROGRESS }.every { it.snapshot() == null }
        (1..products).every { int index ->
            participation[FIRST_ASSESSMENT + index * 3] == new Participation(5, Math.min(index % 6, 5))
        }
    }

    private List<Long> categoryIds() {
        jdbc.queryForList('SELECT ID FROM AGL_CATEGORY ORDER BY POSITION, ID', Long)
    }

    private long product(int number, String code) {
        long id = FIRST_PRODUCT + number
        jdbc.update('INSERT INTO DSO_PRODUCT (ID, CODE, NAME, CREATED_AT, UPDATED_AT) VALUES (?, ?, ?, ' +
                'CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)', id, code, code.toLowerCase().capitalize())
        id
    }

    private void participants(long assessmentId, int invited, int responded) {
        jdbc.batchUpdate('INSERT INTO AGL_PARTICIPANT (ASSESSMENT_ID, EMAIL, TOKEN, INVITED_AT, COMPLETED_ON) ' +
                'VALUES (?, ?, ?, CURRENT_TIMESTAMP, ?)', (1..invited).collect { int person ->
            [assessmentId, "person$person@bbh.com".toString(), "token-$assessmentId-$person".toString(),
             person <= responded ? Date.valueOf(TODAY) : null] as Object[]
        })
    }

    private static Object[] assessmentRow(long id, long productId, String stage, Instant requestedAt, Double overall) {
        boolean completed = stage == 'COMPLETED'
        [id, productId, stage, Timestamp.from(requestedAt), 'owner@bbh.com',
         completed ? Timestamp.from(requestedAt.plusSeconds(86_400 * 30)) : null,
         completed ? Date.valueOf(TODAY.plusMonths(1)) : null, completed ? 5 : null, overall,
         completed ? 3.5d : null, Timestamp.from(NOW), Timestamp.from(NOW)] as Object[]
    }
}
