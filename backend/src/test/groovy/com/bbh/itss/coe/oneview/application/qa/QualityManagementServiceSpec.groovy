package com.bbh.itss.coe.oneview.application.qa

import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationView
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceView
import com.bbh.itss.coe.oneview.application.qa.port.out.QualityRepositoryPort
import com.bbh.itss.coe.oneview.domain.catalog.Department
import com.bbh.itss.coe.oneview.domain.qa.QualityDefaults
import com.bbh.itss.coe.oneview.domain.qa.QualityDepartment
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import spock.lang.Specification

import java.time.Instant

import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.OPEN_DEFECTS
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class QualityManagementServiceSpec extends Specification {

    static final Instant SAVED = Instant.parse('2026-11-20T10:00:00Z')
    static final ProductSummary LEDGER = product(1L, 'LEDGER', 'Ledger', 3L, 'Custody', 'APM-0001')
    static final ProductSummary PAYMENTS = product(2L, 'PAY', 'payments', 3L, 'Custody', null)
    static final ProductSummary FUNDS = product(3L, 'FUND', 'Fund Admin', 5L, 'AI Lab', 'APM-0003')
    static final ProductSummary LEGACY = product(4L, 'OLD', 'Archive', null, null, null)
    static final QualityDefaults STORED_DEFAULTS = new QualityDefaults(new QualityTargets(85, 90, 1), 2L, SAVED)
    static final String DASHBOARD = 'https://grafana.bbh.com/d/qm/quality'

    QualityRepositoryPort repository = Mock()
    ProductRepositoryPort products = Stub() {
        summaries() >> [LEGACY, PAYMENTS, FUNDS, LEDGER]
    }
    DepartmentRepositoryPort departments = Stub() {
        findAll() >> [new Department(3L, 'Custody', 0), new Department(7L, 'treasury', 1), new Department(5L, 'AI Lab', 4)]
    }
    def service = new QualityManagementService(repository, products, departments)

    def "the BBH targets are the initial ones until an administrator saves them"() {
        when:
        def initial = service.defaults()

        then:
        1 * repository.loadDefaults() >> Optional.empty()
        initial == QualityDefaults.INITIAL

        when:
        def stored = service.defaults()

        then:
        1 * repository.loadDefaults() >> Optional.of(STORED_DEFAULTS)
        stored == STORED_DEFAULTS
    }

    def "the BBH targets are saved at the version they were read at, and a stale or invalid change is not saved"() {
        given:
        repository.loadDefaults() >> Optional.of(STORED_DEFAULTS)
        def changed = new QualityTargets(70, 99, 0)

        when:
        def saved = service.changeDefaults(2L, changed)

        then:
        1 * repository.saveDefaults(new QualityDefaults(changed, 2L, SAVED)) >> new QualityDefaults(changed, 3L, SAVED)
        saved.version() == 3L

        when:
        service.changeDefaults(1L, changed)

        then:
        def stale = thrown(IllegalStateException)
        stale.message == STALE_VERSION
        0 * repository.saveDefaults(_)

        when:
        service.changeDefaults(2L, new QualityTargets(null, 99, 0))

        then:
        thrown(InvalidRequestException)
        0 * repository.saveDefaults(_)
    }

    def "every application is listed by business service and name with its Apollo ID and line of business, those never set up with the BBH targets"() {
        given:
        def ledger = new QualityProfile(1L, true, false, 'Anna', 'bbh:ledger', null, null, new QualityTargets(70, null, null), 0L, SAVED)
        repository.loadDefaults() >> Optional.of(STORED_DEFAULTS)
        repository.findProfiles() >> [ledger]
        repository.findDepartments() >> [new QualityDepartment(3L, 'Investor Services', 0L), new QualityDepartment(5L, null, 1L)]

        when:
        def applications = service.applications()

        then:
        applications*.name() == ['Fund Admin', 'Ledger', 'payments', 'Archive']
        applications*.departmentName() == ['AI Lab', 'Custody', 'Custody', null]
        applications*.apolloId() == ['APM-0003', 'APM-0001', null, null]
        applications*.lineOfBusiness() == [null, 'Investor Services', 'Investor Services', null]
        applications[1] == new QualityApplicationView(1L, 'LEDGER', 'Ledger', 'APM-0001', 3L, 'Custody',
                'Investor Services', ledger, new QualityTargets(70, 90, 1))
        applications[0] == new QualityApplicationView(3L, 'FUND', 'Fund Admin', 'APM-0003', 5L, 'AI Lab', null,
                QualityProfile.none(3L), STORED_DEFAULTS.targets())
        applications[0].profile().visible()
        !applications[0].profile().setUp()
    }

    def "one application is shown with its profile and the line of business of its business service, or as never set up"() {
        given:
        repository.loadDefaults() >> Optional.empty()
        repository.loadProfile(1L) >> Optional.of(new QualityProfile(1L, true, true, null, null, null, null, null, 0L, SAVED))
        repository.loadProfile(_) >> Optional.empty()
        repository.loadDepartment(3L) >> Optional.of(new QualityDepartment(3L, 'Investor Services', 0L))
        repository.loadDepartment(5L) >> Optional.empty()

        expect:
        service.application(1L).profile().enabled()
        service.application(1L).effectiveTargets() == QualityTargets.BBH
        service.application(1L).lineOfBusiness() == 'Investor Services'
        service.application(2L) == new QualityApplicationView(2L, 'PAY', 'payments', null, 3L, 'Custody',
                'Investor Services', QualityProfile.none(2L), QualityTargets.BBH)
        service.application(3L).lineOfBusiness() == null
        service.application(4L) == new QualityApplicationView(4L, 'OLD', 'Archive', null, null, null, null,
                QualityProfile.none(4L), QualityTargets.BBH)
    }

    def "a profile is saved at the version it was read at and shown with the targets it has"() {
        given:
        repository.loadDefaults() >> Optional.empty()
        repository.loadProfile(2L) >> Optional.empty()
        repository.loadDepartment(3L) >> Optional.empty()
        def changed = new QualityProfile(0L, true, false, 'Piotr', null, 'PAY', null, new QualityTargets(null, null, 5), null, null)
        def expected = new QualityProfile(2L, true, false, 'Piotr', null, 'PAY', null, new QualityTargets(null, null, 5), null, null)

        when:
        def view = service.change(2L, null, changed)

        then:
        1 * repository.saveProfile(expected) >> new QualityProfile(2L, true, false, 'Piotr', null, 'PAY', null,
                new QualityTargets(null, null, 5), 0L, SAVED)
        view.profile().version() == 0L
        view.profile().setUp()
        !view.profile().visible()
        view.effectiveTargets() == new QualityTargets(80, 95, 5)
    }

    def "an application that is not in the catalog is not found and nothing is saved"() {
        when:
        action(service)

        then:
        def e = thrown(NoSuchElementException)
        e.message == 'Product 99 does not exist'
        0 * repository.saveProfile(_)

        where:
        action << [{ it.application(99L) }, { it.change(99L, null, QualityProfile.none(99L)) }]
    }

    def "every business service is listed by name with its line of business and the number of its applications"() {
        given:
        repository.findDepartments() >> [new QualityDepartment(3L, 'Investor Services', 2L), new QualityDepartment(5L, null, 0L)]

        expect:
        service.businessServices() == [new QualityBusinessServiceView(5L, 'AI Lab', null, 1, 0L),
                                       new QualityBusinessServiceView(3L, 'Custody', 'Investor Services', 2, 2L),
                                       new QualityBusinessServiceView(7L, 'treasury', null, 0, null)]
        service.businessService(3L) == new QualityBusinessServiceView(3L, 'Custody', 'Investor Services', 2, 2L)
    }

    def "the line of business of a business service is saved at the version it was read at"() {
        given:
        repository.findDepartments() >> [new QualityDepartment(3L, 'Investor Services', 2L)]

        when:
        def first = service.changeBusinessService(7L, null, ' Markets ')

        then:
        1 * repository.saveDepartment(new QualityDepartment(7L, 'Markets', null)) >> new QualityDepartment(7L, 'Markets', 0L)
        first == new QualityBusinessServiceView(7L, 'treasury', 'Markets', 0, 0L)

        when:
        def cleared = service.changeBusinessService(3L, 2L, null)

        then:
        1 * repository.saveDepartment(new QualityDepartment(3L, null, 2L)) >> new QualityDepartment(3L, null, 3L)
        cleared == new QualityBusinessServiceView(3L, 'Custody', null, 2, 3L)
    }

    def "a line of business that is #problem is not saved"() {
        given:
        repository.findDepartments() >> [new QualityDepartment(3L, 'Investor Services', 2L)]

        when:
        service.changeBusinessService(departmentId, version, lineOfBusiness)

        then:
        def e = thrown(failure)
        e.message == message
        0 * repository.saveDepartment(_)

        where:
        problem                          | departmentId | version | lineOfBusiness || failure                  | message
        'read at an older version'       | 3L           | 1L      | 'Markets'      || IllegalStateException    | STALE_VERSION
        'sent without the saved version' | 3L           | null    | 'Markets'      || IllegalStateException    | STALE_VERSION
        'too long'                       | 3L           | 2L      | 'M' * 201      || InvalidRequestException  | 'is too long: it may take at most 200 bytes'
        'of an unknown business service' | 99L          | null    | 'Markets'      || NoSuchElementException   | 'Business service 99 does not exist'
    }

    def "an unknown business service is not found"() {
        given:
        repository.findDepartments() >> []

        when:
        service.businessService(99L)

        then:
        def e = thrown(NoSuchElementException)
        e.message == 'Business service 99 does not exist'
    }

    def "the Grafana settings are empty until an administrator saves them"() {
        when:
        def initial = service.grafana()

        then:
        1 * repository.loadGrafana() >> Optional.empty()
        initial == QualityGrafana.NONE

        when:
        def stored = service.grafana()

        then:
        1 * repository.loadGrafana() >> Optional.of(new QualityGrafana(DASHBOARD, null, [], 3L))
        stored.dashboardUrl() == DASHBOARD
        stored.version() == 3L
    }

    def "the Grafana settings are saved at the version they were read at, and a stale or invalid change is not saved"() {
        given:
        repository.loadGrafana() >> Optional.of(new QualityGrafana(null, null, [new QualityPanelMapping(OPEN_DEFECTS, 4, null)], 3L))
        def panels = [new QualityPanelMapping(OPEN_DEFECTS, 7, null)]

        when:
        def saved = service.changeGrafana(3L, DASHBOARD, 'application', panels)

        then:
        1 * repository.saveGrafana(new QualityGrafana(DASHBOARD, 'application', panels, 3L)) >>
                new QualityGrafana(DASHBOARD, 'application', panels, 4L)
        saved.version() == 4L
        saved.mappedPanels() == panels

        when:
        service.changeGrafana(2L, DASHBOARD, null, [])

        then:
        def stale = thrown(IllegalStateException)
        stale.message == STALE_VERSION
        0 * repository.saveGrafana(_)

        when:
        service.changeGrafana(3L, 'grafana', null, [])

        then:
        thrown(InvalidRequestException)
        0 * repository.saveGrafana(_)
    }

    private static ProductSummary product(long id, String code, String name, Long departmentId, String departmentName,
                                          String apolloId) {
        ProductSummary.builder().id(id).code(code).name(name).departmentId(departmentId).departmentName(departmentName)
                .apolloId(apolloId).build()
    }
}
