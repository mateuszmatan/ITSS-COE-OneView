package com.bbh.itss.coe.oneview.domain.qa

import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.qa.QualityChartCategory.AUTOMATED_TESTING
import static com.bbh.itss.coe.oneview.domain.qa.QualityChartCategory.MANUAL_TESTING
import static com.bbh.itss.coe.oneview.domain.qa.QualityChartCategory.QUALITY_ISSUES
import static com.bbh.itss.coe.oneview.domain.qa.QualityChartCategory.TEST_EXECUTION

class QualityChartSpec extends Specification {

    def "the charts of an application are grouped in four categories"() {
        expect:
        QualityChartCategory.values()*.name() == ['TEST_EXECUTION', 'AUTOMATED_TESTING', 'MANUAL_TESTING', 'QUALITY_ISSUES']
        QualityChartCategory.values()*.title() == ['Test execution', 'Automated testing', 'Manual testing', 'Quality issues']
    }

    def "the #category category holds #charts"() {
        expect:
        QualityChart.values().findAll { it.category() == category }.collectEntries { [it.name(), it.title()] } == charts

        where:
        category          || charts
        TEST_EXECUTION    || [TEST_EXECUTION_TRENDS: 'Test execution trends', PASSED_VS_FAILED: 'Passed vs failed tests',
                              EXECUTION_HISTORY    : 'Test execution history']
        AUTOMATED_TESTING || [AUTOMATED_EXECUTIONS: 'Automated test executions', AUTOMATION_COVERAGE: 'Automation coverage',
                              AUTOMATION_TRENDS   : 'Automation trends']
        MANUAL_TESTING    || [MANUAL_EXECUTIONS    : 'Manual test executions', MANUAL_TEST_CASES: 'Manual test cases',
                              MANUAL_TESTING_TRENDS: 'Manual testing trends', MANUAL_HOURS_SAVED: 'Manual hours saved']
        QUALITY_ISSUES    || [OPEN_DEFECTS : 'Open defects', DEFECT_SEVERITY: 'Defect severity distribution',
                              DEFECT_TRENDS: 'Defect trends', CODE_QUALITY: 'Code quality']
    }

    def "there are fourteen charts, category by category, with names that fit their column"() {
        expect:
        QualityChart.values().size() == 14
        QualityChart.values()*.category() == [TEST_EXECUTION] * 3 + [AUTOMATED_TESTING] * 3 + [MANUAL_TESTING] * 4 +
                [QUALITY_ISSUES] * 4
        QualityChart.values().every { it.name().length() <= 60 }
    }

    def "defects are told apart by four severities, the worst first, and every figure is sample data today"() {
        expect:
        DefectSeverity.values()*.name() == ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']
        QualitySource.values()*.name() == ['SAMPLE']
    }
}
