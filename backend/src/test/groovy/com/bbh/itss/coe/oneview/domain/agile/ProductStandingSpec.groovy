package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.UNDER_REVIEW
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.TODAY
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.assessment
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.at
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.snapshot
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.standing

class ProductStandingSpec extends Specification {

    def "a product without an assessment has not started and has no maturity"() {
        when:
        def standing = standing(7L, [])

        then:
        with(standing) {
            productId() == 7L
            assessments() == []
            assessment() == null
            assessmentId() == null
            participation() == Participation.NONE
            status() == AssessmentStatus.NOT_STARTED
            rated() == null
            maturity() == null
            maturityLabel() == null
            !preliminary()
            lastAssessmentOn() == null
            nextAssessmentDueOn() == null
            categoryAverage(1L) == null
        }
    }

    def "a product has an open assessment whenever one of its assessments is open, also when it is overdue (#stage)"() {
        given:
        def older = assessment(id: 1L, requestedAt: at('2026-03-01'), stage: COMPLETED,
                completedAt: at('2026-04-01'), validUntil: LocalDate.parse('2026-10-01'), snapshot: snapshot(2.1d))
        def current = assessment(id: 2L, requestedAt: at('2026-06-01'), stage: stage, dueOn: TODAY.minusDays(3))

        expect:
        standing(1L, [older, current]).open() == open
        !standing(1L, [older]).open()
        !standing(1L, []).open()

        where:
        stage            || open
        REQUESTED        || true
        IN_PROGRESS      || true
        REPORT_REQUESTED || true
        UNDER_REVIEW     || true
        CANCELLED        || false
    }

    def "the assessment of the latest period is the newest one that was not cancelled, with its participation"() {
        given:
        def older = assessment(id: 1L, requestedAt: at('2026-03-01'), stage: COMPLETED,
                completedAt: at('2026-04-01'), validUntil: LocalDate.parse('2026-10-01'), snapshot: snapshot(2.1d))
        def running = assessment(id: 2L, requestedAt: at('2026-11-01'), stage: IN_PROGRESS,
                dueOn: TODAY.plusDays(3))
        def cancelled = assessment(id: 3L, requestedAt: at('2026-12-01'), stage: CANCELLED)

        when:
        def standing = standing(1L, [older, cancelled, running], [2L: new Participation(10, 7),
                                                                    1L: new Participation(8, 8)])

        then:
        standing.assessments()*.id() == [2L, 1L]
        standing.assessment().id() == 2L
        standing.assessmentId() == 2L
        standing.participation() == new Participation(10, 7)
        standing.status() == AssessmentStatus.READY_FOR_REVIEW
    }

    def "the status is derived from the assessment of the period: #expected"() {
        given:
        def current = assessment(id: 5L, requestedAt: at('2026-11-01'), stage: stage, dueOn: dueOn,
                validUntil: validUntil, completedAt: stage == COMPLETED ? at('2026-11-20') : null,
                snapshot: stage in [REPORT_REQUESTED, UNDER_REVIEW, COMPLETED] ? snapshot(2d) : null)

        expect:
        standing(1L, [current], [5L: new Participation(invited, responded)]).status() == expected

        where:
        stage            | dueOn             | validUntil         | invited | responded || expected
        REQUESTED        | null              | null               | 0       | 0         || AssessmentStatus.REQUESTED
        REQUESTED        | TODAY.minusDays(1) | null              | 0       | 0         || AssessmentStatus.OVERDUE
        IN_PROGRESS      | TODAY             | null               | 10      | 6         || AssessmentStatus.IN_PROGRESS
        IN_PROGRESS      | TODAY             | null               | 10      | 7         || AssessmentStatus.READY_FOR_REVIEW
        IN_PROGRESS      | TODAY.minusDays(1) | null              | 10      | 9         || AssessmentStatus.OVERDUE
        REPORT_REQUESTED | TODAY.minusDays(9) | null              | 10      | 9         || AssessmentStatus.REPORT_REQUESTED
        UNDER_REVIEW     | TODAY.minusDays(9) | null              | 10      | 9         || AssessmentStatus.UNDER_REVIEW
        COMPLETED        | null              | TODAY              | 10      | 9         || AssessmentStatus.COMPLETED
        COMPLETED        | null              | TODAY.minusDays(1) | 10      | 9         || AssessmentStatus.OVERDUE
        CANCELLED        | null              | null               | 0       | 0         || AssessmentStatus.NOT_STARTED
    }

    def "the maturity comes from the newest assessment whose report was requested, also while a new one runs"() {
        given:
        def completed = assessment(id: 1L, requestedAt: at('2026-02-01'), stage: COMPLETED,
                completedAt: at('2026-03-10'), validUntil: LocalDate.parse('2026-09-10'),
                snapshot: snapshot(1.5d, [10L: 1.25d, 20L: 1.75d]))
        def reviewed = assessment(id: 2L, requestedAt: at('2026-06-01'), stage: UNDER_REVIEW,
                snapshot: snapshot(2.37d, [10L: 2.5d, 20L: null]))
        def running = assessment(id: 3L, requestedAt: at('2026-11-01'), stage: IN_PROGRESS)

        when:
        def standing = standing(1L, [completed, reviewed, running])

        then:
        standing.assessment() == running
        standing.status() == AssessmentStatus.IN_PROGRESS
        standing.rated() == reviewed
        standing.maturity() == 2.37d
        standing.maturityLabel() == 'Defined'
        standing.preliminary()
        standing.categoryAverage(10L) == 2.5d
        standing.categoryAverage(20L) == null
        standing.categoryAverage(30L) == null
    }

    def "a completed maturity is final and a requested report is preliminary (#stage)"() {
        given:
        def rated = assessment(id: 1L, requestedAt: at('2026-10-01'), stage: stage, snapshot: snapshot(3.81d),
                completedAt: stage == COMPLETED ? at('2026-11-01') : null,
                validUntil: stage == COMPLETED ? TODAY.plusMonths(6) : null)

        expect:
        standing(1L, [rated]).maturity() == 3.81d
        standing(1L, [rated]).maturityLabel() == 'Seasoned'
        standing(1L, [rated]).preliminary() == preliminary

        where:
        stage            || preliminary
        REPORT_REQUESTED || true
        UNDER_REVIEW     || true
        COMPLETED        || false
    }

    def "the newest assessment with a requested report counts even when its score is unknown"() {
        given:
        def completed = assessment(id: 1L, requestedAt: at('2026-02-01'), stage: COMPLETED,
                completedAt: at('2026-03-10'), validUntil: TODAY.plusDays(1), snapshot: snapshot(2.8d))
        def empty = assessment(id: 2L, requestedAt: at('2026-10-01'), stage: REPORT_REQUESTED,
                snapshot: snapshot(null))

        when:
        def standing = standing(1L, [completed, empty])

        then:
        standing.rated() == empty
        standing.maturity() == null
        standing.maturityLabel() == null
        standing.preliminary()
    }

    def "a cancelled assessment is never the assessment, the maturity or the last assessment"() {
        given:
        def cancelled = assessment(id: 1L, requestedAt: at('2026-10-01'), stage: CANCELLED,
                completedAt: at('2026-10-20'), snapshot: snapshot(3.2d))

        when:
        def standing = standing(1L, [cancelled])

        then:
        standing.assessments() == []
        standing.status() == AssessmentStatus.NOT_STARTED
        standing.maturity() == null
        standing.lastAssessmentOn() == null
    }

    def "the last assessment is the day the newest completed one was completed, the next is due when it expires"() {
        given:
        def first = assessment(id: 1L, requestedAt: at('2025-02-01'), stage: COMPLETED,
                completedAt: Instant.parse('2025-03-10T23:30:00Z'), validUntil: LocalDate.parse('2025-09-10'),
                snapshot: snapshot(1.9d))
        def second = assessment(id: 2L, requestedAt: at('2026-02-01'), stage: COMPLETED,
                completedAt: Instant.parse('2026-03-12T23:30:00Z'), validUntil: LocalDate.parse('2026-09-12'),
                snapshot: snapshot(2.4d))
        def running = assessment(id: 3L, requestedAt: at('2026-11-01'), stage: REPORT_REQUESTED,
                snapshot: snapshot(2.6d))

        when:
        def latest = standing(1L, [first, second, running])
        def earlier = standing(1L, [first, second, running], [:], AssessmentPeriod.of('2025-H1'))

        then:
        latest.lastAssessmentOn() == LocalDate.parse('2026-03-12')
        latest.nextAssessmentDueOn() == LocalDate.parse('2026-09-12')
        latest.maturity() == 2.6d
        earlier.assessment() == first
        earlier.status() == AssessmentStatus.COMPLETED
        earlier.maturity() == 1.9d
        !earlier.preliminary()
        earlier.lastAssessmentOn() == LocalDate.parse('2026-03-12')
        earlier.nextAssessmentDueOn() == LocalDate.parse('2026-09-12')
    }

    def "a past period shows OVERDUE only for the current assessment of the product, a superseded one stays as it ended"() {
        given:
        def expired = assessment(id: 1L, requestedAt: at('2025-02-01'), stage: COMPLETED,
                completedAt: at('2025-03-01'), validUntil: LocalDate.parse('2026-03-01'), snapshot: snapshot(1.9d))
        def renewed = assessment(id: 2L, requestedAt: at('2026-06-01'), stage: COMPLETED,
                completedAt: at('2026-06-20'), validUntil: LocalDate.parse('2027-06-20'), snapshot: snapshot(2.4d))

        expect:
        standing(1L, [expired, renewed], [:], AssessmentPeriod.of('2025-H1')).status() == AssessmentStatus.COMPLETED
        standing(1L, [expired], [:], AssessmentPeriod.of('2025-H1')).status() == AssessmentStatus.OVERDUE
        standing(1L, [expired, renewed]).status() == AssessmentStatus.COMPLETED
    }

    def "with a half-year the assessment is the newest one requested in it; without one the product has not started"() {
        given:
        def march = assessment(id: 1L, requestedAt: at('2026-03-01'), stage: COMPLETED,
                completedAt: at('2026-04-01'), validUntil: TODAY.plusDays(10), snapshot: snapshot(2d, [10L: 2d]))
        def may = assessment(id: 2L, requestedAt: at('2026-05-01'), stage: IN_PROGRESS, dueOn: TODAY.plusDays(1))
        def october = assessment(id: 3L, requestedAt: at('2026-10-01'), stage: REPORT_REQUESTED,
                snapshot: snapshot(3d, [10L: 3d]))
        def all = [march, may, october]
        def participation = [2L: new Participation(4, 1), 3L: new Participation(5, 5)]

        when:
        def first = standing(1L, all, participation, AssessmentPeriod.of('2026-H1'))
        def second = standing(1L, all, participation, AssessmentPeriod.of('2026-H2'))
        def none = standing(1L, all, participation, AssessmentPeriod.of('2025-H2'))

        then:
        first.assessment() == may
        first.status() == AssessmentStatus.IN_PROGRESS
        first.participation() == new Participation(4, 1)
        first.rated() == march
        first.maturity() == 2d
        first.categoryAverage(10L) == 2d
        second.assessment() == october
        second.status() == AssessmentStatus.REPORT_REQUESTED
        second.participation() == new Participation(5, 5)
        second.maturity() == 3d
        none.assessment() == null
        none.status() == AssessmentStatus.NOT_STARTED
        none.participation() == Participation.NONE
        none.maturity() == null
        none.assessments().size() == 3
    }
}
