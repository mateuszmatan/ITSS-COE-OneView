package com.bbh.itss.coe.oneview.domain.qa;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum QualityChartCategory {

    TEST_EXECUTION("Test execution"),
    AUTOMATED_TESTING("Automated testing"),
    MANUAL_TESTING("Manual testing"),
    QUALITY_ISSUES("Quality issues");

    private final String title;
}
