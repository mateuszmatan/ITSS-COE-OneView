package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.OVERDUE
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.READY_FOR_REVIEW

class StatusCountSpec extends Specification {

    def "the distribution always has the eight statuses in the order of the lifecycle"() {
        given:
        def standings = [COMPLETED, OVERDUE, COMPLETED, READY_FOR_REVIEW].withIndex().collect { status, index ->
            new ProductStanding(index, [], null, Participation.NONE, status, null, null, null)
        }

        expect:
        StatusCount.of(standings).collect { [it.status().name(), it.products()] } == [
                ['NOT_STARTED', 0], ['REQUESTED', 0], ['IN_PROGRESS', 0], ['READY_FOR_REVIEW', 1],
                ['REPORT_REQUESTED', 0], ['UNDER_REVIEW', 0], ['COMPLETED', 2], ['OVERDUE', 1]]
        StatusCount.of([])*.status() == AssessmentStatus.values() as List
        StatusCount.of([])*.products() == [0] * 8
    }
}
