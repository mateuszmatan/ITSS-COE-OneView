package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationDeliveryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.domain.agile.NotificationMessage
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import spock.lang.Specification

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.ADMIN
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.RECORDED
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.SENT
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.DELIVERY_TEST

class AgileDeliveryServiceSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer DEPUTY = new Viewer('deputy@bbh.com', 'deputy@bbh.com', false)
    static final Viewer COACH = new Viewer('coach@bbh.com', 'coach@bbh.com', false)

    def store = new AssessmentStore()
    NotificationDeliveryPort delivery = Mock()
    AgileAccessRepositoryPort roles = Stub() {
        findAssignmentsOf(DEPUTY.email()) >> [new RoleAssignment(1L, DEPUTY.email(), ADMIN, null, null, null, 0L)]
        findAssignmentsOf(COACH.email()) >> [new RoleAssignment(2L, COACH.email(), AGILE_COACH, null, null, null, 0L)]
        loadMatrix() >> PermissionMatrix.DEFAULT
    }
    AssessmentLookupPort lookup = Stub() {
        participatedProducts(_) >> []
    }
    def service = new AgileDeliveryService(store, delivery, Stub(AgileRepositoryPort), roles, lookup,
            Stub(ProductRepositoryPort), Stub(DepartmentRepositoryPort), Clock.fixed(NOW, ZoneOffset.UTC))

    def "a delivery test is recorded first and reaches the delivery port only when it is delivered"() {
        when:
        def tested = service.test(viewer, ' Anna.Kowalska@bbh.com ')

        then:
        0 * delivery.deliver(*_)
        def recorded = tested.notification()
        recorded.id() != null
        recorded.productId() == null
        recorded.assessmentId() == null
        recorded.kind() == DELIVERY_TEST
        recorded.recipient() == 'anna.kowalska@bbh.com'
        recorded.subject() == 'Delivery test of Agile COE'
        recorded.body().contains("sent by ${viewer.email()}.")
        recorded.delivery() == RECORDED
        recorded.deliveryDetail() == DeliveryReceipt.PENDING
        recorded.createdAt() == NOW
        recorded.createdBy() == viewer.email()
        store.notifications == [recorded]

        when:
        def outcome = service.deliver([tested])

        then:
        1 * delivery.deliver({ NotificationMessage message ->
            message.kind() == DELIVERY_TEST && message.to() == ['anna.kowalska@bbh.com'] && message.copyTo() == []
        }, []) >> receipt
        outcome.receipts() == [receipt]
        store.notifications*.id() == [recorded.id()]
        store.notifications[0].delivery() == receipt.delivery()
        store.notifications[0].deliveryDetail() == receipt.detail()

        where:
        viewer        | receipt
        ADMINISTRATOR | DeliveryReceipt.recorded()
        DEPUTY        | DeliveryReceipt.sent()
        ADMINISTRATOR | DeliveryReceipt.failed('Not sent: the delivery address answered HTTP 500.')
    }

    def "the outcome tells what happened to each delivered message"() {
        given:
        delivery.deliver(*_) >>> receipts
        def outgoing = (1..receipts.size()).collect { service.test(ADMINISTRATOR, 'anna@bbh.com') }

        when:
        def outcome = service.deliver(outgoing)

        then:
        outcome.total() == receipts.size()
        outcome.sent() == sent
        outcome.recorded() == recorded
        outcome.failed() == failed
        outcome.allSent() == allSent
        outcome.summary() == summary
        store.notifications*.delivery() == receipts*.delivery()

        where:
        receipts                                                                     || sent | recorded | failed | allSent | summary
        [DeliveryReceipt.sent()]                                                     || 1    | 0        | 0      | true    | 'sent'
        [DeliveryReceipt.recorded()]                                                 || 0    | 1        | 0      | false   | 'recorded, not sent because no delivery address is configured'
        [DeliveryReceipt.failed('Not sent: timeout')]                                || 0    | 0        | 1      | false   | 'not delivered: Not sent: timeout'
        [DeliveryReceipt.sent(), DeliveryReceipt.sent()]                             || 2    | 0        | 0      | true    | '2 sent'
        [DeliveryReceipt.sent(), DeliveryReceipt.recorded(),
         DeliveryReceipt.failed('Not sent: timeout')]                                || 1    | 1        | 1      | false   | '1 sent; 1 recorded, not sent because no delivery address is configured; 1 not delivered: Not sent: timeout'
    }

    def "a delivery that has run for its time budget leaves the rest recorded and answers"() {
        given:
        def clock = new MovingClock(NOW)
        def timed = new AgileDeliveryService(store, delivery, Stub(AgileRepositoryPort), roles, lookup,
                Stub(ProductRepositoryPort), Stub(DepartmentRepositoryPort), clock)
        def outgoing = (1..4).collect { timed.test(ADMINISTRATOR, "person${it}@bbh.com") }

        when:
        def outcome = timed.deliver(outgoing)

        then:
        2 * delivery.deliver(*_) >> {
            clock.now = clock.now.plusSeconds(6)
            DeliveryReceipt.sent()
        }
        outcome.receipts() == [DeliveryReceipt.sent(), DeliveryReceipt.sent(), DeliveryReceipt.deferred(),
                               DeliveryReceipt.deferred()]
        outcome.sent() == 2
        outcome.recorded() == 2
        outcome.summary() == '2 sent; 2 recorded, not sent because the delivery took longer than 10 seconds'
        store.notifications*.delivery() == [SENT, SENT, RECORDED, RECORDED]
        store.notifications*.deliveryDetail() == [null, null, DeliveryReceipt.DEFERRED, DeliveryReceipt.DEFERRED]
        AgileDeliveryService.BUDGET == Duration.ofSeconds(10)
    }

    def "a single notification left out by the time budget says so"() {
        expect:
        new DeliveryOutcome([DeliveryReceipt.deferred()]).summary() ==
                'recorded, not sent because the delivery took longer than 10 seconds'
        new DeliveryOutcome([DeliveryReceipt.recorded(), DeliveryReceipt.deferred()]).summary() ==
                '1 recorded, not sent because no delivery address is configured; ' +
                '1 recorded, not sent because the delivery took longer than 10 seconds'
        DeliveryReceipt.DEFERRED == 'Recorded, not sent: the notifications of this action took longer than ' +
                '10 seconds to deliver, so this one was not tried. Send it again once the flow answers quickly.'
    }

    static class MovingClock extends Clock {

        Instant now

        MovingClock(Instant now) {
            this.now = now
        }

        @Override
        ZoneId getZone() {
            ZoneOffset.UTC
        }

        @Override
        Clock withZone(ZoneId zone) {
            this
        }

        @Override
        Instant instant() {
            now
        }
    }

    def "nothing to deliver is no delivery"() {
        expect:
        service.deliver([]) == DeliveryOutcome.NONE
        !DeliveryOutcome.NONE.allSent()
        DeliveryOutcome.NONE.detail() == null
    }

    def "only people who configure Agile COE test the delivery"() {
        when:
        service.test(COACH, 'anna@bbh.com')

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You need the permission Configure Agile COE.'
        0 * delivery.deliver(*_)
        store.notifications == []
    }

    def "a test without a valid recipient is refused before anything is delivered"() {
        when:
        service.test(ADMINISTRATOR, 'not an address')

        then:
        def invalid = thrown(InvalidRequestException)
        invalid.problems()*.field() == ['recipient']
        0 * delivery.deliver(*_)
        store.notifications == []
    }
}
