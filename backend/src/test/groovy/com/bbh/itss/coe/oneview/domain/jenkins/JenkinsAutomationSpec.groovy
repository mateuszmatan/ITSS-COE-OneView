package com.bbh.itss.coe.oneview.domain.jenkins

import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import spock.lang.Specification

import java.time.Instant

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class JenkinsAutomationSpec extends Specification {

    static final GenericUserAccount ACCOUNT = new GenericUserAccount('svc-oneview', 'ois-qc.bbh.com', 'a2a-key')

    static JenkinsAutomationSettings.JenkinsAutomationSettingsBuilder settings() {
        JenkinsAutomationSettings.builder().account(ACCOUNT)
    }

    def stored = new JenkinsAutomation(settings().build(), 3, Instant.parse('2026-11-28T10:00:00Z'))

    def "without settings there is no account, and jobs get the usual schedule and library version"() {
        expect:
        with(JenkinsAutomation.NOT_SET.settings()) {
            account() == GenericUserAccount.NONE
            pollSchedule() == 'H/5 * * * *'
            libraryVersion() == 'main'
            library('DevSecOpsJenkinsLibrary') == null
        }
        JenkinsAutomationSettings.builder().account(null).build().account() == GenericUserAccount.NONE
    }

    def "a Multibranch job carries the library when its repository is set"() {
        expect:
        settings().libraryRepositoryUrl('https://bitbucket.bbh.com/scm/dso/dsoenhanced.git').libraryVersion(' ')
                .libraryCredentialsId('bb-reader').build().library('DevSecOpsJenkinsLibrary') ==
                new FolderLibrary('DevSecOpsJenkinsLibrary', 'https://bitbucket.bbh.com/scm/dso/dsoenhanced.git', 'main',
                        'bb-reader')
    }

    def "a change without an API key keeps the stored key while the generic user stays"() {
        when:
        def changed = stored.change(3, settings()
                .account(new GenericUserAccount('svc-oneview', 'ois-qc.bbh.com:8443', null)).pollSchedule('H/2 * * * *')
                .build())

        then:
        changed.settings().account() == new GenericUserAccount('svc-oneview', 'ois-qc.bbh.com:8443', 'a2a-key')
        changed.settings().pollSchedule() == 'H/2 * * * *'
        changed.version() == 3
    }

    def "clearing the generic user removes the stored API key"() {
        expect:
        stored.change(3, settings().account(GenericUserAccount.NONE).build()).settings().account().oisApiKey() == null
    }

    def "a change of settings read at an older version is refused"() {
        when:
        stored.change(2, settings().build())

        then:
        def refused = thrown(IllegalStateException)
        refused.message == STALE_VERSION
    }

    def "settings that cannot work are refused on their fields"() {
        when:
        stored.change(3, changed)

        then:
        def refused = thrown(InvalidRequestException)
        refused.problems*.field() == fields

        where:
        changed                                                                              | fields
        settings().account(new GenericUserAccount('svc', 'ois qc', 'key')).build()           | ['oisHost']
        settings().pollSchedule('often <b>').build()                                         | ['pollSchedule']
        settings().libraryVersion('v' * 201).build()                                         | ['libraryVersion']
    }
}
