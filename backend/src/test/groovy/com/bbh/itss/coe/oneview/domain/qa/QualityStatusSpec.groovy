package com.bbh.itss.coe.oneview.domain.qa

import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.AT_RISK
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.NEEDS_ATTENTION
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.NO_DATA
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.ON_TARGET

class QualityStatusSpec extends Specification {

    static final QualityTargets TARGETS = new QualityTargets(80, 95, 1)

    def "an application with #situation is #status"() {
        expect:
        QualityStatus.of(figures(passed, failed, automated, critical), TARGETS) == status

        where:
        situation                                        | passed | failed | automated | critical || status
        'no executions'                                  | 0      | 0      | 900       | 5        || NO_DATA
        'everything at its target'                       | 950    | 50     | 800       | 1        || ON_TARGET
        'everything above its target'                    | 1000   | 0      | 1000      | 0        || ON_TARGET
        'more critical defects than allowed'             | 1000   | 0      | 1000      | 2        || AT_RISK
        'a pass rate more than 10 points below'          | 849    | 151    | 1000      | 0        || AT_RISK
        'a pass rate exactly 10 points below'            | 850    | 150    | 1000      | 0        || NEEDS_ATTENTION
        'a pass rate just below its target'              | 949    | 51     | 1000      | 0        || NEEDS_ATTENTION
        'an automation coverage below its target'        | 1000   | 0      | 799       | 0        || NEEDS_ATTENTION
        'coverage and pass rate below, pass rate far'    | 500    | 500    | 100       | 0        || AT_RISK
        'no automated test case at all'                  | 1000   | 0      | 0         | 0        || NEEDS_ATTENTION
    }

    def "the pass rate is compared as it is shown, with one decimal"() {
        expect:
        QualityStatus.of(figures(94_960, 5_040, 1000, 0), TARGETS) == ON_TARGET
        QualityStatus.of(figures(94_940, 5_060, 1000, 0), TARGETS) == NEEDS_ATTENTION
    }

    def "an application without test cases has no coverage and so needs attention while a coverage is aimed at"() {
        given:
        def figures = new QualityFigures(1, 0, 0, 100, 0, 100, 0, 0, 0, 0)

        expect:
        QualityStatus.of(figures, TARGETS) == NEEDS_ATTENTION
        QualityStatus.of(figures, new QualityTargets(0, 95, 1)) == ON_TARGET
    }

    def "a group is as bad as the worst of its applications that have data: #statuses"() {
        expect:
        QualityStatus.worst(statuses) == worst

        where:
        statuses                                       || worst
        []                                             || NO_DATA
        [NO_DATA, NO_DATA]                             || NO_DATA
        [ON_TARGET, NO_DATA]                           || ON_TARGET
        [ON_TARGET, NEEDS_ATTENTION, ON_TARGET]        || NEEDS_ATTENTION
        [NEEDS_ATTENTION, AT_RISK, ON_TARGET, NO_DATA] || AT_RISK
        [NO_DATA, AT_RISK]                             || AT_RISK
    }

    def "the statuses are told in the order of the legend"() {
        expect:
        QualityStatus.values()*.name() == ['ON_TARGET', 'NEEDS_ATTENTION', 'AT_RISK', 'NO_DATA']
    }

    private static QualityFigures figures(long passed, long failed, long automatedCases, long critical) {
        new QualityFigures(1, 1000, automatedCases, passed + failed, 0, passed, failed, critical + 4, critical, 0)
    }
}
