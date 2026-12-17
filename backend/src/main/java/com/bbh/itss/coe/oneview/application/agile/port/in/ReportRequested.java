package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;

public record ReportRequested(AssessmentView assessment, boolean again, OutgoingNotification outgoing) {
}
