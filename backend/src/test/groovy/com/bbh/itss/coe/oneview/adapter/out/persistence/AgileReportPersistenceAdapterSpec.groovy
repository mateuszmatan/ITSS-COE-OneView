package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.UploadedReport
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

import static com.bbh.itss.coe.oneview.support.CatalogFixtures.details
import static com.bbh.itss.coe.oneview.support.Fixtures.settings
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:agile-report-adapter;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa'])
@AutoConfigureTestDatabase(replace = NONE)
@Import([DepartmentPersistenceAdapter, ProductPersistenceAdapter, AgileAssessmentPersistenceAdapter,
        AgileReportPersistenceAdapter])
class AgileReportPersistenceAdapterSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00.123456Z')
    static final byte[] PDF = '%PDF-1.7 the final report'.bytes

    @Autowired
    AgileReportPersistenceAdapter reports

    @Autowired
    AgileAssessmentPersistenceAdapter assessments

    @Autowired
    ProductPersistenceAdapter products

    @Autowired
    TestEntityManager entities

    @Autowired
    JdbcTemplate jdbc

    def "a final report is stored with its content and listed without it, the newest first"() {
        given:
        long assessmentId = assessment(product('LEDGER'))
        long otherId = assessment(product('FUNDS'))

        when:
        def first = reports.saveReport(report(assessmentId, 'Final report.pdf', NOW, 'Agreed with the team'), PDF)
        def second = reports.saveReport(report(assessmentId, 'Final report v2.pdf', NOW.plusSeconds(60), null),
                '%PDF-1.7 v2'.bytes)
        reports.saveReport(report(otherId, 'Other.pdf', NOW, null), PDF)
        entities.clear()

        then:
        first.id() != null
        first == new UploadedReport(first.id(), assessmentId, 'Final report.pdf', 'application/pdf', PDF.length,
                'Agreed with the team', 'coach@bbh.com', NOW)
        reports.findReports(assessmentId) == [second, first]
        reports.loadReport(first.id()).get() == first
        reports.loadContent(first.id()) == PDF
        reports.loadContent(second.id()) == '%PDF-1.7 v2'.bytes
        jdbc.queryForObject('SELECT FILE_SIZE FROM AGL_REPORT WHERE ID = ?', Long, first.id()) == PDF.length
    }

    def "an unknown report has neither metadata nor content"() {
        expect:
        reports.loadReport(999_999L).isEmpty()
        reports.findReports(999_999L) == []

        when:
        reports.loadContent(999_999L)

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == 'Report 999999 does not exist'
    }

    def "the reports of an assessment count for its view"() {
        given:
        long assessmentId = assessment(product('LEDGER'))
        reports.saveReport(report(assessmentId, 'a.pdf', NOW, null), PDF)
        reports.saveReport(report(assessmentId, 'b.pdf', NOW, null), PDF)

        expect:
        assessments.reports([assessmentId]) == [(assessmentId): 2]
    }

    private long product(String code) {
        products.save(Product.create(details(code: code, name: code.toLowerCase().capitalize()),
                [new ServiceDraft(null, 'api', null, settings())], products)).id()
    }

    private long assessment(long productId) {
        assessments.saveAssessment(MaturityAssessment.request(productId, 'owner@bbh.com', null, 70, NOW)).id()
    }

    private static UploadedReport report(long assessmentId, String name, Instant at, String note) {
        new UploadedReport(null, assessmentId, name, 'application/pdf', PDF.length, note, 'coach@bbh.com', at)
    }
}
