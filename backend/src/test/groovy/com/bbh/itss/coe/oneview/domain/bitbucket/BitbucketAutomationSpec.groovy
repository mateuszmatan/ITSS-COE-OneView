package com.bbh.itss.coe.oneview.domain.bitbucket

import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import spock.lang.Specification

import java.time.Instant

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class BitbucketAutomationSpec extends Specification {

    static final GenericUserAccount ACCOUNT = new GenericUserAccount('svc-bitbucket', 'ois-qc.bbh.com', 'a2a-key')

    def stored = new BitbucketAutomation(ACCOUNT, 3, Instant.parse('2026-11-30T10:00:00Z'))

    def "before it is set up OneView has no account for Bitbucket"() {
        expect:
        BitbucketAutomation.NOT_SET.account() == GenericUserAccount.NONE
        !BitbucketAutomation.NOT_SET.account().ready()
    }

    def "a change without an API key keeps the stored key and the version it was read at"() {
        when:
        def changed = stored.change(3, new GenericUserAccount('svc-reader', 'ois-qc.bbh.com', null))

        then:
        changed.account() == new GenericUserAccount('svc-reader', 'ois-qc.bbh.com', 'a2a-key')
        changed.version() == 3
    }

    def "clearing the generic user turns the automation off and removes the key"() {
        expect:
        stored.change(3, GenericUserAccount.NONE).account() == GenericUserAccount.NONE
    }

    def "a change read at an older version is refused"() {
        when:
        stored.change(2, ACCOUNT)

        then:
        def refused = thrown(IllegalStateException)
        refused.message == STALE_VERSION
    }

    def "an account that cannot work is refused on its fields"() {
        when:
        stored.change(3, new GenericUserAccount('svc-bitbucket', 'https://ois-qc.bbh.com', null))

        then:
        def refused = thrown(InvalidRequestException)
        refused.problems*.field() == ['oisHost']
    }
}
