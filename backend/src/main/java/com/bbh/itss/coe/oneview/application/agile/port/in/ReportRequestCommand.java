package com.bbh.itss.coe.oneview.application.agile.port.in;

public record ReportRequestCommand(String recipient, String copyTo, String subject, String note, Long version) {
}
