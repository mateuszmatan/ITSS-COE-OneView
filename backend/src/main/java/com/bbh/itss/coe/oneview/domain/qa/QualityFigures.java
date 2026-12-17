package com.bbh.itss.coe.oneview.domain.qa;

import java.math.BigDecimal;

import static java.math.RoundingMode.HALF_UP;

public record QualityFigures(int applications, long testCases, long automatedTestCases, long automatedExecutions,
                             long manualExecutions, long passed, long failed, long openDefects,
                             long criticalDefects, long manualHoursSaved) {

    public static final QualityFigures NONE = new QualityFigures(0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public QualityFigures plus(QualityFigures other) {
        return new QualityFigures(applications + other.applications, testCases + other.testCases,
                automatedTestCases + other.automatedTestCases, automatedExecutions + other.automatedExecutions,
                manualExecutions + other.manualExecutions, passed + other.passed, failed + other.failed,
                openDefects + other.openDefects, criticalDefects + other.criticalDefects,
                manualHoursSaved + other.manualHoursSaved);
    }

    public long testExecutions() {
        return automatedExecutions + manualExecutions;
    }

    public BigDecimal passRate() {
        return percent(passed, passed + failed);
    }

    public BigDecimal automationCoverage() {
        return percent(automatedTestCases, testCases);
    }

    static BigDecimal percent(long part, long whole) {
        return whole <= 0 ? null
                : BigDecimal.valueOf(part).multiply(HUNDRED).divide(BigDecimal.valueOf(whole), 1, HALF_UP);
    }
}
