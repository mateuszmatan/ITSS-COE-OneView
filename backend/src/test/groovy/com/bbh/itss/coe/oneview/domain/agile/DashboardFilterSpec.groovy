package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.OVERDUE
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.READY_FOR_REVIEW

class DashboardFilterSpec extends Specification {

    static final String STATUSES = 'use one of NOT_STARTED, REQUESTED, IN_PROGRESS, READY_FOR_REVIEW, ' +
            'REPORT_REQUESTED, UNDER_REVIEW, COMPLETED, OVERDUE'

    def "without parameters the filter shows every pillar and status of the latest assessment"() {
        when:
        def filter = DashboardFilter.of(null, null, null)

        then:
        filter == DashboardFilter.ALL
        filter.pillar() == null
        filter.period() == AssessmentPeriod.LATEST
        filter.status() == null
        filter.showsPillar('Corporate Technology')
        filter.showsPillar(null)
        AssessmentStatus.values().every { filter.showsStatus(it) }
    }

    def "a pillar, a half-year and a status narrow the filter"() {
        when:
        def filter = DashboardFilter.of('  Corporate Technology ', '2026-h2', ' ready_for_review ')

        then:
        filter == new DashboardFilter('Corporate Technology', AssessmentPeriod.of('2026-H2'), READY_FOR_REVIEW)
        filter.showsPillar('Corporate Technology')
        !filter.showsPillar('corporate technology')
        !filter.showsPillar(null)
        filter.showsStatus(READY_FOR_REVIEW)
        !filter.showsStatus(COMPLETED)
        !filter.showsStatus(OVERDUE)
    }

    def "blank parameters are no parameters"() {
        expect:
        DashboardFilter.of(' ', ' ', ' ') == DashboardFilter.ALL
        new DashboardFilter(null, null, null) == DashboardFilter.ALL
    }

    def "an unknown period and an unknown status are refused together"() {
        when:
        DashboardFilter.of('Other', '2026-H5', 'DONE')

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('period', 'choose LATEST or a half-year such as 2026-H2'),
                               new FieldProblem('status', STATUSES)]
    }

    def "an unknown status alone is refused on the field status"() {
        when:
        DashboardFilter.of(null, 'LATEST', 'CANCELLED')

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('status', STATUSES)]
    }
}
