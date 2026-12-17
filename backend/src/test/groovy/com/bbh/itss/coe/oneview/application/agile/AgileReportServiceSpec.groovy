package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.in.ReportRequestCommand
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentDocumentPort
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationDeliveryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory
import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion
import com.bbh.itss.coe.oneview.domain.agile.AnonymousResponse
import com.bbh.itss.coe.oneview.domain.agile.AssessmentReport
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStage
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus
import com.bbh.itss.coe.oneview.domain.agile.CategorySnapshot
import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.domain.agile.DocumentKind
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.MetricStatus
import com.bbh.itss.coe.oneview.domain.agile.MetricsSample
import com.bbh.itss.coe.oneview.domain.agile.NotificationAttachment
import com.bbh.itss.coe.oneview.domain.agile.NotificationMessage
import com.bbh.itss.coe.oneview.domain.agile.Participation
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant
import com.bbh.itss.coe.oneview.domain.agile.ReportUpload
import com.bbh.itss.coe.oneview.domain.agile.ResponseAnswer
import com.bbh.itss.coe.oneview.domain.agile.ResponseComment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

import static com.bbh.itss.coe.oneview.domain.agile.Delivery.RECORDED
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.ADMINISTRATOR
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.ASSIGNMENTS
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.COACH
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.DELIVERY
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.FUNDS
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.HEAD
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.LEDGER
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.OWNER
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.PROFILE
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.QUESTIONS
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.SETTINGS
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.STRANGER
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.TEAM
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.TEAM_LEAD
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.YES
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.UNDER_REVIEW
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.DOCX
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.PPTX
import static com.bbh.itss.coe.oneview.domain.agile.DocumentKind.XLSX
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REPORT_REQUEST
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REPORT_UPLOADED
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileReportServiceSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final LocalDate TODAY = LocalDate.parse('2026-12-16')
    static final byte[] PDF = '%PDF-1.7 final'.bytes
    static final List<String> FILE_NAMES = ['Agile maturity self-assessment - Ledger Squad team.xlsx',
                                            'Ledger Squad summary brief - DRAFT.docx',
                                            'Agile maturity report - Ledger Squad - DRAFT.pptx']
    static final String LEDGER_TEXT = '''Hello Agile Coaches,

Team Ledger Squad (Ledger) requests the Agile maturity report.

Responses: 3 of 3 invited (100%)
Overall maturity: Defined (2.25/4)
Work satisfaction: 3.67/5

Category averages (0-4):
 - Value Delivery: 2.50 (Defined), I don't know 0%
 - Team Empowerment: 2.00 (Defined), I don't know 67%
'''

    def store = new AssessmentStore()
    def shelf = new ReportShelf()
    List<AssessmentReport> rendered = []
    AssessmentDocumentPort documents = { DocumentKind kind, AssessmentReport report ->
        rendered << report
        ('document ' + kind).bytes
    } as AssessmentDocumentPort
    def metrics = new MetricBook()
    NotificationDeliveryPort delivery = Mock()
    AgileModelRepositoryPort model = Stub() {
        findCategories() >> [TEAM, DELIVERY]
        findQuestions() >> QUESTIONS
        findVariantsOfDepartment(3L) >> [new QuestionVariant(10L, 3L, 'Custody wording', null, [], 0L)]
    }
    AgileRepositoryPort repository = Stub() {
        loadSettings() >> Optional.of(SETTINGS)
        loadProfile(1L) >> Optional.of(PROFILE)
        loadProfile(2L) >> Optional.empty()
        loadDepartment(3L) >> Optional.of(new AgileDepartment(3L, 'IT Shared Services', 0L))
        loadDepartment(5L) >> Optional.empty()
    }
    AgileAccessRepositoryPort roles = Stub() {
        findAssignments() >> ASSIGNMENTS
        findAssignmentsOf(_) >> { String email -> ASSIGNMENTS.findAll { it.email() == email } }
        loadMatrix() >> PermissionMatrix.DEFAULT
    }
    ProductRepositoryPort products = Stub() {
        summaries() >> [LEDGER, FUNDS]
    }
    DepartmentRepositoryPort departments = Stub()
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC)
    def service = new AgileReportService(store, shelf, documents, metrics, metrics, store, model, repository,
            roles, store, products, departments, clock)
    def assessmentService = new AgileAssessmentService(store, store, model, repository, roles, store,
            products, departments, clock)
    def deliveries = new AgileDeliveryService(store, delivery, repository, roles, store, products, departments, clock)

    def setup() {
        delivery.deliver(*_) >> DeliveryReceipt.recorded()
    }

    def "the preview addresses the coach of the team with a copy to the owner and lists the drafts, without scores or analysis"() {
        given:
        def running = answered(assessment(IN_PROGRESS))

        when:
        def preview = service.preview(OWNER, running.id())

        then:
        preview.recipient() == 'ada@bbh.com'
        preview.copyTo() == 'owner@bbh.com'
        preview.subject() == 'Agile maturity report request - Ledger Squad (3/3 responses, 100%)'
        preview.participation() == new Participation(3, 3)
        preview.documents().keySet() as List == [XLSX, DOCX, PPTX]
        preview.documents().values() as List == FILE_NAMES
        rendered == []
        store.notifications == []
    }

    def "the metrics of the product are named by the catalogue and go into the request text and the three drafts"() {
        given:
        metrics.with(MetricsSample.cycleTime(), MetricsSample.reviewTime(), MetricsSample.leadTime(),
                MetricsSample.reviewTime(FUNDS.id()).withStatus(MetricStatus.PLANNED))
        def running = answered(assessment(IN_PROGRESS))

        when:
        def requested = service.requestReport(OWNER, running.id(), command(running))
        deliveries.deliver([requested.outgoing()])

        then:
        requested.outgoing().notification().body().contains('\nKey gaps: ')
        requested.outgoing().notification().body().contains('\n\nMetrics implementation: \n - Code Review Time - ' +
                'implemented (current: 4.5 h); evidence: Review board, Jira\n - Lead Time - planned / in ' +
                'progress\n\nAttached:\n')
        1 * delivery.deliver({ NotificationMessage message ->
            message.text().contains('\n - Code Review Time - implemented (current: 4.5 h); evidence: Review board, Jira')
        }, _) >> DeliveryReceipt.recorded()
        rendered.size() == 3
        rendered.every { it.metrics() == MetricsSample.CATALOGUE.summary([MetricsSample.cycleTime(),
                                                                          MetricsSample.reviewTime(),
                                                                          MetricsSample.leadTime()]) }
        rendered[0].metrics().groups() == [['Flow & Speed', '0 / 3', '1', 'Cycle Time'],
                                           ['Quality & Stability', '1 / 3', '1', 'Code Review Time'],
                                           ['Team Efficacy', '1 / 1', '0', 'Code Review Time']]
    }

    def "a product without linked metrics says so in the request text"() {
        given:
        metrics.with(MetricsSample.cycleTime())
        def running = answered(assessment(IN_PROGRESS))

        expect:
        service.requestReport(OWNER, running.id(), command(running)).outgoing().notification().body()
                .contains('\n\nMetrics implementation: no metrics linked yet\n\n')
    }

    def "without a coach of the team the preview addresses the coaches of the settings"() {
        given:
        def running = answered(assessment(IN_PROGRESS, FUNDS.id()))

        when:
        def preview = service.preview(ADMINISTRATOR, running.id())

        then:
        preview.recipient() == 'agilecoreteam@bbh.com'
        preview.subject() == 'Agile maturity report request - Fund Admin (3/3 responses, 100%)'
    }

    def "below the threshold neither the preview nor the request is given"() {
        given:
        def running = store.add(assessment(IN_PROGRESS))
        store.invite(running.id(), 'anna@bbh.com', TODAY)
        store.invite(running.id(), 'jan@bbh.com')

        when:
        service.preview(OWNER, running.id())

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'At least 70% participation is required to request a report.'

        when:
        service.requestReport(OWNER, running.id(), command(running))

        then:
        def again = thrown(IllegalStateException)
        again.message == 'At least 70% participation is required to request a report.'
        store.assessments[running.id()] == running
        store.notifications == []
        0 * delivery.deliver(*_)
    }

    def "fewer than three responses request no report, also at full participation"() {
        given:
        def running = store.add(assessment(IN_PROGRESS))
        store.invite(running.id(), 'anna@bbh.com', TODAY)
        store.invite(running.id(), 'jan@bbh.com', TODAY)

        when:
        service.preview(OWNER, running.id())

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'At least 3 responses are required to request a report, so that no single person\'s ' +
                'answers can be read.'

        when:
        service.requestReport(OWNER, running.id(), command(running))

        then:
        def again = thrown(IllegalStateException)
        again.message == conflict.message
        store.assessments[running.id()] == running
        store.notifications == []
    }

    def "requesting the report takes the snapshot, moves the stage and sends the three drafts to the coaches"() {
        given:
        def running = answered(assessment(IN_PROGRESS))

        when:
        def requested = service.requestReport(OWNER, running.id(), new ReportRequestCommand(' Coaches@BBH.com ',
                'owner@bbh.com; lead@bbh.com', null, ' Please look at testing ', running.version()))

        then:
        0 * delivery.deliver(*_)
        requested.outgoing().notification().delivery() == RECORDED
        requested.outgoing().notification().deliveryDetail() == DeliveryReceipt.PENDING

        when:
        def outcome = deliveries.deliver([requested.outgoing()])

        then:
        1 * delivery.deliver({ NotificationMessage message ->
            message.kind() == REPORT_REQUEST && message.to() == ['coaches@bbh.com'] &&
                    message.copyTo() == ['owner@bbh.com', 'lead@bbh.com']
        }, { List<NotificationAttachment> attachments ->
            attachments*.name() == FILE_NAMES &&
                    attachments.collect { new String(it.content()) } == ['document XLSX', 'document DOCX',
                                                                         'document PPTX']
        }) >> DeliveryReceipt.recorded()
        outcome.recorded() == 1
        store.notifications*.deliveryDetail() == [DeliveryReceipt.NOT_CONFIGURED]

        and:
        !requested.again()
        with(requested.assessment().assessment()) {
            stage() == REPORT_REQUESTED
            reportRequestedAt() == NOW
            reportRequestedBy() == 'owner@bbh.com'
            reportRecipient() == 'coaches@bbh.com'
            reportNote() == 'Please look at testing'
            snapshot() == new AssessmentSnapshot(3, 2.25d, 11 / 3d, [new CategorySnapshot(1L, 2.5d, 0d),
                                                                     new CategorySnapshot(2L, 2d, 2 / 3d)])
            version() == running.version() + 1
        }
        requested.assessment().status() == AssessmentStatus.REPORT_REQUESTED
        store.assessments[running.id()] == requested.assessment().assessment()

        and:
        with(requested.outgoing().notification()) {
            kind() == REPORT_REQUEST
            recipient() == 'coaches@bbh.com'
            copyTo() == 'owner@bbh.com; lead@bbh.com'
            subject() == 'Agile maturity report request - Ledger Squad (3/3 responses, 100%)'
            body().startsWith(LEDGER_TEXT)
            body().contains('\n\nNote from the team: Please look at testing\n\nAttached:\n - ' + FILE_NAMES[0])
            attachments() == [XLSX, DOCX, PPTX]
            createdBy() == 'owner@bbh.com'
            assessmentId() == running.id()
        }
        store.notifications*.id() == [requested.outgoing().notification().id()]
        rendered*.score()*.overall() == [2.25d] * 3
        rendered.every { it.texts() }
    }

    def "the report request locks the assessment before it reads the participation and the responses of the snapshot"() {
        given:
        def running = answered(assessment(IN_PROGRESS))
        store.calls.clear()

        when:
        service.requestReport(OWNER, running.id(), new ReportRequestCommand('coaches@bbh.com', null, null, null,
                running.version()))

        then:
        def locked = store.calls.indexOf("lock assessment ${running.id()}".toString())
        locked == 0
        !store.calls.contains("load assessment ${running.id()}".toString())
        locked < store.calls.indexOf("count participation of [${running.id()}]".toString())
        locked < store.calls.indexOf("find responses of assessment ${running.id()}".toString())
    }

    def "a subject the person wrote replaces the one of the mockup"() {
        given:
        def running = answered(assessment(IN_PROGRESS))

        when:
        def requested = service.requestReport(OWNER, running.id(), new ReportRequestCommand('coaches@bbh.com', null,
                'Ledger report, please', null, running.version()))

        then:
        requested.outgoing().notification().subject() == 'Ledger report, please'
        requested.outgoing().notification().copyTo() == null
    }

    def "asking again in stage #stage sends the same package without a new snapshot"() {
        given:
        def snapshot = new AssessmentSnapshot(2, 3.1d, 4.5d, [new CategorySnapshot(1L, 3.5d, 0d),
                                                              new CategorySnapshot(2L, 2.7d, 0.5d)])
        def asked = answered(assessment(stage).withSnapshot(snapshot).withReportRecipient('coaches@bbh.com')
                .withReportRequestedAt(NOW.minusSeconds(3600)))

        when:
        def again = service.requestReport(OWNER, asked.id(), new ReportRequestCommand('other@bbh.com', null, null,
                'Reminder', asked.version()))

        then:
        again.again()
        again.assessment().assessment() == asked
        store.assessments[asked.id()] == asked
        again.outgoing().notification().recipient() == 'other@bbh.com'
        again.outgoing().notification().attachments() == [XLSX, DOCX, PPTX]
        again.outgoing().notification().body().contains('Overall maturity: Maturing (3.10/4)\nWork satisfaction: 4.50/5')
        again.outgoing().notification().body().contains(' - Value Delivery: 3.50 (Maturing), I don\'t know 0%')
        rendered.every { it.score().overall() == 3.1d && it.score().responses() == 2 && it.texts() }

        where:
        stage << [REPORT_REQUESTED, UNDER_REVIEW]
    }

    def "asking again after a category was switched off sends the categories of the snapshot, as a download shows them"() {
        given:
        AgileModelRepositoryPort changed = Stub() {
            findCategories() >> [TEAM, switchedOff(DELIVERY)]
            findQuestions() >> QUESTIONS
        }
        def later = new AgileReportService(store, shelf, documents, metrics, metrics, store, changed, repository,
                roles, store, products, departments, clock)
        def snapshot = new AssessmentSnapshot(3, 3.1d, 4.5d, [new CategorySnapshot(1L, 3.5d, 0d),
                                                              new CategorySnapshot(2L, 2.7d, 0.5d)])
        def asked = answered(assessment(UNDER_REVIEW).withSnapshot(snapshot).withReportRecipient('coaches@bbh.com')
                .withReportRequestedAt(NOW.minusSeconds(3600)))

        when:
        def again = later.requestReport(OWNER, asked.id(), new ReportRequestCommand('other@bbh.com', null, null,
                null, asked.version()))
        later.document(COACH, asked.id(), XLSX)

        then:
        again.outgoing().notification().body().contains(' - Value Delivery: 3.50 (Maturing), I don\'t know 0%')
        rendered.size() == 4
        rendered.every { it.score().categories()*.category()*.id() == [1L, 2L] }
        rendered.every { it.score().categories()*.average() == [3.5d, 2.7d] }
        rendered.collect { report -> report.score().categories().collect { it.questions()*.question()*.id() } }
                .unique().size() == 1
    }

    def "the drafts of the first request are scored like every later download of them"() {
        given:
        AgileModelRepositoryPort changed = Stub() {
            findCategories() >> [TEAM, DELIVERY]
            findQuestions() >> [QUESTIONS[0], switchedOff(QUESTIONS[1]), QUESTIONS[2]]
        }
        def later = new AgileReportService(store, shelf, documents, metrics, metrics, store, changed, repository,
                roles, store, products, departments, clock)
        def running = answered(assessment(IN_PROGRESS))

        when:
        later.requestReport(OWNER, running.id(), command(running))
        later.document(COACH, running.id(), XLSX)

        then:
        rendered.size() == 4
        rendered.collect { report -> report.score().categories().collect { it.questions()*.question()*.id() } }
                .unique().size() == 1
        rendered.collect { it.score().categories()*.average() }.unique().size() == 1
        rendered.collect { it.score().overall() }.unique().size() == 1
    }

    def "a request with a wrong address changes nothing"() {
        given:
        def running = answered(assessment(IN_PROGRESS))

        when:
        service.requestReport(OWNER, running.id(), new ReportRequestCommand(' ', 'nobody', null, null,
                running.version()))

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('recipient', 'enter the e-mail address of the agile coaches'),
                               new FieldProblem('copyTo', 'nobody is not an e-mail address such as name@bbh.com')]
        store.assessments[running.id()] == running
        store.notifications == []
    }

    def "a request with an old version is the usual conflict"() {
        given:
        def running = answered(assessment(IN_PROGRESS))

        when:
        service.requestReport(OWNER, running.id(), new ReportRequestCommand('coaches@bbh.com', null, null, null,
                running.version() - 1))

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == STALE_VERSION
        store.notifications == []
    }

    def "the report is requested only by those with the permission, not by #who.email"() {
        given:
        def running = answered(assessment(IN_PROGRESS))

        when:
        service.requestReport(who, running.id(), command(running))

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == message

        where:
        who       || message
        TEAM_LEAD || 'You need the permission Request report for Ledger.'
        COACH     || 'You need the permission Request report for Ledger.'
        HEAD      || 'You need the permission Request report for Ledger.'
        STRANGER  || 'You do not have access to this product. You need the permission Request report.'
    }

    def "the drafts are downloaded once the results are visible, from the recorded snapshot"() {
        given:
        def snapshot = new AssessmentSnapshot(2, 3.1d, 4.5d, [new CategorySnapshot(1L, 3.5d, 0d)])
        def asked = answered(assessment(UNDER_REVIEW).withSnapshot(snapshot))

        when:
        def document = service.document(who, asked.id(), PPTX)

        then:
        document.kind() == PPTX
        document.fileName() == 'Agile maturity report - Ledger Squad - DRAFT.pptx'
        document.content() == 'document PPTX'.bytes
        rendered*.score()*.overall() == [3.1d]
        rendered[0].score().categories()[0].average() == 3.5d
        rendered[0].score().categories()*.category()*.id() == [1L]
        rendered[0].texts() == texts

        where:
        who   | texts
        OWNER | false
        COACH | true
        HEAD  | false
    }

    def "the drafts stay hidden while the questionnaire is open, whatever the participation, and from people without a reason to read them"() {
        given:
        def running = store.add(assessment(IN_PROGRESS))
        store.invite(running.id(), 'anna@bbh.com', TODAY)
        store.invite(running.id(), 'jan@bbh.com')
        def answeredOne = answered(assessment(IN_PROGRESS))

        when:
        service.document(OWNER, running.id(), XLSX)

        then:
        def hidden = thrown(IllegalStateException)
        hidden.message == MaturityAssessment.RESULTS_HIDDEN

        when:
        service.document(COACH, answeredOne.id(), XLSX)

        then:
        def reached = thrown(IllegalStateException)
        reached.message == MaturityAssessment.RESULTS_HIDDEN
        rendered == []

        when:
        service.document(TEAM_LEAD, answeredOne.id(), XLSX)

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You need the permission Request report, Review assessment or View reports for Ledger.'
    }

    def "a coach takes the requested report into review"() {
        given:
        def asked = answered(assessment(REPORT_REQUESTED))

        when:
        def reviewed = service.review(COACH, asked.id(), asked.version())

        then:
        reviewed.assessment().stage() == UNDER_REVIEW
        reviewed.assessment().reviewer() == 'coach@bbh.com'
        reviewed.assessment().reviewStartedAt() == NOW
        reviewed.status() == AssessmentStatus.UNDER_REVIEW
        store.assessments[asked.id()] == reviewed.assessment()
    }

    def "the review is for coaches and only of a requested report"() {
        given:
        def asked = answered(assessment(REPORT_REQUESTED))
        def running = answered(assessment(IN_PROGRESS))

        when:
        service.review(OWNER, asked.id(), asked.version())

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You need the permission Review assessment for Ledger.'

        when:
        service.review(COACH, running.id(), running.version())

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'Only an assessment whose report was requested is taken into review; this one is in ' +
                'progress.'
    }

    def "the first final report completes the assessment and the owner hears about it"() {
        given:
        def reviewed = answered(assessment(UNDER_REVIEW).withReviewer('coach@bbh.com'))

        when:
        def uploaded = service.upload(COACH, reviewed.id(), new ReportUpload('Final report.pdf', PDF, 'Agreed'))

        then:
        uploaded.completed()
        with(uploaded.report()) {
            id() != null
            assessmentId() == reviewed.id()
            fileName() == 'Final report.pdf'
            contentType() == 'application/pdf'
            size() == PDF.length
            note() == 'Agreed'
            uploadedBy() == 'coach@bbh.com'
            uploadedAt() == NOW
        }
        shelf.contents[uploaded.report().id()] == PDF
        with(store.assessments[reviewed.id()]) {
            stage() == COMPLETED
            completedAt() == NOW
            validUntil() == TODAY.plusMonths(6)
            reviewer() == 'coach@bbh.com'
        }
        with(store.notifications.last()) {
            kind() == REPORT_UPLOADED
            recipient() == 'owner@bbh.com'
            subject() == 'Final report: Agile maturity self-assessment - Ledger Squad'
            body().contains('The assessment is completed; the next assessment is due on 16 Jun 2027.')
            attachments() == []
        }
    }

    def "a later final report adds a version and leaves the completion as it was"() {
        given:
        def completed = answered(assessment(COMPLETED).withCompletedAt(NOW.minusSeconds(86_400))
                .withValidUntil(TODAY.plusMonths(5)))

        when:
        def uploaded = service.upload(COACH, completed.id(), new ReportUpload('Final report v2.pdf', PDF, null))

        then:
        !uploaded.completed()
        store.assessments[completed.id()] == completed
        store.notifications.last().subject() == 'New version of the final report: Agile maturity self-assessment - ' +
                'Ledger Squad'
        service.reports(HEAD, completed.id()) == [uploaded.report()]
    }

    def "a final report waits for the report request and a wrong file is refused before anything is stored"() {
        given:
        def running = answered(assessment(IN_PROGRESS))
        def asked = answered(assessment(REPORT_REQUESTED))

        when:
        service.upload(COACH, running.id(), new ReportUpload('Final report.pdf', PDF, null))

        then:
        def conflict = thrown(IllegalStateException)
        conflict.message == 'A final report is uploaded once the report was requested; this assessment is in progress.'

        when:
        service.upload(COACH, asked.id(), new ReportUpload('Final report.txt', PDF, null))

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('file', 'upload a PDF, PPTX, DOCX or XLSX file')]
        shelf.reports.isEmpty()
        store.assessments[asked.id()] == asked
        store.notifications == []
    }

    def "final reports are uploaded by coaches only"() {
        given:
        def asked = answered(assessment(REPORT_REQUESTED))

        when:
        service.upload(OWNER, asked.id(), new ReportUpload('Final report.pdf', PDF, null))

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You need the permission Review assessment for Ledger.'
        shelf.reports.isEmpty()
    }

    def "without an owner nobody is told about the final report"() {
        given:
        def asked = answered(assessment(REPORT_REQUESTED).withOwnerEmail(null))

        when:
        def uploaded = service.upload(COACH, asked.id(), new ReportUpload('Final report.pdf', PDF, null))

        then:
        uploaded.completed()
        store.notifications == []
    }

    def "the final reports are listed newest first and read by those who may view reports"() {
        given:
        def asked = answered(assessment(REPORT_REQUESTED))
        def first = service.upload(COACH, asked.id(), new ReportUpload('Final report.pdf', PDF, null)).report()
        clock = Clock.fixed(NOW.plusSeconds(60), ZoneOffset.UTC)
        def later = new AgileReportService(store, shelf, documents, metrics, metrics, store, model,
                repository, roles, store, products, departments, clock)
        def second = later.upload(COACH, asked.id(), new ReportUpload('Final report v2.pdf', PDF, null)).report()

        expect:
        service.reports(HEAD, asked.id()) == [second, first]
        service.content(OWNER, first.id()).report() == first
        service.content(OWNER, first.id()).content() == PDF
    }

    def "final reports are not shown to people who may not view reports and unknown ones are not found"() {
        given:
        def asked = answered(assessment(REPORT_REQUESTED))
        def report = service.upload(COACH, asked.id(), new ReportUpload('Final report.pdf', PDF, null)).report()

        when:
        service.reports(TEAM_LEAD, asked.id())

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == 'You need the permission View reports for Ledger.'

        when:
        service.content(TEAM_LEAD, report.id())

        then:
        def deniedContent = thrown(AccessDeniedException)
        deniedContent.message == 'You need the permission View reports for Ledger.'

        when:
        service.content(OWNER, 999L)

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == 'Report 999 does not exist'
    }

    def "once the report is requested the results read the snapshot and the next assessment compares with it"() {
        given:
        def running = answered(assessment(IN_PROGRESS))
        def requested = service.requestReport(OWNER, running.id(), command(running)).assessment().assessment()
        respond(running.id(), 3L, [0, 0, 0], 1)

        when:
        def results = assessmentService.results(OWNER, running.id())

        then:
        results.score().responses() == 3
        results.score().overall() == 2.25d
        results.score().satisfaction() == 11 / 3d
        results.score().categories()*.average() == [2.5d, 2.0d]

        when:
        def next = answered(assessment(REPORT_REQUESTED).withRequestedAt(NOW.plusSeconds(60)))
        def compared = assessmentService.results(OWNER, next.id())

        then:
        compared.previous() == store.assessments[requested.id()]
        compared.previous().snapshot().average(1L) == 2.5d
    }

    private MaturityAssessment answered(MaturityAssessment assessment) {
        def stored = store.add(assessment)
        store.invite(stored.id(), "anna${stored.id()}@bbh.com", TODAY)
        store.invite(stored.id(), "jan${stored.id()}@bbh.com", TODAY)
        store.invite(stored.id(), "eva${stored.id()}@bbh.com", TODAY)
        respond(stored.id(), stored.id() * 10 + 1, [2, 3, null], 4)
        respond(stored.id(), stored.id() * 10 + 2, [4, 1, 2], 3)
        respond(stored.id(), stored.id() * 10 + 3, [3, 2, null], 4)
        stored
    }

    private void respond(long assessmentId, long id, List<Integer> levels, int satisfaction) {
        store.saveResponse(new AnonymousResponse(id, assessmentId, ['Developer'], null, YES, YES, YES, null,
                satisfaction, 'Nothing',
                [new ResponseAnswer(10L, levels[0]), new ResponseAnswer(11L, levels[1]),
                 new ResponseAnswer(20L, levels[2])],
                [new ResponseComment(1L, 'Clear goals')]))
    }

    private static AgileCategory switchedOff(AgileCategory category) {
        new AgileCategory(category.id(), category.code(), category.name(), category.description(),
                category.position(), false, category.version())
    }

    private static AgileQuestion switchedOff(AgileQuestion question) {
        new AgileQuestion(question.id(), question.categoryId(), question.code(), question.title(),
                question.shortTitle(), question.help(), question.levels(), question.recommendation(),
                question.teamControlled(), question.position(), false, question.version())
    }

    private static ReportRequestCommand command(MaturityAssessment assessment) {
        new ReportRequestCommand('coaches@bbh.com', null, null, null, assessment.version())
    }

    private static MaturityAssessment assessment(AssessmentStage stage, long productId = LEDGER.id()) {
        MaturityAssessment.request(productId, 'requester@bbh.com', null, 70, NOW.minusSeconds(60))
                .withStage(stage)
                .withStartedAt(NOW.minusSeconds(30))
                .withOwnerEmail('owner@bbh.com')
                .withDueOn(TODAY.plusDays(10))
    }
}
