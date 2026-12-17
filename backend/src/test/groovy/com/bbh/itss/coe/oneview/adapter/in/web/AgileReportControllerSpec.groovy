package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.VersionRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileReportController.ReportRequestBody
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionLogUseCase
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAssessmentUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDeliveryUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileReportUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentSubject
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentView
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportRequestCommand
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportRequestPreview
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportRequested
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportUploaded
import com.bbh.itss.coe.oneview.domain.agile.AgileNotification
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus
import com.bbh.itss.coe.oneview.domain.agile.Delivery
import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.domain.agile.MaturityAnalysis
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.NotificationKind
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification
import com.bbh.itss.coe.oneview.domain.agile.Participation
import com.bbh.itss.coe.oneview.domain.agile.ReportContent
import com.bbh.itss.coe.oneview.domain.agile.ReportDocument
import com.bbh.itss.coe.oneview.domain.agile.ReportSample
import com.bbh.itss.coe.oneview.domain.agile.ReportUpload
import com.bbh.itss.coe.oneview.domain.agile.UploadedReport
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import groovy.json.JsonSlurper
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockMultipartFile
import org.springframework.web.bind.annotation.ResponseStatus
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.Instant

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.UNDER_REVIEW
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.DOCX
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.PPTX
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.XLSX

class AgileReportControllerSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final AssessmentSubject RUNNING = new AssessmentSubject(7L, 1L, 'Ledger', 3L)
    static final MaturityAssessment STARTED = MaturityAssessment.request(1L, 'owner@bbh.com', null, 70, NOW)
            .withId(7L).withStage(IN_PROGRESS).withOwnerEmail('owner@bbh.com').withVersion(2L)
    static final UploadedReport REPORT = new UploadedReport(40L, 7L, 'Final report.pdf', 'application/pdf', 14,
            'Agreed', 'coach@bbh.com', NOW)
    static final byte[] PDF = '%PDF-1.7 final'.bytes

    static final OutgoingNotification OUTGOING = new OutgoingNotification(null, null, [])

    AgileReportUseCase reports = Mock()
    AgileAssessmentUseCase assessments = Mock()
    ActionLogUseCase actionLog = Mock()
    AgileDeliveryUseCase deliveries = Mock() {
        deliver(_) >> { arguments -> new DeliveryOutcome(arguments[0].collect { DeliveryReceipt.sent() }) }
    }
    UserProfile user = UserProfile.defaultAdmin()
    CurrentUserProvider users = Stub() {
        getCurrentUser() >> user
    }
    def request = new MockHttpServletRequest()
    def controller = new AgileReportController(reports, assessments, new AgileViewer(users, request),
            new ActionRecorder(actionLog, users), deliveries)

    def "the preview answers with the addresses, the subject, the participation and the names of the drafts, never scores or analysis"() {
        given:
        def report = ReportSample.report()
        reports.preview(ADMINISTRATOR, 7L) >> new ReportRequestPreview('ada@bbh.com', 'owner@bbh.com',
                report.subject(), new Participation(25, 21), report.fileNames())

        when:
        def answer = json(controller.preview(7L))

        then:
        answer.keySet() == ['recipient', 'copyTo', 'subject', 'invited', 'responded', 'participationRate',
                            'documents'] as Set
        answer.recipient == 'ada@bbh.com'
        answer.copyTo == 'owner@bbh.com'
        answer.subject == 'Agile maturity report request - ADX (21/25 responses, 84%)'
        answer.invited == 25
        answer.responded == 21
        answer.participationRate == 84.0
        answer.documents == [[kind: 'XLSX', fileName: 'Agile maturity self-assessment - ADX team.xlsx'],
                             [kind: 'DOCX', fileName: 'ADX summary brief - DRAFT.docx'],
                             [kind: 'PPTX', fileName: 'Agile maturity report - ADX - DRAFT.pptx']]
    }

    def "a report request is passed on, answered with the assessment and recorded with the recipient"() {
        given:
        request.addHeader('X-OneView-View-As', 'owner@bbh.com')
        def owner = new Viewer('owner@bbh.com', 'owner@bbh.com', false)

        when:
        def answer = controller.requestReport(7L, new ReportRequestBody('coaches@bbh.com', 'lead@bbh.com', 'Subject',
                'Note', 2L))

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * reports.requestReport(owner, 7L, new ReportRequestCommand('coaches@bbh.com', 'lead@bbh.com', 'Subject',
                'Note', 2L)) >> requested(again)

        then:
        1 * deliveries.deliver([requested(again).outgoing()]) >> new DeliveryOutcome([receipt])

        then:
        1 * actionLog.record(record('REQUEST_AGILE_REPORT', 'AGILE_ASSESSMENT').done(details))
        answer.assessment().stage() == REPORT_REQUESTED
        answer.assessment().status() == AssessmentStatus.REPORT_REQUESTED
        answer.assessment().version() == 3L
        json(answer).version == 3
        json(answer).delivery == delivery

        where:
        again | receipt                                     || details                                                                                                        | delivery
        false | DeliveryReceipt.sent()                      || 'Requested the report in Agile COE from coaches@bbh.com; 1 notification sent'                                  | [sent: 1, recorded: 0, failed: 0, detail: null]
        false | DeliveryReceipt.failed('Not sent: timeout') || 'Requested the report in Agile COE from coaches@bbh.com; 1 notification not delivered: Not sent: timeout'      | [sent: 0, recorded: 0, failed: 1, detail: 'Not sent: timeout']
        true  | DeliveryReceipt.sent()                      || 'Sent the report request again in Agile COE from coaches@bbh.com'                                             | [sent: 1, recorded: 0, failed: 0, detail: null]
        true  | DeliveryReceipt.recorded()                  || 'Recorded the report request again in Agile COE from coaches@bbh.com; 1 notification recorded, not sent because no delivery address is configured' | [sent: 0, recorded: 1, failed: 0, detail: null]
    }

    def "a refused report request is recorded as failed"() {
        when:
        controller.requestReport(7L, new ReportRequestBody(null, null, null, null, 2L))

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * reports.requestReport(*_) >> { throw new IllegalStateException(message) }
        1 * actionLog.record(record('REQUEST_AGILE_REPORT', 'AGILE_ASSESSMENT').failed(message))
        thrown(IllegalStateException)

        where:
        message = 'At least 70% participation is required to request a report.'
    }

    def "a draft is downloaded as an attachment with its name and content type: #kind"() {
        given:
        reports.document(ADMINISTRATOR, 7L, kind) >> new ReportDocument(kind, name, [1, 2, 3] as byte[])

        when:
        def answer = controller.document(7L, path)

        then:
        answer.statusCode == HttpStatus.OK
        answer.headers.getFirst(HttpHeaders.CONTENT_TYPE) == ReportDocument.contentType(kind)
        answer.headers.getContentDisposition().type == 'attachment'
        answer.headers.getContentDisposition().filename == name
        answer.headers.getFirst(HttpHeaders.CONTENT_DISPOSITION).contains("filename*=UTF-8''")
        answer.headers.contentLength == 3
        answer.body == [1, 2, 3] as byte[]

        where:
        path   | kind || name
        'xlsx' | XLSX || 'Agile maturity self-assessment - Ledger Squad team.xlsx'
        'DOCX' | DOCX || 'Ledger Squad summary brief - DRAFT.docx'
        'pptx' | PPTX || 'Agile maturity report - Ledger Squad - DRAFT.pptx'
    }

    def "an unknown kind of document is not found"() {
        when:
        controller.document(7L, 'pdf')

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == 'Document pdf does not exist'
        0 * reports._
    }

    def "the review passes the version on and is recorded"() {
        when:
        def answer = controller.review(7L, body)

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * reports.review(ADMINISTRATOR, 7L, version) >> view(STARTED.withStage(UNDER_REVIEW)
                .withReviewer('coach@bbh.com').withVersion(3L), AssessmentStatus.UNDER_REVIEW)
        1 * actionLog.record(record('REVIEW_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT')
                .done('Took the assessment into review in Agile COE'))
        answer.stage() == UNDER_REVIEW
        answer.reviewer() == 'coach@bbh.com'

        where:
        body                   || version
        new VersionRequest(2L) || 2L
        null                   || null
    }

    def "an upload passes the file on, answers 201 with the stored report and is recorded"() {
        given:
        def file = new MockMultipartFile('file', 'Final report.pdf', 'application/pdf', PDF)

        when:
        def answer = json(controller.upload(7L, file, 'Agreed'))

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * reports.upload(ADMINISTRATOR, 7L, { ReportUpload upload ->
            upload.fileName() == 'Final report.pdf' && upload.content() == PDF && upload.note() == 'Agreed'
        }) >> new ReportUploaded(REPORT, completed, outgoing)
        1 * actionLog.record(record('UPLOAD_AGILE_REPORT', 'AGILE_REPORT').done(details))
        answer == [id        : 40, assessmentId: 7, fileName: 'Final report.pdf', contentType: 'application/pdf',
                   size      : 14, note: 'Agreed', uploadedBy: 'coach@bbh.com', uploadedAt: '2026-12-16T10:00:00Z']
        created('upload')

        where:
        completed | outgoing   || details
        true      | [OUTGOING] || 'Uploaded the final report Final report.pdf in Agile COE; the assessment is completed; 1 notification sent'
        false     | []         || 'Uploaded the final report Final report.pdf in Agile COE as a new version'
    }

    def "an upload without a file is passed on so that the service names the missing file"() {
        when:
        controller.upload(7L, null, null)

        then:
        1 * assessments.subjectOfAssessment(7L) >> RUNNING
        1 * reports.upload(ADMINISTRATOR, 7L, { ReportUpload upload -> upload.fileName() == null &&
                upload.content() == null }) >> { throw new AccessDeniedException('You need the permission Review ' +
                'assessment for Ledger.') }
        1 * actionLog.record(record('UPLOAD_AGILE_REPORT', 'AGILE_REPORT')
                .failed('You need the permission Review assessment for Ledger.'))
        thrown(AccessDeniedException)
    }

    def "the final reports are listed and read with their stored name and type"() {
        given:
        reports.reports(ADMINISTRATOR, 7L) >> [REPORT]
        reports.content(ADMINISTRATOR, 40L) >> new ReportContent(REPORT, PDF)

        when:
        def listed = json(controller.reports(7L))
        def content = controller.content(40L)

        then:
        listed*.fileName == ['Final report.pdf']
        listed[0].id == 40
        content.headers.getFirst(HttpHeaders.CONTENT_TYPE) == 'application/pdf'
        content.headers.getContentDisposition().filename == 'Final report.pdf'
        content.body == PDF
    }

    private static ReportRequested requested(boolean again) {
        def notification = new AgileNotification(90L, 1L, 7L, NotificationKind.REPORT_REQUEST, 'coaches@bbh.com',
                'lead@bbh.com', 'Subject', 'Text', [XLSX, DOCX, PPTX], Delivery.RECORDED, DeliveryReceipt.PENDING, NOW,
                'owner@bbh.com')
        new ReportRequested(view(STARTED.withStage(REPORT_REQUESTED).withVersion(3L),
                AssessmentStatus.REPORT_REQUESTED), again, new OutgoingNotification(notification, null, []))
    }

    private static AssessmentView view(MaturityAssessment assessment, AssessmentStatus status) {
        new AssessmentView(assessment, status, new Participation(3, 3), true, 2.5d, 3.5d, 0)
    }

    private ActionRecord record(String type, String resource) {
        ActionRecord.of(type, resource, 'Ledger', 3L).withProductId(1L).withUser(user)
    }

    private static boolean created(String method) {
        AgileReportController.methods.find { it.name == method }.getAnnotation(ResponseStatus).value() ==
                HttpStatus.CREATED
    }

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
