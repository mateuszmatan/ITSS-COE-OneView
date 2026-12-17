package com.bbh.itss.coe.oneview.domain.agile;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED;
import static java.time.ZoneOffset.UTC;

public record CompletionMonth(YearMonth month, int requested, int completed) {

    public static final int MONTHS = 12;

    public static List<CompletionMonth> trend(Collection<ProductStanding> standings, LocalDate today) {
        YearMonth last = YearMonth.from(today);
        List<MaturityAssessment> assessments = standings.stream()
                .flatMap(standing -> standing.assessments().stream())
                .toList();
        return IntStream.range(0, MONTHS)
                .mapToObj(back -> last.minusMonths(MONTHS - 1L - back))
                .map(month -> new CompletionMonth(month,
                        (int) assessments.stream().filter(assessment -> in(month, assessment.requestedAt())).count(),
                        (int) assessments.stream()
                                .filter(assessment -> assessment.stage() == COMPLETED)
                                .filter(assessment -> in(month, assessment.completedAt()))
                                .count()))
                .toList();
    }

    private static boolean in(YearMonth month, Instant at) {
        return at != null && YearMonth.from(at.atZone(UTC)).equals(month);
    }
}
