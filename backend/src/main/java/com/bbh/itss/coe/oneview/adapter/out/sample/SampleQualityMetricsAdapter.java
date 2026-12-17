package com.bbh.itss.coe.oneview.adapter.out.sample;

import com.bbh.itss.coe.oneview.application.qa.port.out.QualityMetricsPort;
import com.bbh.itss.coe.oneview.domain.qa.QualityMeasurement;
import com.bbh.itss.coe.oneview.domain.qa.QualityRange;
import com.bbh.itss.coe.oneview.domain.qa.QualityRange.Bucket;
import com.bbh.itss.coe.oneview.domain.qa.QualitySource;
import com.bbh.itss.coe.oneview.domain.qa.QualityTrendPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;

@Component
@RequiredArgsConstructor
class SampleQualityMetricsAdapter implements QualityMetricsPort {

    private static final int MINUTES_PER_HOUR = 60;

    private final Clock clock;

    @Override
    public QualitySource source() {
        return QualitySource.SAMPLE;
    }

    @Override
    public QualityMeasurement measure(long productId, QualityRange range) {
        LocalDate today = LocalDate.now(clock);
        SampleApplication application = SampleApplication.of(productId);
        Map<LocalDate, SampleDay> days = application.history(today).stream()
                .collect(toMap(SampleDay::date, identity()));
        List<QualityTrendPoint> trend = range.buckets(today).stream().map(bucket -> point(bucket, days)).toList();
        long automatedExecutions = trend.stream().mapToLong(QualityTrendPoint::automatedExecutions).sum();
        return new QualityMeasurement(trend, application.bySeverity(days.get(today).openDefects()),
                Math.round((double) automatedExecutions * application.minutesSavedPerRun() / MINUTES_PER_HOUR));
    }

    private static QualityTrendPoint point(Bucket bucket, Map<LocalDate, SampleDay> days) {
        List<SampleDay> covered = bucket.days().map(days::get).toList();
        SampleDay latest = covered.getLast();
        return new QualityTrendPoint(bucket.from(), latest.testCases(), latest.automatedTestCases(),
                total(covered, SampleDay::automatedExecutions), total(covered, SampleDay::manualExecutions),
                total(covered, SampleDay::passed), total(covered, SampleDay::failed), latest.openDefects(),
                total(covered, SampleDay::newDefects), total(covered, SampleDay::resolvedDefects));
    }

    private static long total(List<SampleDay> days, ToLongFunction<SampleDay> figure) {
        return days.stream().mapToLong(figure).sum();
    }
}
