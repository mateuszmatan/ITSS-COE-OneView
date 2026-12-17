package com.bbh.itss.coe.oneview.domain.agile;

import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.UNDER_REVIEW;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED;
import static java.time.ZoneOffset.UTC;

public record ProductStanding(long productId, List<MaturityAssessment> assessments, MaturityAssessment assessment,
                              Participation participation, AssessmentStatus status, MaturityAssessment rated,
                              LocalDate lastAssessmentOn, LocalDate nextAssessmentDueOn) {

    public static final Set<AssessmentStage> RATED_STAGES = EnumSet.of(REPORT_REQUESTED, UNDER_REVIEW, COMPLETED);

    public ProductStanding {
        assessments = List.copyOf(assessments);
    }

    public static ProductStanding of(long productId, Collection<MaturityAssessment> ofProduct,
                                     Map<Long, Participation> participation, AssessmentPeriod period,
                                     LocalDate today) {
        List<MaturityAssessment> kept = ofProduct.stream()
                .filter(assessment -> assessment.stage() != CANCELLED)
                .sorted(MaturityAssessment.NEWEST_FIRST)
                .toList();
        List<MaturityAssessment> inPeriod = kept.stream().filter(period::includes).toList();
        MaturityAssessment assessment = inPeriod.isEmpty() ? null : inPeriod.get(0);
        Participation counted = assessment == null ? Participation.NONE
                : participation.getOrDefault(assessment.id(), Participation.NONE);
        AssessmentStatus status = assessment == null ? NOT_STARTED
                : assessment.status(today, counted, assessment == kept.get(0));
        MaturityAssessment rated = inPeriod.stream()
                .filter(candidate -> RATED_STAGES.contains(candidate.stage()))
                .findFirst().orElse(null);
        Optional<MaturityAssessment> completed = kept.stream()
                .filter(candidate -> candidate.stage() == COMPLETED)
                .findFirst();
        return new ProductStanding(productId, kept, assessment, counted, status, rated,
                completed.map(MaturityAssessment::completedAt).map(at -> LocalDate.ofInstant(at, UTC)).orElse(null),
                MaturityAssessment.nextDueOn(kept));
    }

    public Long assessmentId() {
        return assessment == null ? null : assessment.id();
    }

    public boolean open() {
        return assessments.stream().anyMatch(MaturityAssessment::open);
    }

    public Double maturity() {
        return rated == null || rated.snapshot() == null ? null : rated.snapshot().overall();
    }

    public String maturityLabel() {
        return MaturityScale.categoryLabel(maturity());
    }

    public boolean preliminary() {
        return rated != null && rated.preliminary();
    }

    public Double categoryAverage(long categoryId) {
        return rated == null || rated.snapshot() == null ? null : rated.snapshot().average(categoryId);
    }
}
