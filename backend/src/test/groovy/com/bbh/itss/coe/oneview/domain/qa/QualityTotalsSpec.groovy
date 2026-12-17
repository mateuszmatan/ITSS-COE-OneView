package com.bbh.itss.coe.oneview.domain.qa

import spock.lang.Specification

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.CRITICAL
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.HIGH
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.LOW
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.MEDIUM
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.AT_RISK
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.NEEDS_ATTENTION
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.NO_DATA
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.ON_TARGET

class QualityTotalsSpec extends Specification {

    static final LocalDate MONDAY = LocalDate.parse('2026-12-14')
    static final LocalDate TUESDAY = LocalDate.parse('2026-12-15')
    static final QualityMeasurement LEDGER = new QualityMeasurement([
            new QualityTrendPoint(MONDAY, 400, 300, 280, 20, 290, 10, 9, 2, 1),
            new QualityTrendPoint(TUESDAY, 410, 328, 320, 30, 336, 14, 8, 1, 2)],
            [(CRITICAL): 1L, (HIGH): 2L, (LOW): 5L], 40)
    static final QualityMeasurement PAYMENTS = new QualityMeasurement([
            new QualityTrendPoint(MONDAY, 200, 100, 90, 60, 120, 30, 3, 0, 0),
            new QualityTrendPoint(TUESDAY, 200, 110, 100, 50, 130, 20, 4, 1, 0)],
            [(MEDIUM): 4L], 12)

    def "the figures of an application sum its executions and take test cases and defects as they are now"() {
        expect:
        LEDGER.figures() == new QualityFigures(1, 410, 328, 600, 50, 626, 24, 8, 1, 40)
        LEDGER.figures().testExecutions() == 650
        LEDGER.figures().passRate() == 96.3
        LEDGER.figures().automationCoverage() == 80.0
        LEDGER.openDefects() == [(CRITICAL): 1L, (HIGH): 2L, (MEDIUM): 0L, (LOW): 5L]
        LEDGER.openDefects().keySet().toList() == [CRITICAL, HIGH, MEDIUM, LOW]
    }

    def "an application that was not measured has no figures, no trend and no defect of any severity"() {
        expect:
        QualityMeasurement.NONE.trend() == []
        QualityMeasurement.NONE.openDefects() == [(CRITICAL): 0L, (HIGH): 0L, (MEDIUM): 0L, (LOW): 0L]
        QualityMeasurement.NONE.figures() == new QualityFigures(1, 0, 0, 0, 0, 0, 0, 0, 0, 0)
        QualityFigures.NONE.passRate() == null
        QualityFigures.NONE.automationCoverage() == null
        QualityFigures.NONE.testExecutions() == 0
        QualityTotals.NONE == new QualityTotals(QualityFigures.NONE, NO_DATA)
    }

    def "percentages are rounded to one decimal"() {
        expect:
        new QualityFigures(1, 3, 1, 0, 0, 2, 1, 0, 0, 0).automationCoverage() == 33.3
        new QualityFigures(1, 3, 2, 0, 0, 2, 1, 0, 0, 0).automationCoverage() == 66.7
        new QualityFigures(1, 3, 1, 0, 0, 2, 1, 0, 0, 0).passRate() == 66.7
        new QualityFigures(1, 8, 1, 0, 0, 1, 7, 0, 0, 0).passRate() == 12.5
        new QualityFigures(1, 8, 8, 0, 0, 8, 0, 0, 0, 0).passRate().scale() == 1
    }

    def "an application is judged against its targets"() {
        expect:
        QualityTotals.of(LEDGER, new QualityTargets(80, 95, 1)) == new QualityTotals(LEDGER.figures(), ON_TARGET)
        QualityTotals.of(LEDGER, new QualityTargets(80, 95, 0)).status() == AT_RISK
        QualityTotals.of(PAYMENTS, new QualityTargets(60, 80, 0)).status() == NEEDS_ATTENTION
        QualityTotals.of(QualityMeasurement.NONE, QualityTargets.BBH).status() == NO_DATA
    }

    def "a group adds up its applications, takes its rates from the sums and the worst status"() {
        when:
        def totals = QualityTotals.sum([QualityTotals.of(LEDGER, new QualityTargets(80, 95, 1)),
                                        QualityTotals.of(PAYMENTS, new QualityTargets(60, 80, 0))])

        then:
        totals.figures() == new QualityFigures(2, 610, 438, 790, 160, 876, 74, 12, 1, 52)
        totals.figures().testExecutions() == 950
        totals.figures().passRate() == 92.2
        totals.figures().automationCoverage() == 71.8
        totals.status() == NEEDS_ATTENTION
    }

    def "a group without applications has no data"() {
        expect:
        QualityTotals.sum([]) == QualityTotals.NONE
    }

    def "the trend of a group adds up its applications day by day, oldest first, with the coverage of the sums"() {
        when:
        def trend = QualityTrendPoint.sum([LEDGER.trend(), PAYMENTS.trend().reverse(),
                                           [new QualityTrendPoint(MONDAY.minusDays(1), 10, 5, 1, 1, 2, 0, 1, 1, 0)]])

        then:
        trend == [new QualityTrendPoint(MONDAY.minusDays(1), 10, 5, 1, 1, 2, 0, 1, 1, 0),
                  new QualityTrendPoint(MONDAY, 600, 400, 370, 80, 410, 40, 12, 2, 1),
                  new QualityTrendPoint(TUESDAY, 610, 438, 420, 80, 466, 34, 12, 2, 2)]
        trend*.automationCoverage() == [50.0, 66.7, 71.8]
        QualityTrendPoint.sum([]) == []
        new QualityTrendPoint(MONDAY, 0, 0, 0, 0, 0, 0, 0, 0, 0).automationCoverage() == null
    }
}
