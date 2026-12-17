package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome;

public record DeliveryResponse(int sent, int recorded, int failed, String detail) {

    static DeliveryResponse of(DeliveryOutcome outcome) {
        return new DeliveryResponse(outcome.sent(), outcome.recorded(), outcome.failed(), outcome.detail());
    }

    static String told(DeliveryOutcome outcome) {
        return switch (outcome.total()) {
            case 0 -> "";
            case 1 -> "; 1 notification " + outcome.summary();
            default -> "; " + outcome.total() + " notifications: " + outcome.summary();
        };
    }
}
