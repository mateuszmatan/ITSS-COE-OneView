package com.bbh.itss.coe.oneview.regression

import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome
import com.bbh.itss.coe.oneview.support.OneViewClient
import com.bbh.itss.coe.oneview.support.OneViewSpecification

import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

import static com.bbh.itss.coe.oneview.support.ApiJson.product
import static com.bbh.itss.coe.oneview.support.ApiJson.service

class AgileAssessmentRegressionSpec extends OneViewSpecification {

    static final String VIEW_AS = 'X-OneView-View-As'
    static final String TOKEN = /[A-Za-z0-9_-]{43}/
    static final String LINK = '/agile/questionnaire/'
    static final String RECORDED = 'Recorded, not sent: no delivery address is configured for Agile COE.'
    static final String STALE = 'The record was changed by someone else in the meantime. Reload it and apply your change again.'
    static final String HIDDEN = 'Results are shown once the report is requested. Requesting the report closes ' +
            'the questionnaire, so nobody can work out one person\'s answers from changes in the results.'
    static final String PERSONAL_LINK = '[personal link, sent only to the participant]'
    static final String SUBMITTED = 'This questionnaire was already submitted.'
    static final String CLOSED = 'This assessment no longer takes responses.'
    static final String SURVEY = 'Agile maturity self-assessment - '
    static final String NOT_SENT = DeliveryOutcome.NOT_SENT
    static final List<String> ASSESSMENT = ['id', 'productId', 'stage', 'status', 'requestedAt', 'requestedBy',
                                            'requestNote', 'startedAt', 'startedBy', 'ownerEmail', 'dueOn',
                                            'invitationText', 'thresholdPercent', 'minimumResponses', 'invited',
                                            'responded',
                                            'participationRate', 'thresholdReached', 'responsesNeeded',
                                            'thresholdReachedAt', 'reportRequestedAt', 'reportRequestedBy',
                                            'reportRecipient', 'reportNote', 'reviewStartedAt', 'reviewer',
                                            'completedAt', 'validUntil', 'cancelledAt', 'resultsVisible',
                                            'preliminary', 'overallScore', 'overallLabel', 'satisfaction', 'reports',
                                            'version']
    static final List<String> PARTICIPANT = ['id', 'email', 'name', 'invitedAt', 'completedOn', 'reminders',
                                             'remindedAt', 'link']
    static final List<String> NOTIFICATION = ['id', 'assessmentId', 'kind', 'recipient', 'copyTo', 'subject', 'body',
                                              'attachments', 'delivery', 'deliveryDetail', 'createdAt', 'createdBy']
    static final List<String> RESULTS = ['assessmentId', 'preliminary', 'responses', 'invited', 'overall',
                                         'overallLabel', 'satisfaction', 'satisfactionDistribution', 'categories',
                                         'distribution', 'unknown', 'uncertainPercent', 'previous',
                                         'supportTopics', 'comments', 'supportTexts']
    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern('dd MMM yyyy', Locale.ENGLISH)

    Map department
    Map ledger
    String owner
    String coach
    String lead
    List<Map> roles = []

    def setup() {
        department = api.post('/api/departments', [name: "Assessments ${uniqueCode()}".toString()]).json as Map
        def code = uniqueCode('AGL')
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

    def "an assessment is requested, started, answered by the team until the threshold, reported on and cancelled"() {
        given:
        def anna = person('anna')
        def jan = person('jan')
        def eva = person('eva')
        def dave = person('dave')
        def today = LocalDate.now(ZoneOffset.UTC)

        when: 'the system owner requests an assessment'
        def requested = viewedAs(owner).post("/api/agile/products/$ledger.id/assessments", [note: ' Before PI 7 '])
        def second = viewedAs(coach).post("/api/agile/products/$ledger.id/assessments", [note: null])

        then:
        requested.status == 201
        requested.json.keySet() == (ASSESSMENT + 'delivery') as Set
        requested.json.delivery == [sent: 0, recorded: 1, failed: 0, detail: null]
        requested.json.subMap(['productId', 'stage', 'status', 'requestedBy', 'requestNote', 'startedAt', 'dueOn',
                               'thresholdPercent', 'invited', 'responded', 'participationRate', 'thresholdReached',
                               'resultsVisible', 'preliminary', 'overallScore', 'overallLabel', 'satisfaction',
                               'reports', 'version']) ==
                [productId     : ledger.id, stage: 'REQUESTED', status: 'REQUESTED', requestedBy: owner,
                 requestNote   : 'Before PI 7', startedAt: null, dueOn: null, thresholdPercent: 70, invited: 0,
                 responded     : 0, participationRate: null, thresholdReached: false, resultsVisible: false,
                 preliminary   : true, overallScore: null, overallLabel: null, satisfaction: null, reports: 0,
                 version       : 0]
        requested.json.requestedAt ==~ /\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z/
        second.status == 409
        second.json.detail == "An assessment of ${ledger.name} is already open.".toString()

        and: 'the system owners of the product hear about it; nothing claims it was sent'
        def request = notifications().first()
        request.keySet() == NOTIFICATION as Set
        request.assessmentId == requested.json.id
        request.kind == 'ASSESSMENT_REQUEST'
        request.recipient.split('; ').contains(owner)
        request.copyTo == null
        request.subject == 'Assessment request: ' + SURVEY + 'Ledger Squad'
        request.body == "Hi,\n\n$owner requested an Agile maturity self-assessment of ${ledger.name} (team Ledger " +
                'Squad).\n\nNote: Before PI 7\n\nOpen the product in Agile COE and choose "Start assessment" to ' +
                'invite the team.'
        request.attachments == []
        request.delivery == 'RECORDED'
        request.deliveryDetail == RECORDED
        request.createdBy == owner
        request.createdAt ==~ /\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z/
        productPage().status == 'REQUESTED'

        when: 'the system owner starts it with the defaults and invites three people'
        def started = viewedAs(owner).post("/api/agile/products/$ledger.id/assessments/start", [dueOn: null,
                ownerEmail: null, invitationText: null, participants: [
                [email: " ${anna.toUpperCase()} ".toString(), name: 'Anna'],
                [email: "Jan <$jan>; $eva".toString(), name: null]]])

        then:
        started.status == 200
        started.json.subMap(['id', 'stage', 'status', 'startedBy', 'ownerEmail', 'dueOn', 'invitationText',
                             'thresholdPercent', 'invited', 'responded', 'participationRate', 'responsesNeeded',
                             'version']) ==
                [id              : requested.json.id, stage: 'IN_PROGRESS', status: 'IN_PROGRESS', startedBy: owner,
                 ownerEmail      : owner, dueOn: today.plusDays(14).toString(),
                 invitationText  : api.get('/api/agile/settings').json.invitationText, thresholdPercent: 70,
                 invited         : 3, responded: 0, participationRate: 0.0, responsesNeeded: 3, version: 1]

        when: 'one more person is invited, one is invited again and a wrong address is refused'
        def wrong = viewedAs(owner).post("/api/agile/assessments/$started.json.id/participants",
                [participants: [[email: 'not-an-address', name: null], [email: ' ', name: null]], message: null])
        def invited = viewedAs(owner).post("/api/agile/assessments/$started.json.id/participants",
                [participants: [[email: anna, name: null], [email: dave, name: 'Dave']], message: 'Join us, Dave.'])
        def tokens = invited.json.participants.collectEntries { [(it.email): it.link - LINK] }

        then:
        wrong.status == 400
        wrong.json.errors == [
                [field: 'participants[0].email', message: 'not-an-address is not an e-mail address such as name@bbh.com'],
                [field: 'participants[1].email', message: 'enter the e-mail address of the person']]
        invited.status == 200
        invited.json.added == 1
        invited.json.alreadyInvited == [anna]
        invited.json.participants*.email == [anna, jan, eva, dave]
        invited.json.participants*.name == ['Anna', 'Jan', null, 'Dave']
        invited.json.participants.every { it.keySet() == PARTICIPANT as Set && it.link.startsWith(LINK) }
        invited.json.participants.every { it.completedOn == null && it.reminders == 0 && it.remindedAt == null }
        tokens.values().every { it ==~ TOKEN }
        tokens.values().toSet().size() == 4

        and: 'everybody invited gets the message and the due day; the stored text never holds the personal link'
        def invitations = notifications().findAll { it.kind == 'INVITATION' }
        invitations*.recipient.toSorted() == [anna, jan, eva, dave].toSorted()
        invitations.every { it.subject == 'Invitation: ' + SURVEY + 'Ledger Squad' && it.delivery == 'RECORDED' }
        invitations.every { it.body.endsWith("\n\nPlease complete the survey by ${DAY.format(today.plusDays(14))}.") }
        invitations.find { it.recipient == dave }.body ==
                "Join us, Dave.\n\nYour personal survey link:\n$PERSONAL_LINK\n\n" +
                "Please complete the survey by ${DAY.format(today.plusDays(14))}."
        invitations.find { it.recipient == anna }.body.contains("Your personal survey link:\n$PERSONAL_LINK")
        invitations.every { invitation -> !invitation.body.contains(LINK) && !tokens.values().any { invitation.body.contains(it) } }

        when: 'Anna looks for her questionnaire and opens it'
        def mine = viewedAs(anna).get('/api/agile/questionnaires/mine')
        def page = viewedAs(anna).get("/api/agile/products/$ledger.id")
        def questionnaire = api.get("/api/agile/questionnaires/${tokens[anna]}")

        then:
        mine.json == [[token         : tokens[anna], productId: ledger.id, productName: ledger.name,
                       teamName      : 'Ledger Squad', departmentName: department.name,
                       dueOn         : today.plusDays(14).toString()]]
        page.status == 200
        page.json.myQuestionnaire == [token: tokens[anna], completed: false]
        page.json.permissions == ['VIEW_PRODUCT']
        questionnaire.status == 200
        questionnaire.json.token == tokens[anna]
        questionnaire.json.state == 'OPEN'
        questionnaire.json.product == [name: ledger.name, teamName: 'Ledger Squad', departmentName: department.name,
                                       pillar: null]
        questionnaire.json.dueOn == today.plusDays(14).toString()
        questionnaire.json.respondentRoles.size() == 12
        questionnaire.json.agreements*.key == ['TEAM_RESULTS', 'ORGANIZATION_RESULTS', 'SHARE_DETAILS']
        questionnaire.json.levels*.level == [0, 1, 2, 3, 4]
        questionnaire.json.categories*.code.take(6) == ['VD', 'AR', 'TE', 'OL', 'TX', 'CI']

        when: 'Anna and Jan respond, Anna a second time and an incomplete response is refused'
        def questions = questionnaire.json.categories.collectMany { it.questions }*.questionId
        def firstCategory = questionnaire.json.categories.first().categoryId
        def incomplete = api.post("/api/agile/questionnaires/${tokens[eva]}/responses", [roles: [],
                agreements: [TEAM_RESULTS: 'YES'], satisfaction: 6, supportNeeds: ' ',
                answers: [[questionId: questions[0], level: 5]]])
        def fromAnna = api.post("/api/agile/questionnaires/${tokens[anna]}/responses",
                response(questions, 3, 4, 'More test automation', [[categoryId: firstCategory, text: 'Clear goals']]))
        def fromJan = api.post("/api/agile/questionnaires/${tokens[jan]}/responses",
                response(questions, 2, 3, 'No') + [answers: questions.withIndex().collect { id, i ->
                    [questionId: id, level: i == 0 ? null : 2] }])
        def again = api.post("/api/agile/questionnaires/${tokens[anna]}/responses",
                response(questions, 0, 1, 'Again', []))

        then:
        incomplete.status == 400
        incomplete.json.errors*.field.containsAll(['roles', 'agreements.ORGANIZATION_RESULTS',
                                                   'agreements.SHARE_DETAILS', 'satisfaction', 'supportNeeds',
                                                   "answers[${questions[0]}]".toString(),
                                                   "answers[${questions[1]}]".toString()])
        fromAnna.status == 201
        fromAnna.json == [state: 'COMPLETED']
        fromJan.status == 201
        again.status == 409
        again.json.detail == SUBMITTED
        api.get("/api/agile/questionnaires/${tokens[anna]}").json.state == 'COMPLETED'
        viewedAs(anna).get('/api/agile/questionnaires/mine').json == []
        viewedAs(anna).get("/api/agile/products/$ledger.id").json.myQuestionnaire == [token: tokens[anna],
                                                                                      completed: true]

        and: 'two of four is below the threshold: the results stay hidden'
        def hidden = api.get("/api/agile/assessments/$started.json.id/results")
        hidden.status == 409
        hidden.json.detail == HIDDEN
        productPage().current.subMap(['status', 'invited', 'responded', 'participationRate', 'thresholdReached',
                                      'responsesNeeded', 'resultsVisible', 'overallScore', 'thresholdReachedAt']) ==
                [status          : 'IN_PROGRESS', invited: 4, responded: 2, participationRate: 50.0,
                 thresholdReached: false, responsesNeeded: 1, resultsVisible: false, overallScore: null,
                 thresholdReachedAt: null]

        when: 'the team owner reminds everybody who has not responded, then Dave alone'
        def everybody = viewedAs(lead).post("/api/agile/assessments/$started.json.id/reminders",
                [participantIds: null])
        def daveId = invited.json.participants.find { it.email == dave }.id
        def onlyDave = viewedAs(lead).post("/api/agile/assessments/$started.json.id/reminders",
                [participantIds: [daveId]])
        def participants = viewedAs(owner).get("/api/agile/assessments/$started.json.id/participants").json

        then:
        everybody.json == [reminded: 2, delivery: [sent: 0, recorded: 2, failed: 0, detail: null]]
        onlyDave.json == [reminded: 1, delivery: [sent: 0, recorded: 1, failed: 0, detail: null]]
        participants.collect { [it.email, it.reminders, it.completedOn != null, it.remindedAt != null] } == [
                [anna, 0, true, false], [jan, 0, true, false], [eva, 1, false, true], [dave, 2, false, true]]
        participants.collect { it.link == null } == [true, true, false, false]
        notifications().findAll { it.kind == 'REMINDER' }*.recipient.toSorted() == [dave, dave, eva].toSorted()
        def reminder = notifications().find { it.kind == 'REMINDER' && it.recipient == eva }
        reminder.subject == 'Reminder: ' + SURVEY + 'Ledger Squad'
        reminder.body == 'Hi,\n\nThis is a friendly reminder to complete the Agile maturity self-assessment for ' +
                "team Ledger Squad by ${DAY.format(today.plusDays(14))}. It's anonymous and your input really " +
                "matters.\n\nYour personal survey link:\n$PERSONAL_LINK"
        reminder.createdBy == lead
        viewedAs(coach).get("/api/agile/products/$ledger.id/notifications").json.every { !it.body.contains(LINK) }

        when: 'Eva responds: three of four reach the 70% threshold and the minimum of three responses'
        def fromEva = api.post("/api/agile/questionnaires/${tokens[eva]}/responses",
                response(questions, 1, 5, 'Knowledge sharing sessions', []))
        def ready = productPage()

        then: 'the report can be requested, but nothing of the results shows while the questionnaire is open'
        fromEva.status == 201
        ready.status == 'READY_FOR_REVIEW'
        ready.current.subMap(['status', 'responded', 'participationRate', 'thresholdReached', 'responsesNeeded',
                              'minimumResponses', 'resultsVisible', 'overallScore', 'overallLabel',
                              'satisfaction']) ==
                [status          : 'READY_FOR_REVIEW', responded: 3, participationRate: 75.0,
                 thresholdReached: true, responsesNeeded: 0, minimumResponses: 3, resultsVisible: false,
                 overallScore    : null, overallLabel: null, satisfaction: null]
        ready.current.thresholdReachedAt ==~ /\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z/
        api.get('/api/agile/applications').json.find { it.productId == ledger.id }.status == 'READY_FOR_REVIEW'
        def reached = notifications().findAll { it.kind == 'THRESHOLD_REACHED' }
        reached.size() == 1
        reached.first().recipient == owner
        reached.first().createdBy == null
        reached.first().subject == 'Ledger Squad: 75% of invited people completed the Agile maturity survey'
        reached.first().body == 'Good news! 3 of 4 invited people (75%) completed the survey - the required 70% ' +
                'threshold has been reached.\n\nOpen the product in Agile COE and choose "Request report" to ' +
                'send the results to the agile coaches.'

        when: 'the results are asked for by an administrator, by the system owner and by the coach'
        def early = [api, viewedAs(owner), viewedAs(coach)].collect {
            it.get("/api/agile/assessments/$started.json.id/results")
        }

        then: 'they stay hidden until the report is requested, whatever the participation'
        early*.status == [409, 409, 409]
        early*.json*.detail == [HIDDEN, HIDDEN, HIDDEN]
        api.get("/api/agile/assessments/$started.json.id/documents/xlsx").status == 409

        when: 'Dave responds as well and Fred is invited late'
        def fromDave = api.post("/api/agile/questionnaires/${tokens[dave]}/responses",
                response(questions, 2, 4, 'Nothing', []))
        def fred = person('fred')
        def late = viewedAs(owner).post("/api/agile/assessments/$started.json.id/participants",
                [participants: [[email: fred, name: null]], message: null])
        def fredToken = late.json.participants.find { it.email == fred }.link - LINK
        def responded = viewedAs(owner).delete(
                "/api/agile/assessments/$started.json.id/participants/${invited.json.participants[0].id}")

        then: 'the threshold is reached only once'
        fromDave.status == 201
        notifications().count { it.kind == 'THRESHOLD_REACHED' } == 1
        late.json.added == 1
        notifications().find { it.kind == 'INVITATION' && it.recipient == fred }.body
                .startsWith(api.get('/api/agile/settings').json.invitationText + '\n\nYour personal survey link:\n')
        responded.status == 409
        responded.json.detail == 'A person who has responded stays a participant of the assessment.'

        when: 'the system owner requests the report, which closes the questionnaire, and the results are read'
        def report = viewedAs(owner).post("/api/agile/assessments/$started.json.id/report-request",
                [recipient: 'ewa.coach@bbh.com', copyTo: null, subject: null, note: null,
                 version  : productPage().current.version])
        def results = api.get("/api/agile/assessments/$started.json.id/results")
        def forOwner = viewedAs(owner).get("/api/agile/assessments/$started.json.id/results").json
        def forCoach = viewedAs(coach).get("/api/agile/assessments/$started.json.id/results").json

        then:
        report.status == 200
        report.json.stage == 'REPORT_REQUESTED'
        report.json.resultsVisible
        api.get("/api/agile/questionnaires/$fredToken").json.state == 'CLOSED'
        results.status == 200
        results.json.keySet() == RESULTS as Set
        results.json.subMap(['assessmentId', 'preliminary', 'responses', 'invited', 'overall', 'overallLabel',
                             'satisfaction', 'satisfactionDistribution', 'previous']) ==
                [assessmentId: started.json.id, preliminary: true, responses: 4, invited: 5, overall: 2.0,
                 overallLabel: 'Defined', satisfaction: 4.0, satisfactionDistribution: [0, 0, 1, 2, 1], previous: null]
        results.json.categories*.code == questionnaire.json.categories*.code
        results.json.categories.every { it.average == 2.0 && it.label == 'Defined' && it.previousAverage == null }
        results.json.categories.first().questions.first().counts == [0, 1, 1, 1, 0, 1]
        results.json.categories.first().questions.first().unknownShare == 25.0
        results.json.unknown == [answers: 1, total: 4 * questions.size(),
                                 share  : Math.round(1000d / (4 * questions.size())) / 10d]
        results.json.distribution*.questions == [0, 0, questions.size(), 0, 0]
        results.json.supportTopics*.count.sum() >= 2
        results.json.comments == [[category: 'Value Delivery', text: 'Clear goals']]
        results.json.supportTexts.containsAll(['Knowledge sharing sessions', 'More test automation'])
        results.json.supportTexts == results.json.supportTexts.toSorted(String.CASE_INSENSITIVE_ORDER)
        forOwner.subMap(['overall', 'responses']) == [overall: 2.0, responses: 4]
        forOwner.comments == []
        forOwner.supportTexts == []
        forCoach.comments == results.json.comments

        when: 'the system owner cancels the assessment, first at an old version'
        def current = productPage().current
        def stale = viewedAs(owner).post("/api/agile/assessments/$started.json.id/cancel", [version: 0])
        def cancelled = viewedAs(owner).post("/api/agile/assessments/$started.json.id/cancel",
                [version: current.version])
        def afterwards = productPage()

        then:
        stale.status == 409
        stale.json.detail == STALE
        cancelled.status == 200
        cancelled.json.stage == 'CANCELLED'
        cancelled.json.cancelledAt != null
        afterwards.status == 'NOT_STARTED'
        afterwards.current == null
        afterwards.history*.stage == ['CANCELLED']
        api.get("/api/agile/questionnaires/$fredToken").json.state == 'CLOSED'
        api.post("/api/agile/questionnaires/$fredToken/responses", response(questions, 2, 4, 'Late', [])).json.detail ==
                CLOSED
        viewedAs(fred).get('/api/agile/questionnaires/mine').json == []
        viewedAs(owner).post("/api/agile/assessments/$started.json.id/cancel", [version: cancelled.json.version])
                .json.detail == 'The assessment is cancelled and can no longer be cancelled.'
        api.get("/api/agile/assessments/$started.json.id/results").json.detail == HIDDEN

        and: 'nothing stored or recorded tells who gave which response'
        def stored = jdbc.queryForList('SELECT * FROM AGL_RESPONSE WHERE ASSESSMENT_ID = ?', started.json.id)
        stored.size() == 4
        stored.every { row -> row.values().every { value -> ![anna, jan, eva, dave].any { "$value".contains(it) } } }
        stored*.ID.every { it > 1_000 }
        jdbc.queryForList('SELECT COMPLETED_ON FROM AGL_PARTICIPANT WHERE ASSESSMENT_ID = ? AND COMPLETED_ON IS ' +
                'NOT NULL', started.json.id).size() == 4

        and: 'the action history has every step under the product and no response'
        def ofProduct = api.get('/api/action-history').json.findAll { it.productId == ledger.id }
        def history = ofProduct.findAll { it.resourceType in ['AGILE_ASSESSMENT', 'AGILE_PARTICIPANTS'] }
        history.collect { [it.actionType, it.resourceType, it.status, it.details] }.reverse() == [
                ['REQUEST_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT', 'SUCCESS',
                 'Requested an assessment in Agile COE; 1 notification ' + NOT_SENT],
                ['REQUEST_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT', 'FAILURE', second.json.detail],
                ['START_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT', 'SUCCESS', 'Started the assessment in Agile COE ' +
                        "with 3 people invited, responses due on ${today.plusDays(14)}; 3 notifications: 3 " +
                        NOT_SENT],
                ['INVITE_AGILE_PARTICIPANTS', 'AGILE_PARTICIPANTS', 'FAILURE', wrong.json.detail],
                ['INVITE_AGILE_PARTICIPANTS', 'AGILE_PARTICIPANTS', 'SUCCESS',
                 'Invited 1 person to the assessment in Agile COE, 1 person already invited; 1 notification ' +
                         NOT_SENT],
                ['REMIND_AGILE_PARTICIPANTS', 'AGILE_PARTICIPANTS', 'SUCCESS',
                 'Recorded 2 reminders for the assessment in Agile COE (2 ' + NOT_SENT + ')'],
                ['REMIND_AGILE_PARTICIPANTS', 'AGILE_PARTICIPANTS', 'SUCCESS',
                 'Recorded 1 reminder for the assessment in Agile COE (' + NOT_SENT + ')'],
                ['INVITE_AGILE_PARTICIPANTS', 'AGILE_PARTICIPANTS', 'SUCCESS',
                 'Invited 1 person to the assessment in Agile COE; 1 notification ' + NOT_SENT],
                ['REMOVE_AGILE_PARTICIPANT', 'AGILE_PARTICIPANTS', 'FAILURE',
                 'A person who has responded stays a participant of the assessment.'],
                ['REQUEST_AGILE_REPORT', 'AGILE_ASSESSMENT', 'SUCCESS',
                 'Requested the report in Agile COE from ewa.coach@bbh.com; 1 notification ' + NOT_SENT],
                ['CANCEL_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT', 'FAILURE', STALE],
                ['CANCEL_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT', 'SUCCESS', 'Cancelled the assessment in Agile COE'],
                ['CANCEL_AGILE_ASSESSMENT', 'AGILE_ASSESSMENT', 'FAILURE',
                 'The assessment is cancelled and can no longer be cancelled.']]
        history.every { it.resourceName == ledger.name && it.departmentId == department.id }
        ofProduct.every { row -> ![anna, jan, eva, dave, fred].any { "$row".contains(it) } }
    }

    def "starting without a request creates the assessment, and the permissions of every role are checked"() {
        given:
        def head = person('head')
        def stranger = person('stranger')
        roles << assign(email: head, role: 'DEPARTMENT_HEAD', departmentId: department.id)
        def anna = person('anna')

        expect: 'a stranger neither sees nor changes anything of the product'
        def refused = viewedAs(stranger).get("/api/agile/products/$ledger.id")
        refused.status == 403
        refused.json.title == 'Forbidden'
        refused.json.detail == 'You do not have access to this product. You need the permission View product.'
        !refused.json.detail.contains(ledger.name)
        viewedAs(stranger).post("/api/agile/products/$ledger.id/assessments", [note: null]).status == 403
        viewedAs(stranger).get("/api/agile/products/$ledger.id/questionnaire").status == 403

        and: 'the department head may request but not start, the team owner may do neither'
        viewedAs(head).post("/api/agile/products/$ledger.id/assessments/start", [participants: []]).json.detail ==
                "You need the permission Start assessment for ${ledger.name}."
        viewedAs(lead).post("/api/agile/products/$ledger.id/assessments", [note: null]).json.detail ==
                "You need the permission Request assessment for ${ledger.name}."

        when: 'the coach requests one and cancels it again, which needs only the permission to request'
        def requested = viewedAs(coach).post("/api/agile/products/$ledger.id/assessments", null)
        def cancelled = viewedAs(coach).post("/api/agile/assessments/$requested.json.id/cancel",
                [version: requested.json.version])

        then:
        requested.status == 201
        requested.json.requestNote == null
        cancelled.status == 200
        cancelled.json.stage == 'CANCELLED'

        when: 'the system owner starts one without a request and without anybody to invite'
        def started = viewedAs(owner).post("/api/agile/products/$ledger.id/assessments/start",
                [dueOn: LocalDate.now(ZoneOffset.UTC).plusDays(3).toString(), ownerEmail: ' Lead@BBH.com ',
                 invitationText: 'Short survey.', participants: []])
        def id = started.json.id

        then:
        started.status == 201
        started.json.subMap(['stage', 'status', 'requestedBy', 'ownerEmail', 'invitationText', 'invited',
                             'participationRate']) ==
                [stage: 'IN_PROGRESS', status: 'IN_PROGRESS', requestedBy: owner, ownerEmail: 'lead@bbh.com',
                 invitationText: 'Short survey.', invited: 0, participationRate: null]
        productPage().history*.stage == ['IN_PROGRESS', 'CANCELLED']

        and: 'only the system owner invites, only those who may send reminders remind'
        viewedAs(coach).post("/api/agile/assessments/$id/participants", [participants: [[email: anna]]])
                .json.detail == "You need the permission Manage participants for ${ledger.name}."
        viewedAs(lead).post("/api/agile/assessments/$id/participants", [participants: [[email: anna]]]).status == 403
        viewedAs(owner).post("/api/agile/assessments/$id/participants", [participants: [[email: anna]]]).status == 200
        viewedAs(head).post("/api/agile/assessments/$id/reminders", null).json.detail ==
                "You need the permission Send reminders for ${ledger.name}."
        viewedAs(lead).post("/api/agile/assessments/$id/reminders", null).json.reminded == 1
        viewedAs(coach).post("/api/agile/assessments/$id/reminders", null).json.reminded == 1

        and: 'who sees the participants and their links'
        viewedAs(owner).get("/api/agile/assessments/$id/participants").json*.link.every { it?.startsWith(LINK) }
        viewedAs(lead).get("/api/agile/assessments/$id/participants").json*.link == [null]
        viewedAs(head).get("/api/agile/assessments/$id/participants").json*.email == [anna]
        viewedAs(anna).get("/api/agile/assessments/$id/participants").json == []

        and: 'the invited person is a team member of the product: the page, but no results and no notifications'
        viewedAs(anna).get("/api/agile/products/$ledger.id").status == 200
        viewedAs(anna).get("/api/agile/products/$ledger.id/questionnaire").json.state == 'PREVIEW'
        viewedAs(anna).get("/api/agile/assessments/$id/results").json.detail ==
                "You need the permission View results for ${ledger.name}."
        viewedAs(anna).get("/api/agile/products/$ledger.id/notifications").json.detail ==
                "You need the permission Manage participants or Review assessment for ${ledger.name}."
        viewedAs(lead).get("/api/agile/products/$ledger.id/notifications").status == 403
        viewedAs(coach).get("/api/agile/products/$ledger.id/notifications").status == 200
        viewedAs(owner).get("/api/agile/products/$ledger.id/notifications").status == 200
        viewedAs(lead).get("/api/agile/assessments/$id/results").json.detail == HIDDEN

        and: 'what each of them may do is part of the product page'
        viewedAs(owner).get("/api/agile/products/$ledger.id").json.permissions.containsAll(['START_ASSESSMENT',
                                                                                            'MANAGE_PARTICIPANTS'])
        !viewedAs(head).get("/api/agile/products/$ledger.id").json.permissions.contains('START_ASSESSMENT')
        viewedAs(anna).get("/api/agile/products/$ledger.id").json.permissions == ['VIEW_PRODUCT']

        and: 'a running assessment is cancelled only by those who may start one'
        viewedAs(coach).post("/api/agile/assessments/$id/cancel", [version: 1]).json.detail ==
                "You need the permission Start assessment for ${ledger.name}."
        viewedAs(owner).post("/api/agile/products/$ledger.id/assessments/start", [participants: []]).json.detail ==
                "An assessment of ${ledger.name} is already open."
    }

    def "a product that does not take part is not assessed and unknown things are not found"() {
        given:
        def other = createProduct(product(code: uniqueCode('AGL'), name: "Other ${uniqueCode()}".toString(),
                departmentId: department.id, services: [service(name: 'api')]))

        when:
        def page = api.get("/api/agile/products/$other.id")
        def request = api.post("/api/agile/products/$other.id/assessments", [note: null])
        def start = api.post("/api/agile/products/$other.id/assessments/start", [participants: []])

        then:
        page.status == 200
        page.json.product.enabled == false
        page.json.status == 'NOT_STARTED'
        page.json.current == null
        page.json.settings.keySet() == ['participationThreshold', 'minimumResponses', 'validityMonths', 'validityConfirmed',
                                        'reminderAfterDays', 'responseDays', 'coachEmail', 'invitationText'] as Set
        request.status == 409
        request.json.detail == "${other.name} does not take part in Agile COE.".toString()
        start.status == 409
        api.get("/api/agile/products/$other.id/notifications").json == []

        and:
        api.get('/api/agile/products/999999').status == 404
        api.post('/api/agile/products/999999/assessments', null).status == 404
        api.post('/api/agile/assessments/999999/cancel', [version: 0]).status == 404
        api.get('/api/agile/assessments/999999/participants').status == 404
        api.get('/api/agile/assessments/999999/results').status == 404
        api.get('/api/agile/questionnaires/unknown-token').status == 404
        api.get('/api/agile/questionnaires/unknown-token').json.detail == 'This questionnaire link is not known. ' +
                'Open the personal link of your invitation or ask for a new one.'
        api.post('/api/agile/questionnaires/unknown-token/responses', [roles: []]).status == 404

        cleanup:
        other && api.delete("/api/products/$other.id")
    }

    def "the personal link carries the address of the portal and the preview has the wording of the department"() {
        given:
        def settings = api.get('/api/agile/settings').json
        def portal = api.put('/api/agile/settings', settings.subMap(['participationThreshold', 'validityMonths',
                'reminderAfterDays', 'responseDays', 'coachEmail', 'invitationText']) +
                [portalUrl: 'https://oneview.bbh.com/', version: settings.version])
        assert portal.status == 200: portal
        def question = api.get('/api/agile/model').json.categories.first().questions.first()
        def wording = api.put("/api/agile/questions/$question.id/variants/$department.id",
                [title: 'How does Custody measure value?', help: null, levels: null, version: null])
        assert wording.status == 200: wording
        def anna = person('anna')

        when:
        def started = viewedAs(owner).post("/api/agile/products/$ledger.id/assessments/start",
                [participants: [[email: anna, name: null]]])
        def link = viewedAs(owner).get("/api/agile/assessments/$started.json.id/participants").json.first().link
        def preview = api.get("/api/agile/products/$ledger.id/questionnaire").json
        def personal = api.get('/api/agile/questionnaires/' + (link - 'https://oneview.bbh.com/agile/questionnaire/'))
                .json

        then:
        started.status == 201
        link ==~ /https:\/\/oneview\.bbh\.com\/agile\/questionnaire\/[A-Za-z0-9_-]{43}/
        notifications().find { it.kind == 'INVITATION' }.body.contains("Your personal survey link:\n$PERSONAL_LINK")
        !notifications().find { it.kind == 'INVITATION' }.body.contains(link)
        preview.token == null
        preview.state == 'PREVIEW'
        preview.dueOn == started.json.dueOn
        preview.categories.first().questions.first().questionId == question.id
        preview.categories.first().questions.first().title == 'How does Custody measure value?'
        preview.categories.first().questions.first().levels == question.levels
        personal.categories.first().questions.first().title == 'How does Custody measure value?'

        cleanup:
        api.delete("/api/agile/questions/$question.id/variants/$department.id")
        def last = api.get('/api/agile/settings').json
        api.put('/api/agile/settings', last.subMap(['participationThreshold', 'validityMonths', 'reminderAfterDays',
                'responseDays', 'coachEmail', 'invitationText']) + [portalUrl: settings.portalUrl,
                                                                   version: last.version])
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

    private static Map response(List questions, Integer level, int satisfaction, String supportNeeds,
                                List<Map> comments) {
        [roles       : ['Developer'], organization: null,
         agreements  : [TEAM_RESULTS: 'YES', ORGANIZATION_RESULTS: 'NO', SHARE_DETAILS: 'NOT_SURE'], contact: null,
         satisfaction: satisfaction, supportNeeds: supportNeeds,
         answers     : questions.collect { [questionId: it, level: level] }, comments: comments]
    }

    private static Map response(List questions, Integer level, int satisfaction, String supportNeeds) {
        response(questions, level, satisfaction, supportNeeds, [])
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
