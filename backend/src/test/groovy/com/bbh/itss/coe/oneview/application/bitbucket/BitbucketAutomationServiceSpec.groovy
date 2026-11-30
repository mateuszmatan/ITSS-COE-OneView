package com.bbh.itss.coe.oneview.application.bitbucket

import com.bbh.itss.coe.oneview.adapter.out.bitbucket.MapRepoFileTree
import com.bbh.itss.coe.oneview.application.automation.port.out.GenericUserSecretPort
import com.bbh.itss.coe.oneview.application.bitbucket.port.out.BitbucketAutomationRepositoryPort
import com.bbh.itss.coe.oneview.application.discovery.port.out.BitbucketRepositoryPort
import com.bbh.itss.coe.oneview.domain.automation.GenericLogin
import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount
import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation
import com.bbh.itss.coe.oneview.domain.discovery.RepositorySources
import spock.lang.Specification

import java.time.Instant

class BitbucketAutomationServiceSpec extends Specification {

    static final GenericUserAccount READY = new GenericUserAccount('svc-bitbucket', 'ois-qc.bbh.com', 'a2a-key')
    static final String REPOSITORY = 'https://bitbucket.bbh.com/projects/PAY/repos/payments-api'

    BitbucketAutomationRepositoryPort repository = Mock()
    GenericUserSecretPort secrets = Mock()
    BitbucketRepositoryPort bitbucket = Mock()
    def service = new BitbucketAutomationService(repository, secrets, bitbucket)

    def "before anything is saved the automation is not set"() {
        given:
        repository.load() >> Optional.empty()

        expect:
        service.current() == BitbucketAutomation.NOT_SET
    }

    def "a change is saved over what is stored, keeping the API key that was not sent again"() {
        given:
        repository.load() >> Optional.of(new BitbucketAutomation(READY, 2, Instant.EPOCH))

        when:
        service.update(2, new GenericUserAccount('svc-reader', 'ois-qc.bbh.com', null))

        then:
        1 * repository.save({ BitbucketAutomation saved ->
            saved.version() == 2 && saved.account() == new GenericUserAccount('svc-reader', 'ois-qc.bbh.com', 'a2a-key')
        }) >> { BitbucketAutomation saved -> saved }
    }

    def "the check fetches the secret from OIS and reads the repository with it"() {
        given:
        repository.load() >> Optional.of(new BitbucketAutomation(READY, 2, Instant.EPOCH))

        when:
        def check = service.check(" $REPOSITORY ")

        then:
        1 * secrets.fetch('ois-qc.bbh.com', 'a2a-key') >> 'secret-from-ois'
        1 * bitbucket.readSources(REPOSITORY, null, new GenericLogin('svc-bitbucket', 'secret-from-ois')) >>
                new RepositorySources('main', new MapRepoFileTree([] as Set, [] as Set, [:]))
        check.ok()
        check.message() == 'OIS gave the secret and Bitbucket let the generic user svc-bitbucket read branch main of' +
                ' the repository.'
        !check.message().contains('secret-from-ois')
    }

    def "a check that fails says why instead of failing itself"() {
        given:
        repository.load() >> Optional.of(new BitbucketAutomation(READY, 2, Instant.EPOCH))
        secrets.fetch(_, _) >> 'secret-from-ois'
        bitbucket.readSources(*_) >> { throw new UncheckedIOException('Bitbucket refused', new IOException()) }

        when:
        def check = service.check(REPOSITORY)

        then:
        !check.ok()
        check.message() == 'Bitbucket refused'
    }

    def "a check without settings names what is missing and asks neither OIS nor Bitbucket"() {
        given:
        repository.load() >> Optional.empty()

        when:
        def check = service.check(REPOSITORY)

        then:
        !check.ok()
        check.message() == 'OneView cannot read Bitbucket repositories by itself yet: an administrator has to set the' +
                ' generic user, the OIS host, the OIS API key under Admin, Bitbucket automation.'
        0 * secrets._
        0 * bitbucket._
    }
}
