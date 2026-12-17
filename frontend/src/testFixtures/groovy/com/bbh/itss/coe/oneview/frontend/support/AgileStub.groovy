package com.bbh.itss.coe.oneview.frontend.support

import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

import static com.bbh.itss.coe.oneview.frontend.support.StubApi.fixture
import static com.bbh.itss.coe.oneview.frontend.support.StubResponse.empty
import static com.bbh.itss.coe.oneview.frontend.support.StubResponse.json
import static com.bbh.itss.coe.oneview.frontend.support.StubResponse.problem

class AgileStub {

    static final String ADMINISTRATOR = 'mateusz.matan@bbh.com'
    static final String VIEW_AS = 'x-oneview-view-as'
    static final List<String> STATUSES = ['NOT_STARTED', 'REQUESTED', 'IN_PROGRESS', 'READY_FOR_REVIEW', 'REPORT_REQUESTED',
                                          'UNDER_REVIEW', 'COMPLETED', 'OVERDUE']
    static final List<String> IN_PROGRESS = ['IN_PROGRESS', 'READY_FOR_REVIEW', 'REPORT_REQUESTED', 'UNDER_REVIEW']
    static final List<String> OPEN = ['REQUESTED', 'IN_PROGRESS', 'REPORT_REQUESTED', 'UNDER_REVIEW']
    static final List<String> CLOSED = ['REPORT_REQUESTED', 'UNDER_REVIEW', 'COMPLETED']
    static final List<String> LABELS = ['Non-existent', 'Just started', 'Defined', 'Maturing', 'Seasoned']
    static final List<Double> LIMITS = [0.8d, 1.8d, 2.8d, 3.8d]
    static final String RESULTS_LOCKED = 'Results are shown once the report is requested. Requesting the report closes the questionnaire, so nobody can work out one person\'s answers from changes in the results.'
    static final String LINK_UNKNOWN = 'This questionnaire link is not known. Open the personal link of your invitation or ask for a new one.'
    static final String RECORDED = 'Recorded, not sent: no delivery address is configured for Agile COE.'

    private final StubApi api
    private final AtomicLong ids = new AtomicLong(200)
    final List<Map> applications = new CopyOnWriteArrayList<>(fixture('agile-applications.json') as List<Map>)
    final Map<Long, List<Map>> assessments = [:]
    final Map<Long, List<Map>> participants = [:]
    final Map<Long, List<Map>> reports = [:]
    final Map<Long, List<Map>> notifications = [:]
    final Map<Long, List<Map>> metrics = [:]
    final Map<String, Map> tokens = [:]
    final Map model = fixture('agile-model.json') as Map
    final Map settings = fixture('agile-settings.json') as Map
    final List<Map> matrix = fixture('agile-matrix.json') as List<Map>
    final List<Map> assignments = new CopyOnWriteArrayList<>(fixture('agile-roles.json') as List<Map>)
    final Map<Long, Map> pillars = [:]

    AgileStub(StubApi api) {
        this.api = api
        assessments[1L] = new CopyOnWriteArrayList<Map>(fixture('agile-assessments-1.json') as List<Map>)
        participants[31L] = new CopyOnWriteArrayList<Map>(fixture('agile-participants-31.json') as List<Map>)
        participants[30L] = new CopyOnWriteArrayList<Map>()
        reports[31L] = new CopyOnWriteArrayList<Map>(fixture('agile-reports-31.json') as List<Map>)
        notifications[1L] = new CopyOnWriteArrayList<Map>(fixture('agile-notifications-1.json') as List<Map>)
        metrics[1L] = new CopyOnWriteArrayList<Map>(fixture('agile-metrics-1.json') as List<Map>)
        pillars[3L] = [pillar: 'Corporate Technology', version: 0]
    }

    Map startedAssessment(long productId, List<String> invited, int responded) {
        def assessment = assessmentOf(productId, 'agile-assessment-in-progress.json')
        def started = Instant.parse('2026-12-07T10:00:00Z').toString()
        assessment.putAll(requestNote: 'Before the next planning.', requestedBy: 'ann.lee@bbh.com', startedBy: 'sam.owner@bbh.com',
                ownerEmail: 'sam.owner@bbh.com', startedAt: started, requestedAt: '2026-12-07T09:00:00Z',
                dueOn: LocalDate.now().plusDays(14).toString(), invitationText: settings.invitationText)
        def people = invited.withIndex().collect { String email, int index ->
            participant(assessment.id as long, email, nameOf(email), started, index < responded)
        }
        participants[assessment.id as long] = new CopyOnWriteArrayList<Map>(people)
        count(assessment)
        assessments[productId].add(0, assessment)
        assessment
    }

    String linkOf(String email) {
        participants.values().flatten().find { it.email == email && it.link }?.link
    }

    void install() {
        api.get('/api/agile/access') { RecordedRequest request -> json(access(viewer(request))) }
        api.get('/api/agile/model') { json(model) }
        api.get('/api/agile/summary') { RecordedRequest request -> summary(request) }
        api.get('/api/agile/dashboard') { RecordedRequest request -> executive(viewer(request), request.params()) }
        api.get('/api/agile/dashboard/departments/(\\d+)') { RecordedRequest request, List<String> ids ->
            department(viewer(request), ids[0] as long, request.params())
        }
        api.get('/api/agile/products/(\\d+)') { RecordedRequest request, List<String> ids ->
            withProduct(request, ids[0], 'VIEW_PRODUCT') { Map app, String viewer -> json(dashboard(app, viewer)) }
        }
        api.on('POST', '/api/agile/products/(\\d+)/assessments') { RecordedRequest request, List<String> ids ->
            withProduct(request, ids[0], 'REQUEST_ASSESSMENT') { Map app, String viewer -> requestAssessment(app, viewer, request.json() as Map) }
        }
        api.on('POST', '/api/agile/products/(\\d+)/assessments/start') { RecordedRequest request, List<String> ids ->
            withProduct(request, ids[0], 'START_ASSESSMENT') { Map app, String viewer -> startAssessment(app, viewer, request.json() as Map) }
        }
        api.get('/api/agile/products/(\\d+)/notifications') { RecordedRequest request, List<String> ids ->
            withProduct(request, ids[0], 'VIEW_PRODUCT') { Map app, String viewer -> json(notifications[app.productId as long] ?: []) }
        }
        api.get('/api/agile/products/(\\d+)/questionnaire') { RecordedRequest request, List<String> ids ->
            withProduct(request, ids[0], 'VIEW_PRODUCT') { Map app, String viewer -> json(questionnaire(app, null, 'PREVIEW', null)) }
        }
        api.get('/api/agile/assessments/(\\d+)/participants') { RecordedRequest request, List<String> ids ->
            json(participants[ids[0] as long] ?: [])
        }
        api.get('/api/agile/assessments/(\\d+)/results') { RecordedRequest request, List<String> ids -> results(ids[0] as long) }
        api.get('/api/agile/assessments/(\\d+)/reports') { RecordedRequest request, List<String> ids ->
            json(reports[ids[0] as long] ?: [])
        }
        installLifecycle()
        api.get('/api/agile/questionnaires/mine') { json([]) }
        api.get('/api/agile/questionnaires/([A-Za-z0-9_-]+)') { RecordedRequest request, List<String> ids -> questionnaireOf(ids[0]) }
        api.on('POST', '/api/agile/questionnaires/([A-Za-z0-9_-]+)/responses') { RecordedRequest request, List<String> ids ->
            respond(ids[0], request.json() as Map)
        }
        installMetrics()
        installAdministration()
    }

    private void installLifecycle() {
        api.on('POST', '/api/agile/assessments/(\\d+)/participants') { RecordedRequest request, List<String> ids ->
            withAssessment(request, ids[0], 'MANAGE_PARTICIPANTS', true) { Map assessment, Map app, String viewer ->
                def sent = request.json() as Map
                def people = participants[assessment.id as long]
                def already = (sent.participants as List<Map>).findAll { Map person -> people.any { it.email == (person.email as String).toLowerCase() } }
                def added = ((sent.participants as List<Map>) - already).collect { Map person ->
                    participant(assessment.id as long, person.email as String, person.name as String ?: nameOf(person.email as String), OneViewStubApi.now(), false)
                }
                people.addAll(added)
                added.each { notify(app, assessment, 'INVITATION', it.email as String, "Invitation: Agile maturity self-assessment - ${app.teamName}") }
                count(assessment)
                json([added: added.size(), alreadyInvited: already*.email, participants: people,
                      delivery: [sent: 0, recorded: added.size(), failed: 0, detail: null]])
            }
        }
        api.on('DELETE', '/api/agile/assessments/(\\d+)/participants/(\\d+)') { RecordedRequest request, List<String> ids ->
            withAssessment(request, ids[0], 'MANAGE_PARTICIPANTS', true) { Map assessment, Map app, String viewer ->
                def people = participants[assessment.id as long]
                def person = people.find { it.id == ids[1] as long }
                if (person?.completedOn != null) {
                    return problem(409, 'Conflict', "${person.email} has already answered; the invitation cannot be taken back.")
                }
                people.remove(person)
                tokens.removeAll { it.value.participant.id == ids[1] as long }
                count(assessment)
                empty()
            }
        }
        api.on('POST', '/api/agile/assessments/(\\d+)/reminders') { RecordedRequest request, List<String> ids ->
            withAssessment(request, ids[0], 'SEND_REMINDERS', true) { Map assessment, Map app, String viewer ->
                def wanted = request.json()?.participantIds as List
                def pending = participants[assessment.id as long].findAll { it.completedOn == null && (wanted == null || it.id in wanted) }
                pending.each {
                    it.putAll(reminders: (it.reminders as int) + 1, remindedAt: OneViewStubApi.now())
                    notify(app, assessment, 'REMINDER', it.email as String, "Reminder: Agile maturity self-assessment - ${app.teamName}")
                }
                json([reminded: pending.size(), delivery: [sent: 0, recorded: pending.size(), failed: 0, detail: null]])
            }
        }
        api.get('/api/agile/assessments/(\\d+)/report-request/preview') { RecordedRequest request, List<String> ids ->
            withAssessment(request, ids[0], 'REQUEST_REPORT', false) { Map assessment, Map app, String viewer ->
                json([recipient: app.coachEmail ?: settings.coachEmail, copyTo: assessment.ownerEmail,
                      subject  : "Agile maturity report request - ${app.teamName} (${assessment.responded}/${assessment.invited} responses, ${Math.round(assessment.participationRate as double)}%)".toString(),
                      invited  : assessment.invited, responded: assessment.responded, participationRate: assessment.participationRate,
                      documents: [[kind: 'XLSX', fileName: "Agile maturity self-assessment - ${app.teamName} team.xlsx".toString()],
                                  [kind: 'DOCX', fileName: "${app.teamName} summary brief - DRAFT.docx".toString()],
                                  [kind: 'PPTX', fileName: "Agile maturity report - ${app.teamName} - DRAFT.pptx".toString()]]])
            }
        }
        api.on('POST', '/api/agile/assessments/(\\d+)/report-request') { RecordedRequest request, List<String> ids ->
            withAssessment(request, ids[0], 'REQUEST_REPORT', false) { Map assessment, Map app, String viewer ->
                def sent = request.json() as Map
                if (sent.version != assessment.version) {
                    return problem(409, 'Conflict', "The assessment of ${app.name} was changed by someone else")
                }
                if (assessment.status != 'READY_FOR_REVIEW') {
                    return problem(409, 'Conflict', "At least ${assessment.thresholdPercent}% participation is required to request a report.")
                }
                def results = fixture('agile-results-31.json') as Map
                assessment.putAll(stage: 'REPORT_REQUESTED', status: 'REPORT_REQUESTED', reportRequestedAt: OneViewStubApi.now(),
                        reportRequestedBy: viewer ?: ADMINISTRATOR, reportRecipient: sent.recipient, reportNote: sent.note, resultsVisible: true,
                        preliminary: true, overallScore: results.overall, overallLabel: results.overallLabel, satisfaction: results.satisfaction,
                        version: (assessment.version as long) + 1)
                notify(app, assessment, 'REPORT_REQUEST', sent.recipient as String, sent.subject as String ?: "Agile maturity report request - ${app.teamName}")
                json(assessment + [delivery: [sent: 0, recorded: 1, failed: 0, detail: null]])
            }
        }
        api.on('POST', '/api/agile/assessments/(\\d+)/review') { RecordedRequest request, List<String> ids ->
            withAssessment(request, ids[0], 'REVIEW_ASSESSMENT', false) { Map assessment, Map app, String viewer ->
                if (request.json().version != assessment.version) {
                    return problem(409, 'Conflict', "The assessment of ${app.name} was changed by someone else")
                }
                assessment.putAll(stage: 'UNDER_REVIEW', status: 'UNDER_REVIEW', reviewStartedAt: OneViewStubApi.now(),
                        reviewer: viewer ?: ADMINISTRATOR, version: (assessment.version as long) + 1)
                json(assessment + [delivery: null])
            }
        }
        api.on('POST', '/api/agile/assessments/(\\d+)/reports') { RecordedRequest request, List<String> ids ->
            withAssessment(request, ids[0], 'REVIEW_ASSESSMENT', false) { Map assessment, Map app, String viewer ->
                def name = (request.body =~ /filename="([^"]+)"/).with { it.find() ? it.group(1) : 'report.pdf' }
                def note = (request.body =~ /name="note"\r?\n\r?\n([^\r\n]*)/).with { it.find() ? it.group(1) : null }
                def report = [id: this.ids.incrementAndGet(), assessmentId: assessment.id, fileName: name, contentType: 'application/pdf',
                              size: request.body.length(), note: note, uploadedBy: viewer ?: ADMINISTRATOR, uploadedAt: OneViewStubApi.now()]
                reports.computeIfAbsent(assessment.id as long) { new CopyOnWriteArrayList<Map>() }.add(0, report)
                if (assessment.stage == 'UNDER_REVIEW') {
                    assessment.putAll(stage: 'COMPLETED', status: 'COMPLETED', completedAt: report.uploadedAt, preliminary: false,
                            validUntil: LocalDate.now().plusMonths(settings.validityMonths as long).toString(), version: (assessment.version as long) + 1)
                }
                assessment.reports = reports[assessment.id as long].size()
                notify(app, assessment, 'REPORT_UPLOADED', assessment.ownerEmail as String ?: ADMINISTRATOR, "Final report: Agile maturity self-assessment - ${app.teamName}")
                json(report, 201)
            }
        }
        api.get('/api/agile/reports/(\\d+)/content') { RecordedRequest request, List<String> ids ->
            def report = reports.values().flatten().find { it.id == ids[0] as long } as Map
            report ? StubResponse.file('application/pdf', report.fileName as String, '%PDF-1.4\n%%EOF\n')
                    : problem(404, 'Not found', "Report ${ids[0]} does not exist")
        }
        api.get('/api/agile/assessments/(\\d+)/documents/(xlsx|docx|pptx)') { RecordedRequest request, List<String> ids ->
            withAssessment(request, ids[0], 'VIEW_RESULTS', false) { Map assessment, Map app, String viewer ->
                if (!(assessment.stage in CLOSED)) {
                    return problem(409, 'Conflict', RESULTS_LOCKED)
                }
                def types = [xlsx: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
                             docx: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
                             pptx: 'application/vnd.openxmlformats-officedocument.presentationml.presentation']
                StubResponse.file(types[ids[1]], "Agile maturity self-assessment - ${app.teamName}.${ids[1]}".toString(), 'PK')
            }
        }
        api.on('POST', '/api/agile/assessments/(\\d+)/cancel') { RecordedRequest request, List<String> ids ->
            withAssessment(request, ids[0], 'START_ASSESSMENT', false) { Map assessment, Map app, String viewer ->
                if (request.json().version != assessment.version) {
                    return problem(409, 'Conflict', "The assessment of ${app.name} was changed by someone else")
                }
                assessment.putAll(stage: 'CANCELLED', status: 'NOT_STARTED', cancelledAt: OneViewStubApi.now(), version: (assessment.version as long) + 1)
                json(assessment + [delivery: null])
            }
        }
    }

    private StubResponse withAssessment(RecordedRequest request, String id, String permission, boolean open, Closure<StubResponse> action) {
        def assessment = assessment(id)
        if (!assessment) {
            return problem(404, 'Not found', "Assessment $id does not exist")
        }
        withProduct(request, assessment.productId as String, permission) { Map app, String viewer ->
            if (open && assessment.stage != 'IN_PROGRESS') {
                return problem(409, 'Conflict', "The assessment of ${app.name} is not in progress.")
            }
            action(assessment, app, viewer)
        }
    }

    private void installMetrics() {
        api.get('/api/agile/metrics/catalogue') { json(fixture('agile-catalogue.json')) }
        api.get('/api/agile/products/(\\d+)/metrics') { RecordedRequest request, List<String> ids ->
            withProduct(request, ids[0], 'VIEW_PRODUCT') { Map app, String viewer -> json(metrics[app.productId as long] ?: []) }
        }
        api.on('PUT', '/api/agile/products/(\\d+)/metrics/([A-Z0-9]+)') { RecordedRequest request, List<String> ids ->
            withProduct(request, ids[0], 'MANAGE_METRICS') { Map app, String viewer ->
                def sent = request.json() as Map
                def uses = metrics.computeIfAbsent(app.productId as long) { new CopyOnWriteArrayList<Map>() }
                def use = uses.find { it.metricCode == ids[1] }
                if ((use?.version) != sent.version) {
                    return problem(409, 'Conflict', "The use of metric ${ids[1]} was changed by someone else")
                }
                if (!use) {
                    use = [metricCode: ids[1], measurements: [], version: null]
                    uses << use
                }
                use.putAll(sent.subMap(['status', 'owner', 'implementedSince', 'notes', 'unit', 'target', 'betterWhen', 'evidence']))
                use.putAll(version: OneViewStubApi.nextVersion(use.version), updatedAt: OneViewStubApi.now())
                json(metricOrder(use))
            }
        }
        api.on('DELETE', '/api/agile/products/(\\d+)/metrics/([A-Z0-9]+)/measurements/([0-9-]+)') { RecordedRequest request, List<String> ids ->
            withProduct(request, ids[0], 'MANAGE_METRICS') { Map app, String viewer ->
                def use = (metrics[app.productId as long] ?: []).find { it.metricCode == ids[1] }
                if (!use) {
                    return problem(404, 'Not found', "${app.name} does not use metric ${ids[1]}")
                }
                use.putAll(measurements: (use.measurements as List<Map>).findAll { it.date != ids[2] },
                        version: OneViewStubApi.nextVersion(use.version), updatedAt: OneViewStubApi.now())
                json(metricOrder(use))
            }
        }
        api.on('PUT', '/api/agile/products/(\\d+)/metrics/([A-Z0-9]+)/measurements/([0-9-]+)') { RecordedRequest request, List<String> ids ->
            withProduct(request, ids[0], 'MANAGE_METRICS') { Map app, String viewer ->
                def use = (metrics[app.productId as long] ?: []).find { it.metricCode == ids[1] }
                if (!use) {
                    return problem(404, 'Not found', "${app.name} does not use metric ${ids[1]}")
                }
                def kept = (use.measurements as List<Map>).findAll { it.date != ids[2] } + [[date: ids[2], value: request.json().value]]
                use.putAll(measurements: kept.sort { it.date }, version: OneViewStubApi.nextVersion(use.version), updatedAt: OneViewStubApi.now())
                json(metricOrder(use))
            }
        }
    }

    private void installAdministration() {
        api.on('PUT', '/api/agile/questions/(\\d+)/variants/(\\d+)') { RecordedRequest request, List<String> ids ->
            def question = (model.categories as List<Map>).collectMany { it.questions as List<Map> }.find { it.id == ids[0] as long }
            def sent = request.json() as Map
            question.variants = (question.variants as int) + 1
            json(sent.findAll { it.key != 'version' } + [questionId: question.id, departmentId: ids[1] as long,
                                                         departmentName: api.departmentName(ids[1] as int), version: 0])
        }
        api.on('DELETE', '/api/agile/questions/(\\d+)/variants/(\\d+)') { empty() }
        api.get('/api/agile/settings') { json(settings) }
        api.on('PUT', '/api/agile/settings') { RecordedRequest request ->
            def sent = request.json() as Map
            if (sent.version != settings.version) {
                return problem(409, 'Conflict', 'The settings of Agile COE were changed by someone else')
            }
            settings.putAll(sent.subMap(['participationThreshold', 'validityMonths', 'reminderAfterDays', 'responseDays', 'coachEmail',
                                         'portalUrl', 'invitationText']))
            settings.version = OneViewStubApi.nextVersion(settings.version)
            json(settings)
        }
        api.on('POST', '/api/agile/settings/delivery-test') { json([delivery: 'RECORDED', detail: RECORDED]) }
        api.get('/api/agile/departments') { json(departments()) }
        api.on('PUT', '/api/agile/departments/(\\d+)') { RecordedRequest request, List<String> ids ->
            def id = ids[0] as long
            def current = departments().find { it.departmentId == id }
            if (!current) {
                return problem(404, 'Not found', "Department $id does not exist")
            }
            def sent = request.json() as Map
            if (sent.version != current.version) {
                return problem(409, 'Conflict', "The pillar of ${current.name} was changed by someone else")
            }
            pillars[id] = [pillar: sent.pillar, version: OneViewStubApi.nextVersion(current.version)]
            json(departments().find { it.departmentId == id })
        }
        api.get('/api/agile/applications') { RecordedRequest request -> json(applications.collect { application(it, viewer(request)) }) }
        api.get('/api/agile/applications/(\\d+)') { RecordedRequest request, List<String> ids ->
            def app = applicationOf(ids[0])
            app ? json(application(app, viewer(request))) : problem(404, 'Not found', "Product ${ids[0]} does not exist")
        }
        api.on('PUT', '/api/agile/applications/(\\d+)') { RecordedRequest request, List<String> ids ->
            def team = applicationOf(ids[0])
            if (!team) {
                return problem(404, 'Not found', "Product ${ids[0]} does not exist")
            }
            def sent = request.json() as Map
            if (sent.version != team.version) {
                return problem(409, 'Conflict', "The team of ${team.name} was changed by someone else")
            }
            team.putAll(sent.subMap(['enabled', 'teamName', 'framework', 'coach', 'coachEmail']))
            team.putAll(setUp: true, version: OneViewStubApi.nextVersion(team.version), updatedAt: OneViewStubApi.now())
            json(application(team, null))
        }
        installQuestionnaire()
        installRoles()
    }

    private void installQuestionnaire() {
        api.on('POST', '/api/agile/categories') { RecordedRequest request ->
            def sent = request.json() as Map
            def category = sent.subMap(['code', 'name', 'description', 'position', 'active']) + [id: ids.incrementAndGet(), version: 0, questions: []]
            (model.categories as List<Map>) << category
            json(category.findAll { it.key != 'questions' }, 201)
        }
        api.on('PUT', '/api/agile/categories/(\\d+)') { RecordedRequest request, List<String> ids ->
            def category = (model.categories as List<Map>).find { it.id == ids[0] as long }
            if (!category) {
                return problem(404, 'Not found', "Category ${ids[0]} does not exist")
            }
            def sent = request.json() as Map
            if (sent.version != category.version) {
                return problem(409, 'Conflict', "The category ${category.name} was changed by someone else")
            }
            category.putAll(sent.subMap(['code', 'name', 'description', 'position', 'active']))
            category.version = OneViewStubApi.nextVersion(category.version)
            json(category.findAll { it.key != 'questions' })
        }
        api.on('DELETE', '/api/agile/categories/(\\d+)') { RecordedRequest request, List<String> ids ->
            def category = (model.categories as List<Map>).find { it.id == ids[0] as long }
            if (category?.questions) {
                return problem(409, 'Conflict', "${category.name} still has questions. Move or delete them first, or make the category inactive.")
            }
            (model.categories as List<Map>).removeIf { it.id == ids[0] as long }
            empty()
        }
        api.on('POST', '/api/agile/questions') { RecordedRequest request ->
            def sent = request.json() as Map
            def category = (model.categories as List<Map>).find { it.id == sent.categoryId }
            def question = sent.findAll { it.key != 'version' } + [id: ids.incrementAndGet(), variants: 0, version: 0]
            (category.questions as List<Map>) << question
            json(question, 201)
        }
        api.on('PUT', '/api/agile/questions/(\\d+)') { RecordedRequest request, List<String> ids ->
            def question = (model.categories as List<Map>).collectMany { it.questions as List<Map> }.find { it.id == ids[0] as long }
            def sent = request.json() as Map
            if (sent.version != question.version) {
                return problem(409, 'Conflict', "The question ${question.code} was changed by someone else")
            }
            question.putAll(sent.findAll { it.key != 'version' })
            question.version = OneViewStubApi.nextVersion(question.version)
            json(question)
        }
        api.on('DELETE', '/api/agile/questions/(\\d+)') { RecordedRequest request, List<String> ids ->
            (model.categories as List<Map>).each { (it.questions as List<Map>).removeIf { it.id == ids[0] as long } }
            empty()
        }
        api.get('/api/agile/questions/(\\d+)/variants') { json([]) }
    }

    private void installRoles() {
        api.get('/api/agile/roles') { json(roles()) }
        api.on('POST', '/api/agile/roles/assignments') { RecordedRequest request ->
            def sent = request.json() as Map
            def assignment = assignment(ids.incrementAndGet(), sent, 0)
            assignments << assignment
            json(assignment, 201)
        }
        api.on('PUT', '/api/agile/roles/assignments/(\\d+)') { RecordedRequest request, List<String> ids ->
            def current = assignments.find { it.id == ids[0] as long }
            def sent = request.json() as Map
            if (!current || sent.version != current.version) {
                return problem(409, 'Conflict', 'The role was changed by someone else')
            }
            def changed = assignment(current.id as long, sent, (current.version as long) + 1)
            assignments.set(assignments.indexOf(current), changed)
            json(changed)
        }
        api.on('DELETE', '/api/agile/roles/assignments/(\\d+)') { RecordedRequest request, List<String> ids ->
            assignments.removeIf { it.id == ids[0] as long }
            empty()
        }
        api.on('PUT', '/api/agile/roles/matrix') { RecordedRequest request ->
            (request.json().entries as List<Map>).each { Map entry ->
                matrix.find { it.role == entry.role && it.permission == entry.permission }?.allowed = entry.allowed
            }
            json(roles())
        }
    }

    private Map assignment(long id, Map sent, long version) {
        def department = sent.departmentId == null ? null : api.departmentName(sent.departmentId)
        def product = sent.productId == null ? null : applicationOf(sent.productId as String)?.name
        [id     : id, email: (sent.email as String).trim().toLowerCase(), role: sent.role, pillar: sent.pillar,
         departmentId: sent.departmentId, departmentName: department, productId: sent.productId, productName: product,
         version: version]
    }

    Map roles() {
        [assignments: assignments.sort(false) { a, b -> a.email <=> b.email ?: a.id <=> b.id }, matrix: matrix]
    }

    List<Map> departments() {
        api.departments.sort(false) { (it.name as String).toLowerCase() }.collect { Map department ->
            def own = pillars[department.id as long] ?: [pillar: null, version: null]
            [departmentId: department.id, name: department.name, pillar: own.pillar,
             productCount: applications.count { it.departmentId == department.id }, version: own.version]
        }
    }

    String pillarOf(Object departmentId) {
        departmentId == null ? null : pillars[departmentId as long]?.pillar
    }

    String viewer(RecordedRequest request) {
        request.headers?.get(VIEW_AS)?.trim()?.toLowerCase() ?: null
    }

    List<Map> rolesOf(String viewer) {
        assignments.findAll { it.email == viewer }
    }

    Set<String> allowed(String role) {
        matrix.findAll { it.role == role && it.allowed }*.permission as Set<String>
    }

    Set<String> permissions(String viewer, Map app) {
        if (viewer == null) {
            return (model.permissions as List<Map>)*.key as Set<String>
        }
        rolesOf(viewer).findAll { Map role ->
            app == null ? (role.pillar == null && role.departmentId == null && role.productId == null)
                    : role.productId != null ? role.productId == app.productId
                    : role.departmentId != null ? role.departmentId == app.departmentId
                    : role.pillar == null || role.pillar == pillarOf(app.departmentId)
        }.collectMany { allowed(it.role as String) } as Set<String>
    }

    boolean executive(String viewer) {
        viewer == null || rolesOf(viewer).any { 'VIEW_EXECUTIVE_DASHBOARD' in allowed(it.role as String) }
    }

    Map access(String viewer) {
        def people = assignments*.email.unique().sort()
        if (viewer == null) {
            return [user: [email: ADMINISTRATOR, displayName: 'Mateusz Matan'], viewingAs: null, administrator: true, roles: [],
                    executive: true, configure: true, people: people]
        }
        def roles = rolesOf(viewer).collect { Map role ->
            role.subMap(['role', 'pillar', 'departmentId', 'departmentName', 'productId', 'productName']) +
                    [departmentDashboard: 'VIEW_DEPARTMENT_DASHBOARD' in allowed(role.role as String)]
        }
        [user     : [email: viewer, displayName: viewer], viewingAs: viewer, administrator: false, roles: roles,
         executive: executive(viewer), configure: rolesOf(viewer).any { 'CONFIGURE' in allowed(it.role as String) }, people: people]
    }

    private StubResponse withProduct(RecordedRequest request, String id, String permission, Closure<StubResponse> action) {
        def app = applicationOf(id)
        if (!app) {
            return problem(404, 'Not found', "Product $id does not exist")
        }
        def viewer = viewer(request)
        if (!(permission in permissions(viewer, app))) {
            return problem(403, 'Forbidden', "You do not have access to this product. You need the permission ${label(permission)}.")
        }
        action(app, viewer)
    }

    String label(String permission) {
        (model.permissions as List<Map>).find { it.key == permission }?.label
    }

    Map applicationOf(Object id) {
        applications.find { it.productId == id as long }
    }

    Map application(Map app, String viewer) {
        def shown = 'VIEW_PRODUCT' in permissions(viewer, app)
        app + [pillar: pillarOf(app.departmentId), status: shown ? statusOf(app.productId as long) : null,
               coach : shown ? app.coach : null, coachEmail: shown ? app.coachEmail : null]
    }

    Map current(long productId) {
        (assessments[productId] ?: []).find { it.stage != 'CANCELLED' }
    }

    Map assessment(Object id) {
        assessments.values().flatten().find { it.id == id as long } as Map
    }

    String statusOf(long productId) {
        current(productId)?.status ?: 'NOT_STARTED'
    }

    Map completed(long productId) {
        (assessments[productId] ?: []).find { it.status == 'COMPLETED' }
    }

    Map scored(long productId) {
        (assessments[productId] ?: []).find { it.stage in CLOSED && it.overallScore != null }
    }

    Map dashboard(Map app, String viewer) {
        def productId = app.productId as long
        def history = (assessments[productId] ?: []).findAll { it.stage != 'CANCELLED' }
        [product            : [productId: app.productId, name: app.name, code: app.code, apolloId: app.apolloId, departmentId: app.departmentId,
                               departmentName: app.departmentName, pillar: pillarOf(app.departmentId), enabled: app.enabled,
                               teamName: app.teamName, framework: app.framework, coach: app.coach, coachEmail: app.coachEmail, sample: false],
         status             : statusOf(productId), current: current(productId), history: history,
         nextAssessmentDueOn: completed(productId)?.validUntil,
         settings           : settings.subMap(['participationThreshold', 'minimumResponses', 'validityMonths', 'validityConfirmed',
                                               'reminderAfterDays', 'responseDays', 'coachEmail', 'invitationText']),
         myQuestionnaire    : null, permissions: permissions(viewer, app) as List]
    }

    private StubResponse requestAssessment(Map app, String viewer, Map sent) {
        def productId = app.productId as long
        if (current(productId)?.status in OPEN) {
            return problem(409, 'Conflict', "An assessment of ${app.name} is already open.")
        }
        def assessment = assessmentOf(productId, 'agile-assessment-requested.json')
        assessment.putAll(requestedAt: OneViewStubApi.now(), requestedBy: viewer ?: ADMINISTRATOR, requestNote: sent?.note)
        assessments.computeIfAbsent(productId) { new CopyOnWriteArrayList<Map>() }.add(0, assessment)
        notify(app, assessment, 'ASSESSMENT_REQUESTED', app.coachEmail ?: settings.coachEmail,
                "Assessment requested: Agile maturity self-assessment - ${app.teamName}")
        json(assessment + [delivery: [sent: 0, recorded: 1, failed: 0, detail: null]], 201)
    }

    private StubResponse startAssessment(Map app, String viewer, Map sent) {
        def productId = app.productId as long
        def open = current(productId)
        if (open != null && open.status != 'REQUESTED' && open.status in OPEN) {
            return problem(409, 'Conflict', "An assessment of ${app.name} is already open.")
        }
        def created = open?.status != 'REQUESTED'
        def assessment = created ? assessmentOf(productId, 'agile-assessment-requested.json') : open
        def now = OneViewStubApi.now()
        def owner = sent.ownerEmail ?: viewer ?: ADMINISTRATOR
        assessment.putAll(stage: 'IN_PROGRESS', status: 'IN_PROGRESS', startedAt: now, startedBy: viewer ?: ADMINISTRATOR, ownerEmail: owner,
                dueOn: sent.dueOn ?: LocalDate.now().plusDays(settings.responseDays as long).toString(),
                invitationText: sent.invitationText ?: settings.invitationText, version: (assessment.version as long) + 1)
        if (created) {
            assessment.putAll(requestedAt: now, requestedBy: viewer ?: ADMINISTRATOR)
            assessments.computeIfAbsent(productId) { new CopyOnWriteArrayList<Map>() }.add(0, assessment)
        }
        def people = (sent.participants as List<Map>).collect { Map person ->
            participant(assessment.id as long, person.email as String, person.name as String ?: nameOf(person.email as String), now, false)
        }
        participants[assessment.id as long] = new CopyOnWriteArrayList<Map>(people)
        people.each { notify(app, assessment, 'INVITATION', it.email as String, "Invitation: Agile maturity self-assessment - ${app.teamName}") }
        count(assessment)
        json(assessment + [delivery: [sent: 0, recorded: people.size(), failed: 0, detail: null]], created ? 201 : 200)
    }

    private Map participant(long assessmentId, String email, String name, String invitedAt, boolean done) {
        def token = UUID.nameUUIDFromBytes("$assessmentId/$email".bytes).toString().replace('-', '') + 'Ab'
        def person = [id        : ids.incrementAndGet(), email: email.toLowerCase(), name: name, invitedAt: invitedAt,
                      completedOn: done ? LocalDate.now().minusDays(1).toString() : null, reminders: 0, remindedAt: null,
                      link      : done ? null : "/agile/questionnaire/$token".toString()]
        tokens[token] = [assessmentId: assessmentId, participant: person]
        person
    }

    static String nameOf(String email) {
        email.takeWhile { it != '@' }.split(/[._]/).collect { it.capitalize() }.join(' ')
    }

    private void notify(Map app, Map assessment, String kind, String recipient, String subject) {
        notifications.computeIfAbsent(app.productId as long) { new CopyOnWriteArrayList<Map>() }.add(0,
                [id        : ids.incrementAndGet(), assessmentId: assessment.id, kind: kind, recipient: recipient, copyTo: null,
                 subject   : subject, body: "Hi,\n\n${subject}.\n\nYour personal survey link:\n[personal link, sent only to the participant]".toString(),
                 attachments: [], delivery: 'RECORDED', deliveryDetail: RECORDED, createdAt: OneViewStubApi.now(),
                 createdBy : ADMINISTRATOR])
    }

    private Map assessmentOf(long productId, String template) {
        def assessment = new LinkedHashMap(fixture(template) as Map)
        assessment.putAll(id: ids.incrementAndGet(), productId: productId, thresholdPercent: settings.participationThreshold,
                minimumResponses: settings.minimumResponses)
        assessments.computeIfAbsent(productId) { new CopyOnWriteArrayList<Map>() }
        assessment
    }

    private void count(Map assessment) {
        def people = participants[assessment.id as long] ?: []
        def invited = people.size()
        def responded = people.count { it.completedOn != null } as int
        def threshold = assessment.thresholdPercent as int
        def reached = invited > 0 && responded * 100 >= threshold * invited
        def needed = invited == 0 ? 0 : Math.max(0, (int) Math.ceil(threshold * invited / 100.0d) - responded)
        assessment.putAll(invited: invited, responded: responded,
                participationRate: invited ? Math.round(responded * 1000.0d / invited) / 10.0d : null,
                thresholdReached: reached, responsesNeeded: needed)
        if (assessment.stage == 'IN_PROGRESS') {
            assessment.status = reached && responded >= (assessment.minimumResponses as int) ? 'READY_FOR_REVIEW' : 'IN_PROGRESS'
        }
    }

    private StubResponse results(long assessmentId) {
        def assessment = assessment(assessmentId)
        if (!assessment) {
            return problem(404, 'Not found', "Assessment $assessmentId does not exist")
        }
        if (!(assessment.stage in CLOSED)) {
            return problem(409, 'Conflict', RESULTS_LOCKED)
        }
        def results = fixture('agile-results-31.json') as Map
        json(results + [assessmentId: assessmentId, responses: assessment.responded, invited: assessment.invited,
                        overall     : assessment.overallScore, overallLabel: assessment.overallLabel, satisfaction: assessment.satisfaction])
    }

    Map questionnaire(Map app, String token, String state, String dueOn) {
        (fixture('agile-questionnaire.json') as Map) + [token  : token, state: state, dueOn: dueOn,
                                                         product: [name: app.name, teamName: app.teamName, departmentName: app.departmentName,
                                                                   pillar: pillarOf(app.departmentId)]]
    }

    private StubResponse questionnaireOf(String token) {
        def invitation = tokens[token]
        if (!invitation) {
            return problem(404, 'Not found', LINK_UNKNOWN)
        }
        def assessment = assessment(invitation.assessmentId)
        def state = invitation.participant.completedOn != null ? 'COMPLETED' : assessment.stage == 'IN_PROGRESS' ? 'OPEN' : 'CLOSED'
        json(questionnaire(applicationOf(assessment.productId as String), token, state, assessment.dueOn as String))
    }

    private StubResponse respond(String token, Map sent) {
        def invitation = tokens[token]
        if (!invitation) {
            return problem(404, 'Not found', LINK_UNKNOWN)
        }
        def assessment = assessment(invitation.assessmentId)
        if (invitation.participant.completedOn != null) {
            return problem(409, 'Conflict', 'You have already answered this questionnaire.')
        }
        if (assessment.stage != 'IN_PROGRESS') {
            return problem(409, 'Conflict', 'This questionnaire is closed.')
        }
        invitation.participant.putAll(completedOn: LocalDate.now().toString(), link: null)
        invitation.responses = sent
        count(assessment)
        json([state: 'COMPLETED'], 201)
    }

    Map row(Map app, String viewer) {
        def productId = app.productId as long
        def now = current(productId)
        def score = scored(productId)
        def done = completed(productId)
        [productId     : app.productId, name: app.name, code: app.code, apolloId: app.apolloId, teamName: app.teamName,
         status        : statusOf(productId), assessmentId: now?.id, invited: now?.invited ?: 0, responded: now?.responded ?: 0,
         participationRate: now?.participationRate, maturity: score?.overallScore, maturityLabel: score?.overallLabel,
         preliminary   : score != null && score.status != 'COMPLETED', lastAssessmentOn: done?.completedAt?.toString()?.take(10),
         nextAssessmentDueOn: done?.validUntil, permissions: permissions(viewer, app) as List, open: now?.status in OPEN]
    }

    Map totals(List<Map> rows) {
        def scores = rows*.maturity.findAll { it != null }
        def average = scores ? Math.round((scores.sum() as double) * 100 / scores.size()) / 100.0d : null
        def invited = rows.sum { it.invited } ?: 0
        def responded = rows.sum { it.responded } ?: 0
        [products         : rows.size(), requested: rows.count { it.status == 'REQUESTED' },
         inProgress       : rows.count { it.status in IN_PROGRESS }, completed: rows.count { it.status == 'COMPLETED' },
         overdue          : rows.count { it.status == 'OVERDUE' }, notStarted: rows.count { it.status == 'NOT_STARTED' },
         averageMaturity  : average, maturityLabel: labelOf(average),
         participationRate: invited ? Math.round(responded * 1000.0d / invited) / 10.0d : null]
    }

    static String labelOf(Double score) {
        score == null ? null : LABELS[LIMITS.findIndexOf { score < it }.with { it < 0 ? 4 : it }]
    }

    static List<Map> distribution(List<Map> rows) {
        STATUSES.collect { [status: it, products: rows.count { row -> row.status == it }] }
    }

    List<Map> categories(List<Map> rows, List<Map> comparison) {
        def scoredRows = rows.findAll { it.maturity != null }
        def results = fixture('agile-results-31.json') as Map
        (results.categories as List<Map>).collect { Map category ->
            [categoryId: category.categoryId, code: category.code, name: category.name,
             average   : scoredRows ? category.average : null,
             comparison: comparison == null ? null : comparison.find { it.categoryId == category.categoryId }?.average]
        }
    }

    List<Map> productRows(String viewer, Closure<Boolean> scope, Map params) {
        applications.findAll { it.enabled && scope(it) && 'VIEW_PRODUCT' in permissions(viewer, it) }
                .sort { (it.name as String).toLowerCase() }
                .collect { row(it, viewer) }
                .findAll { !params.status || it.status == params.status }
    }

    StubResponse executive(String viewer, Map params) {
        if (!executive(viewer)) {
            return problem(403, 'Forbidden', 'You need the permission View executive dashboard.')
        }
        def frame = fixture('agile-dashboard-frame.json') as Map
        def rows = productRows(viewer, { Map app -> !params.pillar || pillarOf(app.departmentId) == params.pillar }, params)
        def taking = api.departments.findAll { Map department -> applications.any { it.enabled && it.departmentId == department.id } }
                .sort { (it.name as String).toLowerCase() }
        def departments = taking.findAll { !params.pillar || pillarOf(it.id) == params.pillar }.collect { Map department ->
            def own = productRows(viewer, { Map app -> app.departmentId == department.id }, params)
            [departmentId: department.id, name: department.name, pillar: pillarOf(department.id), totals: totals(own)]
        }
        def scores = rows.findAll { it.maturity != null }
        json([period              : params.period ?: frame.period, periods: frame.periods,
              pillars             : taking.collect { pillarOf(it.id) }.findAll().unique(),
              totals              : totals(rows), statusDistribution: distribution(rows), categories: categories(rows, null),
              maturityByDepartment: departments.collect { [departmentId: it.departmentId, name: it.name, average: it.totals.averageMaturity] },
              completionTrend     : frame.completionTrend,
              maturityDistribution: (0..4).collect { level ->
                  [level: level, label: LABELS[level], products: scores.count { labelOf(it.maturity as double) == LABELS[level] }]
              },
              sample              : false, departments: departments])
    }

    StubResponse department(String viewer, long departmentId, Map params) {
        def department = api.departments.find { it.id == departmentId }
        if (!department) {
            return problem(404, 'Not found', "Department $departmentId does not exist")
        }
        def scope = viewer == null || executive(viewer) || rolesOf(viewer).any {
            it.departmentId == departmentId && 'VIEW_DEPARTMENT_DASHBOARD' in allowed(it.role as String)
        }
        if (!scope) {
            return problem(403, 'Forbidden', 'You do not have access to this department. You need the permission View department dashboard.')
        }
        def frame = fixture('agile-dashboard-frame.json') as Map
        def rows = productRows(viewer, { Map app -> app.departmentId == departmentId }, params)
        def everyone = productRows(viewer, { true }, [:])
        json([department        : [departmentId: departmentId, name: department.name, pillar: pillarOf(departmentId)],
              period            : params.period ?: frame.period, periods: frame.periods, totals: totals(rows),
              statusDistribution: distribution(rows), categories: categories(rows, categories(everyone, null)), sample: false,
              products          : rows, permissions: permissions(viewer, [productId: -1, departmentId: departmentId]) as List])
    }

    StubResponse summary(RecordedRequest request) {
        def viewer = viewer(request)
        def departmentId = request.params().departmentId as Long
        def productId = request.params().productId as Long
        def scoped = applications.findAll {
            productId != null ? it.productId == productId : (departmentId == null || it.departmentId == departmentId)
        }
        def seen = scoped.findAll { 'VIEW_PRODUCT' in permissions(viewer, it) }
        if (productId != null && !seen) {
            return problem(403, 'Forbidden', 'You do not have access to this product. You need the permission View product.')
        }
        def rows = seen.findAll { it.enabled }.collect { row(it, viewer) }
        def totals = totals(rows)
        json([products       : rows.size(), notTakingPart: seen.count { !it.enabled }, inProgress: totals.inProgress,
              completed      : totals.completed, overdue: totals.overdue, averageMaturity: totals.averageMaturity,
              maturityLabel  : totals.maturityLabel, sample: false])
    }

    static Map metricOrder(Map use) {
        [metricCode: use.metricCode, status: use.status, owner: use.owner, implementedSince: use.implementedSince, notes: use.notes,
         unit      : use.unit, target: use.target, betterWhen: use.betterWhen, evidence: use.evidence ?: [],
         measurements: use.measurements ?: [], version: use.version, updatedAt: use.updatedAt]
    }
}
