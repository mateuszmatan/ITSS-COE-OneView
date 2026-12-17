package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.UNDER_REVIEW
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class MaturityAssessmentSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final LocalDate TODAY = LocalDate.parse('2026-12-16')
    static final LocalDate YESTERDAY = TODAY.minusDays(1)
    static final LocalDate TOMORROW = TODAY.plusDays(1)
    static final AgileSettings SETTINGS = new AgileSettings(80, 12, 5, 21, 'coaches@bbh.com',
            'https://oneview.bbh.com', 'Please take part.', 3L)
    static final AssessmentSnapshot SNAPSHOT = new AssessmentSnapshot(9, 2.5d, 3.2d, [])

    def "a request is a new assessment in stage requested with the threshold of the settings"() {
        when:
        def requested = MaturityAssessment.request(7L, ' Anna.Kowalska@BBH.com ', '  Before the next PI  ', 70, NOW)

        then:
        with(requested) {
            id() == null
            productId() == 7L
            stage() == REQUESTED
            requestedAt() == NOW
            requestedBy() == 'anna.kowalska@bbh.com'
            requestNote() == 'Before the next PI'
            thresholdPercent() == 70
            startedAt() == null
            dueOn() == null
            snapshot() == null
            version() == null
        }
    }

    def "a blank note is no note and a note longer than 2000 bytes is refused"() {
        expect:
        MaturityAssessment.request(7L, 'anna.kowalska@bbh.com', '   ', 70, NOW).requestNote() == null

        when:
        MaturityAssessment.request(7L, 'anna.kowalska@bbh.com', 'x' * 2001, 70, NOW)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('note', 'is too long: it may take at most 2000 bytes')]
    }

    def "the status of an assessment in stage #stage is #status (due on #dueOn, valid until #validUntil, #responded of #invited responded)"() {
        given:
        def assessment = assessment(stage: stage, dueOn: dueOn, validUntil: validUntil, thresholdPercent: 70)

        expect:
        assessment.status(TODAY, new Participation(invited, responded)) == status

        where:
        stage            | dueOn     | validUntil | invited | responded || status
        CANCELLED        | null      | null       | 0       | 0         || AssessmentStatus.NOT_STARTED
        CANCELLED        | YESTERDAY | null       | 10      | 10        || AssessmentStatus.NOT_STARTED
        REQUESTED        | null      | null       | 0       | 0         || AssessmentStatus.REQUESTED
        REQUESTED        | TODAY     | null       | 0       | 0         || AssessmentStatus.REQUESTED
        REQUESTED        | YESTERDAY | null       | 0       | 0         || AssessmentStatus.OVERDUE
        IN_PROGRESS      | TOMORROW  | null       | 10      | 6         || AssessmentStatus.IN_PROGRESS
        IN_PROGRESS      | TODAY     | null       | 10      | 6         || AssessmentStatus.IN_PROGRESS
        IN_PROGRESS      | null      | null       | 0       | 0         || AssessmentStatus.IN_PROGRESS
        IN_PROGRESS      | TODAY     | null       | 10      | 7         || AssessmentStatus.READY_FOR_REVIEW
        IN_PROGRESS      | null      | null       | 3       | 3         || AssessmentStatus.READY_FOR_REVIEW
        IN_PROGRESS      | null      | null       | 2       | 2         || AssessmentStatus.IN_PROGRESS
        IN_PROGRESS      | TOMORROW  | null       | 100     | 2         || AssessmentStatus.IN_PROGRESS
        IN_PROGRESS      | YESTERDAY | null       | 10      | 3         || AssessmentStatus.OVERDUE
        IN_PROGRESS      | YESTERDAY | null       | 10      | 10        || AssessmentStatus.OVERDUE
        REPORT_REQUESTED | YESTERDAY | null       | 10      | 7         || AssessmentStatus.REPORT_REQUESTED
        UNDER_REVIEW     | YESTERDAY | null       | 10      | 7         || AssessmentStatus.UNDER_REVIEW
        COMPLETED        | YESTERDAY | TOMORROW   | 10      | 7         || AssessmentStatus.COMPLETED
        COMPLETED        | YESTERDAY | TODAY      | 10      | 7         || AssessmentStatus.COMPLETED
        COMPLETED        | null      | null       | 10      | 7         || AssessmentStatus.COMPLETED
        COMPLETED        | TOMORROW  | YESTERDAY  | 10      | 7         || AssessmentStatus.OVERDUE
    }

    def "an assessment superseded by a newer one is never overdue: #stage stays #status"() {
        given:
        def assessment = assessment(stage: stage, dueOn: YESTERDAY, validUntil: YESTERDAY, thresholdPercent: 70)

        expect:
        assessment.status(TODAY, new Participation(10, 3), false) == status
        assessment.status(TODAY, new Participation(10, 3), true) == AssessmentStatus.OVERDUE

        where:
        stage       || status
        COMPLETED   || AssessmentStatus.COMPLETED
        REQUESTED   || AssessmentStatus.REQUESTED
        IN_PROGRESS || AssessmentStatus.IN_PROGRESS
    }

    def "every status a product can have comes out of the rules, not started also when there is no current assessment"() {
        given:
        def reached = new Participation(10, 7)
        def statuses = AssessmentStage.values().collectMany { stage ->
            [null, YESTERDAY, TOMORROW].collect { day ->
                assessment(stage: stage, dueOn: day, validUntil: day).status(TODAY, reached)
            } + assessment(stage: stage, dueOn: TOMORROW).status(TODAY, Participation.NONE)
        } as Set

        expect:
        statuses == AssessmentStatus.values() as Set
        MaturityAssessment.current([assessment(stage: CANCELLED)]).empty
    }

    def "the threshold copied into the assessment decides, not the current settings: #responded of #invited at #threshold%"() {
        given:
        def assessment = assessment(stage: IN_PROGRESS, thresholdPercent: threshold)
        def participation = new Participation(invited, responded)

        expect:
        assessment.thresholdReached(participation) == reached
        assessment.responsesNeeded(participation) == needed
        assessment.reportable(participation) == reportable
        !assessment.resultsVisible()

        where:
        invited | responded | threshold || reached | needed | reportable
        10      | 7         | 70        || true    | 0      | true
        10      | 6         | 70        || false   | 1      | false
        3       | 2         | 70        || false   | 1      | false
        3       | 2         | 66        || true    | 0      | false
        3       | 2         | 67        || false   | 1      | false
        3       | 3         | 70        || true    | 0      | true
        7       | 5         | 70        || true    | 0      | true
        20      | 13        | 70        || false   | 1      | false
        1       | 0         | 100       || false   | 1      | false
        1       | 1         | 100       || true    | 0      | false
        4       | 1         | 1         || true    | 0      | false
        0       | 0         | 1         || false   | 0      | false
        0       | 0         | 70        || false   | 0      | false
    }

    def "results are visible only once the stage closes the questionnaire, whatever the participation: #stage #visible"() {
        expect:
        assessment(stage: stage).resultsVisible() == visible

        where:
        stage            || visible
        REQUESTED        || false
        IN_PROGRESS      || false
        REPORT_REQUESTED || true
        UNDER_REVIEW     || true
        COMPLETED        || true
        CANCELLED        || false
    }

    def "only an assessment in progress takes responses and only a completed one is final"() {
        expect:
        AssessmentStage.values().findAll { assessment(stage: it).takesResponses() } == [IN_PROGRESS]
        AssessmentStage.values().findAll { !assessment(stage: it).preliminary() } == [COMPLETED]
    }

    def "the current assessment is the newest one that is not cancelled"() {
        given:
        def old = assessment(id: 1L, stage: COMPLETED, requestedAt: NOW.minusSeconds(3000))
        def requested = assessment(id: 2L, stage: REQUESTED, requestedAt: NOW.minusSeconds(2000))
        def cancelled = assessment(id: 3L, stage: CANCELLED, requestedAt: NOW.minusSeconds(1000))

        expect:
        MaturityAssessment.current([old, cancelled, requested]).get() == requested
        MaturityAssessment.current([old, cancelled]).get() == old
        MaturityAssessment.current([]).empty
    }

    def "two assessments requested in the same instant are told apart by their id"() {
        given:
        def first = assessment(id: 4L, stage: COMPLETED)
        def second = assessment(id: 5L, stage: COMPLETED)
        def unsaved = assessment(id: null, stage: REQUESTED)

        expect:
        MaturityAssessment.current([first, second]).get() == second
        MaturityAssessment.current([first, unsaved, second]).get() == unsaved
        [first, unsaved, second].sort(false, MaturityAssessment.NEWEST_FIRST) == [unsaved, second, first]
    }

    def "the next assessment is due when the newest completed assessment stops being valid"() {
        given:
        def older = assessment(id: 1L, stage: COMPLETED, requestedAt: NOW.minusSeconds(9000),
                validUntil: LocalDate.parse('2026-06-30'))
        def newer = assessment(id: 2L, stage: COMPLETED, requestedAt: NOW.minusSeconds(5000),
                validUntil: LocalDate.parse('2027-06-30'))
        def open = assessment(id: 3L, stage: IN_PROGRESS, requestedAt: NOW, validUntil: LocalDate.parse('2028-01-01'))

        expect:
        MaturityAssessment.nextDueOn([older, open, newer]) == LocalDate.parse('2027-06-30')
        MaturityAssessment.nextDueOn([open]) == null
        MaturityAssessment.nextDueOn([]) == null
    }

    def "a product has at most one open assessment: a #stage assessment blocks a new one"() {
        when:
        MaturityAssessment.requireNoneOpen([assessment(stage: COMPLETED), assessment(stage: stage)], 'Fund Accounting')

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'An assessment of Fund Accounting is already open.'

        where:
        stage << [REQUESTED, IN_PROGRESS, REPORT_REQUESTED, UNDER_REVIEW]
    }

    def "completed and cancelled assessments do not block a new one"() {
        when:
        MaturityAssessment.requireNoneOpen([assessment(stage: COMPLETED), assessment(stage: CANCELLED)], 'Fund Accounting')
        MaturityAssessment.requireNoneOpen([], 'Fund Accounting')

        then:
        noExceptionThrown()
    }

    def "starting a requested assessment takes the defaults of the settings"() {
        given:
        def requested = assessment(stage: REQUESTED, thresholdPercent: 70)

        when:
        def started = requested.start('Owner@BBH.com', NOW, TODAY, new AssessmentOpening(null, null, null), SETTINGS)

        then:
        with(started) {
            stage() == IN_PROGRESS
            startedAt() == NOW
            startedBy() == 'owner@bbh.com'
            ownerEmail() == 'owner@bbh.com'
            dueOn() == TODAY.plusDays(21)
            invitationText() == 'Please take part.'
            thresholdPercent() == 80
            requestedAt() == requested.requestedAt()
            version() == requested.version()
        }
    }

    def "starting takes the due day, the owner and the invitation the person chose"() {
        when:
        def started = assessment(stage: REQUESTED).start('owner@bbh.com', NOW, TODAY,
                new AssessmentOpening(TODAY, ' Lead@BBH.com ', ' Hi team '), SETTINGS)

        then:
        started.dueOn() == TODAY
        started.ownerEmail() == 'lead@bbh.com'
        started.invitationText() == 'Hi team'
    }

    def "a due day in the past, a wrong owner address and a long invitation are refused together"() {
        when:
        assessment(stage: REQUESTED).start('owner@bbh.com', NOW, TODAY,
                new AssessmentOpening(YESTERDAY, 'not an address', 'x' * 4001), SETTINGS)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [
                new FieldProblem('dueOn', AssessmentOpening.DUE_IN_THE_PAST),
                new FieldProblem('ownerEmail', EmailAddress.MESSAGE),
                new FieldProblem('invitationText', 'is too long: it may take at most 4000 bytes')]
    }

    def "only a requested assessment can start: #stage is refused"() {
        when:
        assessment(stage: stage).start('owner@bbh.com', NOW, TODAY, new AssessmentOpening(null, null, null), SETTINGS)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == message

        where:
        stage            || message
        IN_PROGRESS      || 'The assessment is in progress and cannot be in progress.'
        REPORT_REQUESTED || 'The assessment is report requested and cannot be in progress.'
        COMPLETED        || 'The assessment is completed and cannot be in progress.'
        CANCELLED        || 'The assessment is cancelled and cannot be in progress.'
    }

    def "every open assessment can be cancelled: #stage"() {
        when:
        def cancelled = assessment(stage: stage, version: 4L).cancel(4L, NOW)

        then:
        cancelled.stage() == CANCELLED
        cancelled.cancelledAt() == NOW
        cancelled.version() == 4L

        where:
        stage << [REQUESTED, IN_PROGRESS, REPORT_REQUESTED, UNDER_REVIEW]
    }

    def "a #stage assessment can no longer be cancelled"() {
        when:
        assessment(stage: stage, version: 4L).cancel(4L, NOW)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == message

        where:
        stage     || message
        COMPLETED || 'The assessment is completed and can no longer be cancelled.'
        CANCELLED || 'The assessment is cancelled and can no longer be cancelled.'
    }

    def "cancelling with a stale version is the usual conflict"() {
        when:
        assessment(stage: IN_PROGRESS, version: 4L).cancel(3L, NOW)

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == STALE_VERSION
    }

    def "the previous assessment is the newest older one of the product with a snapshot"() {
        given:
        def oldest = assessment(id: 1L, stage: COMPLETED, requestedAt: NOW.minusSeconds(9000), snapshot: SNAPSHOT)
        def older = assessment(id: 2L, stage: COMPLETED, requestedAt: NOW.minusSeconds(7000), snapshot: SNAPSHOT)
        def cancelled = assessment(id: 3L, stage: CANCELLED, requestedAt: NOW.minusSeconds(6000), snapshot: SNAPSHOT)
        def withoutSnapshot = assessment(id: 4L, stage: COMPLETED, requestedAt: NOW.minusSeconds(5000))
        def otherProduct = assessment(id: 5L, productId: 8L, stage: COMPLETED, requestedAt: NOW.minusSeconds(4000),
                snapshot: SNAPSHOT)
        def current = assessment(id: 6L, stage: IN_PROGRESS, requestedAt: NOW)
        def newer = assessment(id: 7L, stage: COMPLETED, requestedAt: NOW.plusSeconds(10), snapshot: SNAPSHOT)
        def all = [oldest, older, cancelled, withoutSnapshot, otherProduct, current, newer]

        expect:
        current.previous(all).get() == older
        older.previous(all).get() == oldest
        oldest.previous(all).empty
    }

    def "the texts of the conflicts name the product and the threshold"() {
        expect:
        MaturityAssessment.notTakingPart('Fund Accounting') == 'Fund Accounting does not take part in Agile COE.'
        MaturityAssessment.RESULTS_HIDDEN == 'Results are shown once the report is requested. Requesting the ' +
                'report closes the questionnaire, so nobody can work out one person\'s answers from changes in the ' +
                'results.'
    }

    def "the e-mail addresses of an assessment are kept trimmed and lower case"() {
        when:
        def assessment = assessment(stage: IN_PROGRESS).withOwnerEmail(' Owner@BBH.com ')
                .withRequestedBy('Anna@BBH.com').withStartedBy('  ')

        then:
        assessment.ownerEmail() == 'owner@bbh.com'
        assessment.requestedBy() == 'anna@bbh.com'
        assessment.startedBy() == null
    }

    static MaturityAssessment assessment(Map values) {
        MaturityAssessment.request(values.containsKey('productId') ? values.productId as long : 7L,
                'anna.kowalska@bbh.com', null,
                values.containsKey('thresholdPercent') ? values.thresholdPercent as int : 70,
                values.containsKey('requestedAt') ? values.requestedAt as Instant : NOW)
                .withId(values.containsKey('id') ? values.id as Long : 1L)
                .withStage(values.stage as AssessmentStage)
                .withDueOn(values.dueOn as LocalDate)
                .withValidUntil(values.validUntil as LocalDate)
                .withSnapshot(values.snapshot as AssessmentSnapshot)
                .withVersion(values.containsKey('version') ? values.version as Long : 0L)
    }
}
