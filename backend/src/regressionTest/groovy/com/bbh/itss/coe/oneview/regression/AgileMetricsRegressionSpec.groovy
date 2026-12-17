package com.bbh.itss.coe.oneview.regression

import com.bbh.itss.coe.oneview.support.OneViewClient
import com.bbh.itss.coe.oneview.support.OneViewSpecification
import groovy.json.JsonSlurper

import static com.bbh.itss.coe.oneview.support.ApiJson.product
import static com.bbh.itss.coe.oneview.support.ApiJson.service
import static java.nio.charset.StandardCharsets.UTF_8

class AgileMetricsRegressionSpec extends OneViewSpecification {

    static final String VIEW_AS = 'X-OneView-View-As'
    static final String STALE = 'The record was changed by someone else in the meantime. Reload it and apply your change again.'
    static final List<String> USE = ['metricCode', 'status', 'owner', 'implementedSince', 'notes', 'unit', 'target',
                                     'betterWhen', 'evidence', 'measurements', 'version', 'updatedAt']
    static final String RECORDED = 'Recorded, not sent: no delivery address is configured for Agile COE.'

    Map department
    Map ledger
    Map funds
    String owner
    String lead
    String member
    String head
    String coach
    List<Map> roles = []

    def setup() {
        department = api.post('/api/departments', [name: "Metrics ${uniqueCode()}".toString()]).json as Map
        ledger = productOf('MTR', 'Ledger')
        funds = productOf('MTF', 'Funds')
        owner = person('owner')
        lead = person('lead')
        member = person('member')
        head = person('head')
        coach = person('coach')
        roles << assign(email: owner, role: 'SYSTEM_OWNER', productId: ledger.id)
        roles << assign(email: lead, role: 'TEAM_OWNER', productId: ledger.id)
        roles << assign(email: member, role: 'TEAM_MEMBER', productId: ledger.id)
        roles << assign(email: head, role: 'DEPARTMENT_HEAD', departmentId: department.id)
        roles << assign(email: coach, role: 'AGILE_COACH', departmentId: department.id)
    }

    def cleanup() {
        roles.findAll().each { api.delete("/api/agile/roles/assignments/$it.id") }
        [ledger, funds].findAll().each { api.delete("/api/products/$it.id") }
        department && api.delete("/api/departments/$department.id")
    }

    def "the catalogue is the resource as it is, for anybody"() {
        given:
        def resource = getClass().classLoader.getResourceAsStream('agile/metrics-catalogue.json').getText('UTF-8')

        when:
        def response = viewedAs(person('stranger')).get('/api/agile/metrics/catalogue')

        then:
        response.status == 200
        response.header('Content-Type').startsWith('application/json')
        response.body == resource
        response.json.keySet() == ['source', 'perspectives', 'categories', 'efficacy', 'families', 'metrics'] as Set
        response.json.metrics.size() == 33
        response.json.metrics[0].keySet() == ['code', 'title', 'metricName', 'alternativeNames', 'family',
                                              'perspectives', 'perspectiveProposed', 'efficacy', 'categories',
                                              'levels', 'description', 'appendix'] as Set
    }

    def "a metric is linked with its evidence, measured twice, changed by the version it was read with and listed"() {
        expect: 'nothing is linked at first'
        viewedAs(member).get("/api/agile/products/$ledger.id/metrics").json == []

        when: 'the system owner links Code Review Time'
        def saved = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M01", [status: 'IMPLEMENTED',
                owner: ' Anna Kowalska ', implementedSince: '2026-09-01', notes: 'Per merged pull request', unit: 'h',
                target: 4, betterWhen: 'LOWER', version: null,
                evidence: [[label: 'Review board', url: 'https://grafana.bbh.com/d/reviews'],
                           [label: ' ', url: ' https://jira.bbh.com/browse/ADX-1 ']]])

        then:
        saved.status == 200
        saved.json.keySet() == USE as Set
        saved.json.findAll { it.key != 'updatedAt' } == [metricCode : 'M01', status: 'IMPLEMENTED',
                owner      : 'Anna Kowalska', implementedSince: '2026-09-01', notes: 'Per merged pull request',
                unit       : 'h', target: 4, betterWhen: 'LOWER', measurements: [], version: 0,
                evidence   : [[label: 'Review board', url: 'https://grafana.bbh.com/d/reviews'],
                              [label: null, url: 'https://jira.bbh.com/browse/ADX-1']]]
        saved.json.updatedAt ==~ /\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z/

        when: 'the team owner and the coach record two values, one of them twice'
        def first = viewedAs(lead).put("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-12-14", [value: 5])
        def second = viewedAs(coach).put("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-11-30",
                [value: 6.25])
        def replaced = viewedAs(lead).put("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-12-14",
                [value: 4.5])

        then: 'they are kept oldest first and every change moves the version'
        first.status == 200
        second.json.measurements == [[date: '2026-11-30', value: 6.25], [date: '2026-12-14', value: 5]]
        replaced.json.measurements == [[date: '2026-11-30', value: 6.25], [date: '2026-12-14', value: 4.5]]
        replaced.json.version == 3
        replaced.json.status == 'IMPLEMENTED'

        when: 'a change with the version first read is refused, with the current one it is saved'
        def stale = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M01", [status: 'PLANNED',
                version: saved.json.version, evidence: []])
        def changed = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M01", [status: 'IMPLEMENTED',
                owner: 'Jan Nowak', unit: 'h', version: replaced.json.version,
                evidence: [[label: null, url: 'https://grafana.bbh.com/d/reviews']]])

        then:
        stale.status == 409
        stale.json.detail == STALE
        changed.status == 200
        changed.json.owner == 'Jan Nowak'
        changed.json.target == null
        changed.json.evidence == [[label: null, url: 'https://grafana.bbh.com/d/reviews']]
        changed.json.measurements*.date == ['2026-11-30', '2026-12-14']
        changed.json.version == 4

        when: 'a value of a metric that is not linked yet links it as not implemented'
        def measuredOnly = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M10/measurements/2026-12-01",
                [value: 12])
        def listed = viewedAs(member).get("/api/agile/products/$ledger.id/metrics")

        then: 'the metrics are listed in the order of the catalogue, for every viewer of the product'
        measuredOnly.json.subMap(['metricCode', 'status', 'evidence', 'measurements', 'version']) ==
                [metricCode: 'M10', status: 'NONE', evidence: [], measurements: [[date: '2026-12-01', value: 12]],
                 version   : 0]
        listed.status == 200
        listed.json*.metricCode == ['M01', 'M10']
        listed.json[0] == changed.json
        viewedAs(head).get("/api/agile/products/$ledger.id/metrics").json*.metricCode == ['M01', 'M10']
        api.get("/api/agile/products/$funds.id/metrics").json == []

        when: 'a value is removed, then removed again'
        def removed = viewedAs(lead).delete("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-11-30")
        def again = viewedAs(lead).delete("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-11-30")
        def unused = viewedAs(lead).delete("/api/agile/products/$ledger.id/metrics/M02/measurements/2026-11-30")

        then:
        removed.status == 200
        removed.json.measurements == [[date: '2026-12-14', value: 4.5]]
        removed.json.version == 5
        again.json == removed.json
        unused.status == 200
        unused.json.subMap(['metricCode', 'status', 'version', 'updatedAt', 'measurements']) ==
                [metricCode: 'M02', status: 'NONE', version: null, updatedAt: null, measurements: []]
        viewedAs(lead).get("/api/agile/products/$ledger.id/metrics").json*.metricCode == ['M01', 'M10']

        and: 'the database holds the links and values of the product'
        jdbc.queryForList('SELECT E.URL FROM AGL_METRIC_EVIDENCE E JOIN AGL_METRIC M ON M.ID = E.METRIC_ID ' +
                'WHERE M.PRODUCT_ID = ? ORDER BY E.POSITION', String, ledger.id) == ['https://grafana.bbh.com/d/reviews']
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_METRIC_MEASUREMENT V JOIN AGL_METRIC M ON M.ID = V.METRIC_ID ' +
                'WHERE M.PRODUCT_ID = ?', Integer, ledger.id) == 2

        and: 'every change is in the action history with the title of the metric'
        def history = api.get('/api/action-history').json
                .findAll { it.productId == ledger.id && it.resourceType == 'AGILE_METRIC' }
        history.collect { [it.actionType, it.resourceType, it.status, it.details] }.reverse() == [
                ['UPDATE_AGILE_METRIC', 'AGILE_METRIC', 'SUCCESS',
                 'Saved the metric Code Review Time in Agile COE: implemented, 2 evidence links'],
                ['RECORD_AGILE_METRIC_VALUE', 'AGILE_METRIC', 'SUCCESS',
                 'Recorded 5 h for Code Review Time on 2026-12-14 in Agile COE'],
                ['RECORD_AGILE_METRIC_VALUE', 'AGILE_METRIC', 'SUCCESS',
                 'Recorded 6.25 h for Code Review Time on 2026-11-30 in Agile COE'],
                ['RECORD_AGILE_METRIC_VALUE', 'AGILE_METRIC', 'SUCCESS',
                 'Recorded 4.5 h for Code Review Time on 2026-12-14 in Agile COE'],
                ['UPDATE_AGILE_METRIC', 'AGILE_METRIC', 'FAILURE', STALE],
                ['UPDATE_AGILE_METRIC', 'AGILE_METRIC', 'SUCCESS',
                 'Saved the metric Code Review Time in Agile COE: implemented, 1 evidence link'],
                ['RECORD_AGILE_METRIC_VALUE', 'AGILE_METRIC', 'SUCCESS',
                 'Recorded 12 for Work Item Age on 2026-12-01 in Agile COE'],
                ['REMOVE_AGILE_METRIC_VALUE', 'AGILE_METRIC', 'SUCCESS',
                 'Removed the value of Code Review Time on 2026-11-30 in Agile COE'],
                ['REMOVE_AGILE_METRIC_VALUE', 'AGILE_METRIC', 'SUCCESS',
                 'Removed the value of Code Review Time on 2026-11-30 in Agile COE'],
                ['REMOVE_AGILE_METRIC_VALUE', 'AGILE_METRIC', 'SUCCESS',
                 'Removed the value of Defect resolution time on 2026-11-30 in Agile COE']]
    }

    def "wrong values are refused field by field and nothing is stored"() {
        when:
        def wrong = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M01", [status: null,
                owner: 'x' * 201, notes: 'n' * 4001, unit: 'u' * 51, target: 1234567890123456, betterWhen: 'LOWER',
                version: null, evidence: [[label: 'Board', url: 'ftp://files.bbh.com/x'], [label: null, url: ' '],
                                          [label: 'l' * 201, url: 'https://bbh.com/' + 'a' * 1990],
                                          [label: null, url: 'https://bbh.com/a b']]])
        def noValue = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-12-14",
                [value: null])
        def noBody = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-12-14", [:])
        def tooPrecise = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-12-14",
                [value: 1.23456])
        def unknownStatus = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M01", [status: 'DONE',
                version: null, evidence: []])
        def wrongDate = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M01/measurements/14.12.2026",
                [value: 1])

        then:
        wrong.status == 400
        wrong.json.errors == [
                [field: 'status', message: 'choose the status of the metric'],
                [field: 'owner', message: 'is too long: it may take at most 200 bytes'],
                [field: 'notes', message: 'is too long: it may take at most 4000 bytes'],
                [field: 'unit', message: 'is too long: it may take at most 50 bytes'],
                [field: 'target', message: 'must be a number with at most 15 digits before and 4 after the decimal point'],
                [field: 'evidence[0].url', message: 'must be an http:// or https:// address without spaces, double ' +
                        'quotes, angle brackets or backslashes'],
                [field: 'evidence[1].url', message: 'enter the address of the evidence'],
                [field: 'evidence[2].url', message: 'is too long: it may take at most 2000 bytes'],
                [field: 'evidence[2].label', message: 'is too long: it may take at most 200 bytes'],
                [field: 'evidence[3].url', message: 'must be an http:// or https:// address without spaces, double ' +
                        'quotes, angle brackets or backslashes']]
        noValue.status == 400
        noValue.json.errors == [[field: 'value', message: 'enter the measured value']]
        noBody.json.errors == noValue.json.errors
        tooPrecise.json.errors == [[field: 'value', message: 'must be a number with at most 15 digits before and 4 ' +
                'after the decimal point']]
        unknownStatus.status == 400
        wrongDate.status == 400
        api.get("/api/agile/products/$ledger.id/metrics").json == []
    }

    def "only people who manage the metrics change them; unknown products and metrics are not found"() {
        given:
        def body = [status: 'PLANNED', version: null, evidence: []]
        def stranger = person('stranger')

        expect: 'a team member, the department head and a stranger change nothing'
        viewedAs(member).put("/api/agile/products/$ledger.id/metrics/M01", body).json.detail == manage(ledger)
        viewedAs(head).put("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-12-14", [value: 1]).status ==
                403
        viewedAs(stranger).delete("/api/agile/products/$ledger.id/metrics/M01/measurements/2026-12-14").status == 403
        viewedAs(owner).put("/api/agile/products/$funds.id/metrics/M01", body).json.detail ==
                'You do not have access to this product. You need the permission Manage metrics.'
        viewedAs(stranger).get("/api/agile/products/$ledger.id/metrics").json.detail ==
                'You do not have access to this product. You need the permission View product.'
        viewedAs(owner).get("/api/agile/products/$funds.id/metrics").status == 403

        and: 'the code of the catalogue and the product must exist'
        def unknownMetric = viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/M99", body)
        unknownMetric.status == 404
        unknownMetric.json.detail == 'Metric M99 does not exist'
        viewedAs(owner).put("/api/agile/products/$ledger.id/metrics/m01", body).status == 404
        api.get('/api/agile/products/999999999/metrics').json.detail == 'Product 999999999 does not exist'
        api.put('/api/agile/products/999999999/metrics/M01/measurements/2026-12-14', [value: 1]).status == 404
        api.delete('/api/agile/products/999999999/metrics/M01/measurements/2026-12-14').status == 404

        and: 'nothing was stored and the refusals are in the action history'
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_METRIC WHERE PRODUCT_ID IN (?, ?)', Integer, ledger.id,
                funds.id) == 0
        api.get('/api/action-history').json
                .findAll { it.productId in [ledger.id, funds.id] && it.resourceType == 'AGILE_METRIC' }
                .collect { [it.actionType, it.status] }.reverse() == [
                ['UPDATE_AGILE_METRIC', 'FAILURE'], ['RECORD_AGILE_METRIC_VALUE', 'FAILURE'],
                ['REMOVE_AGILE_METRIC_VALUE', 'FAILURE'], ['UPDATE_AGILE_METRIC', 'FAILURE']]
    }

    def "a test message is recorded without a product and only an administrator sends one"() {
        given:
        def recipient = person('delivery')

        when:
        def tested = api.post('/api/agile/settings/delivery-test', [recipient: " ${recipient.toUpperCase()} ".toString()])
        def byCoach = viewedAs(coach).post('/api/agile/settings/delivery-test', [recipient: recipient])
        def wrong = api.post('/api/agile/settings/delivery-test', [recipient: 'not-an-address'])
        def empty = api.post('/api/agile/settings/delivery-test', [recipient: null])
        def stored = jdbc.queryForList('SELECT PRODUCT_ID, ASSESSMENT_ID, KIND, RECIPIENT, SUBJECT, BODY, DELIVERY, ' +
                'DELIVERY_DETAIL FROM AGL_NOTIFICATION WHERE RECIPIENT = ?', recipient)

        then:
        tested.status == 200
        tested.json == [delivery: 'RECORDED', detail: RECORDED]
        byCoach.status == 403
        byCoach.json.detail == 'You need the permission Configure Agile COE.'
        wrong.status == 400
        wrong.json.errors == [[field: 'recipient', message: 'must be an e-mail address such as name@bbh.com']]
        empty.json.errors == [[field: 'recipient', message: 'enter the e-mail address that receives the test message']]
        stored.size() == 1
        stored[0].subMap(['PRODUCT_ID', 'ASSESSMENT_ID', 'KIND', 'SUBJECT', 'DELIVERY', 'DELIVERY_DETAIL']) ==
                [PRODUCT_ID: null, ASSESSMENT_ID: null, KIND: 'DELIVERY_TEST', SUBJECT: 'Delivery test of Agile COE',
                 DELIVERY  : 'RECORDED', DELIVERY_DETAIL: RECORDED]
        stored[0].BODY.contains("notifications of Agile COE reach $recipient")
        api.get('/api/agile/settings').json.delivery == [mode: 'RECORD_ONLY']
        api.get('/api/action-history').json.find { it.actionType == 'TEST_AGILE_DELIVERY' && it.status == 'SUCCESS' &&
                it.details.contains(recipient) }.details == "Recorded a test message of Agile COE for $recipient; it " +
                'was not sent because no delivery address is configured'
    }

    private String manage(Map product) {
        "You need the permission Manage metrics for ${product.name}.".toString()
    }

    private Map productOf(String prefix, String name) {
        def code = uniqueCode(prefix)
        def created = createProduct(product(code: code, name: "$name $code", departmentId: department.id,
                services: [service(name: 'api')]))
        def team = api.put("/api/agile/applications/$created.id", [enabled: true, teamName: "$name Squad".toString(),
                framework: 'SCRUM', coach: null, coachEmail: null, version: null])
        assert team.status == 200: team
        created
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
