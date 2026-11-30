package com.bbh.itss.coe.oneview.regression

import com.bbh.itss.coe.oneview.application.automation.port.out.GenericUserSecretPort
import com.bbh.itss.coe.oneview.support.FakeHttpServer
import com.bbh.itss.coe.oneview.support.OneViewSpecification
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import spock.lang.AutoCleanup

import static com.bbh.itss.coe.oneview.support.ApiJson.product

/**
 * What Self-service does outside OneView, end to end with stand-ins for Bitbucket and Jenkins: the generic users
 * an administrator sets up, the read of the sources and the Jenkins job OneView creates. OIS is replaced by a port
 * that gives a fixed secret for the one API key it knows: the certificate OneView signs in to OIS with belongs to
 * its deployment.
 */
@Import(Ois)
class PipelineSetupRegressionSpec extends OneViewSpecification {

    static final String BASIC = 'Basic ' + 'svc-oneview:secret-from-ois'.bytes.encodeBase64()
    static final String JENKINS = '/api/jenkins-automation'
    static final String BITBUCKET = '/api/bitbucket-automation'
    static final Map ACCOUNT = [genericUser: 'svc-oneview', oisHost: 'ois-qc.bbh.com', oisApiKey: 'a2a-key']

    @TestConfiguration
    static class Ois {
        @Bean
        @Primary
        GenericUserSecretPort fixedSecret() {
            { String host, String apiKey ->
                if (apiKey != 'a2a-key') {
                    throw new UncheckedIOException("OIS at $host did not give the secret of the generic user (HTTP 401).",
                            new IOException('HTTP 401'))
                }
                'secret-from-ois'
            } as GenericUserSecretPort
        }
    }

    @AutoCleanup
    FakeHttpServer bitbucket = FakeHttpServer.start()

    @AutoCleanup
    FakeHttpServer jenkins = FakeHttpServer.start()

    def cleanup() {
        [JENKINS, BITBUCKET].each { settings ->
            def current = api.get(settings).json
            if (current.genericUser != null) {
                assert api.put(settings, [version: current.version]).status == 200
            }
        }
    }

    Map saveAutomation(Map settings = ACCOUNT) {
        save(JENKINS, settings)
    }

    Map saveBitbucketAutomation(Map account = ACCOUNT) {
        save(BITBUCKET, account)
    }

    private Map save(String path, Map settings) {
        def saved = api.put(path, [version: api.get(path).json.version] + settings)
        assert saved.status == 200: saved
        saved.json as Map
    }

    /** The repository PAY/payments-api: a Gradle service for OpenShift whose default branch is release. */
    void stubRepository() {
        def repository = '/rest/api/1.0/projects/PAY/repos/payments-api'
        bitbucket.on('GET', "$repository/branches/default", [body: '{"id":"refs/heads/release","displayId":"release"}'])
        bitbucket.on('GET', "$repository/files.*", [body: '{"values":["build.gradle","Jenkinsfile",' +
                '"openshift/deployment.yaml","gradle/wrapper/gradle-wrapper.properties","src/main/java/App.java"],' +
                '"isLastPage":true}'])
        bitbucket.on('GET', "$repository/raw/build.gradle.*",
                [body: 'java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }'])
        bitbucket.on('GET', "$repository/raw/gradle/wrapper/gradle-wrapper.properties.*",
                [body: 'distributionUrl=https\\://services.gradle.org/distributions/gradle-8.14-bin.zip'])
        bitbucket.on('GET', "$repository/raw/Jenkinsfile.*", [body: "@Library('DevSecOpsJenkinsLibrary') _\n" +
                "devSecOpsPipeline(agentNames: ['linux-agent'], projectNames: 'payments-api')\n"])
    }

    Map jobRequest(Map overrides = [:]) {
        [jenkinsUrl : jenkins.url, folder: 'DevSecOps/PAY', name: 'payments-api', kind: 'PIPELINE',
         repositoryUrl: 'https://bitbucket.bbh.com/projects/PAY/repos/payments-api/browse', branch: 'develop',
         credentialsId: 'bb-reader'] + overrides
    }

    Map newPipeline() {
        def code = uniqueCode('WIZ')
        def created = createProduct(product(code: code, name: "Wizard $code"))
        pipelineFor(created.services[0].id as long)
    }

    def "the automation starts without settings and names what it needs"() {
        expect:
        with(api.get('/api/jenkins-automation').json) {
            genericUser == null
            ready == false
            oisApiKeySet == false
            missing == ['the generic user', 'the OIS host', 'the OIS API key']
            pollSchedule == 'H/5 * * * *'
            libraryVersion == 'main'
        }
    }

    def "the settings are saved, and the OIS API key is kept but never sent back"() {
        when:
        def saved = saveAutomation(ACCOUNT + [pollSchedule: 'H/10 * * * *'])

        then:
        saved.ready == true
        saved.oisApiKeySet == true
        saved.missing == []
        !saved.containsKey('oisApiKey')
        !api.get('/api/jenkins-automation').body.contains('a2a-key')

        when: 'the settings are saved again without the key'
        def again = saveAutomation(genericUser: 'svc-oneview', oisHost: 'ois-qc.bbh.com:8443')

        then:
        again.ready == true
        again.oisHost == 'ois-qc.bbh.com:8443'
        again.version == saved.version + 1
        jdbc.queryForObject('SELECT OIS_API_KEY FROM DSO_JENKINS_AUTOMATION', String) == 'a2a-key'

        and: 'settings read at an older version are refused'
        api.put('/api/jenkins-automation', ACCOUNT + [version: saved.version]).status == 409
    }

    def "settings that cannot work are refused on their fields"() {
        when:
        def refused = api.put('/api/jenkins-automation', [version: 0] + ACCOUNT + change)

        then:
        refused.status == 400
        refused.body.contains(field)

        where:
        change                                    | field
        [oisHost: 'https://ois-qc.bbh.com/']      | 'oisHost'
        [pollSchedule: 'now <script>']            | 'pollSchedule'
        [libraryRepositoryUrl: 'dsoenhanced']     | 'libraryRepositoryUrl'
    }

    def "the connection check signs in to Jenkins with the secret from OIS, and says why when it cannot"() {
        given:
        jenkins.on('GET', '/whoAmI/api/json', { request ->
            request.headers.authorization == BASIC ? [body: '{"name":"OneView service","authenticated":true,"anonymous":false}']
                    : [status: 401]
        })

        expect: 'without settings'
        with(api.post('/api/jenkins-automation/check', [jenkinsUrl: jenkins.url]).json) {
            ok == false
            message.contains('an administrator has to set the generic user, the OIS host, the OIS API key')
        }

        when:
        saveAutomation()
        def check = api.post('/api/jenkins-automation/check', [jenkinsUrl: jenkins.url])

        then:
        check.json == [ok: true, message: "OIS gave the secret and $jenkins.url knows the generic user as OneView service." as String]
        !check.body.contains('secret-from-ois')

        when: 'OIS does not know the API key'
        saveAutomation(ACCOUNT + [oisApiKey: 'wrong-key'])

        then:
        with(api.post('/api/jenkins-automation/check', [jenkinsUrl: jenkins.url]).json) {
            ok == false
            message.startsWith('OIS at ois-qc.bbh.com did not give the secret')
        }
    }

    def "the Bitbucket automation starts without a generic user, keeps its OIS API key and never sends it back"() {
        expect:
        with(api.get('/api/bitbucket-automation').json) {
            genericUser == null
            ready == false
            oisApiKeySet == false
            missing == ['the generic user', 'the OIS host', 'the OIS API key']
        }

        when:
        def saved = saveBitbucketAutomation()

        then:
        saved.ready == true
        saved.oisApiKeySet == true
        saved.missing == []
        !saved.containsKey('oisApiKey')
        !api.get('/api/bitbucket-automation').body.contains('a2a-key')

        when: 'the settings are saved again without the key'
        def again = saveBitbucketAutomation(genericUser: 'svc-oneview', oisHost: 'ois-qc.bbh.com:8443')

        then:
        again.ready == true
        again.version == saved.version + 1
        jdbc.queryForObject('SELECT OIS_API_KEY FROM DSO_BITBUCKET_AUTOMATION', String) == 'a2a-key'

        and: 'settings read at an older version and a host that is an address are refused'
        api.put('/api/bitbucket-automation', ACCOUNT + [version: saved.version]).status == 409
        with(api.put('/api/bitbucket-automation', ACCOUNT + [version: again.version, oisHost: 'https://ois/'])) {
            status == 400
            body.contains('oisHost')
        }

        and: 'the generic user of Jenkins is another setting'
        api.get('/api/jenkins-automation').json.genericUser == null
    }

    def "the sources of a repository are read as the generic user and what they show is detected, #branch"() {
        given:
        saveBitbucketAutomation()
        stubRepository()

        when:
        def inspection = api.post('/api/pipeline-setup/sources',
                [repositoryUrl: "$bitbucket.url/projects/PAY/repos/payments-api/browse" as String, branch: asked])

        then:
        inspection.status == 200
        with(inspection.json) {
            it.branch == read
            stack.buildTool == 'GRADLE'
            stack.javaVersion == '21'
            stack.deployTarget == 'OPENSHIFT'
            jenkinsfilePath == 'Jenkinsfile'
            jenkinsfile.libraries == ['DevSecOpsJenkinsLibrary']
            jenkinsfile.entryPoint == 'devSecOpsPipeline'
            jenkinsfile.hasPipelineKey == false
            jenkinsfile.agentLabels == ['linux-agent']
        }
        bitbucket.requests*.method.unique() == ['GET']
        bitbucket.requests*.headers*.authorization.unique() == [BASIC]
        bitbucket.requests.findAll { it.target.contains('/files') || it.target.contains('/raw/') }
                .every { it.target.contains("at=$read") }
        bitbucket.requests.any { it.target.endsWith('/branches/default') } == (asked == null)

        where:
        branch                             | asked     || read
        'on the branch that was asked for' | 'develop' || 'develop'
        'on the default branch'            | null      || 'release'
    }

    def "sources are not read without the generic user of Bitbucket, and what cannot be read is told as it is"() {
        expect: 'without the automation nothing is asked of Bitbucket'
        with(api.post('/api/pipeline-setup/sources',
                [repositoryUrl: "$bitbucket.url/projects/PAY/repos/payments-api" as String])) {
            status == 409
            body.contains('OneView cannot read Bitbucket repositories by itself yet: an administrator has to set' +
                    ' the generic user, the OIS host, the OIS API key under Admin, Bitbucket automation.')
        }
        bitbucket.requests.empty

        when:
        saveBitbucketAutomation()

        then:
        with(api.post('/api/pipeline-setup/sources', [repositoryUrl: 'https://github.com/bbh/payments'])) {
            status == 400
            body.contains('must be the address of the repository in Bitbucket')
        }
        with(api.post('/api/pipeline-setup/sources',
                [repositoryUrl: "$bitbucket.url/projects/PAY/repos/missing" as String, branch: 'main'])) {
            status == 503
            body.contains('Bitbucket has no such repository, or no branch main in it, for the generic user svc-oneview')
        }
        api.post('/api/pipeline-setup/sources', [repositoryUrl: ' ']).status == 400
    }

    def "the Bitbucket connection check reads a repository with the secret from OIS, and says why when it cannot"() {
        given:
        stubRepository()
        def repository = [repositoryUrl: "$bitbucket.url/projects/PAY/repos/payments-api" as String]

        expect: 'without settings'
        with(api.post('/api/bitbucket-automation/check', repository).json) {
            ok == false
            message.contains('an administrator has to set the generic user, the OIS host, the OIS API key')
        }

        when:
        saveBitbucketAutomation()
        def check = api.post('/api/bitbucket-automation/check', repository)

        then:
        check.json == [ok     : true,
                       message: 'OIS gave the secret and Bitbucket let the generic user svc-oneview read branch release' +
                               ' of the repository.']
        !check.body.contains('secret-from-ois')

        when: 'OIS does not know the API key'
        saveBitbucketAutomation(ACCOUNT + [oisApiKey: 'wrong-key'])

        then:
        with(api.post('/api/bitbucket-automation/check', repository).json) {
            ok == false
            message.startsWith('OIS at ois-qc.bbh.com did not give the secret')
        }
    }

    def "OneView creates the Jenkins job of a pipeline as the generic user and notes it on the pipeline"() {
        given:
        saveAutomation(ACCOUNT + [pollSchedule: 'H/10 * * * *'])
        def pipeline = newPipeline()
        jenkins.on('GET', '/crumbIssuer/api/json', [body: '{"crumbRequestField":"Jenkins-Crumb","crumb":"c-123"}'])
        jenkins.on('POST', '.*/createItem\\?name=.*', [status: 200])

        when:
        def created = api.post("/api/pipelines/$pipeline.id/jenkins-job", jobRequest())

        then:
        created.status == 201
        def jobUrl = "$jenkins.url/job/DevSecOps/job/PAY/job/payments-api/" as String
        with(created.json) {
            pipelineIds == [pipeline.id]
            it.jobUrl == jobUrl
            jobPath == 'DevSecOps/PAY/payments-api'
            kind == 'PIPELINE'
            trigger == 'Jenkins polls branch develop of the repository on the schedule H/10 * * * * and builds when it changed.'
            jenkinsfilePath == 'Jenkinsfile'
            libraryAttached == false
        }

        and: 'Jenkins got two folders and the job, each with the crumb and the login'
        def posts = jenkins.requests.findAll { it.method == 'POST' }
        posts*.target == ['/createItem?name=DevSecOps', '/job/DevSecOps/createItem?name=PAY',
                          '/job/DevSecOps/job/PAY/createItem?name=payments-api']
        posts.every { it.headers.authorization == BASIC && it.headers.'jenkins-crumb' == 'c-123' }
        def config = posts.last().body
        config.startsWith("<?xml version='1.1' encoding='UTF-8'?>\n<flow-definition>")
        config.contains('<url>https://bitbucket.bbh.com/scm/pay/payments-api.git</url>\n<credentialsId>bb-reader</credentialsId>')
        config.contains('<name>*/develop</name>')
        config.contains('<scriptPath>Jenkinsfile</scriptPath>')
        config.contains('<hudson.triggers.SCMTrigger>\n<spec>H/10 * * * *</spec>')

        and: 'the pipeline knows its job'
        api.get("/api/pipelines/$pipeline.id").json.jenkinsJob == jobUrl
    }

    def "a Multibranch job carries the DevSecOps library when its repository is set"() {
        given:
        saveAutomation(ACCOUNT + [libraryRepositoryUrl: 'https://bitbucket.bbh.com/scm/dso/dsoenhanced.git',
                                     libraryCredentialsId: 'bb-reader'])
        def pipeline = newPipeline()
        jenkins.on('POST', '/createItem\\?name=.*', [status: 200])

        when:
        def created = api.post("/api/pipelines/$pipeline.id/jenkins-job", jobRequest(kind: 'MULTIBRANCH', folder: null))

        then:
        created.status == 201
        created.json.libraryAttached == true
        created.json.trigger.startsWith('Jenkins scans the branches of the repository every 5 minutes')
        def config = jenkins.requests.find { it.method == 'POST' }.body
        config.contains('<org.jenkinsci.plugins.workflow.multibranch.WorkflowMultiBranchProject>')
        config.contains('<remote>https://bitbucket.bbh.com/scm/pay/payments-api.git</remote>')
        config.contains('<interval>300000</interval>')
        config.contains('<name>DevSecOpsJenkinsLibrary</name>')
        config.contains('<remote>https://bitbucket.bbh.com/scm/dso/dsoenhanced.git</remote>\n<credentialsId>bb-reader</credentialsId>')
    }

    def "OneView creates nothing where a job exists, where the automation is not set up, or where the job cannot work"() {
        given:
        def pipeline = newPipeline()
        jenkins.on('GET', '/job/DevSecOps/job/PAY/job/payments-api/api/json.*', [body: '{"name":"payments-api"}'])

        expect: 'without the automation'
        with(api.post("/api/pipelines/$pipeline.id/jenkins-job", jobRequest())) {
            status == 409
            body.contains('OneView cannot create Jenkins jobs by itself yet: an administrator has to set the generic' +
                    ' user, the OIS host, the OIS API key under Admin, Jenkins automation.')
        }

        when:
        saveAutomation()

        then: 'the job exists'
        with(api.post("/api/pipelines/$pipeline.id/jenkins-job", jobRequest())) {
            status == 409
            body.contains('OneView never changes an existing job')
        }

        and: 'the request is not one for a job'
        api.post("/api/pipelines/$pipeline.id/jenkins-job", jobRequest(name: 'a/b')).status == 400
        api.post("/api/pipelines/$pipeline.id/jenkins-job", jobRequest(kind: 'OTHER')).status == 400
        api.post("/api/pipelines/$pipeline.id/jenkins-job", jobRequest(jenkinsUrl: 'jenkins')).status == 400
        api.post('/api/pipelines/987654321/jenkins-job', jobRequest()).status == 404

        and: 'Jenkins was only read, and the pipeline has no job'
        jenkins.requests*.method.unique() == ['GET']
        api.get("/api/pipelines/$pipeline.id").json.jenkinsJob == null
    }
}
