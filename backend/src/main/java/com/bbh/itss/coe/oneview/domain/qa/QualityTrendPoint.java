package com.bbh.itss.coe.oneview.domain.qa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public record QualityTrendPoint(LocalDate date, long testCases, long automatedTestCases, long automatedExecutions,
                                long manualExecutions, long passed, long failed, long openDefects,
                                long newDefects, long resolvedDefects) {

    public static List<QualityTrendPoint> sum(Collection<List<QualityTrendPoint>> trends) {
        Map<LocalDate, QualityTrendPoint> byDate = new TreeMap<>();
        trends.forEach(trend -> trend.forEach(point -> byDate.merge(point.date(), point, QualityTrendPoint::plus)));
        return List.copyOf(byDate.values());
    }

    public QualityTrendPoint plus(QualityTrendPoint other) {
        return new QualityTrendPoint(date, testCases + other.testCases, automatedTestCases + other.automatedTestCases,
                automatedExecutions + other.automatedExecutions, manualExecutions + other.manualExecutions,
                passed + other.passed, failed + other.failed, openDefects + other.openDefects,
                newDefects + other.newDefects, resolvedDefects + other.resolvedDefects);
    }

    public BigDecimal automationCoverage() {
        return QualityFigures.percent(automatedTestCases, testCases);
    }
}
