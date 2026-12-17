package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.in.AgileExecutiveDashboardView
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileDashboardRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory
import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile
import com.bbh.itss.coe.oneview.domain.agile.AgileTotals
import com.bbh.itss.coe.oneview.domain.agile.AssessmentPeriod
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStage
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus
import com.bbh.itss.coe.oneview.domain.agile.CategorySnapshot
import com.bbh.itss.coe.oneview.domain.agile.DashboardFilter
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.Participation
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.catalog.Department
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.SCRUM
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REQUEST_ASSESSMENT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_DEPARTMENT_DASHBOARD
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_REPORTS
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.DEPARTMENT_HEAD
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.EXECUTIVE
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REQUESTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.OVERDUE
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.READY_FOR_REVIEW

class AgileDashboardServiceSpec extends Specification {

    static final Instant NOW = Instant.parse('2026-12-16T10:00:00Z')
    static final LocalDate TODAY = LocalDate.parse('2026-12-16')
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer CFO = viewer('cfo@bbh.com')
    static final Viewer PILLAR_MANAGER = viewer('pillar@bbh.com')
    static final Viewer COACH = viewer('coach@bbh.com')
    static final Viewer HEAD = viewer('head@bbh.com')
    static final Viewer OWNER = viewer('owner@bbh.com')
    static final Viewer STRANGER = viewer('stranger@bbh.com')
    static final List<Department> DEPARTMENTS = [new Department(3L, 'Custody', 0L),
                                                 new Department(5L, 'Fund Services', 0L),
                                                 new Department(7L, 'Treasury', 0L),
                                                 new Department(9L, 'archive', 0L),
                                                 new Department(11L, 'Corporate IT', 0L)]
    static final List<AgileDepartment> PILLARS = [new AgileDepartment(3L, 'IT Shared Services', 1L),
                                                  new AgileDepartment(5L, 'Fund Services & ETF', 1L),
                                                  new AgileDepartment(7L, 'Treasury Platforms', 1L),
                                                  new AgileDepartment(11L, 'Corporate Technology', 1L)]
    static final ProductSummary LEDGER = product(1L, 'Ledger', 3L, 'APM-0001')
    static final ProductSummary PAYMENTS = product(2L, 'payments', 3L, null)
    static final ProductSummary REPORTING = product(3L, 'Reporting', 3L, null)
    static final ProductSummary FUNDS = product(4L, 'Fund Admin', 5L, null)
    static final ProductSummary TREASURY = product(5L, 'Treasury Hub', 7L, null)
    static final ProductSummary SANDBOX = product(6L, 'Sandbox', null, null)
    static final ProductSummary ARCHIVE = product(7L, 'Archive tool', 9L, null)
    static final List<AgileProfile> PROFILES = [profile(1L, true, 'Ledger Squad'), profile(2L, true, null),
                                                profile(3L, false, 'Reporting Team'), profile(4L, true, null),
                                                profile(5L, true, null), profile(6L, true, null)]
    static final AgileCategory DELIVERY = new AgileCategory(101L, 'VD', 'Value Delivery', null, 1, true, 0L)
    static final AgileCategory TEAM = new AgileCategory(102L, 'TE', 'Team Empowerment', null, 2, true, 0L)
    static final AgileCategory OLD = new AgileCategory(103L, 'OL', 'Old category', null, 3, false, 0L)
    static final List<RoleAssignment> ASSIGNMENTS = [
            new RoleAssignment(1L, CFO.email(), EXECUTIVE, null, null, null, 0L),
            new RoleAssignment(2L, PILLAR_MANAGER.email(), EXECUTIVE, 'Fund Services & ETF', null, null, 0L),
            new RoleAssignment(3L, COACH.email(), AGILE_COACH, null, 3L, null, 0L),
            new RoleAssignment(4L, HEAD.email(), DEPARTMENT_HEAD, null, 3L, null, 0L),
            new RoleAssignment(5L, OWNER.email(), SYSTEM_OWNER, null, null, 1L, 0L)]

    List<MaturityAssessment> assessments = [
            assessment(11L, LEDGER, '2025-10-01', COMPLETED, completedAt: '2025-11-15T16:00:00Z',
                    validUntil: '2026-05-15', overall: 2.0d, categories: [101L: 2.5d, 102L: 1.5d, 103L: 4.0d]),
            assessment(12L, LEDGER, '2026-11-02', IN_PROGRESS, dueOn: '2026-12-20'),
            assessment(21L, PAYMENTS, '2026-04-01', COMPLETED, completedAt: '2026-06-20T08:00:00Z',
                    validUntil: '2026-12-20', overall: 3.0d, categories: [101L: 3.0d, 102L: 3.0d]),
            assessment(31L, REPORTING, '2026-03-01', COMPLETED, completedAt: '2026-04-01T08:00:00Z',
                    validUntil: '2026-10-01', overall: 4.0d, categories: [101L: 4.0d, 102L: 4.0d]),
            assessment(41L, FUNDS, '2026-09-01', REPORT_REQUESTED, overall: 1.0d,
                    categories: [101L: 1.0d, 102L: null]),
            assessment(50L, TREASURY, '2026-11-01', CANCELLED),
            assessment(51L, TREASURY, '2026-12-01', REQUESTED),
            assessment(61L, SANDBOX, '2026-07-01', IN_PROGRESS, dueOn: '2026-08-01')]
    Map<Long, Participation> participation = [12L: new Participation(10, 8), 21L: new Participation(5, 5),
                                              31L: new Participation(9, 9), 41L: new Participation(8, 6),
                                              61L: new Participation(4, 1), 11L: new Participation(7, 7)]

    List<ProductSummary> catalogue = [LEDGER, PAYMENTS, REPORTING, FUNDS, TREASURY, SANDBOX, ARCHIVE]
    AgileDashboardRepositoryPort dashboards = Stub() {
        findAssessmentsNotCancelled() >> { assessments.findAll { it.stage() != CANCELLED } }
        findParticipation() >> { participation }
    }
    AgileModelRepositoryPort model = Stub() {
        findCategories() >> [OLD, TEAM, DELIVERY]
    }
    AgileRepositoryPort repository = Stub() {
        findProfiles() >> PROFILES
        findDepartments() >> PILLARS
        loadDepartment(_) >> { long id -> Optional.ofNullable(PILLARS.find { it.departmentId() == id }) }
    }
    AgileAccessRepositoryPort roles = Stub() {
        findAssignmentsOf(_) >> { String email -> ASSIGNMENTS.findAll { it.heldBy(email) } }
        loadMatrix() >> PermissionMatrix.DEFAULT
    }
    AssessmentLookupPort lookup = Stub() {
        participatedProducts(_) >> ([] as Set)
    }
    ProductRepositoryPort products = Stub() {
        summaries() >> { catalogue }
    }
    DepartmentRepositoryPort departments = Stub() {
        findAll() >> DEPARTMENTS
        load(_) >> { long id -> Optional.ofNullable(DEPARTMENTS.find { it.id() == id }) }
    }
    def service = new AgileDashboardService(dashboards, model, repository, roles, lookup, products, departments,
            Clock.fixed(NOW, ZoneOffset.UTC))

    def "the executive dashboard sums the products that take part in every department, by status group"() {
        when:
        def dashboard = service.executive(ADMINISTRATOR, DashboardFilter.ALL)

        then:
        dashboard.period() == AssessmentPeriod.LATEST
        dashboard.periods()*.key() == ['LATEST', '2026-H2', '2026-H1', '2025-H2']
        dashboard.pillars() == ['IT Shared Services', 'Fund Services & ETF', 'Corporate Technology',
                                'Treasury Platforms']
        with(dashboard.totals()) {
            products() == 5
            requested() == 1
            inProgress() == 2
            completed() == 1
            overdue() == 1
            notStarted() == 0
            averageMaturity() == 2.0d
            maturityLabel() == 'Defined'
            participation() == new Participation(27, 20)
            participationRate() == 74.1d
        }
        dashboard.statusDistribution().collectEntries { [(it.status().name()): it.products()] } ==
                [NOT_STARTED: 0, REQUESTED: 1, IN_PROGRESS: 0, READY_FOR_REVIEW: 1, REPORT_REQUESTED: 1,
                 UNDER_REVIEW: 0, COMPLETED: 1, OVERDUE: 1]
    }

    def "the executive dashboard counts the products with a result by their maturity level"() {
        when:
        def distribution = service.executive(ADMINISTRATOR, DashboardFilter.ALL).maturityDistribution()

        then:
        distribution.collect { [it.level(), it.label(), it.products()] } ==
                [[0, 'Non-existent', 0], [1, 'Just started', 1], [2, 'Defined', 1], [3, 'Maturing', 1],
                 [4, 'Seasoned', 0]]
    }

    def "the dashboards and the summary say whether they count a product of the sample data"() {
        given:
        catalogue[3] = new ProductSummary(4L, 'sample-fund-admin', 'Sample Fund Admin', null, null, 5L,
                'Fund Services', null, null)

        expect:
        service.executive(ADMINISTRATOR, DashboardFilter.ALL).sample()
        service.department(ADMINISTRATOR, 5L, DashboardFilter.ALL).sample()
        !service.department(ADMINISTRATOR, 3L, DashboardFilter.ALL).sample()
        service.summary(ADMINISTRATOR, null, null).sample()
        !service.summary(ADMINISTRATOR, 3L, null).sample()
        service.summary(ADMINISTRATOR, null, 4L).sample()
    }

    def "no dashboard is marked as sample data while it counts no sample product"() {
        expect:
        !service.executive(ADMINISTRATOR, DashboardFilter.ALL).sample()
        !service.department(ADMINISTRATOR, 5L, DashboardFilter.ALL).sample()
        !service.summary(ADMINISTRATOR, null, null).sample()
    }

    def "the categories are the active ones with the mean of the snapshots of the products counted"() {
        when:
        def categories = service.executive(ADMINISTRATOR, DashboardFilter.ALL).categories()

        then:
        categories*.category() == [DELIVERY, TEAM]
        Math.abs(categories[0].average() - 13d / 6) < 1e-9
        categories[1].average() == 2.25d
        categories*.comparison() == [null, null]
    }

    def "every department the person sees is a row by name, products without a department come last"() {
        when:
        def dashboard = service.executive(ADMINISTRATOR, DashboardFilter.ALL)

        then:
        dashboard.departments().collect { [it.departmentId(), it.name(), it.pillar(), it.totals().products()] } == [
                [9L, 'archive', null, 0], [11L, 'Corporate IT', 'Corporate Technology', 0],
                [3L, 'Custody', 'IT Shared Services', 2], [5L, 'Fund Services', 'Fund Services & ETF', 1],
                [7L, 'Treasury', 'Treasury Platforms', 1], [null, 'No department', null, 1]]
        with(dashboard.departments()[2].totals()) {
            inProgress() == 1
            completed() == 1
            averageMaturity() == 2.5d
            participationRate() == 86.7d
        }
        dashboard.departments()[0].totals() == AgileTotals.of([])
        dashboard.maturityByDepartment().collect { [it.departmentId(), it.totals().averageMaturity()] } ==
                [[3L, 2.5d], [5L, 1.0d], [7L, null], [null, null]]
    }

    def "the completion trend counts the requests and completions of the last twelve months"() {
        when:
        def trend = service.executive(ADMINISTRATOR, DashboardFilter.ALL).completionTrend()

        then:
        trend.size() == 12
        trend.first().month().toString() == '2026-01'
        trend.last().month().toString() == '2026-12'
        trend.collectEntries { [(it.month().toString()): [it.requested(), it.completed()]] }.findAll {
            it.value != [0, 0]
        } == ['2026-04': [1, 0], '2026-06': [0, 1], '2026-07': [1, 0], '2026-09': [1, 0], '2026-11': [1, 0],
              '2026-12': [1, 0]]
    }

    def "a pillar narrows the departments and leaves out the products without a department"() {
        when:
        def dashboard = service.executive(ADMINISTRATOR, new DashboardFilter('IT Shared Services', null, null))

        then:
        dashboard.departments()*.name() == ['Custody']
        dashboard.maturityByDepartment()*.name() == ['Custody']
        dashboard.totals().products() == 2
        dashboard.totals().averageMaturity() == 2.5d
        dashboard.categories()*.average() == [2.75d, 2.25d]
        dashboard.pillars().size() == 4
        dashboard.periods()*.key() == ['LATEST', '2026-H2', '2026-H1', '2025-H2']
        service.executive(ADMINISTRATOR, new DashboardFilter('Unknown pillar', null, null)).departments() == []
    }

    def "the status filters the products before anything is summed"() {
        when:
        def dashboard = service.executive(ADMINISTRATOR, new DashboardFilter(null, null, AssessmentStatus.COMPLETED))

        then:
        dashboard.totals().products() == 1
        dashboard.totals().completed() == 1
        dashboard.totals().averageMaturity() == 3.0d
        dashboard.totals().participationRate() == 100.0d
        dashboard.statusDistribution().findAll { it.products() > 0 }*.status() == [AssessmentStatus.COMPLETED]
        dashboard.categories()*.average() == [3.0d, 3.0d]
        dashboard.departments()*.name() == ['archive', 'Corporate IT', 'Custody', 'Fund Services', 'Treasury']
        dashboard.departments()*.totals()*.products() == [0, 0, 1, 0, 0]
        dashboard.maturityByDepartment()*.name() == ['Custody']
        dashboard.completionTrend().findAll { it.requested() + it.completed() > 0 }
                .collect { [it.month().toString(), it.requested(), it.completed()] } ==
                [['2026-04', 1, 0], ['2026-06', 0, 1]]
    }

    def "with a half-year each product counts with its newest assessment requested in it"() {
        when:
        def first = service.executive(ADMINISTRATOR, new DashboardFilter(null, AssessmentPeriod.of('2026-H1'), null))
        def earlier = service.executive(ADMINISTRATOR,
                new DashboardFilter(null, AssessmentPeriod.of('2025-H2'), null))

        then:
        first.period().key() == '2026-H1'
        first.totals() == new AgileTotals(5, 0, 0, 1, 0, 4, 3.0d, new Participation(5, 5))
        earlier.totals() == new AgileTotals(5, 0, 0, 1, 0, 4, 2.0d, new Participation(7, 7))
        earlier.totals().maturityLabel() == 'Defined'
    }

    def "an executive of a pillar sees the departments of the pillar only"() {
        when:
        def dashboard = service.executive(PILLAR_MANAGER, DashboardFilter.ALL)

        then:
        dashboard.departments()*.name() == ['Fund Services']
        dashboard.pillars() == ['Fund Services & ETF']
        dashboard.periods()*.key() == ['LATEST', '2026-H2']
        dashboard.totals().products() == 1
        dashboard.totals().averageMaturity() == 1.0d
        dashboard.categories()*.average() == [1.0d, null]
    }

    def "an agile coach of a department sees that department, an executive for everywhere sees everything"() {
        expect:
        service.executive(COACH, DashboardFilter.ALL).departments()*.name() == ['Custody']
        service.executive(CFO, DashboardFilter.ALL).departments()*.name() ==
                ['archive', 'Corporate IT', 'Custody', 'Fund Services', 'Treasury', 'No department']
        service.executive(CFO, DashboardFilter.ALL).totals().products() == 5
    }

    def "a person without the executive dashboard is refused: #viewer.email()"() {
        when:
        service.executive(viewer, DashboardFilter.ALL)

        then:
        def refused = thrown(AccessDeniedException)
        refused.message == 'You need the permission View executive dashboard.'

        where:
        viewer << [HEAD, OWNER, STRANGER]
    }

    def "the department dashboard lists the products that take part by name with their standing and permissions"() {
        when:
        def dashboard = service.department(ADMINISTRATOR, 3L, DashboardFilter.ALL)

        then:
        dashboard.department().departmentId() == 3L
        dashboard.department().name() == 'Custody'
        dashboard.department().pillar() == 'IT Shared Services'
        dashboard.period() == AssessmentPeriod.LATEST
        dashboard.periods()*.key() == ['LATEST', '2026-H2', '2026-H1', '2025-H2']
        dashboard.products()*.name() == ['Ledger', 'payments']
        with(dashboard.products()[0]) {
            productId() == 1L
            code() == 'LEDGER'
            apolloId() == 'APM-0001'
            teamName() == 'Ledger Squad'
            standing().status() == READY_FOR_REVIEW
            standing().assessmentId() == 12L
            standing().participation() == new Participation(10, 8)
            standing().maturity() == 2.0d
            !standing().preliminary()
            standing().lastAssessmentOn() == LocalDate.parse('2025-11-15')
            standing().nextAssessmentDueOn() == LocalDate.parse('2026-05-15')
            permissions().size() == 13
        }
        with(dashboard.products()[1]) {
            teamName() == null
            standing().status() == AssessmentStatus.COMPLETED
            standing().maturity() == 3.0d
            standing().lastAssessmentOn() == LocalDate.parse('2026-06-20')
            standing().nextAssessmentDueOn() == LocalDate.parse('2026-12-20')
        }
        dashboard.totals() == new AgileTotals(2, 0, 1, 1, 0, 0, 2.5d, new Participation(15, 13))
        dashboard.statusDistribution().findAll { it.products() > 0 }*.status() ==
                [READY_FOR_REVIEW, AssessmentStatus.COMPLETED]
        dashboard.permissions().size() == 13
    }

    def "the categories of a department are compared with every product of BBH that takes part"() {
        when:
        def categories = service.department(HEAD, 3L, DashboardFilter.ALL).categories()

        then:
        categories*.category() == [DELIVERY, TEAM]
        categories[0].average() == 2.75d
        Math.abs(categories[0].comparison() - 13d / 6) < 1e-9
        categories[1].average() == 2.25d
        categories[1].comparison() == 2.25d
    }

    def "the period and the status filter the department and the comparison alike"() {
        when:
        def ready = service.department(ADMINISTRATOR, 3L, new DashboardFilter(null, null, READY_FOR_REVIEW))
        def first = service.department(ADMINISTRATOR, 3L,
                new DashboardFilter(null, AssessmentPeriod.of('2026-H1'), null))

        then:
        ready.products()*.name() == ['Ledger']
        ready.totals().products() == 1
        ready.categories()*.average() == [2.5d, 1.5d]
        ready.categories()*.comparison() == [2.5d, 1.5d]
        first.products().collect { [it.name(), it.standing().status(), it.standing().maturity()] } ==
                [['Ledger', NOT_STARTED, null], ['payments', AssessmentStatus.COMPLETED, 3.0d]]
        first.categories()*.comparison() == [3.0d, 3.0d]
    }

    def "a department head reads the dashboard of the department and may request assessments there"() {
        when:
        def dashboard = service.department(HEAD, 3L, DashboardFilter.ALL)

        then:
        dashboard.permissions() == [VIEW_DEPARTMENT_DASHBOARD, VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS,
                                    REQUEST_ASSESSMENT] as Set
        dashboard.products()*.permissions().every {
            it == [VIEW_DEPARTMENT_DASHBOARD, VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS, REQUEST_ASSESSMENT] as Set
        }
    }

    def "a department dashboard needs the permission for the department: #viewer.email() in #departmentId"() {
        when:
        service.department(viewer, departmentId, DashboardFilter.ALL)

        then:
        def refused = thrown(AccessDeniedException)
        refused.message == 'You do not have access to this department. You need the permission View department ' +
                'dashboard.'

        where:
        viewer         | departmentId
        HEAD           | 5L
        COACH          | 7L
        PILLAR_MANAGER | 3L
        OWNER          | 3L
        STRANGER       | 3L
    }

    def "an executive of a pillar opens a department of the pillar"() {
        expect:
        service.department(PILLAR_MANAGER, 5L, DashboardFilter.ALL).products()*.name() == ['Fund Admin']
    }

    def "an unknown department is not found, also for a person without permissions"() {
        when:
        service.department(STRANGER, 99L, DashboardFilter.ALL)

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == 'Department 99 does not exist'
    }

    def "the summary of the landing page counts the products that take part and those that do not"() {
        expect:
        with(service.summary(ADMINISTRATOR, departmentId, productId)) {
            totals().products() == taking
            notTakingPart() == outside
            totals().inProgress() == running
            totals().completed() == done
            totals().overdue() == late
            totals().averageMaturity() == average
        }

        where:
        departmentId | productId || taking | outside | running | done | late | average
        null         | null      || 5      | 2       | 2       | 1    | 1    | 2.0d
        3L           | null      || 2      | 1       | 1       | 1    | 0    | 2.5d
        9L           | null      || 0      | 1       | 0       | 0    | 0    | null
        11L          | null      || 0      | 0       | 0       | 0    | 0    | null
        null         | 1L        || 1      | 0       | 1       | 0    | 0    | 2.0d
        5L           | 3L        || 0      | 1       | 0       | 0    | 0    | null
        null         | 6L        || 1      | 0       | 0       | 0    | 1    | null
    }

    def "the summary counts only the products the person may view: #viewer.email() in #departmentId"() {
        expect:
        with(service.summary(viewer, departmentId, null)) {
            totals().products() == taking
            notTakingPart() == outside
        }

        where:
        viewer   | departmentId || taking | outside
        OWNER    | null         || 1      | 0
        HEAD     | null         || 2      | 1
        HEAD     | 3L           || 2      | 1
        OWNER    | 3L           || 1      | 0
        STRANGER | null         || 0      | 0
    }

    def "the summary averages only the products whose results the person may view: #viewer.email() in #departmentId"() {
        given:
        AssessmentLookupPort answered = Stub() {
            participatedProducts(_) >> { String email -> email == OWNER.email() ? [2L] as Set : [1L, 2L] as Set }
        }
        def summaries = new AgileDashboardService(dashboards, model, repository, roles, answered, products,
                departments, Clock.fixed(NOW, ZoneOffset.UTC))

        expect:
        with(summaries.summary(viewer, departmentId, productId).totals()) {
            products() == taking
            averageMaturity() == average
            maturityLabel() == label
        }

        where:
        viewer   | departmentId | productId || taking | average | label
        STRANGER | null         | null      || 2      | null    | null
        STRANGER | null         | 2L        || 1      | null    | null
        STRANGER | 3L           | null      || 2      | null    | null
        OWNER    | 3L           | null      || 2      | 2.0d    | 'Defined'
        OWNER    | null         | 2L        || 1      | null    | null
        CFO      | null         | 2L        || 1      | 3.0d    | 'Maturing'
    }

    def "the summary of a product or department outside the scope of the person is refused without its name"() {
        when:
        service.summary(OWNER, null, 4L)

        then:
        def product = thrown(AccessDeniedException)
        product.message == 'You do not have access to this product. You need the permission View product.'

        when:
        service.summary(HEAD, 5L, null)

        then:
        def department = thrown(AccessDeniedException)
        department.message == 'You do not have access to this department. You need the permission View department ' +
                'dashboard.'
    }

    def "the summary of an unknown department or product is not found"() {
        when:
        service.summary(STRANGER, departmentId, productId)

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == message

        where:
        departmentId | productId || message
        99L          | null      || 'Department 99 does not exist'
        null         | 98L       || 'Product 98 does not exist'
    }

    def "a portfolio of a few hundred products is read once per kind of data and summed correctly"() {
        given:
        def big = portfolio(300)
        AgileDashboardRepositoryPort counted = Mock()
        ProductRepositoryPort catalog = Mock()
        AgileRepositoryPort agile = Mock()
        AgileModelRepositoryPort questionnaire = Mock()
        DepartmentRepositoryPort catalogDepartments = Mock()
        def wide = new AgileDashboardService(counted, questionnaire, agile, roles, lookup, catalog,
                catalogDepartments, Clock.fixed(NOW, ZoneOffset.UTC))

        when:
        AgileExecutiveDashboardView dashboard = wide.executive(ADMINISTRATOR, DashboardFilter.ALL)

        then:
        1 * catalog.summaries() >> big.products
        1 * agile.findProfiles() >> big.profiles
        1 * agile.findDepartments() >> PILLARS
        1 * catalogDepartments.findAll() >> DEPARTMENTS
        1 * counted.findAssessmentsNotCancelled() >> big.assessments
        1 * counted.findParticipation() >> big.participation
        1 * questionnaire.findCategories() >> [DELIVERY, TEAM]
        0 * catalog._
        0 * agile._
        0 * counted._
        0 * questionnaire._
        0 * catalogDepartments._
        dashboard.totals().products() == 250
        dashboard.totals().completed() == 100
        dashboard.totals().inProgress() == 100
        dashboard.totals().notStarted() == 50
        dashboard.totals().averageMaturity() == 2.5d
        dashboard.totals().participation() == new Participation(1000, 700)
        dashboard.departments().sum { it.totals().products() } == 250
        dashboard.categories()*.average() == [2.0d, 3.0d]
        dashboard.completionTrend().sum { it.completed() } == 100
    }

    private static Map portfolio(int size) {
        List<ProductSummary> products = (1..size).collect { int id ->
            product(1000L + id, "Product ${id.toString().padLeft(3, '0')}", [3L, 5L, 7L, null][id % 4], null)
        }
        List<AgileProfile> profiles = products.findAll { it.id() % 6 != 0 }.collect { profile(it.id(), true, null) } +
                products.findAll { it.id() % 6 == 0 }.collect { profile(it.id(), false, null) }
        List<AgileProfile> taking = profiles.findAll { it.enabled() }
        List<MaturityAssessment> assessments = []
        Map<Long, Participation> participation = [:]
        taking.eachWithIndex { AgileProfile profile, int index ->
            long id = 10_000L + index
            ProductSummary product = products.find { it.id() == profile.productId() }
            if (index < 100) {
                assessments << assessment(id, product, '2026-05-01', COMPLETED, completedAt: '2026-06-01T10:00:00Z',
                        validUntil: '2027-01-01', overall: index % 2 == 0 ? 2.0d : 3.0d,
                        categories: [101L: 2.0d, 102L: 3.0d])
                participation[id] = new Participation(5, 5)
            } else if (index < 200) {
                assessments << assessment(id, product, '2026-11-01', IN_PROGRESS, dueOn: '2026-12-31')
                participation[id] = new Participation(5, 2)
            }
        }
        [products: products, profiles: profiles, assessments: assessments, participation: participation]
    }

    private static MaturityAssessment assessment(long id, ProductSummary product, String requestedOn,
                                                 AssessmentStage stage) {
        assessment([:], id, product, requestedOn, stage)
    }

    private static MaturityAssessment assessment(Map values, long id, ProductSummary product, String requestedOn,
                                                 AssessmentStage stage) {
        def snapshot = values.containsKey('overall') ? new AssessmentSnapshot(5, values.overall as Double, 3.5d,
                (values.categories as Map<Long, Double>).collect { categoryId, average ->
                    new CategorySnapshot(categoryId, average, 0.1d)
                }) : null
        MaturityAssessment.request(product.id(), 'owner@bbh.com', null, 70, Instant.parse(requestedOn + 'T09:00:00Z'))
                .withId(id)
                .withStage(stage)
                .withDueOn(values.dueOn ? LocalDate.parse(values.dueOn as String) : null)
                .withCompletedAt(values.completedAt ? Instant.parse(values.completedAt as String) : null)
                .withValidUntil(values.validUntil ? LocalDate.parse(values.validUntil as String) : null)
                .withSnapshot(snapshot)
                .withVersion(0L)
    }

    private static ProductSummary product(long id, String name, Long departmentId, String apolloId) {
        new ProductSummary(id, name.toUpperCase().replace(' ', '-'), name, null, null, departmentId,
                DEPARTMENTS.find { it.id() == departmentId }?.name(), null, apolloId)
    }

    private static AgileProfile profile(long productId, boolean enabled, String teamName) {
        new AgileProfile(productId, enabled, teamName, SCRUM, null, null, 1L, null)
    }

    private static Viewer viewer(String email) {
        new Viewer(email, email, false)
    }
}
