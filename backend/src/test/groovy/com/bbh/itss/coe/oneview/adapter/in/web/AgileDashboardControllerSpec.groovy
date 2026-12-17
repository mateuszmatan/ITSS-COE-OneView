package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDashboardUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDepartmentDashboardView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileExecutiveDashboardView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileSummaryView
import com.bbh.itss.coe.oneview.application.agile.port.in.DepartmentMaturityView
import com.bbh.itss.coe.oneview.application.agile.port.in.ProductMaturityView
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory
import com.bbh.itss.coe.oneview.domain.agile.AgileTotals
import com.bbh.itss.coe.oneview.domain.agile.AssessmentPeriod
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus
import com.bbh.itss.coe.oneview.domain.agile.CategoryAverage
import com.bbh.itss.coe.oneview.domain.agile.CategorySnapshot
import com.bbh.itss.coe.oneview.domain.agile.CompletionMonth
import com.bbh.itss.coe.oneview.domain.agile.DashboardFilter
import com.bbh.itss.coe.oneview.domain.agile.DepartmentScope
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.MaturityCount
import com.bbh.itss.coe.oneview.domain.agile.Participation
import com.bbh.itss.coe.oneview.domain.agile.ProductStanding
import com.bbh.itss.coe.oneview.domain.agile.StatusCount
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import groovy.json.JsonSlurper
import org.springframework.mock.web.MockHttpServletRequest
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REQUEST_ASSESSMENT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_DEPARTMENT_DASHBOARD
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.READY_FOR_REVIEW

class AgileDashboardControllerSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final AgileCategory DELIVERY = new AgileCategory(101L, 'VD', 'Value Delivery', null, 1, true, 0L)
    static final AgileCategory TEAM = new AgileCategory(102L, 'TE', 'Team Empowerment', null, 2, true, 0L)
    static final List<String> TOTALS = ['products', 'requested', 'inProgress', 'completed', 'overdue', 'notStarted',
                                        'averageMaturity', 'maturityLabel', 'participationRate']
    static final List<String> PRODUCT_ROW = ['productId', 'name', 'code', 'apolloId', 'teamName', 'status',
                                             'assessmentId', 'invited', 'responded', 'participationRate', 'maturity',
                                             'maturityLabel', 'preliminary', 'lastAssessmentOn',
                                             'nextAssessmentDueOn', 'permissions', 'open']
    static final AgileTotals TOTAL = new AgileTotals(5, 1, 2, 1, 1, 0, 2.123456d, new Participation(27, 20))
    static final AgileTotals EMPTY = new AgileTotals(0, 0, 0, 0, 0, 0, null, Participation.NONE)
    static final String STATUSES = 'use one of NOT_STARTED, REQUESTED, IN_PROGRESS, READY_FOR_REVIEW, ' +
            'REPORT_REQUESTED, UNDER_REVIEW, COMPLETED, OVERDUE'

    AgileDashboardUseCase dashboards = Mock()
    UserProfile user = UserProfile.defaultAdmin()
    CurrentUserProvider users = Stub() {
        getCurrentUser() >> user
    }
    def request = new MockHttpServletRequest()
    def controller = new AgileDashboardController(dashboards, new AgileViewer(users, request))

    def "the executive dashboard answers with every figure of Level 1 in the shape of the contract"() {
        given:
        def custody = new DepartmentMaturityView(3L, 'Custody', 'IT Shared Services', TOTAL)
        def without = new DepartmentMaturityView(null, 'No department', null,
                new AgileTotals(1, 0, 0, 0, 1, 0, null, new Participation(4, 1)))
        def archive = new DepartmentMaturityView(9L, 'Archive', null, EMPTY)
        dashboards.executive(ADMINISTRATOR, DashboardFilter.ALL) >> new AgileExecutiveDashboardView(
                AssessmentPeriod.LATEST, [AssessmentPeriod.LATEST, AssessmentPeriod.of('2026-H2'),
                                          AssessmentPeriod.of('2025-H1')],
                ['IT Shared Services', 'Treasury Platforms'], TOTAL, StatusCount.of([]),
                [new CategoryAverage(DELIVERY, 13d / 6, null), new CategoryAverage(TEAM, null, null)],
                [custody, without], [new CompletionMonth(YearMonth.parse('2026-11'), 2, 0),
                                     new CompletionMonth(YearMonth.parse('2026-12'), 1, 3)],
                [archive, custody, without], [new MaturityCount(0, 'Non-existent', 0),
                                              new MaturityCount(2, 'Defined', 3)], true)

        when:
        def answer = json(controller.dashboard(null, null, null))

        then:
        answer.keySet() == ['period', 'periods', 'pillars', 'totals', 'statusDistribution', 'categories',
                            'maturityByDepartment', 'completionTrend', 'departments', 'maturityDistribution',
                            'sample'] as Set
        answer.period == 'LATEST'
        answer.periods == [[key: 'LATEST', label: 'Latest assessment'], [key: '2026-H2', label: '2026 H2'],
                           [key: '2025-H1', label: '2025 H1']]
        answer.pillars == ['IT Shared Services', 'Treasury Platforms']
        answer.totals.keySet() == TOTALS as Set
        answer.totals == [products         : 5, requested: 1, inProgress: 2, completed: 1, overdue: 1, notStarted: 0,
                          averageMaturity  : 2.12, maturityLabel: 'Defined', participationRate: 74.1]
        answer.statusDistribution == [[status: 'NOT_STARTED', products: 0], [status: 'REQUESTED', products: 0],
                                      [status: 'IN_PROGRESS', products: 0], [status: 'READY_FOR_REVIEW', products: 0],
                                      [status: 'REPORT_REQUESTED', products: 0], [status: 'UNDER_REVIEW', products: 0],
                                      [status: 'COMPLETED', products: 0], [status: 'OVERDUE', products: 0]]
        answer.categories == [[categoryId: 101, code: 'VD', name: 'Value Delivery', average: 2.17, comparison: null],
                              [categoryId: 102, code: 'TE', name: 'Team Empowerment', average: null,
                               comparison: null]]
        answer.maturityByDepartment == [[departmentId: 3, name: 'Custody', average: 2.12],
                                        [departmentId: null, name: 'No department', average: null]]
        answer.completionTrend == [[month: '2026-11', requested: 2, completed: 0],
                                   [month: '2026-12', requested: 1, completed: 3]]
        answer.departments*.departmentId == [9, 3, null]
        answer.departments[0] == [departmentId: 9, name: 'Archive', pillar: null,
                                  totals      : [products         : 0, requested: 0, inProgress: 0, completed: 0,
                                                 overdue          : 0, notStarted: 0, averageMaturity: null,
                                                 maturityLabel    : null, participationRate: null]]
        answer.departments[2].totals.participationRate == 25.0
        answer.maturityDistribution == [[level: 0, label: 'Non-existent', products: 0],
                                        [level: 2, label: 'Defined', products: 3]]
        answer.sample == true
    }

    def "the filters of Level 1 reach the use case as the person viewed"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        def answer = json(controller.dashboard(' Corporate Technology ', '2026-h1', 'overdue'))

        then:
        1 * dashboards.executive(VIEWED, new DashboardFilter('Corporate Technology', AssessmentPeriod.of('2026-H1'),
                AssessmentStatus.OVERDUE)) >>
                new AgileExecutiveDashboardView(AssessmentPeriod.of('2026-H1'), [AssessmentPeriod.LATEST], [], EMPTY,
                        StatusCount.of([]), [], [], [], [], [], false)
        answer.period == '2026-H1'
        answer.sample == false
        answer.periods == [[key: 'LATEST', label: 'Latest assessment']]
        answer.departments == []
    }

    def "an unknown period or status is refused before anything is read"() {
        when:
        controller.dashboard(null, 'last year', 'DONE')

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems()*.field() == ['period', 'status']
        0 * dashboards._

        when:
        controller.department(3L, '2026-H1', 'FINISHED')

        then:
        def refused = thrown(InvalidRequestException)
        refused.problems() == [new FieldProblem('status', STATUSES)]
        0 * dashboards._
    }

    def "the department dashboard answers with its products, their standing and what the person may do"() {
        given:
        def completed = MaturityAssessment.request(1L, 'owner@bbh.com', null, 70,
                Instant.parse('2025-10-01T09:00:00Z')).withId(11L).withStage(COMPLETED)
                .withCompletedAt(Instant.parse('2025-11-15T16:00:00Z')).withValidUntil(LocalDate.parse('2026-05-15'))
                .withSnapshot(new AssessmentSnapshot(7, 2.0d, 3.5d, [new CategorySnapshot(101L, 2.5d, 0.1d)]))
                .withVersion(3L)
        def running = MaturityAssessment.request(1L, 'owner@bbh.com', null, 70,
                Instant.parse('2026-11-02T09:00:00Z')).withId(12L).withStage(IN_PROGRESS)
                .withDueOn(LocalDate.parse('2026-12-20')).withVersion(1L)
        def ledger = new ProductStanding(1L, [running, completed], running, new Participation(10, 8),
                READY_FOR_REVIEW, completed, LocalDate.parse('2025-11-15'), LocalDate.parse('2026-05-15'))
        def payments = new ProductStanding(2L, [], null, Participation.NONE,
                AssessmentStatus.NOT_STARTED, null, null, null)
        def permissions = [VIEW_DEPARTMENT_DASHBOARD, VIEW_PRODUCT, REQUEST_ASSESSMENT] as Set
        dashboards.department(ADMINISTRATOR, 3L, new DashboardFilter(null, AssessmentPeriod.of('2026-H2'), null)) >>
                new AgileDepartmentDashboardView(new DepartmentScope(3L, 'Custody', 'IT Shared Services'),
                        AssessmentPeriod.of('2026-H2'), [AssessmentPeriod.LATEST, AssessmentPeriod.of('2026-H2')],
                        new AgileTotals(2, 0, 1, 0, 0, 1, 2.0d, new Participation(10, 8)), StatusCount.of([ledger]),
                        [new CategoryAverage(DELIVERY, 2.5d, 2.166666d)],
                        [new ProductMaturityView(1L, 'Ledger', 'LEDGER', 'APM-0001', 'Ledger Squad', ledger,
                                permissions),
                         new ProductMaturityView(2L, 'Payments', 'PAY', null, null, payments, [VIEW_PRODUCT] as Set)],
                        permissions, true)

        when:
        def answer = json(controller.department(3L, '2026-H2', null))

        then:
        answer.keySet() == ['department', 'period', 'periods', 'totals', 'statusDistribution', 'categories',
                            'products', 'permissions', 'sample'] as Set
        answer.sample == true
        answer.department == [departmentId: 3, name: 'Custody', pillar: 'IT Shared Services']
        answer.period == '2026-H2'
        answer.periods*.key == ['LATEST', '2026-H2']
        answer.totals == [products         : 2, requested: 0, inProgress: 1, completed: 0, overdue: 0, notStarted: 1,
                          averageMaturity  : 2.0, maturityLabel: 'Defined', participationRate: 80.0]
        answer.statusDistribution.find { it.status == 'READY_FOR_REVIEW' }.products == 1
        answer.categories == [[categoryId: 101, code: 'VD', name: 'Value Delivery', average: 2.5, comparison: 2.17]]
        answer.products*.keySet().every { it == PRODUCT_ROW as Set }
        answer.products[0] == [productId          : 1, name: 'Ledger', code: 'LEDGER', apolloId: 'APM-0001',
                               teamName           : 'Ledger Squad', status: 'READY_FOR_REVIEW', assessmentId: 12,
                               invited            : 10, responded: 8, participationRate: 80.0, maturity: 2.0,
                               maturityLabel      : 'Defined', preliminary: false, lastAssessmentOn: '2025-11-15',
                               nextAssessmentDueOn: '2026-05-15',
                               permissions        : ['VIEW_DEPARTMENT_DASHBOARD', 'VIEW_PRODUCT', 'REQUEST_ASSESSMENT'],
                               open               : true]
        answer.products[1] == [productId          : 2, name: 'Payments', code: 'PAY', apolloId: null, teamName: null,
                               status             : 'NOT_STARTED', assessmentId: null, invited: 0, responded: 0,
                               participationRate  : null, maturity: null, maturityLabel: null, preliminary: false,
                               lastAssessmentOn   : null, nextAssessmentDueOn: null, permissions: ['VIEW_PRODUCT'],
                               open               : false]
        answer.permissions as Set == ['VIEW_DEPARTMENT_DASHBOARD', 'VIEW_PRODUCT', 'REQUEST_ASSESSMENT'] as Set
    }

    def "the department dashboard reads the person viewed and ignores a pillar"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.department(5L, null, 'COMPLETED')

        then:
        1 * dashboards.department(VIEWED, 5L, new DashboardFilter(null, AssessmentPeriod.LATEST,
                AssessmentStatus.COMPLETED)) >>
                new AgileDepartmentDashboardView(new DepartmentScope(5L, 'Funds', null), AssessmentPeriod.LATEST,
                        [AssessmentPeriod.LATEST], EMPTY, StatusCount.of([]), [], [], [] as Set, false)
    }

    def "the summary of the landing page passes the person who reads and the scope"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        def answer = json(controller.summary(3L, 7L))

        then:
        1 * dashboards.summary(VIEWED, 3L, 7L) >> new AgileSummaryView(2, TOTAL, true)
        answer == [products: 5, notTakingPart: 2, inProgress: 2, completed: 1, overdue: 1, averageMaturity: 2.12,
                   maturityLabel: 'Defined', sample: true]

        when:
        def empty = json(controller.summary(null, null))

        then:
        1 * dashboards.summary(VIEWED, null, null) >> new AgileSummaryView(0, EMPTY, false)
        empty == [products: 0, notTakingPart: 0, inProgress: 0, completed: 0, overdue: 0, averageMaturity: null,
                  maturityLabel: null, sample: false]
    }

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
