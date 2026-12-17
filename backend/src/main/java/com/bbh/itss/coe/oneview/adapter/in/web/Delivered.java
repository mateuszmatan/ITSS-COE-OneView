package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDeliveryUseCase;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome;
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;

import java.util.List;

record Delivered<T>(T value, DeliveryOutcome outcome) {

    static <T> Delivered<T> of(T value, List<OutgoingNotification> outgoing, AgileDeliveryUseCase deliveries) {
        return new Delivered<>(value, deliveries.deliver(outgoing));
    }
}
