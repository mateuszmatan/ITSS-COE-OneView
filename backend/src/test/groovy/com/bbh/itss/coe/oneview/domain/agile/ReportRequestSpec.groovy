package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REPORT_REQUEST
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REPORT_UPLOADED

class ReportRequestSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')

    def "a request goes to the coaches with copies to everybody listed, trimmed and lower case"() {
        when:
        def request = ReportRequest.of(' Coaches@BBH.com ', 'Owner@bbh.com; lead@bbh.com, owner@bbh.com\n anna@bbh.com',
                '  ', '  Please look at testing  ')

        then:
        request.recipient() == 'coaches@bbh.com'
        request.to() == ['coaches@bbh.com']
        request.copyTo() == ['owner@bbh.com', 'lead@bbh.com', 'anna@bbh.com']
        request.subject() == null
        request.note() == 'Please look at testing'
    }

    def "a request without copies has none"() {
        expect:
        ReportRequest.of('coaches@bbh.com', copyTo, 'Report please', null).copyTo() == []

        where:
        copyTo << [null, '', ' ; , ']
    }

    def "a missing recipient, wrong copies and texts that are too long are refused together"() {
        when:
        ReportRequest.of(recipient, 'owner@bbh.com; not-an-address, lead@', 'x' * 501, 'y' * 2001)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [first,
                               new FieldProblem('copyTo', 'not-an-address is not an e-mail address such as name@bbh.com'),
                               new FieldProblem('copyTo', 'lead@ is not an e-mail address such as name@bbh.com'),
                               new FieldProblem('subject', 'is too long: it may take at most 500 bytes'),
                               new FieldProblem('note', 'is too long: it may take at most 2000 bytes')]

        where:
        recipient   || first
        '   '       || new FieldProblem('recipient', 'enter the e-mail address of the agile coaches')
        'coaches'   || new FieldProblem('recipient', 'must be an e-mail address such as name@bbh.com')
    }

    def "copies that would not fit in the stored notification are refused"() {
        given:
        def copies = (1..200).collect { "person.number$it@bbh.com" }.join('; ')

        when:
        ReportRequest.of('coaches@bbh.com', copies, null, null)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('copyTo', 'is too long: it may take at most 2000 bytes')]
    }

    def "the request message goes to the coaches with the copies, the subject and the text given"() {
        given:
        def request = ReportRequest.of('coaches@bbh.com', 'owner@bbh.com', null, null)

        when:
        def message = ReportMessages.reportRequest(request, 'Subject', 'Text')

        then:
        message == new NotificationMessage(REPORT_REQUEST, ['coaches@bbh.com'], ['owner@bbh.com'], 'Subject', 'Text')
    }

    def "the owner hears about the first final report and that the assessment is completed"() {
        given:
        def report = new UploadedReport(4L, 1L, 'Final report.pdf', 'application/pdf', 1024, 'Agreed with the team',
                'coach@bbh.com', NOW)
        def completed = MaturityAssessmentSpec.assessment(stage: AssessmentStage.COMPLETED,
                validUntil: LocalDate.parse('2027-12-16'))

        when:
        def message = ReportMessages.reportUploaded('Ledger Squad', 'Ledger', report, completed, true, 'owner@bbh.com')

        then:
        message.kind() == REPORT_UPLOADED
        message.to() == ['owner@bbh.com']
        message.copyTo() == []
        message.subject() == 'Final report: Agile maturity self-assessment - Ledger Squad'
        message.text() == 'Hi,\n\ncoach@bbh.com uploaded the final Agile maturity report of Ledger (team Ledger ' +
                'Squad): Final report.pdf.\n\nThe assessment is completed; the next assessment is due on 16 Dec 2027.' +
                '\n\nNote: Agreed with the team\n\nOpen the product in Agile COE and choose "Reports" to read it.'
    }

    def "a later version is announced as a new version without the completion"() {
        given:
        def report = new UploadedReport(5L, 1L, 'Final report v2.pptx', ReportDocument.PPTX, 2048, null,
                'coach@bbh.com', NOW)
        def completed = MaturityAssessmentSpec.assessment(stage: AssessmentStage.COMPLETED,
                validUntil: LocalDate.parse('2027-12-16'))

        when:
        def message = ReportMessages.reportUploaded('Ledger', 'Ledger', report, completed, false, 'owner@bbh.com')

        then:
        message.subject() == 'New version of the final report: Agile maturity self-assessment - Ledger'
        message.text() == 'Hi,\n\ncoach@bbh.com uploaded a new version of the final Agile maturity report of ' +
                'Ledger: Final report v2.pptx.\n\nOpen the product in Agile COE and choose "Reports" to read it.'
    }
}
