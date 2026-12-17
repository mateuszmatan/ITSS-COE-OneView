package com.bbh.itss.coe.oneview.adapter.out.document;

import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentDocumentPort;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentReport;
import com.bbh.itss.coe.oneview.domain.agile.DocumentKind;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;

@Component
class OfficeDocumentAdapter implements AssessmentDocumentPort {

    @Override
    public byte[] render(DocumentKind kind, AssessmentReport report) {
        try {
            return switch (kind) {
                case XLSX -> new ProcessedDataWorkbook(report).write();
                case DOCX -> new SummaryBrief(report).write();
                case PPTX -> new DraftReportDeck(report).write();
            };
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
