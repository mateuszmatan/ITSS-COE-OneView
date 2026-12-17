package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.out.ReportRepositoryPort
import com.bbh.itss.coe.oneview.domain.agile.UploadedReport

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound

class ReportShelf implements ReportRepositoryPort {

    final Map<Long, UploadedReport> reports = [:]
    final Map<Long, byte[]> contents = [:]
    private long nextId = 500

    @Override
    UploadedReport saveReport(UploadedReport report, byte[] content) {
        def saved = new UploadedReport(nextId++, report.assessmentId(), report.fileName(), report.contentType(),
                report.size(), report.note(), report.uploadedBy(), report.uploadedAt())
        reports[saved.id()] = saved
        contents[saved.id()] = content
        saved
    }

    @Override
    List<UploadedReport> findReports(long assessmentId) {
        reports.values().findAll { it.assessmentId() == assessmentId } as List
    }

    @Override
    Optional<UploadedReport> loadReport(long id) {
        Optional.ofNullable(reports[id])
    }

    @Override
    byte[] loadContent(long id) {
        if (!contents.containsKey(id)) {
            throw notFound('Report', id)
        }
        contents[id]
    }
}
