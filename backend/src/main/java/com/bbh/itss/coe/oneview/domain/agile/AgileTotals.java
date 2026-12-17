package com.bbh.itss.coe.oneview.domain.agile;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.COMPLETED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.IN_PROGRESS;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.OVERDUE;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.READY_FOR_REVIEW;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.REPORT_REQUESTED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.REQUESTED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.UNDER_REVIEW;

public record AgileTotals(int products, int requested, int inProgress, int completed, int overdue, int notStarted,
                          Double averageMaturity, Participation participation) {

    public static final Set<AssessmentStatus> IN_PROGRESS_GROUP =
            EnumSet.of(IN_PROGRESS, READY_FOR_REVIEW, REPORT_REQUESTED, UNDER_REVIEW);

    public static AgileTotals of(Collection<ProductStanding> standings) {
        return new AgileTotals(standings.size(), count(standings, EnumSet.of(REQUESTED)),
                count(standings, IN_PROGRESS_GROUP), count(standings, EnumSet.of(COMPLETED)),
                count(standings, EnumSet.of(OVERDUE)), count(standings, EnumSet.of(NOT_STARTED)),
                MaturityScale.mean(standings.stream().map(ProductStanding::maturity).toList()),
                new Participation(standings.stream().mapToInt(standing -> standing.participation().invited()).sum(),
                        standings.stream().mapToInt(standing -> standing.participation().responded()).sum()));
    }

    public AgileTotals withMaturityOf(Collection<ProductStanding> scored) {
        return new AgileTotals(products, requested, inProgress, completed, overdue, notStarted,
                MaturityScale.mean(scored.stream().map(ProductStanding::maturity).toList()), participation);
    }

    public String maturityLabel() {
        return MaturityScale.categoryLabel(averageMaturity);
    }

    public Double participationRate() {
        return participation.rate();
    }

    private static int count(Collection<ProductStanding> standings, Set<AssessmentStatus> statuses) {
        return (int) standings.stream().filter(standing -> statuses.contains(standing.status())).count();
    }
}
