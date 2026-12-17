package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.agile.BetterWhen
import com.bbh.itss.coe.oneview.domain.agile.MetricEvidence
import com.bbh.itss.coe.oneview.domain.agile.MetricMeasurement
import com.bbh.itss.coe.oneview.domain.agile.MetricStatus
import com.bbh.itss.coe.oneview.domain.agile.MetricUse
import com.bbh.itss.coe.oneview.domain.catalog.Product
import com.bbh.itss.coe.oneview.domain.catalog.ServiceDraft
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import spock.lang.Specification

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION
import static com.bbh.itss.coe.oneview.support.CatalogFixtures.details
import static com.bbh.itss.coe.oneview.support.Fixtures.settings
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:agile-metric-adapter;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa'])
@AutoConfigureTestDatabase(replace = NONE)
@Import([DepartmentPersistenceAdapter, ProductPersistenceAdapter, AgileMetricPersistenceAdapter])
class AgileMetricPersistenceAdapterSpec extends Specification {

    static final LocalDate MONDAY = LocalDate.parse('2026-12-14')
    static final LocalDate EARLIER = LocalDate.parse('2026-11-30')
    static final MetricEvidence BOARD = new MetricEvidence('Review board', 'https://grafana.bbh.com/d/reviews')
    static final MetricEvidence TICKET = new MetricEvidence(null, 'https://jira.bbh.com/browse/ADX-1')

    @Autowired
    AgileMetricPersistenceAdapter metrics

    @Autowired
    ProductPersistenceAdapter products

    @Autowired
    TestEntityManager entities

    @Autowired
    JdbcTemplate jdbc

    def "a new use of a metric is stored with its evidence in order and its measurements"() {
        given:
        long ledger = product('LEDGER')
        def use = MetricUse.none(ledger, 'M01').change(null, change([TICKET, BOARD]))
                .measured(MONDAY, 4.5G).measured(EARLIER, 6.25G)

        when:
        def saved = metrics.saveMetric(use)
        entities.clear()
        def loaded = metrics.findMetric(ledger, 'M01').get()

        then:
        saved.version() == 0L
        saved.updatedAt() != null
        loaded == saved
        with(loaded) {
            productId() == ledger
            metricCode() == 'M01'
            status() == MetricStatus.IMPLEMENTED
            owner() == 'Anna Kowalska'
            implementedSince() == LocalDate.parse('2026-01-05')
            notes() == 'Measured from the pull requests'
            unit() == 'h'
            target() == 4G
            betterWhen() == BetterWhen.LOWER
            evidence() == [TICKET, BOARD]
            measurements() == [new MetricMeasurement(EARLIER, 6.25G), new MetricMeasurement(MONDAY, 4.5G)]
        }
        jdbc.queryForList('SELECT POSITION, URL FROM AGL_METRIC_EVIDENCE ORDER BY POSITION')*.URL ==
                [TICKET.url(), BOARD.url()]
        jdbc.queryForObject('SELECT METRIC_OWNER FROM AGL_METRIC', String) == 'Anna Kowalska'
        jdbc.queryForObject('SELECT TARGET_VALUE FROM AGL_METRIC', BigDecimal).compareTo(4G) == 0
    }

    def "the metrics of a product are listed by code and an unknown metric is not there"() {
        given:
        long ledger = product('LEDGER')
        long funds = product('FUNDS')
        metrics.saveMetric(MetricUse.none(ledger, 'M10'))
        metrics.saveMetric(MetricUse.none(ledger, 'M02').change(null, change([BOARD])))
        metrics.saveMetric(MetricUse.none(funds, 'M01'))
        entities.clear()

        expect:
        metrics.findMetrics(ledger)*.metricCode() == ['M02', 'M10']
        metrics.findMetrics(funds)*.metricCode() == ['M01']
        metrics.findMetrics(999_999L) == []
        metrics.findMetric(ledger, 'M01').isEmpty()
        metrics.findMetric(funds, 'M01').get().status() == MetricStatus.NONE
    }

    def "changing the evidence or a measurement moves the version and the time of the last change"() {
        given:
        long ledger = product('LEDGER')
        def first = metrics.saveMetric(MetricUse.none(ledger, 'M01').change(null, change([TICKET, BOARD]))
                .measured(MONDAY, 4.5G))
        entities.clear()

        when:
        def reordered = metrics.saveMetric(first.change(first.version(), change([BOARD])))
        entities.clear()
        def measured = metrics.saveMetric(reordered.measured(MONDAY, 3G))
        entities.clear()
        def removed = metrics.saveMetric(measured.withoutMeasurement(MONDAY))
        entities.clear()

        then:
        reordered.version() == first.version() + 1
        reordered.updatedAt().isAfter(first.updatedAt())
        reordered.evidence() == [BOARD]
        measured.version() == reordered.version() + 1
        measured.updatedAt().isAfter(reordered.updatedAt())
        measured.measurements() == [new MetricMeasurement(MONDAY, 3G)]
        removed.version() == measured.version() + 1
        removed.measurements() == []
        metrics.findMetric(ledger, 'M01').get() == removed
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_METRIC_EVIDENCE', Integer) == 1
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_METRIC_MEASUREMENT', Integer) == 0
    }

    def "saving the same values again keeps the version"() {
        given:
        long ledger = product('LEDGER')
        def first = metrics.saveMetric(MetricUse.none(ledger, 'M01').change(null, change([BOARD]))
                .measured(MONDAY, 4.5G))
        entities.clear()

        when:
        def again = metrics.saveMetric(first.measured(MONDAY, 4.50G))
        entities.clear()

        then:
        again.version() == first.version()
        again == first
    }

    def "a change on an old version or on a use that is gone is refused"() {
        given:
        long ledger = product('LEDGER')
        def first = metrics.saveMetric(MetricUse.none(ledger, 'M01'))
        metrics.saveMetric(first.change(0L, change([])))
        entities.clear()

        when:
        metrics.saveMetric(first.withNotes('late'))

        then:
        def stale = thrown(IllegalStateException)
        stale.message == STALE_VERSION

        when:
        metrics.saveMetric(MetricUse.none(ledger, 'M02').withVersion(0L))

        then:
        def gone = thrown(IllegalStateException)
        gone.message == STALE_VERSION
    }

    def "the metrics of a deleted product go with it"() {
        given:
        long ledger = product('LEDGER')
        metrics.saveMetric(MetricUse.none(ledger, 'M01').change(null, change([BOARD])).measured(MONDAY, 1G))
        entities.clear()

        when:
        jdbc.update('DELETE FROM DSO_PRODUCT WHERE ID = ?', ledger)

        then:
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_METRIC', Integer) == 0
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_METRIC_EVIDENCE', Integer) == 0
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_METRIC_MEASUREMENT', Integer) == 0
    }

    private long product(String code) {
        products.save(Product.create(details(code: code, name: code.toLowerCase().capitalize()),
                [new ServiceDraft(null, 'api', null, settings())], products)).id()
    }

    private static MetricUse.Change change(List<MetricEvidence> evidence) {
        new MetricUse.Change(MetricStatus.IMPLEMENTED, 'Anna Kowalska', LocalDate.parse('2026-01-05'),
                'Measured from the pull requests', 'h', 4.0000G, BetterWhen.LOWER, evidence)
    }
}
