package com.bbh.itss.coe.oneview.adapter.out.bitbucket

import com.bbh.itss.coe.oneview.domain.automation.GenericLogin
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.support.FakeHttpServer
import org.springframework.web.client.RestClient
import spock.lang.AutoCleanup
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Path

class BitbucketSourcesSpec extends Specification {

    static final GenericLogin LOGIN = new GenericLogin('svc-bitbucket', 'secret-from-ois')
    static final String BASIC = 'Basic ' + 'svc-bitbucket:secret-from-ois'.bytes.encodeBase64()
    static final String API = '/rest/api/1.0/projects/PAY/repos/payments-api'

    @AutoCleanup
    FakeHttpServer bitbucket = FakeHttpServer.start()

    @TempDir
    Path directory

    def adapter = new BitbucketHttpRepositoryAdapter(RestClient.builder(), false)

    String getRepository() {
        "$bitbucket.url/projects/PAY/repos/payments-api/browse"
    }

    def "the files of the branch are listed page by page and the files that tell the stack are read"() {
        given:
        bitbucket.on('GET', "$API/files\\?at=develop&start=0&limit=1000",
                [body: '{"values":["pom.xml","Jenkinsfile","src/main/java/App.java"],"isLastPage":false,"nextPageStart":3}'])
        bitbucket.on('GET', "$API/files\\?at=develop&start=3&limit=1000",
                [body: '{"values":["openshift/deployment.yaml"],"isLastPage":true}'])
        bitbucket.on('GET', "$API/raw/pom.xml\\?at=develop", [body: '<project/>', contentType: 'text/plain'])
        bitbucket.on('GET', "$API/raw/Jenkinsfile\\?at=develop", [body: 'devSecOpsPipeline()', contentType: 'text/plain'])

        when:
        def sources = adapter.readSources(repository, 'develop', LOGIN)

        then:
        sources.branch() == 'develop'
        with(sources.files()) {
            fileExists('src/main/java/App.java')
            fileExists('openshift/deployment.yaml')
            directoryExists('src/main')
            directoryExists('openshift')
            readFile('pom.xml') == Optional.of('<project/>')
            readFile('Jenkinsfile') == Optional.of('devSecOpsPipeline()')
            readFile('src/main/java/App.java') == Optional.empty()
        }
        bitbucket.requests.size() == 4
        bitbucket.requests*.method.unique() == ['GET']
        bitbucket.requests*.headers*.authorization.unique() == [BASIC]
    }

    def "without a branch the default branch of the repository is asked for and read, from the clone address as well"() {
        given:
        def api = '/rest/api/1.0/projects/pay/repos/payments-api'
        bitbucket.on('GET', "$api/branches/default", [body: '{"id":"refs/heads/master","displayId":"master"}'])
        bitbucket.on('GET', "$api/files\\?at=master.*", [body: '{"values":["build.gradle"],"isLastPage":true}'])
        bitbucket.on('GET', "$api/raw/build.gradle\\?at=master", [body: "plugins { id 'java' }"])

        when:
        def sources = adapter.readSources("$bitbucket.url/scm/pay/payments-api.git", null, LOGIN)

        then:
        sources.branch() == 'master'
        sources.files().readFile('build.gradle') == Optional.of("plugins { id 'java' }")
        bitbucket.requests*.headers*.authorization.unique() == [BASIC]
    }

    def "only what the repository holds is reported: nothing is assumed from its name"() {
        given:
        bitbucket.on('GET', '/rest/api/1.0/projects/PAY/repos/gradle-node-openshift/files.*',
                [body: '{"values":["README.md"],"isLastPage":true}'])

        when:
        def files = adapter.readSources("$bitbucket.url/projects/PAY/repos/gradle-node-openshift", 'main', LOGIN).files()

        then:
        files.listFiles('') == ['README.md']
        !files.fileExists('build.gradle')
        !files.fileExists('package.json')
        !files.fileExists('pom.xml')
        !files.directoryExists('openshift')
    }

    def "a repository that cannot be read says why, and nothing is made up in its place"() {
        given:
        bitbucket.on('GET', "$API/files.*", [status: status])

        when:
        adapter.readSources(repository, 'main', LOGIN)

        then:
        def refused = thrown(UncheckedIOException)
        refused.message.startsWith(message)
        !refused.message.contains('secret-from-ois')

        where:
        status | message
        401    | 'Bitbucket refused the generic user svc-bitbucket (HTTP 401)'
        403    | 'Bitbucket refused the generic user svc-bitbucket (HTTP 403)'
        404    | 'Bitbucket has no such repository, or no branch main in it, for the generic user svc-bitbucket'
        500    | 'Bitbucket answered HTTP 500.'
    }

    def "a repository that is missing says so when its default branch is asked for"() {
        when:
        adapter.readSources(repository, null, LOGIN)

        then:
        def refused = thrown(UncheckedIOException)
        refused.message == 'Bitbucket has no such repository for the generic user svc-bitbucket (HTTP 404).' +
                ' Check the address.'
    }

    def "a Bitbucket that does not answer is reported as unreachable"() {
        given:
        def gone = repository
        bitbucket.close()

        when:
        adapter.readSources(gone, 'main', LOGIN)

        then:
        def unreachable = thrown(UncheckedIOException)
        unreachable.message.startsWith("Bitbucket could not be reached to read $gone.")
    }

    def "what is not the address of a Bitbucket repository is refused, a local folder as well"() {
        given:
        directory.resolve('pom.xml').toFile().text = '<project/>'

        when:
        adapter.readSources(url ?: directory.toString(), 'main', LOGIN)

        then:
        def refused = thrown(InvalidRequestException)
        refused.problems*.field() == ['repositoryUrl']
        bitbucket.requests.empty

        where:
        url << ['https://github.com/bbh/payments', 'payments-api', null]
    }

    def "a local folder is read only where the deployment allows it"() {
        given:
        directory.resolve('pom.xml').toFile().text = '<project/>'
        directory.resolve('src').toFile().mkdir()
        directory.resolve('src/App.java').toFile().text = 'class App {}'
        def local = new BitbucketHttpRepositoryAdapter(RestClient.builder(), true)

        when:
        def files = local.readSources(directory.toString(), 'main', LOGIN).files()

        then:
        files.readFile('pom.xml') == Optional.of('<project/>')
        files.fileExists('src/App.java')
        files.readFile('src/App.java') == Optional.empty()
        files.directoryExists('src')
        local.readSources("file://$directory", null, LOGIN).files().fileExists('pom.xml')
    }
}
