package com.bbh.itss.coe.oneview.adapter.out.notification

import com.bbh.itss.coe.oneview.application.agile.AgileDeliveryService
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationDeliveryPort
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.domain.agile.NotificationAttachment
import com.bbh.itss.coe.oneview.domain.agile.NotificationMessage
import com.bbh.itss.coe.oneview.support.FakeHttpServer
import groovy.json.JsonSlurper
import org.springframework.stereotype.Component
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import spock.lang.AutoCleanup
import spock.lang.Specification

import javax.net.ssl.SSLHandshakeException
import java.net.http.HttpTimeoutException
import java.time.Duration

import static com.bbh.itss.coe.oneview.adapter.out.notification.NotificationDeliveryAdapter.ANSWERED
import static com.bbh.itss.coe.oneview.adapter.out.notification.NotificationDeliveryAdapter.INSECURE
import static com.bbh.itss.coe.oneview.adapter.out.notification.NotificationDeliveryAdapter.REFUSED
import static com.bbh.itss.coe.oneview.adapter.out.notification.NotificationDeliveryAdapter.TIMED_OUT
import static com.bbh.itss.coe.oneview.adapter.out.notification.NotificationDeliveryAdapter.UNKNOWN_HOST
import static com.bbh.itss.coe.oneview.adapter.out.notification.NotificationDeliveryAdapter.UNREACHABLE
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.FAILED
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.RECORDED
import static com.bbh.itss.coe.oneview.domain.agile.Delivery.SENT
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.INVITATION
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REPORT_UPLOADED

class NotificationDeliveryAdapterSpec extends Specification {

    static final String FLOW = '/workflows/agile/triggers/manual/paths/invoke\\?api-version=1&sig=secret-signature'
    static final NotificationMessage INVITE = new NotificationMessage(INVITATION, ['anna.kowalska@bbh.com'], [],
            'Invitation', 'Hi')
    static final NotificationMessage UPLOADED = new NotificationMessage(REPORT_UPLOADED, ['jan@bbh.com'],
            ['agilecoreteam@bbh.com'], 'Report', 'Attached')

    @AutoCleanup
    FakeHttpServer flow = FakeHttpServer.start()

    NotificationDeliveryPort adapter(String address) {
        new NotificationDeliveryAdapter(new AgileDeliveryProperties(address), RestClient.builder())
    }

    String address() {
        flow.url + FLOW.replace('\\?', '?')
    }

    def "one delivery and the time budget of an action together stay below the 30 seconds of the route"() {
        expect:
        NotificationDeliveryAdapter.CONNECT_TIMEOUT == Duration.ofSeconds(5)
        NotificationDeliveryAdapter.READ_TIMEOUT == Duration.ofSeconds(10)
        AgileDeliveryService.BUDGET + NotificationDeliveryAdapter.CONNECT_TIMEOUT +
                NotificationDeliveryAdapter.READ_TIMEOUT < Duration.ofSeconds(30)
    }

    def "the adapter is the bean behind the port"() {
        expect:
        NotificationDeliveryAdapter.isAnnotationPresent(Component)
    }

    def "without a delivery address a notification is recorded, never claimed as sent"() {
        given:
        def adapter = adapter(address)

        expect:
        !adapter.configured()
        adapter.deliver(notification, attachments) == new DeliveryReceipt(RECORDED,
                'Recorded, not sent: no delivery address is configured for Agile COE.')
        flow.requests.empty

        where:
        address | notification | attachments
        null    | INVITE       | []
        ''      | UPLOADED     | [new NotificationAttachment('report.docx', [1, 2, 3] as byte[])]
        '   '   | INVITE       | []
    }

    def "a notification is posted as JSON with its recipients, text and attachments and is sent on a 2xx answer"() {
        given:
        flow.on('POST', FLOW, [status: status])
        def adapter = adapter(address())

        when:
        def receipt = adapter.deliver(UPLOADED, [new NotificationAttachment('Agile maturity.docx', [1, 2, 3] as byte[]),
                                                 new NotificationAttachment('Data.xlsx', 'cells'.bytes)])

        then:
        adapter.configured()
        receipt == new DeliveryReceipt(SENT, null)
        flow.requests.size() == 1
        with(flow.requests.first()) {
            method == 'POST'
            headers['content-type'].startsWith('application/json')
            headers['content-length'] == body.getBytes('UTF-8').length as String
            !headers.containsKey('transfer-encoding')
            new JsonSlurper().parseText(body) == [action     : 'notification', kind: 'REPORT_UPLOADED',
                                                  to         : ['jan@bbh.com'], cc: ['agilecoreteam@bbh.com'],
                                                  subject    : 'Report', text: 'Attached',
                                                  attachments: [[name: 'Agile maturity.docx', contentBytes: 'AQID'],
                                                                [name: 'Data.xlsx', contentBytes: 'Y2VsbHM=']]]
        }

        where:
        status << [200, 202, 204]
    }

    def "an answer outside 2xx fails the delivery with the status and never with the address"() {
        given:
        flow.on('POST', FLOW, [status: status, body: '{"error":"no"}', headers: [Location: 'https://elsewhere.bbh.com']])

        when:
        def receipt = adapter(address()).deliver(INVITE, [])

        then:
        receipt == new DeliveryReceipt(FAILED, ANSWERED.formatted(status))
        !receipt.detail().contains('secret-signature')
        !receipt.detail().contains('127.0.0.1')
        flow.requests.size() == 1

        where:
        status << [302, 400, 401, 404, 500, 503]
    }

    def "an address that refuses the connection fails the delivery instead of throwing"() {
        given:
        def gone = address()
        flow.close()

        when:
        def receipt = adapter(gone).deliver(INVITE, [])

        then:
        receipt == new DeliveryReceipt(FAILED, REFUSED)
    }

    def "each failure of the connection gets a short reason"() {
        expect:
        NotificationDeliveryAdapter.reason(new ResourceAccessException('I/O error', cause)) == reason

        where:
        cause                                               | reason
        new SocketTimeoutException('Read timed out')        | TIMED_OUT
        new ConnectException('Connection refused')          | REFUSED
        new UnknownHostException('prod-00.westeurope')      | UNKNOWN_HOST
        new SSLHandshakeException('PKIX path building')     | INSECURE
        new IOException('broken pipe', new EOFException())  | UNREACHABLE.formatted('EOFException')
        new HttpTimeoutException('timed out')               | UNREACHABLE.formatted('HttpTimeoutException')
    }

    def "a failure without a cause is named by its own class"() {
        expect:
        NotificationDeliveryAdapter.reason(new IllegalStateException('https://flow?sig=secret')) ==
                UNREACHABLE.formatted('IllegalStateException')
    }
}
