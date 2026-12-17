package com.bbh.itss.coe.oneview.domain.agile;

import java.time.Instant;
import java.util.Comparator;

import static java.util.Comparator.comparing;
import static java.util.Comparator.nullsFirst;
import static java.util.Comparator.reverseOrder;

public record UploadedReport(Long id, long assessmentId, String fileName, String contentType, long size,
                             String note, String uploadedBy, Instant uploadedAt) {

    public static final Comparator<UploadedReport> NEWEST_FIRST = comparing(UploadedReport::uploadedAt, reverseOrder())
            .thenComparing(UploadedReport::id, nullsFirst(Comparator.<Long>naturalOrder().reversed()));
}
