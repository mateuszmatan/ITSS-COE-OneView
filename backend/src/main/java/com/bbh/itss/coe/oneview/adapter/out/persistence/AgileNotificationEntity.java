package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.AgileNotification;
import com.bbh.itss.coe.oneview.domain.agile.Delivery;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt;
import com.bbh.itss.coe.oneview.domain.agile.DocumentKind;
import com.bbh.itss.coe.oneview.domain.agile.NotificationKind;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static jakarta.persistence.EnumType.STRING;
import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_NOTIFICATION")
@NoArgsConstructor(access = PROTECTED)
public class AgileNotificationEntity {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    private Long productId;
    private Long assessmentId;
    @Enumerated(STRING)
    private NotificationKind kind;
    private String recipient;
    private String copyTo;
    private String subject;
    @Lob
    private String body;
    @Convert(converter = DelimitedListConverter.Commas.class)
    private List<String> attachments = new ArrayList<>();
    @Enumerated(STRING)
    private Delivery delivery;
    private String deliveryDetail;
    private Instant createdAt;
    private String createdBy;

    static AgileNotificationEntity of(AgileNotification notification) {
        AgileNotificationEntity entity = new AgileNotificationEntity();
        entity.productId = notification.productId();
        entity.assessmentId = notification.assessmentId();
        entity.kind = notification.kind();
        entity.recipient = notification.recipient();
        entity.copyTo = notification.copyTo();
        entity.subject = notification.subject();
        entity.body = notification.body();
        entity.attachments = new ArrayList<>(notification.attachments().stream().map(DocumentKind::name).toList());
        entity.delivery = notification.delivery();
        entity.deliveryDetail = notification.deliveryDetail();
        entity.createdAt = notification.createdAt();
        entity.createdBy = notification.createdBy();
        return entity;
    }

    void delivered(DeliveryReceipt receipt) {
        delivery = receipt.delivery();
        deliveryDetail = AgileNotification.detail(receipt);
    }

    AgileNotification toDomain() {
        return new AgileNotification(id, productId, assessmentId, kind, recipient, copyTo, subject, body,
                attachments.stream().map(DocumentKind::valueOf).toList(), delivery, deliveryDetail, createdAt,
                createdBy);
    }
}
