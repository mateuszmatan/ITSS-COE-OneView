package com.bbh.itss.coe.oneview.domain.agile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.agile.Delivery.FAILED;
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.RECORDED;
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.SENT;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;

public record DeliveryOutcome(List<DeliveryReceipt> receipts) {

    public static final DeliveryOutcome NONE = new DeliveryOutcome(List.of());
    public static final String NOT_SENT = "recorded, not sent because no delivery address is configured";
    public static final String NOT_DELIVERED = "not delivered: ";
    public static final String NOT_TRIED = "recorded, not sent because the delivery took longer than "
            + DeliveryReceipt.BUDGET_SECONDS + " seconds";

    public DeliveryOutcome {
        receipts = List.copyOf(emptyIfNull(receipts));
    }

    public int total() {
        return receipts.size();
    }

    public int sent() {
        return count(SENT);
    }

    public int recorded() {
        return count(RECORDED);
    }

    public int deferred() {
        return (int) receipts.stream().filter(DeliveryReceipt::notTried).count();
    }

    public int failed() {
        return count(FAILED);
    }

    public boolean allSent() {
        return total() > 0 && sent() == total();
    }

    public String detail() {
        return receipts.stream().filter(receipt -> receipt.delivery() == FAILED).map(DeliveryReceipt::detail)
                .filter(Objects::nonNull).findFirst().orElse(null);
    }

    public String summary() {
        if (total() == 1) {
            return switch (receipts.get(0).delivery()) {
                case SENT -> "sent";
                case RECORDED -> receipts.get(0).notTried() ? NOT_TRIED : NOT_SENT;
                case FAILED -> NOT_DELIVERED + receipts.get(0).detail();
            };
        }
        List<String> parts = new ArrayList<>();
        if (sent() > 0) {
            parts.add(sent() + " sent");
        }
        if (recorded() > deferred()) {
            parts.add(recorded() - deferred() + " " + NOT_SENT);
        }
        if (deferred() > 0) {
            parts.add(deferred() + " " + NOT_TRIED);
        }
        if (failed() > 0) {
            parts.add(failed() + " " + NOT_DELIVERED + detail());
        }
        return String.join("; ", parts);
    }

    private int count(Delivery delivery) {
        return (int) receipts.stream().filter(receipt -> receipt.delivery() == delivery).count();
    }
}
