package com.bbh.itss.coe.oneview.adapter.out.notification;

import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationDeliveryPort;
import com.bbh.itss.coe.oneview.domain.agile.Delivery;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt;
import com.bbh.itss.coe.oneview.domain.agile.NotificationAttachment;
import com.bbh.itss.coe.oneview.domain.agile.NotificationKind;
import com.bbh.itss.coe.oneview.domain.agile.NotificationMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import javax.net.ssl.SSLException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

import static java.time.Duration.ofSeconds;
import static org.apache.commons.lang3.exception.ExceptionUtils.getThrowableList;
import static org.springframework.http.MediaType.APPLICATION_JSON;

@Component
@Slf4j
class NotificationDeliveryAdapter implements NotificationDeliveryPort {

    static final String ACTION = "notification";
    static final Duration CONNECT_TIMEOUT = ofSeconds(5);
    static final Duration READ_TIMEOUT = ofSeconds(10);
    static final String NOT_SENT = "Not sent: ";
    static final String ANSWERED = NOT_SENT + "the delivery address answered HTTP %d.";
    static final String TIMED_OUT = NOT_SENT + "the delivery address did not answer in time.";
    static final String REFUSED = NOT_SENT + "the delivery address refused the connection.";
    static final String UNKNOWN_HOST = NOT_SENT + "the host of the delivery address is not known.";
    static final String INSECURE = NOT_SENT + "the secure connection to the delivery address failed.";
    static final String UNREACHABLE = NOT_SENT + "the delivery address could not be reached (%s).";

    private final AgileDeliveryProperties properties;
    private final RestClient client;

    NotificationDeliveryAdapter(AgileDeliveryProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        this.client = builder.requestFactory(new BufferingClientHttpRequestFactory(requestFactory)).build();
    }

    @Override
    public boolean configured() {
        return properties.configured();
    }

    @Override
    public DeliveryReceipt deliver(NotificationMessage notification, List<NotificationAttachment> attachments) {
        if (!configured()) {
            return DeliveryReceipt.recorded();
        }
        DeliveryReceipt receipt;
        try {
            HttpStatusCode status = client.post()
                    .uri(properties.address())
                    .contentType(APPLICATION_JSON)
                    .accept(APPLICATION_JSON)
                    .body(Payload.of(notification, attachments))
                    .exchangeForRequiredValue((request, response) -> response.getStatusCode());
            receipt = status.is2xxSuccessful() ? DeliveryReceipt.sent()
                    : DeliveryReceipt.failed(ANSWERED.formatted(status.value()));
        } catch (RuntimeException e) {
            receipt = DeliveryReceipt.failed(reason(e));
        }
        if (receipt.delivery() != Delivery.SENT) {
            log.warn("A notification of Agile COE ({}) was not delivered: {}", notification.kind(), receipt.detail());
        }
        return receipt;
    }

    static String reason(Throwable failure) {
        List<Throwable> causes = getThrowableList(failure);
        if (causes.stream().anyMatch(SocketTimeoutException.class::isInstance)) {
            return TIMED_OUT;
        }
        if (causes.stream().anyMatch(ConnectException.class::isInstance)) {
            return REFUSED;
        }
        if (causes.stream().anyMatch(UnknownHostException.class::isInstance)) {
            return UNKNOWN_HOST;
        }
        if (causes.stream().anyMatch(SSLException.class::isInstance)) {
            return INSECURE;
        }
        return UNREACHABLE.formatted(causes.getLast().getClass().getSimpleName());
    }

    record Payload(String action, NotificationKind kind, List<String> to, List<String> cc, String subject,
                   String text, List<Attachment> attachments) {

        static Payload of(NotificationMessage notification, List<NotificationAttachment> attachments) {
            return new Payload(ACTION, notification.kind(), notification.to(), notification.copyTo(),
                    notification.subject(), notification.text(), attachments.stream().map(Attachment::of).toList());
        }
    }

    record Attachment(String name, String contentBytes) {

        static Attachment of(NotificationAttachment attachment) {
            return new Attachment(attachment.name(), Base64.getEncoder().encodeToString(attachment.content()));
        }
    }
}
