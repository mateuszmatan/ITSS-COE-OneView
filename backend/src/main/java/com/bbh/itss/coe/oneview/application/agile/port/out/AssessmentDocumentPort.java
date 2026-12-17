package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.AssessmentReport;
import com.bbh.itss.coe.oneview.domain.agile.DocumentKind;

public interface AssessmentDocumentPort {

    byte[] render(DocumentKind kind, AssessmentReport report);
}
