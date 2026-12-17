package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.DOCX
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.PPTX
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.XLSX

class AssessmentReportSpec extends Specification {

    static final String ADX_TEXT = '''Hello Agile Coaches,

Team ADX (ADX Platform) requests the Agile maturity report.

Responses: 21 of 25 invited (84%)
Overall maturity: Defined (2.23/4)
Work satisfaction: 3.52/5

Category averages (0-4):
 - Value Delivery: 2.21 (Defined), I don't know 31%
 - Adaptability & Responsiveness to Change: 2.55 (Defined), I don't know 7%
 - Team Empowerment: 2.54 (Defined), I don't know 15%
 - Organizational & Leadership Support: 2.22 (Defined), I don't know 22%
 - Technical Excellence: 2.09 (Defined), I don't know 21%
 - Continuous Improvements: 1.79 (Just started), I don't know 21%

Strengths: Work progress synchronization; Estimates; Communication outside the team
Key gaps: Work in progress limits (1.29); Space for experiments (1.38); Increment review (1.50)

Metrics implementation: no metrics linked yet

Attached:
 - Agile maturity self-assessment - ADX team.xlsx (initially processed data)
 - ADX summary brief - DRAFT.docx (draft summary brief)
 - Agile maturity report - ADX - DRAFT.pptx (draft report)

Requested by: owner@bbh.com'''

    def "the documents are named as in the mockup after the team"() {
        given:
        def report = ReportSample.report()

        expect:
        report.fileName(XLSX) == 'Agile maturity self-assessment - ADX team.xlsx'
        report.fileName(DOCX) == 'ADX summary brief - DRAFT.docx'
        report.fileName(PPTX) == 'Agile maturity report - ADX - DRAFT.pptx'
        report.fileNames().keySet() as List == [XLSX, DOCX, PPTX]
    }

    def "characters a file name may not hold are replaced in the name of the team"() {
        expect:
        ReportSample.report(team: 'Pay/Ments: "Core" <EU>?').fileName(DOCX) ==
                'Pay-Ments- -Core- -EU-- summary brief - DRAFT.docx'
    }

    def "the e-mail to the coaches follows the mockup with ASCII punctuation"() {
        given:
        def report = ReportSample.report()

        expect:
        report.subject() == 'Agile maturity report request - ADX (21/25 responses, 84%)'
        report.text('owner@bbh.com', null) == ADX_TEXT
        report.text('owner@bbh.com', null).chars().allMatch { it < 128 }
    }

    def "the note of the team and the linked metrics are part of the e-mail"() {
        given:
        def report = ReportSample.report(metrics: ReportSample.METRICS)

        when:
        def text = report.text('lead@bbh.com', 'Please focus on testing')

        then:
        text.contains('\n\nMetrics implementation: \n - Code Review Time - implemented (current: 4.5 h); evidence: ' +
                'Review board, Jira\n - Lead Time - planned / in progress\n\nNote from the team: Please focus on ' +
                'testing\n\nAttached:\n')
        text.endsWith('\n\nRequested by: lead@bbh.com')
    }

    def "a team named as its product is named once"() {
        given:
        def report = ReportSample.report(team: 'Ledger', product: 'Ledger')

        expect:
        report.teamAndProduct() == 'Ledger'
        report.text('owner@bbh.com', null).startsWith('Hello Agile Coaches,\n\nTeam Ledger requests the Agile')
    }

    def "without invitations the response rate is not available and without a start there is no start day"() {
        given:
        def report = ReportSample.report(participation: Participation.NONE,
                assessment: ReportSample.assessment().withStartedAt(null))

        expect:
        report.responseRate() == 'n/a'
        report.subject() == 'Agile maturity report request - ADX (0/0 responses, n/a)'
        report.startedOn() == null
    }

    def "the day of the start is the day in UTC"() {
        expect:
        ReportSample.report().startedOn() == LocalDate.parse('2026-11-30')
    }

    def "an unknown label is shown as not available"() {
        expect:
        AssessmentReport.label(null) == 'n/a'
        AssessmentReport.label('Defined') == 'Defined'
        ReportSample.report(score: MaturityScore.of(AdxSample.questionnaire(), [])).overallLabel() == 'n/a'
    }

    def "the documents are told by their extension and carry their content type"() {
        expect:
        ReportDocument.kind('xlsx') == XLSX
        ReportDocument.kind('DOCX') == DOCX
        ReportDocument.kind('pptx') == PPTX
        ReportDocument.contentType(XLSX) == 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
        ReportDocument.contentType(DOCX) ==
                'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
        new ReportDocument(PPTX, 'deck.pptx', [1, 2] as byte[]).contentType() ==
                'application/vnd.openxmlformats-officedocument.presentationml.presentation'
    }

    def "a document is sent as an attachment with its name and content"() {
        given:
        byte[] content = [1, 2, 3]

        when:
        def attachment = new ReportDocument(XLSX, 'scores.xlsx', content).attachment()

        then:
        attachment.name() == 'scores.xlsx'
        attachment.content() == content
    }

    def "an unknown document is not found"() {
        when:
        ReportDocument.kind('pdf')

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == 'Document pdf does not exist'
    }
}
