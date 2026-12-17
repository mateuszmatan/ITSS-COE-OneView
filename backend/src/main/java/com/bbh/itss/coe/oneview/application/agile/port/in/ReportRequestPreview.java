package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.DocumentKind;
import com.bbh.itss.coe.oneview.domain.agile.Participation;

import java.util.Map;

public record ReportRequestPreview(String recipient, String copyTo, String subject, Participation participation,
                                   Map<DocumentKind, String> documents) {
}
