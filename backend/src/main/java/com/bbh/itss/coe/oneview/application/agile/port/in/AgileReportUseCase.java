package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.DocumentKind;
import com.bbh.itss.coe.oneview.domain.agile.ReportContent;
import com.bbh.itss.coe.oneview.domain.agile.ReportDocument;
import com.bbh.itss.coe.oneview.domain.agile.ReportUpload;
import com.bbh.itss.coe.oneview.domain.agile.UploadedReport;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.util.List;

public interface AgileReportUseCase {

    ReportRequestPreview preview(Viewer viewer, long assessmentId);

    ReportRequested requestReport(Viewer viewer, long assessmentId, ReportRequestCommand command);

    ReportDocument document(Viewer viewer, long assessmentId, DocumentKind kind);

    AssessmentView review(Viewer viewer, long assessmentId, Long version);

    ReportUploaded upload(Viewer viewer, long assessmentId, ReportUpload upload);

    List<UploadedReport> reports(Viewer viewer, long assessmentId);

    ReportContent content(Viewer viewer, long reportId);
}
