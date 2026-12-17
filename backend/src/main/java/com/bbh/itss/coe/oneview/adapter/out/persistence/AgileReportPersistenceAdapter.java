package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.agile.port.out.ReportRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.UploadedReport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;

@Component
@RequiredArgsConstructor
class AgileReportPersistenceAdapter implements ReportRepositoryPort {

    private final AgileReportJpaRepository reports;

    @Override
    public UploadedReport saveReport(UploadedReport report, byte[] content) {
        return reports.saveAndFlush(AgileReportEntity.of(report, content)).toDomain();
    }

    @Override
    public List<UploadedReport> findReports(long assessmentId) {
        return reports.findSummaries(assessmentId);
    }

    @Override
    public Optional<UploadedReport> loadReport(long id) {
        return reports.findSummary(id);
    }

    @Override
    public byte[] loadContent(long id) {
        return reports.findContent(id).orElseThrow(() -> notFound("Report", id));
    }
}
