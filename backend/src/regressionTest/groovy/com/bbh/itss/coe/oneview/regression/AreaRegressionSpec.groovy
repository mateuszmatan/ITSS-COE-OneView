package com.bbh.itss.coe.oneview.regression

import com.bbh.itss.coe.oneview.support.OneViewClient
import com.bbh.itss.coe.oneview.support.OneViewSpecification

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.support.ApiJson.pipeline
import static com.bbh.itss.coe.oneview.support.ApiJson.product
import static com.bbh.itss.coe.oneview.support.ApiJson.service

class AreaRegressionSpec extends OneViewSpecification {

    static final List<String> CHARTS = ['TEST_EXECUTION_TRENDS', 'PASSED_VS_FAILED', 'EXECUTION_HISTORY',
                                        'AUTOMATED_EXECUTIONS', 'AUTOMATION_COVERAGE', 'AUTOMATION_TRENDS',
                                        'MANUAL_EXECUTIONS', 'MANUAL_TEST_CASES', 'MANUAL_TESTING_TRENDS',
                                        'MANUAL_HOURS_SAVED', 'OPEN_DEFECTS', 'DEFECT_SEVERITY', 'DEFECT_TRENDS',
                                        'CODE_QUALITY']
    static final List<String> TOTALS = ['applications', 'testCases', 'testExecutions', 'automatedExecutions',
                                        'manualExecutions', 'passed', 'failed', 'passRate', 'automationCoverage',
                                        'openDefects', 'criticalDefects', 'manualHoursSaved', 'status']
    static final List<String> SUMMED = TOTALS - ['passRate', 'automationCoverage', 'status']
    static final List<String> TREND_POINT = ['date', 'automatedExecutions', 'manualExecutions', 'passed', 'failed',
                                             'openDefects', 'newDefects', 'resolvedDefects', 'automationCoverage']
    static final Map NO_TOTALS = [applications    : 0, testCases: 0, testExecutions: 0, automatedExecutions: 0,
                                  manualExecutions: 0, passed: 0, failed: 0, passRate: null, automationCoverage: null,
                                  openDefects     : 0, criticalDefects: 0, manualHoursSaved: 0, status: 'NO_DATA']
    static final List<String> BY_SEVERITY = ['AT_RISK', 'NEEDS_ATTENTION', 'ON_TARGET']
    static final String VIEW_AS = 'X-OneView-View-As'
    static final String NO_CONFIGURE = 'You need the permission Configure Agile COE.'
    static final String STALE = 'The record was changed by someone else in the meantime. Reload it and apply your change again.'
    static final List<String> ROLES = ['ADMIN', 'EXECUTIVE', 'DEPARTMENT_HEAD', 'SYSTEM_OWNER', 'TEAM_OWNER', 'TEAM_MEMBER',
                                       'AGILE_COACH']
    static final List<String> PERMISSIONS = ['VIEW_EXECUTIVE_DASHBOARD', 'VIEW_DEPARTMENT_DASHBOARD', 'VIEW_PRODUCT',
                                             'VIEW_RESULTS', 'VIEW_REPORTS', 'REQUEST_ASSESSMENT', 'START_ASSESSMENT',
                                             'MANAGE_PARTICIPANTS', 'SEND_REMINDERS', 'REQUEST_REPORT',
                                             'REVIEW_ASSESSMENT', 'MANAGE_METRICS', 'CONFIGURE']
    static final List<String> SETTINGS_VALUES = ['participationThreshold', 'validityMonths', 'reminderAfterDays',
                                                 'responseDays', 'coachEmail', 'portalUrl', 'invitationText']
    static final String INVITATION = 'Hi,\n\nAgile Core Team invites you to participate in the Agile maturity ' +
            "self-assessment of our team. It's a crucial step in understanding our current strengths and identifying " +
            'areas for further improvement - a great opportunity to directly influence the future of our agile ' +
            "journey.\n\nThe survey is anonymous. Estimated time: 60 minutes. Please choose 'I don't know' only if " +
            "you really can't choose any other option.\n\nThank you!"

    Map department
    Map ledger

    def setup() {
        department = api.post('/api/departments', [name: "Areas ${uniqueCode()}".toString()]).json as Map
        def code = uniqueCode('AREA')
        ledger = createProduct(product(code: code, name: "Ledger $code", departmentId: department.id,
                services: [service(name: 'api')]))
    }

    def "every application takes the BBH targets of QM Metrics until it sets its own"() {
        given:
        def defaults = api.get('/api/qa/defaults').json

        when:
        def listed = api.get('/api/qa/applications').json.find { it.productId == ledger.id }

        then:
        defaults.targets.keySet() as List == ['coveragePercent', 'passRatePercent', 'maxCriticalDefects']
        listed == [productId    : ledger.id, code: ledger.code, name: ledger.name, apolloId: null,
                   departmentId : department.id, departmentName: department.name, lineOfBusiness: null,
                   enabled: false, visible: true, setUp: false, qaLead: null, sonarProjectKey: null,
                   defectProjectKey: null, dashboardUrl: null,
                   targets: [coveragePercent: null, passRatePercent: null, maxCriticalDefects: null],
                   effectiveTargets: defaults.targets, version: null, updatedAt: null]
        api.get("/api/qa/applications/$ledger.id").json == listed
    }

    def "an application is set up for QM Metrics at the version it was read at"() {
        when:
        def saved = api.put("/api/qa/applications/$ledger.id", [enabled: true, qaLead: ' Anna QA ',
                sonarProjectKey: "bbh:$ledger.code", dashboardUrl: 'https://grafana.bbh.com/d/qa',
                targets: [coveragePercent: 70], version: null])
        def bbh = api.get('/api/qa/defaults').json.targets

        then:
        saved.status == 200
        saved.json.enabled
        saved.json.visible
        saved.json.setUp
        saved.json.qaLead == 'Anna QA'
        saved.json.version == 0
        saved.json.targets == [coveragePercent: 70, passRatePercent: null, maxCriticalDefects: null]
        saved.json.effectiveTargets == [coveragePercent: 70, passRatePercent: bbh.passRatePercent,
                                        maxCriticalDefects: bbh.maxCriticalDefects]

        when:
        def stale = api.put("/api/qa/applications/$ledger.id", [enabled: false, version: null])
        def invalid = api.put("/api/qa/applications/$ledger.id", [enabled: true, dashboardUrl: 'grafana',
                targets: [coveragePercent: 120], version: 0])
        def unknown = api.put('/api/qa/applications/999999', [enabled: true])

        then:
        stale.status == 409
        invalid.status == 400
        invalid.json.errors*.field == ['dashboardUrl', 'targets.coveragePercent']
        unknown.status == 404
        api.get('/api/qa/applications/999999').status == 404

        and: 'the action history has the change under the business service and the application'
        api.get('/api/action-history').json.findAll { it.productId == ledger.id }
                .collect { [it.actionType, it.resourceType, it.resourceName, it.departmentId, it.departmentName, it.status] } == [
                ['UPDATE_QA_APPLICATION', 'QA_APPLICATION', ledger.name, department.id, department.name, 'FAILURE'],
                ['UPDATE_QA_APPLICATION', 'QA_APPLICATION', ledger.name, department.id, department.name, 'FAILURE'],
                ['UPDATE_QA_APPLICATION', 'QA_APPLICATION', ledger.name, department.id, department.name, 'SUCCESS'],
                ['CREATE_PRODUCT', 'PRODUCT', ledger.name, department.id, department.name, 'SUCCESS']]
    }

    def "the BBH targets are changed at the version they were read at, and every one of them must be set"() {
        given:
        def current = api.get('/api/qa/defaults').json

        when:
        def saved = api.put('/api/qa/defaults', [targets: [coveragePercent: 82, passRatePercent: 97, maxCriticalDefects: 1],
                                                 version: current.version])

        then:
        saved.status == 200
        saved.json.targets == [coveragePercent: 82, passRatePercent: 97, maxCriticalDefects: 1]
        saved.json.version == (current.version == null ? 0 : current.version + 1)
        api.get("/api/qa/applications/$ledger.id").json.effectiveTargets == saved.json.targets

        when:
        def stale = api.put('/api/qa/defaults', [targets: current.targets, version: current.version])
        def incomplete = api.put('/api/qa/defaults', [targets: [coveragePercent: 80], version: saved.json.version])
        def restored = api.put('/api/qa/defaults', [targets: current.targets, version: saved.json.version])

        then:
        stale.status == 409
        incomplete.status == 400
        incomplete.json.errors*.field == ['passRatePercent', 'maxCriticalDefects']
        restored.status == 200
        api.get('/api/action-history').json.find { it.actionType == 'UPDATE_QA_DEFAULTS' && it.status == 'SUCCESS' }
                .details.startsWith('Saved the BBH quality targets: code coverage at least')
    }

    def "the QM Metrics dashboard counts the visible applications that take part, per business service and line of business"() {
        given:
        def lineOfBusiness = "Line ${uniqueCode()}".toString()
        def empty = api.post('/api/departments', [name: "Areas ${uniqueCode()}".toString()]).json as Map
        def hub = areaProduct('Hub')
        def hidden = areaProduct('Hidden')
        def takenOut = areaProduct('Taken out')
        areaProduct('Never set up')
        [department, empty].each { belongsTo(it, lineOfBusiness) }
        [ledger, hub].each { takePart(it) }
        takePart(hidden, [visible: false])
        takePart(takenOut, [enabled: false])

        when:
        def ofLine = api.get("/api/qa/dashboard?range=90d&lineOfBusiness=${encoded(lineOfBusiness)}")
        def ofService = api.get("/api/qa/dashboard/business-services/$department.id?range=90d")
        def applications = ofService.json.applications as List<Map>

        then: 'Level 2 lists the two applications that count, by name, with their own totals'
        ofService.status == 200
        ofService.json.keySet() as List == ['range', 'source', 'businessService', 'totals', 'trend', 'applications']
        [ofService.json.range, ofService.json.source] == ['90d', 'SAMPLE']
        ofService.json.businessService ==
                [departmentId: department.id, name: department.name, lineOfBusiness: lineOfBusiness]
        applications*.productId == [ledger, hub].sort(false) { it.name.toLowerCase() }*.id
        applications.every { it.keySet() as List == ['productId', 'name', 'code', 'apolloId', 'totals'] }
        applications.every { it.totals.applications == 1 && consistent(it.totals as Map) }
        applications.find { it.productId == ledger.id }.subMap(['name', 'code', 'apolloId']) ==
                [name: ledger.name, code: ledger.code, apolloId: null]

        and: 'its totals are the sum of its applications, its status the worst of theirs, its trend adds up to the totals'
        ofService.json.totals.applications == 2
        SUMMED.every { field -> ofService.json.totals[field] == applications*.totals*.getAt(field).sum() }
        ofService.json.totals.status == BY_SEVERITY.find { it in applications*.totals*.status }
        consistent(ofService.json.totals as Map)
        ofService.json.trend.size() == 13
        addsUp(ofService.json.trend as List<Map>, ofService.json.totals as Map)

        and: 'Level 1 of the line of business has its two business services by name, the empty one without data'
        ofLine.status == 200
        ofLine.json.keySet() as List == ['range', 'source', 'linesOfBusiness', 'totals', 'trend', 'businessServices']
        [ofLine.json.range, ofLine.json.source] == ['90d', 'SAMPLE']
        ofLine.json.linesOfBusiness.contains(lineOfBusiness)
        ofLine.json.businessServices*.departmentId == [department, empty].sort(false) { it.name.toLowerCase() }*.id
        ofLine.json.businessServices.find { it.departmentId == department.id } ==
                [departmentId: department.id, name: department.name, lineOfBusiness: lineOfBusiness,
                 totals      : ofService.json.totals]
        ofLine.json.businessServices.find { it.departmentId == empty.id } ==
                [departmentId: empty.id, name: empty.name, lineOfBusiness: lineOfBusiness, totals: NO_TOTALS]
        ofLine.json.totals == ofService.json.totals
        ofLine.json.trend == ofService.json.trend

        when:
        def everything = api.get('/api/qa/dashboard').json
        def ofNobody = api.get('/api/qa/dashboard?lineOfBusiness=Nobody%20has%20this').json

        then: 'without a filter every business service is listed, for the last 30 days'
        everything.range == '30d'
        everything.trend.size() == 30
        everything.businessServices*.departmentId.containsAll([department.id, empty.id])
        everything.businessServices.findAll { it.departmentId != null }*.name ==
                everything.businessServices.findAll { it.departmentId != null }*.name.toSorted(String.CASE_INSENSITIVE_ORDER)
        everything.linesOfBusiness == everything.linesOfBusiness.toSorted(String.CASE_INSENSITIVE_ORDER)
        everything.totals.applications == everything.businessServices*.totals*.applications.sum()
        everything.totals.applications >= 2
        consistent(everything.totals as Map)
        addsUp(everything.trend as List<Map>, everything.totals as Map)

        and: 'a line of business nobody has shows nothing'
        ofNobody.businessServices == []
        ofNobody.totals == NO_TOTALS
        ofNobody.trend == []

        and: 'an unknown business service is not found'
        api.get('/api/qa/dashboard/business-services/999999').status == 404
    }

    def "a QM Metrics dashboard of #range has #points points and totals that add up"() {
        given:
        takePart(ledger)

        when:
        def ofAll = api.get("/api/qa/dashboard?range=$range").json
        def ofService = api.get("/api/qa/dashboard/business-services/$department.id?range=$range").json
        def ofApplication = api.get("/api/qa/dashboard/applications/$ledger.id?range=$range").json

        then:
        [ofAll, ofService, ofApplication]*.range == [range] * 3
        [ofAll, ofService, ofApplication]*.trend*.size() == [points] * 3
        [ofAll, ofService, ofApplication].every { it.trend.every { point -> point.keySet() as List == TREND_POINT } }
        [ofAll, ofService, ofApplication].every { it.totals.keySet() as List == TOTALS }
        [ofAll, ofService, ofApplication].every { consistent(it.totals as Map) }
        [ofAll, ofService, ofApplication].every { addsUp(it.trend as List<Map>, it.totals as Map) }
        ofService.totals == ofApplication.totals
        ofService.trend == ofApplication.trend
        ofApplication.trend*.date == ofApplication.trend*.date.toSorted()
        ofApplication.trend.last().date <= LocalDate.now().toString()

        where:
        range  || points
        '7d'   || 7
        '30d'  || 30
        '90d'  || 13
        '180d' || 26
        '365d' || 12
    }

    def "the range #range is refused by every QM Metrics dashboard"() {
        when:
        def responses = [api.get("/api/qa/dashboard?range=$range"),
                         api.get("/api/qa/dashboard/business-services/$department.id?range=$range"),
                         api.get("/api/qa/dashboard/applications/$ledger.id?range=$range")]

        then:
        responses*.status == [400] * 3
        responses.every { it.json.errors == [[field: 'range', message: 'use one of 7d, 30d, 90d, 180d, 365d']] }

        where:
        range << ['1d', '30', 'month', '30D']
    }

    def "the QM Metrics dashboard of an application shows its figures, defects by severity, targets and the 14 charts"() {
        given:
        belongsTo(department, 'Investor Services')
        def apolloId = "APM-$ledger.code".toString()
        api.put("/api/products/$ledger.id/apollo-id", [apolloId: apolloId])
        takePart(ledger, [qaLead: 'Anna QA', targets: [coveragePercent: 70]])
        def bbh = api.get('/api/qa/defaults').json.targets

        when:
        def response = api.get("/api/qa/dashboard/applications/$ledger.id")
        def dashboard = response.json

        then:
        response.status == 200
        dashboard.keySet() as List == ['range', 'source', 'application', 'totals', 'trend', 'defectsBySeverity',
                                       'targets', 'panels']
        [dashboard.range, dashboard.source] == ['30d', 'SAMPLE']
        dashboard.application == [productId   : ledger.id, name: ledger.name, code: ledger.code, apolloId: apolloId,
                                  departmentId: department.id, departmentName: department.name,
                                  lineOfBusiness: 'Investor Services', qaLead: 'Anna QA', enabled: true]
        dashboard.totals.applications == 1
        dashboard.totals.testExecutions > 0
        dashboard.totals.status in BY_SEVERITY
        consistent(dashboard.totals as Map)
        addsUp(dashboard.trend as List<Map>, dashboard.totals as Map)
        dashboard.defectsBySeverity*.severity == ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']
        dashboard.defectsBySeverity*.count.sum() == dashboard.totals.openDefects
        dashboard.defectsBySeverity[0].count == dashboard.totals.criticalDefects
        dashboard.targets == [coverageTarget    : 70, passRateTarget: bbh.passRatePercent,
                              maxCriticalDefects: bbh.maxCriticalDefects]
        dashboard.panels*.chart == CHARTS
        dashboard.panels.every { it.keySet() as List == ['chart', 'category', 'title', 'embedUrl', 'dashboardUrl'] }
        dashboard.panels*.category.unique() == ['TEST_EXECUTION', 'AUTOMATED_TESTING', 'MANUAL_TESTING', 'QUALITY_ISSUES']
        dashboard.panels.find { it.chart == 'DEFECT_SEVERITY' }.title == 'Defect severity distribution'

        and: 'the same day the same figures come back'
        api.get("/api/qa/dashboard/applications/$ledger.id?range=30d").json == dashboard
    }

    def "an application that does not take part in QM Metrics has a dashboard without figures, a hidden one has none"() {
        given:
        def takenOut = areaProduct('Taken out')
        def hidden = areaProduct('Hidden')
        takePart(takenOut, [enabled: false, qaLead: 'Anna QA'])
        takePart(hidden, [visible: false])

        when:
        def neverSetUp = api.get("/api/qa/dashboard/applications/$ledger.id")
        def notTakingPart = api.get("/api/qa/dashboard/applications/$takenOut.id?range=7d")
        def notShown = api.get("/api/qa/dashboard/applications/$hidden.id")

        then:
        [neverSetUp, notTakingPart]*.status == [200, 200]
        [neverSetUp, notTakingPart].every {
            !it.json.application.enabled && it.json.totals == NO_TOTALS && it.json.trend == [] &&
                    it.json.defectsBySeverity == ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'].collect { [severity: it, count: 0] } &&
                    it.json.panels*.chart == CHARTS
        }
        notTakingPart.json.application.qaLead == 'Anna QA'
        notTakingPart.json.range == '7d'
        notShown.status == 404
        notShown.json.detail == "$hidden.name is not shown in QM Metrics"
        api.get('/api/qa/dashboard/applications/999999').status == 404

        and: 'the administration still lists the hidden one'
        api.get("/api/qa/applications/$hidden.id").json.subMap(['enabled', 'visible', 'setUp']) ==
                [enabled: true, visible: false, setUp: true]
        api.get('/api/action-history').json.find { it.productId == hidden.id && it.actionType == 'UPDATE_QA_APPLICATION' }
                .details.endsWith('; hidden in QM Metrics')
    }

    def "the QM Metrics summary of the landing page counts who takes part in BBH, a business service or an application"() {
        given:
        def hub = areaProduct('Hub')
        def hidden = areaProduct('Hidden')
        def takenOut = areaProduct('Taken out')
        [ledger, hub].each { takePart(it) }
        takePart(hidden, [visible: false])
        takePart(takenOut, [enabled: false])

        when:
        def ofService = api.get("/api/qa/summary?departmentId=$department.id")
        def ofLedger = api.get("/api/qa/summary?productId=$ledger.id&departmentId=$department.id").json
        def ofTakenOut = api.get("/api/qa/summary?productId=$takenOut.id").json
        def ofBbh = api.get('/api/qa/summary').json
        def month = api.get("/api/qa/dashboard/business-services/$department.id?range=30d").json

        then:
        ofService.status == 200
        ofService.json == [source     : 'SAMPLE', applications: 2, notSetUp: 1,
                           automationCoverage: month.totals.automationCoverage,
                           openDefects: month.totals.openDefects, status: month.totals.status]
        ofLedger.subMap(['source', 'applications', 'notSetUp']) == [source: 'SAMPLE', applications: 1, notSetUp: 0]
        ofLedger.status in BY_SEVERITY
        ofTakenOut == [source     : 'SAMPLE', applications: 0, notSetUp: 1, automationCoverage: null,
                       openDefects: 0, status: 'NO_DATA']
        ofBbh.applications >= 2
        ofBbh.notSetUp >= 1
        api.get('/api/qa/summary?departmentId=999999').status == 404
        api.get('/api/qa/summary?productId=999999').status == 404
    }

    def "a business service gets its line of business for QM Metrics at the version it was read at"() {
        given:
        def lineOfBusiness = "Line ${uniqueCode()}".toString()

        when:
        def listed = api.get('/api/qa/business-services')
        def before = listed.json.find { it.departmentId == department.id }

        then:
        listed.status == 200
        before == [departmentId: department.id, name: department.name, lineOfBusiness: null, applicationCount: 1,
                   version     : null]
        listed.json*.name == listed.json*.name.toSorted(String.CASE_INSENSITIVE_ORDER)

        when:
        def saved = api.put("/api/qa/business-services/$department.id", [lineOfBusiness: " $lineOfBusiness ", version: null])

        then:
        saved.status == 200
        saved.json == [departmentId: department.id, name: department.name, lineOfBusiness: lineOfBusiness,
                       applicationCount: 1, version: 0]
        api.get('/api/qa/business-services').json.find { it.departmentId == department.id } == saved.json
        api.get("/api/qa/applications/$ledger.id").json.lineOfBusiness == lineOfBusiness
        api.get('/api/qa/dashboard').json.linesOfBusiness.contains(lineOfBusiness)

        when:
        def stale = api.put("/api/qa/business-services/$department.id", [lineOfBusiness: 'Markets', version: null])
        def tooLong = api.put("/api/qa/business-services/$department.id", [lineOfBusiness: 'L' * 201, version: 0])
        def unknown = api.put('/api/qa/business-services/999999', [lineOfBusiness: 'Markets', version: null])
        def cleared = api.put("/api/qa/business-services/$department.id", [lineOfBusiness: null, version: 0])

        then:
        stale.status == 409
        tooLong.status == 400
        tooLong.json.errors*.field == ['lineOfBusiness']
        unknown.status == 404
        unknown.json.detail == 'Business service 999999 does not exist'
        cleared.status == 200
        cleared.json.subMap(['lineOfBusiness', 'version']) == [lineOfBusiness: null, version: 1]
        api.get("/api/qa/applications/$ledger.id").json.lineOfBusiness == null
        !api.get('/api/qa/dashboard').json.linesOfBusiness.contains(lineOfBusiness)

        and: 'the action history has every attempt under the business service'
        api.get('/api/action-history').json.findAll { it.actionType == 'UPDATE_QA_BUSINESS_SERVICE' && it.departmentId == department.id }
                .collect { [it.resourceType, it.resourceName, it.departmentName, it.status, it.details] } == [
                ['QA_BUSINESS_SERVICE', department.name, department.name, 'SUCCESS', 'Belongs to no line of business in QM Metrics'],
                ['QA_BUSINESS_SERVICE', department.name, department.name, 'FAILURE', tooLong.json.detail],
                ['QA_BUSINESS_SERVICE', department.name, department.name, 'FAILURE', stale.json.detail],
                ['QA_BUSINESS_SERVICE', department.name, department.name, 'SUCCESS',
                 "Belongs to the line of business $lineOfBusiness in QM Metrics".toString()]]
    }

    def "a deleted business service takes its line of business with it"() {
        given:
        def retired = api.post('/api/departments', [name: "Areas ${uniqueCode()}".toString()]).json as Map
        belongsTo(retired, 'Markets')

        when:
        def deleted = api.delete("/api/departments/$retired.id")

        then:
        deleted.status == 204
        api.get('/api/qa/business-services').json.every { it.departmentId != retired.id }
        jdbc.queryForObject('SELECT COUNT(*) FROM QA_DEPARTMENT WHERE DEPARTMENT_ID = ?', Integer, retired.id) == 0
    }

    def "the Grafana panels of QM Metrics are mapped per chart and shown on the dashboard of an application"() {
        given:
        def original = api.get('/api/qa/grafana').json
        def apolloId = "APM-$ledger.code".toString()
        def hub = areaProduct('Hub')
        api.put("/api/products/$ledger.id/apollo-id", [apolloId: apolloId])
        def profile = takePart(ledger)
        takePart(hub)

        expect:
        original.keySet() as List == ['dashboardUrl', 'variable', 'panels', 'version']
        original.panels*.chart == CHARTS
        original.panels.every { it.keySet() as List == ['chart', 'category', 'title', 'panelId', 'dashboardUrl'] }
        original.panels.find { it.chart == 'PASSED_VS_FAILED' }.subMap(['category', 'title']) ==
                [category: 'TEST_EXECUTION', title: 'Passed vs failed tests']

        when:
        def saved = api.put('/api/qa/grafana', [
                dashboardUrl: ' https://grafana.bbh.com/d/qm-default/quality?orgId=1 ', variable: 'apollo',
                panels      : [[chart: 'TEST_EXECUTION_TRENDS', panelId: 2, dashboardUrl: null],
                               [chart: 'OPEN_DEFECTS', panelId: 12, dashboardUrl: 'https://grafana.bbh.com/d/defects/all']],
                version     : original.version])
        def panels = panelsOf(ledger, '7d')

        then:
        saved.status == 200
        saved.json.dashboardUrl == 'https://grafana.bbh.com/d/qm-default/quality?orgId=1'
        saved.json.variable == 'apollo'
        saved.json.version == (original.version == null ? 0 : original.version + 1)
        saved.json.panels*.chart == CHARTS
        saved.json.panels.find { it.chart == 'TEST_EXECUTION_TRENDS' }.subMap(['panelId', 'dashboardUrl']) ==
                [panelId: 2, dashboardUrl: null]
        saved.json.panels.find { it.chart == 'OPEN_DEFECTS' }.subMap(['panelId', 'dashboardUrl']) ==
                [panelId: 12, dashboardUrl: 'https://grafana.bbh.com/d/defects/all']
        api.get('/api/qa/grafana').json == saved.json

        and: 'the BBH targets live in the same settings: untouched, at the same version'
        api.get('/api/qa/defaults').json.targets == api.get("/api/qa/applications/$hub.id").json.effectiveTargets
        api.get('/api/qa/defaults').json.version == saved.json.version

        and: 'a chart with a panel is embedded from the default dashboard, or from its own when it has one'
        panels.TEST_EXECUTION_TRENDS.embedUrl == 'https://grafana.bbh.com/d-solo/qm-default/quality?orgId=1' +
                "&panelId=2&var-apollo=$apolloId&from=now-7d&to=now&theme=light"
        panels.TEST_EXECUTION_TRENDS.dashboardUrl == 'https://grafana.bbh.com/d/qm-default/quality?orgId=1' +
                "&var-apollo=$apolloId&from=now-7d&to=now"
        panels.OPEN_DEFECTS.embedUrl == 'https://grafana.bbh.com/d-solo/defects/all' +
                "?panelId=12&var-apollo=$apolloId&from=now-7d&to=now&theme=light"
        panels.OPEN_DEFECTS.dashboardUrl == "https://grafana.bbh.com/d/defects/all?var-apollo=$apolloId&from=now-7d&to=now"

        and: 'a chart without a panel is not embedded and still links to the dashboard'
        panels.CODE_QUALITY.embedUrl == null
        panels.CODE_QUALITY.dashboardUrl == panels.TEST_EXECUTION_TRENDS.dashboardUrl

        and: 'an application without Apollo ID is embedded without the dashboard variable, for the range asked'
        panelsOf(hub, '90d').TEST_EXECUTION_TRENDS.embedUrl ==
                'https://grafana.bbh.com/d-solo/qm-default/quality?orgId=1&panelId=2&from=now-90d&to=now&theme=light'

        when: 'the application has its own dashboard'
        takePart(ledger, [dashboardUrl: 'https://grafana.bbh.com/d/ledger/own', version: profile.version])
        def own = panelsOf(ledger, '30d')

        then: 'it replaces the default, not the dashboard of a panel'
        own.TEST_EXECUTION_TRENDS.embedUrl == 'https://grafana.bbh.com/d-solo/ledger/own' +
                "?panelId=2&var-apollo=$apolloId&from=now-30d&to=now&theme=light"
        own.OPEN_DEFECTS.embedUrl == 'https://grafana.bbh.com/d-solo/defects/all' +
                "?panelId=12&var-apollo=$apolloId&from=now-30d&to=now&theme=light"
        own.CODE_QUALITY == [chart   : 'CODE_QUALITY', category: 'QUALITY_ISSUES', title: 'Code quality',
                             embedUrl: null,
                             dashboardUrl: "https://grafana.bbh.com/d/ledger/own?var-apollo=$apolloId&from=now-30d&to=now".toString()]

        when:
        def stale = api.put('/api/qa/grafana', [dashboardUrl: null, variable: null, panels: [], version: original.version])
        def invalid = api.put('/api/qa/grafana', [
                dashboardUrl: 'grafana', variable: 'apollo id',
                panels      : [[chart: 'OPEN_DEFECTS', panelId: 0, dashboardUrl: 'ftp://grafana.bbh.com/d/defects'],
                               [chart: 'OPEN_DEFECTS', panelId: 3, dashboardUrl: null]],
                version     : saved.json.version])
        def changed = api.put('/api/qa/grafana', [
                dashboardUrl: null, variable: null,
                panels      : [[chart: 'OPEN_DEFECTS', panelId: null, dashboardUrl: null],
                               [chart: 'CODE_QUALITY', panelId: 30, dashboardUrl: null]],
                version     : saved.json.version])
        def afterwards = panelsOf(hub, '30d')

        then:
        stale.status == 409
        invalid.status == 400
        invalid.json.errors*.field == ['dashboardUrl', 'variable', 'panels[0].panelId', 'panels[0].dashboardUrl',
                                       'panels[1].chart']
        changed.status == 200
        changed.json.subMap(['dashboardUrl', 'variable']) == [dashboardUrl: null, variable: null]

        and: 'a chart that is not named keeps its panel, one sent without panel id loses it'
        changed.json.panels.findAll { it.panelId != null }.collect { [it.chart, it.panelId] } ==
                [['TEST_EXECUTION_TRENDS', 2], ['CODE_QUALITY', 30]]

        and: 'without any dashboard nothing is embedded'
        afterwards.values().every { it.embedUrl == null && it.dashboardUrl == null }
        panelsOf(ledger, '30d').CODE_QUALITY.embedUrl == 'https://grafana.bbh.com/d-solo/ledger/own' +
                "?panelId=30&var-apollo_id=$apolloId&from=now-30d&to=now&theme=light"

        and: 'the action history has the changes'
        api.get('/api/action-history').json.findAll { it.actionType == 'UPDATE_QA_GRAFANA' }.take(4)
                .collect { [it.resourceType, it.resourceName, it.status, it.details] } == [
                ['QA_SETTINGS', 'QM Metrics Grafana panels', 'SUCCESS',
                 'Saved the Grafana panels of QM Metrics: 2 of 14 charts show a panel, no default dashboard'],
                ['QA_SETTINGS', 'QM Metrics Grafana panels', 'FAILURE', invalid.json.detail],
                ['QA_SETTINGS', 'QM Metrics Grafana panels', 'FAILURE', stale.json.detail],
                ['QA_SETTINGS', 'QM Metrics Grafana panels', 'SUCCESS',
                 'Saved the Grafana panels of QM Metrics: 2 of 14 charts show a panel, ' +
                         'default dashboard https://grafana.bbh.com/d/qm-default/quality?orgId=1']]

        cleanup:
        def current = api.get('/api/qa/grafana').json
        api.put('/api/qa/grafana', [dashboardUrl: original?.dashboardUrl, variable: original?.variable,
                                    panels      : original?.panels?.collect { it.subMap(['chart', 'panelId', 'dashboardUrl']) },
                                    version     : current.version])
    }

    def "the Apollo ID of an application is mapped on its own, unique in BBH, and nothing else of the product changes"() {
        given:
        def apolloId = "APM-$ledger.code".toString()
        def other = areaProduct('Other')

        when:
        def saved = api.put("/api/products/$ledger.id/apollo-id", [apolloId: " $apolloId "])
        def product = api.get("/api/products/$ledger.id").json

        then:
        saved.status == 200
        saved.json == [productId: ledger.id, apolloId: apolloId]
        product.apolloId == apolloId
        product.version == ledger.version + 1
        product.subMap(['code', 'name', 'departmentId']) == ledger.subMap(['code', 'name', 'departmentId'])
        product.services == ledger.services
        api.get("/api/qa/applications/$ledger.id").json.apolloId == apolloId
        api.get('/api/qa/applications').json.find { it.productId == ledger.id }.apolloId == apolloId

        when:
        def taken = api.put("/api/products/$other.id/apollo-id", [apolloId: apolloId.toLowerCase()])
        def invalid = api.put("/api/products/$other.id/apollo-id", [apolloId: 'not an id'])
        def tooLong = api.put("/api/products/$other.id/apollo-id", [apolloId: 'A' * 101])
        def unknown = api.put('/api/products/999999/apollo-id', [apolloId: 'APM-1'])
        def kept = api.put("/api/products/$ledger.id/apollo-id", [apolloId: apolloId])

        then:
        taken.status == 409
        taken.json.detail == "Apollo ID ${apolloId.toLowerCase()} is already used by $ledger.name"
        invalid.status == 400
        invalid.json.errors*.field == ['apolloId']
        tooLong.status == 400
        tooLong.json.errors*.field == ['apolloId']
        unknown.status == 404
        kept.status == 200
        api.get("/api/products/$other.id").json.apolloId == null

        when:
        def removed = api.put("/api/products/$ledger.id/apollo-id", [apolloId: null])
        def moved = api.put("/api/products/$other.id/apollo-id", [apolloId: apolloId])

        then:
        removed.status == 200
        removed.json == [productId: ledger.id, apolloId: null]
        api.get("/api/products/$ledger.id").json.apolloId == null
        moved.status == 200
        moved.json == [productId: other.id, apolloId: apolloId]

        and: 'the action history has every attempt under the business service and the application'
        api.get('/api/action-history').json.findAll { it.actionType == 'UPDATE_APOLLO_ID' && it.productId in [ledger.id, other.id] }
                .collect { [it.resourceType, it.resourceName, it.departmentId, it.status, it.details] } == [
                ['PRODUCT', other.name, department.id, 'SUCCESS', "Set the Apollo ID to $apolloId".toString()],
                ['PRODUCT', ledger.name, department.id, 'SUCCESS', 'Removed the Apollo ID'],
                ['PRODUCT', ledger.name, department.id, 'SUCCESS', "Set the Apollo ID to $apolloId".toString()],
                ['PRODUCT', other.name, department.id, 'FAILURE', tooLong.json.detail],
                ['PRODUCT', other.name, department.id, 'FAILURE', invalid.json.detail],
                ['PRODUCT', other.name, department.id, 'FAILURE', taken.json.detail],
                ['PRODUCT', ledger.name, department.id, 'SUCCESS', "Set the Apollo ID to $apolloId".toString()]]
    }

    def "without the header the administrator of OneView has every permission of Agile COE"() {
        when:
        def access = api.get('/api/agile/access')

        then:
        access.status == 200
        access.json.keySet() == ['user', 'viewingAs', 'administrator', 'roles', 'executive', 'configure', 'people'] as Set
        access.json.subMap(['user', 'viewingAs', 'administrator', 'roles', 'executive', 'configure']) ==
                [user     : [email: 'mateusz.matan@bbh.com', displayName: 'Mateusz Matan'], viewingAs: null,
                 administrator: true, roles: [], executive: true, configure: true]
        access.json.people == access.json.people.toSorted()
        api.withHeader(VIEW_AS, '  ').get('/api/agile/access').json.viewingAs == null
    }

    def "the administrator views Agile COE as a person and has what the roles of that person allow"() {
        given:
        def anna = person('anna')
        def pillar = "Pillar ${uniqueCode()}".toString()
        def head = assign(email: anna.toUpperCase(), role: 'DEPARTMENT_HEAD', departmentId: department.id)
        def owner = assign(email: anna, role: 'SYSTEM_OWNER', productId: ledger.id)

        when:
        def access = viewedAs(" $anna ").get('/api/agile/access')

        then:
        access.status == 200
        access.json.subMap(['user', 'viewingAs', 'administrator', 'executive', 'configure']) ==
                [user: [email: anna, displayName: anna], viewingAs: anna, administrator: false, executive: false,
                 configure: false]
        access.json.roles == [
                [role     : 'DEPARTMENT_HEAD', pillar: null, departmentId: department.id, departmentName: department.name,
                 productId: null, productName: null, departmentDashboard: true],
                [role     : 'SYSTEM_OWNER', pillar: null, departmentId: null, departmentName: null, productId: ledger.id,
                 productName: ledger.name, departmentDashboard: false]]
        access.json.people.contains(anna)
        access.json.people == access.json.people.toSorted()
        access.json.people == api.get('/api/agile/access').json.people

        when: 'an executive of a pillar may open the first level'
        def executive = assign(email: anna, role: 'EXECUTIVE', pillar: pillar)
        def asExecutive = viewedAs(anna).get('/api/agile/access').json

        then:
        asExecutive.executive
        !asExecutive.configure
        !asExecutive.administrator
        asExecutive.roles.last() == [role     : 'EXECUTIVE', pillar: pillar, departmentId: null, departmentName: null,
                                     productId: null, productName: null, departmentDashboard: true]

        when: 'an administrator of a department only is no administrator, one of everywhere is'
        def scoped = assign(email: anna, role: 'ADMIN', departmentId: department.id)
        def asScoped = viewedAs(anna).get('/api/agile/access').json
        def everywhere = assign(email: anna, role: 'ADMIN')
        def asAdministrator = viewedAs(anna).get('/api/agile/access').json

        then:
        [asScoped.administrator, asScoped.configure] == [false, false]
        [asAdministrator.administrator, asAdministrator.executive, asAdministrator.configure] == [true, true, true]
        asAdministrator.user == [email: anna, displayName: anna]
        asAdministrator.roles*.role == ['DEPARTMENT_HEAD', 'SYSTEM_OWNER', 'EXECUTIVE', 'ADMIN', 'ADMIN']
        viewedAs(anna).get('/api/agile/settings').status == 200

        cleanup:
        [head, owner, executive, scoped, everywhere].findAll().each { api.delete("/api/agile/roles/assignments/$it.id") }
    }

    def "a person who may not configure Agile COE is refused every change and the pages of the configuration, not the list of teams"() {
        given:
        def anna = person('anna')
        def coach = assign(email: anna, role: 'AGILE_COACH')
        def viewed = viewedAs(anna)
        def settings = api.get('/api/agile/settings').json
        def editable = settings.subMap(SETTINGS_VALUES) + [version: settings.version]

        when:
        def refused = [viewed.get('/api/agile/settings'),
                       viewed.put('/api/agile/settings', editable + [participationThreshold: 99]),
                       viewed.get('/api/agile/departments'),
                       viewed.put("/api/agile/departments/$department.id", [pillar: 'Other', version: null]),
                       viewed.get('/api/agile/roles'),
                       viewed.post('/api/agile/roles/assignments', [email: anna, role: 'ADMIN']),
                       viewed.put("/api/agile/roles/assignments/$coach.id", [email: anna, role: 'ADMIN', version: 0]),
                       viewed.delete("/api/agile/roles/assignments/$coach.id"),
                       viewed.put('/api/agile/roles/matrix', [entries: [[role: 'AGILE_COACH', permission: 'CONFIGURE', allowed: true]]]),
                       viewed.put("/api/agile/applications/$ledger.id", [enabled: true, version: null])]

        then:
        refused*.status == [403] * 10
        refused.every { it.header('Content-Type').startsWith('application/problem+json') }
        refused*.json.every { [it.title, it.status, it.detail] == ['Forbidden', 403, NO_CONFIGURE] }

        and: 'nothing was changed'
        api.get('/api/agile/settings').json == settings
        api.get('/api/agile/departments').json.find { it.departmentId == department.id }.version == null
        api.get('/api/agile/roles').json.assignments.findAll { it.email == anna } == [coach]
        api.get('/api/agile/roles').json.matrix.every { it.allowed == it.byDefault }
        !api.get("/api/agile/applications/$ledger.id").json.setUp

        and: 'the teams are read without a permission'
        viewed.get('/api/agile/applications').json.find { it.productId == ledger.id } ==
                api.get('/api/agile/applications').json.find { it.productId == ledger.id }
        viewed.get("/api/agile/applications/$ledger.id").status == 200
        viewedAs(person('nobody')).get('/api/agile/applications').status == 200

        and: 'the refused change of the team is in the action history as failed, by the administrator who viewed'
        api.get('/api/action-history').json.findAll { it.productId == ledger.id && it.resourceType == 'AGILE_APPLICATION' }
                .collect { [it.actionType, it.username, it.status, it.details] } ==
                [['UPDATE_AGILE_APPLICATION', 'mateusz.matan', 'FAILURE', NO_CONFIGURE]]

        cleanup:
        api.delete("/api/agile/roles/assignments/$coach.id")
    }

    def "the roles of Agile COE are given, changed at their version and taken back, once per person, role and scope"() {
        given:
        def anna = person('anna')

        when:
        def created = api.post('/api/agile/roles/assignments', [email: " ${anna.toUpperCase()} ".toString(),
                role: 'DEPARTMENT_HEAD', pillar: null, departmentId: department.id, productId: null])
        def id = created.json.id

        then:
        created.status == 201
        created.json == [id       : id, email: anna, role: 'DEPARTMENT_HEAD', pillar: null, departmentId: department.id,
                         departmentName: department.name, productId: null, productName: null, version: 0]

        when:
        def twice = api.post('/api/agile/roles/assignments', [email: anna, role: 'DEPARTMENT_HEAD', departmentId: department.id])
        def invalid = api.post('/api/agile/roles/assignments', [email: 'anna', role: null, pillar: 'Other', productId: ledger.id])
        def noProduct = api.post('/api/agile/roles/assignments', [email: anna, role: 'SYSTEM_OWNER', productId: 999999])
        def noDepartment = api.post('/api/agile/roles/assignments', [email: anna, role: 'DEPARTMENT_HEAD', departmentId: 999999])
        def noRole = api.post('/api/agile/roles/assignments', [email: anna, role: 'SCRUM_MASTER'])

        then:
        twice.status == 409
        twice.json.detail == "$anna already is Department head of the department ${department.name}."
        invalid.status == 400
        invalid.json.errors == [[field: 'email', message: 'must be an e-mail address such as name@bbh.com'],
                                [field: 'role', message: 'choose the role'],
                                [field: 'scope', message: 'choose a pillar, a department or a product, not more than one of them']]
        noProduct.status == 400
        noProduct.json.errors == [[field: 'productId', message: 'choose an existing product']]
        noDepartment.status == 400
        noDepartment.json.errors == [[field: 'departmentId', message: 'choose an existing department']]
        noRole.status == 400
        api.get('/api/agile/roles').json.assignments.findAll { it.email == anna }*.id == [id]

        when:
        def changed = api.put("/api/agile/roles/assignments/$id", [email: anna, role: 'SYSTEM_OWNER', pillar: null,
                departmentId: null, productId: ledger.id, version: 0])
        def stale = api.put("/api/agile/roles/assignments/$id", [email: anna, role: 'TEAM_OWNER', productId: ledger.id, version: 0])
        def other = assign(email: anna, role: 'TEAM_OWNER', productId: ledger.id)
        def second = api.put("/api/agile/roles/assignments/$other.id", [email: anna, role: 'SYSTEM_OWNER', productId: ledger.id,
                version: 0])
        def listed = api.get('/api/agile/roles')
        def order = listed.json.assignments.collect { [it.email, ROLES.indexOf(it.role)] }

        then:
        changed.status == 200
        changed.json == [id       : id, email: anna, role: 'SYSTEM_OWNER', pillar: null, departmentId: null,
                         departmentName: null, productId: ledger.id, productName: ledger.name, version: 1]
        stale.status == 409
        stale.json.detail == STALE
        second.status == 409
        second.json.detail == "$anna already is System owner of the product ${ledger.name}."
        listed.status == 200
        listed.json.assignments.findAll { it.email == anna } == [changed.json, other]
        order == order.toSorted { a, b -> a[0] <=> b[0] ?: a[1] <=> b[1] }
        listed.json.matrix.size() == ROLES.size() * PERMISSIONS.size()

        when:
        def removed = api.delete("/api/agile/roles/assignments/$id")

        then:
        removed.status == 204
        api.delete("/api/agile/roles/assignments/$id").status == 404
        api.put("/api/agile/roles/assignments/$id", [email: anna, role: 'ADMIN', version: 1]).json.detail ==
                "Role assignment $id does not exist"
        api.get('/api/agile/roles').json.assignments.findAll { it.email == anna }*.id == [other.id]

        and: 'the action history has every attempt under the person, the department or the product'
        api.get('/api/action-history').json.findAll { it.resourceType == 'AGILE_ROLE' && it.resourceName == anna }
                .collect { [it.actionType, it.departmentId, it.productId, it.status, it.details] } == [
                ['DELETE_AGILE_ROLE', null, ledger.id, 'SUCCESS',
                 "Is no longer System owner of the product $ledger.name in Agile COE".toString()],
                ['UPDATE_AGILE_ROLE', null, ledger.id, 'FAILURE', second.json.detail],
                ['CREATE_AGILE_ROLE', null, ledger.id, 'SUCCESS',
                 "Is Team owner of the product $ledger.name in Agile COE".toString()],
                ['UPDATE_AGILE_ROLE', null, ledger.id, 'FAILURE', STALE],
                ['UPDATE_AGILE_ROLE', null, ledger.id, 'SUCCESS',
                 "Was Department head of the department $department.name, is System owner of the product $ledger.name in Agile COE".toString()],
                ['CREATE_AGILE_ROLE', 999999, null, 'FAILURE', 'choose an existing department'],
                ['CREATE_AGILE_ROLE', null, 999999, 'FAILURE', 'choose an existing product'],
                ['CREATE_AGILE_ROLE', department.id, null, 'FAILURE', twice.json.detail],
                ['CREATE_AGILE_ROLE', department.id, null, 'SUCCESS',
                 "Is Department head of the department $department.name in Agile COE".toString()]]

        cleanup:
        other && api.delete("/api/agile/roles/assignments/$other.id")
    }

    def "the permissions of a role are changed for everybody who holds it, those of the administrator are fixed"() {
        given:
        def anna = person('anna')
        def owner = assign(email: anna, role: 'TEAM_OWNER')
        def before = api.get('/api/agile/roles').json.matrix
        def grant = [[role: 'TEAM_OWNER', permission: 'CONFIGURE', allowed: true],
                     [role: 'TEAM_OWNER', permission: 'VIEW_RESULTS', allowed: false]]
        def takeBack = [[role: 'TEAM_OWNER', permission: 'CONFIGURE', allowed: false],
                        [role: 'TEAM_OWNER', permission: 'VIEW_RESULTS', allowed: true]]

        expect: 'the matrix of BBH until somebody changes it'
        before.collect { [it.role, it.permission] } == ROLES.collectMany { role -> PERMISSIONS.collect { [role, it] } }
        before.every { it.allowed == it.byDefault }
        before.findAll { it.role == 'ADMIN' }.every { it.allowed }
        before.findAll { it.permission == 'CONFIGURE' && it.allowed }*.role == ['ADMIN']
        before.findAll { it.role == 'TEAM_MEMBER' && it.allowed }*.permission == ['VIEW_PRODUCT']
        !viewedAs(anna).get('/api/agile/access').json.configure

        when:
        def changed = api.put('/api/agile/roles/matrix', [entries: grant])

        then:
        changed.status == 200
        changed.json.keySet() == ['assignments', 'matrix'] as Set
        changed.json.matrix.findAll { it.allowed != it.byDefault } == [
                [role: 'TEAM_OWNER', permission: 'VIEW_RESULTS', allowed: false, byDefault: true],
                [role: 'TEAM_OWNER', permission: 'CONFIGURE', allowed: true, byDefault: false]]
        api.get('/api/agile/roles').json.matrix == changed.json.matrix
        viewedAs(anna).get('/api/agile/access').json.configure
        viewedAs(anna).get('/api/agile/roles').status == 200
        jdbc.queryForObject("SELECT COUNT(*) FROM AGL_ROLE_PERMISSION WHERE ROLE_NAME = 'TEAM_OWNER'", Integer) == 2

        when:
        def fixed = api.put('/api/agile/roles/matrix', [entries: [[role: 'ADMIN', permission: 'CONFIGURE', allowed: false]]])
        def incomplete = api.put('/api/agile/roles/matrix', [entries: [[role: 'TEAM_OWNER', permission: null, allowed: true],
                                                                      [role: 'TEAM_OWNER', permission: 'VIEW_REPORTS']]])

        then:
        fixed.status == 400
        fixed.json.errors == [[field: 'entries[0].role', message: 'the permissions of Administrator are fixed']]
        incomplete.status == 400
        incomplete.json.errors*.field == ['entries[0].permission', 'entries[1].allowed']
        api.get('/api/agile/roles').json.matrix == changed.json.matrix

        when:
        def restored = api.put('/api/agile/roles/matrix', [entries: takeBack])

        then:
        restored.status == 200
        restored.json.matrix == before
        jdbc.queryForObject("SELECT COUNT(*) FROM AGL_ROLE_PERMISSION WHERE ROLE_NAME = 'TEAM_OWNER'", Integer) == 0
        viewedAs(anna).get('/api/agile/roles').status == 403

        and: 'the action history says how many permissions differ from the default'
        api.get('/api/action-history').json.findAll { it.actionType == 'UPDATE_AGILE_PERMISSIONS' }.take(4)
                .collect { [it.resourceType, it.resourceName, it.status, it.details] } == [
                ['AGILE_PERMISSIONS', 'Agile COE permissions', 'SUCCESS',
                 'Saved the permissions of the roles of Agile COE: 0 differ from the default'],
                ['AGILE_PERMISSIONS', 'Agile COE permissions', 'FAILURE', incomplete.json.detail],
                ['AGILE_PERMISSIONS', 'Agile COE permissions', 'FAILURE', fixed.json.detail],
                ['AGILE_PERMISSIONS', 'Agile COE permissions', 'SUCCESS',
                 'Saved the permissions of the roles of Agile COE: 2 differ from the default']]

        cleanup:
        api.put('/api/agile/roles/matrix', [entries: takeBack])
        owner && api.delete("/api/agile/roles/assignments/$owner.id")
    }

    def "the settings of Agile COE start with the values of BBH and are changed at the version they were read at"() {
        given:
        def current = api.get('/api/agile/settings')
        def before = current.json.subMap(SETTINGS_VALUES)

        expect:
        current.status == 200
        current.json.keySet() == (SETTINGS_VALUES + ['minimumResponses', 'validityConfirmed', 'delivery', 'version']) as Set
        current.json.minimumResponses == 3
        before == [participationThreshold: 70, validityMonths: 6, reminderAfterDays: 7, responseDays: 14,
                   coachEmail: 'agilecoreteam@bbh.com', portalUrl: null, invitationText: INVITATION]
        current.json.validityConfirmed == false
        current.json.delivery == [mode: 'RECORD_ONLY']

        when:
        def saved = api.put('/api/agile/settings', [participationThreshold: 85, validityMonths: 12, reminderAfterDays: 5,
                responseDays: 21, coachEmail: ' Coaches@bbh.com ', portalUrl: 'https://oneview.bbh.com/', invitationText: '  ',
                version: current.json.version])

        then:
        saved.status == 200
        saved.json == [participationThreshold: 85, minimumResponses: 3, validityMonths: 12, validityConfirmed: false,
                       reminderAfterDays: 5, responseDays: 21, coachEmail: 'Coaches@bbh.com', portalUrl: 'https://oneview.bbh.com',
                       invitationText: INVITATION, delivery: [mode: 'RECORD_ONLY'],
                       version: current.json.version == null ? 0 : current.json.version + 1]
        api.get('/api/agile/settings').json == saved.json

        when:
        def stale = api.put('/api/agile/settings', current.json + [participationThreshold: 50])
        def invalid = api.put('/api/agile/settings', [participationThreshold: 0, validityMonths: 61, reminderAfterDays: null,
                responseDays: 181, coachEmail: 'coaches', portalUrl: 'oneview', invitationText: 'x' * 4001,
                version: saved.json.version])
        def written = api.put('/api/agile/settings', saved.json + [invitationText: 'Please take part.',
                portalUrl: null, coachEmail: null])

        then:
        stale.status == 409
        stale.json.detail == STALE
        invalid.status == 400
        invalid.json.errors*.field == ['participationThreshold', 'validityMonths', 'reminderAfterDays', 'responseDays',
                                       'coachEmail', 'portalUrl', 'invitationText']
        invalid.json.errors*.message.take(4) == ['must be between 1 and 100', 'must be between 1 and 60',
                                                 'must be between 1 and 90', 'must be between 1 and 180']
        written.status == 200
        written.json.subMap(['invitationText', 'portalUrl', 'coachEmail', 'participationThreshold', 'version']) ==
                [invitationText: 'Please take part.', portalUrl: null, coachEmail: null, participationThreshold: 85,
                 version: saved.json.version + 1]
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_SETTINGS', Integer) == 1

        when:
        def restored = api.put('/api/agile/settings', before + [version: written.json.version])

        then:
        restored.status == 200
        restored.json.subMap(SETTINGS_VALUES) == before

        and: 'the action history has every attempt'
        api.get('/api/action-history').json.findAll { it.actionType == 'UPDATE_AGILE_SETTINGS' }.take(5)
                .collect { [it.resourceType, it.resourceName, it.departmentId, it.status, it.details] } == [
                ['AGILE_SETTINGS', 'Agile COE settings', null, 'SUCCESS', 'Saved the settings of Agile COE: a report can ' +
                        'be requested from 70% participation, an assessment is valid for 6 months, a reminder is due ' +
                        'after 7 days, 14 days to respond'],
                ['AGILE_SETTINGS', 'Agile COE settings', null, 'SUCCESS', 'Saved the settings of Agile COE: a report can ' +
                        'be requested from 85% participation, an assessment is valid for 12 months, a reminder is due ' +
                        'after 5 days, 21 days to respond'],
                ['AGILE_SETTINGS', 'Agile COE settings', null, 'FAILURE', invalid.json.detail],
                ['AGILE_SETTINGS', 'Agile COE settings', null, 'FAILURE', STALE],
                ['AGILE_SETTINGS', 'Agile COE settings', null, 'SUCCESS', 'Saved the settings of Agile COE: a report can ' +
                        'be requested from 85% participation, an assessment is valid for 12 months, a reminder is due ' +
                        'after 5 days, 21 days to respond']]

        cleanup:
        def last = api.get('/api/agile/settings').json
        if (before && last.subMap(SETTINGS_VALUES) != before) {
            api.put('/api/agile/settings', before + [version: last.version])
        }
    }

    def "a department gets its pillar for Agile COE at the version it was read at, and its products show it"() {
        given:
        def pillar = "Pillar ${uniqueCode()}".toString()

        when:
        def listed = api.get('/api/agile/departments')
        def before = listed.json.find { it.departmentId == department.id }

        then:
        listed.status == 200
        before == [departmentId: department.id, name: department.name, pillar: null, productCount: 1, version: null]
        listed.json*.name == listed.json*.name.toSorted(String.CASE_INSENSITIVE_ORDER)

        when:
        def saved = api.put("/api/agile/departments/$department.id", [pillar: " $pillar ", version: null])

        then:
        saved.status == 200
        saved.json == [departmentId: department.id, name: department.name, pillar: pillar, productCount: 1, version: 0]
        api.get('/api/agile/departments').json.find { it.departmentId == department.id } == saved.json
        api.get("/api/agile/applications/$ledger.id").json.pillar == pillar
        api.get('/api/agile/applications').json.find { it.productId == ledger.id }.pillar == pillar

        when:
        def stale = api.put("/api/agile/departments/$department.id", [pillar: 'Other', version: null])
        def tooLong = api.put("/api/agile/departments/$department.id", [pillar: 'P' * 201, version: 0])
        def unknown = api.put('/api/agile/departments/999999', [pillar: 'Other', version: null])
        def cleared = api.put("/api/agile/departments/$department.id", [pillar: ' ', version: 0])

        then:
        stale.status == 409
        tooLong.status == 400
        tooLong.json.errors*.field == ['pillar']
        unknown.status == 404
        unknown.json.detail == 'Department 999999 does not exist'
        cleared.status == 200
        cleared.json.subMap(['pillar', 'version']) == [pillar: null, version: 1]
        api.get("/api/agile/applications/$ledger.id").json.pillar == null

        and: 'the action history has every attempt under the department'
        api.get('/api/action-history').json.findAll { it.actionType == 'UPDATE_AGILE_DEPARTMENT' && it.departmentId == department.id }
                .collect { [it.resourceType, it.resourceName, it.departmentName, it.status, it.details] } == [
                ['AGILE_DEPARTMENT', department.name, department.name, 'SUCCESS', 'Belongs to no pillar in Agile COE'],
                ['AGILE_DEPARTMENT', department.name, department.name, 'FAILURE', tooLong.json.detail],
                ['AGILE_DEPARTMENT', department.name, department.name, 'FAILURE', stale.json.detail],
                ['AGILE_DEPARTMENT', department.name, department.name, 'SUCCESS',
                 "Belongs to the pillar $pillar in Agile COE".toString()]]
    }

    def "a deleted department takes its pillar and the roles given for it with it"() {
        given:
        def anna = person('anna')
        def retired = api.post('/api/departments', [name: "Areas ${uniqueCode()}".toString()]).json as Map
        api.put("/api/agile/departments/$retired.id", [pillar: 'Other', version: null])
        def head = assign(email: anna, role: 'DEPARTMENT_HEAD', departmentId: retired.id)

        when:
        def deleted = api.delete("/api/departments/$retired.id")

        then:
        deleted.status == 204
        api.get('/api/agile/departments').json.every { it.departmentId != retired.id }
        api.get('/api/agile/roles').json.assignments.every { it.id != head.id }
        viewedAs(anna).get('/api/agile/access').json.roles == []
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_DEPARTMENT WHERE DEPARTMENT_ID = ?', Integer, retired.id) == 0
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_ROLE_ASSIGNMENT WHERE DEPARTMENT_ID = ?', Integer, retired.id) == 0
    }

    def "the team of a product is set up for Agile COE at the version it was read at, its assessment not started"() {
        when:
        def listed = api.get('/api/agile/applications').json.find { it.productId == ledger.id }

        then:
        listed == [productId : ledger.id, code: ledger.code, name: ledger.name, apolloId: null,
                   departmentId: department.id, departmentName: department.name, pillar: null, enabled: false,
                   setUp     : false, teamName: null, framework: null, coach: null, coachEmail: null,
                   status    : 'NOT_STARTED', version: null, updatedAt: null]
        api.get("/api/agile/applications/$ledger.id").json == listed

        when:
        def saved = api.put("/api/agile/applications/$ledger.id", [enabled: true, teamName: ' Ledger Squad ',
                framework: 'SCRUM', coach: ' Ewa Coach ', coachEmail: ' Ewa.Coach@bbh.com ', version: null])
        def read = api.get("/api/agile/applications/$ledger.id").json

        then:
        saved.status == 200
        withoutTime(saved.json) == withoutTime(listed) + [enabled: true, setUp: true, teamName: 'Ledger Squad',
                                                          framework: 'SCRUM', coach: 'Ewa Coach',
                                                          coachEmail: 'Ewa.Coach@bbh.com', version: 0]
        saved.json.updatedAt ==~ /\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z/
        withoutTime(read) == withoutTime(saved.json)
        read.updatedAt != null

        when:
        def stale = api.put("/api/agile/applications/$ledger.id", [enabled: false, version: null])
        def invalid = api.put("/api/agile/applications/$ledger.id", [enabled: true, teamName: 'T' * 201,
                coachEmail: 'ewa.coach', version: 0])
        def noFramework = api.put("/api/agile/applications/$ledger.id", [enabled: true, framework: 'WATERFALL', version: 0])
        def unknown = api.put('/api/agile/applications/999999', [enabled: true, version: null])
        def takenOut = api.put("/api/agile/applications/$ledger.id", [enabled: false, teamName: 'Ledger Squad', version: 0])

        then:
        stale.status == 409
        stale.json.detail == STALE
        invalid.status == 400
        invalid.json.errors == [[field: 'teamName', message: 'is too long: it may take at most 200 bytes'],
                                [field: 'coachEmail', message: 'must be an e-mail address such as name@bbh.com']]
        noFramework.status == 400
        unknown.status == 404
        unknown.json.detail == 'Product 999999 does not exist'
        api.get('/api/agile/applications/999999').status == 404
        takenOut.status == 200
        takenOut.json.subMap(['enabled', 'setUp', 'teamName', 'framework', 'coach', 'coachEmail', 'status', 'version']) ==
                [enabled: false, setUp: true, teamName: 'Ledger Squad', framework: null, coach: null, coachEmail: null,
                 status : 'NOT_STARTED', version: 1]

        and: 'the action history has every attempt under the department and the product'
        api.get('/api/action-history').json.findAll { it.productId == ledger.id && it.resourceType == 'AGILE_APPLICATION' }
                .collect { [it.actionType, it.resourceName, it.departmentId, it.departmentName, it.status, it.details] } == [
                ['UPDATE_AGILE_APPLICATION', ledger.name, department.id, department.name, 'SUCCESS',
                 'Does not take part in Agile COE'],
                ['UPDATE_AGILE_APPLICATION', ledger.name, department.id, department.name, 'FAILURE', invalid.json.detail],
                ['UPDATE_AGILE_APPLICATION', ledger.name, department.id, department.name, 'FAILURE', STALE],
                ['UPDATE_AGILE_APPLICATION', ledger.name, department.id, department.name, 'SUCCESS',
                 'Takes part in Agile COE with the team Ledger Squad']]
    }

    def "the levels a coach recorded per dimension are no longer served"() {
        expect:
        api.get("/api/agile/applications/$ledger.id/assessments").status == 404
        !api.get("/api/agile/applications/$ledger.id").json.containsKey('assessments')
    }

    def "a deleted application takes its QM Metrics and Agile COE data with it"() {
        given:
        def anna = person('anna')
        api.put("/api/qa/applications/$ledger.id", [enabled: true, version: null])
        api.put("/api/agile/applications/$ledger.id", [enabled: true, version: null])
        def owner = assign(email: anna, role: 'SYSTEM_OWNER', productId: ledger.id)

        when:
        def deleted = api.delete("/api/products/$ledger.id")

        then:
        deleted.status == 204
        api.get("/api/qa/applications/$ledger.id").status == 404
        api.get("/api/agile/applications/$ledger.id").status == 404
        api.get('/api/agile/applications').json.every { it.productId != ledger.id }
        api.get('/api/agile/roles').json.assignments.every { it.id != owner.id }
        viewedAs(anna).get('/api/agile/access').json.roles == []
        jdbc.queryForObject('SELECT COUNT(*) FROM QA_APPLICATION WHERE PRODUCT_ID = ?', Integer, ledger.id) == 0
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_APPLICATION WHERE PRODUCT_ID = ?', Integer, ledger.id) == 0
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_ROLE_ASSIGNMENT WHERE PRODUCT_ID = ?', Integer, ledger.id) == 0
    }

    def "every change of an application, its pipelines and their keys is in the action history under its business service"() {
        given:
        def sast = createPipeline(ledger.services[0].id as long, pipeline(type: 'SAST'))

        when:
        def updated = api.put("/api/pipelines/$sast.id", pipeline(type: 'SAST', agentLabels: ['docker'], version: sast.version))
        def rotated = api.post("/api/pipelines/$sast.id/keys")
        def revoked = api.post("/api/pipelines/$sast.id/keys/revoke", [reason: 'Retired with the ledger'])
        def removed = api.delete("/api/pipelines/$sast.id")
        def current = api.get("/api/products/$ledger.id").json
        def renamed = api.put("/api/products/$ledger.id", product(code: ledger.code, name: "$ledger.name Two".toString(),
                departmentId: department.id, version: current.version, services: current.services))
        def deleted = api.delete("/api/products/$ledger.id")

        then:
        [updated, rotated, revoked, renamed]*.status == [200, 200, 200, 200]
        [removed, deleted]*.status == [204, 204]
        api.get('/api/action-history').json.findAll { it.productId == ledger.id }
                .collect { [it.actionType, it.departmentId, it.departmentName, it.status] } == [
                ['DELETE_PRODUCT', department.id, department.name, 'SUCCESS'],
                ['UPDATE_PRODUCT', department.id, department.name, 'SUCCESS'],
                ['DELETE_PIPELINE', department.id, department.name, 'SUCCESS'],
                ['REVOKE_KEY', department.id, department.name, 'SUCCESS'],
                ['ROTATE_KEY', department.id, department.name, 'SUCCESS'],
                ['UPDATE_PIPELINE', department.id, department.name, 'SUCCESS'],
                ['CREATE_PIPELINE', department.id, department.name, 'SUCCESS'],
                ['CREATE_PRODUCT', department.id, department.name, 'SUCCESS']]
    }

    def "the DevSecOps pages show the whole of BBH, one business service or one application"() {
        given:
        def other = createProduct(product(code: uniqueCode('AREA'), name: "Other ${uniqueCode()}",
                departmentId: department.id, services: [service(name: 'gui')]))

        when:
        def everything = api.get('/api/pipelines').json
        def ofDepartment = api.get("/api/pipelines?departmentId=$department.id").json
        def samm = api.get("/api/samm/overview?departmentId=$department.id").json
        def sammOfLedger = api.get("/api/samm/overview?departmentId=$department.id&productId=$ledger.id").json
        def activity = api.get("/api/monitoring/activity?range=7d&departmentId=$department.id").json
        def activityOfLedger = api.get("/api/monitoring/activity?range=7d&productId=$ledger.id").json

        then:
        everything.pipelines*.pipeline*.productId.containsAll([ledger.id, other.id])
        ofDepartment.pipelines*.pipeline*.productId as Set == [ledger.id, other.id] as Set
        samm.applications*.productId as Set == [ledger.id, other.id] as Set
        samm.departments*.departmentId == [department.id]
        sammOfLedger.applications*.productId == [ledger.id]
        sammOfLedger.departments == []
        activity.pipelines == 2
        activityOfLedger.pipelines == 1
        api.get('/api/monitoring/activity?productId=999999').status == 404
        api.get('/api/samm/overview?departmentId=999999').status == 404
        api.get('/api/samm/overview?productId=999999').status == 404
        api.get('/api/samm/overview').json.applications*.productId.containsAll([ledger.id, other.id])
    }

    private Map areaProduct(String name) {
        def code = uniqueCode('AREA')
        createProduct(product(code: code, name: "$name $code".toString(), departmentId: department.id,
                services: [service(name: 'api')]))
    }

    private Map takePart(Map application, Map changes = [:]) {
        def response = api.put("/api/qa/applications/$application.id", [enabled: true, version: null] + changes)
        assert response.status == 200: response
        response.json as Map
    }

    private Map belongsTo(Map businessService, String lineOfBusiness) {
        def response = api.put("/api/qa/business-services/$businessService.id",
                [lineOfBusiness: lineOfBusiness, version: null])
        assert response.status == 200: response
        response.json as Map
    }

    private Map<String, Map> panelsOf(Map application, String range) {
        def response = api.get("/api/qa/dashboard/applications/$application.id?range=$range")
        assert response.status == 200: response
        response.json.panels.collectEntries { [(it.chart): it] }
    }

    private static String encoded(String value) {
        URLEncoder.encode(value, 'UTF-8').replace('+', '%20')
    }

    private static boolean consistent(Map totals) {
        totals.passed + totals.failed == totals.testExecutions &&
                totals.automatedExecutions + totals.manualExecutions == totals.testExecutions &&
                SUMMED.every { totals[it] >= 0 }
    }

    private static boolean addsUp(List<Map> trend, Map totals) {
        ['automatedExecutions', 'manualExecutions', 'passed', 'failed'].every { trend*.getAt(it).sum() == totals[it] } &&
                trend.last().openDefects == totals.openDefects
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

    private static Map withoutTime(Map application) {
        application.findAll { it.key != 'updatedAt' }
    }
}
