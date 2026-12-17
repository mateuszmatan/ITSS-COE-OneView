package com.bbh.itss.coe.oneview.domain.agile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AssessmentStatus {

    NOT_STARTED("Not started"),
    REQUESTED("Requested"),
    IN_PROGRESS("In progress"),
    READY_FOR_REVIEW("Ready for review"),
    REPORT_REQUESTED("Report requested"),
    UNDER_REVIEW("Under review"),
    COMPLETED("Completed"),
    OVERDUE("Overdue");

    private final String label;
}
