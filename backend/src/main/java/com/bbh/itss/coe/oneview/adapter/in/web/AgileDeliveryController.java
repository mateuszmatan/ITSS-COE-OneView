package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDeliveryUseCase;
import com.bbh.itss.coe.oneview.domain.agile.Delivery;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt;
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/agile/settings")
@RequiredArgsConstructor
public class AgileDeliveryController {

    private final AgileDeliveryUseCase delivery;
    private final AgileViewer viewers;
    private final ActionRecorder actions;

    @PostMapping("/delivery-test")
    public DeliveryTestResponse test(@RequestBody(required = false) DeliveryTestRequest request) {
        Viewer viewer = viewers.current();
        String recipient = request == null ? null : request.recipient();
        Delivered<OutgoingNotification> tested = actions.record(
                ActionRecord.of("TEST_AGILE_DELIVERY", "AGILE_SETTINGS", "Agile COE settings", null),
                () -> {
                    OutgoingNotification recorded = delivery.test(viewer, recipient);
                    return Delivered.of(recorded, List.of(recorded), delivery);
                },
                (action, done) -> action.done(outcome(done.value().notification().recipient(), receipt(done))));
        DeliveryReceipt receipt = receipt(tested);
        return new DeliveryTestResponse(receipt.delivery(), receipt.detail());
    }

    private static DeliveryReceipt receipt(Delivered<OutgoingNotification> tested) {
        return tested.outcome().receipts().get(0);
    }

    static String outcome(String recipient, DeliveryReceipt receipt) {
        return switch (receipt.delivery()) {
            case SENT -> "Sent a test message of Agile COE to " + recipient;
            case RECORDED -> "Recorded a test message of Agile COE for " + recipient
                    + "; it was not sent because no delivery address is configured";
            case FAILED -> "A test message of Agile COE to " + recipient + " was not delivered. "
                    + receipt.detail();
        };
    }

    public record DeliveryTestRequest(String recipient) {
    }

    public record DeliveryTestResponse(Delivery delivery, String detail) {
    }
}
