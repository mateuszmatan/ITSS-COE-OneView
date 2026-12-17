package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.in.AgileApplicationView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDepartmentView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileSettingsView
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationDeliveryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary
import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile
import com.bbh.itss.coe.oneview.domain.agile.AgileReference
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings
import com.bbh.itss.coe.oneview.domain.agile.EmailAddress
import com.bbh.itss.coe.oneview.domain.agile.PermissionEntry
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.catalog.Department
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.KANBAN
import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.SCRUM
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.CONFIGURE
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.OVERDUE
import static com.bbh.itss.coe.oneview.domain.agile.DeliveryMode.RECORD_ONLY
import static com.bbh.itss.coe.oneview.domain.agile.DeliveryMode.WEBHOOK
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileConfigurationServiceSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final String PILLAR = 'IT Shared Services'
    static final String NO_CONFIGURE = 'You need the permission Configure Agile COE.'
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final Viewer OWNER = new Viewer('owner@bbh.com', 'owner@bbh.com', false)
    static final Viewer STRANGER = new Viewer('stranger@bbh.com', 'stranger@bbh.com', false)
    static final RoleAssignment COACH = new RoleAssignment(10L, ANNA, AGILE_COACH, null, null, null, 0L)
    static final Instant SAVED = Instant.parse('2026-12-15T10:00:00Z')
    static final LocalDate TODAY = LocalDate.of(2026, 12, 17)
    static final ProductSummary LEDGER = product(1L, 'LEDGER', 'Ledger', 'APM-0001', 3L, 'Custody')
    static final ProductSummary FUNDS = product(2L, 'FUND', 'Fund Admin', null, 5L, 'AI Lab')
    static final ProductSummary SWIFT = product(3L, 'SWIFT', 'canary', null, 3L, 'Custody')
    static final ProductSummary ARCHIVE = product(4L, 'ARCH', 'Archive', null, null, null)
    static final AgileSettings STORED = new AgileSettings(60, 12, 5, 21, 'coaches@bbh.com', 'https://oneview.bbh.com',
            'Please answer.', 3L)
    static final AgileSettings.Change CHANGE = new AgileSettings.Change(80, 9, 3, 30, ' Agile.Coaches@bbh.com ',
            'https://portal.bbh.com/oneview/', ' Welcome. ')
    static final AgileProfile PROFILE = new AgileProfile(1L, true, 'Ledger Squad', SCRUM, 'Ada Lovelace', 'ada@bbh.com',
            4L, SAVED)
    static final AgileProfile REQUESTED = new AgileProfile(99L, true, ' Ledger Crew ', KANBAN, ' Grace Hopper ',
            ' grace@bbh.com ', 77L, null)

    AgileRepositoryPort repository = Mock()
    AgileAccessRepositoryPort roles = Stub()
    AssessmentLookupPort assessments = Stub()
    NotificationDeliveryPort delivery = Stub()
    ProductRepositoryPort products = Stub() {
        summaries() >> [LEDGER, FUNDS, SWIFT, ARCHIVE]
    }
    DepartmentRepositoryPort departments = Stub() {
        findAll() >> [new Department(8L, 'treasury', 0), new Department(3L, 'Custody', 0), new Department(5L, 'AI Lab', 4)]
    }
    Clock clock = Clock.fixed(Instant.parse('2026-12-16T23:30:00Z'), ZoneId.of('Europe/Warsaw'))
    def service = new AgileConfigurationService(repository, roles, assessments, delivery, products, departments, clock)

    def setup() {
        roles.findAssignmentsOf(ANNA) >> [COACH]
    }

    def "settings that were never saved are the ones BBH starts with, delivered as #mode when an address is configured: #configured"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT
        repository.loadSettings() >> Optional.empty()
        delivery.configured() >> configured

        expect:
        service.settings(ADMINISTRATOR) == new AgileSettingsView(AgileSettings.INITIAL, mode)

        where:
        configured || mode
        false      || RECORD_ONLY
        true       || WEBHOOK
    }

    def "the stored settings are read by a person who may configure"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.of([new PermissionEntry(AGILE_COACH, CONFIGURE, true)])
        repository.loadSettings() >> Optional.of(STORED)

        expect:
        service.settings(VIEWED) == new AgileSettingsView(STORED, RECORD_ONLY)
    }

    def "a change of the settings is stored at the version #version they were read at"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT
        def changed = new AgileSettings(80, 9, 3, 30, 'Agile.Coaches@bbh.com', 'https://portal.bbh.com/oneview',
                'Welcome.', version)
        def saved = new AgileSettings(80, 9, 3, 30, 'Agile.Coaches@bbh.com', 'https://portal.bbh.com/oneview',
                'Welcome.', 4L)

        when:
        def view = service.changeSettings(ADMINISTRATOR, version, CHANGE)

        then:
        1 * repository.loadSettings() >> stored
        1 * repository.saveSettings(changed) >> saved
        view == new AgileSettingsView(saved, RECORD_ONLY)

        where:
        version | stored
        3L      | Optional.of(STORED)
        null    | Optional.empty()
    }

    def "a change of the settings #problem is not stored"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT

        when:
        service.changeSettings(ADMINISTRATOR, version, change)

        then:
        1 * repository.loadSettings() >> Optional.of(STORED)
        def e = thrown(failure)
        e.message == message
        0 * repository.saveSettings(_)

        where:
        problem                    | version | change                                                || failure                 | message
        'read at an older version' | 2L      | CHANGE                                                || IllegalStateException   | STALE_VERSION
        'read before any was saved' | null   | CHANGE                                                || IllegalStateException   | STALE_VERSION
        'with a threshold of 0'    | 3L      | new AgileSettings.Change(0, 9, 3, 30, null, null, null) || InvalidRequestException | 'must be between 1 and 100'
        'with a coach of no e-mail' | 3L     | new AgileSettings.Change(80, 9, 3, 30, 'coaches', null, null) || InvalidRequestException | EmailAddress.MESSAGE
    }

    def "#action is refused to a person who may not configure, and nothing is read or stored"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT

        when:
        call(service)

        then:
        def e = thrown(AccessDeniedException)
        e.message == NO_CONFIGURE
        0 * repository._

        where:
        action                     | call
        'reading the settings'     | { it.settings(VIEWED) }
        'changing the settings'    | { it.changeSettings(VIEWED, 3L, CHANGE) }
        'reading the departments'  | { it.departments(VIEWED) }
        'reading a department'     | { it.department(VIEWED, 3L) }
        'the pillar of a department' | { it.changeDepartment(VIEWED, 3L, null, PILLAR) }
        'setting up a team'        | { it.changeProfile(VIEWED, 1L, null, REQUESTED) }
    }

    def "the pillars are those of BBH followed by the further ones departments were given, each once"() {
        given:
        repository.findDepartments() >> [new AgileDepartment(3L, 'Zeta Platforms', 0L), new AgileDepartment(5L, PILLAR, 1L),
                                         new AgileDepartment(8L, null, 2L), new AgileDepartment(9L, 'alpha Labs', 0L),
                                         new AgileDepartment(11L, 'Zeta Platforms', 0L)]

        expect:
        service.pillars() == AgileReference.PILLARS + ['alpha Labs', 'Zeta Platforms']
    }

    def "the departments are listed by name with their pillar, the number of their products and the version of the pillar"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT
        repository.findDepartments() >> [new AgileDepartment(3L, PILLAR, 2L), new AgileDepartment(8L, null, 1L)]

        expect:
        service.departments(ADMINISTRATOR) == [new AgileDepartmentView(5L, 'AI Lab', null, 1, null),
                                               new AgileDepartmentView(3L, 'Custody', PILLAR, 2, 2L),
                                               new AgileDepartmentView(8L, 'treasury', null, 0, 1L)]
        service.department(ADMINISTRATOR, 3L) == new AgileDepartmentView(3L, 'Custody', PILLAR, 2, 2L)
    }

    def "an unknown department is not found"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT
        repository.findDepartments() >> []

        when:
        call(service)

        then:
        def e = thrown(NoSuchElementException)
        e.message == 'Department 99 does not exist'
        0 * repository.saveDepartment(_)

        where:
        call << [{ it.department(ADMINISTRATOR, 99L) }, { it.changeDepartment(ADMINISTRATOR, 99L, null, PILLAR) }]
    }

    def "the pillar #given of a department is stored as #pillar at the version #version it was read at"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT

        when:
        def view = service.changeDepartment(ADMINISTRATOR, departmentId, version, given)

        then:
        repository.findDepartments() >> [new AgileDepartment(3L, PILLAR, 2L)]
        1 * repository.saveDepartment(new AgileDepartment(departmentId, pillar, version)) >>
                new AgileDepartment(departmentId, pillar, saved)
        view == new AgileDepartmentView(departmentId, name, pillar, productCount, saved)

        where:
        departmentId | version | given                  || pillar                | saved | name      | productCount
        3L           | 2L      | ' Corporate Technology ' || 'Corporate Technology' | 3L   | 'Custody' | 2
        3L           | 2L      | ' '                    || null                  | 3L    | 'Custody' | 2
        5L           | null    | 'Other'                || 'Other'               | 0L    | 'AI Lab'  | 1
    }

    def "a change of the pillar #problem is not stored"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT

        when:
        service.changeDepartment(ADMINISTRATOR, 3L, version, pillar)

        then:
        repository.findDepartments() >> [new AgileDepartment(3L, PILLAR, 2L)]
        def e = thrown(failure)
        e.message == message
        0 * repository.saveDepartment(_)

        where:
        problem                    | version | pillar    || failure                 | message
        'read at an older version' | 1L      | 'Other'   || IllegalStateException   | STALE_VERSION
        'read before it was saved' | null    | 'Other'   || IllegalStateException   | STALE_VERSION
        'of 201 characters'        | 2L      | 'p' * 201 || InvalidRequestException | 'is too long: it may take at most 200 bytes'
    }

    def "the teams are listed by department and name with their profile, the pillar of the department and the status of today"() {
        given:
        repository.findProfiles() >> [PROFILE]
        repository.findDepartments() >> [new AgileDepartment(3L, PILLAR, 2L), new AgileDepartment(5L, null, 1L)]
        assessments.statusOfProducts(TODAY) >> [(1L): IN_PROGRESS, (3L): OVERDUE]
        roles.loadMatrix() >> PermissionMatrix.DEFAULT

        expect:
        service.applications(ADMINISTRATOR) == [
                new AgileApplicationView(2L, 'FUND', 'Fund Admin', null, 5L, 'AI Lab', null, AgileProfile.none(2L),
                        NOT_STARTED),
                new AgileApplicationView(3L, 'SWIFT', 'canary', null, 3L, 'Custody', PILLAR, AgileProfile.none(3L),
                        OVERDUE),
                new AgileApplicationView(1L, 'LEDGER', 'Ledger', 'APM-0001', 3L, 'Custody', PILLAR, PROFILE, IN_PROGRESS),
                new AgileApplicationView(4L, 'ARCH', 'Archive', null, null, null, null, AgileProfile.none(4L),
                        NOT_STARTED)]
    }

    def "the list names every team, but status and coach only of the products the person may view"() {
        given:
        repository.findProfiles() >> [PROFILE]
        repository.findDepartments() >> [new AgileDepartment(3L, PILLAR, 2L)]
        assessments.statusOfProducts(TODAY) >> [(1L): IN_PROGRESS, (3L): OVERDUE]
        roles.loadMatrix() >> PermissionMatrix.DEFAULT
        roles.findAssignmentsOf(OWNER.email()) >> [new RoleAssignment(11L, OWNER.email(), SYSTEM_OWNER, null, null, 1L,
                0L)]

        when:
        def listed = service.applications(OWNER)

        then:
        listed*.name() == ['Fund Admin', 'canary', 'Ledger', 'Archive']
        listed.find { it.productId() == 1L } ==
                new AgileApplicationView(1L, 'LEDGER', 'Ledger', 'APM-0001', 3L, 'Custody', PILLAR, PROFILE, IN_PROGRESS)
        listed.findAll { it.productId() != 1L }.every {
            it.status() == null && it.profile().coach() == null && it.profile().coachEmail() == null
        }

        when:
        def other = service.applications(STRANGER).find { it.productId() == 1L }

        then:
        other.status() == null
        other.profile() == new AgileProfile(1L, true, 'Ledger Squad', SCRUM, null, null, 4L, SAVED)
        other.name() == 'Ledger'
    }

    def "one team answers like its row of the list for the person who asks"() {
        given:
        repository.loadProfile(1L) >> Optional.of(PROFILE)
        repository.loadProfile(4L) >> Optional.empty()
        repository.loadDepartment(3L) >> Optional.of(new AgileDepartment(3L, PILLAR, 2L))
        assessments.statusOfProducts(TODAY) >> [(1L): IN_PROGRESS]
        roles.loadMatrix() >> PermissionMatrix.DEFAULT

        expect:
        service.application(ADMINISTRATOR, 1L) ==
                new AgileApplicationView(1L, 'LEDGER', 'Ledger', 'APM-0001', 3L, 'Custody', PILLAR, PROFILE, IN_PROGRESS)
        service.application(ADMINISTRATOR, 4L) ==
                new AgileApplicationView(4L, 'ARCH', 'Archive', null, null, null, null, AgileProfile.none(4L), NOT_STARTED)
        service.application(STRANGER, 1L) ==
                new AgileApplicationView(1L, 'LEDGER', 'Ledger', 'APM-0001', 3L, 'Custody', PILLAR,
                        new AgileProfile(1L, true, 'Ledger Squad', SCRUM, null, null, 4L, SAVED), null)
    }

    def "a team is set up or changed at the version #version it was read at, whatever product and version the request names"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT
        def changed = new AgileProfile(1L, true, 'Ledger Crew', KANBAN, 'Grace Hopper', 'grace@bbh.com', version, updatedAt)
        def saved = new AgileProfile(1L, true, 'Ledger Crew', KANBAN, 'Grace Hopper', 'grace@bbh.com', 5L, SAVED)

        when:
        def view = service.changeProfile(ADMINISTRATOR, 1L, version, REQUESTED)

        then:
        1 * repository.loadProfile(1L) >> stored
        1 * repository.loadDepartment(3L) >> Optional.empty()
        1 * repository.saveProfile(changed) >> saved
        view == new AgileApplicationView(1L, 'LEDGER', 'Ledger', 'APM-0001', 3L, 'Custody', null, saved, NOT_STARTED)

        where:
        version | stored               | updatedAt
        4L      | Optional.of(PROFILE) | SAVED
        null    | Optional.empty()     | null
    }

    def "a change of a team #problem is not stored"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT
        repository.loadProfile(1L) >> Optional.of(PROFILE)

        when:
        service.changeProfile(ADMINISTRATOR, productId, version, profile)

        then:
        def e = thrown(failure)
        e.message == message
        0 * repository.saveProfile(_)

        where:
        problem                    | productId | version | profile   || failure                 | message
        'read at an older version' | 1L        | 3L      | REQUESTED || IllegalStateException   | STALE_VERSION
        'of an unknown product'    | 99L       | null    | REQUESTED || NoSuchElementException  | 'Product 99 does not exist'
        'with a coach of no e-mail' | 1L       | 4L      | new AgileProfile(1L, true, null, null, null, 'grace', null, null) || InvalidRequestException | EmailAddress.MESSAGE
    }

    def "an unknown team is not found"() {
        when:
        service.application(STRANGER, 99L)

        then:
        def e = thrown(NoSuchElementException)
        e.message == 'Product 99 does not exist'
    }

    def "a failed validation names the field"() {
        given:
        roles.loadMatrix() >> PermissionMatrix.DEFAULT
        repository.loadSettings() >> Optional.of(STORED)

        when:
        service.changeSettings(ADMINISTRATOR, 3L, new AgileSettings.Change(80, 61, 3, 30, null, 'oneview', null))

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == [new FieldProblem('validityMonths', 'must be between 1 and 60'),
                         new FieldProblem('portalUrl', AgileSettings.PORTAL_URL_MESSAGE)]
    }

    private static ProductSummary product(long id, String code, String name, String apolloId, Long departmentId,
                                          String departmentName) {
        ProductSummary.builder().id(id).code(code).name(name).apolloId(apolloId).departmentId(departmentId)
                .departmentName(departmentName).build()
    }
}
