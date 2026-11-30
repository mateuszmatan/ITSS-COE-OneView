package com.bbh.itss.coe.oneview.domain.automation

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems
import spock.lang.Specification

class GenericUserAccountSpec extends Specification {

    static final GenericUserAccount READY = new GenericUserAccount('svc-oneview', 'ois-qc.bbh.com', 'a2a-key')

    def "without an account nothing is ready and the three settings OneView needs are named"() {
        expect:
        with(GenericUserAccount.NONE) {
            !ready()
            missing() == ['the generic user', 'the OIS host', 'the OIS API key']
        }
    }

    def "the generic user, the OIS host and the OIS API key together make the account ready"() {
        expect:
        READY.ready()
        new GenericUserAccount(' svc-oneview ', ' ois-qc.bbh.com ', ' a2a-key ') == READY
        new GenericUserAccount('svc-oneview', ' ', 'a2a-key').missing() == ['the OIS host']
        new GenericUserAccount('svc-oneview', 'ois-qc.bbh.com', null).missing() == ['the OIS API key']
    }

    def "an API key without a generic user is not kept"() {
        expect:
        new GenericUserAccount(' ', 'ois-qc.bbh.com', 'a2a-key').oisApiKey() == null
    }

    def "a change without an API key keeps the stored key while there is a generic user"() {
        expect:
        new GenericUserAccount('svc-other', 'ois-qc.bbh.com:8443', null).changedFrom(READY) ==
                new GenericUserAccount('svc-other', 'ois-qc.bbh.com:8443', 'a2a-key')
    }

    def "a new API key replaces the stored one, and clearing the generic user removes it"() {
        expect:
        new GenericUserAccount('svc-oneview', 'ois-qc.bbh.com', 'new-key').changedFrom(READY).oisApiKey() == 'new-key'
        new GenericUserAccount(null, 'ois-qc.bbh.com', null).changedFrom(READY).oisApiKey() == null
    }

    def "an account that cannot work is refused on its fields"() {
        given:
        def problems = new ValidationProblems()

        when:
        account.validate(problems)

        then:
        problems.list()*.field() == fields

        where:
        account                                                              | fields
        READY                                                                | []
        new GenericUserAccount('svc', 'ois-qc.bbh.com:8443', 'key')          | []
        new GenericUserAccount('svc', 'https://ois-qc.bbh.com', 'key')       | ['oisHost']
        new GenericUserAccount('svc', 'ois qc', 'key')                       | ['oisHost']
        new GenericUserAccount('u' * 201, 'ois-qc.bbh.com', 'key')           | ['genericUser']
        new GenericUserAccount('svc', 'ois-qc.bbh.com', 'k' * 501)           | ['oisApiKey']
    }

    def "the API key never shows in the text of an account"() {
        expect:
        READY.toString() == 'GenericUserAccount[genericUser=svc-oneview, oisHost=ois-qc.bbh.com]'
    }
}
