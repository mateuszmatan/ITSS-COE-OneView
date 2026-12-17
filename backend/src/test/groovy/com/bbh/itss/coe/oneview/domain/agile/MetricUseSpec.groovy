package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.MetricStatus.IMPLEMENTED
import static com.bbh.itss.coe.oneview.domain.agile.MetricStatus.NONE
import static com.bbh.itss.coe.oneview.domain.agile.MetricStatus.PLANNED
import static com.bbh.itss.coe.oneview.domain.agile.MetricsSample.MEASURED
import static com.bbh.itss.coe.oneview.domain.agile.MetricsSample.change
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class MetricUseSpec extends Specification {

    static final String URL = 'https://grafana.bbh.com/d/reviews'

    def "a metric that is not used yet is not implemented, has nothing and was never saved"() {
        when:
        def use = MetricUse.none(7L, 'M03')

        then:
        use.productId() == 7L
        use.metricCode() == 'M03'
        use.status() == NONE
        [use.owner(), use.implementedSince(), use.notes(), use.unit(), use.target(), use.betterWhen(), use.version(),
         use.updatedAt()].every { it == null }
        use.evidence() == []
        use.measurements() == []
        !use.stored()
        use.latest().empty
    }

    def "texts are trimmed, numbers lose trailing zeros and the measurements are sorted oldest first"() {
        when:
        def use = new MetricUse(1L, 'M01', PLANNED, '  Anna ', null, '  ', ' h ', new BigDecimal('4.5000'), null, null,
                [new MetricMeasurement(MEASURED, new BigDecimal('100.00')),
                 new MetricMeasurement(MEASURED.minusDays(1), new BigDecimal('1E+2'))], 0L, null)

        then:
        use.owner() == 'Anna'
        use.notes() == null
        use.unit() == 'h'
        use.target().toString() == '4.5'
        use.evidence() == []
        use.measurements()*.date() == [MEASURED.minusDays(1), MEASURED]
        use.measurements()*.value()*.toString() == ['100', '100']
        use.latest().get().date() == MEASURED
        use.stored()
    }

    def "a change replaces every field but the measurements and keeps the version for the store to move on"() {
        given:
        def current = MetricsSample.reviewTime()
        def evidence = [new MetricEvidence(' Board ', " $URL "), new MetricEvidence(null, 'http://jira.bbh.com/b/1')]

        when:
        def changed = current.change(3L, change(status: PLANNED, owner: ' Jan ', unit: '%', notes: 'Weekly',
                target: new BigDecimal('80.10'), betterWhen: BetterWhen.HIGHER,
                implementedSince: LocalDate.parse('2026-01-05'), evidence: evidence))

        then:
        changed.status() == PLANNED
        changed.owner() == 'Jan'
        changed.unit() == '%'
        changed.notes() == 'Weekly'
        changed.target() == new BigDecimal('80.1')
        changed.betterWhen() == BetterWhen.HIGHER
        changed.implementedSince() == LocalDate.parse('2026-01-05')
        changed.evidence() == [new MetricEvidence('Board', URL), new MetricEvidence(null, 'http://jira.bbh.com/b/1')]
        changed.measurements() == current.measurements()
        changed.version() == 3L
        changed.updatedAt() == current.updatedAt()
        changed.productId() == current.productId()
        changed.metricCode() == 'M01'
    }

    def "a change made on another version than the stored one is refused: #expected"() {
        when:
        use.change(expected, change())

        then:
        def stale = thrown(IllegalStateException)
        stale.message == STALE_VERSION

        where:
        use                         | expected
        MetricsSample.reviewTime()  | 2L
        MetricsSample.reviewTime()  | null
        MetricUse.none(1L, 'M01')   | 0L
    }

    def "the first change of a metric that is not used yet carries no version"() {
        expect:
        MetricUse.none(1L, 'M02').change(null, change(status: NONE, evidence: [new MetricEvidence(null, URL)]))
                .evidence()*.url() == [URL]
    }

    def "every field that does not fit is reported with its name"() {
        when:
        MetricUse.none(1L, 'M01').change(null, change(status: null, owner: 'o' * 201, notes: 'n' * 4001,
                unit: 'u' * 51, target: new BigDecimal('0.12345'),
                evidence: [new MetricEvidence('l' * 201, 'ftp://files.bbh.com/a'), null,
                           new MetricEvidence('Empty', '  '), new MetricEvidence(null, 'https://bbh.com/' + 'a' * 2000),
                           new MetricEvidence(null, 'https://bbh.com/a b'),
                           new MetricEvidence(null, 'https://bbh.com/<script>')]))

        then:
        def invalid = thrown(InvalidRequestException)
        invalid.problems() == [
                new FieldProblem('status', 'choose the status of the metric'),
                new FieldProblem('owner', 'is too long: it may take at most 200 bytes'),
                new FieldProblem('notes', 'is too long: it may take at most 4000 bytes'),
                new FieldProblem('unit', 'is too long: it may take at most 50 bytes'),
                new FieldProblem('target', MetricUse.NUMBER_MESSAGE),
                new FieldProblem('evidence[0].label', 'is too long: it may take at most 200 bytes'),
                new FieldProblem('evidence[0].url', MetricUse.URL_MESSAGE),
                new FieldProblem('evidence[1].url', 'enter the address of the evidence'),
                new FieldProblem('evidence[2].url', 'enter the address of the evidence'),
                new FieldProblem('evidence[3].url', 'is too long: it may take at most 2000 bytes'),
                new FieldProblem('evidence[4].url', MetricUse.URL_MESSAGE),
                new FieldProblem('evidence[5].url', MetricUse.URL_MESSAGE)]
    }

    def "the texts may take exactly their limits and at most 50 links are kept"() {
        given:
        def links = (1..50).collect { new MetricEvidence("Link $it", "$URL/$it") }

        when:
        def changed = MetricUse.none(1L, 'M01').change(null, change(owner: 'o' * 200, notes: 'n' * 4000,
                unit: 'u' * 50, target: new BigDecimal('999999999999999.9999'), evidence: links))
        MetricUse.none(1L, 'M01').change(null, change(evidence: links + [new MetricEvidence(null, URL)]))

        then:
        changed.evidence().size() == 50
        changed.target() == new BigDecimal('999999999999999.9999')
        def invalid = thrown(InvalidRequestException)
        invalid.problems() == [new FieldProblem('evidence', 'may hold at most 50 links')]
    }

    def "numbers are limited to the 15 digits before and 4 after the decimal point of the database: #value"() {
        when:
        MetricUse.none(1L, 'M01').change(null, change(target: new BigDecimal(value)))

        then:
        def invalid = thrown(InvalidRequestException)
        invalid.problems() == [new FieldProblem('target', MetricUse.NUMBER_MESSAGE)]

        where:
        value << ['1000000000000000', '0.00001', '-1234567890123456.5', '1E+15']
    }

    def "negative numbers and zero are measured values like any other"() {
        expect:
        MetricUse.none(1L, 'M01').measured(MEASURED, new BigDecimal(value)).measurements()*.value()*.toPlainString() ==
                [plain]

        where:
        value       || plain
        '-12.5000'  || '-12.5'
        '0.0000'    || '0'
        '1E+3'      || '1000'
        '0.0001'    || '0.0001'
    }

    def "a measurement on a new day is added and a measurement on the same day replaces the earlier value"() {
        given:
        def use = MetricsSample.reviewTime()

        when:
        def added = use.measured(MEASURED.plusDays(7), new BigDecimal('3.75'))
        def replaced = added.measured(MEASURED, new BigDecimal('5'))

        then:
        added.measurements().collect { [it.date(), it.value()] } == [[MEASURED.minusDays(7), new BigDecimal('6.25')],
                                                                     [MEASURED, new BigDecimal('4.5')],
                                                                     [MEASURED.plusDays(7), new BigDecimal('3.75')]]
        replaced.measurements().collect { [it.date(), it.value()] } == [[MEASURED.minusDays(7), new BigDecimal('6.25')],
                                                                        [MEASURED, new BigDecimal('5')],
                                                                        [MEASURED.plusDays(7), new BigDecimal('3.75')]]
        replaced.latest().get().value() == new BigDecimal('3.75')
        replaced.status() == use.status()
        replaced.version() == use.version()
    }

    def "a measurement needs a value that fits the database"() {
        when:
        MetricsSample.reviewTime().measured(MEASURED, value)

        then:
        def invalid = thrown(InvalidRequestException)
        invalid.problems() == [new FieldProblem('value', message)]

        where:
        value                        || message
        null                         || 'enter the measured value'
        new BigDecimal('1.123456')   || MetricUse.NUMBER_MESSAGE
    }

    def "removing a measurement keeps the others and removing a day without one changes nothing"() {
        given:
        def use = MetricsSample.reviewTime()

        expect:
        use.withoutMeasurement(MEASURED).measurements()*.date() == [MEASURED.minusDays(7)]
        use.withoutMeasurement(MEASURED.plusDays(1)) == use
        use.measurement(MEASURED).get().value() == new BigDecimal('4.5')
        use.measurement(MEASURED.plusDays(1)).empty
    }

    def "a used metric is described for the reports with the title and perspectives of the catalogue"() {
        when:
        def implemented = MetricsSample.reviewTime().implemented(MetricsSample.CATALOGUE)

        then:
        implemented == new ImplementedMetric('M01', 'Code Review Time', ['Quality & Stability', 'Team Efficacy'],
                IMPLEMENTED, MetricsSample.reviewTime().evidence(), 'h', MEASURED, new BigDecimal('4.5'))
        implemented.current() == '4.5 h'
        MetricUse.none(1L, 'M03').implemented(MetricsSample.CATALOGUE) == new ImplementedMetric('M03', 'Cycle Time',
                ['Flow & Speed'], NONE, [], null, null, null)
    }

    def "a reading names the value with the unit of the metric"() {
        expect:
        MetricsSample.reviewTime().reading(new BigDecimal('4.50')) == '4.5 h'
        MetricUse.none(1L, 'M01').reading(new BigDecimal('12')) == '12'
    }
}
