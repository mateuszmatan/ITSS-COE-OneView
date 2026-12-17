package com.bbh.itss.coe.oneview.domain.agile;

import java.util.Arrays;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;

public record ReportDocument(DocumentKind kind, String fileName, byte[] content) {

    public static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    public static final String DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    public static final String PPTX = "application/vnd.openxmlformats-officedocument.presentationml.presentation";

    public static String contentType(DocumentKind kind) {
        return switch (kind) {
            case XLSX -> XLSX;
            case DOCX -> DOCX;
            case PPTX -> PPTX;
        };
    }

    public static DocumentKind kind(String extension) {
        return Arrays.stream(DocumentKind.values()).filter(kind -> kind.name().equalsIgnoreCase(extension))
                .findFirst().orElseThrow(() -> notFound("Document", extension));
    }

    public String contentType() {
        return contentType(kind);
    }

    public NotificationAttachment attachment() {
        return new NotificationAttachment(fileName, content);
    }
}
