package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.OVERDUE
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.READY_FOR_REVIEW
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.UNDER_REVIEW
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.TODAY
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.assessment
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.snapshot

class AgileTotalsSpec extends Specification {

    def "no products are zero products, no maturity and no participation"() {
        when:
        def totals = AgileTotals.of([])

        then:
        totals == new AgileTotals(0, 0, 0, 0, 0, 0, null, Participation.NONE)
        totals.maturityLabel() == null
        totals.participationRate() == null
    }

    def "the statuses are counted in the groups of the KPI cards"() {
        given:
        def standings = [NOT_STARTED, NOT_STARTED, REQUESTED, IN_PROGRESS, READY_FOR_REVIEW, REPORT_REQUESTED,
                         UNDER_REVIEW, COMPLETED, COMPLETED, COMPLETED, OVERDUE].withIndex().collect { status, index ->
            standing(index, status, null, Participation.NONE)
        }

        when:
        def totals = AgileTotals.of(standings)

        then:
        totals.products() == 11
        totals.notStarted() == 2
        totals.requested() == 1
        totals.inProgress() == 4
        totals.completed() == 3
        totals.overdue() == 1
        AgileTotals.IN_PROGRESS_GROUP == [IN_PROGRESS, READY_FOR_REVIEW, REPORT_REQUESTED, UNDER_REVIEW] as Set
    }

    def "the average maturity is the mean of the products that have one and carries the label of a category"() {
        given:
        def standings = [standing(1L, COMPLETED, 2.37d, Participation.NONE),
                         standing(2L, COMPLETED, 1.21d, Participation.NONE),
                         standing(3L, IN_PROGRESS, null, Participation.NONE),
                         standing(4L, NOT_STARTED, null, Participation.NONE),
                         standing(5L, UNDER_REVIEW, 3.05d, Participation.NONE)]

        when:
        def totals = AgileTotals.of(standings)

        then:
        Math.abs(totals.averageMaturity() - 2.21d) < 1e-9
        totals.maturityLabel() == 'Defined'
    }

    def "an average of #maturities is labelled #label"() {
        given:
        def standings = maturities.withIndex().collect { maturity, index ->
            standing(index, COMPLETED, maturity as Double, Participation.NONE)
        }

        expect:
        AgileTotals.of(standings).maturityLabel() == label

        where:
        maturities   || label
        [0.79d]      || 'Non-existent'
        [0.8d]       || 'Just started'
        [1.7d, 2.1d] || 'Defined'
        [2.8d]       || 'Maturing'
        [3.79d]      || 'Maturing'
        [3.8d, 4d]   || 'Seasoned'
        [null, null] || null
        [0.01d, 3.59d] || 'Defined'
        [0.3d, 1.3d]   || 'Just started'
    }

    def "the participation rate is the people who responded of everybody invited to the assessments counted"() {
        given:
        def standings = [standing(1L, IN_PROGRESS, null, new Participation(10, 7)),
                         standing(2L, COMPLETED, 2d, new Participation(6, 5)),
                         standing(3L, REQUESTED, null, Participation.NONE),
                         standing(4L, NOT_STARTED, null, Participation.NONE)]

        when:
        def totals = AgileTotals.of(standings)

        then:
        totals.participation() == new Participation(16, 12)
        totals.participationRate() == 75.0d
        AgileTotals.of([standing(1L, IN_PROGRESS, null, new Participation(3, 1))]).participationRate() == 33.3d
        AgileTotals.of([standing(1L, IN_PROGRESS, null, new Participation(3, 2))]).participationRate() == 66.7d
    }

    private static ProductStanding standing(long productId, AssessmentStatus status, Double maturity,
                                            Participation participation) {
        def current = status == NOT_STARTED ? null : assessment(id: productId, productId: productId)
        def rated = maturity == null ? null : assessment(id: productId + 100, productId: productId,
                stage: AssessmentStage.COMPLETED, snapshot: snapshot(maturity))
        new ProductStanding(productId, [current, rated].findAll(), current, participation, status, rated, null,
                TODAY)
    }
}
