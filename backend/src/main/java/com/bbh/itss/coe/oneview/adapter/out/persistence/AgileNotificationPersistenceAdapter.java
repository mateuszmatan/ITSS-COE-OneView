package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.AgileNotification;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
class AgileNotificationPersistenceAdapter implements NotificationRepositoryPort {

    private final AgileNotificationJpaRepository notifications;

    @Override
    public AgileNotification saveNotification(AgileNotification notification) {
        return notifications.saveAndFlush(AgileNotificationEntity.of(notification)).toDomain();
    }

    @Override
    public void markDelivered(long notificationId, DeliveryReceipt receipt) {
        notifications.findById(notificationId).ifPresent(entity -> {
            entity.delivered(receipt);
            notifications.saveAndFlush(entity);
        });
    }

    @Override
    public List<AgileNotification> findNotifications(long productId, int limit) {
        return notifications.findByProductIdOrderByCreatedAtDescIdDesc(productId, PageRequest.of(0, Math.max(1, limit)))
                .stream().map(AgileNotificationEntity::toDomain).toList();
    }
}
