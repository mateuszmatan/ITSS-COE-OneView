package com.bbh.itss.coe.oneview.adapter.out.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

import static org.apache.commons.lang3.StringUtils.trimToNull;
import static org.apache.commons.lang3.Strings.CI;

@ConfigurationProperties("oneview.agile")
public record AgileDeliveryProperties(String deliveryUrl) {

    static final String NOT_AN_ADDRESS = "oneview.agile.delivery-url (ONEVIEW_AGILE_DELIVERY_URL) must be an "
            + "http:// or https:// address";

    public AgileDeliveryProperties {
        deliveryUrl = trimToNull(deliveryUrl);
        if (deliveryUrl != null && !valid(deliveryUrl)) {
            throw new IllegalArgumentException(NOT_AN_ADDRESS);
        }
    }

    boolean configured() {
        return deliveryUrl != null;
    }

    URI address() {
        return URI.create(deliveryUrl);
    }

    private static boolean valid(String address) {
        try {
            URI uri = URI.create(address);
            return CI.equalsAny(uri.getScheme(), "http", "https") && uri.getHost() != null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
