package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt;
import com.bbh.itss.coe.oneview.domain.agile.NotificationAttachment;
import com.bbh.itss.coe.oneview.domain.agile.NotificationMessage;

import java.util.List;

public interface NotificationDeliveryPort {

    boolean configured();

    DeliveryReceipt deliver(NotificationMessage notification, List<NotificationAttachment> attachments);
}
