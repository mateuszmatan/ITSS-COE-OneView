package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.DELIVERY_TEST

class DeliveryTestSpec extends Specification {

    def "the test message goes to the one address given, in lower case, and says who sent it"() {
        when:
        def message = DeliveryTest.message(' Anna.Kowalska@BBH.com ', 'admin@bbh.com')

        then:
        message.kind() == DELIVERY_TEST
        message.to() == ['anna.kowalska@bbh.com']
        message.copyTo() == []
        message.subject() == 'Delivery test of Agile COE'
        message.text() == 'Hi,\n\nthis is a test message of Agile COE in ITSS COE OneView, sent by admin@bbh.com. ' +
                'It shows that notifications of Agile COE reach anna.kowalska@bbh.com.\n\nNo action is needed.'
    }

    def "the test needs one e-mail address: #recipient"() {
        when:
        DeliveryTest.message(recipient, 'admin@bbh.com')

        then:
        def invalid = thrown(InvalidRequestException)
        invalid.problems() == [new FieldProblem('recipient', message)]

        where:
        recipient                   || message
        null                        || 'enter the e-mail address that receives the test message'
        '   '                       || 'enter the e-mail address that receives the test message'
        'anna'                      || EmailAddress.MESSAGE
        'anna@bbh.com; jan@bbh.com' || EmailAddress.MESSAGE
    }
}
