package com.bbh.itss.coe.oneview.application.qa

import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationRow
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceRow
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceView
import com.bbh.itss.coe.oneview.application.qa.port.out.QualityMetricsPort
import com.bbh.itss.coe.oneview.application.qa.port.out.QualityRepositoryPort
import com.bbh.itss.coe.oneview.domain.catalog.Department
import com.bbh.itss.coe.oneview.domain.qa.QualityChart
import com.bbh.itss.coe.oneview.domain.qa.QualityDepartment
import com.bbh.itss.coe.oneview.domain.qa.QualityFigures
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana
import com.bbh.itss.coe.oneview.domain.qa.QualityMeasurement
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile
import com.bbh.itss.coe.oneview.domain.qa.QualityRange
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets
import com.bbh.itss.coe.oneview.domain.qa.QualityTotals
import com.bbh.itss.coe.oneview.domain.qa.QualityTrendPoint
import spock.lang.Specification

import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.CRITICAL
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.HIGH
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.LOW
import static com.bbh.itss.coe.oneview.domain.qa.DefectSeverity.MEDIUM
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.OPEN_DEFECTS
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.TEST_EXECUTION_TRENDS
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_30
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_7
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_90
import static com.bbh.itss.coe.oneview.domain.qa.QualitySource.SAMPLE
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.AT_RISK
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.NEEDS_ATTENTION
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.NO_DATA
import static com.bbh.itss.coe.oneview.domain.qa.QualityStatus.ON_TARGET

class QualityDashboardServiceSpec extends Specification {

    static final Instant SAVED = Instant.parse('2026-11-20T10:00:00Z')
    static final LocalDate DAY = LocalDate.parse('2026-12-15')
    static final long CUSTODY = 3L
    static final long LAB = 5L
    static final long TREASURY = 7L
    static final long LEDGER = 1L
    static final long PAYMENTS = 2L
    static final long FUNDS = 3L
    static final long ARCHIVE = 4L
    static final long VAULT = 5L
    static final long SWITCHED_OFF = 6L
    static final long NEVER_SET_UP = 7L

    static final Map<Long, QualityMeasurement> MEASURED = [
            (LEDGER)  : new QualityMeasurement([new QualityTrendPoint(DAY, 400, 320, 500, 100, 590, 10, 5, 1, 0)],
                    [(HIGH): 5L], 50),
            (PAYMENTS): new QualityMeasurement([new QualityTrendPoint(DAY, 200, 100, 150, 50, 180, 20, 3, 0, 1)],
                    [(CRITICAL): 1L, (LOW): 2L], 10),
            (FUNDS)   : new QualityMeasurement([new QualityTrendPoint(DAY, 100, 90, 80, 20, 70, 30, 9, 2, 2)],
                    [(CRITICAL): 2L, (MEDIUM): 7L], 8),
            (ARCHIVE) : new QualityMeasurement([new QualityTrendPoint(DAY, 50, 10, 10, 10, 20, 0, 0, 0, 0)], [:], 1)]

    static final QualityFigures OF_LEDGER = new QualityFigures(1, 400, 320, 500, 100, 590, 10, 5, 0, 50)
    static final QualityFigures OF_PAYMENTS = new QualityFigures(1, 200, 100, 150, 50, 180, 20, 3, 1, 10)
    static final QualityFigures OF_FUNDS = new QualityFigures(1, 100, 90, 80, 20, 70, 30, 9, 2, 8)
    static final QualityFigures OF_ARCHIVE = new QualityFigures(1, 50, 10, 10, 10, 20, 0, 0, 0, 1)
    static final QualityFigures OF_CUSTODY = new QualityFigures(2, 600, 420, 650, 150, 770, 30, 8, 1, 60)
    static final QualityFigures OF_ALL = new QualityFigures(4, 750, 520, 740, 180, 860, 60, 17, 3, 69)

    static final List<QualityProfile> PROFILES = [
            profile(LEDGER, true, true), profile(FUNDS, true, true), profile(ARCHIVE, true, true),
            profile(VAULT, true, false), profile(SWITCHED_OFF, false, true),
            new QualityProfile(PAYMENTS, true, true, 'Piotr', null, null, null, new QualityTargets(60, 85, 2), 0L, SAVED)]
    static final List<QualityDepartment> LINES_OF_BUSINESS = [new QualityDepartment(CUSTODY, 'Investor Services', 1L),
                                                              new QualityDepartment(LAB, 'Markets', 0L)]

    List<List> measurements = []
    QualityMetricsPort metrics = [source : { -> SAMPLE },
                                  measure: { long productId, QualityRange range ->
                                      measurements << [productId, range]
                                      MEASURED[productId]
                                  }] as QualityMetricsPort
    QualityRepositoryPort repository = Stub() {
        loadDefaults() >> Optional.empty()
        findProfiles() >> PROFILES
        loadProfile(_) >> { long id -> Optional.ofNullable(PROFILES.find { it.productId() == id }) }
        findDepartments() >> LINES_OF_BUSINESS
        loadDepartment(_) >> { long id -> Optional.ofNullable(LINES_OF_BUSINESS.find { it.departmentId() == id }) }
        loadGrafana() >> Optional.of(new QualityGrafana('https://grafana.bbh.com/d/qm/quality', null,
                [new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, null)], 0L))
    }
    ProductRepositoryPort products = Stub() {
        summaries() >> [product(SWITCHED_OFF, 'OFF', 'Old Desk', LAB, 'AI Lab', null),
                        product(PAYMENTS, 'PAY', 'payments', CUSTODY, 'Custody', null),
                        product(FUNDS, 'FUND', 'Fund Admin', LAB, 'AI Lab', 'APM-0003'),
                        product(LEDGER, 'LEDGER', 'Ledger', CUSTODY, 'Custody', 'APM-0001'),
                        product(ARCHIVE, 'OLD', 'Archive', null, null, null),
                        product(VAULT, 'VAULT', 'Vault', CUSTODY, 'Custody', 'APM-0005'),
                        product(NEVER_SET_UP, 'CASH', 'Cash Desk', TREASURY, 'treasury', null)]
        departmentExists(_) >> { long id -> id in [CUSTODY, LAB, TREASURY] }
    }
    DepartmentRepositoryPort departments = Stub() {
        findAll() >> [new Department(CUSTODY, 'Custody', 0), new Department(TREASURY, 'treasury', 1),
                      new Department(LAB, 'AI Lab', 4)]
    }
    def service = new QualityDashboardService(repository, products, departments, metrics)

    def "the dashboard of BBH sums the applications that take part and are shown, business service by business service"() {
        when:
        def dashboard = service.dashboard(DAYS_90, null)

        then:
        dashboard.range() == DAYS_90
        dashboard.source() == SAMPLE
        dashboard.linesOfBusiness() == ['Investor Services', 'Markets']
        dashboard.totals() == new QualityTotals(OF_ALL, AT_RISK)
        dashboard.trend() == [new QualityTrendPoint(DAY, 750, 520, 740, 180, 860, 60, 17, 3, 3)]
        dashboard.businessServices() == [
                new QualityBusinessServiceRow(LAB, 'AI Lab', 'Markets', new QualityTotals(OF_FUNDS, AT_RISK)),
                new QualityBusinessServiceRow(CUSTODY, 'Custody', 'Investor Services', new QualityTotals(OF_CUSTODY, NEEDS_ATTENTION)),
                new QualityBusinessServiceRow(TREASURY, 'treasury', null, QualityTotals.NONE),
                new QualityBusinessServiceRow(null, 'No business service', null, new QualityTotals(OF_ARCHIVE, NEEDS_ATTENTION))]

        and: 'only the counted applications were measured, each once and for the period asked'
        measurements as Set == [[LEDGER, DAYS_90], [PAYMENTS, DAYS_90], [FUNDS, DAYS_90], [ARCHIVE, DAYS_90]] as Set
        measurements.size() == 4
    }

    def "the totals of the dashboard are consistent with its rows and its trend"() {
        when:
        def dashboard = service.dashboard(DAYS_30, null)
        def figures = dashboard.totals().figures()

        then:
        figures.applications() == dashboard.businessServices()*.totals()*.figures()*.applications().sum()
        figures.testExecutions() == dashboard.businessServices()*.totals()*.figures()*.testExecutions().sum()
        figures.testExecutions() == figures.passed() + figures.failed()
        figures.automatedExecutions() == dashboard.trend()*.automatedExecutions().sum()
        figures.manualExecutions() == dashboard.trend()*.manualExecutions().sum()
        figures.passRate() == 93.5
        figures.automationCoverage() == 69.3
    }

    def "a line of business limits the dashboard to its business services and their applications"() {
        when:
        def dashboard = service.dashboard(DAYS_30, lineOfBusiness)

        then:
        dashboard.linesOfBusiness() == ['Investor Services', 'Markets']
        dashboard.businessServices() == rows
        dashboard.totals() == totals
        dashboard.trend()*.testCases() == testCases
        measurements*.first() as Set == measured as Set

        where:
        lineOfBusiness        || rows                                                                                                            | totals                                          | testCases | measured
        'Markets'             || [new QualityBusinessServiceRow(LAB, 'AI Lab', 'Markets', new QualityTotals(OF_FUNDS, AT_RISK))]                | new QualityTotals(OF_FUNDS, AT_RISK)            | [100]     | [FUNDS]
        ' Investor Services ' || [new QualityBusinessServiceRow(CUSTODY, 'Custody', 'Investor Services', new QualityTotals(OF_CUSTODY, NEEDS_ATTENTION))] | new QualityTotals(OF_CUSTODY, NEEDS_ATTENTION) | [600]     | [LEDGER, PAYMENTS]
        'markets'             || []                                                                                                              | QualityTotals.NONE                              | []        | []
        'Unknown'             || []                                                                                                              | QualityTotals.NONE                              | []        | []
    }

    def "a blank line of business is no filter"() {
        expect:
        service.dashboard(DAYS_30, given) == service.dashboard(DAYS_30, null)
        service.dashboard(DAYS_30, given).businessServices().size() == 4

        where:
        given << ['', '  ']
    }

    def "the dashboard of a business service lists its counted applications by name, each judged against its own targets"() {
        when:
        def dashboard = service.businessService(CUSTODY, DAYS_7)

        then:
        dashboard.range() == DAYS_7
        dashboard.source() == SAMPLE
        dashboard.businessService() == new QualityBusinessServiceView(CUSTODY, 'Custody', 'Investor Services', 3, 1L)
        dashboard.totals() == new QualityTotals(OF_CUSTODY, NEEDS_ATTENTION)
        dashboard.trend() == [new QualityTrendPoint(DAY, 600, 420, 650, 150, 770, 30, 8, 1, 1)]
        dashboard.applications() == [
                new QualityApplicationRow(LEDGER, 'Ledger', 'LEDGER', 'APM-0001', new QualityTotals(OF_LEDGER, ON_TARGET)),
                new QualityApplicationRow(PAYMENTS, 'payments', 'PAY', null, new QualityTotals(OF_PAYMENTS, NEEDS_ATTENTION))]
        measurements == [[LEDGER, DAYS_7], [PAYMENTS, DAYS_7]]
    }

    def "a business service without counted applications has an empty dashboard, an unknown one is not found"() {
        when:
        def empty = service.businessService(TREASURY, DAYS_30)

        then:
        empty.businessService() == new QualityBusinessServiceView(TREASURY, 'treasury', null, 1, null)
        empty.totals() == QualityTotals.NONE
        empty.trend() == []
        empty.applications() == []
        measurements == []

        when:
        service.businessService(99L, DAYS_30)

        then:
        def e = thrown(NoSuchElementException)
        e.message == 'Business service 99 does not exist'
    }

    def "the dashboard of an application shows its figures, its defects by severity, its targets and its fourteen panels"() {
        when:
        def dashboard = service.application(LEDGER, DAYS_90)

        then:
        dashboard.range() == DAYS_90
        dashboard.source() == SAMPLE
        dashboard.application().name() == 'Ledger'
        dashboard.application().apolloId() == 'APM-0001'
        dashboard.application().lineOfBusiness() == 'Investor Services'
        dashboard.application().effectiveTargets() == QualityTargets.BBH
        dashboard.totals() == new QualityTotals(OF_LEDGER, ON_TARGET)
        dashboard.trend() == MEASURED[LEDGER].trend()
        dashboard.defectsBySeverity() == [(CRITICAL): 0L, (HIGH): 5L, (MEDIUM): 0L, (LOW): 0L]
        dashboard.panels()*.chart() == QualityChart.values().toList()
        dashboard.panels()[0].embedUrl() ==
                'https://grafana.bbh.com/d-solo/qm/quality?panelId=2&var-apollo_id=APM-0001&from=now-90d&to=now&theme=light'
        dashboard.panels().find { it.chart() == OPEN_DEFECTS }.embedUrl() == null
        dashboard.panels().every {
            it.dashboardUrl() == 'https://grafana.bbh.com/d/qm/quality?var-apollo_id=APM-0001&from=now-90d&to=now'
        }
        measurements == [[LEDGER, DAYS_90]]
    }

    def "an application with its own targets and no Apollo ID is judged against them and gets panels without the variable"() {
        when:
        def dashboard = service.application(PAYMENTS, DAYS_30)

        then:
        dashboard.application().effectiveTargets() == new QualityTargets(60, 85, 2)
        dashboard.application().profile().qaLead() == 'Piotr'
        dashboard.totals() == new QualityTotals(OF_PAYMENTS, NEEDS_ATTENTION)
        dashboard.defectsBySeverity() == [(CRITICAL): 1L, (HIGH): 0L, (MEDIUM): 0L, (LOW): 2L]
        dashboard.panels()[0].embedUrl() == 'https://grafana.bbh.com/d-solo/qm/quality?panelId=2&from=now-30d&to=now&theme=light'
    }

    def "an application that #situation is shown without figures and is not measured"() {
        when:
        def dashboard = service.application(productId, DAYS_30)

        then:
        !dashboard.application().profile().enabled()
        dashboard.application().profile().setUp() == setUp
        dashboard.totals() == QualityTotals.NONE
        dashboard.totals().status() == NO_DATA
        dashboard.trend() == []
        dashboard.defectsBySeverity() == [(CRITICAL): 0L, (HIGH): 0L, (MEDIUM): 0L, (LOW): 0L]
        dashboard.panels().size() == 14
        measurements == []

        where:
        situation            | productId    || setUp
        'was taken out'      | SWITCHED_OFF || true
        'was never set up'   | NEVER_SET_UP || false
    }

    def "a hidden application has no dashboard, and neither has an unknown one"() {
        when:
        service.application(productId, DAYS_30)

        then:
        def e = thrown(NoSuchElementException)
        e.message == message
        measurements == []

        where:
        productId || message
        VAULT     || 'Vault is not shown in QM Metrics'
        99L       || 'Product 99 does not exist'
    }

    def "the summary of #scope counts #applications applications, #notSetUp not taking part, over the last 30 days"() {
        when:
        def summary = service.summary(departmentId, productId)

        then:
        summary.source() == SAMPLE
        summary.applications() == applications
        summary.notSetUp() == notSetUp
        summary.totals() == totals
        measurements*.last().every { it == DAYS_30 }
        measurements*.first() as Set == measured as Set

        where:
        scope                                 | departmentId | productId    || applications | notSetUp | totals                                         | measured
        'BBH'                                 | null         | null         || 4            | 2        | new QualityTotals(OF_ALL, AT_RISK)             | [LEDGER, PAYMENTS, FUNDS, ARCHIVE]
        'a business service'                  | CUSTODY      | null         || 2            | 0        | new QualityTotals(OF_CUSTODY, NEEDS_ATTENTION) | [LEDGER, PAYMENTS]
        'a business service with one out'     | LAB          | null         || 1            | 1        | new QualityTotals(OF_FUNDS, AT_RISK)           | [FUNDS]
        'a business service not set up'       | TREASURY     | null         || 0            | 1        | QualityTotals.NONE                             | []
        'one application'                     | null         | LEDGER       || 1            | 0        | new QualityTotals(OF_LEDGER, ON_TARGET)        | [LEDGER]
        'an application of a business service' | LAB         | LEDGER       || 1            | 0        | new QualityTotals(OF_LEDGER, ON_TARGET)        | [LEDGER]
        'an application that was taken out'   | null         | SWITCHED_OFF || 0            | 1        | QualityTotals.NONE                             | []
        'a hidden application'                | null         | VAULT        || 0            | 0        | QualityTotals.NONE                             | []
    }

    def "the summary of an unknown #what is not found"() {
        when:
        service.summary(departmentId, productId)

        then:
        def e = thrown(NoSuchElementException)
        e.message == message

        where:
        what               | departmentId | productId || message
        'business service' | 99L          | null      || 'Business service 99 does not exist'
        'application'      | null         | 99L       || 'Product 99 does not exist'
        'application'      | CUSTODY      | 99L       || 'Product 99 does not exist'
    }

    private static QualityProfile profile(long productId, boolean enabled, boolean visible) {
        new QualityProfile(productId, enabled, visible, null, null, null, null, QualityTargets.NONE, 0L, SAVED)
    }

    private static ProductSummary product(long id, String code, String name, Long departmentId, String departmentName,
                                          String apolloId) {
        ProductSummary.builder().id(id).code(code).name(name).departmentId(departmentId).departmentName(departmentName)
                .apolloId(apolloId).build()
    }
}
