package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.UploadedReport;

import java.util.List;
import java.util.Optional;

public interface ReportRepositoryPort {

    UploadedReport saveReport(UploadedReport report, byte[] content);

    List<UploadedReport> findReports(long assessmentId);

    Optional<UploadedReport> loadReport(long id);

    byte[] loadContent(long id);
}
