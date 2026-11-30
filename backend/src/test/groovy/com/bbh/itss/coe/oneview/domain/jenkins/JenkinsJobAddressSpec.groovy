package com.bbh.itss.coe.oneview.domain.jenkins

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import spock.lang.Specification

class JenkinsJobAddressSpec extends Specification {

    def "the folder of a new job comes from the address of Jenkins, from the path, or from both"() {
        when:
        def folder = JenkinsJobAddress.ofFolder('jenkinsUrl', url, path)

        then:
        folder.jenkinsUrl() == 'https://jenkins.bbh.com'
        folder.names() == names
        folder.url() == address

        where:
        url                                       | path                  | names                | address
        'https://jenkins.bbh.com'                 | null                  | []                   | 'https://jenkins.bbh.com/'
        'https://jenkins.bbh.com/'                | ' '                   | []                   | 'https://jenkins.bbh.com/'
        'https://jenkins.bbh.com'                 | 'DevSecOps/PAY'       | ['DevSecOps', 'PAY'] | 'https://jenkins.bbh.com/job/DevSecOps/job/PAY/'
        'https://jenkins.bbh.com'                 | '/DevSecOps// PAY /'  | ['DevSecOps', 'PAY'] | 'https://jenkins.bbh.com/job/DevSecOps/job/PAY/'
        'https://jenkins.bbh.com/job/DevSecOps/'  | 'PAY'                 | ['DevSecOps', 'PAY'] | 'https://jenkins.bbh.com/job/DevSecOps/job/PAY/'
        'https://jenkins.bbh.com/job/A%20B?x=1#y' | null                  | ['A B']              | 'https://jenkins.bbh.com/job/A%20B/'
    }

    def "an address that is not one of a Jenkins is refused"() {
        when:
        JenkinsJobAddress.ofFolder('jenkinsUrl', url, null)

        then:
        def refused = thrown(InvalidRequestException)
        refused.problems*.field() == ['jenkinsUrl']
        refused.message == JenkinsJobAddress.NOT_A_JENKINS

        where:
        url << [null, '', 'jenkins.bbh.com', 'ftp://jenkins.bbh.com/', 'https://jenkins bbh.com/']
    }

    def "a job in a folder has an address that escapes its names and a path that shows them"() {
        when:
        def job = JenkinsJobAddress.ofFolder('jenkinsUrl', 'https://jenkins.bbh.com', 'My Team').child('payments api')

        then:
        job.url() == 'https://jenkins.bbh.com/job/My%20Team/job/payments%20api/'
        job.path() == 'My Team/payments api'
        JenkinsJobAddress.ofFolder('jenkinsUrl', job.url(), null) == job
    }
}
