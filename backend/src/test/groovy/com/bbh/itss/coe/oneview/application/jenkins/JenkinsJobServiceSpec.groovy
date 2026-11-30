package com.bbh.itss.coe.oneview.application.jenkins

import com.bbh.itss.coe.oneview.application.automation.port.out.GenericUserSecretPort
import com.bbh.itss.coe.oneview.application.jenkins.port.in.CreateJenkinsJobUseCase.CreateJenkinsJobCommand
import com.bbh.itss.coe.oneview.application.jenkins.port.out.JenkinsAutomationRepositoryPort
import com.bbh.itss.coe.oneview.application.jenkins.port.out.JenkinsPort
import com.bbh.itss.coe.oneview.application.pipeline.port.out.PipelineRepositoryPort
import com.bbh.itss.coe.oneview.application.settings.port.out.GlobalSettingsRepositoryPort
import com.bbh.itss.coe.oneview.domain.automation.GenericLogin
import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount
import com.bbh.itss.coe.oneview.domain.jenkins.FolderLibrary
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsAutomation
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsAutomationSettings
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobAddress
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobSpec
import com.bbh.itss.coe.oneview.domain.pipeline.Pipeline
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import spock.lang.Specification

import java.time.Instant

import static com.bbh.itss.coe.oneview.domain.jenkins.JobKind.MULTIBRANCH
import static com.bbh.itss.coe.oneview.domain.jenkins.JobKind.PIPELINE
import static com.bbh.itss.coe.oneview.domain.pipeline.PipelineType.FULL
import static com.bbh.itss.coe.oneview.domain.pipeline.PipelineType.SECURITY
import static com.bbh.itss.coe.oneview.support.Fixtures.pipeline
import static com.bbh.itss.coe.oneview.support.Fixtures.revokedKey
import static com.bbh.itss.coe.oneview.support.Fixtures.storedSettings

class JenkinsJobServiceSpec extends Specification {

    static final GenericLogin LOGIN = new GenericLogin('svc-oneview', 'secret-from-ois')
    static final String REPOSITORY = 'https://bitbucket.bbh.com/projects/PAY/repos/payments-api/browse'
    static final String CLONE = 'https://bitbucket.bbh.com/scm/pay/payments-api.git'

    def ready = JenkinsAutomationSettings.builder()
            .account(new GenericUserAccount('svc-oneview', 'ois-qc.bbh.com', 'a2a-key')).pollSchedule('H/10 * * * *')
            .build()
    Optional<JenkinsAutomation> stored = Optional.empty()

    JenkinsAutomationRepositoryPort automation = Stub() {
        load() >> { stored }
    }
    GenericUserSecretPort secrets = Mock()
    JenkinsPort jenkins = Mock()
    PipelineRepositoryPort pipelines = Mock()
    GlobalSettingsRepositoryPort globalSettings = Stub() {
        load() >> Optional.of(storedSettings('https://jenkins.bbh.com/'))
    }
    def service = new JenkinsJobService(automation, secrets, jenkins, pipelines, globalSettings)

    void automationIs(JenkinsAutomationSettings settings) {
        stored = Optional.of(new JenkinsAutomation(settings, 1, Instant.EPOCH))
    }

    static CreateJenkinsJobCommand command(Map args = [:]) {
        new CreateJenkinsJobCommand(args.get('jenkinsUrl', 'https://jenkins.bbh.com') as String,
                args.get('folder', 'DevSecOps/PAY') as String, args.get('name', 'payments-api') as String,
                args.get('kind', PIPELINE), args.get('repositoryUrl', REPOSITORY) as String, 'develop', null, 'bb-reader')
    }

    def "the Jenkins job is created as the generic user and noted on the pipeline by its path"() {
        given:
        automationIs(ready)
        Pipeline pipeline = pipeline(version: 4)
        def folder = new JenkinsJobAddress('https://jenkins.bbh.com', ['DevSecOps', 'PAY'])
        JenkinsJobSpec created = null

        when:
        def result = service.createJenkinsJob(20, command())

        then:
        1 * pipelines.loadForUpdate(20) >> Optional.of(pipeline)
        1 * secrets.fetch('ois-qc.bbh.com', 'a2a-key') >> 'secret-from-ois'
        1 * jenkins.exists(folder.child('payments-api'), LOGIN) >> false

        then:
        1 * jenkins.createJob(folder, _, LOGIN) >> { JenkinsJobAddress where, JenkinsJobSpec job, GenericLogin login -> created = job }

        then:
        1 * pipelines.save({ Pipeline saved -> saved.settings().jenkinsJob() == 'DevSecOps/PAY/payments-api' })
        0 * pipelines.findByProductId(_)
        with(created) {
            kind() == PIPELINE
            name() == 'payments-api'
            description() == 'Pipeline of the DevSecOps library, created by ITSS COE OneView'
            repositoryUrl() == CLONE
            credentialsId() == 'bb-reader'
            branch() == 'develop'
            scriptPath() == 'Jenkinsfile'
            pollSchedule() == 'H/10 * * * *'
            library() == null
        }
        with(result) {
            pipelineIds() == [20L]
            jobUrl() == 'https://jenkins.bbh.com/job/DevSecOps/job/PAY/job/payments-api/'
            jobPath() == 'DevSecOps/PAY/payments-api'
            kind() == PIPELINE
            trigger() == 'Jenkins polls branch develop of the repository on the schedule H/10 * * * * and builds when it changed.'
            jenkinsfilePath() == 'Jenkinsfile'
            !libraryAttached()
        }
    }

    def "a job in another Jenkins than the one of the Library defaults is noted by its address"() {
        given:
        automationIs(ready)
        pipelines.loadForUpdate(20) >> Optional.of(pipeline())
        secrets.fetch(_, _) >> 'secret-from-ois'

        when:
        service.createJenkinsJob(20, command(jenkinsUrl: 'https://jenkins-pay.bbh.com'))

        then:
        1 * pipelines.save({ Pipeline saved ->
            saved.settings().jenkinsJob() == 'https://jenkins-pay.bbh.com/job/DevSecOps/job/PAY/job/payments-api/'
        })
    }

    def "the pipelines of the product that share the job are noted with it, others are left alone"() {
        given:
        automationIs(ready)
        def asked = pipeline(id: 20L, serviceId: 10L, jenkinsJob: 'DevSecOps/PAY/payments-full')
        def sharing = pipeline(id: 21L, serviceId: 11L, jenkinsJob: ' devsecops/pay/PAYMENTS-full ')
        def otherJob = pipeline(id: 22L, serviceId: 12L, jenkinsJob: 'DevSecOps/PAY/batch-full')
        def otherType = pipeline(id: 23L, serviceId: 10L, type: SECURITY, jenkinsJob: 'DevSecOps/PAY/payments-full')
        secrets.fetch(_, _) >> 'secret-from-ois'
        List<Long> saved = []

        when:
        def result = service.createJenkinsJob(20, command(name: 'payments'))

        then:
        1 * pipelines.loadForUpdate(20) >> Optional.of(asked)
        1 * pipelines.findByProductId(1) >> [asked, sharing, otherJob, otherType]
        1 * pipelines.loadForUpdate(21) >> Optional.of(sharing)
        0 * pipelines.loadForUpdate(_)
        2 * pipelines.save(_) >> { Pipeline pipeline ->
            assert pipeline.settings().jenkinsJob() == 'DevSecOps/PAY/payments'
            saved << pipeline.id()
            pipeline
        }
        saved == [20L, 21L]
        result.pipelineIds() == [20L, 21L]
        asked.type() == FULL
    }

    def "a Multibranch job carries the library when its repository is set, and scans the branches"() {
        given:
        automationIs(ready.toBuilder().libraryRepositoryUrl('https://bitbucket.bbh.com/scm/dso/dsoenhanced.git').build())
        pipelines.loadForUpdate(20) >> Optional.of(pipeline())
        secrets.fetch(_, _) >> 'secret-from-ois'
        JenkinsJobSpec created = null

        when:
        def result = service.createJenkinsJob(20, command(kind: MULTIBRANCH, folder: null))

        then:
        1 * jenkins.createJob(new JenkinsJobAddress('https://jenkins.bbh.com', []), _, LOGIN) >> { where, JenkinsJobSpec job, login -> created = job }
        created.library() == new FolderLibrary('DevSecOpsJenkinsLibrary', 'https://bitbucket.bbh.com/scm/dso/dsoenhanced.git', 'main', null)
        result.libraryAttached()
        result.jobUrl() == 'https://jenkins.bbh.com/job/payments-api/'
        result.trigger() == 'Jenkins scans the branches of the repository every 10 minutes and builds every branch' +
                ' that changed and has a Jenkinsfile.'
    }

    def "OneView never changes a job that exists"() {
        given:
        automationIs(ready)
        pipelines.loadForUpdate(20) >> Optional.of(pipeline())
        secrets.fetch(_, _) >> 'secret-from-ois'
        jenkins.exists(_, _) >> true

        when:
        service.createJenkinsJob(20, command())

        then:
        def refused = thrown(IllegalStateException)
        refused.message.startsWith('Jenkins already has https://jenkins.bbh.com/job/DevSecOps/job/PAY/job/payments-api/.')
        0 * jenkins.createJob(*_)
        0 * pipelines.save(_)
    }

    def "without the Jenkins automation nothing is created and the user is told who sets it up"() {
        given:
        pipelines.loadForUpdate(20) >> Optional.of(pipeline())

        when:
        service.createJenkinsJob(20, command())

        then:
        def refused = thrown(IllegalStateException)
        refused.message == 'OneView cannot create Jenkins jobs by itself yet: an administrator has to set the generic' +
                ' user, the OIS host, the OIS API key under Admin, Jenkins automation.'
        0 * secrets._
        0 * jenkins._
        0 * pipelines.save(_)
    }

    def "a job that cannot work is refused before OIS or Jenkins is asked"() {
        given:
        automationIs(ready)
        pipelines.loadForUpdate(20) >> Optional.of(pipeline())

        when:
        service.createJenkinsJob(20, command(name: 'a/b', repositoryUrl: ' '))

        then:
        def refused = thrown(InvalidRequestException)
        refused.problems*.field() == ['name', 'repositoryUrl']
        0 * secrets._
        0 * jenkins._
    }

    def "a pipeline without an active key gets no job, and an unknown pipeline is not found"() {
        given:
        automationIs(ready)
        pipelines.loadForUpdate(20) >> Optional.of(pipeline(keys: [revokedKey()]))
        pipelines.loadForUpdate(21) >> Optional.empty()

        when:
        service.createJenkinsJob(20, command())

        then:
        def noKey = thrown(IllegalStateException)
        noKey.message == JenkinsJobService.NO_KEY

        when:
        service.createJenkinsJob(21, command())

        then:
        thrown(NoSuchElementException)
        0 * jenkins._
    }
}
