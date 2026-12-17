package com.bbh.itss.coe.oneview.regression

import com.bbh.itss.coe.oneview.support.OneViewClient
import com.bbh.itss.coe.oneview.support.OneViewSpecification

import java.sql.Date
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

import static java.nio.charset.StandardCharsets.UTF_8
import static java.time.ZoneOffset.UTC
import static java.time.temporal.ChronoUnit.DAYS

class AgileDashboardRegressionSpec extends OneViewSpecification {

    static final String VIEW_AS = 'X-OneView-View-As'
    static final int PRODUCTS = 300
    static final List<String> STATUSES = ['NOT_STARTED', 'REQUESTED', 'IN_PROGRESS', 'READY_FOR_REVIEW',
                                          'REPORT_REQUESTED', 'UNDER_REVIEW', 'COMPLETED', 'OVERDUE']
    static final List<String> IN_PROGRESS = ['IN_PROGRESS', 'READY_FOR_REVIEW', 'REPORT_REQUESTED', 'UNDER_REVIEW']
    static final List<String> LEVELS = ['Non-existent', 'Just started', 'Defined', 'Maturing', 'Seasoned']
    static final List<Double> LIMITS = [0.8d, 1.8d, 2.8d, 3.8d]
    static final List<String> EXECUTIVE_BOARD = ['period', 'periods', 'pillars', 'totals', 'statusDistribution',
                                                 'categories', 'maturityByDepartment', 'completionTrend',
                                                 'departments', 'maturityDistribution', 'sample']
    static final List<String> DEPARTMENT_BOARD = ['department', 'period', 'periods', 'totals', 'statusDistribution',
                                                  'categories', 'products', 'permissions', 'sample']
    static final List<String> TOTALS = ['products', 'requested', 'inProgress', 'completed', 'overdue', 'notStarted',
                                        'averageMaturity', 'maturityLabel', 'participationRate']
    static final List<String> ROW = ['productId', 'name', 'code', 'apolloId', 'teamName', 'status', 'assessmentId',
                                     'invited', 'responded', 'participationRate', 'maturity', 'maturityLabel',
                                     'preliminary', 'lastAssessmentOn', 'nextAssessmentDueOn', 'open', 'permissions']
    static final String PERIOD_RULE = 'choose LATEST or a half-year such as 2026-H2'
    static final String STATUS_RULE = 'use one of ' + STATUSES.join(', ')
    static final String NO_EXECUTIVE = 'You need the permission View executive dashboard.'
    static final String DEPARTMENT_REFUSED =
            'You do not have access to this department. You need the permission View department dashboard.'

    Instant now
    LocalDate today
    String pillar
    String prefix
    Map alpha
    Map beta
    String executive
    String head
    List<Map> plans = []
    List<Map> roles = []

    def setup() {
        now = Instant.now()
        today = LocalDate.ofInstant(now, UTC)
        pillar = "Pillar ${uniqueCode()}".toString()
        alpha = department("Dashboard alpha ${uniqueCode()}".toString())
        beta = department("Dashboard beta ${uniqueCode()}".toString())
        prefix = uniqueCode('DSH')
        plans = (1..PRODUCTS).collect { plan(it) }
        store()
        executive = person('executive')
        head = person('head')
        roles << assign(email: executive, role: 'EXECUTIVE', pillar: pillar)
        roles << assign(email: head, role: 'DEPARTMENT_HEAD', departmentId: alpha.id)
    }

    def cleanup() {
        roles.findAll().each { api.delete("/api/agile/roles/assignments/$it.id") }
        prefix && jdbc.update('DELETE FROM DSO_PRODUCT WHERE CODE LIKE ?', "${prefix}-%".toString())
        [alpha, beta].findAll().each { api.delete("/api/departments/$it.id") }
    }

    def "the executive of a pillar sees a few hundred products of its departments counted on Level 1"() {
        given:
        def counted = plans.findAll { it.enabled }
        def ofAlpha = counted.findAll { it.department == alpha }
        def ofBeta = counted.findAll { it.department == beta }

        when:
        def response = viewedAs(executive).get('/api/agile/dashboard')
        def board = response.json

        then:
        response.status == 200
        board.keySet() == EXECUTIVE_BOARD as Set
        board.period == 'LATEST'
        board.periods == periods(counted)
        board.pillars == [pillar]
        board.totals.keySet() == TOTALS as Set
        board.totals == totals(counted)
        board.maturityDistribution*.level == [0, 1, 2, 3, 4]
        board.maturityDistribution.sum { it.products } == counted.count { it.maturity != null }
        !board.sample
        board.statusDistribution == distribution(counted)
        board.categories*.categoryId == activeCategories()
        board.categories.every { it.average == totals(counted).averageMaturity && it.comparison == null }
        board.maturityByDepartment == [
                [departmentId: alpha.id, name: alpha.name, average: totals(ofAlpha).averageMaturity],
                [departmentId: beta.id, name: beta.name, average: totals(ofBeta).averageMaturity]]
        board.completionTrend == trend(counted)
        board.departments == [[departmentId: alpha.id, name: alpha.name, pillar: pillar, totals: totals(ofAlpha)],
                              [departmentId: beta.id, name: beta.name, pillar: pillar, totals: totals(ofBeta)]]

        and: 'the products that do not take part and the cancelled assessments count nowhere'
        board.totals.products == PRODUCTS - plans.count { !it.enabled }
        board.totals.products == board.statusDistribution.sum { it.products }

        when: 'an administrator filters the whole portfolio by the pillar'
        def filtered = api.get("/api/agile/dashboard?pillar=${encoded(pillar)}").json

        then:
        filtered.pillars.contains(pillar)
        filtered.totals == board.totals
        filtered.statusDistribution == board.statusDistribution
        filtered.categories == board.categories
        filtered.maturityByDepartment == board.maturityByDepartment
        filtered.completionTrend == board.completionTrend
        filtered.departments == board.departments
    }

    def "the status and the half-year filter the products before anything is summed"() {
        given:
        def counted = plans.findAll { it.enabled }
        def ready = counted.findAll { it.status == 'READY_FOR_REVIEW' }
        def earlier = halfYear(now.minus(420, DAYS))
        def inEarlier = counted.collect { it.status == 'OVERDUE' ? it : it + [status: 'NOT_STARTED', maturity: null,
                                                                              invited: 0, responded: 0] }
        def overdue = counted.findAll { it.status == 'OVERDUE' }

        when:
        def byStatus = viewedAs(executive).get('/api/agile/dashboard?status=ready_for_review').json
        def byPeriod = viewedAs(executive).get("/api/agile/dashboard?period=$earlier").json
        def both = viewedAs(executive).get("/api/agile/dashboard?period=${earlier.toLowerCase()}&status=OVERDUE").json

        then:
        byStatus.period == 'LATEST'
        byStatus.periods == periods(counted)
        byStatus.totals == totals(ready)
        byStatus.totals.inProgress == ready.size()
        byStatus.totals.averageMaturity == null
        byStatus.statusDistribution == distribution(ready)
        byStatus.categories.every { it.average == null }
        byStatus.completionTrend == trend(ready)
        byStatus.departments*.departmentId == [alpha.id, beta.id]
        byStatus.departments*.totals == [totals(ready.findAll { it.department == alpha }),
                                         totals(ready.findAll { it.department == beta })]

        and:
        byPeriod.period == earlier
        byPeriod.periods == periods(counted)
        byPeriod.totals == totals(inEarlier)
        byPeriod.totals.overdue == overdue.size()
        byPeriod.totals.notStarted == counted.size() - overdue.size()
        byPeriod.totals.averageMaturity == 1.0
        byPeriod.statusDistribution == distribution(inEarlier)
        byPeriod.completionTrend == trend(counted)

        and:
        both.period == earlier
        both.totals == totals(overdue)
        both.totals.maturityLabel == 'Just started'
        both.categories.every { it.average == 1.0 }
    }

    def "Level 2 lists the products of a department and compares its categories with every product of BBH"() {
        given:
        def ofAlpha = plans.findAll { it.enabled && it.department == alpha }
        def bbh = api.get('/api/agile/dashboard').json
        def ledger = plans.find { it.index == 4 }

        when:
        def response = viewedAs(executive).get("/api/agile/dashboard/departments/$alpha.id")
        def board = response.json

        then:
        response.status == 200
        board.keySet() == DEPARTMENT_BOARD as Set
        board.department == [departmentId: alpha.id, name: alpha.name, pillar: pillar]
        board.period == 'LATEST'
        board.periods == periods(ofAlpha)
        board.totals == totals(ofAlpha)
        board.statusDistribution == distribution(ofAlpha)
        board.categories*.categoryId == activeCategories()
        board.categories.every { it.average == totals(ofAlpha).averageMaturity }
        board.categories*.comparison == bbh.categories*.average
        board.permissions.containsAll(['VIEW_EXECUTIVE_DASHBOARD', 'VIEW_DEPARTMENT_DASHBOARD', 'VIEW_PRODUCT'])
        board.products*.productId == ofAlpha*.id
        board.products.every { it.keySet() == ROW as Set && it.permissions.contains('VIEW_PRODUCT') }
        board.products.collect { it.findAll { key, value -> key != 'permissions' } } == ofAlpha.collect { row(it) }

        and: 'a completed product shows its last assessment and when the next one is due'
        board.products.find { it.productId == ledger.id }.subMap(ROW - 'permissions') ==
                [productId          : ledger.id, name: ledger.name, code: ledger.code, apolloId: null,
                 teamName           : 'Team 4', status: 'COMPLETED', assessmentId: ledger.assessments[0].id,
                 invited            : 5, responded: 4, participationRate: 80.0, maturity: 2.0,
                 maturityLabel      : 'Defined', preliminary: false,
                 lastAssessmentOn   : LocalDate.ofInstant(now.minus(20, DAYS), UTC).toString(),
                 nextAssessmentDueOn: today.plusDays(300).toString(), open: false]

        when: 'the products are filtered by status and by half-year'
        def completed = viewedAs(executive).get("/api/agile/dashboard/departments/$alpha.id?status=Completed").json
        def earlier = halfYear(now.minus(420, DAYS))
        def inEarlier = viewedAs(executive).get("/api/agile/dashboard/departments/$alpha.id?period=$earlier").json
        def bbhCompleted = api.get('/api/agile/dashboard?status=COMPLETED').json

        then:
        completed.products*.productId == ofAlpha.findAll { it.status == 'COMPLETED' }*.id
        completed.products.every { it.status == 'COMPLETED' && it.preliminary == false }
        completed.totals == totals(ofAlpha.findAll { it.status == 'COMPLETED' })
        completed.categories*.comparison == bbhCompleted.categories*.average
        inEarlier.period == earlier
        inEarlier.products*.productId == ofAlpha*.id
        inEarlier.products.collect { [it.status, it.maturity] } ==
                ofAlpha.collect { it.status == 'OVERDUE' ? ['OVERDUE', 1.0] : ['NOT_STARTED', null] }
    }

    def "only viewers with the permission open the dashboards; unknown departments and wrong filters are refused"() {
        given:
        def stranger = person('stranger')

        expect:
        viewedAs(head).get('/api/agile/dashboard').status == 403
        viewedAs(head).get('/api/agile/dashboard').json.detail == NO_EXECUTIVE
        viewedAs(stranger).get('/api/agile/dashboard').json.detail == NO_EXECUTIVE
        viewedAs(stranger).get("/api/agile/dashboard/departments/$alpha.id").status == 403

        and: 'the head of a department opens Level 2 of that department only'
        def own = viewedAs(head).get("/api/agile/dashboard/departments/$alpha.id")
        own.status == 200
        own.json.products*.productId == plans.findAll { it.enabled && it.department == alpha }*.id
        own.json.permissions.contains('VIEW_DEPARTMENT_DASHBOARD')
        !own.json.permissions.contains('VIEW_EXECUTIVE_DASHBOARD')
        def other = viewedAs(head).get("/api/agile/dashboard/departments/$beta.id")
        other.status == 403
        other.json.detail == DEPARTMENT_REFUSED

        and:
        def unknown = api.get('/api/agile/dashboard/departments/999999999')
        unknown.status == 404
        unknown.json.detail == 'Department 999999999 does not exist'

        and:
        def wrong = api.get('/api/agile/dashboard?period=2026-H3&status=done')
        wrong.status == 400
        wrong.json.errors == [[field: 'period', message: PERIOD_RULE], [field: 'status', message: STATUS_RULE]]
        def wrongPeriod = api.get("/api/agile/dashboard/departments/$alpha.id?period=H1")
        wrongPeriod.status == 400
        wrongPeriod.json.errors == [[field: 'period', message: PERIOD_RULE]]
    }

    def "the landing summary counts only the products the viewer may view"() {
        given:
        def stranger = person('stranger')
        def ofAlpha = plans.findAll { it.department == alpha }
        def ledger = plans.find { it.index == 4 }
        def outside = plans.find { !it.enabled && it.department == alpha }

        when:
        def department = viewedAs(head).get("/api/agile/summary?departmentId=$alpha.id")
        def product = viewedAs(head).get("/api/agile/summary?productId=$ledger.id")
        def notTakingPart = viewedAs(head).get("/api/agile/summary?productId=$outside.id")
        def both = viewedAs(head).get("/api/agile/summary?departmentId=$beta.id&productId=$ledger.id")
        def own = viewedAs(head).get('/api/agile/summary')
        def otherDepartment = viewedAs(head).get("/api/agile/summary?departmentId=$beta.id")
        def strangerDepartment = viewedAs(stranger).get("/api/agile/summary?departmentId=$alpha.id")
        def strangerProduct = viewedAs(stranger).get("/api/agile/summary?productId=$ledger.id")
        def strangerAll = viewedAs(stranger).get('/api/agile/summary')
        def everything = api.get('/api/agile/summary').json
        def bbh = api.get('/api/agile/dashboard').json

        then:
        department.status == 200
        department.json == summary(ofAlpha)
        department.json.notTakingPart == ofAlpha.count { !it.enabled }
        product.json == [products       : 1, notTakingPart: 0, inProgress: 0, completed: 1, overdue: 0,
                         averageMaturity: 2.0, maturityLabel: 'Defined', sample: false]
        notTakingPart.json == [products       : 0, notTakingPart: 1, inProgress: 0, completed: 0, overdue: 0,
                               averageMaturity: null, maturityLabel: null, sample: false]
        both.json == product.json
        own.json == department.json

        and: 'products outside the viewer scope are neither counted nor named'
        otherDepartment.status == 403
        otherDepartment.json.detail == DEPARTMENT_REFUSED
        strangerDepartment.status == 403
        strangerDepartment.json.detail == DEPARTMENT_REFUSED
        strangerProduct.status == 403
        strangerProduct.json.detail == 'You do not have access to this product. You need the permission View product.'
        strangerAll.status == 200
        strangerAll.json == [products       : 0, notTakingPart: 0, inProgress: 0, completed: 0, overdue: 0,
                             averageMaturity: null, maturityLabel: null, sample: false]
        everything.subMap(['products', 'inProgress', 'completed', 'overdue', 'averageMaturity', 'maturityLabel']) ==
                bbh.totals.subMap(['products', 'inProgress', 'completed', 'overdue', 'averageMaturity',
                                   'maturityLabel'])

        and:
        def unknownProduct = api.get('/api/agile/summary?productId=999999999')
        unknownProduct.status == 404
        unknownProduct.json.detail == 'Product 999999999 does not exist'
        def unknownDepartment = api.get('/api/agile/summary?departmentId=999999999')
        unknownDepartment.status == 404
        unknownDepartment.json.detail == 'Department 999999999 does not exist'
    }

    private Map plan(int index) {
        Map plan = [index     : index, code: "${prefix}-${index}".toString(),
                    name      : "Dashboard ${prefix} ${String.format('%03d', index)}".toString(),
                    department: index % 3 == 0 ? beta : alpha, enabled: index % 11 != 0,
                    profile   : index % 22 != 11, status: 'NOT_STARTED', maturity: null, invited: 0, responded: 0,
                    assessments: []]
        switch (index % 4) {
            case 0:
                double overall = index % 8 == 0 ? 3d : 2d
                plan.assessments << completed(now.minus(50, DAYS), now.minus(20, DAYS), today.plusDays(300), overall)
                if (index % 8 == 4) {
                    plan.assessments << [stage: 'CANCELLED', requestedAt: now.minus(1, DAYS), cancelledAt: now,
                                         invited: 0, responded: 0]
                }
                return plan + [status: 'COMPLETED', maturity: overall, invited: 5, responded: 4]
            case 1:
                plan.assessments << running(1)
                return plan + [status: 'IN_PROGRESS', invited: 4, responded: 1]
            case 2:
                plan.assessments << running(3)
                return plan + [status: 'READY_FOR_REVIEW', invited: 4, responded: 3]
            default:
                if (index % 8 == 3) {
                    plan.assessments << completed(now.minus(420, DAYS), now.minus(400, DAYS), today.minusDays(35),
                            1d) + [responded: 5]
                    return plan + [status: 'OVERDUE', maturity: 1d, invited: 5, responded: 5]
                }
                return plan
        }
    }

    private Map completed(Instant requestedAt, Instant completedAt, LocalDate validUntil, double overall) {
        [stage    : 'COMPLETED', requestedAt: requestedAt, startedAt: requestedAt.plus(1, DAYS),
         completedAt: completedAt, validUntil: validUntil, overall: overall, invited: 5, responded: 4]
    }

    private Map running(int responded) {
        [stage  : 'IN_PROGRESS', requestedAt: now.minus(10, DAYS), startedAt: now.minus(9, DAYS),
         dueOn  : today.plusDays(4), invited: 4, responded: responded]
    }

    private void store() {
        jdbc.batchUpdate('INSERT INTO DSO_PRODUCT (CODE, NAME, DEPARTMENT_ID, CREATED_AT, UPDATED_AT) ' +
                'VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)',
                plans.collect { [it.code, it.name, it.department.id] as Object[] })
        Map<String, Long> ids = jdbc.queryForList('SELECT ID, CODE FROM DSO_PRODUCT WHERE CODE LIKE ?',
                "${prefix}-%".toString()).collectEntries { [(it.CODE): it.ID as Long] }
        plans.each { it.id = ids[it.code] }
        jdbc.batchUpdate('INSERT INTO AGL_APPLICATION (PRODUCT_ID, ENABLED, TEAM_NAME, FRAMEWORK, CREATED_AT, ' +
                'UPDATED_AT) VALUES (?, ?, ?, \'SCRUM\', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)',
                plans.findAll { it.profile }.collect {
                    [it.id, it.enabled ? 1 : 0, "Team ${it.index}".toString()] as Object[]
                })
        List<Map> assessments = plans.collectMany { plan -> plan.assessments.collect { it + [productId: plan.id] } }
        jdbc.batchUpdate('INSERT INTO AGL_MATURITY_ASSESSMENT (PRODUCT_ID, STAGE, REQUESTED_AT, REQUESTED_BY, ' +
                'STARTED_AT, DUE_ON, THRESHOLD_PERCENT, COMPLETED_AT, VALID_UNTIL, CANCELLED_AT, RESPONSE_COUNT, ' +
                'OVERALL_SCORE, SATISFACTION_SCORE, CREATED_AT, UPDATED_AT) ' +
                'VALUES (?, ?, ?, \'owner@bbh.com\', ?, ?, 70, ?, ?, ?, ?, ?, ?, ?, ?)', assessments.collect {
            [it.productId, it.stage, timestamp(it.requestedAt), timestamp(it.startedAt), date(it.dueOn),
             timestamp(it.completedAt), date(it.validUntil), timestamp(it.cancelledAt),
             it.overall == null ? null : it.responded, it.overall, it.overall == null ? null : 3.5d,
             timestamp(now), timestamp(now)] as Object[]
        })
        Map<String, Long> assessmentIds = jdbc.queryForList('SELECT a.ID, a.PRODUCT_ID, a.STAGE ' +
                'FROM AGL_MATURITY_ASSESSMENT a JOIN DSO_PRODUCT p ON p.ID = a.PRODUCT_ID WHERE p.CODE LIKE ?',
                "${prefix}-%".toString()).collectEntries {
            [("${it.PRODUCT_ID}/${it.STAGE}".toString()): it.ID as Long]
        }
        plans.each { plan -> plan.assessments.each { it.id = assessmentIds["${plan.id}/${it.stage}".toString()] } }
        List<Long> categories = jdbc.queryForList('SELECT ID FROM AGL_CATEGORY', Long)
        List<Map> rated = plans.collectMany { it.assessments }.findAll { it.overall != null }
        jdbc.batchUpdate('INSERT INTO AGL_ASSESSMENT_CATEGORY (ASSESSMENT_ID, CATEGORY_ID, AVERAGE_SCORE, ' +
                'UNKNOWN_SHARE) VALUES (?, ?, ?, 0)', rated.collectMany { assessment ->
            categories.collect { [assessment.id, it, assessment.overall] as Object[] }
        })
        jdbc.batchUpdate('INSERT INTO AGL_PARTICIPANT (ASSESSMENT_ID, EMAIL, TOKEN, INVITED_AT, COMPLETED_ON) ' +
                'VALUES (?, ?, ?, ?, ?)', plans.collectMany { it.assessments }.collectMany { assessment ->
            (1..<(assessment.invited + 1)).collect { int person ->
                [assessment.id, "person${person}@bbh.com".toString(), "${prefix}-${assessment.id}-${person}".toString(),
                 timestamp(assessment.startedAt), person <= assessment.responded ? date(today) : null] as Object[]
            }
        })
    }

    private Map totals(List<Map> products) {
        Double mean = mean(products*.maturity)
        int invited = products.sum(0) { it.invited } as int
        int responded = products.sum(0) { it.responded } as int
        [products         : products.size(), requested: products.count { it.status == 'REQUESTED' },
         inProgress       : products.count { it.status in IN_PROGRESS },
         completed        : products.count { it.status == 'COMPLETED' },
         overdue          : products.count { it.status == 'OVERDUE' },
         notStarted       : products.count { it.status == 'NOT_STARTED' },
         averageMaturity  : mean == null ? null : Math.round(mean * 100) / 100d, maturityLabel: label(mean),
         participationRate: invited == 0 ? null : Math.round(responded * 1000d / invited) / 10d]
    }

    private Map summary(List<Map> products) {
        def counted = products.findAll { it.enabled }
        totals(counted).subMap(['products', 'inProgress', 'completed', 'overdue', 'averageMaturity',
                                'maturityLabel']) + [notTakingPart: products.size() - counted.size(), sample: false]
    }

    private static List<Map> distribution(List<Map> products) {
        STATUSES.collect { status -> [status: status, products: products.count { it.status == status }] }
    }

    private List<Map> periods(List<Map> products) {
        [[key: 'LATEST', label: 'Latest assessment']] + products.collectMany { it.assessments }
                .findAll { it.stage != 'CANCELLED' }
                .collect { halfYear(it.requestedAt) }
                .unique()
                .sort { first, second -> second <=> first }
                .collect { [key: it, label: it.replace('-', ' ')] }
    }

    private List<Map> trend(List<Map> products) {
        def assessments = products.collectMany { it.assessments }.findAll { it.stage != 'CANCELLED' }
        def last = YearMonth.from(today)
        (11..0).collect { int back ->
            def month = last.minusMonths(back)
            [month    : month.toString(),
             requested: assessments.count { YearMonth.from(it.requestedAt.atZone(UTC)) == month },
             completed: assessments.count {
                 it.stage == 'COMPLETED' && YearMonth.from(it.completedAt.atZone(UTC)) == month
             }]
        }
    }

    private Map row(Map plan) {
        def current = plan.assessments.find { it.stage != 'CANCELLED' }
        def done = plan.assessments.find { it.stage == 'COMPLETED' }
        [productId          : plan.id, name: plan.name, code: plan.code, apolloId: null,
         teamName           : "Team ${plan.index}".toString(), status: plan.status, assessmentId: current?.id,
         invited            : plan.invited, responded: plan.responded,
         participationRate  : plan.invited ? Math.round(plan.responded * 1000d / plan.invited) / 10d : null,
         maturity           : plan.maturity, maturityLabel: label(plan.maturity as Double), preliminary: false,
         lastAssessmentOn   : done ? LocalDate.ofInstant(done.completedAt, UTC).toString() : null,
         nextAssessmentDueOn: done?.validUntil?.toString(),
         open               : plan.assessments.any { it.stage in ['REQUESTED', 'IN_PROGRESS', 'REPORT_REQUESTED', 'UNDER_REVIEW'] }]
    }

    private List<Long> activeCategories() {
        jdbc.queryForList('SELECT ID FROM AGL_CATEGORY WHERE ACTIVE = 1 ORDER BY POSITION, ID', Long)
    }

    private static Double mean(List values) {
        def known = values.findAll { it != null }.collect { it as double }
        if (!known) {
            return null
        }
        double sum = 0
        known.each { sum += it }
        sum / known.size()
    }

    private static String label(Double value) {
        value == null ? null : LEVELS[LIMITS.count { value >= it } as int]
    }

    private static String halfYear(Instant at) {
        def day = LocalDate.ofInstant(at, UTC)
        "${day.year}-H${day.monthValue <= 6 ? 1 : 2}".toString()
    }

    private static Timestamp timestamp(Instant at) {
        at == null ? null : Timestamp.from(at)
    }

    private static Date date(LocalDate day) {
        day == null ? null : Date.valueOf(day)
    }

    private static String encoded(String value) {
        URLEncoder.encode(value, UTF_8).replace('+', '%20')
    }

    private Map department(String name) {
        def created = api.post('/api/departments', [name: name])
        assert created.status == 201: created
        def placed = api.put("/api/agile/departments/$created.json.id", [pillar: pillar, version: null])
        assert placed.status == 200: placed
        [id: created.json.id, name: created.json.name]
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
}
