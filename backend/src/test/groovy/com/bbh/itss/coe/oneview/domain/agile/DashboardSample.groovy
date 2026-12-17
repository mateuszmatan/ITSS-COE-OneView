package com.bbh.itss.coe.oneview.domain.agile

import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REQUESTED

class DashboardSample {

    static final LocalDate TODAY = LocalDate.parse('2026-12-16')
    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')

    static MaturityAssessment assessment(Map values) {
        MaturityAssessment.request((values.productId ?: 1L) as long, 'owner@bbh.com', null,
                (values.thresholdPercent ?: 70) as int, (values.requestedAt ?: NOW) as Instant)
                .withId(values.id as Long)
                .withStage((values.stage ?: REQUESTED) as AssessmentStage)
                .withDueOn(values.dueOn as LocalDate)
                .withCompletedAt(values.completedAt as Instant)
                .withValidUntil(values.validUntil as LocalDate)
                .withSnapshot(values.snapshot as AssessmentSnapshot)
                .withVersion(0L)
    }

    static AssessmentSnapshot snapshot(Double overall, Map<Long, Double> categories = [:]) {
        new AssessmentSnapshot(5, overall, 3.5d, categories.collect { id, average ->
            new CategorySnapshot(id, average, 0.1d)
        })
    }

    static Instant at(String day) {
        Instant.parse(day + 'T09:00:00Z')
    }

    static ProductStanding standing(long productId, List<MaturityAssessment> assessments,
                                    Map<Long, Participation> participation = [:],
                                    AssessmentPeriod period = AssessmentPeriod.LATEST) {
        ProductStanding.of(productId, assessments, participation, period, TODAY)
    }
}
