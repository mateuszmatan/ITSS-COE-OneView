package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;

public record NotificationMessage(NotificationKind kind, List<String> to, List<String> copyTo, String subject,
                                  String text, String storedText) {

    public NotificationMessage {
        to = List.copyOf(emptyIfNull(to));
        copyTo = List.copyOf(emptyIfNull(copyTo));
        storedText = storedText == null ? text : storedText;
    }

    public NotificationMessage(NotificationKind kind, List<String> to, List<String> copyTo, String subject,
                               String text) {
        this(kind, to, copyTo, subject, text, text);
    }
}
