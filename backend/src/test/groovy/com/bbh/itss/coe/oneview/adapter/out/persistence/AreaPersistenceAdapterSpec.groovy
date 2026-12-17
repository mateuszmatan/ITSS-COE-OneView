package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings
import com.bbh.itss.coe.oneview.domain.agile.PermissionEntry
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment
import com.bbh.itss.coe.oneview.domain.catalog.Product
import com.bbh.itss.coe.oneview.domain.catalog.ServiceDraft
import com.bbh.itss.coe.oneview.domain.qa.QualityChart
import com.bbh.itss.coe.oneview.domain.qa.QualityDefaults
import com.bbh.itss.coe.oneview.domain.qa.QualityDepartment
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import spock.lang.Specification

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.SAFE
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.CONFIGURE
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REQUEST_ASSESSMENT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.DEPARTMENT_HEAD
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.EXECUTIVE
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_MEMBER
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_OWNER
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.AUTOMATION_COVERAGE
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.OPEN_DEFECTS
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.TEST_EXECUTION_TRENDS
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION
import static com.bbh.itss.coe.oneview.support.CatalogFixtures.details
import static com.bbh.itss.coe.oneview.support.Fixtures.settings
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:area-adapter;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa'])
@AutoConfigureTestDatabase(replace = NONE)
@Import([DepartmentPersistenceAdapter, ProductPersistenceAdapter, QualityPersistenceAdapter, AgilePersistenceAdapter,
        AgileAccessPersistenceAdapter, AgileAssessmentLookupAdapter])
class AreaPersistenceAdapterSpec extends Specification {

    static final LocalDate TODAY = LocalDate.parse('2026-11-23')
    static final String PILLAR = 'IT Shared Services'

    @Autowired
    ProductPersistenceAdapter products

    @Autowired
    QualityPersistenceAdapter quality

    @Autowired
    AgilePersistenceAdapter agile

    @Autowired
    AgileAccessPersistenceAdapter access

    @Autowired
    AgileAssessmentLookupAdapter assessments

    @Autowired
    TestEntityManager entities

    @Autowired
    JdbcTemplate jdbc

    long productId

    def setup() {
        productId = products.save(Product.create(details(code: 'LEDGER', name: 'Ledger'),
                [new ServiceDraft(null, 'api', null, settings())], products)).id()
    }

    def "the BBH targets are saved in the one row of their table and changed at the version they were read at"() {
        expect:
        quality.loadDefaults() == Optional.empty()

        when:
        def saved = quality.saveDefaults(QualityDefaults.INITIAL.change(null, new QualityTargets(75, 90, 2)))
        entities.clear()

        then:
        saved.version() == 0L
        saved.updatedAt() != null
        quality.loadDefaults().get() == saved
        jdbc.queryForMap('SELECT ID, COVERAGE_TARGET, PASS_RATE_TARGET, MAX_CRITICAL_DEFECTS FROM QA_SETTINGS') ==
                [ID: 1, COVERAGE_TARGET: 75, PASS_RATE_TARGET: 90, MAX_CRITICAL_DEFECTS: 2]

        when:
        def changed = quality.saveDefaults(saved.change(0L, QualityTargets.BBH))
        entities.clear()

        then:
        changed.version() == 1L
        quality.loadDefaults().get().targets() == QualityTargets.BBH

        when:
        quality.saveDefaults(new QualityDefaults(QualityTargets.BBH, 0L, saved.updatedAt()))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
    }

    def "an application's QM profile is stored under its product, read back unchanged and changed as the next version"() {
        given:
        def profile = QualityProfile.none(productId).change(null, new QualityProfile(productId, true, true, 'Anna',
                'bbh:ledger', 'LEDGER', 'https://grafana.bbh.com/d/qa', new QualityTargets(70, null, 1), null, null))

        expect:
        quality.loadProfile(productId) == Optional.empty()

        when:
        def saved = quality.saveProfile(profile)
        entities.clear()

        then:
        saved.version() == 0L
        quality.loadProfile(productId).get() == saved
        quality.findProfiles() == [saved]
        saved.targets() == new QualityTargets(70, null, 1)
        saved.visible()
        saved.setUp()
        jdbc.queryForMap('SELECT ENABLED, VISIBLE, QA_LEAD, PASS_RATE_TARGET FROM QA_APPLICATION WHERE PRODUCT_ID = ?',
                productId) == [ENABLED: 1, VISIBLE: 1, QA_LEAD: 'Anna', PASS_RATE_TARGET: null]

        when:
        def changed = quality.saveProfile(saved.change(0L, QualityProfile.none(productId)))
        entities.clear()

        then:
        changed.version() == 1L
        quality.loadProfile(productId).get() == changed
        !changed.enabled()
        changed.targets() == QualityTargets.NONE

        when:
        quality.saveProfile(saved)

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
    }

    def "an application hidden from QM Metrics is stored as not visible and shown again by the next change"() {
        when:
        def hidden = quality.saveProfile(QualityProfile.none(productId).change(null,
                new QualityProfile(productId, true, false, null, null, null, null, null, null, null)))
        entities.clear()

        then:
        !hidden.visible()
        !hidden.counted()
        quality.loadProfile(productId).get() == hidden
        jdbc.queryForMap('SELECT ENABLED, VISIBLE FROM QA_APPLICATION WHERE PRODUCT_ID = ?', productId) ==
                [ENABLED: 1, VISIBLE: 0]

        when:
        def shown = quality.saveProfile(hidden.change(0L,
                new QualityProfile(productId, true, true, null, null, null, null, null, null, null)))
        entities.clear()

        then:
        shown.counted()
        shown.version() == 1L
        quality.findProfiles() == [shown]
        jdbc.queryForObject('SELECT VISIBLE FROM QA_APPLICATION WHERE PRODUCT_ID = ?', Integer, productId) == 1
    }

    def "a QM profile written before applications could be hidden is visible"() {
        given:
        jdbc.update('INSERT INTO QA_APPLICATION (PRODUCT_ID, ENABLED, CREATED_AT, UPDATED_AT) ' +
                'VALUES (?, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)', productId)

        expect:
        quality.loadProfile(productId).get().visible()
        quality.loadProfile(productId).get().counted()
    }

    def "the line of business of a business service is stored under it and changed at the version it was read at"() {
        expect:
        quality.findDepartments() == []
        quality.loadDepartment(4L) == Optional.empty()

        when:
        def saved = quality.saveDepartment(QualityDepartment.none(4L).change(null, ' Investor Services '))
        def other = quality.saveDepartment(QualityDepartment.none(5L).change(null, 'Markets'))
        entities.clear()

        then:
        saved == new QualityDepartment(4L, 'Investor Services', 0L)
        quality.loadDepartment(4L).get() == saved
        quality.findDepartments().toSet() == [saved, other] as Set
        jdbc.queryForMap('SELECT DEPARTMENT_ID, LINE_OF_BUSINESS, VERSION FROM QA_DEPARTMENT WHERE DEPARTMENT_ID = 4') ==
                [DEPARTMENT_ID: 4, LINE_OF_BUSINESS: 'Investor Services', VERSION: 0]

        when:
        def cleared = quality.saveDepartment(saved.change(0L, null))
        entities.clear()

        then:
        cleared == new QualityDepartment(4L, null, 1L)
        quality.loadDepartment(4L).get() == cleared
        jdbc.queryForObject('SELECT COUNT(*) FROM QA_DEPARTMENT', Integer) == 2

        when:
        quality.saveDepartment(saved.change(0L, 'Markets'))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
    }

    def "a deleted business service takes its line of business with it"() {
        given:
        jdbc.update("INSERT INTO DSO_DEPARTMENT (NAME, CREATED_AT, UPDATED_AT) VALUES ('Treasury', CURRENT_TIMESTAMP, " +
                'CURRENT_TIMESTAMP)')
        def departmentId = jdbc.queryForObject("SELECT ID FROM DSO_DEPARTMENT WHERE NAME = 'Treasury'", Long)
        quality.saveDepartment(QualityDepartment.none(departmentId).change(null, 'Markets'))
        entities.clear()

        when:
        jdbc.update('DELETE FROM DSO_DEPARTMENT WHERE ID = ?', departmentId)

        then:
        quality.loadDepartment(departmentId) == Optional.empty()
        jdbc.queryForObject('SELECT COUNT(*) FROM QA_DEPARTMENT', Integer) == 0
    }

    def "the Grafana settings live in the row of the BBH targets and the panels in a row per chart"() {
        expect:
        quality.loadGrafana() == Optional.empty()

        when:
        def saved = quality.saveGrafana(QualityGrafana.NONE.change(null, 'https://grafana.bbh.com/d/qm/quality', 'apollo',
                [new QualityPanelMapping(OPEN_DEFECTS, 12, 'https://grafana.bbh.com/d/defects/all'),
                 new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, null)]))
        entities.clear()

        then:
        saved.version() == 0L
        saved.dashboardUrl() == 'https://grafana.bbh.com/d/qm/quality'
        saved.variable() == 'apollo'
        saved.panels()*.chart() == QualityChart.values().toList()
        saved.mappedPanels() == [new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, null),
                                 new QualityPanelMapping(OPEN_DEFECTS, 12, 'https://grafana.bbh.com/d/defects/all')]
        quality.loadGrafana().get() == saved
        jdbc.queryForMap('SELECT ID, DASHBOARD_URL, DASHBOARD_VARIABLE, COVERAGE_TARGET, PASS_RATE_TARGET, ' +
                'MAX_CRITICAL_DEFECTS FROM QA_SETTINGS') ==
                [ID             : 1, DASHBOARD_URL: 'https://grafana.bbh.com/d/qm/quality', DASHBOARD_VARIABLE: 'apollo',
                 COVERAGE_TARGET: 80, PASS_RATE_TARGET: 95, MAX_CRITICAL_DEFECTS: 0]
        jdbc.queryForList('SELECT CHART, PANEL_ID, DASHBOARD_URL FROM QA_PANEL ORDER BY CHART') == [
                [CHART: 'OPEN_DEFECTS', PANEL_ID: 12, DASHBOARD_URL: 'https://grafana.bbh.com/d/defects/all'],
                [CHART: 'TEST_EXECUTION_TRENDS', PANEL_ID: 2, DASHBOARD_URL: null]]
        quality.loadDefaults().get().targets() == QualityTargets.BBH
    }

    def "a change of the panels keeps the charts it does not name, replaces the ones it names and removes the emptied ones"() {
        given:
        def saved = quality.saveGrafana(QualityGrafana.NONE.change(null, 'https://grafana.bbh.com/d/qm/quality', null,
                [new QualityPanelMapping(OPEN_DEFECTS, 12, 'https://grafana.bbh.com/d/defects/all'),
                 new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, null),
                 new QualityPanelMapping(AUTOMATION_COVERAGE, 7, null)]))
        entities.clear()

        when:
        def changed = quality.saveGrafana(saved.change(0L, null, 'apollo_id',
                [new QualityPanelMapping(OPEN_DEFECTS, 14, null), QualityPanelMapping.unmapped(TEST_EXECUTION_TRENDS)]))
        entities.clear()

        then:
        changed.version() == 1L
        changed.dashboardUrl() == null
        changed.variable() == 'apollo_id'
        changed.mappedPanels() == [new QualityPanelMapping(AUTOMATION_COVERAGE, 7, null),
                                   new QualityPanelMapping(OPEN_DEFECTS, 14, null)]
        quality.loadGrafana().get() == changed
        jdbc.queryForList('SELECT CHART, PANEL_ID, DASHBOARD_URL, VERSION FROM QA_PANEL ORDER BY CHART') == [
                [CHART: 'AUTOMATION_COVERAGE', PANEL_ID: 7, DASHBOARD_URL: null, VERSION: 0],
                [CHART: 'OPEN_DEFECTS', PANEL_ID: 14, DASHBOARD_URL: null, VERSION: 1]]

        when:
        quality.saveGrafana(saved.change(0L, null, null, [QualityPanelMapping.unmapped(OPEN_DEFECTS)]))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
    }

    def "a change of the panels alone still moves the settings to the next version"() {
        given:
        def saved = quality.saveGrafana(QualityGrafana.NONE.change(null, null, null,
                [new QualityPanelMapping(OPEN_DEFECTS, 12, null)]))
        entities.clear()

        when:
        def changed = quality.saveGrafana(saved.change(0L, null, null, [new QualityPanelMapping(OPEN_DEFECTS, 13, null)]))
        entities.clear()

        then:
        changed.version() == 1L
        quality.loadGrafana().get().version() == 1L

        when:
        quality.saveGrafana(saved.change(0L, null, null, [new QualityPanelMapping(OPEN_DEFECTS, 99, null)]))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
        jdbc.queryForObject("SELECT PANEL_ID FROM QA_PANEL WHERE CHART = 'OPEN_DEFECTS'", Integer) == 13
    }

    def "the BBH targets and the Grafana settings share one row and one version"() {
        given:
        def defaults = quality.saveDefaults(QualityDefaults.INITIAL.change(null, new QualityTargets(75, 90, 2)))
        entities.clear()

        when:
        def grafana = quality.saveGrafana(quality.loadGrafana().get()
                .change(0L, 'https://grafana.bbh.com/d/qm/quality', null, []))
        entities.clear()

        then:
        grafana.version() == 1L
        quality.loadDefaults().get().targets() == new QualityTargets(75, 90, 2)
        quality.loadDefaults().get().version() == 1L
        jdbc.queryForObject('SELECT COUNT(*) FROM QA_SETTINGS', Integer) == 1

        when:
        quality.saveDefaults(defaults.change(0L, QualityTargets.BBH))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION

        when:
        def next = quality.saveDefaults(quality.loadDefaults().get().change(1L, QualityTargets.BBH))
        entities.clear()

        then:
        next.version() == 2L
        quality.loadGrafana().get().dashboardUrl() == 'https://grafana.bbh.com/d/qm/quality'
        quality.loadGrafana().get().version() == 2L
    }

    def "a team's agile profile is stored under its product with the e-mail of its coach, and a stale one is not written"() {
        given:
        def profile = AgileProfile.none(productId).change(null,
                new AgileProfile(productId, true, ' Ledger Squad ', SAFE, 'Ewa', ' ewa.coach@bbh.com ', null, null))

        expect:
        agile.loadProfile(productId) == Optional.empty()
        agile.findProfiles() == []

        when:
        def saved = agile.saveProfile(profile)
        entities.clear()

        then:
        saved.version() == 0L
        saved.setUp()
        saved.updatedAt() != null
        agile.loadProfile(productId).get() == saved
        agile.findProfiles() == [saved]
        jdbc.queryForMap('SELECT ENABLED, TEAM_NAME, FRAMEWORK, COACH, COACH_EMAIL FROM AGL_APPLICATION WHERE PRODUCT_ID = ?',
                productId) ==
                [ENABLED: 1, TEAM_NAME: 'Ledger Squad', FRAMEWORK: 'SAFE', COACH: 'Ewa', COACH_EMAIL: 'ewa.coach@bbh.com']

        when:
        def changed = agile.saveProfile(saved.change(0L, AgileProfile.none(productId)))
        entities.clear()

        then:
        changed.version() == 1L
        !changed.enabled()
        changed.setUp()
        changed.coachEmail() == null
        agile.loadProfile(productId).get() == changed

        when:
        agile.saveProfile(saved)

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION

        when:
        agile.saveProfile(AgileProfile.none(productId))

        then:
        def neverRead = thrown(IllegalStateException)
        neverRead.message == STALE_VERSION
    }

    def "the settings of Agile COE are saved in the one row of their table and changed at the version they were read at"() {
        expect:
        agile.loadSettings() == Optional.empty()

        when:
        def saved = agile.saveSettings(AgileSettings.INITIAL.change(null,
                new AgileSettings.Change(75, 12, 5, 21, 'coaches@bbh.com', 'https://oneview.bbh.com/', null)))
        entities.clear()

        then:
        saved == new AgileSettings(75, 12, 5, 21, 'coaches@bbh.com', 'https://oneview.bbh.com',
                AgileSettings.DEFAULT_INVITATION_TEXT, 0L)
        agile.loadSettings().get() == saved
        jdbc.queryForMap('SELECT ID, PARTICIPATION_THRESHOLD, VALIDITY_MONTHS, REMINDER_AFTER_DAYS, RESPONSE_DAYS, ' +
                'COACH_EMAIL, PORTAL_URL, INVITATION_TEXT, VERSION FROM AGL_SETTINGS') ==
                [ID             : 1, PARTICIPATION_THRESHOLD: 75, VALIDITY_MONTHS: 12, REMINDER_AFTER_DAYS: 5,
                 RESPONSE_DAYS  : 21, COACH_EMAIL: 'coaches@bbh.com', PORTAL_URL: 'https://oneview.bbh.com',
                 INVITATION_TEXT: AgileSettings.DEFAULT_INVITATION_TEXT, VERSION: 0]

        when:
        def changed = agile.saveSettings(saved.change(0L,
                new AgileSettings.Change(70, 6, 7, 14, null, null, 'Please respond.')))
        entities.clear()

        then:
        changed == new AgileSettings(70, 6, 7, 14, null, null, 'Please respond.', 1L)
        agile.loadSettings().get() == changed
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_SETTINGS', Integer) == 1

        when:
        agile.saveSettings(saved.change(0L, new AgileSettings.Change(80, 6, 7, 14, null, null, null)))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
        jdbc.queryForObject('SELECT PARTICIPATION_THRESHOLD FROM AGL_SETTINGS', Integer) == 70
    }

    def "the pillar of a department is stored under it and changed at the version it was read at"() {
        expect:
        agile.findDepartments() == []
        agile.loadDepartment(4L) == Optional.empty()

        when:
        def saved = agile.saveDepartment(AgileDepartment.none(4L).change(null, " $PILLAR "))
        def other = agile.saveDepartment(AgileDepartment.none(5L).change(null, 'Corporate Technology'))
        entities.clear()

        then:
        saved == new AgileDepartment(4L, PILLAR, 0L)
        agile.loadDepartment(4L).get() == saved
        agile.findDepartments().toSet() == [saved, other] as Set
        jdbc.queryForMap('SELECT DEPARTMENT_ID, PILLAR, VERSION FROM AGL_DEPARTMENT WHERE DEPARTMENT_ID = 4') ==
                [DEPARTMENT_ID: 4, PILLAR: PILLAR, VERSION: 0]

        when:
        def cleared = agile.saveDepartment(saved.change(0L, null))
        entities.clear()

        then:
        cleared == new AgileDepartment(4L, null, 1L)
        agile.loadDepartment(4L).get() == cleared
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_DEPARTMENT', Integer) == 2

        when:
        agile.saveDepartment(saved.change(0L, 'Other'))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
    }

    def "role assignments are stored with their scope, found by e-mail whatever its case and changed at the version they were read at"() {
        when:
        def everywhere = access.saveAssignment(RoleAssignment.create('Anna.Kowalska@BBH.com', AGILE_COACH, null, null, null))
        def ofPillar = access.saveAssignment(RoleAssignment.create('jan@bbh.com', EXECUTIVE, PILLAR, null, null))
        def ofDepartment = access.saveAssignment(RoleAssignment.create('anna.kowalska@bbh.com', DEPARTMENT_HEAD, null, 4L, null))
        def ofProduct = access.saveAssignment(RoleAssignment.create('jan@bbh.com', SYSTEM_OWNER, null, null, productId))
        entities.clear()

        then:
        everywhere == new RoleAssignment(everywhere.id(), 'anna.kowalska@bbh.com', AGILE_COACH, null, null, null, 0L)
        access.findAssignments().toSet() == [everywhere, ofPillar, ofDepartment, ofProduct] as Set
        access.findAssignmentsOf('ANNA.KOWALSKA@bbh.com') == [everywhere, ofDepartment]
        access.findAssignmentsOf('jan@bbh.com') == [ofPillar, ofProduct]
        access.findAssignmentsOf('nobody@bbh.com') == []
        access.loadAssignment(ofProduct.id()).get() == ofProduct
        access.loadAssignment(999_999L) == Optional.empty()
        jdbc.queryForMap('SELECT EMAIL, ROLE_NAME, PILLAR, DEPARTMENT_ID, PRODUCT_ID, VERSION FROM AGL_ROLE_ASSIGNMENT ' +
                'WHERE ID = ?', ofPillar.id()) ==
                [EMAIL: 'jan@bbh.com', ROLE_NAME: 'EXECUTIVE', PILLAR: PILLAR, DEPARTMENT_ID: null, PRODUCT_ID: null,
                 VERSION: 0]

        when:
        def changed = access.saveAssignment(ofPillar.change(0L, 'jan@bbh.com', DEPARTMENT_HEAD, null, 5L, null))
        entities.clear()

        then:
        changed == new RoleAssignment(ofPillar.id(), 'jan@bbh.com', DEPARTMENT_HEAD, null, 5L, null, 1L)
        access.loadAssignment(ofPillar.id()).get() == changed

        when:
        access.saveAssignment(ofPillar.change(0L, 'jan@bbh.com', TEAM_OWNER, null, null, null))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
        access.loadAssignment(ofPillar.id()).get() == changed

        when:
        access.deleteAssignment(everywhere.id())
        access.deleteAssignment(999_999L)
        entities.flush()
        entities.clear()

        then:
        access.findAssignmentsOf('anna.kowalska@bbh.com') == [ofDepartment]
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_ROLE_ASSIGNMENT', Integer) == 3
    }

    def "a role assignment is looked up by the stored lower-case address as it is, so the e-mail index serves it"() {
        given:
        def stored = access.saveAssignment(RoleAssignment.create('Anna.Kowalska@BBH.com', AGILE_COACH, null, null, null))
        jdbc.update("""INSERT INTO AGL_ROLE_ASSIGNMENT (EMAIL, ROLE_NAME, CREATED_AT, UPDATED_AT)
                VALUES ('ANNA.KOWALSKA@BBH.COM', 'EXECUTIVE', SYSDATE, SYSDATE)""")
        entities.clear()

        expect:
        access.findAssignmentsOf(' ANNA.Kowalska@bbh.com ') == [stored]
        access.findAssignmentsOf(null) == []
    }

    def "the same person gets the same role in the same scope only once, also without a scope"() {
        given:
        access.saveAssignment(RoleAssignment.create('anna@bbh.com', role, pillar, departmentId, product ? productId : null))
        access.saveAssignment(RoleAssignment.create('anna@bbh.com', role, null, departmentId == null ? 4L : null,
                null))

        when:
        access.saveAssignment(RoleAssignment.create('Anna@BBH.com', role, pillar, departmentId, product ? productId : null))

        then:
        thrown(DataIntegrityViolationException)

        where:
        role            | pillar | departmentId | product
        AGILE_COACH     | null   | null         | false
        EXECUTIVE       | PILLAR | null         | false
        DEPARTMENT_HEAD | null   | 4L           | false
        SYSTEM_OWNER    | null   | null         | true
    }

    def "a change of an assignment that was removed in the meantime is refused as stale"() {
        given:
        def assignment = access.saveAssignment(RoleAssignment.create('anna@bbh.com', AGILE_COACH, null, null, null))
        access.deleteAssignment(assignment.id())
        entities.flush()
        entities.clear()

        when:
        access.saveAssignment(assignment.change(0L, 'anna@bbh.com', EXECUTIVE, null, null, null))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
    }

    def "the permissions of the roles are the default ones until changed, and only what differs from the default is stored"() {
        expect:
        access.loadMatrix() == PermissionMatrix.DEFAULT

        when:
        def saved = access.saveMatrix(PermissionMatrix.DEFAULT.change([
                new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true),
                new PermissionEntry(EXECUTIVE, REQUEST_ASSESSMENT, false),
                new PermissionEntry(TEAM_OWNER, VIEW_PRODUCT, true)]))
        entities.clear()

        then:
        saved.allows(TEAM_MEMBER, VIEW_RESULTS)
        !saved.allows(EXECUTIVE, REQUEST_ASSESSMENT)
        access.loadMatrix() == saved
        jdbc.queryForList('SELECT ROLE_NAME, PERMISSION, ALLOWED FROM AGL_ROLE_PERMISSION ORDER BY ROLE_NAME') == [
                [ROLE_NAME: 'EXECUTIVE', PERMISSION: 'REQUEST_ASSESSMENT', ALLOWED: 0],
                [ROLE_NAME: 'TEAM_MEMBER', PERMISSION: 'VIEW_RESULTS', ALLOWED: 1]]

        when: 'one override goes back to the default and another one is added'
        def changed = access.saveMatrix(saved.change([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, false),
                                                      new PermissionEntry(AGILE_COACH, CONFIGURE, true)]))
        entities.clear()

        then:
        changed.overrides() == [new PermissionEntry(EXECUTIVE, REQUEST_ASSESSMENT, false),
                                new PermissionEntry(AGILE_COACH, CONFIGURE, true)]
        access.loadMatrix() == changed
        jdbc.queryForList('SELECT ROLE_NAME, PERMISSION, ALLOWED FROM AGL_ROLE_PERMISSION ORDER BY ROLE_NAME') == [
                [ROLE_NAME: 'AGILE_COACH', PERMISSION: 'CONFIGURE', ALLOWED: 1],
                [ROLE_NAME: 'EXECUTIVE', PERMISSION: 'REQUEST_ASSESSMENT', ALLOWED: 0]]

        when:
        def restored = access.saveMatrix(PermissionMatrix.DEFAULT)
        entities.clear()

        then:
        restored == PermissionMatrix.DEFAULT
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_ROLE_PERMISSION', Integer) == 0
    }

    def "a stored permission that only repeats the default is turned into an override or removed by the next save"() {
        given:
        jdbc.update("INSERT INTO AGL_ROLE_PERMISSION (ROLE_NAME, PERMISSION, ALLOWED) VALUES ('TEAM_MEMBER', 'VIEW_PRODUCT', 1)")
        jdbc.update("INSERT INTO AGL_ROLE_PERMISSION (ROLE_NAME, PERMISSION, ALLOWED) VALUES ('TEAM_OWNER', 'CONFIGURE', 0)")

        expect:
        access.loadMatrix() == PermissionMatrix.DEFAULT

        when:
        def saved = access.saveMatrix(access.loadMatrix().change([new PermissionEntry(TEAM_MEMBER, VIEW_PRODUCT, false)]))
        entities.clear()

        then:
        !saved.allows(TEAM_MEMBER, VIEW_PRODUCT)
        jdbc.queryForList('SELECT ROLE_NAME, PERMISSION, ALLOWED FROM AGL_ROLE_PERMISSION') ==
                [[ROLE_NAME: 'TEAM_MEMBER', PERMISSION: 'VIEW_PRODUCT', ALLOWED: 0]]
    }

    def "until assessments are stored no product has a status of its own and nobody takes part in one"() {
        expect:
        assessments.statusOfProducts(TODAY) == [:]
        assessments.participatedProducts('anna.kowalska@bbh.com') == [] as Set
    }

    def "a deleted department takes its pillar and the roles for it with it"() {
        given:
        jdbc.update("INSERT INTO DSO_DEPARTMENT (NAME, CREATED_AT, UPDATED_AT) VALUES ('Treasury', CURRENT_TIMESTAMP, " +
                'CURRENT_TIMESTAMP)')
        def departmentId = jdbc.queryForObject("SELECT ID FROM DSO_DEPARTMENT WHERE NAME = 'Treasury'", Long)
        agile.saveDepartment(AgileDepartment.none(departmentId).change(null, PILLAR))
        access.saveAssignment(RoleAssignment.create('anna@bbh.com', DEPARTMENT_HEAD, null, departmentId, null))
        def kept = access.saveAssignment(RoleAssignment.create('anna@bbh.com', EXECUTIVE, PILLAR, null, null))
        entities.clear()

        when:
        jdbc.update('DELETE FROM DSO_DEPARTMENT WHERE ID = ?', departmentId)

        then:
        agile.loadDepartment(departmentId) == Optional.empty()
        access.findAssignments() == [kept]
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_DEPARTMENT', Integer) == 0
    }

    def "a deleted product takes its QM and agile data with it"() {
        given:
        quality.saveProfile(QualityProfile.none(productId).change(null, QualityProfile.none(productId)))
        agile.saveProfile(AgileProfile.none(productId).change(null, AgileProfile.none(productId)))
        access.saveAssignment(RoleAssignment.create('anna@bbh.com', SYSTEM_OWNER, null, null, productId))
        entities.flush()
        entities.clear()

        when:
        jdbc.update('DELETE FROM DSO_SERVICE WHERE PRODUCT_ID = ?', productId)
        jdbc.update('DELETE FROM DSO_PRODUCT WHERE ID = ?', productId)

        then:
        ['QA_APPLICATION', 'AGL_APPLICATION', 'AGL_ROLE_ASSIGNMENT'].every {
            jdbc.queryForObject("SELECT COUNT(*) FROM $it WHERE PRODUCT_ID = ?".toString(), Integer, productId) == 0
        }
        agile.loadProfile(productId) == Optional.empty()
        access.findAssignments() == []
    }
}
