package com.bbh.itss.coe.oneview.domain.automation

import spock.lang.Specification

class GenericLoginSpec extends Specification {

    def "a login never prints its secret"() {
        expect:
        new GenericLogin('svc-oneview', 'secret-from-ois').toString() == 'GenericLogin[user=svc-oneview]'
    }

    def "a login needs its user and its secret"() {
        when:
        new GenericLogin(user, secret)

        then:
        thrown(NullPointerException)

        where:
        user          | secret
        null          | 'secret-from-ois'
        'svc-oneview' | null
    }
}
