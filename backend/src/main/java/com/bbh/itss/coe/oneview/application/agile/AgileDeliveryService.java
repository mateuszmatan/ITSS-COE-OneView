package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.WithoutTransaction;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDeliveryUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationDeliveryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryTest;
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@UseCase
public class AgileDeliveryService implements AgileDeliveryUseCase {

    public static final Duration BUDGET = Duration.ofSeconds(DeliveryReceipt.BUDGET_SECONDS);

    private final NotificationRepositoryPort notifications;
    private final NotificationDeliveryPort delivery;
    private final AgileDirectory directory;
    private final AssessmentNotifier notifier;
    private final Clock clock;

    public AgileDeliveryService(NotificationRepositoryPort notifications, NotificationDeliveryPort delivery,
                                AgileRepositoryPort repository, AgileAccessRepositoryPort roles,
                                AssessmentLookupPort lookup, ProductRepositoryPort products,
                                DepartmentRepositoryPort departments, Clock clock) {
        this.notifications = notifications;
        this.delivery = delivery;
        this.directory = new AgileDirectory(repository, roles, lookup, products, departments);
        this.notifier = new AssessmentNotifier(notifications, clock);
        this.clock = clock;
    }

    @Override
    public OutgoingNotification test(Viewer viewer, String recipient) {
        directory.access(viewer).requireConfigure();
        return notifier.record(null, null, DeliveryTest.message(recipient, viewer.email()), viewer.email());
    }

    @Override
    @WithoutTransaction
    public DeliveryOutcome deliver(List<OutgoingNotification> outgoing) {
        Instant deadline = clock.instant().plus(BUDGET);
        return new DeliveryOutcome(outgoing.stream().map(each -> deliver(each, deadline)).toList());
    }

    private DeliveryReceipt deliver(OutgoingNotification outgoing, Instant deadline) {
        DeliveryReceipt receipt = clock.instant().isBefore(deadline)
                ? delivery.deliver(outgoing.message(), outgoing.attachments()) : DeliveryReceipt.deferred();
        notifications.markDelivered(outgoing.notification().id(), receipt);
        return receipt;
    }
}
