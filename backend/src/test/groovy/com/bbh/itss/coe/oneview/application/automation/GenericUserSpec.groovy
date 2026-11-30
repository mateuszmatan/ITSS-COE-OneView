package com.bbh.itss.coe.oneview.application.automation

import com.bbh.itss.coe.oneview.application.automation.port.out.GenericUserSecretPort
import com.bbh.itss.coe.oneview.domain.automation.GenericLogin
import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount
import spock.lang.Specification

class GenericUserSpec extends Specification {

    GenericUserSecretPort secrets = Mock()

    def "the generic user signs in with the secret OIS gives for its API key"() {
        when:
        def login = GenericUser.signIn(new GenericUserAccount('svc-oneview', 'ois-qc.bbh.com', 'a2a-key'), secrets,
                'create Jenkins jobs', 'Jenkins automation')

        then:
        1 * secrets.fetch('ois-qc.bbh.com', 'a2a-key') >> 'secret-from-ois'
        login == new GenericLogin('svc-oneview', 'secret-from-ois')
    }

    def "an account that is not set up is refused before OIS is asked, naming what is missing and where to set it"() {
        when:
        GenericUser.signIn(new GenericUserAccount('svc-oneview', null, null), secrets, 'read Bitbucket repositories',
                'Bitbucket automation')

        then:
        def refused = thrown(IllegalStateException)
        refused.message == 'OneView cannot read Bitbucket repositories by itself yet: an administrator has to set' +
                ' the OIS host, the OIS API key under Admin, Bitbucket automation.'
        0 * secrets._
    }
}
