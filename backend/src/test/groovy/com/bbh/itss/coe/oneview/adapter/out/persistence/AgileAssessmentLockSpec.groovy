package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.agile.AnonymousResponse
import com.bbh.itss.coe.oneview.domain.agile.AssessmentOpening
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.catalog.Product
import com.bbh.itss.coe.oneview.domain.catalog.ServiceDraft
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import spock.lang.Specification
import spock.lang.Timeout

import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch

import static com.bbh.itss.coe.oneview.domain.agile.Agreement.YES
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.support.CatalogFixtures.details
import static com.bbh.itss.coe.oneview.support.Fixtures.settings
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE
import static org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:agile-assessment-lock;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa'])
@AutoConfigureTestDatabase(replace = NONE)
@Transactional(propagation = NOT_SUPPORTED)
@Import([DepartmentPersistenceAdapter, ProductPersistenceAdapter, AgileAssessmentPersistenceAdapter])
@Timeout(60)
class AgileAssessmentLockSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final LocalDate TODAY = LocalDate.parse('2026-12-16')
    static final long HOLD_MILLIS = 400
    static final AgileSettings SETTINGS = new AgileSettings(70, 6, 7, 14, null, null, 'Please take part.', null)

    @Autowired
    AgileAssessmentPersistenceAdapter assessments

    @Autowired
    ProductPersistenceAdapter products

    @Autowired
    JdbcTemplate jdbc

    @Autowired
    PlatformTransactionManager transactionManager

    def "a second request of a product waits for the first and then sees the assessment it opened"() {
        given:
        long product = taking('FIRST')
        def locked = new CountDownLatch(1)

        when: 'the first request locks the product, opens an assessment and commits a moment later'
        def first = CompletableFuture.runAsync {
            inTransaction {
                assessments.lockProduct(product)
                locked.countDown()
                Thread.sleep(HOLD_MILLIS)
                assessments.saveAssessment(MaturityAssessment.request(product, 'head@bbh.com', null, 70, NOW))
            }
        }
        locked.await()
        def second = CompletableFuture.supplyAsync {
            inTransaction {
                long asked = System.nanoTime()
                assessments.lockProduct(product)
                [waited: (System.nanoTime() - asked) / 1_000_000,
                 open  : assessments.findAssessments(product).count { it.open() }]
            }
        }
        first.join()
        def seen = second.join()

        then: 'the second one held back until the first committed, so its check for an open assessment refuses it'
        seen.waited >= HOLD_MILLIS / 2
        seen.open == 1
    }

    def "a response that comes while the report is requested waits and then finds the questionnaire closed"() {
        given:
        def running = started('CLOSING')
        def locked = new CountDownLatch(1)

        when: 'the report request locks the assessment, takes the snapshot and closes it a moment later'
        def request = CompletableFuture.runAsync {
            inTransaction {
                def assessment = assessments.lockAssessment(running.id()).get()
                locked.countDown()
                Thread.sleep(HOLD_MILLIS)
                assessments.saveAssessment(assessment.withStage(REPORT_REQUESTED))
            }
        }
        locked.await()
        def response = CompletableFuture.supplyAsync {
            inTransaction { assessments.lockAssessment(running.id()).get() }
        }
        request.join()

        then: 'the submit reads the closed stage after the lock and is refused'
        !response.join().takesResponses()
        response.join().stage() == REPORT_REQUESTED
    }

    def "a response that locks first is stored before the report request reads the responses for the snapshot"() {
        given:
        def running = started('ANSWERED')
        def locked = new CountDownLatch(1)

        when: 'the submit locks the assessment and stores its response a moment later'
        def submit = CompletableFuture.runAsync {
            inTransaction {
                assessments.lockAssessment(running.id()).get()
                locked.countDown()
                Thread.sleep(HOLD_MILLIS)
                assessments.saveResponse(new AnonymousResponse(1_234_567L, running.id(), ['Developer'], null, YES,
                        YES, YES, null, 4, 'Nothing', [], []))
            }
        }
        locked.await()
        def request = CompletableFuture.supplyAsync {
            inTransaction {
                assessments.lockAssessment(running.id())
                assessments.findResponses(running.id()).size()
            }
        }
        submit.join()

        then: 'the report request sees the response, so the snapshot holds it'
        request.join() == 1
    }

    def "an unknown assessment or product is not locked"() {
        expect:
        inTransaction { assessments.lockAssessment(999_999L) } == Optional.empty()
        inTransaction { assessments.lockProduct(999_999L) } == false
    }

    private <T> T inTransaction(Closure<T> work) {
        new TransactionTemplate(transactionManager).execute { work() }
    }

    private long taking(String code) {
        long product = inTransaction {
            products.save(Product.create(details(code: code, name: code.toLowerCase().capitalize()),
                    [new ServiceDraft(null, 'api', null, settings())], products)).id()
        }
        jdbc.update('''INSERT INTO AGL_APPLICATION (PRODUCT_ID, ENABLED, TEAM_NAME, CREATED_AT, UPDATED_AT)
                VALUES (?, 1, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)''', product, code)
        product
    }

    private MaturityAssessment started(String code) {
        long product = taking(code)
        inTransaction {
            def requested = assessments.saveAssessment(MaturityAssessment.request(product, 'head@bbh.com', null, 70,
                    NOW))
            assessments.saveAssessment(requested.start('owner@bbh.com', NOW, TODAY,
                    new AssessmentOpening(TODAY.plusDays(10), 'owner@bbh.com', null), SETTINGS))
        }.tap { assert it.stage() == IN_PROGRESS }
    }
}
