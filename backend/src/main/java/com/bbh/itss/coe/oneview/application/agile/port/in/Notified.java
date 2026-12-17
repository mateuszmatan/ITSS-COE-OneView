package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;

import java.util.List;

public record Notified<T>(T value, List<OutgoingNotification> outgoing) {

    public Notified {
        outgoing = List.copyOf(outgoing);
    }
}
