package com.bbh.itss.coe.oneview.regression

import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentRepositoryPort
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.MaturityScale
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore
import com.bbh.itss.coe.oneview.domain.agile.Questionnaire
import com.bbh.itss.coe.oneview.support.OneViewSpecification
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

import java.math.RoundingMode
import java.nio.file.Path

import static java.nio.file.Files.createTempDirectory

@DirtiesContext
class SampleDataRegressionSpec extends OneViewSpecification {

    static final Path DATA_DIR = createTempDirectory('oneview-sample-data')
    static final String VIEW_AS = 'X-OneView-View-As'
    static final String ADX = 'SAMPLE-ADX'
    static final String MARK = 'Sample application of the local sample data; not a real BBH application.'
    static final String RECORDED = 'Recorded, not sent: no delivery address is configured for Agile COE.'
    static final String RESULTS_HIDDEN = 'Results are shown once the report is requested. Requesting the report ' +
            'closes the questionnaire, so nobody can work out one person\'s answers from changes in the results.'
    static final List<List> BUSINESS_SERVICES = [
            ['AI Lab', 'Corporate Functions', ['Sample Document Intelligence']],
            ['Capital Partners', 'Investment Management', ['Sample Deal Pipeline Tracker', 'Sample Private Equity Insights']],
            ['Corporate Technology', 'Corporate Functions', ['Sample Access Review', 'Sample Finance Reporting']],
            ['Custody', 'Investor Services', ['Sample Custody Ledger', 'Sample Settlement Gateway']],
            ['Fund Services', 'Investor Services', ['Sample Alts Data Explorer (ADX)', 'Sample Fund Accounting Hub']]]
    static final Map<String, String> PILLARS = [
            'AI Lab'              : 'Custody & Markets & AI Lab', 'Capital Partners': 'Capital Partners Technology',
            'Corporate Technology': 'Corporate Technology', 'Custody': 'Custody & Markets & AI Lab',
            'Fund Services'       : 'Fund Services & ETF']
    static final Map<String, Integer> STATUS_COUNTS = [
            NOT_STARTED     : 3, REQUESTED: 1, IN_PROGRESS: 1, READY_FOR_REVIEW: 1,
            REPORT_REQUESTED: 1, UNDER_REVIEW: 1, COMPLETED: 1, OVERDUE: 2]
    static final Map<String, String> STATUSES = [
            'SAMPLE-ACCESS-REVIEW'    : 'OVERDUE', 'SAMPLE-ADX': 'COMPLETED', 'SAMPLE-CORPORATE-ACTIONS': 'OVERDUE',
            'SAMPLE-CUSTODY-LEDGER'   : 'UNDER_REVIEW', 'SAMPLE-DEAL-PIPELINE': 'REQUESTED',
            'SAMPLE-DOC-INTELLIGENCE' : 'NOT_STARTED', 'SAMPLE-ETF-BASKETS': 'NOT_STARTED',
            'SAMPLE-FINANCE-REPORTING': 'NOT_STARTED', 'SAMPLE-FUND-ACCOUNTING': 'REPORT_REQUESTED',
            'SAMPLE-PE-INSIGHTS'      : 'IN_PROGRESS', 'SAMPLE-SETTLEMENT': 'READY_FOR_REVIEW']
    static final Map<String, BigDecimal> ADX_CATEGORIES = [
            'Value Delivery'                      : 2.21, 'Adaptability & Responsiveness to Change': 2.55,
            'Team Empowerment'                    : 2.54, 'Organizational & Leadership Support': 2.22,
            'Technical Excellence'                : 2.09, 'Continuous Improvements': 1.79]

    static {
        Runtime.runtime.addShutdownHook { DATA_DIR.toFile().deleteDir() }
    }

    @Autowired
    AssessmentRepositoryPort assessments

    @Autowired
    AgileModelRepositoryPort model

    @Autowired
    PlatformTransactionManager transactionManager

    @DynamicPropertySource
    static void freshDatabaseWithTheSampleData(DynamicPropertyRegistry registry) {
        registry.add('spring.datasource.url') {
            "jdbc:h2:file:${DATA_DIR.resolve('oneview')};MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH".toString()
        }
        registry.add('spring.liquibase.contexts') { 'sample-data' }
    }

    def "a fresh H2 file database started with the sample-data context holds the sample applications and nothing else"() {
        when:
        def products = api.get('/api/products')

        then:
        DATA_DIR.resolve('oneview.mv.db').toFile().file
        jdbc.queryForObject("SELECT COUNT(*) FROM DATABASECHANGELOG WHERE ID LIKE '063-sample-%' AND EXECTYPE = 'EXECUTED'",
                Integer) == 17
        products.status == 200
        products.json.size() == 12
        products.json.every { it.name.startsWith('Sample ') && it.code.startsWith('SAMPLE-') && it.description == MARK }
        api.get('/api/qa/applications').json*.apolloId.sort() == (1001..1012).collect { "SAMPLE-$it".toString() }
    }

    def "QM Metrics Level 1 lists the business services of the sample applications with their lines of business"() {
        when:
        def board = api.get('/api/qa/dashboard')
        def services = BUSINESS_SERVICES.collect { row ->
            api.get("/api/qa/dashboard/business-services/${board.json.businessServices.find { it.name == row[0] }.departmentId}")
        }

        then:
        board.status == 200
        board.json.source == 'SAMPLE'
        board.json.linesOfBusiness == ['Corporate Functions', 'Investment Management', 'Investor Services']
        board.json.totals.applications == 9
        board.json.businessServices.collect { [it.name, it.lineOfBusiness, it.totals.applications] } ==
                BUSINESS_SERVICES.collect { [it[0], it[1], it[2].size()] }
        board.json.businessServices.every { it.totals.testExecutions > 0 && it.totals.status != 'NO_DATA' }
        services.every { it.status == 200 }
        services.collect { [it.json.businessService.name, it.json.businessService.lineOfBusiness, it.json.applications*.name] } ==
                BUSINESS_SERVICES
        services.every { it.json.applications.every { it.apolloId ==~ /SAMPLE-10\d\d/ } }
    }

    def "QM Metrics filters Level 1 by a line of business and keeps hidden and absent sample applications out"() {
        given:
        def applications = api.get('/api/qa/applications').json.collectEntries { [it.code, it] }

        when:
        def investorServices = api.get('/api/qa/dashboard?lineOfBusiness=Investor%20Services')
        def ledger = api.get("/api/qa/dashboard/applications/${applications['SAMPLE-CUSTODY-LEDGER'].productId}")
        def absent = api.get("/api/qa/dashboard/applications/${applications['SAMPLE-CORPORATE-ACTIONS'].productId}")
        def summary = api.get('/api/qa/summary')

        then:
        applications.size() == 12
        applications.values().every { it.lineOfBusiness && it.departmentName && it.dashboardUrl == null }
        applications.values().findAll { !it.visible }*.code == ['SAMPLE-ETF-BASKETS']
        applications.values().findAll { it.setUp && !it.enabled }*.code == ['SAMPLE-CORPORATE-ACTIONS']
        applications.values().findAll { !it.setUp }*.code == ['SAMPLE-FORECASTING']
        investorServices.json.businessServices*.name == ['Custody', 'Fund Services']
        investorServices.json.totals.applications == 4
        api.get("/api/qa/dashboard/applications/${applications['SAMPLE-ETF-BASKETS'].productId}").status == 404
        absent.json.application.enabled == false
        absent.json.totals.status == 'NO_DATA'
        ledger.json.application.subMap('name', 'departmentName', 'lineOfBusiness', 'qaLead', 'enabled') ==
                [name: 'Sample Custody Ledger', departmentName: 'Custody', lineOfBusiness: 'Investor Services',
                 qaLead: 'Lee Sample', enabled: true]
        ledger.json.targets == [coverageTarget: 85, passRateTarget: 98, maxCriticalDefects: 0]
        ledger.json.panels.size() == 14
        ledger.json.panels.every { it.embedUrl == null && it.dashboardUrl == null }
        summary.json.subMap('source', 'applications', 'notSetUp') == [source: 'SAMPLE', applications: 9, notSetUp: 2]
    }

    def "Agile COE Level 1 shows the sample assessments in every status"() {
        when:
        def board = api.get('/api/agile/dashboard')
        def departments = board.json.departments.collect { api.get("/api/agile/dashboard/departments/$it.departmentId") }
        def rows = departments.collectMany { it.json.products }

        then:
        board.status == 200
        board.json.statusDistribution.collectEntries { [it.status, it.products] } == STATUS_COUNTS
        board.json.statusDistribution.every { it.products > 0 }
        board.json.totals == [products     : 11, requested: 1, inProgress: 4, completed: 1, overdue: 2, notStarted: 3,
                              averageMaturity: 2.38, maturityLabel: 'Defined', participationRate: 70.4]
        board.json.departments.collectEntries { [it.name, it.pillar] } == PILLARS
        board.json.pillars as Set == PILLARS.values() as Set
        board.json.periods.first() == [key: 'LATEST', label: 'Latest assessment']
        board.json.periods.size() > 1
        board.json.categories.every { it.average > 0 }
        board.json.completionTrend*.completed.sum() == 3
        board.json.sample
        board.json.maturityDistribution.collectEntries { [it.label, it.products] } ==
                ['Non-existent': 0, 'Just started': 0, 'Defined': 3, 'Maturing': 1, 'Seasoned': 0]
        api.get('/api/agile/summary').json.sample
        departments.every { it.status == 200 && it.json.sample }
        rows.collectEntries { [it.code, it.status] } == STATUSES
        rows.findAll { it.maturity != null }.collectEntries { [it.code, [it.maturity, it.maturityLabel, it.preliminary]] } ==
                ['SAMPLE-ACCESS-REVIEW' : [1.91, 'Defined', false], 'SAMPLE-ADX': [2.23, 'Defined', false],
                 'SAMPLE-CUSTODY-LEDGER': [2.92, 'Maturing', true], 'SAMPLE-FUND-ACCOUNTING': [2.45, 'Defined', true]]
        rows.collectEntries { [it.code, [it.invited, it.responded]] }.subMap(
                'SAMPLE-CORPORATE-ACTIONS', 'SAMPLE-PE-INSIGHTS', 'SAMPLE-SETTLEMENT', 'SAMPLE-DEAL-PIPELINE') ==
                ['SAMPLE-CORPORATE-ACTIONS': [9, 4], 'SAMPLE-PE-INSIGHTS': [10, 3], 'SAMPLE-SETTLEMENT': [8, 6],
                 'SAMPLE-DEAL-PIPELINE'    : [0, 0]]
    }

    def "Agile COE Level 1 filtered by the status #status counts #products of the sample products"() {
        when:
        def board = api.get("/api/agile/dashboard?status=$status")

        then:
        board.status == 200
        board.json.totals.products == products
        board.json.statusDistribution.collectEntries { [it.status, it.products] } ==
                STATUS_COUNTS.collectEntries { [it.key, it.key == status ? products : 0] }

        where:
        status << STATUS_COUNTS.keySet()
        products = STATUS_COUNTS[status]
    }

    def "the product page of the main completed sample assessment shows the ADX scores of the mockup"() {
        given:
        long adx = productId(ADX)

        when:
        def page = api.get("/api/agile/products/$adx")
        def results = api.get("/api/agile/assessments/$page.json.current.id/results")
        def earlier = api.get("/api/agile/assessments/${page.json.history.last().id}/results")

        then:
        page.status == 200
        page.json.product.sample
        page.json.product.subMap('name', 'departmentName', 'pillar', 'teamName', 'framework', 'coachEmail') ==
                [name    : 'Sample Alts Data Explorer (ADX)', departmentName: 'Fund Services', pillar: 'Fund Services & ETF',
                 teamName: 'ADX', framework: 'SCRUM', coachEmail: 'casey.sample@example.com']
        page.json.status == 'COMPLETED'
        page.json.current.subMap('stage', 'status', 'invited', 'responded', 'participationRate', 'thresholdReached',
                'resultsVisible', 'preliminary', 'overallScore', 'overallLabel', 'satisfaction', 'reports') ==
                [stage           : 'COMPLETED', status: 'COMPLETED', invited: 25, responded: 21, participationRate: 84.0,
                 thresholdReached: true, resultsVisible: true, preliminary: false, overallScore: 2.23,
                 overallLabel    : 'Defined', satisfaction: 3.52, reports: 1]
        page.json.nextAssessmentDueOn == page.json.current.validUntil
        page.json.history.collect { [it.stage, it.status, it.overallScore, it.satisfaction] } ==
                [['COMPLETED', 'COMPLETED', 2.23, 3.52], ['COMPLETED', 'COMPLETED', 1.67, 3.25]]
        results.status == 200
        results.json.subMap('preliminary', 'responses', 'invited', 'overall', 'overallLabel', 'satisfaction') ==
                [preliminary: false, responses: 21, invited: 25, overall: 2.23, overallLabel: 'Defined', satisfaction: 3.52]
        results.json.categories.collectEntries { [it.name, it.average] } == ADX_CATEGORIES
        results.json.categories.find { it.name == 'Value Delivery' }.average == 2.21
        results.json.categories.find { it.name == 'Continuous Improvements' }.average == 1.79
        results.json.categories.find { it.name == 'Continuous Improvements' }.label == 'Just started'
        results.json.satisfactionDistribution == [0, 5, 4, 8, 4]
        results.json.unknown.subMap('answers', 'total') == [answers: 160, total: 798]
        results.json.distribution*.questions == [0, 4, 25, 8, 1]
        results.json.previous.subMap('assessmentId', 'overall', 'overallLabel') ==
                [assessmentId: page.json.history.last().id, overall: 1.67, overallLabel: 'Just started']
        results.json.categories.every { it.previousAverage < it.average }
        results.json.categories*.previousAverage == earlier.json.categories*.average
        earlier.json.subMap('responses', 'invited', 'overall', 'satisfaction', 'previous') ==
                [responses: 16, invited: 20, overall: 1.67, satisfaction: 3.25, previous: null]
    }

    def "every stored snapshot of the sample assessments equals what the scoring computes from the stored answers"() {
        given:
        def transaction = new TransactionTemplate(transactionManager)
        Questionnaire questionnaire = transaction.execute { Questionnaire.of(model.findCategories(), model.findQuestions()) }
        List<Long> products = api.get('/api/agile/applications').json*.productId.collect { it as Long }

        when:
        List<MaturityAssessment> scored = transaction.execute {
            products.collectMany { assessments.findAssessments(it) }
        }.findAll { it.snapshot() != null }
        Map<Long, AssessmentSnapshot> computed = scored.collectEntries { MaturityAssessment assessment ->
            [assessment.id(), AssessmentSnapshot.of(transaction.execute {
                MaturityScore.of(questionnaire, assessments.findResponses(assessment.id()))
            })]
        }

        then:
        scored.size() == 5
        scored.every { MaturityAssessment assessment ->
            AssessmentSnapshot stored = assessment.snapshot()
            AssessmentSnapshot live = computed[assessment.id()]
            assert kept(stored) == kept(live)
            true
        }
        scored.every { MaturityAssessment assessment ->
            def results = api.get("/api/agile/assessments/${assessment.id()}/results")
            AssessmentSnapshot live = computed[assessment.id()]
            assert results.status == 200
            assert [results.json.responses, results.json.overall as Double, results.json.satisfaction as Double] ==
                    [live.responses(), MaturityScale.rounded(live.overall()), MaturityScale.rounded(live.satisfaction())]
            assert results.json.categories.collectEntries { [it.categoryId as Long, it.average as Double] } ==
                    live.categories().collectEntries { [it.categoryId(), MaturityScale.rounded(it.average())] }
            true
        }
    }

    def "the sample people see what their role allows, and their notifications are recorded, not sent"() {
        given:
        long insights = productId('SAMPLE-PE-INSIGHTS')
        long accounting = productId('SAMPLE-FUND-ACCOUNTING')
        def member = api.withHeader(VIEW_AS, 'riley.sample@example.com')
        def executive = api.withHeader(VIEW_AS, 'taylor.sample@example.com')
        def owner = api.withHeader(VIEW_AS, 'alex.sample@example.com')

        when:
        def open = api.get("/api/agile/products/$insights")
        def invitations = api.get("/api/agile/products/$insights/notifications")
        def mine = member.get('/api/agile/questionnaires/mine')
        def request = api.get("/api/agile/products/$accounting/notifications").json.find { it.kind == 'REPORT_REQUEST' }
        def preview = owner.get("/api/agile/assessments/$request.assessmentId/report-request/preview")

        then:
        api.get('/api/agile/access').json.people.size() == 13
        api.get('/api/agile/access').json.people.every { it.endsWith('.sample@example.com') }
        executive.get('/api/agile/dashboard').json.totals.products == 11
        member.get('/api/agile/dashboard').status == 403
        mine.json*.productName == ['Sample Private Equity Insights']
        member.get("/api/agile/questionnaires/${mine.json[0].token}").status == 200
        open.json.current.subMap('status', 'invited', 'responded', 'resultsVisible') ==
                [status: 'IN_PROGRESS', invited: 10, responded: 3, resultsVisible: false]
        api.get("/api/agile/assessments/$open.json.current.id/results").with { [it.status, it.json.detail] } ==
                [409, RESULTS_HIDDEN]
        invitations.json.size() == 10
        invitations.json.every { it.kind == 'INVITATION' && it.delivery == 'RECORDED' && it.deliveryDetail == RECORDED }
        invitations.json.every {
            it.body.contains('[personal link, sent only to the participant]') && !it.body.contains('/agile/questionnaire/')
        }
        invitations.json*.recipient.contains('riley.sample@example.com')
        request.subMap('delivery', 'deliveryDetail', 'attachments') ==
                [delivery: 'RECORDED', deliveryDetail: RECORDED, attachments: ['XLSX', 'DOCX', 'PPTX']]
        preview.status == 200
        request.subject == preview.json.subject
        preview.json.responded >= 3 && preview.json.responded <= preview.json.invited
    }

    def "the final report of the main sample assessment downloads as a small PDF that says it is sample data"() {
        given:
        def current = api.get("/api/agile/products/${productId(ADX)}").json.current

        when:
        def reports = api.get("/api/agile/assessments/$current.id/reports")
        def content = api.get("/api/agile/reports/${reports.json[0].id}/content")

        then:
        reports.json.collect { it.subMap('fileName', 'contentType', 'note', 'uploadedBy') } ==
                [[fileName: 'Sample final report - ADX - second check.pdf', contentType: 'application/pdf',
                  note    : 'Sample data: a placeholder file, not a real report.', uploadedBy: 'casey.sample@example.com']]
        content.status == 200
        content.header('Content-Type') == 'application/pdf'
        content.header('Content-Disposition').startsWith('attachment; filename="Sample final report - ADX - second check.pdf"')
        content.body.startsWith('%PDF-1.4')
        content.body.contains('This document is sample data of ITSS COE OneView.')
        content.body.contains('Overall maturity: Defined \\(2.23/4\\)')
        content.body.contains('Work satisfaction: 3.52/5')
        content.body.length() == reports.json[0].size
    }

    private long productId(String code) {
        api.get('/api/agile/applications').json.find { it.code == code }.productId as long
    }

    private static List kept(AssessmentSnapshot snapshot) {
        [snapshot.responses(), stored(snapshot.overall()), stored(snapshot.satisfaction()),
         snapshot.categories().collect { [it.categoryId(), stored(it.average()), stored(it.unknownShare())] } as Set]
    }

    private static BigDecimal stored(Double value) {
        value == null ? null : BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP)
    }
}
