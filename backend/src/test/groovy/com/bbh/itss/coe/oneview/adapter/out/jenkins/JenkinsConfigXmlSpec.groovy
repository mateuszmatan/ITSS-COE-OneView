package com.bbh.itss.coe.oneview.adapter.out.jenkins

import com.bbh.itss.coe.oneview.domain.jenkins.FolderLibrary
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobSpec
import org.xml.sax.InputSource
import spock.lang.Specification

import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.xpath.XPathFactory

import static com.bbh.itss.coe.oneview.domain.jenkins.JobKind.MULTIBRANCH
import static com.bbh.itss.coe.oneview.domain.jenkins.JobKind.PIPELINE

class JenkinsConfigXmlSpec extends Specification {

    static final String REPOSITORY = 'https://bitbucket.bbh.com/scm/pay/payments-api.git'

    static JenkinsJobSpec.JenkinsJobSpecBuilder job() {
        JenkinsJobSpec.builder().kind(PIPELINE).name('payments-api').repositoryUrl(REPOSITORY)
    }

    /** The text at an XPath of the configuration, read by an XML parser as Jenkins reads it. */
    static String at(String xml, String path) {
        def document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new InputSource(new StringReader(xml.replaceFirst(/^<\?xml[^>]*\?>/, ''))))
        XPathFactory.newInstance().newXPath().evaluate(path, document)
    }

    def "a Pipeline job takes its Jenkinsfile from the repository and polls it on the schedule"() {
        when:
        def xml = JenkinsConfigXml.write(job().description('Payments <API> & "batch"').credentialsId('bb-reader')
                .branch('develop').scriptPath('ci/Jenkinsfile').pollSchedule('H/10 * * * *').build())
        def git = '/flow-definition/definition/scm'

        then:
        at(xml, '/flow-definition/description') == 'Payments <API> & "batch"'
        at(xml, '/flow-definition/properties/*/triggers/hudson.triggers.SCMTrigger/spec') == 'H/10 * * * *'
        at(xml, '/flow-definition/definition/@class') == 'org.jenkinsci.plugins.workflow.cps.CpsScmFlowDefinition'
        at(xml, "$git/userRemoteConfigs/hudson.plugins.git.UserRemoteConfig/url") == REPOSITORY
        at(xml, "$git/userRemoteConfigs/hudson.plugins.git.UserRemoteConfig/credentialsId") == 'bb-reader'
        at(xml, "$git/branches/hudson.plugins.git.BranchSpec/name") == '*/develop'
        at(xml, '/flow-definition/definition/scriptPath') == 'ci/Jenkinsfile'
    }

    def "the plainest Pipeline job reads the Jenkinsfile of main without a credential, every five minutes"() {
        when:
        def xml = JenkinsConfigXml.write(job().build())

        then:
        !xml.contains('credentialsId')
        xml.contains('<name>*/main</name>')
        xml.contains('<spec>H/5 * * * *</spec>')
        xml.contains('<scriptPath>Jenkinsfile</scriptPath>')
    }

    def "a Multibranch job scans its branches and carries the library when it is given one"() {
        when:
        def xml = JenkinsConfigXml.write(job().kind(MULTIBRANCH).credentialsId('bb-reader').pollSchedule('H/15 * * * *')
                .library(new FolderLibrary('DevSecOpsJenkinsLibrary', 'https://bitbucket.bbh.com/scm/dso/lib.git', 'main',
                        'lib-reader')).build())
        def project = '/org.jenkinsci.plugins.workflow.multibranch.WorkflowMultiBranchProject'
        def library = "$project/properties/org.jenkinsci.plugins.workflow.libs.FolderLibraries/libraries" +
                '/org.jenkinsci.plugins.workflow.libs.LibraryConfiguration'

        then:
        at(xml, "$project/triggers/com.cloudbees.hudson.plugins.folder.computed.PeriodicFolderTrigger/interval") == '900000'
        at(xml, "$project/sources/data/jenkins.branch.BranchSource/source/remote") == REPOSITORY
        at(xml, "$project/sources/data/jenkins.branch.BranchSource/source/credentialsId") == 'bb-reader'
        at(xml, "$project/factory/scriptPath") == 'Jenkinsfile'
        at(xml, "$library/name") == 'DevSecOpsJenkinsLibrary'
        at(xml, "$library/defaultVersion") == 'main'
        at(xml, "$library/retriever/scm/remote") == 'https://bitbucket.bbh.com/scm/dso/lib.git'
        at(xml, "$library/retriever/scm/credentialsId") == 'lib-reader'

        and: 'without a library the job leaves it to Jenkins'
        !JenkinsConfigXml.write(job().kind(MULTIBRANCH).build()).contains('FolderLibraries')
    }

    def "the folder OneView creates is an empty folder that says who made it"() {
        expect:
        at(JenkinsConfigXml.FOLDER, '/com.cloudbees.hudson.plugins.folder.Folder/description') ==
                'Created by ITSS COE OneView'
    }

    def "text is escaped for XML and loses the control characters XML cannot carry"() {
        expect:
        JenkinsConfigXml.escape(text) == escaped

        where:
        text                         | escaped
        null                         | ''
        'a<b>&"c\''                  | 'a&lt;b&gt;&amp;&quot;c&apos;'
        'line 1\n\tline 2\u0000\u0007' | 'line 1\n\tline 2'
    }
}
