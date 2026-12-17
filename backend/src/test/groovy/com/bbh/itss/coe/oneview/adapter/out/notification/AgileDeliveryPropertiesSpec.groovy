package com.bbh.itss.coe.oneview.adapter.out.notification

import org.springframework.boot.context.properties.ConfigurationProperties
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.adapter.out.notification.AgileDeliveryProperties.NOT_AN_ADDRESS

class AgileDeliveryPropertiesSpec extends Specification {

    def "the properties are bound from oneview.agile"() {
        expect:
        AgileDeliveryProperties.getAnnotation(ConfigurationProperties).value() == 'oneview.agile'
    }

    def "an empty address means notifications are only recorded"() {
        given:
        def properties = new AgileDeliveryProperties(address)

        expect:
        properties.deliveryUrl() == null
        !properties.configured()

        where:
        address << [null, '', '  \t ']
    }

    def "an http or https address is trimmed and used as it is"() {
        given:
        def properties = new AgileDeliveryProperties("  $address ")

        expect:
        properties.configured()
        properties.deliveryUrl() == address
        properties.address() == URI.create(address)

        where:
        address << ['https://prod-00.westeurope.logic.azure.com:443/workflows/1/triggers/manual/paths/invoke?api-version=2016-06-01&sig=abc',
                    'http://127.0.0.1:8085/flow', 'HTTPS://flows.bbh.com/agile']
    }

    def "anything else stops the start with a message that does not repeat the value"() {
        when:
        new AgileDeliveryProperties(address)

        then:
        def wrong = thrown(IllegalArgumentException)
        wrong.message == NOT_AN_ADDRESS
        !wrong.message.contains('secret')

        where:
        address << ['ftp://flows.bbh.com/secret', 'flows.bbh.com/secret', 'https:///secret', 'https://flows bbh com/secret',
                    'mailto:secret@bbh.com']
    }
}
