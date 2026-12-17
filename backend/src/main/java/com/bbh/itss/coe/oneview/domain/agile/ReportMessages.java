package com.bbh.itss.coe.oneview.domain.agile;

import lombok.NoArgsConstructor;

import java.util.List;

import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REPORT_REQUEST;
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REPORT_UPLOADED;
import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
public final class ReportMessages {

    public static NotificationMessage reportRequest(ReportRequest request, String subject, String text) {
        return new NotificationMessage(REPORT_REQUEST, request.to(), request.copyTo(), subject, text);
    }

    public static NotificationMessage reportUploaded(String team, String product, UploadedReport report,
                                                     MaturityAssessment assessment, boolean first, String to) {
        String text = "Hi,\n\n" + report.uploadedBy() + " uploaded " + (first ? "the" : "a new version of the")
                + " final Agile maturity report of " + product + (team.equals(product) ? "" : " (team " + team + ")")
                + ": " + report.fileName() + "."
                + (first && assessment.validUntil() != null ? "\n\nThe assessment is completed; the next assessment "
                + "is due on " + AssessmentMessages.day(assessment.validUntil()) + "." : "")
                + (report.note() == null ? "" : "\n\nNote: " + report.note())
                + "\n\nOpen the product in Agile COE and choose \"Reports\" to read it.";
        return new NotificationMessage(REPORT_UPLOADED, List.of(to), List.of(),
                (first ? "Final report: " : "New version of the final report: ") + AssessmentMessages.SURVEY + team,
                text);
    }
}
