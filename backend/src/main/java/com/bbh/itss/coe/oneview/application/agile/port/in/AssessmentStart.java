package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;

import java.util.List;

public record AssessmentStart(AssessmentView assessment, boolean created, List<OutgoingNotification> outgoing) {

    public AssessmentStart {
        outgoing = List.copyOf(outgoing);
    }
}
