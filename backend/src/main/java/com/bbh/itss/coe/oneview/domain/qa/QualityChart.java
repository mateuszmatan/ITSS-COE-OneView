package com.bbh.itss.coe.oneview.domain.qa;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import static com.bbh.itss.coe.oneview.domain.qa.QualityChartCategory.AUTOMATED_TESTING;
import static com.bbh.itss.coe.oneview.domain.qa.QualityChartCategory.MANUAL_TESTING;
import static com.bbh.itss.coe.oneview.domain.qa.QualityChartCategory.QUALITY_ISSUES;
import static com.bbh.itss.coe.oneview.domain.qa.QualityChartCategory.TEST_EXECUTION;

@Getter
@RequiredArgsConstructor
public enum QualityChart {

    TEST_EXECUTION_TRENDS(TEST_EXECUTION, "Test execution trends"),
    PASSED_VS_FAILED(TEST_EXECUTION, "Passed vs failed tests"),
    EXECUTION_HISTORY(TEST_EXECUTION, "Test execution history"),
    AUTOMATED_EXECUTIONS(AUTOMATED_TESTING, "Automated test executions"),
    AUTOMATION_COVERAGE(AUTOMATED_TESTING, "Automation coverage"),
    AUTOMATION_TRENDS(AUTOMATED_TESTING, "Automation trends"),
    MANUAL_EXECUTIONS(MANUAL_TESTING, "Manual test executions"),
    MANUAL_TEST_CASES(MANUAL_TESTING, "Manual test cases"),
    MANUAL_TESTING_TRENDS(MANUAL_TESTING, "Manual testing trends"),
    MANUAL_HOURS_SAVED(MANUAL_TESTING, "Manual hours saved"),
    OPEN_DEFECTS(QUALITY_ISSUES, "Open defects"),
    DEFECT_SEVERITY(QUALITY_ISSUES, "Defect severity distribution"),
    DEFECT_TRENDS(QUALITY_ISSUES, "Defect trends"),
    CODE_QUALITY(QUALITY_ISSUES, "Code quality");

    private final QualityChartCategory category;
    private final String title;
}
