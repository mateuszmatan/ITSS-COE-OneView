package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome;
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.util.List;

public interface AgileDeliveryUseCase {

    OutgoingNotification test(Viewer viewer, String recipient);

    DeliveryOutcome deliver(List<OutgoingNotification> outgoing);
}
