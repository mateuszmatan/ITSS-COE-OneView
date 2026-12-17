package com.bbh.itss.coe.oneview.domain.qa;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.CRITICAL;

public record QualityMeasurement(List<QualityTrendPoint> trend, Map<DefectSeverity, Long> openDefects,
                                 long manualHoursSaved) {

    public static final QualityMeasurement NONE = new QualityMeasurement(List.of(), Map.of(), 0);

    public QualityMeasurement {
        trend = List.copyOf(trend);
        Map<DefectSeverity, Long> bySeverity = new EnumMap<>(DefectSeverity.class);
        for (DefectSeverity severity : DefectSeverity.values()) {
            bySeverity.put(severity, openDefects.getOrDefault(severity, 0L));
        }
        openDefects = Collections.unmodifiableMap(bySeverity);
    }

    public QualityFigures figures() {
        long testCases = trend.isEmpty() ? 0 : trend.getLast().testCases();
        long automatedTestCases = trend.isEmpty() ? 0 : trend.getLast().automatedTestCases();
        return new QualityFigures(1, testCases, automatedTestCases, total(QualityTrendPoint::automatedExecutions),
                total(QualityTrendPoint::manualExecutions), total(QualityTrendPoint::passed),
                total(QualityTrendPoint::failed), openDefects.values().stream().mapToLong(Long::longValue).sum(),
                openDefects.get(CRITICAL), manualHoursSaved);
    }

    private long total(ToLongFunction<QualityTrendPoint> figure) {
        return trend.stream().mapToLong(figure).sum();
    }
}
