package com.bbh.itss.coe.oneview.regression

import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome
import com.bbh.itss.coe.oneview.support.OneViewClient
import com.bbh.itss.coe.oneview.support.OneViewSpecification
import groovy.transform.Canonical
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFTextShape
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.xwpf.usermodel.XWPFDocument

import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.LocalDate
import java.time.ZoneOffset

import static com.bbh.itss.coe.oneview.support.ApiJson.product
import static com.bbh.itss.coe.oneview.support.ApiJson.service
import static java.net.http.HttpClient.Builder.NO_PROXY
import static java.nio.charset.StandardCharsets.UTF_8
import static java.time.Duration.ofSeconds

class AgileReportRegressionSpec extends OneViewSpecification {

    static final String VIEW_AS = 'X-OneView-View-As'
    static final String LINK = '/agile/questionnaire/'
    static final String NOT_SENT = DeliveryOutcome.NOT_SENT
    static final String BELOW = 'At least 70% participation is required to request a report.'
    static final String HIDDEN = 'Results are shown once the report is requested. Requesting the report closes ' +
            'the questionnaire, so nobody can work out one person\'s answers from changes in the results.'
    static final String STALE = 'The record was changed by someone else in the meantime. Reload it and apply your change again.'
    static final String DRAFT = 'DRAFT - generated automatically, needs coach review'
    static final String XLSX = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
    static final String DOCX = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
    static final String PPTX = 'application/vnd.openxmlformats-officedocument.presentationml.presentation'
    static final List<String> REPORT = ['id', 'assessmentId', 'fileName', 'contentType', 'size', 'note',
                                        'uploadedBy', 'uploadedAt']
    static final byte[] PDF = '%PDF-1.7\n1 0 obj << /Type /Catalog >> endobj\n%%EOF\n'.getBytes(UTF_8)
    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(ofSeconds(5)).proxy(NO_PROXY).build()

    Map department
    Map ledger
    String owner
    String coach
    String lead
    List<Map> roles = []

    def setup() {
        department = api.post('/api/departments', [name: "Reports ${uniqueCode()}".toString()]).json as Map
        def code = uniqueCode('RPT')
        ledger = createProduct(product(code: code, name: "Ledger $code", departmentId: department.id,
                services: [service(name: 'api')]))
        def team = api.put("/api/agile/applications/$ledger.id", [enabled: true, teamName: 'Ledger Squad',
                framework: 'SCRUM', coach: 'Ewa Coach', coachEmail: 'ewa.coach@bbh.com', version: null])
        assert team.status == 200: team
        owner = person('owner')
        coach = person('coach')
        lead = person('lead')
        roles << assign(email: owner, role: 'SYSTEM_OWNER', productId: ledger.id)
        roles << assign(email: coach, role: 'AGILE_COACH', departmentId: department.id)
        roles << assign(email: lead, role: 'TEAM_OWNER', productId: ledger.id)
    }

    def cleanup() {
        roles.findAll().each { api.delete("/api/agile/roles/assignments/$it.id") }
        ledger && api.delete("/api/products/$ledger.id")
        department && api.delete("/api/departments/$department.id")
    }

    def "a report is requested above the threshold, sent again, reviewed, completed by the final report and compared with later"() {
        given:
        def people = ['anna', 'jan', 'eva', 'dave'].collect { person(it) }
        def today = LocalDate.now(ZoneOffset.UTC)
        def validity = api.get('/api/agile/settings').json.validityMonths as int
        def started = viewedAs(owner).post("/api/agile/products/$ledger.id/assessments/start", [dueOn: null,
                ownerEmail: null, invitationText: null, participants: people.collect { [email: it, name: null] }])
        assert started.status == 201: started
        long id = started.json.id
        def tokens = viewedAs(owner).get("/api/agile/assessments/$id/participants").json
                .collectEntries { [(it.email): it.link - LINK] }
        def questions = api.get("/api/agile/questionnaires/${tokens[people[0]]}").json.categories
                .collectMany { it.questions }*.questionId

        when: 'two of four have responded'
        respond(tokens[people[0]], questions, 3, 4, 'More test automation')
        respond(tokens[people[1]], questions, 1, 2, 'Nothing')
        def early = viewedAs(owner).get("/api/agile/assessments/$id/report-request/preview")
        def tooEarly = viewedAs(owner).post("/api/agile/assessments/$id/report-request",
                [recipient: 'ewa.coach@bbh.com', copyTo: null, subject: null, note: null, version: version(id)])
        def hiddenDraft = download("/api/agile/assessments/$id/documents/xlsx", owner)

        then: 'neither the preview nor the request nor the drafts are given'
        early.status == 409
        early.json.detail == BELOW
        tooEarly.status == 409
        tooEarly.json.detail == BELOW
        hiddenDraft.status == 409

        when: 'the third response reaches the threshold and the owner previews the request'
        respond(tokens[people[2]], questions, 2, 3, 'Knowledge sharing sessions')
        def preview = viewedAs(owner).get("/api/agile/assessments/$id/report-request/preview")

        then:
        preview.status == 200
        preview.json.keySet() == ['recipient', 'copyTo', 'subject', 'invited', 'responded', 'participationRate',
                                  'documents'] as Set
        preview.json.recipient == 'ewa.coach@bbh.com'
        preview.json.copyTo == owner
        preview.json.subject == 'Agile maturity report request - Ledger Squad (3/4 responses, 75%)'
        preview.json.subMap(['invited', 'responded', 'participationRate']) ==
                [invited: 4, responded: 3, participationRate: 75.0]
        preview.json.documents == [
                [kind: 'XLSX', fileName: 'Agile maturity self-assessment - Ledger Squad team.xlsx'],
                [kind: 'DOCX', fileName: 'Ledger Squad summary brief - DRAFT.docx'],
                [kind: 'PPTX', fileName: 'Agile maturity report - Ledger Squad - DRAFT.pptx']]

        def closedDraft = viewedAs(owner).get("/api/agile/assessments/$id/documents/xlsx")
        closedDraft.status == 409
        closedDraft.json.detail == HIDDEN
        viewedAs(owner).get("/api/agile/assessments/$id/results").json.detail == HIDDEN

        when: 'the owner requests the report, first with a version that is not the current one'
        def stale = viewedAs(owner).post("/api/agile/assessments/$id/report-request",
                [recipient: 'ewa.coach@bbh.com', copyTo: owner, subject: null, note: null, version: version(id) + 1])
        def wrong = viewedAs(owner).post("/api/agile/assessments/$id/report-request",
                [recipient: ' ', copyTo: 'nobody', subject: null, note: null, version: version(id)])
        def requested = viewedAs(owner).post("/api/agile/assessments/$id/report-request",
                [recipient: ' Ewa.Coach@BBH.com ', copyTo: "$owner; $lead".toString(), subject: null,
                 note: ' Please look at testing ', version: version(id)])
        def snapshot = jdbc.queryForMap('SELECT RESPONSE_COUNT, OVERALL_SCORE FROM AGL_MATURITY_ASSESSMENT ' +
                'WHERE ID = ?', id)

        then: 'the snapshot is stored, the stage moves on and the coaches get the three drafts'
        stale.status == 409
        stale.json.detail == STALE
        wrong.status == 400
        wrong.json.errors == [[field: 'recipient', message: 'enter the e-mail address of the agile coaches'],
                              [field: 'copyTo', message: 'nobody is not an e-mail address such as name@bbh.com']]
        requested.status == 200
        requested.json.subMap(['stage', 'status', 'reportRecipient', 'reportRequestedBy', 'reportNote',
                               'resultsVisible', 'overallScore', 'responded']) ==
                [stage        : 'REPORT_REQUESTED', status: 'REPORT_REQUESTED', reportRecipient: 'ewa.coach@bbh.com',
                 reportRequestedBy: owner, reportNote: 'Please look at testing', resultsVisible: true,
                 overallScore : 2.0, responded: 3]
        requested.json.reportRequestedAt != null
        snapshot.RESPONSE_COUNT == 3
        snapshot.OVERALL_SCORE == 2.0
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_ASSESSMENT_CATEGORY WHERE ASSESSMENT_ID = ?', Integer, id) > 0
        def sent = notifications().find { it.kind == 'REPORT_REQUEST' }
        sent.subMap(['assessmentId', 'recipient', 'copyTo', 'subject', 'attachments', 'delivery', 'createdBy']) ==
                [assessmentId: id, recipient: 'ewa.coach@bbh.com', copyTo: "$owner; $lead".toString(),
                 subject     : 'Agile maturity report request - Ledger Squad (3/4 responses, 75%)',
                 attachments : ['XLSX', 'DOCX', 'PPTX'], delivery: 'RECORDED', createdBy: owner]
        sent.body.startsWith('Hello Agile Coaches,')
        sent.body.contains('\n\nNote from the team: Please look at testing\n\nAttached:\n')

        when: 'the owner and the coach download the drafts once the report is requested'
        def workbook = download("/api/agile/assessments/$id/documents/xlsx", owner)
        def coachWorkbook = download("/api/agile/assessments/$id/documents/xlsx", coach)
        def brief = download("/api/agile/assessments/$id/documents/docx", owner)
        def deck = download("/api/agile/assessments/$id/documents/PPTX", owner)

        then: 'each is a readable file with the name of the mockup and only aggregated data'
        workbook.status == 200
        workbook.contentType == XLSX
        workbook.fileName == 'Agile maturity self-assessment - Ledger Squad team.xlsx'
        workbook.disposition.startsWith('attachment')
        def sheets = new XSSFWorkbook(new ByteArrayInputStream(workbook.content)).withCloseable { book ->
            (0..<book.numberOfSheets).collectEntries { index ->
                [(book.getSheetName(index)): book.getSheetAt(index).collectMany { row -> row*.toString() }]
            }
        }
        sheets.keySet() as List == ['Matrix', 'Dictionary', 'Areas pointed by team', 'Participation']
        sheets['Matrix'].take(2) == ['TEAM NAME:', 'Ledger Squad']
        sheets.values().flatten().every { String cell -> !(cell in ['More test automation',
                                                                       'Knowledge sharing sessions']) }
        sheets['Participation'].containsAll(['Invited', '4.0', 'Responded', '3.0'])
        sheets.values().flatten().every { String cell -> people.every { !cell.contains(it) } }

        and: 'only the reviewer of the assessment reads the free texts'
        coachWorkbook.status == 200
        def withTexts = new XSSFWorkbook(new ByteArrayInputStream(coachWorkbook.content)).withCloseable { book ->
            (0..<book.numberOfSheets).collectEntries { index ->
                [(book.getSheetName(index)): book.getSheetAt(index).collectMany { row -> row*.toString() }]
            }
        }
        withTexts.keySet() as List == ['Matrix', 'Dictionary', 'Areas pointed by team', 'All comments',
                                       'Participation']
        withTexts['Areas pointed by team'].containsAll(['More test automation', 'Knowledge sharing sessions'])
        withTexts.values().flatten().every { String cell -> people.every { !cell.contains(it) } }

        and:
        brief.status == 200
        brief.contentType == DOCX
        brief.fileName == 'Ledger Squad summary brief - DRAFT.docx'
        def paragraphs = new XWPFDocument(new ByteArrayInputStream(brief.content)).withCloseable {
            it.paragraphs*.text
        }
        paragraphs.take(2) == ['Ledger Squad summary brief', DRAFT]
        paragraphs.contains('Responses: 3 of 4 invited (75%)')

        and:
        deck.status == 200
        deck.contentType == PPTX
        deck.fileName == 'Agile maturity report - Ledger Squad - DRAFT.pptx'
        def slides = new XMLSlideShow(new ByteArrayInputStream(deck.content)).withCloseable { show ->
            show.slides.collect { slide ->
                slide.shapes.findAll { it instanceof XSLFTextShape }.collectMany { it.textParagraphs*.text }
                        .findAll()
            }
        }
        slides*.first() == ['[Ledger Squad] Agile maturity report', 'Research method',
                            'Ledger Squad Agile Maturity - Executive Summary', 'Key Challenges & Needs',
                            'Recommendations for Improvement', 'Leadership Requests & Next Steps',
                            'Appendix - results per area (1/2)', 'Appendix - results per area (2/2)']
        slides.every { it.contains(DRAFT) }

        and: 'a team owner may not download them and an unknown kind is not found'
        download("/api/agile/assessments/$id/documents/xlsx", lead).status == 403
        download("/api/agile/assessments/$id/documents/pdf", owner).status == 404

        when: 'a late response is refused and the owner sends the request again'
        def late = api.post("/api/agile/questionnaires/${tokens[people[3]]}/responses",
                response(questions, 0, 1, 'Late'))
        def again = viewedAs(owner).post("/api/agile/assessments/$id/report-request",
                [recipient: 'ewa.coach@bbh.com', copyTo: null, subject: 'Reminder: Ledger report', note: null,
                 version: requested.json.version])

        then: 'the same package goes out again and nothing about the assessment changes'
        late.status == 409
        again.status == 200
        again.json.version == requested.json.version
        again.json.reportNote == 'Please look at testing'
        notifications().count { it.kind == 'REPORT_REQUEST' } == 2
        notifications().first().subMap(['kind', 'subject', 'attachments', 'copyTo']) ==
                [kind: 'REPORT_REQUEST', subject: 'Reminder: Ledger report', attachments: ['XLSX', 'DOCX', 'PPTX'],
                 copyTo: null]
        api.get("/api/agile/assessments/$id/results").json.subMap(['responses', 'overall']) ==
                [responses: 3, overall: 2.0]

        when: 'the coach takes the report into review; the owner may not'
        def notReviewer = viewedAs(owner).post("/api/agile/assessments/$id/review", [version: version(id)])
        def reviewed = viewedAs(coach).post("/api/agile/assessments/$id/review", [version: version(id)])
        def twice = viewedAs(coach).post("/api/agile/assessments/$id/review", [version: version(id)])

        then:
        notReviewer.status == 403
        notReviewer.json.detail == "You need the permission Review assessment for ${ledger.name}.".toString()
        reviewed.status == 200
        reviewed.json.subMap(['stage', 'status', 'reviewer']) == [stage: 'UNDER_REVIEW', status: 'UNDER_REVIEW',
                                                                  reviewer: coach]
        reviewed.json.reviewStartedAt != null
        twice.status == 409
        twice.json.detail == 'Only an assessment whose report was requested is taken into review; this one is ' +
                'under review.'

        when: 'the coach uploads the final report; wrong files and the owner are refused'
        def byOwner = upload(owner, id, 'Final report.pdf', 'application/pdf', PDF, null)
        def text = upload(coach, id, 'Final report.txt', 'text/plain', 'plain'.getBytes(UTF_8), null)
        def fake = upload(coach, id, 'Final report.pdf', 'application/pdf', 'not a pdf'.getBytes(UTF_8), null)
        def none = upload(coach, id, null, null, null, 'Only a note')
        def first = upload(coach, id, '/home/coach/Final report.pdf', 'application/octet-stream', PDF,
                ' Agreed with the team ')
        def completed = productPage().current

        then: 'the first upload completes the assessment and the owner hears about it'
        byOwner.status == 403
        text.status == 400
        text.json.errors == [[field: 'file', message: 'upload a PDF, PPTX, DOCX or XLSX file']]
        fake.json.errors == [[field: 'file', message: 'is not a PDF file']]
        none.json.errors == [[field: 'file', message: 'choose the file of the final report']]
        first.status == 201
        first.json.keySet() == REPORT as Set
        first.json.subMap(['assessmentId', 'fileName', 'contentType', 'size', 'note', 'uploadedBy']) ==
                [assessmentId: id, fileName: 'Final report.pdf', contentType: 'application/pdf', size: PDF.length,
                 note        : 'Agreed with the team', uploadedBy: coach]
        completed.subMap(['id', 'stage', 'status', 'validUntil', 'reviewer', 'reports']) ==
                [id      : id, stage: 'COMPLETED', status: 'COMPLETED',
                 validUntil: today.plusMonths(validity).toString(), reviewer: coach, reports: 1]
        completed.completedAt != null
        def uploadedNote = notifications().find { it.kind == 'REPORT_UPLOADED' }
        uploadedNote.recipient == owner
        uploadedNote.subject == 'Final report: Agile maturity self-assessment - Ledger Squad'
        uploadedNote.body.contains("$coach uploaded the final Agile maturity report of ${ledger.name} (team Ledger " +
                'Squad): Final report.pdf.\n\nThe assessment is completed; the next assessment is due on ')

        when: 'the coach uploads the draft deck as a second version'
        def second = upload(coach, id, 'Final report v2.pptx', PPTX, deck.content, null)
        def listed = viewedAs(owner).get("/api/agile/assessments/$id/reports")
        def content = download("/api/agile/reports/$first.json.id/content", owner)

        then: 'the assessment stays completed and both versions can be read, the newest first'
        second.status == 201
        second.json.contentType == PPTX
        productPage().current.subMap(['stage', 'validUntil', 'reports']) ==
                [stage: 'COMPLETED', validUntil: completed.validUntil, reports: 2]
        notifications().first().subject == 'New version of the final report: Agile maturity self-assessment - ' +
                'Ledger Squad'
        listed.status == 200
        listed.json*.id == [second.json.id, first.json.id]
        content.status == 200
        content.contentType == 'application/pdf'
        content.fileName == 'Final report.pdf'
        content.content == PDF
        download("/api/agile/reports/$second.json.id/content", coach).content == deck.content

        and: 'a team owner reads neither the list nor a report and unknown reports are not found'
        viewedAs(lead).get("/api/agile/assessments/$id/reports").status == 403
        download("/api/agile/reports/$first.json.id/content", lead).status == 403
        def unknown = api.get('/api/agile/reports/999999999/content')
        unknown.status == 404
        unknown.json.detail == 'Report 999999999 does not exist'

        when: 'the next assessment is answered by three people and its report is requested'
        def later = ['fred', 'gina', 'hugo'].collect { person(it) }
        def next = viewedAs(owner).post("/api/agile/products/$ledger.id/assessments/start", [dueOn: null,
                ownerEmail: null, invitationText: null, participants: later.collect { [email: it, name: null] }])
        viewedAs(owner).get("/api/agile/assessments/$next.json.id/participants").json
                .each { respond(it.link - LINK, questions, 4, 5, 'Nothing') }
        def open = api.get("/api/agile/assessments/$next.json.id/results")
        def closed = viewedAs(owner).post("/api/agile/assessments/$next.json.id/report-request",
                [recipient: 'ewa.coach@bbh.com', copyTo: null, subject: null, note: null,
                 version: version(next.json.id as long)])
        def compared = api.get("/api/agile/assessments/$next.json.id/results")

        then: 'its results are shown once the report is requested and compare with the completed assessment'
        open.status == 409
        open.json.detail == HIDDEN
        closed.status == 200
        compared.status == 200
        compared.json.previous.subMap(['assessmentId', 'overall', 'overallLabel']) ==
                [assessmentId: id, overall: 2.0, overallLabel: 'Defined']
        compared.json.categories.every { it.previousAverage == 2.0 }

        and: 'the action history has every step of the report'
        def history = api.get('/api/action-history').json
                .findAll { it.productId == ledger.id && it.actionType in ['REQUEST_AGILE_REPORT',
                                                                         'REVIEW_AGILE_ASSESSMENT',
                                                                         'UPLOAD_AGILE_REPORT'] }
        history.collect { [it.actionType, it.resourceType, it.status, it.details] }.reverse() == [
                ['REQUEST_AGILE_REPORT', 'AGILE_ASSESSMENT', 'FAILURE', BELOW],
                ['REQUEST_AGILE_REPORT', 'AGILE_ASSESSMENT', 'FAILURE', STALE],
                ['REQUEST_AGILE_REPORT', 'AGILE_ASSESSMENT', 'FAILURE', wrong.json.detail],
                ['REQUEST_AGILE_REPORT', 'AGILE_ASSESSMENT', 'SUCCESS',
                 'Requested the report in Agile COE from ewa.coach@bbh.com; 1 notification ' + NOT_SENT],
                ['REQUEST_AGILE_REPORT', 'AGILE_ASSESSMENT', 'SUCCESS',
                 'Recorded the report request again in Agile COE from ewa.coach@bbh.com; 1 notification ' +
                         NOT_SENT],
                ['REVIEW_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT', 'FAILURE', notReviewer.json.detail],
                ['REVIEW_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT', 'SUCCESS',
                 'Took the assessment into review in Agile COE'],
                ['REVIEW_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT', 'FAILURE', twice.json.detail],
                ['UPLOAD_AGILE_REPORT', 'AGILE_REPORT', 'FAILURE', byOwner.json.detail],
                ['UPLOAD_AGILE_REPORT', 'AGILE_REPORT', 'FAILURE', text.json.detail],
                ['UPLOAD_AGILE_REPORT', 'AGILE_REPORT', 'FAILURE', fake.json.detail],
                ['UPLOAD_AGILE_REPORT', 'AGILE_REPORT', 'FAILURE', none.json.detail],
                ['UPLOAD_AGILE_REPORT', 'AGILE_REPORT', 'SUCCESS',
                 'Uploaded the final report Final report.pdf in Agile COE; the assessment is completed; ' +
                         '1 notification ' + NOT_SENT],
                ['UPLOAD_AGILE_REPORT', 'AGILE_REPORT', 'SUCCESS',
                 'Uploaded the final report Final report v2.pptx in Agile COE as a new version; ' +
                         '1 notification ' + NOT_SENT],
                ['REQUEST_AGILE_REPORT', 'AGILE_ASSESSMENT', 'SUCCESS',
                 'Requested the report in Agile COE from ewa.coach@bbh.com; 1 notification ' + NOT_SENT]]
    }

    def "a report is not requested from an assessment that is not in progress and a large file is refused"() {
        given:
        def requested = viewedAs(owner).post("/api/agile/products/$ledger.id/assessments", [note: null])
        long id = requested.json.id

        when:
        def preview = viewedAs(owner).get("/api/agile/assessments/$id/report-request/preview")
        def early = upload(coach, id, 'Final report.pdf', 'application/pdf', PDF, null)
        def review = viewedAs(coach).post("/api/agile/assessments/$id/review", [version: 0])
        byte[] large = new byte[20 * 1024 * 1024 + 16]
        System.arraycopy(PDF, 0, large, 0, PDF.length)
        def tooLarge = upload(coach, id, 'Large report.pdf', 'application/pdf', large, null)

        then:
        preview.status == 409
        preview.json.detail == 'A report is requested from an assessment in progress; this one is requested.'
        early.status == 409
        early.json.detail == 'A final report is uploaded once the report was requested; this assessment is requested.'
        review.status == 409
        tooLarge.status == 413
        viewedAs(coach).get("/api/agile/assessments/$id/reports").json == []
        api.get('/api/agile/assessments/999999999/report-request/preview').status == 404
    }

    private void respond(String token, List questions, int level, int satisfaction, String supportNeeds) {
        def answer = api.post("/api/agile/questionnaires/$token/responses",
                response(questions, level, satisfaction, supportNeeds))
        assert answer.status == 201: answer
    }

    private long version(long id) {
        api.get("/api/agile/products/$ledger.id").json.history.find { it.id == id }.version as long
    }

    private Map productPage() {
        def response = api.get("/api/agile/products/$ledger.id")
        assert response.status == 200: response
        response.json as Map
    }

    private List<Map> notifications() {
        def response = api.get("/api/agile/products/$ledger.id/notifications")
        assert response.status == 200: response
        response.json as List<Map>
    }

    private Download download(String path, String viewer) {
        def request = HttpRequest.newBuilder(URI.create(api.baseUrl + path)).timeout(ofSeconds(30)).GET()
                .header(VIEW_AS, viewer)
        def response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofByteArray())
        new Download(response.statusCode(), response.headers().firstValue('Content-Type').orElse(null),
                response.headers().firstValue('Content-Disposition').orElse(null), response.body())
    }

    private OneViewClient.Response upload(String viewer, long assessmentId, String fileName, String contentType,
                                          byte[] content, String note) {
        String boundary = "OneViewReport${System.nanoTime()}"
        def body = new ByteArrayOutputStream()
        if (fileName != null) {
            body.write(("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"$fileName\"\r\n" +
                    "Content-Type: $contentType\r\n\r\n").getBytes(UTF_8))
            body.write(content)
            body.write('\r\n'.getBytes(UTF_8))
        }
        if (note != null) {
            body.write("--$boundary\r\nContent-Disposition: form-data; name=\"note\"\r\n\r\n$note\r\n".getBytes(UTF_8))
        }
        body.write("--$boundary--\r\n".getBytes(UTF_8))
        def request = HttpRequest.newBuilder(URI.create(api.baseUrl + "/api/agile/assessments/$assessmentId/reports"))
                .timeout(ofSeconds(60))
                .header('Content-Type', "multipart/form-data; boundary=$boundary")
                .header(VIEW_AS, viewer)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
        def response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString())
        new OneViewClient.Response(response.statusCode(), response.headers().map(), response.body())
    }

    private static Map response(List questions, Integer level, int satisfaction, String supportNeeds) {
        [roles       : ['Developer'], organization: null,
         agreements  : [TEAM_RESULTS: 'YES', ORGANIZATION_RESULTS: 'NO', SHARE_DETAILS: 'NOT_SURE'], contact: null,
         satisfaction: satisfaction, supportNeeds: supportNeeds,
         answers     : questions.collect { [questionId: it, level: level] }, comments: []]
    }

    private OneViewClient viewedAs(String email) {
        api.withHeader(VIEW_AS, email)
    }

    private Map assign(Map assignment) {
        def response = api.post('/api/agile/roles/assignments', assignment)
        assert response.status == 201: response
        response.json as Map
    }

    private static String person(String name) {
        "${name}.${uniqueCode('p').toLowerCase()}@bbh.com".toString()
    }

    @Canonical
    static class Download {
        int status
        String contentType
        String disposition
        byte[] content

        String getFileName() {
            def encoded = (disposition =~ /filename\*=UTF-8''([^;]+)/)
            encoded.find() ? URLDecoder.decode(encoded.group(1), UTF_8) : null
        }
    }
}
