package com.bbh.itss.coe.oneview.domain.agile;

import static com.bbh.itss.coe.oneview.domain.agile.Delivery.FAILED;
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.RECORDED;
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.SENT;

public record DeliveryReceipt(Delivery delivery, String detail) {

    public static final String NOT_CONFIGURED =
            "Recorded, not sent: no delivery address is configured for Agile COE.";

    public static final String PENDING =
            "Recorded, not sent yet: it is delivered once the action that records it is saved.";

    public static final int BUDGET_SECONDS = 10;

    public static final String DEFERRED = "Recorded, not sent: the notifications of this action took longer than "
            + BUDGET_SECONDS + " seconds to deliver, so this one was not tried. Send it again once the flow answers"
            + " quickly.";

    public static DeliveryReceipt deferred() {
        return new DeliveryReceipt(RECORDED, DEFERRED);
    }

    public boolean notTried() {
        return delivery == RECORDED && DEFERRED.equals(detail);
    }

    public static DeliveryReceipt pending() {
        return new DeliveryReceipt(RECORDED, PENDING);
    }

    public static DeliveryReceipt recorded() {
        return new DeliveryReceipt(RECORDED, NOT_CONFIGURED);
    }

    public static DeliveryReceipt sent() {
        return new DeliveryReceipt(SENT, null);
    }

    public static DeliveryReceipt failed(String reason) {
        return new DeliveryReceipt(FAILED, reason);
    }
}
