package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.in.web.QualityController.ApplicationRequest
import com.bbh.itss.coe.oneview.adapter.in.web.QualityController.BusinessServiceRequest
import com.bbh.itss.coe.oneview.adapter.in.web.QualityController.DefaultsRequest
import com.bbh.itss.coe.oneview.adapter.in.web.QualityController.GrafanaRequest
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionLogUseCase
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationView
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceView
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityManagementUseCase
import com.bbh.itss.coe.oneview.domain.qa.QualityChart
import com.bbh.itss.coe.oneview.domain.qa.QualityDefaults
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import groovy.json.JsonSlurper
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.Instant

import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.AUTOMATION_COVERAGE
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.OPEN_DEFECTS
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.TEST_EXECUTION_TRENDS

class QualityControllerSpec extends Specification {

    static final Instant SAVED = Instant.parse('2026-12-15T10:00:00Z')
    static final QualityTargets OWN = new QualityTargets(70, null, 2)
    static final QualityTargets EFFECTIVE = new QualityTargets(70, 95, 2)
    static final ActionRecord APPLICATION = ActionRecord.of('UPDATE_QA_APPLICATION', 'QA_APPLICATION', 'CertScanner', 3L)
            .withProductId(5L)
    static final ActionRecord BUSINESS_SERVICE = ActionRecord.of('UPDATE_QA_BUSINESS_SERVICE', 'QA_BUSINESS_SERVICE',
            'Payments', 3L)
    static final ActionRecord GRAFANA = ActionRecord.of('UPDATE_QA_GRAFANA', 'QA_SETTINGS', 'QM Metrics Grafana panels',
            null)

    QualityManagementUseCase quality = Mock()
    ActionLogUseCase actionLog = Mock()
    UserProfile user = UserProfile.defaultAdmin()
    def controller = new QualityController(quality,
            new ActionRecorder(actionLog, Stub(CurrentUserProvider) { getCurrentUser() >> user }))

    def "an application answers with the fields it always had plus Apollo ID, line of business, visible and set up"() {
        given:
        quality.application(5L) >> view(profile(enabled: true, version: 4L, updatedAt: SAVED))

        expect:
        json(controller.application(5L)) == [
                productId       : 5, code: 'CERT', name: 'CertScanner', apolloId: 'APM-0042', departmentId: 3,
                departmentName  : 'Payments', lineOfBusiness: 'Investor Services', enabled: true, visible: true,
                setUp           : true, qaLead: 'Ada Lovelace', sonarProjectKey: 'cert-scanner',
                defectProjectKey: 'CERT', dashboardUrl: 'https://grafana.bbh.com/d/qa/cert',
                targets         : [coveragePercent: 70, passRatePercent: null, maxCriticalDefects: 2],
                effectiveTargets: [coveragePercent: 70, passRatePercent: 95, maxCriticalDefects: 2],
                version         : 4, updatedAt: '2026-12-15T10:00:00Z']
    }

    def "an application that was never saved is neither set up nor enabled, and visible"() {
        given:
        quality.applications() >> [new QualityApplicationView(6L, 'PAY', 'Payments Hub', null, null, null, null,
                QualityProfile.none(6L), QualityTargets.BBH)]

        when:
        def answer = json(controller.applications())

        then:
        answer.size() == 1
        answer[0].subMap('productId', 'apolloId', 'departmentId', 'lineOfBusiness', 'enabled', 'visible', 'setUp',
                'version', 'updatedAt') ==
                [productId: 6, apolloId: null, departmentId: null, lineOfBusiness: null, enabled: false, visible: true,
                 setUp    : false, version: null, updatedAt: null]
        answer[0].effectiveTargets == [coveragePercent: 80, passRatePercent: 95, maxCriticalDefects: 0]
    }

    def "a change is passed on with visible #visible when the request says #given, and recorded as: #details"() {
        given:
        def request = new ApplicationRequest(enabled, given, ' Ada Lovelace ', 'cert-scanner', 'CERT',
                'https://grafana.bbh.com/d/qa/cert', OWN, 4L)
        def expected = profile(enabled: enabled, visible: visible, version: 4L)

        when:
        def response = controller.change(5L, request)

        then:
        1 * quality.application(5L) >> view(profile(version: 4L))
        1 * quality.change(5L, 4L, expected) >> view(profile(enabled: enabled, visible: visible, version: 5L))
        1 * actionLog.record(APPLICATION.withUser(user).done(details))
        response.visible() == visible
        response.enabled() == enabled
        response.version() == 5L

        where:
        enabled | given || visible | details
        true    | null  || true    | 'Takes part in QM Metrics with the targets code coverage at least 70%, test pass rate at least 95%, at most 2 open critical defects'
        true    | true  || true    | 'Takes part in QM Metrics with the targets code coverage at least 70%, test pass rate at least 95%, at most 2 open critical defects'
        true    | false || false   | 'Takes part in QM Metrics with the targets code coverage at least 70%, test pass rate at least 95%, at most 2 open critical defects; hidden in QM Metrics'
        false   | null  || true    | 'Does not take part in QM Metrics'
        false   | false || false   | 'Does not take part in QM Metrics; hidden in QM Metrics'
    }

    def "a refused change of an application is recorded as failed"() {
        when:
        controller.change(5L, new ApplicationRequest(true, true, null, null, null, 'grafana', null, 4L))

        then:
        1 * quality.application(5L) >> view(profile(version: 4L))
        1 * quality.change(5L, 4L, _) >> {
            throw InvalidRequestException.of('dashboardUrl', QualityProfile.DASHBOARD_URL_MESSAGE)
        }
        1 * actionLog.record({ ActionRecord action ->
            !action.success() && action.actionType() == 'UPDATE_QA_APPLICATION' && action.productId() == 5L
        })
        thrown(InvalidRequestException)
    }

    def "the BBH targets are saved under the name QM Metrics targets"() {
        when:
        def response = controller.changeDefaults(new DefaultsRequest(new QualityTargets(75, 90, 1), 2L))

        then:
        1 * quality.changeDefaults(2L, new QualityTargets(75, 90, 1)) >>
                new QualityDefaults(new QualityTargets(75, 90, 1), 3L, SAVED)
        1 * actionLog.record(ActionRecord.of('UPDATE_QA_DEFAULTS', 'QA_SETTINGS', 'QM Metrics targets', null)
                .withUser(user).done('Saved the BBH quality targets: code coverage at least 75%, ' +
                'test pass rate at least 90%, at most 1 open critical defects'))
        json(response) == [targets  : [coveragePercent: 75, passRatePercent: 90, maxCriticalDefects: 1], version: 3,
                           updatedAt: '2026-12-15T10:00:00Z']
    }

    def "the BBH targets that were never saved answer without version"() {
        given:
        quality.defaults() >> QualityDefaults.INITIAL

        expect:
        json(controller.defaults()) == [targets: [coveragePercent: 80, passRatePercent: 95, maxCriticalDefects: 0],
                                        version: null, updatedAt: null]
    }

    def "the business services answer with their line of business and the number of applications"() {
        given:
        quality.businessServices() >> [new QualityBusinessServiceView(3L, 'Payments', 'Investor Services', 4, 2L),
                                       new QualityBusinessServiceView(8L, 'Treasury', null, 0, null)]

        expect:
        json(controller.businessServices()) == [
                [departmentId: 3, name: 'Payments', lineOfBusiness: 'Investor Services', applicationCount: 4,
                 version     : 2],
                [departmentId: 8, name: 'Treasury', lineOfBusiness: null, applicationCount: 0, version: null]]
    }

    def "the line of business #given of a business service is saved and recorded as: #details"() {
        when:
        def response = controller.changeBusinessService(3L, new BusinessServiceRequest(given, 2L))

        then:
        1 * quality.businessService(3L) >> new QualityBusinessServiceView(3L, 'Payments', 'Markets', 4, 2L)
        1 * quality.changeBusinessService(3L, 2L, given) >> new QualityBusinessServiceView(3L, 'Payments', saved, 4, 3L)
        1 * actionLog.record(BUSINESS_SERVICE.withUser(user).done(details))
        json(response) == [departmentId: 3, name: 'Payments', lineOfBusiness: saved, applicationCount: 4, version: 3]

        where:
        given                 || saved               | details
        ' Investor Services ' || 'Investor Services' | 'Belongs to the line of business Investor Services in QM Metrics'
        null                  || null                | 'Belongs to no line of business in QM Metrics'
    }

    def "an unknown business service is not found and nothing is recorded"() {
        when:
        controller.changeBusinessService(99L, new BusinessServiceRequest('Markets', null))

        then:
        1 * quality.businessService(99L) >> { throw new NoSuchElementException('Business service 99 does not exist') }
        0 * quality.changeBusinessService(*_)
        0 * actionLog._
        thrown(NoSuchElementException)
    }

    def "the Grafana settings answer with all 14 charts, their category and title"() {
        given:
        quality.grafana() >> grafana([new QualityPanelMapping(OPEN_DEFECTS, 12, 'https://grafana.bbh.com/d/defects/all')])

        when:
        def answer = json(controller.grafana())

        then:
        answer.keySet().toList() == ['dashboardUrl', 'variable', 'panels', 'version']
        answer.dashboardUrl == 'https://grafana.bbh.com/d/qm/quality'
        answer.variable == 'apollo'
        answer.version == 6
        answer.panels*.chart == QualityChart.values()*.name()
        answer.panels[0] == [chart   : 'TEST_EXECUTION_TRENDS', category: 'TEST_EXECUTION',
                             title   : 'Test execution trends', panelId: null, dashboardUrl: null]
        answer.panels.find { it.chart == 'OPEN_DEFECTS' } ==
                [chart       : 'OPEN_DEFECTS', category: 'QUALITY_ISSUES', title: 'Open defects', panelId: 12,
                 dashboardUrl: 'https://grafana.bbh.com/d/defects/all']
        answer.panels*.category.unique() == ['TEST_EXECUTION', 'AUTOMATED_TESTING', 'MANUAL_TESTING', 'QUALITY_ISSUES']
    }

    def "a change of the Grafana settings is passed on as sent and recorded with what is shown now"() {
        given:
        def panels = [new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, null),
                      new QualityPanelMapping(AUTOMATION_COVERAGE, null, null)]

        when:
        def response = controller.changeGrafana(new GrafanaRequest(dashboardUrl, 'apollo', panels, 6L))

        then:
        1 * quality.changeGrafana(6L, dashboardUrl, 'apollo', panels) >> new QualityGrafana(dashboardUrl, 'apollo',
                [new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, null), new QualityPanelMapping(OPEN_DEFECTS, 12, null)],
                7L)
        1 * actionLog.record(GRAFANA.withUser(user).done(details))
        response.version() == 7L
        response.panels().size() == 14
        response.panels().findAll { it.panelId() != null }*.chart() == [TEST_EXECUTION_TRENDS, OPEN_DEFECTS]

        where:
        dashboardUrl                           || details
        'https://grafana.bbh.com/d/qm/quality' || 'Saved the Grafana panels of QM Metrics: 2 of 14 charts show a panel, default dashboard https://grafana.bbh.com/d/qm/quality'
        null                                   || 'Saved the Grafana panels of QM Metrics: 2 of 14 charts show a panel, no default dashboard'
    }

    def "a stale change of the Grafana settings is recorded as failed"() {
        when:
        controller.changeGrafana(new GrafanaRequest(null, null, [], 1L))

        then:
        1 * quality.changeGrafana(1L, null, null, []) >> { throw new IllegalStateException('Somebody else changed it') }
        1 * actionLog.record(GRAFANA.withUser(user).failed('Somebody else changed it'))
        thrown(IllegalStateException)
    }

    def "the request of the Grafana settings is read from the JSON the page sends"() {
        when:
        def request = JsonMapper.builder().build().readValue('''{"dashboardUrl": "https://grafana.bbh.com/d/qm/quality",
            "variable": null, "version": 6, "panels": [
            {"chart": "OPEN_DEFECTS", "panelId": 12, "dashboardUrl": "https://grafana.bbh.com/d/defects/all"},
            {"chart": "CODE_QUALITY", "panelId": null, "dashboardUrl": null}]}''', GrafanaRequest)

        then:
        request == new GrafanaRequest('https://grafana.bbh.com/d/qm/quality', null,
                [new QualityPanelMapping(OPEN_DEFECTS, 12, 'https://grafana.bbh.com/d/defects/all'),
                 QualityPanelMapping.unmapped(QualityChart.CODE_QUALITY)], 6L)
    }

    def "the request of an application is read from the JSON the page sends, with or without visible"() {
        expect:
        JsonMapper.builder().build().readValue(body, ApplicationRequest).profile(5L).visible() == visible

        where:
        body                                   || visible
        '{"enabled": true}'                    || true
        '{"enabled": true, "visible": null}'   || true
        '{"enabled": true, "visible": true}'   || true
        '{"enabled": false, "visible": false}' || false
    }

    private static QualityGrafana grafana(List<QualityPanelMapping> panels) {
        new QualityGrafana('https://grafana.bbh.com/d/qm/quality', 'apollo', panels, 6L)
    }

    private static QualityProfile profile(Map args = [:]) {
        new QualityProfile(5L, args.enabled ?: false, args.containsKey('visible') ? args.visible as boolean : true,
                'Ada Lovelace', 'cert-scanner', 'CERT', 'https://grafana.bbh.com/d/qa/cert', OWN, args.version as Long,
                args.updatedAt as Instant)
    }

    private static QualityApplicationView view(QualityProfile profile) {
        new QualityApplicationView(5L, 'CERT', 'CertScanner', 'APM-0042', 3L, 'Payments', 'Investor Services', profile,
                EFFECTIVE)
    }

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
