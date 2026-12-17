package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.AgileNotification;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt;
import com.bbh.itss.coe.oneview.domain.agile.NotificationMessage;
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;
import com.bbh.itss.coe.oneview.domain.agile.ReportDocument;
import com.bbh.itss.coe.oneview.domain.shared.Timestamps;
import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.util.List;

@RequiredArgsConstructor
final class AssessmentNotifier {

    private final NotificationRepositoryPort notifications;
    private final Clock clock;

    OutgoingNotification record(Long productId, Long assessmentId, NotificationMessage message, String createdBy) {
        return record(productId, assessmentId, message, List.of(), createdBy);
    }

    OutgoingNotification record(Long productId, Long assessmentId, NotificationMessage message,
                                List<ReportDocument> documents, String createdBy) {
        AgileNotification saved = notifications.saveNotification(AgileNotification.of(productId, assessmentId,
                message, documents.stream().map(ReportDocument::kind).toList(), DeliveryReceipt.pending(),
                Timestamps.now(clock), createdBy));
        return new OutgoingNotification(saved, message, documents.stream().map(ReportDocument::attachment).toList());
    }
}
