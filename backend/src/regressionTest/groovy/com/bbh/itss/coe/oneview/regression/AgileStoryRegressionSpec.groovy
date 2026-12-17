package com.bbh.itss.coe.oneview.regression

import com.bbh.itss.coe.oneview.domain.agile.DeliveryReceipt
import com.bbh.itss.coe.oneview.support.FakeHttpServer
import com.bbh.itss.coe.oneview.support.OneViewClient
import com.bbh.itss.coe.oneview.support.OneViewSpecification
import groovy.json.JsonSlurper
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFTable
import org.apache.poi.xslf.usermodel.XSLFTextShape
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource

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

class AgileStoryRegressionSpec extends OneViewSpecification {

    static final FakeHttpServer FLOW = FakeHttpServer.start()
    static final String SIGNATURE = 'story-signature-0123456789'
    static final String FLOW_PATH = '/workflows/agile/triggers/manual/paths/invoke'
    static final String VIEW_AS = 'X-OneView-View-As'
    static final String TEAM = 'Story Squad'
    static final String METRIC_LINE = 'Code Review Time - implemented (current: 4.5 h); evidence: Review board, Jira'
    static final String HIDDEN = 'Results are shown once the report is requested. Requesting the report closes ' +
            'the questionnaire, so nobody can work out one person\'s answers from changes in the results.'
    static final String PERSONAL_LINK = '[personal link, sent only to the participant]'
    static final byte[] PDF = '%PDF-1.7\n1 0 obj << /Type /Catalog >> endobj\n%%EOF\n'.getBytes(UTF_8)
    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(ofSeconds(5)).proxy(NO_PROXY).build()

    @DynamicPropertySource
    static void deliveryUrl(DynamicPropertyRegistry registry) {
        registry.add('oneview.agile.delivery-url') {
            "$FLOW.url$FLOW_PATH?api-version=2016-06-01&sig=$SIGNATURE".toString()
        }
    }

    String pillar
    Map department
    Map ledger
    String systemOwner
    String coach
    String lead
    String head
    String executive
    List<Map> roles = []

    def setup() {
        FLOW.requests.clear()
        FLOW.on('POST', FLOW_PATH + '.*', [status: 202])
        pillar = "Story pillar ${uniqueCode()}".toString()
        department = api.post('/api/departments', [name: "Story ${uniqueCode()}".toString()]).json as Map
        def placed = api.put("/api/agile/departments/$department.id", [pillar: pillar, version: null])
        assert placed.status == 200: placed
    }

    def cleanup() {
        roles.findAll().each { api.delete("/api/agile/roles/assignments/$it.id") }
        ledger && api.delete("/api/products/$ledger.id")
        department && api.delete("/api/departments/$department.id")
    }

    def cleanupSpec() {
        FLOW.close()
    }

    def "a team is assessed from the request to the final report, with a metric in the documents and on the dashboards"() {
        given: 'a product whose team takes part and the people with their roles'
        def code = uniqueCode('STY')
        ledger = createProduct(product(code: code, name: "Ledger $code", departmentId: department.id,
                services: [service(name: 'api')]))
        def team = api.put("/api/agile/applications/$ledger.id", [enabled: true, teamName: TEAM, framework: 'SCRUM',
                coach: 'Ewa Coach', coachEmail: 'ewa.coach@bbh.com', version: null])
        systemOwner = person('owner')
        coach = person('coach')
        lead = person('lead')
        head = person('head')
        executive = person('executive')
        roles << assign(email: systemOwner, role: 'SYSTEM_OWNER', productId: ledger.id)
        roles << assign(email: lead, role: 'TEAM_OWNER', productId: ledger.id)
        roles << assign(email: coach, role: 'AGILE_COACH', departmentId: department.id)
        roles << assign(email: head, role: 'DEPARTMENT_HEAD', departmentId: department.id)
        roles << assign(email: executive, role: 'EXECUTIVE', pillar: pillar)
        def people = (1..10).collect { person("member$it") }
        def today = LocalDate.now(ZoneOffset.UTC)
        def validity = api.get('/api/agile/settings').json.validityMonths as int

        expect:
        team.status == 200
        viewedAs(systemOwner).get("/api/agile/products/$ledger.id").json.permissions.containsAll(['START_ASSESSMENT',
                                                                                             'MANAGE_METRICS'])

        when: 'the team owner links Code Review Time with two pieces of evidence and records two values'
        def linked = viewedAs(lead).put("/api/agile/products/$ledger.id/metrics/M01", [status: 'IMPLEMENTED',
                owner: 'Anna Kowalska', implementedSince: '2026-09-01', notes: null, unit: 'h', target: 4,
                betterWhen: 'LOWER', version: null,
                evidence: [[label: 'Review board', url: 'https://grafana.bbh.com/d/reviews'],
                           [label: null, url: 'https://jira.bbh.com/browse/ADX-1']]])
        viewedAs(lead).put("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-11-30", [value: 6.25])
        def measured = viewedAs(lead).put("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-12-14",
                [value: 4.5])

        then:
        linked.status == 200
        measured.json.measurements == [[date: '2026-11-30', value: 6.25], [date: '2026-12-14', value: 4.5]]
        measured.json.evidence*.url == ['https://grafana.bbh.com/d/reviews', 'https://jira.bbh.com/browse/ADX-1']

        when: 'the system owner requests the assessment and starts it with six people, then invites four more'
        def requested = viewedAs(systemOwner).post("/api/agile/products/$ledger.id/assessments", [note: 'Before PI 9'])
        long id = requested.json.id
        def started = viewedAs(systemOwner).post("/api/agile/products/$ledger.id/assessments/start", [dueOn: null,
                ownerEmail: null, invitationText: null, participants: people.take(6).collect { [email: it, name: null] }])
        def invited = viewedAs(systemOwner).post("/api/agile/assessments/$id/participants",
                [participants: people.drop(6).collect { [email: it, name: null] }, message: null])
        def tokens = invited.json.participants.collectEntries { [(it.email): token(it.link as String)] }

        then: 'ten people are invited and each invitation went to the flow'
        requested.status == 201
        started.status == 200
        started.json.subMap(['id', 'stage', 'thresholdPercent', 'invited']) ==
                [id: id, stage: 'IN_PROGRESS', thresholdPercent: 70, invited: 6]
        invited.status == 200
        invited.json.added == 4
        invited.json.participants*.email == people
        notifications().findAll { it.kind == 'INVITATION' }*.recipient.toSorted() == people.toSorted()
        posted().findAll { it.kind == 'INVITATION' }.collectMany { it.to }.toSorted() == people.toSorted()

        and: 'only the delivered message carries the personal link; the stored text does not'
        posted().findAll { it.kind == 'INVITATION' }.every { it.text.contains('/agile/questionnaire/') }
        notifications().findAll { it.kind == 'INVITATION' }.every {
            it.body.contains(PERSONAL_LINK) && !it.body.contains('/agile/questionnaire/')
        }

        when: 'six of ten respond'
        def questions = api.get("/api/agile/questionnaires/${tokens[people[0]]}").json.categories
                .collectMany { it.questions }*.questionId
        people.take(6).each { respond(tokens[it], questions, 'Pairing on reviews') }
        def below = productPage().current

        then: 'the results stay hidden and nobody is told yet'
        below.subMap(['status', 'invited', 'responded', 'participationRate', 'thresholdReached', 'resultsVisible']) ==
                [status: 'IN_PROGRESS', invited: 10, responded: 6, participationRate: 60.0, thresholdReached: false,
                 resultsVisible: false]
        viewedAs(systemOwner).get("/api/agile/assessments/$id/results").status == 409
        notifications().count { it.kind == 'THRESHOLD_REACHED' } == 0

        when: 'the seventh response reaches the threshold'
        respond(tokens[people[6]], questions, 'More test automation')
        def ready = productPage().current
        def hidden = viewedAs(systemOwner).get("/api/agile/assessments/$id/results")

        then: 'the system owner hears about it through the flow; the results wait for the report request'
        ready.subMap(['status', 'responded', 'participationRate', 'thresholdReached', 'resultsVisible',
                      'overallScore', 'overallLabel']) ==
                [status: 'READY_FOR_REVIEW', responded: 7, participationRate: 70.0, thresholdReached: true,
                 resultsVisible: false, overallScore: null, overallLabel: null]
        hidden.status == 409
        hidden.json.detail == HIDDEN
        def reached = notifications().findAll { it.kind == 'THRESHOLD_REACHED' }
        reached*.recipient == [systemOwner]
        reached*.delivery == ['SENT']
        reached[0].subject == "$TEAM: 70% of invited people completed the Agile maturity survey".toString()
        posted().find { it.kind == 'THRESHOLD_REACHED' }.subMap(['to', 'subject', 'text']) ==
                [to: [systemOwner], subject: reached[0].subject, text: reached[0].body]

        when: 'the system owner previews and requests the report'
        def preview = viewedAs(systemOwner).get("/api/agile/assessments/$id/report-request/preview")
        def reportRequested = viewedAs(systemOwner).post("/api/agile/assessments/$id/report-request",
                [recipient: 'ewa.coach@bbh.com', copyTo: systemOwner, subject: null, note: null, version: version(id)])
        def request = notifications().find { it.kind == 'REPORT_REQUEST' }
        def delivered = posted().find { it.kind == 'REPORT_REQUEST' }
        def results = viewedAs(systemOwner).get("/api/agile/assessments/$id/results")

        then: 'the request text names the metric and the three drafts go to the coaches through the flow'
        preview.status == 200
        preview.json.subMap(['invited', 'responded', 'participationRate']) ==
                [invited: 10, responded: 7, participationRate: 70.0]
        reportRequested.status == 200
        reportRequested.json.subMap(['stage', 'resultsVisible', 'overallScore', 'overallLabel']) ==
                [stage: 'REPORT_REQUESTED', resultsVisible: true, overallScore: 2.0, overallLabel: 'Defined']
        results.status == 200
        results.json.subMap(['assessmentId', 'responses', 'invited', 'overall', 'overallLabel']) ==
                [assessmentId: id, responses: 7, invited: 10, overall: 2.0, overallLabel: 'Defined']
        request.body.contains("\n\nMetrics implementation: \n - $METRIC_LINE\n\nAttached:\n")
        request.subMap(['recipient', 'copyTo', 'attachments', 'delivery', 'deliveryDetail']) ==
                [recipient: 'ewa.coach@bbh.com', copyTo: systemOwner, attachments: ['XLSX', 'DOCX', 'PPTX'],
                 delivery : 'SENT', deliveryDetail: null]
        delivered.subMap(['action', 'to', 'cc', 'subject', 'text']) ==
                [action: 'notification', to: ['ewa.coach@bbh.com'], cc: [systemOwner], subject: request.subject,
                 text  : request.body]
        delivered.attachments*.name == preview.json.documents*.fileName

        and: 'each attached draft and each downloaded draft carries the metric with its evidence and last value'
        def attached = delivered.attachments.collect { it.contentBytes.decodeBase64() as byte[] }
        def downloaded = ['xlsx', 'docx', 'pptx'].collect { kind ->
            download("/api/agile/assessments/$id/documents/$kind", systemOwner)
        }
        [attached, downloaded].every { List<byte[]> documents ->
            assert metricSheet(documents[0]) == [
                    ['Group', 'ID', 'Metric', 'Status', 'Evidence (links)', 'Current value', 'Last update'],
                    ['Quality & Stability, Team Efficacy, Learning & Improvement', 'M01', 'Code Review Time',
                     'Implemented', 'Review board: https://grafana.bbh.com/d/reviews\nhttps://jira.bbh.com/browse/ADX-1',
                     '4.5 h', '2026-12-14']]
            def paragraphs = paragraphs(documents[1])
            assert paragraphs.indexOf('Metrics implementation') > paragraphs.indexOf('The highest needs:')
            assert paragraphs.indexOf('Metrics implementation') < paragraphs.indexOf('Category results')
            assert paragraphs.contains('•  ' + METRIC_LINE)
            assert metricSlide(documents[2]) == [
                    ['Group', 'Implemented', 'In progress', 'Metrics with evidence'],
                    ['Flow & Speed', '0 / 8', '0', '-'], ['Predictability', '0 / 7', '0', '-'],
                    ['Quality & Stability', '1 / 7', '0', 'Code Review Time'], ['Value & Customer', '0 / 8', '0', '-'],
                    ['Team Efficacy', '1 / 12', '0', 'Code Review Time'],
                    ['Learning & Improvement', '1 / 6', '0', 'Code Review Time']]
            true
        }

        when: 'the coach takes the report into review and uploads the final report'
        def reviewed = viewedAs(coach).post("/api/agile/assessments/$id/review", [version: version(id)])
        def uploaded = upload(coach, id, 'Final report.pdf', PDF)
        def completed = productPage().current

        then: 'the assessment is completed and the system owner hears about it through the flow'
        reviewed.status == 200
        reviewed.json.stage == 'UNDER_REVIEW'
        uploaded.status == 201
        completed.subMap(['id', 'stage', 'status', 'reviewer', 'reports', 'validUntil']) ==
                [id: id, stage: 'COMPLETED', status: 'COMPLETED', reviewer: coach, reports: 1,
                 validUntil: today.plusMonths(validity).toString()]
        notifications().find { it.kind == 'REPORT_UPLOADED' }.subMap(['recipient', 'delivery']) ==
                [recipient: systemOwner, delivery: 'SENT']

        and: 'every notification was posted to the flow once and none is only recorded'
        def all = notifications()
        all*.delivery.unique() == ['SENT']
        posted()*.kind.toSorted() == all*.kind.toSorted()
        posted()*.kind.countBy { it } == [ASSESSMENT_REQUEST: 1, INVITATION: 10, THRESHOLD_REACHED: 1,
                                          REPORT_REQUEST    : 1, REPORT_UPLOADED: 1]
        FLOW.requests.every { it.target.contains("sig=$SIGNATURE") }

        when: 'the dashboards are opened'
        def board = viewedAs(executive).get('/api/agile/dashboard')
        def departmentBoard = viewedAs(head).get("/api/agile/dashboard/departments/$department.id")
        def summary = viewedAs(head).get("/api/agile/summary?productId=$ledger.id")
        def visitor = viewedAs(person('visitor')).get("/api/agile/summary?productId=$ledger.id")

        then: 'the executive, the department head and their landing page show the completed assessment'
        board.status == 200
        board.json.departments*.departmentId == [department.id]
        board.json.departments[0].totals.subMap(['products', 'inProgress', 'completed', 'overdue', 'averageMaturity',
                                                 'maturityLabel']) ==
                [products: 1, inProgress: 0, completed: 1, overdue: 0, averageMaturity: 2.0, maturityLabel: 'Defined']
        board.json.maturityByDepartment == [[departmentId: department.id, name: department.name, average: 2.0]]
        departmentBoard.status == 200
        departmentBoard.json.products.collect { it.subMap(['productId', 'teamName', 'status', 'assessmentId',
                                                           'invited', 'responded', 'participationRate', 'maturity',
                                                           'maturityLabel', 'preliminary', 'lastAssessmentOn',
                                                           'nextAssessmentDueOn']) } ==
                [[productId          : ledger.id, teamName: TEAM, status: 'COMPLETED', assessmentId: id, invited: 10,
                  responded          : 7, participationRate: 70.0, maturity: 2.0, maturityLabel: 'Defined',
                  preliminary        : false, lastAssessmentOn: today.toString(),
                  nextAssessmentDueOn: today.plusMonths(validity).toString()]]
        summary.json == [products: 1, notTakingPart: 0, inProgress: 0, completed: 1, overdue: 0, averageMaturity: 2.0,
                         maturityLabel: 'Defined', sample: false]
        visitor.status == 403
        visitor.json.detail == 'You do not have access to this product. You need the permission View product.'
    }

    def "a notification reaches the flow only after its action is committed, and a refusing flow fails no action"() {
        given: 'a team with its system owner, and a flow that looks up each notification it gets in the database'
        def code = uniqueCode('DLV')
        ledger = createProduct(product(code: code, name: "Ledger $code", departmentId: department.id,
                services: [service(name: 'api')]))
        api.put("/api/agile/applications/$ledger.id", [enabled: true, teamName: TEAM, framework: 'SCRUM',
                coach: 'Ewa Coach', coachEmail: 'ewa.coach@bbh.com', version: null])
        systemOwner = person('owner')
        roles << assign(email: systemOwner, role: 'SYSTEM_OWNER', productId: ledger.id)
        def people = (1..2).collect { person("member$it") }
        List<Map> seen = [].asSynchronized()
        FLOW.on('POST', FLOW_PATH + '.*', { request ->
            def posted = new JsonSlurper().parseText(request.body) as Map
            seen << [kind: posted.kind, stored: jdbc.queryForList('SELECT DELIVERY, DELIVERY_DETAIL FROM ' +
                    'AGL_NOTIFICATION WHERE PRODUCT_ID = ? AND KIND = ? AND RECIPIENT = ?', ledger.id, posted.kind,
                    (posted.to as List).join('; '))]
            [status: 202]
        })

        when: 'the system owner requests and starts the assessment and reminds everybody'
        def requested = viewedAs(systemOwner).post("/api/agile/products/$ledger.id/assessments", [note: null])
        long id = requested.json.id
        def started = viewedAs(systemOwner).post("/api/agile/products/$ledger.id/assessments/start", [dueOn: null,
                ownerEmail: null, invitationText: null, participants: people.collect { [email: it, name: null] }])
        def reminded = viewedAs(systemOwner).post("/api/agile/assessments/$id/reminders", [participantIds: null])

        then: 'the flow found every notification already stored as recorded, and each answer says it was sent'
        seen*.kind == ['ASSESSMENT_REQUEST', 'INVITATION', 'INVITATION', 'REMINDER', 'REMINDER']
        seen.every { it.stored == [[DELIVERY: 'RECORDED', DELIVERY_DETAIL: DeliveryReceipt.PENDING]] }
        requested.status == 201
        requested.json.delivery == [sent: 1, recorded: 0, failed: 0, detail: null]
        started.json.delivery == [sent: 2, recorded: 0, failed: 0, detail: null]
        reminded.json == [reminded: 2, delivery: [sent: 2, recorded: 0, failed: 0, detail: null]]
        notifications()*.delivery.unique() == ['SENT']

        when: 'the flow refuses the next reminders'
        FLOW.on('POST', FLOW_PATH + '.*', [status: 500, body: '{"error":{"code":"WorkflowTriggerIsNotEnabled"}}'])
        def refused = viewedAs(systemOwner).post("/api/agile/assessments/$id/reminders", [participantIds: null])
        def history = api.get('/api/action-history').json.findAll { it.actionType == 'REMIND_AGILE_PARTICIPANTS' &&
                it.resourceName == ledger.name }

        then: 'the reminders are kept and counted, and the answer, the notifications and the history say they failed'
        refused.status == 200
        refused.json == [reminded: 2, delivery: [sent: 0, recorded: 0, failed: 2,
                                                 detail: 'Not sent: the delivery address answered HTTP 500.']]
        notifications().findAll { it.kind == 'REMINDER' }*.delivery.toSorted() == ['FAILED', 'FAILED', 'SENT', 'SENT']
        viewedAs(systemOwner).get("/api/agile/assessments/$id/participants").json*.reminders == [2, 2]
        history*.details == ['Recorded 2 reminders for the assessment in Agile COE (2 not delivered: Not sent: the ' +
                                     'delivery address answered HTTP 500.)',
                             'Sent 2 reminders for the assessment in Agile COE']
    }

    def "the delivery test reaches the flow, a refusing flow is reported and the address is never shown"() {
        given:
        def recipient = person('delivery')

        when:
        def sent = api.post('/api/agile/settings/delivery-test', [recipient: recipient])
        FLOW.on('POST', FLOW_PATH + '.*', [status: 500, body: '{"error":{"code":"WorkflowTriggerIsNotEnabled"}}'])
        def refused = api.post('/api/agile/settings/delivery-test', [recipient: recipient])
        def settings = api.get('/api/agile/settings')
        def stored = jdbc.queryForList('SELECT PRODUCT_ID, KIND, DELIVERY, DELIVERY_DETAIL FROM AGL_NOTIFICATION ' +
                'WHERE RECIPIENT = ? ORDER BY ID', recipient)
        def history = api.get('/api/action-history').json.findAll { it.actionType == 'TEST_AGILE_DELIVERY' &&
                it.details.contains(recipient) }

        then:
        sent.status == 200
        sent.json == [delivery: 'SENT', detail: null]
        refused.status == 200
        refused.json == [delivery: 'FAILED', detail: 'Not sent: the delivery address answered HTTP 500.']
        FLOW.requests.size() == 2
        posted().every { it.kind == 'DELIVERY_TEST' && it.to == [recipient] && it.cc == [] && it.attachments == [] }
        posted()[0].subject == 'Delivery test of Agile COE'
        posted()[0].text.contains("reach $recipient.")
        stored == [[PRODUCT_ID: null, KIND: 'DELIVERY_TEST', DELIVERY: 'SENT', DELIVERY_DETAIL: null],
                   [PRODUCT_ID: null, KIND: 'DELIVERY_TEST', DELIVERY: 'FAILED',
                    DELIVERY_DETAIL: 'Not sent: the delivery address answered HTTP 500.']]
        history*.details.reverse() == ["Sent a test message of Agile COE to $recipient".toString(),
                                       "A test message of Agile COE to $recipient was not delivered. Not sent: the " +
                                               'delivery address answered HTTP 500.']
        settings.json.delivery == [mode: 'WEBHOOK']
        [sent.body, refused.body, settings.body, history.toString()].every {
            !it.contains(SIGNATURE) && !it.contains(FLOW.host) && !it.contains(FLOW_PATH)
        }
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_NOTIFICATION WHERE BODY LIKE ? OR DELIVERY_DETAIL LIKE ?',
                Integer, "%$SIGNATURE%".toString(), "%$SIGNATURE%".toString()) == 0
    }

    private List<Map> posted() {
        FLOW.requests.collect { new JsonSlurper().parseText(it.body) as Map }
    }

    private void respond(String token, List questions, String supportNeeds) {
        def answer = api.post("/api/agile/questionnaires/$token/responses", [roles: ['Developer'], organization: null,
                agreements: [TEAM_RESULTS: 'YES', ORGANIZATION_RESULTS: 'NO', SHARE_DETAILS: 'NOT_SURE'],
                contact: null, satisfaction: 4, supportNeeds: supportNeeds,
                answers: questions.collect { [questionId: it, level: 2] }, comments: []])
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

    private byte[] download(String path, String viewer) {
        def request = HttpRequest.newBuilder(URI.create(api.baseUrl + path)).timeout(ofSeconds(30)).GET()
                .header(VIEW_AS, viewer)
        def response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofByteArray())
        assert response.statusCode() == 200
        response.body()
    }

    private OneViewClient.Response upload(String viewer, long assessmentId, String fileName, byte[] content) {
        String boundary = "OneViewStory${System.nanoTime()}"
        def body = new ByteArrayOutputStream()
        body.write(("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"$fileName\"\r\n" +
                'Content-Type: application/pdf\r\n\r\n').getBytes(UTF_8))
        body.write(content)
        body.write("\r\n--$boundary--\r\n".getBytes(UTF_8))
        def request = HttpRequest.newBuilder(URI.create(api.baseUrl + "/api/agile/assessments/$assessmentId/reports"))
                .timeout(ofSeconds(60))
                .header('Content-Type', "multipart/form-data; boundary=$boundary")
                .header(VIEW_AS, viewer)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
        def response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString())
        new OneViewClient.Response(response.statusCode(), response.headers().map(), response.body())
    }

    private static List<List<String>> metricSheet(byte[] workbook) {
        new XSSFWorkbook(new ByteArrayInputStream(workbook)).withCloseable { book ->
            assert book.getSheetName(book.numberOfSheets - 1) == 'Metrics implementation'
            book.getSheet('Metrics implementation').collect { row -> row.collect { it.stringCellValue } }
        }
    }

    private static List<String> paragraphs(byte[] document) {
        new XWPFDocument(new ByteArrayInputStream(document)).withCloseable { it.paragraphs*.text }
    }

    private static List<List<String>> metricSlide(byte[] deck) {
        new XMLSlideShow(new ByteArrayInputStream(deck)).withCloseable { show ->
            def slide = show.slides.find { slide ->
                slide.shapes.findAll { it instanceof XSLFTextShape }.any { it.text == 'Metrics implementation' }
            }
            def table = slide.shapes.find { it instanceof XSLFTable } as XSLFTable
            table.rows.collect { row -> row.cells*.text }
        }
    }

    private static String token(String link) {
        (link =~ /questionnaire\/([^\/?#]+)$/).with { it.find() ? it.group(1) : null }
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
}
