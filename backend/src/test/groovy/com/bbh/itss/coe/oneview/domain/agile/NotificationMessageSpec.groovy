package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.DELIVERY_TEST
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REMINDER

class NotificationMessageSpec extends Specification {

    def "a notification without recipients or copies has empty lists"() {
        when:
        def message = new NotificationMessage(DELIVERY_TEST, null, null, 'Test', 'Does it arrive?')

        then:
        message.to() == []
        message.copyTo() == []
    }

    def "the recipients of a notification do not change with the lists it was made from"() {
        given:
        def to = ['anna.kowalska@bbh.com']
        def copyTo = ['agilecoreteam@bbh.com']
        def message = new NotificationMessage(REMINDER, to, copyTo, 'Reminder', 'Please respond.')

        when:
        to << 'jan@bbh.com'
        copyTo.clear()

        then:
        message.to() == ['anna.kowalska@bbh.com']
        message.copyTo() == ['agilecoreteam@bbh.com']
    }
}
