package com.bbh.itss.coe.oneview.application.discovery

import com.bbh.itss.coe.oneview.adapter.out.bitbucket.MapRepoFileTree
import com.bbh.itss.coe.oneview.application.automation.port.out.GenericUserSecretPort
import com.bbh.itss.coe.oneview.application.bitbucket.port.out.BitbucketAutomationRepositoryPort
import com.bbh.itss.coe.oneview.application.discovery.port.out.BitbucketRepositoryPort
import com.bbh.itss.coe.oneview.domain.automation.GenericLogin
import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount
import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation
import com.bbh.itss.coe.oneview.domain.discovery.RepositorySources
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import spock.lang.Specification

import java.time.Instant

class InspectSourcesServiceSpec extends Specification {

    static final GenericLogin LOGIN = new GenericLogin('svc-bitbucket', 'secret-from-ois')
    static final String REPOSITORY = 'https://bitbucket.bbh.com/projects/PAY/repos/payments-api/browse'

    Optional<BitbucketAutomation> stored = Optional.of(new BitbucketAutomation(
            new GenericUserAccount('svc-bitbucket', 'ois-qc.bbh.com', 'a2a-key'), 1, Instant.EPOCH))

    BitbucketAutomationRepositoryPort automation = Stub() {
        load() >> { stored }
    }
    GenericUserSecretPort secrets = Mock()
    BitbucketRepositoryPort bitbucket = Mock()
    def service = new InspectSourcesService(automation, secrets, bitbucket)

    def "the sources are read as the generic user of Bitbucket and tell the stack and the Jenkinsfile"() {
        when:
        def inspection = service.inspectSources(" $REPOSITORY ", ' develop ')

        then:
        1 * secrets.fetch('ois-qc.bbh.com', 'a2a-key') >> 'secret-from-ois'
        1 * bitbucket.readSources(REPOSITORY, 'develop', LOGIN) >> new RepositorySources('develop', new MapRepoFileTree(
                ['pom.xml', 'Jenkinsfile'] as Set, [] as Set,
                ['pom.xml'    : '<project><properties><java.version>21</java.version></properties></project>',
                 'Jenkinsfile': "@Library('DevSecOpsJenkinsLibrary') _\ndevSecOpsPipeline(agentNames: ['linux'])\n"]))
        inspection.branch() == 'develop'
        inspection.jenkinsfilePath() == 'Jenkinsfile'
        inspection.jenkinsfile().entryPoint() == 'devSecOpsPipeline'
        inspection.jenkinsfile().agentLabels() == ['linux']
        inspection.stack().buildTool() == 'MAVEN'
        inspection.stack().javaVersion() == '21'
    }

    def "without a branch the default branch is read, and a repository without a Jenkinsfile says so"() {
        given:
        secrets.fetch(_, _) >> 'secret-from-ois'

        when:
        def inspection = service.inspectSources(REPOSITORY, blank)

        then:
        1 * bitbucket.readSources(REPOSITORY, null, LOGIN) >>
                new RepositorySources('master', new MapRepoFileTree(['build.gradle'] as Set, [] as Set, [:]))
        inspection.branch() == 'master'
        inspection.stack().buildTool() == 'GRADLE'
        inspection.jenkinsfilePath() == null
        inspection.jenkinsfile() == null

        where:
        blank << [null, '', '  ']
    }

    def "without the generic user of Bitbucket nothing is read and the user is told who sets it up"() {
        given:
        stored = automationStored

        when:
        service.inspectSources(REPOSITORY, null)

        then:
        def refused = thrown(IllegalStateException)
        refused.message == "OneView cannot read Bitbucket repositories by itself yet: an administrator has to set $missing" +
                ' under Admin, Bitbucket automation.'
        0 * secrets._
        0 * bitbucket._

        where:
        automationStored                                                                           | missing
        Optional.empty()                                                                           | 'the generic user, the OIS host, the OIS API key'
        Optional.of(new BitbucketAutomation(new GenericUserAccount('svc', 'ois', null), 1, null))  | 'the OIS API key'
    }

    def "sources without an address are refused before anything is read"() {
        when:
        service.inspectSources(' ', null)

        then:
        def refused = thrown(InvalidRequestException)
        refused.problems*.field() == ['repositoryUrl']
        0 * secrets._
        0 * bitbucket._
    }

    def "what Bitbucket refuses reaches the user as it was said"() {
        given:
        secrets.fetch(_, _) >> 'secret-from-ois'
        bitbucket.readSources(*_) >> { throw new UncheckedIOException('Bitbucket refused', new IOException()) }

        when:
        service.inspectSources(REPOSITORY, null)

        then:
        def refused = thrown(UncheckedIOException)
        refused.message == 'Bitbucket refused'
    }
}
