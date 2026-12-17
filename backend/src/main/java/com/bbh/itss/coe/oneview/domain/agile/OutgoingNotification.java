package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;

public record OutgoingNotification(AgileNotification notification, NotificationMessage message,
                                   List<NotificationAttachment> attachments) {

    public OutgoingNotification {
        attachments = List.copyOf(emptyIfNull(attachments));
    }
}
