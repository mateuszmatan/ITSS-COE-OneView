package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import java.time.Instant

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.assessment
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.at

class AssessmentPeriodSpec extends Specification {

    def "'#key' is the period #expected"() {
        expect:
        AssessmentPeriod.of(key) == new AssessmentPeriod(expected)

        where:
        key          || expected
        null         || 'LATEST'
        ''           || 'LATEST'
        '   '        || 'LATEST'
        'LATEST'     || 'LATEST'
        ' latest '   || 'LATEST'
        '2026-H2'    || '2026-H2'
        ' 2025-h1 '  || '2025-H1'
    }

    def "'#key' is no period and is refused on the field period"() {
        when:
        AssessmentPeriod.of(key)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('period', 'choose LATEST or a half-year such as 2026-H2')]
        AssessmentPeriod.parse(key).isEmpty()

        where:
        key << ['2026', '2026-H3', '2026-H0', '26-H1', 'H1-2026', '2026 H1', '2026-Q1', 'latest-1']
    }

    def "an assessment requested at #requestedAt belongs to the half-year #expected (UTC)"() {
        expect:
        AssessmentPeriod.containing(Instant.parse(requestedAt)) == new AssessmentPeriod(expected)

        where:
        requestedAt                || expected
        '2026-01-01T00:00:00Z'     || '2026-H1'
        '2026-06-30T23:59:59.999Z' || '2026-H1'
        '2026-07-01T00:00:00Z'     || '2026-H2'
        '2026-12-31T23:59:59Z'     || '2026-H2'
        '2025-12-31T23:59:59Z'     || '2025-H2'
    }

    def "the latest assessment and a half-year have labels for the filter"() {
        expect:
        AssessmentPeriod.LATEST.latest()
        AssessmentPeriod.LATEST.label() == 'Latest assessment'
        !AssessmentPeriod.of('2026-H2').latest()
        AssessmentPeriod.of('2026-H2').label() == '2026 H2'
        AssessmentPeriod.of('2019-H1').label() == '2019 H1'
    }

    def "the latest assessment includes every assessment, a half-year only those requested in it"() {
        given:
        def june = assessment(requestedAt: Instant.parse('2026-06-30T23:00:00Z'))
        def july = assessment(requestedAt: Instant.parse('2026-07-01T01:00:00Z'))

        expect:
        AssessmentPeriod.LATEST.includes(june)
        AssessmentPeriod.LATEST.includes(july)
        AssessmentPeriod.of('2026-H1').includes(june)
        !AssessmentPeriod.of('2026-H1').includes(july)
        AssessmentPeriod.of('2026-H2').includes(july)
        !AssessmentPeriod.of('2025-H1').includes(june)
    }

    def "the choices are the latest assessment, then every half-year with an assessment that was not cancelled, newest first"() {
        given:
        def assessments = [assessment(requestedAt: at('2025-03-01'), stage: COMPLETED),
                           assessment(requestedAt: at('2026-09-01'), stage: IN_PROGRESS),
                           assessment(requestedAt: at('2025-05-01'), stage: COMPLETED),
                           assessment(requestedAt: at('2024-11-01'), stage: CANCELLED),
                           assessment(requestedAt: at('2025-10-01'))]

        expect:
        AssessmentPeriod.choices(assessments)*.key() == ['LATEST', '2026-H2', '2025-H2', '2025-H1']
        AssessmentPeriod.choices([])*.key() == ['LATEST']
        AssessmentPeriod.choices([]) == [AssessmentPeriod.LATEST]
    }
}
