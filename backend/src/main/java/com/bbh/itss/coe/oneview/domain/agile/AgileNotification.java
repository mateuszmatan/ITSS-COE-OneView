package com.bbh.itss.coe.oneview.domain.agile;

import java.time.Instant;
import java.util.List;

import static com.bbh.itss.coe.oneview.domain.shared.Text.abbreviateBytes;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record AgileNotification(Long id, Long productId, Long assessmentId, NotificationKind kind, String recipient,
                                String copyTo, String subject, String body, List<DocumentKind> attachments,
                                Delivery delivery, String deliveryDetail, Instant createdAt, String createdBy) {

    public static final String SEPARATOR = "; ";
    public static final int MAX_RECIPIENTS = 2000;
    public static final int MAX_SUBJECT = 500;
    public static final int MAX_DETAIL = 1000;

    public AgileNotification {
        attachments = List.copyOf(emptyIfNull(attachments));
    }

    public static AgileNotification of(Long productId, Long assessmentId, NotificationMessage message,
                                       List<DocumentKind> attachments, DeliveryReceipt receipt, Instant now,
                                       String createdBy) {
        return new AgileNotification(null, productId, assessmentId, message.kind(),
                abbreviateBytes(String.join(SEPARATOR, message.to()), MAX_RECIPIENTS),
                trimToNull(abbreviateBytes(String.join(SEPARATOR, message.copyTo()), MAX_RECIPIENTS)),
                abbreviateBytes(message.subject(), MAX_SUBJECT), message.storedText(), attachments, receipt.delivery(),
                detail(receipt), now, EmailAddress.normalised(createdBy));
    }

    public static String detail(DeliveryReceipt receipt) {
        return abbreviateBytes(receipt.detail(), MAX_DETAIL);
    }
}
