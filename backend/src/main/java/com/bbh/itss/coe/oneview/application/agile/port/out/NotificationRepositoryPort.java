package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.AgileNotification;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt;

import java.util.List;

public interface NotificationRepositoryPort {

    AgileNotification saveNotification(AgileNotification notification);

    void markDelivered(long notificationId, DeliveryReceipt receipt);

    List<AgileNotification> findNotifications(long productId, int limit);
}
