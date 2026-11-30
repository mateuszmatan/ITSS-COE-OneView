package com.bbh.itss.coe.oneview.adapter.out.jenkins

import com.bbh.itss.coe.oneview.domain.automation.GenericLogin
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobAddress
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobSpec
import com.bbh.itss.coe.oneview.support.FakeHttpServer
import org.springframework.web.client.RestClient
import spock.lang.AutoCleanup
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.jenkins.JobKind.PIPELINE

class JenkinsHttpAdapterSpec extends Specification {

    static final GenericLogin LOGIN = new GenericLogin('svc-oneview', 'secret-from-ois')
    static final String BASIC = 'Basic ' + 'svc-oneview:secret-from-ois'.bytes.encodeBase64()

    @AutoCleanup
    FakeHttpServer jenkins = FakeHttpServer.start()

    def adapter = new JenkinsHttpAdapter(RestClient.builder())
    def spec = JenkinsJobSpec.builder().kind(PIPELINE).name('payments api')
            .repositoryUrl('https://bitbucket.bbh.com/scm/pay/payments-api.git').build()

    JenkinsJobAddress job(String... names) {
        new JenkinsJobAddress(jenkins.url, names as List)
    }

    def "Jenkins tells the name of the generic user it signed in"() {
        given:
        jenkins.on('GET', '/whoAmI/api/json', [body: '{"name":"OneView service","authenticated":true,"anonymous":false}'])

        expect:
        adapter.whoAmI(jenkins.url, LOGIN) == 'OneView service'
        jenkins.requests.first().headers.authorization == BASIC
    }

    def "a Jenkins that sees only an anonymous reader refuses the generic user"() {
        given:
        jenkins.on('GET', '/whoAmI/api/json', [body: '{"name":"anonymous","authenticated":false,"anonymous":true}'])

        when:
        adapter.whoAmI(jenkins.url, LOGIN)

        then:
        def refused = thrown(UncheckedIOException)
        refused.message.startsWith("Jenkins refused the generic user svc-oneview at $jenkins.url (HTTP 401).")
        !refused.message.contains('secret-from-ois')
    }

    def "a request Jenkins refuses says why, by the status it answered"() {
        given:
        jenkins.on('GET', '/job/secret/api/json\\?tree=name', [status: status])

        when:
        adapter.exists(job('secret'), LOGIN)

        then:
        def refused = thrown(UncheckedIOException)
        refused.message.startsWith(message)
        !refused.message.contains('secret-from-ois')

        where:
        status | message
        403    | 'Jenkins refused the generic user svc-oneview at'
        500    | 'Jenkins answered HTTP 500 for'
    }

    def "a Jenkins that does not answer is reported as unreachable"() {
        given:
        def gone = jenkins.url
        jenkins.close()

        when:
        adapter.exists(new JenkinsJobAddress(gone, ['payments']), LOGIN)

        then:
        def unreachable = thrown(UncheckedIOException)
        unreachable.message.startsWith("Jenkins could not be reached at $gone/job/payments/.")
    }

    def "a job exists when Jenkins knows its name"() {
        given:
        jenkins.on('GET', '/job/payments/api/json\\?tree=name', [body: '{"name":"payments"}'])

        expect:
        adapter.exists(job('payments'), LOGIN)
        !adapter.exists(job('other'), LOGIN)
    }

    def "a job is created with the crumb and its session, after the folders that are missing"() {
        given:
        jenkins.on('GET', '/crumbIssuer/api/json', [body: '{"crumbRequestField":"Jenkins-Crumb","crumb":"c-123"}',
                                                    headers: ['Set-Cookie': 'JSESSIONID.1=abc; Path=/; HttpOnly']])
        jenkins.on('GET', '/job/DevSecOps/api/json\\?tree=name', [body: '{"name":"DevSecOps"}'])
        jenkins.on('POST', '.*/createItem\\?name=.*', [status: 200])

        when:
        adapter.createJob(job('DevSecOps', 'PAY'), spec, LOGIN)

        then:
        def posts = jenkins.requests.findAll { it.method == 'POST' }
        posts*.target == ['/job/DevSecOps/createItem?name=PAY', '/job/DevSecOps/job/PAY/createItem?name=payments%20api']
        posts.every {
            it.headers.authorization == BASIC && it.headers.'jenkins-crumb' == 'c-123' &&
                    it.headers.cookie == 'JSESSIONID.1=abc' && it.headers.'content-type'.startsWith('application/xml')
        }
        posts[0].body == JenkinsConfigXml.FOLDER
        posts[1].body == JenkinsConfigXml.write(spec)
    }

    def "a Jenkins without crumbs gets the job without one, directly below Jenkins"() {
        given:
        jenkins.on('POST', '/createItem\\?name=.*', [status: 200])

        when:
        adapter.createJob(job(), spec, LOGIN)

        then:
        def post = jenkins.requests.find { it.method == 'POST' }
        post.target == '/createItem?name=payments%20api'
        !post.headers.containsKey('jenkins-crumb')
        !post.headers.containsKey('cookie')
    }

    def "what Jenkins says against a new job reaches the user"() {
        given:
        jenkins.on('POST', '/createItem\\?name=.*', [status: 400, headers: ['X-Error': 'A job already exists with the name payments api']])

        when:
        adapter.createJob(job(), spec, LOGIN)

        then:
        def refused = thrown(UncheckedIOException)
        refused.message == "Jenkins refused the request for $jenkins.url/ (HTTP 400): A job already exists with the name payments api"
    }
}
