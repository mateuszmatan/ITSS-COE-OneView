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
import static com.bbh.itss.coe.oneview.domain.agile.MaturityAssessmentSpec.assessment
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class ReportLifecycleSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final Instant LATER = Instant.parse('2026-12-20T15:30:00Z')
    static final LocalDate TODAY = LocalDate.parse('2026-12-16')
    static final AssessmentSnapshot SNAPSHOT = new AssessmentSnapshot(8, 2.31d, 3.5d,
            [new CategorySnapshot(1L, 2.5d, 0.125d)])
    static final ReportRequest REQUEST = ReportRequest.of(' Coaches@BBH.com ', 'owner@bbh.com', null,
            ' Before the review board ')

    def "requesting the report of an assessment in progress stores the snapshot and who asked whom"() {
        given:
        def running = assessment(stage: IN_PROGRESS, version: 3L)

        when:
        def requested = running.requestReport(3L, ' Owner@BBH.com ', REQUEST, SNAPSHOT, NOW)

        then:
        with(requested) {
            stage() == REPORT_REQUESTED
            reportRequestedAt() == NOW
            reportRequestedBy() == 'owner@bbh.com'
            reportRecipient() == 'coaches@bbh.com'
            reportNote() == 'Before the review board'
            snapshot() == SNAPSHOT
            version() == 3L
        }
        requested.reportRequested()
    }

    def "asking again in stage #stage keeps the first request and its snapshot"() {
        given:
        def asked = assessment(stage: stage, snapshot: SNAPSHOT, version: 4L).withReportRequestedAt(NOW)
                .withReportRecipient('coaches@bbh.com')

        expect:
        asked.requestReport(4L, 'lead@bbh.com', ReportRequest.of('other@bbh.com', null, null, 'Again'),
                new AssessmentSnapshot(1, 0d, 1d, []), LATER).is(asked)

        where:
        stage << [REPORT_REQUESTED, UNDER_REVIEW]
    }

    def "a report is requested with the version the person saw"() {
        when:
        assessment(stage: IN_PROGRESS, version: 3L).requestReport(2L, 'owner@bbh.com', REQUEST, SNAPSHOT, NOW)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == STALE_VERSION
    }

    def "a report is requested only above the threshold and only from an assessment in progress: #stage"() {
        given:
        def subject = assessment(stage: stage, thresholdPercent: 70)

        when:
        subject.requireReportable(new Participation(10, responded))

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == message

        where:
        stage            | responded || message
        IN_PROGRESS      | 6         || 'At least 70% participation is required to request a report.'
        IN_PROGRESS      | 0         || 'At least 70% participation is required to request a report.'
        REPORT_REQUESTED | 6         || 'At least 70% participation is required to request a report.'
        REQUESTED        | 10        || 'A report is requested from an assessment in progress; this one is requested.'
        COMPLETED        | 10        || 'A report is requested from an assessment in progress; this one is completed.'
        CANCELLED        | 10        || 'A report is requested from an assessment in progress; this one is cancelled.'
    }

    def "an assessment in stage #stage with #responded of 10 responses may ask for the report"() {
        when:
        assessment(stage: stage, thresholdPercent: 70).requireReportable(new Participation(10, responded))

        then:
        noExceptionThrown()

        where:
        stage            | responded
        IN_PROGRESS      | 7
        IN_PROGRESS      | 10
        REPORT_REQUESTED | 7
        UNDER_REVIEW     | 9
    }

    def "the text of the threshold conflict names the threshold"() {
        expect:
        MaturityAssessment.participationRequired(80) == 'At least 80% participation is required to request a report.'
    }

    def "a report needs at least three responses also when the threshold is reached: #responded of #invited"() {
        given:
        def subject = assessment(stage: IN_PROGRESS, thresholdPercent: threshold)

        when:
        subject.requireReportable(new Participation(invited, responded))

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == message

        where:
        invited | responded | threshold || message
        2       | 2         | 70        || 'At least 3 responses are required to request a report, so that no single person\'s answers can be read.'
        1       | 1         | 100       || 'At least 3 responses are required to request a report, so that no single person\'s answers can be read.'
        100     | 2         | 1         || 'At least 3 responses are required to request a report, so that no single person\'s answers can be read.'
        10      | 2         | 70        || 'At least 70% participation is required to request a report.'
    }

    def "three responses at the threshold are enough"() {
        when:
        assessment(stage: IN_PROGRESS, thresholdPercent: 70).requireReportable(new Participation(3, 3))

        then:
        noExceptionThrown()
        MaturityAssessment.MINIMUM_RESPONSES == 3
    }

    def "a coach takes a requested report into review"() {
        given:
        def requested = assessment(stage: REPORT_REQUESTED, version: 5L)

        when:
        def reviewed = requested.startReview(5L, ' Coach@BBH.com ', LATER)

        then:
        reviewed.stage() == UNDER_REVIEW
        reviewed.reviewStartedAt() == LATER
        reviewed.reviewer() == 'coach@bbh.com'
    }

    def "only a requested report is taken into review: #stage"() {
        when:
        assessment(stage: stage, version: 1L).startReview(1L, 'coach@bbh.com', LATER)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == "Only an assessment whose report was requested is taken into review; this one is $label."

        where:
        stage        | label
        IN_PROGRESS  | 'in progress'
        UNDER_REVIEW | 'under review'
        COMPLETED    | 'completed'
    }

    def "the review starts with the version the person saw"() {
        when:
        assessment(stage: REPORT_REQUESTED, version: 5L).startReview(4L, 'coach@bbh.com', LATER)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == STALE_VERSION
    }

    def "the first final report completes the assessment for the months of validity"() {
        given:
        def reviewed = assessment(stage: stage).withReviewer(reviewer)

        when:
        def completed = reviewed.complete('Uploader@BBH.com', LATER, TODAY, 12)

        then:
        completed.stage() == COMPLETED
        completed.completedAt() == LATER
        completed.validUntil() == LocalDate.parse('2027-12-16')
        completed.reviewer() == expectedReviewer

        where:
        stage            | reviewer        || expectedReviewer
        UNDER_REVIEW     | 'coach@bbh.com' || 'coach@bbh.com'
        REPORT_REQUESTED | null            || 'uploader@bbh.com'
    }

    def "another final report leaves a completed assessment as it is"() {
        given:
        def completed = assessment(stage: COMPLETED, validUntil: TODAY.plusMonths(6)).withCompletedAt(NOW)

        expect:
        completed.complete('coach@bbh.com', LATER, TODAY, 12).is(completed)
    }

    def "a final report is uploaded only once the report was requested: #stage"() {
        when:
        assessment(stage: stage).requireFinalReport()

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == "A final report is uploaded once the report was requested; this assessment is $label."

        where:
        stage       | label
        REQUESTED   | 'requested'
        IN_PROGRESS | 'in progress'
        CANCELLED   | 'cancelled'
    }

    def "final reports are taken in stage #stage"() {
        when:
        assessment(stage: stage).requireFinalReport()

        then:
        noExceptionThrown()

        where:
        stage << [REPORT_REQUESTED, UNDER_REVIEW, COMPLETED]
    }
}
