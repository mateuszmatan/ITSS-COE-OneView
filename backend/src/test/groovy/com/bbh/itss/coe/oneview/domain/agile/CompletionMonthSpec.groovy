package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.TODAY
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.assessment
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.at
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.standing

class CompletionMonthSpec extends Specification {

    def "the trend has the last twelve months, oldest first, ending with the month of today"() {
        when:
        def trend = CompletionMonth.trend([], TODAY)

        then:
        trend*.month()*.toString() == ['2026-01', '2026-02', '2026-03', '2026-04', '2026-05', '2026-06', '2026-07',
                                       '2026-08', '2026-09', '2026-10', '2026-11', '2026-12']
        trend*.requested() == [0] * 12
        trend*.completed() == [0] * 12
        CompletionMonth.trend([], LocalDate.parse('2027-02-01'))*.month() ==
                (0..11).collect { YearMonth.parse('2026-03').plusMonths(it) }
    }

    def "assessments count in the month they were requested and in the month they were completed (UTC)"() {
        given:
        def ledger = standing(1L, [
                assessment(id: 1L, requestedAt: at('2025-11-20'), stage: COMPLETED,
                        completedAt: Instant.parse('2026-01-31T23:59:59Z'), validUntil: TODAY),
                assessment(id: 2L, requestedAt: Instant.parse('2026-05-31T23:00:00Z'), stage: COMPLETED,
                        completedAt: Instant.parse('2026-07-01T00:00:00Z'), validUntil: TODAY),
                assessment(id: 3L, requestedAt: at('2026-12-01'), stage: IN_PROGRESS)])
        def funds = standing(2L, [
                assessment(id: 4L, productId: 2L, requestedAt: at('2026-05-02'), stage: REPORT_REQUESTED,
                        completedAt: null),
                assessment(id: 5L, productId: 2L, requestedAt: at('2026-07-15'),
                        stage: AssessmentStage.CANCELLED)])

        when:
        def trend = CompletionMonth.trend([ledger, funds], TODAY).collectEntries {
            [(it.month().toString()): [it.requested(), it.completed()]]
        }

        then:
        trend['2026-01'] == [0, 1]
        trend['2026-05'] == [2, 0]
        trend['2026-07'] == [0, 1]
        trend['2026-12'] == [1, 0]
        trend.values().sum { it[0] } == 3
        trend.values().sum { it[1] } == 2
    }
}
