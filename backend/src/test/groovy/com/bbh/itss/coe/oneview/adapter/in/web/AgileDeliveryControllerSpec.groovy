package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.in.web.AgileDeliveryController.DeliveryTestRequest
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionLogUseCase
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDeliveryUseCase
import com.bbh.itss.coe.oneview.domain.agile.AgileNotification
import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.domain.agile.NotificationKind
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import groovy.json.JsonSlurper
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.Instant

class AgileDeliveryControllerSpec extends Specification {

    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final ActionRecord TEST = ActionRecord.of('TEST_AGILE_DELIVERY', 'AGILE_SETTINGS', 'Agile COE settings', null)
    static final String NO_CONFIGURE = 'You need the permission Configure Agile COE.'

    AgileDeliveryUseCase delivery = Mock()
    ActionLogUseCase actionLog = Mock()
    UserProfile user = UserProfile.defaultAdmin()
    CurrentUserProvider users = Stub() {
        getCurrentUser() >> user
    }
    def controller = new AgileDeliveryController(delivery, new AgileViewer(users, new MockHttpServletRequest()),
            new ActionRecorder(actionLog, users))

    def "the route is that of the contract"() {
        expect:
        AgileDeliveryController.getAnnotation(RequestMapping).value() == ['/api/agile/settings'] as String[]
        AgileDeliveryController.methods.find { it.name == 'test' }.getAnnotation(PostMapping).value() ==
                ['/delivery-test'] as String[]
    }

    def "a test message answers how it was delivered and is recorded with its outcome"() {
        when:
        def answer = json(controller.test(new DeliveryTestRequest('Anna.Kowalska@bbh.com')))

        then:
        1 * delivery.test(ADMINISTRATOR, 'Anna.Kowalska@bbh.com') >> TESTED

        then:
        1 * delivery.deliver([TESTED]) >> new DeliveryOutcome([receipt])

        then:
        1 * actionLog.record(TEST.withUser(user).done(details))
        answer == [delivery: receipt.delivery().name(), detail: receipt.detail()]

        where:
        receipt                                                            || details
        DeliveryReceipt.sent()                                             || 'Sent a test message of Agile COE to anna.kowalska@bbh.com'
        DeliveryReceipt.recorded()                                         || 'Recorded a test message of Agile COE for anna.kowalska@bbh.com; it was not sent because no delivery address is configured'
        DeliveryReceipt.failed('Not sent: the delivery address answered HTTP 500.') || 'A test message of Agile COE to anna.kowalska@bbh.com was not delivered. Not sent: the delivery address answered HTTP 500.'
    }

    def "a refused test is recorded as failed and nothing is answered"() {
        when:
        controller.test(body)

        then:
        1 * delivery.test(ADMINISTRATOR, recipient) >> { throw failure }
        1 * actionLog.record(TEST.withUser(user).failed(failure.message))
        thrown(failure.class)
        0 * delivery.deliver(*_)

        where:
        body                              | recipient   | failure
        new DeliveryTestRequest('a@b.co') | 'a@b.co'    | new AccessDeniedException(NO_CONFIGURE)
        null                              | null        | new InvalidRequestException([])
        new DeliveryTestRequest(null)     | null        | new InvalidRequestException([])
    }

    static final OutgoingNotification TESTED = new OutgoingNotification(new AgileNotification(5L, null, null,
            NotificationKind.DELIVERY_TEST, 'anna.kowalska@bbh.com', null, 'Delivery test of Agile COE', 'Hi', [],
            DeliveryReceipt.pending().delivery(), DeliveryReceipt.PENDING, Instant.parse('2026-12-16T10:00:00Z'),
            'mateusz.matan@bbh.com'), null, [])

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
