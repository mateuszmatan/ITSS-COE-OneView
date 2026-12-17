package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.UNDER_REVIEW

class AssessmentStageSpec extends Specification {

    def "an assessment in stage #stage moves on to #next"() {
        expect:
        stage.next() == next as Set
        next.every { stage.movesTo(it) }
        (AssessmentStage.values() - next).every { !stage.movesTo(it) }

        where:
        stage            || next
        REQUESTED        || [IN_PROGRESS, CANCELLED]
        IN_PROGRESS      || [REPORT_REQUESTED, CANCELLED]
        REPORT_REQUESTED || [UNDER_REVIEW, COMPLETED, CANCELLED]
        UNDER_REVIEW     || [COMPLETED, CANCELLED]
        COMPLETED        || []
        CANCELLED        || []
    }

    def "no stage moves back to requested and every open stage can be cancelled"() {
        expect:
        AssessmentStage.values().every { !it.movesTo(REQUESTED) }
        AssessmentStage.values().findAll { it.movesTo(CANCELLED) } == AssessmentStage.values().findAll { it.open() }
    }

    def "requested, in progress, report requested and under review are open"() {
        expect:
        AssessmentStage.values().findAll { it.open() } == [REQUESTED, IN_PROGRESS, REPORT_REQUESTED, UNDER_REVIEW]
    }

    def "requesting the report closes the questionnaire for good"() {
        expect:
        AssessmentStage.values().findAll { it.closesQuestionnaire() } == [REPORT_REQUESTED, UNDER_REVIEW, COMPLETED]
    }

    def "the stages have labels in sentence case"() {
        expect:
        AssessmentStage.values()*.label() == ['Requested', 'In progress', 'Report requested', 'Under review',
                                              'Completed', 'Cancelled']
    }
}
