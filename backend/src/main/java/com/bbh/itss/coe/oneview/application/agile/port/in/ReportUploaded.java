package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;
import com.bbh.itss.coe.oneview.domain.agile.UploadedReport;

import java.util.List;

public record ReportUploaded(UploadedReport report, boolean completed, List<OutgoingNotification> outgoing) {

    public ReportUploaded {
        outgoing = List.copyOf(outgoing);
    }
}
