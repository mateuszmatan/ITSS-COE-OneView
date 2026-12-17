package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationDashboardView
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationRow
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationView
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceDashboardView
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceRow
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceView
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityDashboardUseCase
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityDashboardView
import com.bbh.itss.coe.oneview.application.qa.port.in.QualitySummaryView
import com.bbh.itss.coe.oneview.domain.qa.QualityChart
import com.bbh.itss.coe.oneview.domain.qa.QualityFigures
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile
import com.bbh.itss.coe.oneview.domain.qa.QualityRange
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets
import com.bbh.itss.coe.oneview.domain.qa.QualityTotals
import com.bbh.itss.coe.oneview.domain.qa.QualityTrendPoint
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import groovy.json.JsonSlurper
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.CRITICAL
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.HIGH
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.LOW
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.MEDIUM
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.OPEN_DEFECTS
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_30
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_7
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_90
import static com.bbh.itss.coe.oneview.domain.qa.QualitySource.SAMPLE
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.AT_RISK
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.NEEDS_ATTENTION
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.NO_DATA

class QualityDashboardControllerSpec extends Specification {

    static final QualityFigures FIGURES = new QualityFigures(2, 400, 300, 900, 100, 925, 75, 12, 1, 45)
    static final QualityTotals TOTALS = new QualityTotals(FIGURES, AT_RISK)
    static final Map TOTALS_JSON = [applications    : 2, testCases: 400, testExecutions: 1000, automatedExecutions: 900,
                                    manualExecutions: 100, passed: 925, failed: 75, passRate: 92.5,
                                    automationCoverage: 75.0, openDefects: 12, criticalDefects: 1, manualHoursSaved: 45,
                                    status          : 'AT_RISK']
    static final Map NO_TOTALS_JSON = [applications    : 0, testCases: 0, testExecutions: 0, automatedExecutions: 0,
                                       manualExecutions: 0, passed: 0, failed: 0, passRate: null,
                                       automationCoverage: null, openDefects: 0, criticalDefects: 0,
                                       manualHoursSaved: 0, status: 'NO_DATA']
    static final List<QualityTrendPoint> TREND = [
            new QualityTrendPoint(LocalDate.parse('2026-12-14'), 398, 290, 400, 60, 430, 30, 13, 2, 1),
            new QualityTrendPoint(LocalDate.parse('2026-12-15'), 400, 300, 500, 40, 495, 45, 12, 0, 1)]
    static final List<Map> TREND_JSON = [
            [date         : '2026-12-14', automatedExecutions: 400, manualExecutions: 60, passed: 430, failed: 30,
             openDefects  : 13, newDefects: 2, resolvedDefects: 1, automationCoverage: 72.9],
            [date         : '2026-12-15', automatedExecutions: 500, manualExecutions: 40, passed: 495, failed: 45,
             openDefects  : 12, newDefects: 0, resolvedDefects: 1, automationCoverage: 75.0]]

    static final Map<String, Closure> ENDPOINTS = [
            'all business services': { QualityDashboardController controller, String range ->
                controller.dashboard(range, null)
            },
            'a business service'   : { QualityDashboardController controller, String range ->
                controller.businessService(3L, range)
            },
            'an application'       : { QualityDashboardController controller, String range ->
                controller.application(5L, range)
            }]

    QualityDashboardUseCase dashboards = Mock()
    def controller = new QualityDashboardController(dashboards)

    def "the dashboard of all business services answers in the shape of the contract"() {
        given:
        dashboards.dashboard(DAYS_90, 'Investor Services') >> new QualityDashboardView(DAYS_90, SAMPLE,
                ['Investor Services', 'Markets'], TOTALS, TREND,
                [new QualityBusinessServiceRow(3L, 'Payments', 'Investor Services', TOTALS),
                 new QualityBusinessServiceRow(null, 'No business service', null, QualityTotals.NONE)])

        expect:
        json(controller.dashboard('90d', 'Investor Services')) == [
                range           : '90d', source: 'SAMPLE', linesOfBusiness: ['Investor Services', 'Markets'],
                totals          : TOTALS_JSON, trend: TREND_JSON,
                businessServices: [
                        [departmentId: 3, name: 'Payments', lineOfBusiness: 'Investor Services', totals: TOTALS_JSON],
                        [departmentId: null, name: 'No business service', lineOfBusiness: null,
                         totals      : NO_TOTALS_JSON]]]
    }

    def "the dashboard of a business service answers in the shape of the contract"() {
        given:
        dashboards.businessService(3L, DAYS_7) >> new QualityBusinessServiceDashboardView(DAYS_7, SAMPLE,
                new QualityBusinessServiceView(3L, 'Payments', 'Investor Services', 4, 2L), TOTALS, TREND,
                [new QualityApplicationRow(5L, 'CertScanner', 'CERT', 'APM-0042', TOTALS),
                 new QualityApplicationRow(6L, 'Payments Hub', 'PAY', null, QualityTotals.NONE)])

        expect:
        json(controller.businessService(3L, '7d')) == [
                range          : '7d', source: 'SAMPLE',
                businessService: [departmentId: 3, name: 'Payments', lineOfBusiness: 'Investor Services'],
                totals         : TOTALS_JSON, trend: TREND_JSON,
                applications   : [
                        [productId: 5, name: 'CertScanner', code: 'CERT', apolloId: 'APM-0042', totals: TOTALS_JSON],
                        [productId: 6, name: 'Payments Hub', code: 'PAY', apolloId: null, totals: NO_TOTALS_JSON]]]
    }

    def "the dashboard of an application answers in the shape of the contract"() {
        given:
        def grafana = new QualityGrafana('https://grafana.bbh.com/d/qm/quality', null,
                [new QualityPanelMapping(OPEN_DEFECTS, 12, null)], 1L)
        dashboards.application(5L, DAYS_30) >> new QualityApplicationDashboardView(DAYS_30, SAMPLE,
                application(true), TOTALS, TREND, [(CRITICAL): 1L, (HIGH): 2L, (MEDIUM): 5L, (LOW): 4L],
                grafana.panelsOf(null, 'APM-0042', DAYS_30))

        when:
        def answer = json(controller.application(5L, null))

        then:
        answer.keySet().toList() == ['range', 'source', 'application', 'totals', 'trend', 'defectsBySeverity',
                                     'targets', 'panels']
        answer.range == '30d'
        answer.source == 'SAMPLE'
        answer.application == [productId   : 5, name: 'CertScanner', code: 'CERT', apolloId: 'APM-0042',
                               departmentId: 3, departmentName: 'Payments', lineOfBusiness: 'Investor Services',
                               qaLead      : 'Ada Lovelace', enabled: true]
        answer.totals == TOTALS_JSON
        answer.trend == TREND_JSON
        answer.defectsBySeverity == [[severity: 'CRITICAL', count: 1], [severity: 'HIGH', count: 2],
                                     [severity: 'MEDIUM', count: 5], [severity: 'LOW', count: 4]]
        answer.targets == [coverageTarget: 70, passRateTarget: 95, maxCriticalDefects: 2]
        answer.panels*.chart == QualityChart.values()*.name()
        answer.panels[0] == [chart   : 'TEST_EXECUTION_TRENDS', category: 'TEST_EXECUTION',
                             title   : 'Test execution trends', embedUrl: null,
                             dashboardUrl: 'https://grafana.bbh.com/d/qm/quality?var-apollo_id=APM-0042&from=now-30d&to=now']
        answer.panels.find { it.chart == 'OPEN_DEFECTS' } == [
                chart       : 'OPEN_DEFECTS', category: 'QUALITY_ISSUES', title: 'Open defects',
                embedUrl    : 'https://grafana.bbh.com/d-solo/qm/quality?panelId=12&var-apollo_id=APM-0042&from=now-30d&to=now&theme=light',
                dashboardUrl: 'https://grafana.bbh.com/d/qm/quality?var-apollo_id=APM-0042&from=now-30d&to=now']
    }

    def "an application that does not take part answers with zeros, no data and enabled false"() {
        given:
        dashboards.application(5L, DAYS_30) >> new QualityApplicationDashboardView(DAYS_30, SAMPLE,
                application(false), QualityTotals.NONE, [], [(CRITICAL): 0L, (HIGH): 0L, (MEDIUM): 0L, (LOW): 0L],
                QualityGrafana.NONE.panelsOf(null, 'APM-0042', DAYS_30))

        when:
        def answer = json(controller.application(5L, '30d'))

        then:
        answer.application.enabled == false
        answer.totals == NO_TOTALS_JSON
        answer.trend == []
        answer.defectsBySeverity*.count == [0, 0, 0, 0]
        answer.panels.size() == 14
        answer.panels.every { it.embedUrl == null && it.dashboardUrl == null }
    }

    def "the summary of the landing page is flat"() {
        given:
        dashboards.summary(3L, null) >> new QualitySummaryView(SAMPLE, 2, 1, new QualityTotals(FIGURES, NEEDS_ATTENTION))
        dashboards.summary(null, 9L) >> new QualitySummaryView(SAMPLE, 0, 1, QualityTotals.NONE)

        expect:
        json(controller.summary(3L, null)) == [source   : 'SAMPLE', applications: 2, notSetUp: 1,
                                               automationCoverage: 75.0, openDefects: 12, status: 'NEEDS_ATTENTION']
        json(controller.summary(null, 9L)) == [source   : 'SAMPLE', applications: 0, notSetUp: 1,
                                               automationCoverage: null, openDefects: 0, status: 'NO_DATA']
    }

    def "the range #given is read as #range"() {
        when:
        controller.dashboard(given, null)
        controller.businessService(3L, given)
        controller.application(5L, given)

        then:
        1 * dashboards.dashboard(range, null) >> new QualityDashboardView(range, SAMPLE, [], QualityTotals.NONE, [], [])
        1 * dashboards.businessService(3L, range) >> new QualityBusinessServiceDashboardView(range, SAMPLE,
                new QualityBusinessServiceView(3L, 'Payments', null, 0, null), QualityTotals.NONE, [], [])
        1 * dashboards.application(5L, range) >> new QualityApplicationDashboardView(range, SAMPLE, application(true),
                QualityTotals.NONE, [], [:], [])

        where:
        given  || range
        null   || DAYS_30
        ''     || DAYS_30
        '7d'   || DAYS_7
        '30d'  || DAYS_30
        '90d'  || DAYS_90
        '180d' || QualityRange.DAYS_180
        '365d' || QualityRange.DAYS_365
    }

    def "the range #given is refused against its field by the dashboard of #endpoint before anything is read"() {
        when:
        ENDPOINTS[endpoint](controller, given)

        then:
        def e = thrown(InvalidRequestException)
        e.problems()*.field() == ['range']
        e.problems()*.message() == ['use one of 7d, 30d, 90d, 180d, 365d']
        0 * dashboards._

        where:
        [endpoint, given] << [ENDPOINTS.keySet().toList(), ['1d', '30', '30D', 'month', '365', '30d,7d']].combinations()
    }

    private static QualityApplicationView application(boolean enabled) {
        new QualityApplicationView(5L, 'CERT', 'CertScanner', 'APM-0042', 3L, 'Payments', 'Investor Services',
                new QualityProfile(5L, enabled, true, 'Ada Lovelace', null, null, null, new QualityTargets(70, null, 2),
                        4L, null), new QualityTargets(70, 95, 2))
    }

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
