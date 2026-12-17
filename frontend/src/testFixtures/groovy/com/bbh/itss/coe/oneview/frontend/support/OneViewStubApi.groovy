package com.bbh.itss.coe.oneview.frontend.support

import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList

import static com.bbh.itss.coe.oneview.frontend.support.StubResponse.html
import static com.bbh.itss.coe.oneview.frontend.support.StubResponse.json
import static com.bbh.itss.coe.oneview.frontend.support.StubResponse.problem
import static com.bbh.itss.coe.oneview.frontend.support.StubResponse.yaml

class OneViewStubApi extends StubApi {

    AgileStub agile

    static final String REPORT_HTML = '<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><title>Pipeline report</title></head><body><p>No report has been uploaded for this pipeline yet.</p></body></html>'

    @Override
    void install() {
        installDepartments(serviceCount: 0, pipelineCount: 0, activePipelineCount: 0)
        get('/api/products') { RecordedRequest request ->
            def search = request.params().search?.toLowerCase()
            def products = fixture('products.json') as List<Map>
            json(search ? products.findAll {
                [it.code, it.name, it.ownerTeam, it.departmentName].any { value -> value?.toString()?.toLowerCase()?.contains(search) }
            } : products)
        }
        get('/api/products/code-suggestion') { RecordedRequest request ->
            json([code: request.params().name.toUpperCase().replaceAll(/[^A-Z0-9]/, '')])
        }
        get('/api/products/(\\d+)') { RecordedRequest request, List<String> ids -> fixtureOr404("product-${ids[0]}.json", "Product ${ids[0]} does not exist") }
        get('/api/products/(\\d+)/pipelines') { RecordedRequest request, List<String> ids -> fixtureOr404("product-${ids[0]}-pipelines.json", "Product ${ids[0]} does not exist") }
        get('/api/products/(\\d+)/config') { RecordedRequest request, List<String> ids -> fixtureOr404("product-${ids[0]}-config.yaml", "Product ${ids[0]} does not exist") }
        get('/api/pipelines/(\\d+)') { RecordedRequest request, List<String> ids -> fixtureOr404("pipeline-${ids[0]}.json", "Pipeline ${ids[0]} does not exist") }
        get('/api/pipelines/(\\d+)/config') { RecordedRequest request, List<String> ids -> fixtureOr404("pipeline-${ids[0]}-config.yaml", "Pipeline ${ids[0]} does not exist") }
        get('/api/pipelines/(\\d+)/pull-request-decorations') { RecordedRequest request, List<String> ids -> pullRequestDecorations(ids[0], request.params()) }
        get('/api/pipelines/(\\d+)/report/html') { html(REPORT_HTML) }
        get('/api/pipelines/(\\d+)/runs/(\\d+)/report/html') { html(REPORT_HTML) }
        get('/api/pipelines') { RecordedRequest request ->
            def departmentId = request.params().departmentId as Integer
            if (departmentId != null && !departments.any { it.id == departmentId }) {
                return problem(404, 'Not found', "Business service $departmentId does not exist")
            }
            def products = (fixture('products.json') as List<Map>).findAll { departmentId == null || it.departmentId == departmentId }
            def pipelines = products.collectMany { product ->
                hasFixture("monitoring-product-${product.id}.json") ? fixture("monitoring-product-${product.id}.json").pipelines as List : []
            }
            json([pipelines: pipelines, metricsError: null])
        }
        def template = fixture('service-template.json') as Map
        get('/api/service-template') { json(template) }
        on('PUT', '/api/service-template') { RecordedRequest request ->
            def sent = request.json() as Map
            if (sent.version != template.version) {
                return problem(409, 'Conflict', 'The service template was changed by someone else')
            }
            template.putAll(sent)
            template.putAll(version: (template.version as int) + 1, updatedAt: '2026-10-08T13:00:00Z')
            json(template)
        }
        get('/api/settings') { json(fixture('settings.json')) }
        get('/api/settings/config') { yaml(fixtureText('settings-config.yaml')) }
        get('/api/monitoring/status') { json(fixture('monitoring-status.json')) }
        get('/api/monitoring/products') { json(fixture('monitoring-products.json')) }
        get('/api/monitoring/activity') { json(fixture('monitoring-activity.json')) }
        get('/api/monitoring/products/(\\d+)') { RecordedRequest request, List<String> ids -> fixtureOr404("monitoring-product-${ids[0]}.json", "Product ${ids[0]} does not exist") }
        get('/api/monitoring/pipelines/(\\d+)') { RecordedRequest request, List<String> ids -> fixtureOr404("monitoring-pipeline-${ids[0]}.json", "Pipeline ${ids[0]} does not exist") }
        get('/api/action-history') { json(fixture('action-history.json')) }
        get('/api/user/me') {
            json([username: 'mateusz.matan', displayName: 'Mateusz Matan', email: 'mateusz.matan@bbh.com', admin: true])
        }
        get('/api/samm/overview') { RecordedRequest request -> sammOverview(request.params()) }
        get('/api/samm/pipelines/(\\d+)') { RecordedRequest request, List<String> ids ->
            def scorecard = (fixture('samm-overview.json').applications as List<Map>).find { it.pipelineId == ids[0] as int }
            scorecard ? json(scorecard) : problem(404, 'Not found', "Pipeline ${ids[0]} does not exist")
        }
        installQuality()
        installAgile()
        installAutomations()
    }

    void installAutomations() {
        def bitbucket = fixture('bitbucket-automation.json') as Map
        def jenkins = fixture('jenkins-automation.json') as Map
        installAutomation('/api/bitbucket-automation', 'The Bitbucket automation', bitbucket, [])
        installAutomation('/api/jenkins-automation', 'The Jenkins automation', jenkins,
                ['pollSchedule', 'libraryRepositoryUrl', 'libraryVersion', 'libraryCredentialsId'])
        on('POST', '/api/bitbucket-automation/check') { RecordedRequest request ->
            json([ok: true, message: "Bitbucket let ${bitbucket.genericUser} read ${request.json().repositoryUrl}".toString()])
        }
        on('POST', '/api/jenkins-automation/check') { RecordedRequest request ->
            json([ok: true, message: "Jenkins at ${request.json().jenkinsUrl} accepted ${jenkins.genericUser}".toString()])
        }
        on('POST', '/api/pipeline-setup/sources') { json(fixture('pipeline-setup-sources.json')) }
        on('POST', '/api/pipelines/(\\d+)/jenkins-job') { RecordedRequest request, List<String> ids ->
            def sent = request.json() as Map
            def path = [sent.folder, sent.name].findAll().join('/')
            json([pipelineIds    : [ids[0] as int], jobPath: path, kind: sent.kind,
                  jobUrl         : "${sent.jenkinsUrl}/job/${path.split('/').join('/job/')}/".toString(),
                  trigger        : "Jenkins looks for changes of the sources on the schedule ${jenkins.pollSchedule} and builds when there are any.".toString(),
                  jenkinsfilePath: sent.scriptPath ?: 'Jenkinsfile',
                  libraryAttached: false], 201)
        }
    }

    private void installAutomation(String path, String name, Map automation, List<String> ownFields) {
        get(path) { json(automation) }
        on('PUT', path) { RecordedRequest request ->
            def sent = request.json() as Map
            if (sent.version != automation.version) {
                return problem(409, 'Conflict', "$name was changed by someone else")
            }
            automation.putAll(sent.subMap(['genericUser', 'oisHost'] + ownFields))
            automation.putAll(oisApiKeySet: automation.oisApiKeySet || sent.oisApiKey as boolean,
                    version: nextVersion(automation.version), updatedAt: now())
            json(automation)
        }
    }

    void installQuality() {
        def defaults = fixture('qa-defaults.json') as Map
        def applications = new CopyOnWriteArrayList<Map>(fixture('qa-applications.json') as List<Map>)
        get('/api/qa/defaults') { json(defaults) }
        on('PUT', '/api/qa/defaults') { RecordedRequest request ->
            def sent = request.json() as Map
            if (sent.version != defaults.version) {
                return problem(409, 'Conflict', 'The BBH quality targets were changed by someone else')
            }
            defaults.putAll(targets: sent.targets, version: nextVersion(defaults.version), updatedAt: now())
            applications.each { it.effectiveTargets = effectiveTargets(it.targets as Map, defaults.targets as Map) }
            json(defaults)
        }
        get('/api/qa/applications') { json(applications) }
        get('/api/qa/applications/(\\d+)') { RecordedRequest request, List<String> ids ->
            def application = applications.find { it.productId == ids[0] as int }
            application ? json(application) : problem(404, 'Not found', "Product ${ids[0]} does not exist")
        }
        on('PUT', '/api/qa/applications/(\\d+)') { RecordedRequest request, List<String> ids ->
            def application = applications.find { it.productId == ids[0] as int }
            if (!application) {
                return problem(404, 'Not found', "Product ${ids[0]} does not exist")
            }
            def sent = request.json() as Map
            if (sent.version != application.version) {
                return problem(409, 'Conflict', "${application.name} was changed by someone else")
            }
            application.putAll(sent.subMap(['enabled', 'visible', 'qaLead', 'sonarProjectKey', 'defectProjectKey', 'dashboardUrl', 'targets']))
            application.putAll(effectiveTargets: effectiveTargets(application.targets as Map, defaults.targets as Map),
                    setUp: true, version: nextVersion(application.version), updatedAt: now())
            json(application)
        }
        def assigned = [:] as Map<Object, Map>
        applications.findAll { it.lineOfBusiness }.each { assigned[it.departmentId] = [lineOfBusiness: it.lineOfBusiness, version: 0] }
        installQualityDashboards(applications, assigned)
        installQualityAdministration(applications, defaults, assigned)
    }

    void installQualityDashboards(List<Map> applications, Map<Object, Map> assigned) {
        def metrics = fixture('qa-metrics.json') as Map
        def counted = { Map application -> application.enabled && application.visible != false }
        def totalsOf = { int count -> qualityTotals(metrics.totals as Map, count) }
        def rangeOf = { RecordedRequest request -> request.params().range ?: '30d' }
        get('/api/qa/summary') { RecordedRequest request ->
            def departmentId = request.params().departmentId as Integer
            def productId = request.params().productId as Integer
            if (productId == null && departmentId != null && !departments.any { it.id == departmentId }) {
                return problem(404, 'Not found', "Business service $departmentId does not exist")
            }
            def scoped = applications.findAll {
                productId != null ? it.productId == productId : (departmentId == null || it.departmentId == departmentId)
            }
            def shown = scoped.findAll { it.visible != false }
            def taking = shown.findAll(counted)
            def totals = totalsOf(taking.size())
            json([source            : 'SAMPLE', applications: taking.size(), notSetUp: shown.size() - taking.size(),
                  automationCoverage: totals.automationCoverage, openDefects: totals.openDefects, status: totals.status])
        }
        get('/api/qa/dashboard') { RecordedRequest request ->
            def lineOfBusiness = request.params().lineOfBusiness
            def taking = applications.findAll(counted).findAll { !lineOfBusiness || it.lineOfBusiness == lineOfBusiness }
            def services = departments.sort(false) { (it.name as String).toLowerCase() }.collect { Map department ->
                [departmentId: department.id, name: department.name, lineOfBusiness: assigned[department.id]?.lineOfBusiness]
            }
            def rows = services.findAll { !lineOfBusiness || it.lineOfBusiness == lineOfBusiness }.collect { Map service ->
                service + [totals: totalsOf(taking.count { it.departmentId == service.departmentId } as int)]
            }
            def unassigned = taking.count { it.departmentId == null } as int
            if (unassigned) {
                rows << [departmentId: null, name: 'No business service', lineOfBusiness: null, totals: totalsOf(unassigned)]
            }
            json([range          : rangeOf(request), source: 'SAMPLE',
                  linesOfBusiness: services.collect { it.lineOfBusiness }.findAll().unique().sort(),
                  totals         : totalsOf(taking.size()), trend: taking ? metrics.trend : [], businessServices: rows])
        }
        get('/api/qa/dashboard/business-services/(\\d+)') { RecordedRequest request, List<String> ids ->
            def department = departments.find { it.id == ids[0] as int }
            if (!department) {
                return problem(404, 'Not found', "Business service ${ids[0]} does not exist")
            }
            def members = applications.findAll { it.departmentId == department.id }
            def taking = members.findAll(counted)
            json([range          : rangeOf(request), source: 'SAMPLE',
                  businessService: [departmentId: department.id, name: department.name, lineOfBusiness: members ? members[0].lineOfBusiness : null],
                  totals         : totalsOf(taking.size()), trend: taking ? metrics.trend : [],
                  applications   : taking.collect { it.subMap(['productId', 'name', 'code', 'apolloId']) + [totals: totalsOf(1)] }])
        }
        get('/api/qa/dashboard/applications/(\\d+)') { RecordedRequest request, List<String> ids ->
            def application = applications.find { it.productId == ids[0] as int }
            if (!application) {
                return problem(404, 'Not found', "Product ${ids[0]} does not exist")
            }
            if (application.visible == false) {
                return problem(404, 'Not found', "${application.name} is not shown in QM Metrics")
            }
            def taking = application.enabled as boolean
            def targets = application.effectiveTargets as Map
            json([range            : rangeOf(request), source: 'SAMPLE',
                  application      : application.subMap(['productId', 'name', 'code', 'apolloId', 'departmentId', 'departmentName',
                                                         'lineOfBusiness', 'qaLead', 'enabled']),
                  totals           : totalsOf(taking ? 1 : 0), trend: taking ? metrics.trend : [],
                  defectsBySeverity: (metrics.defectsBySeverity as List<Map>).collect { taking ? it : it + [count: 0] },
                  targets          : [coverageTarget    : targets.coveragePercent, passRateTarget: targets.passRatePercent,
                                      maxCriticalDefects: targets.maxCriticalDefects],
                  panels           : metrics.panels])
        }
    }

    void installQualityAdministration(List<Map> applications, Map defaults, Map<Object, Map> assigned) {
        def businessService = { Map department ->
            def own = assigned[department.id] ?: [lineOfBusiness: null, version: null]
            [departmentId    : department.id, name: department.name, lineOfBusiness: own.lineOfBusiness,
             applicationCount: applications.count { it.departmentId == department.id }, version: own.version]
        }
        get('/api/qa/business-services') {
            json(departments.sort(false) { (it.name as String).toLowerCase() }.collect(businessService))
        }
        on('PUT', '/api/qa/business-services/(\\d+)') { RecordedRequest request, List<String> ids ->
            def department = departments.find { it.id == ids[0] as int }
            if (!department) {
                return problem(404, 'Not found', "Business service ${ids[0]} does not exist")
            }
            def sent = request.json() as Map
            def current = businessService(department)
            if (sent.version != current.version) {
                return problem(409, 'Conflict', "The line of business of ${department.name} was changed by someone else")
            }
            assigned[department.id] = [lineOfBusiness: sent.lineOfBusiness, version: nextVersion(current.version)]
            applications.findAll { it.departmentId == department.id }.each { it.lineOfBusiness = sent.lineOfBusiness }
            json(businessService(department))
        }
        def grafana = [dashboardUrl: null, variable: null,
                       panels      : (fixture('qa-metrics.json').panels as List<Map>).collect {
                           it.subMap(['chart', 'category', 'title']) + [panelId: null, dashboardUrl: null]
                       }]
        get('/api/qa/grafana') { json(grafana + [version: defaults.version]) }
        on('PUT', '/api/qa/grafana') { RecordedRequest request ->
            def sent = request.json() as Map
            if (sent.version != defaults.version) {
                return problem(409, 'Conflict', 'The Grafana panels were changed by someone else')
            }
            grafana.putAll(dashboardUrl: sent.dashboardUrl, variable: sent.variable)
            (sent.panels as List<Map>).each { Map panel ->
                def mapping = (grafana.panels as List<Map>).find { it.chart == panel.chart }
                mapping?.putAll(panelId: panel.panelId, dashboardUrl: panel.panelId == null ? null : panel.dashboardUrl)
            }
            defaults.putAll(version: nextVersion(defaults.version), updatedAt: now())
            json(grafana + [version: defaults.version])
        }
        on('PUT', '/api/products/(\\d+)/apollo-id') { RecordedRequest request, List<String> ids ->
            def application = applications.find { it.productId == ids[0] as int }
            if (!application) {
                return problem(404, 'Not found', "Product ${ids[0]} does not exist")
            }
            def apolloId = (request.json().apolloId as String)?.trim() ?: null
            def other = apolloId ? applications.find { it.productId != application.productId && it.apolloId == apolloId } : null
            if (other) {
                return problem(409, 'Conflict', "Apollo ID $apolloId is already used by ${other.name}")
            }
            application.apolloId = apolloId
            json([productId: application.productId, apolloId: apolloId])
        }
    }

    void installAgile() {
        agile = new AgileStub(this)
        agile.install()
    }

    static StubResponse pullRequestDecorations(String id, Map<String, String> params) {
        if (!hasFixture("pipeline-${id}.json")) {
            return problem(404, 'Not found', "Pipeline $id does not exist")
        }
        def name = "pipeline-${id}-pull-request-decorations.json"
        def decorations = hasFixture(name) ? fixture(name) as List<Map> : []
        def limit = params.limit?.isInteger() ? Math.min(Math.max(params.limit as int, 1), 100) : 20
        json(decorations.take(limit))
    }

    static Map sammOverview(Map<String, String> params) {
        def overview = fixture('samm-overview.json') as Map
        def departmentId = params.departmentId as Integer
        def productId = params.productId as Integer
        def applications = (overview.applications as List<Map>).findAll {
            productId != null ? it.productId == productId : (departmentId == null || it.departmentId == departmentId)
        }
        def departments = productId != null ? [] : (overview.departments as List<Map>).findAll { department ->
            departmentId == null ? applications.any { it.departmentId == department.departmentId }
                    : department.departmentId == departmentId
        }
        overview + [applications: applications, departments: departments, totalApplications: applications.size(),
                    totalDepartments: departments.size()]
    }

    static Map qualityTotals(Map sample, int count) {
        if (count == 0) {
            return sample.collectEntries { key, value -> [(key): value instanceof Number ? 0 : null] } +
                    [passRate: null, automationCoverage: null, status: 'NO_DATA']
        }
        sample.collectEntries { key, value ->
            [(key): value instanceof Number && !(key in ['passRate', 'automationCoverage']) ? value * count : value]
        }
    }

    static Map effectiveTargets(Map own, Map bbh) {
        bbh.collectEntries { key, value -> [(key): own?.get(key) != null ? own.get(key) : value] }
    }

    static long nextVersion(Object version) {
        version == null ? 0 : (version as long) + 1
    }

    static String now() {
        Instant.now().toString()
    }
}
