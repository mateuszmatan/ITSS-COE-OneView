package com.bbh.itss.coe.oneview.domain.agile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.EnumSet;
import java.util.Set;

@Getter
@RequiredArgsConstructor
public enum AssessmentStage {

    REQUESTED("Requested"),
    IN_PROGRESS("In progress"),
    REPORT_REQUESTED("Report requested"),
    UNDER_REVIEW("Under review"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    private final String label;

    public boolean open() {
        return this == REQUESTED || this == IN_PROGRESS || this == REPORT_REQUESTED || this == UNDER_REVIEW;
    }

    public boolean closesQuestionnaire() {
        return this == REPORT_REQUESTED || this == UNDER_REVIEW || this == COMPLETED;
    }

    public Set<AssessmentStage> next() {
        return switch (this) {
            case REQUESTED -> EnumSet.of(IN_PROGRESS, CANCELLED);
            case IN_PROGRESS -> EnumSet.of(REPORT_REQUESTED, CANCELLED);
            case REPORT_REQUESTED -> EnumSet.of(UNDER_REVIEW, COMPLETED, CANCELLED);
            case UNDER_REVIEW -> EnumSet.of(COMPLETED, CANCELLED);
            case COMPLETED, CANCELLED -> EnumSet.noneOf(AssessmentStage.class);
        };
    }

    public boolean movesTo(AssessmentStage stage) {
        return next().contains(stage);
    }
}
