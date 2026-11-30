package com.bbh.itss.coe.oneview.domain.jenkins

import spock.lang.Specification

class JenkinsfileFactsSpec extends Specification {

    def "a missing or empty Jenkinsfile has no facts"() {
        expect:
        JenkinsfileFacts.read(text) == null

        where:
        text << [null, '', '  \n']
    }

    def "the Jenkinsfile of the DevSecOps library tells its library, entry point and agents"() {
        when:
        def facts = JenkinsfileFacts.read('''\
            @Library('DevSecOpsJenkinsLibrary@release/2.x') _

            devSecOpsPipeline(
                agentNames: ['linux-agent', "linux-agent-2"],
                projectNames: 'payments-api, payments-batch',
            )
            '''.stripIndent())

        then:
        facts.libraries() == ['DevSecOpsJenkinsLibrary@release/2.x']
        facts.entryPoint() == 'devSecOpsPipeline'
        !facts.hasPipelineKey()
        facts.agentLabels() == ['linux-agent', 'linux-agent-2']
    }

    def "a pipeline key is noticed and never kept"() {
        when:
        def facts = JenkinsfileFacts.read("@Library('DevSecOpsJenkinsLibrary') _\n" +
                "devSecOpsSecurityPipeline(pipelineKey: '0f8fad5b-d9cb-469f-a165-70867728950e')\n")

        then:
        facts.hasPipelineKey()
        facts.entryPoint() == 'devSecOpsSecurityPipeline'
        !facts.toString().contains('0f8fad5b')
    }

    def "a declarative Jenkinsfile tells its libraries and its agent"() {
        when:
        def facts = JenkinsfileFacts.read('''\
            @Library(['common-steps', 'deploy@1.4']) _
            library 'reports'
            library identifier: 'notify@main'
            pipeline {
                agent { label 'maven-jdk21' }
                stages { stage('Build') { steps { sh './gradlew build' } } }
            }
            '''.stripIndent())

        then:
        facts.libraries() == ['common-steps', 'deploy@1.4', 'reports', 'notify@main']
        facts.entryPoint() == null
        facts.agentLabels() == ['maven-jdk21']
    }

    def "what is commented out is not read"() {
        when:
        def facts = JenkinsfileFacts.read('''\
            // @Library('old-library') _
            /* devSecOpsPipeline(pipelineKey: 'x') */
            node('windows') { bat 'build.cmd' }
            '''.stripIndent())

        then:
        facts.libraries() == []
        facts.entryPoint() == null
        !facts.hasPipelineKey()
        facts.agentLabels() == ['windows']
    }
}
