package com.bbh.itss.coe.oneview.domain.agile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Optional;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.util.Locale.ROOT;

@Getter
@RequiredArgsConstructor
public enum ReportFileType {

    PDF("pdf", "application/pdf", "%PDF-"),
    PPTX("pptx", ReportDocument.PPTX, ReportFileType.ZIP),
    DOCX("docx", ReportDocument.DOCX, ReportFileType.ZIP),
    XLSX("xlsx", ReportDocument.XLSX, ReportFileType.ZIP);

    private static final String ZIP = "PK\3\4";

    private final String extension;
    private final String contentType;
    private final String signature;

    public static Optional<ReportFileType> of(String fileName) {
        if (fileName == null) {
            return Optional.empty();
        }
        String name = fileName.toLowerCase(ROOT);
        return Arrays.stream(values()).filter(type -> name.endsWith("." + type.extension)).findFirst();
    }

    public boolean holds(byte[] content) {
        byte[] start = signature.getBytes(US_ASCII);
        if (content == null || content.length < start.length) {
            return false;
        }
        return Arrays.equals(content, 0, start.length, start, 0, start.length);
    }
}
