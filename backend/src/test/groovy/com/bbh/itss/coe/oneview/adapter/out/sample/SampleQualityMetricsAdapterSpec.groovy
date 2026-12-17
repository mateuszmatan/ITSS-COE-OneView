package com.bbh.itss.coe.oneview.adapter.out.sample

import com.bbh.itss.coe.oneview.domain.qa.DefectSeverity
import com.bbh.itss.coe.oneview.domain.qa.QualityMeasurement
import com.bbh.itss.coe.oneview.domain.qa.QualityRange
import com.bbh.itss.coe.oneview.domain.qa.QualityStatus
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets
import com.bbh.itss.coe.oneview.domain.qa.QualityTotals
import com.bbh.itss.coe.oneview.domain.qa.QualityTrendPoint
import spock.lang.Specification

import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.CRITICAL
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_180
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_30
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_365
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_7
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_90
import static com.bbh.itss.coe.oneview.domain.qa.QualitySource.SAMPLE
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.AT_RISK
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.NEEDS_ATTENTION
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.ON_TARGET

class SampleQualityMetricsAdapterSpec extends Specification {

    static final LocalDate TODAY = LocalDate.parse('2026-12-15')
    static final List<Long> PRODUCTS = (1L..40L).toList() + [977L, 10_000_019L]

    def adapter = adapterOn('2026-12-15T10:00:00Z')

    def "the figures are marked as sample data"() {
        expect:
        adapter.source() == SAMPLE
    }

    def "the same application, range and day always give the same figures"() {
        given:
        def later = adapterOn('2026-12-15T23:59:59Z')

        expect:
        QualityRange.values().every { range ->
            PRODUCTS.every { adapter.measure(it, range) == later.measure(it, range) }
        }
        adapter.measure(7L, DAYS_30) == adapter.measure(7L, DAYS_30)
    }

    def "applications differ from each other"() {
        expect:
        PRODUCTS.collect { adapter.measure(it, DAYS_30).figures() }.toSet().size() == PRODUCTS.size()
    }

    def "the trend of #range has #count buckets by #unit, from #first to #last"() {
        when:
        def trend = adapter.measure(12L, range).trend()

        then:
        trend.size() == count
        trend.first().date() == LocalDate.parse(first)
        trend.last().date() == LocalDate.parse(last)
        trend*.date() == trend*.date().toSorted().unique()

        where:
        range    || count | unit    | first        | last
        DAYS_7   || 7     | 'day'   | '2026-12-09' | '2026-12-15'
        DAYS_30  || 30    | 'day'   | '2026-11-16' | '2026-12-15'
        DAYS_90  || 13    | 'week'  | '2026-09-17' | '2026-12-09'
        DAYS_180 || 26    | 'week'  | '2026-06-19' | '2026-12-09'
        DAYS_365 || 12    | 'month' | '2025-12-16' | '2026-11-16'
    }

    def "every bucket of #range adds up for every application"() {
        expect:
        PRODUCTS.every { productId ->
            adapter.measure(productId, range).trend().every { point ->
                point.passed() + point.failed() == point.automatedExecutions() + point.manualExecutions() &&
                        [point.passed(), point.failed(), point.automatedExecutions(), point.manualExecutions(),
                         point.openDefects(), point.newDefects(), point.resolvedDefects()].every { it >= 0 } &&
                        point.testCases() > 0 && point.automatedTestCases() <= point.testCases()
            }
        }

        where:
        range << QualityRange.values()
    }

    def "the totals of #range are the sum of its trend"() {
        expect:
        PRODUCTS.every { productId ->
            def measurement = adapter.measure(productId, range)
            def figures = measurement.figures()
            def trend = measurement.trend()
            figures.automatedExecutions() == trend*.automatedExecutions().sum() &&
                    figures.manualExecutions() == trend*.manualExecutions().sum() &&
                    figures.passed() == trend*.passed().sum() &&
                    figures.failed() == trend*.failed().sum() &&
                    figures.passed() + figures.failed() == figures.testExecutions() &&
                    figures.automatedExecutions() + figures.manualExecutions() == figures.testExecutions() &&
                    figures.testCases() == trend.last().testCases() &&
                    figures.testExecutions() > 0
        }

        where:
        range << QualityRange.values()
    }

    def "the open defects of a bucket are those of the bucket before plus the found minus the resolved ones: #range"() {
        expect:
        PRODUCTS.every { productId ->
            def trend = adapter.measure(productId, range).trend()
            (1..<trend.size()).every { index ->
                trend[index].openDefects() ==
                        trend[index - 1].openDefects() + trend[index].newDefects() - trend[index].resolvedDefects()
            }
        }

        where:
        range << QualityRange.values()
    }

    def "the defects by severity are the open defects of today, with all four severities"() {
        expect:
        PRODUCTS.every { productId ->
            QualityRange.values().every { range ->
                def measurement = adapter.measure(productId, range)
                measurement.openDefects().keySet().toList() == DefectSeverity.values().toList() &&
                        measurement.openDefects().values().every { it >= 0 } &&
                        measurement.openDefects().values().sum() == measurement.trend().last().openDefects() &&
                        measurement.figures().openDefects() == measurement.trend().last().openDefects() &&
                        measurement.figures().criticalDefects() == measurement.openDefects()[CRITICAL]
            }
        }
    }

    def "the open defects of today do not depend on the range"() {
        expect:
        PRODUCTS.every { productId ->
            QualityRange.values().collect { adapter.measure(productId, it).openDefects() }.toSet().size() == 1
        }
    }

    def "a longer range tells the same story about the days it shares with a shorter one"() {
        expect:
        PRODUCTS.every { productId ->
            def week = adapter.measure(productId, DAYS_7).trend()
            def month = adapter.measure(productId, DAYS_30).trend()
            def quarter = adapter.measure(productId, DAYS_90).trend()
            def halfYear = adapter.measure(productId, DAYS_180).trend()
            def year = adapter.measure(productId, DAYS_365)
            week == month.takeRight(7) &&
                    executions(quarter.takeRight(4)) == executions(month.takeRight(28)) &&
                    quarter.drop(1) == halfYear.takeRight(12) &&
                    executions(year.trend().takeRight(1)) == executions(month) &&
                    executions(halfYear) < executions(year.trend())
        }
    }

    def "the manual hours saved follow from the automated executions of the period"() {
        expect:
        PRODUCTS.every { productId ->
            def minutes = SampleApplication.of(productId).minutesSavedPerRun()
            minutes in 2..5 && QualityRange.values().every { range ->
                def measurement = adapter.measure(productId, range)
                measurement.manualHoursSaved() ==
                        Math.round(measurement.figures().automatedExecutions() * minutes / 60.0d) &&
                        measurement.manualHoursSaved() > 0
            }
        }
    }

    def "nobody tests by hand at the weekend, and the pipelines run less"() {
        expect:
        PRODUCTS.every { productId ->
            def days = adapter.measure(productId, DAYS_30).trend()
            def weekend = days.findAll { it.date().dayOfWeek in [DayOfWeek.SATURDAY, DayOfWeek.SUNDAY] }
            def working = days - weekend
            weekend.size() == 8 && weekend.every { it.manualExecutions() == 0 } &&
                    weekend.every { it.newDefects() == 0 && it.resolvedDefects() == 0 } &&
                    working.every { it.manualExecutions() > 0 } &&
                    weekend*.automatedExecutions().max() < working*.automatedExecutions().min()
        }
    }

    def "the test suite and its automation grow over the year"() {
        expect:
        PRODUCTS.every { productId ->
            def year = adapter.measure(productId, DAYS_365).trend()
            year.first().testCases() < year.last().testCases() &&
                    year.first().automationCoverage() < year.last().automationCoverage() &&
                    year*.testCases() == year*.testCases().toSorted()
        }
    }

    def "the sizes are believable for an application of the bank"() {
        expect:
        PRODUCTS.every { productId ->
            def figures = adapter.measure(productId, DAYS_30).figures()
            figures.testCases() in 240L..1680L &&
                    figures.automationCoverage() >= 50 && figures.automationCoverage() <= 94 &&
                    figures.passRate() >= 85 && figures.passRate() < 100 &&
                    figures.openDefects() in 0L..120L && figures.criticalDefects() in 0L..3L &&
                    figures.testExecutions() in 1_000L..80_000L
        }
    }

    def "against the BBH targets the applications show every status that has data"() {
        when:
        Map<QualityStatus, List<Long>> byStatus = (1L..20L).groupBy {
            QualityTotals.of(adapter.measure(it, DAYS_30), QualityTargets.BBH).status()
        }

        then:
        byStatus.keySet() == [ON_TARGET, NEEDS_ATTENTION, AT_RISK] as Set
        byStatus[AT_RISK].every { adapter.measure(it, DAYS_30).figures().criticalDefects() > 0 }
        byStatus[ON_TARGET].size() >= 6
    }

    def "the days of the trend follow the injected clock and its time zone"() {
        given:
        def nextDay = new SampleQualityMetricsAdapter(
                Clock.fixed(Instant.parse('2026-12-15T23:30:00Z'), ZoneOffset.ofHours(7)))

        when:
        def trend = nextDay.measure(12L, DAYS_30).trend()

        then:
        trend.first().date() == TODAY.minusDays(28)
        trend.last().date() == TODAY.plusDays(1)
    }

    def "any product id gets consistent figures: #productId"() {
        when:
        QualityMeasurement measurement = adapter.measure(productId, DAYS_7)

        then:
        measurement.trend().size() == 7
        measurement.figures().passed() + measurement.figures().failed() == measurement.figures().testExecutions()

        where:
        productId << [0L, -5L, Long.MAX_VALUE, Long.MIN_VALUE]
    }

    private static long executions(List<QualityTrendPoint> points) {
        points.sum { it.automatedExecutions() + it.manualExecutions() } as long
    }

    private static SampleQualityMetricsAdapter adapterOn(String instant) {
        new SampleQualityMetricsAdapter(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC))
    }
}
