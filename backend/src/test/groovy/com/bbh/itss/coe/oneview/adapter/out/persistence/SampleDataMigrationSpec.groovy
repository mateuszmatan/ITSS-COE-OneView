package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.agile.AdxSample
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment
import com.bbh.itss.coe.oneview.domain.agile.MaturityScale
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore
import com.bbh.itss.coe.oneview.domain.agile.Questionnaire
import liquibase.Scope
import liquibase.changelog.FastCheckService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional

import java.math.RoundingMode

import static java.nio.charset.StandardCharsets.ISO_8859_1
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE
import static org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:sample-data;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa',
        'spring.liquibase.enabled=false'])
@AutoConfigureTestDatabase(replace = NONE)
@Transactional(propagation = NOT_SUPPORTED)
@Import([AgileAssessmentPersistenceAdapter, AgileModelPersistenceAdapter])
class SampleDataMigrationSpec extends MigrationSpecification {

    static final String SAMPLE_DATA = 'sample-data'
    static final String SAMPLE_CHANGESETS = '063-sample-'
    static final String MARK = 'Sample application of the local sample data; not a real BBH application.'
    static final String RECORDED = 'Recorded, not sent: no delivery address is configured for Agile COE.'
    static final Map<String, Integer> SAMPLE_ROWS = [
            DSO_PRODUCT            : 12, QA_DEPARTMENT: 5, QA_APPLICATION: 11, AGL_DEPARTMENT: 5, AGL_APPLICATION: 12,
            AGL_ROLE_ASSIGNMENT    : 14, AGL_MATURITY_ASSESSMENT: 10, AGL_ASSESSMENT_CATEGORY: 30,
            AGL_PARTICIPANT        : 107, AGL_RESPONSE: 73, AGL_RESPONSE_ANSWER: 2774, AGL_RESPONSE_COMMENT: 17,
            AGL_REPORT             : 3, AGL_NOTIFICATION: 19, AGL_METRIC: 6, AGL_METRIC_EVIDENCE: 4,
            AGL_METRIC_MEASUREMENT : 18]
    static final Map<String, String> LINES_OF_BUSINESS = [
            'AI Lab'              : 'Corporate Functions', 'Capital Partners': 'Investment Management',
            'Corporate Technology': 'Corporate Functions', 'Custody': 'Investor Services',
            'Fund Services'       : 'Investor Services']
    static final Map<String, String> PILLARS = [
            'AI Lab'              : 'Custody & Markets & AI Lab', 'Capital Partners': 'Capital Partners Technology',
            'Corporate Technology': 'Corporate Technology', 'Custody': 'Custody & Markets & AI Lab',
            'Fund Services'       : 'Fund Services & ETF']
    static final List<String> ROLES = ['ADMIN', 'AGILE_COACH', 'DEPARTMENT_HEAD', 'EXECUTIVE', 'SYSTEM_OWNER',
                                       'TEAM_MEMBER', 'TEAM_OWNER']
    static final List<String> NOTIFICATIONS = ['ASSESSMENT_REQUEST', 'INVITATION', 'REMINDER', 'REPORT_REQUEST',
                                               'REPORT_UPLOADED', 'THRESHOLD_REACHED']
    static final String ASSESSMENTS = '''SELECT P.CODE, M.ID, M.STAGE, M.RESPONSE_COUNT, M.THRESHOLD_REACHED_AT,
            DATEDIFF('DAY', CURRENT_DATE, M.DUE_ON) AS DUE_IN, DATEDIFF('DAY', CURRENT_DATE, M.VALID_UNTIL) AS VALID_FOR,
            (SELECT COUNT(*) FROM AGL_PARTICIPANT T WHERE T.ASSESSMENT_ID = M.ID) AS INVITED,
            (SELECT COUNT(*) FROM AGL_PARTICIPANT T WHERE T.ASSESSMENT_ID = M.ID AND T.COMPLETED_ON IS NOT NULL) AS COMPLETED,
            (SELECT COUNT(*) FROM AGL_RESPONSE R WHERE R.ASSESSMENT_ID = M.ID) AS RESPONSES
            FROM AGL_MATURITY_ASSESSMENT M JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID ORDER BY P.CODE, M.REQUESTED_AT'''

    @Autowired
    AgileAssessmentPersistenceAdapter assessments

    @Autowired
    AgileModelPersistenceAdapter model

    @Override
    protected String changelogFile() {
        'db/changelog/db.changelog-master.yaml'
    }

    def setup() {
        jdbc.execute('DROP ALL OBJECTS')
    }

    def "without the sample-data context the whole changelog loads nothing of the sample data"() {
        when:
        update(contexts)

        then:
        SAMPLE_ROWS.keySet().every { count(it) == 0 }
        sampleChangesets().isEmpty()
        count('AGL_QUESTION') == 38

        where:
        contexts << ['', 'none', 'test']
    }

    def "the sample-data context loads twelve labelled sample applications over the five business services"() {
        when:
        update(SAMPLE_DATA)
        def products = jdbc.queryForList('''SELECT P.CODE, P.NAME, P.DESCRIPTION, P.OWNER_TEAM, P.CONTACT_EMAIL,
                P.APOLLO_ID, D.NAME AS BUSINESS_SERVICE FROM DSO_PRODUCT P JOIN DSO_DEPARTMENT D ON D.ID = P.DEPARTMENT_ID''')

        then:
        sampleChangesets() == ['EXECUTED'] * 17
        SAMPLE_ROWS.every { table, rows -> count(table) == rows }
        products.every {
            it.NAME.startsWith('Sample ') && it.CODE.startsWith('SAMPLE-') && it.DESCRIPTION == MARK &&
                    it.OWNER_TEAM && it.CONTACT_EMAIL.endsWith('@example.com') && it.APOLLO_ID.startsWith('SAMPLE-')
        }
        (products*.APOLLO_ID as Set).size() == 12
        products.countBy { it.BUSINESS_SERVICE } == ['AI Lab'  : 2, 'Capital Partners': 2, 'Corporate Technology': 2,
                                                    'Custody' : 3, 'Fund Services': 3]
    }

    def "the sample data of QM Metrics has the lines of business and applications that take part, do not, or are hidden"() {
        when:
        update(SAMPLE_DATA)
        def applications = jdbc.queryForList('''SELECT P.CODE, A.* FROM QA_APPLICATION A
                JOIN DSO_PRODUCT P ON P.ID = A.PRODUCT_ID''')

        then:
        jdbc.queryForList('''SELECT D.NAME, Q.LINE_OF_BUSINESS FROM QA_DEPARTMENT Q
                JOIN DSO_DEPARTMENT D ON D.ID = Q.DEPARTMENT_ID''')
                .collectEntries { [it.NAME, it.LINE_OF_BUSINESS] } == LINES_OF_BUSINESS
        applications.findAll { !it.ENABLED }*.CODE == ['SAMPLE-CORPORATE-ACTIONS']
        applications.findAll { !it.VISIBLE }*.CODE == ['SAMPLE-ETF-BASKETS']
        applications.findAll { it.ENABLED }.every { it.QA_LEAD && it.SONAR_PROJECT_KEY && it.DEFECT_PROJECT_KEY }
        applications.findAll { it.COVERAGE_TARGET != null }
                .collect { [it.CODE, it.COVERAGE_TARGET, it.PASS_RATE_TARGET, it.MAX_CRITICAL_DEFECTS] } ==
                [['SAMPLE-CUSTODY-LEDGER', 85, 98, 0]]
        applications.every { it.DASHBOARD_URL == null }
        count('QA_SETTINGS') == 0
        count('QA_PANEL') == 0
    }

    def "the sample data of Agile COE has pillars, teams with a coach and people of every role"() {
        when:
        update(SAMPLE_DATA)
        def teams = jdbc.queryForList('''SELECT P.CODE, A.* FROM AGL_APPLICATION A
                JOIN DSO_PRODUCT P ON P.ID = A.PRODUCT_ID''')
        def roles = jdbc.queryForList('SELECT * FROM AGL_ROLE_ASSIGNMENT')

        then:
        jdbc.queryForList('''SELECT D.NAME, A.PILLAR FROM AGL_DEPARTMENT A
                JOIN DSO_DEPARTMENT D ON D.ID = A.DEPARTMENT_ID''').collectEntries { [it.NAME, it.PILLAR] } == PILLARS
        teams.findAll { !it.ENABLED }*.CODE == ['SAMPLE-FORECASTING']
        teams.findAll { it.ENABLED }.every {
            it.TEAM_NAME && it.FRAMEWORK in ['SCRUM', 'KANBAN', 'SAFE', 'OTHER'] && it.COACH.endsWith(' Sample') &&
                    it.COACH_EMAIL.endsWith('.sample@example.com')
        }
        (roles*.ROLE_NAME as Set).sort() == ROLES
        roles.every { it.EMAIL.endsWith('.sample@example.com') }
        roles.every { [it.PILLAR, it.DEPARTMENT_ID, it.PRODUCT_ID].count { it != null } <= 1 }
        roles.count { it.PILLAR } == 2
        roles.count { it.DEPARTMENT_ID } == 7
        roles.count { it.PRODUCT_ID } == 2
    }

    def "the sample assessments show every step of the lifecycle with dates relative to the day they are loaded"() {
        when:
        update(SAMPLE_DATA)
        def found = jdbc.queryForList(ASSESSMENTS)
        def open = found.findAll { it.STAGE == 'IN_PROGRESS' }

        then:
        found.countBy { it.STAGE } == [REQUESTED: 1, IN_PROGRESS: 3, REPORT_REQUESTED: 1, UNDER_REVIEW: 1, COMPLETED: 3,
                                       CANCELLED: 1]
        found.findAll { it.CODE == 'SAMPLE-ADX' }*.STAGE == ['COMPLETED', 'COMPLETED']
        open.collectEntries { [it.CODE, [it.DUE_IN, it.INVITED, it.COMPLETED, it.THRESHOLD_REACHED_AT != null]] } ==
                ['SAMPLE-CORPORATE-ACTIONS': [-5, 9, 4, false], 'SAMPLE-PE-INSIGHTS': [4, 10, 3, false],
                 'SAMPLE-SETTLEMENT'       : [3, 8, 6, true]]
        found.findAll { it.STAGE == 'COMPLETED' }.collect { [it.CODE, it.VALID_FOR > 0] } ==
                [['SAMPLE-ACCESS-REVIEW', false], ['SAMPLE-ADX', false], ['SAMPLE-ADX', true]]
        found.every { it.COMPLETED == it.RESPONSES }
        found.every { it.RESPONSE_COUNT == null || it.RESPONSE_COUNT == it.RESPONSES }
        found.findAll { it.RESPONSE_COUNT != null }*.STAGE as Set == ['REPORT_REQUESTED', 'UNDER_REVIEW', 'COMPLETED'] as Set
        found.findAll { it.INVITED }.every { (it.THRESHOLD_REACHED_AT != null) == (it.COMPLETED * 100 >= 70 * it.INVITED) }
        found.find { it.STAGE == 'CANCELLED' }.with { [it.INVITED, it.RESPONSES] } == [6, 0]
        found.find { it.STAGE == 'REQUESTED' }.INVITED == 0
        jdbc.queryForList('''SELECT P.CODE FROM AGL_APPLICATION A JOIN DSO_PRODUCT P ON P.ID = A.PRODUCT_ID
                WHERE A.ENABLED = 1 AND NOT EXISTS (SELECT 1 FROM AGL_MATURITY_ASSESSMENT M WHERE M.PRODUCT_ID = P.ID)
                ORDER BY P.CODE''', String) == ['SAMPLE-ETF-BASKETS', 'SAMPLE-FINANCE-REPORTING']
        count('''AGL_MATURITY_ASSESSMENT WHERE REQUESTED_AT >= CURRENT_DATE OR STARTED_AT >= CURRENT_DATE
                OR THRESHOLD_REACHED_AT >= CURRENT_DATE OR REPORT_REQUESTED_AT >= CURRENT_DATE
                OR REVIEW_STARTED_AT >= CURRENT_DATE OR COMPLETED_AT >= CURRENT_DATE OR CANCELLED_AT >= CURRENT_DATE''') == 0
        count('''AGL_MATURITY_ASSESSMENT WHERE STARTED_AT < REQUESTED_AT OR REPORT_REQUESTED_AT < THRESHOLD_REACHED_AT
                OR REVIEW_STARTED_AT < REPORT_REQUESTED_AT OR COMPLETED_AT < REVIEW_STARTED_AT
                OR VALID_UNTIL <> DATEADD('MONTH', 6, TRUNC(COMPLETED_AT))''') == 0
    }

    def "the sample participants have personal tokens and completion dates that match the anonymous responses"() {
        when:
        update(SAMPLE_DATA)
        def tokens = jdbc.queryForList('SELECT TOKEN FROM AGL_PARTICIPANT', String)

        then:
        (tokens as Set).size() == 107
        tokens.every { it ==~ /[A-Za-z0-9_-]{43}/ }
        count('''AGL_PARTICIPANT T JOIN AGL_MATURITY_ASSESSMENT M ON M.ID = T.ASSESSMENT_ID
                WHERE T.COMPLETED_ON < TRUNC(M.STARTED_AT) OR T.COMPLETED_ON >= CURRENT_DATE
                OR T.COMPLETED_ON > TRUNC(M.REPORT_REQUESTED_AT) OR T.INVITED_AT <> M.STARTED_AT''') == 0
        count('AGL_PARTICIPANT WHERE REMINDERS > 0') == 5
        count('AGL_PARTICIPANT WHERE (REMINDERS > 0) <> (REMINDED_AT IS NOT NULL) OR COMPLETED_ON IS NOT NULL AND REMINDERS > 0') == 0
        count('AGL_RESPONSE WHERE SATISFACTION NOT BETWEEN 1 AND 5 OR SUPPORT_NEEDS IS NULL OR RESPONDENT_ROLES IS NULL') == 0
        jdbc.queryForList('SELECT COUNT(*) FROM AGL_RESPONSE_ANSWER GROUP BY RESPONSE_ID', Integer) == [38] * 73
        count('AGL_RESPONSE_ANSWER WHERE ANSWER_LEVEL IS NULL') > 100
        count('AGL_RESPONSE R WHERE R.CONTACT IS NOT NULL OR R.ORGANIZATION IS NOT NULL') == 0
    }

    def "every stored snapshot of the sample data is what the scoring computes from the stored answers"() {
        given:
        update(SAMPLE_DATA)
        def questionnaire = inTransaction { Questionnaire.of(model.findCategories(), model.findQuestions()) }

        when:
        List<MaturityAssessment> scored = inTransaction {
            jdbc.queryForList('SELECT DISTINCT PRODUCT_ID FROM AGL_MATURITY_ASSESSMENT', Long)
                    .collectMany { assessments.findAssessments(it) }
        }.findAll { it.snapshot() != null }

        then:
        scored.size() == 5
        scored.every { MaturityAssessment assessment ->
            def computed = AssessmentSnapshot.of(inTransaction {
                MaturityScore.of(questionnaire, assessments.findResponses(assessment.id()))
            })
            assert snapshot(computed) == snapshot(assessment.snapshot())
            true
        }
    }

    def "the main completed sample assessment holds the ADX sample of the mockup, answer by answer"() {
        given:
        update(SAMPLE_DATA)
        def questionnaire = inTransaction { Questionnaire.of(model.findCategories(), model.findQuestions()) }
        long main = jdbc.queryForObject('''SELECT M.ID FROM AGL_MATURITY_ASSESSMENT M
                JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID
                WHERE P.CODE = 'SAMPLE-ADX' AND M.VALID_UNTIL > CURRENT_DATE''', Long)

        when:
        def stored = inTransaction { MaturityScore.of(questionnaire, assessments.findResponses(main)) }
        def adx = MaturityScore.of(questionnaire, AdxSample.responses(questionnaire))

        then:
        stored.responses() == 21
        stored.questions()*.counts() == adx.questions()*.counts()
        stored.satisfactionDistribution() == adx.satisfactionDistribution()
        stored.supportTexts().toSorted() == adx.supportTexts().toSorted()
        stored.comments().toSorted { it.text() } == adx.comments().toSorted { it.text() }
        stored.categories().collectEntries { [it.category().code(), MaturityScale.rounded(it.average())] } ==
                [VD: 2.21d, AR: 2.55d, TE: 2.54d, OL: 2.22d, TX: 2.09d, CI: 1.79d]
        [MaturityScale.rounded(stored.overall()), MaturityScale.rounded(stored.satisfaction())] == [2.23d, 3.52d]
        jdbc.queryForMap('''SELECT RESPONSE_COUNT, OVERALL_SCORE, SATISFACTION_SCORE FROM AGL_MATURITY_ASSESSMENT
                WHERE ID = ?''', main) == [RESPONSE_COUNT: 21, OVERALL_SCORE: 2.233517, SATISFACTION_SCORE: 3.523810]
        jdbc.queryForObject('''SELECT COUNT(*) FROM AGL_ASSESSMENT_CATEGORY O JOIN AGL_ASSESSMENT_CATEGORY N
                ON N.CATEGORY_ID = O.CATEGORY_ID JOIN AGL_MATURITY_ASSESSMENT E ON E.ID = O.ASSESSMENT_ID
                JOIN AGL_MATURITY_ASSESSMENT L ON L.ID = N.ASSESSMENT_ID
                WHERE L.ID = ? AND E.PRODUCT_ID = L.PRODUCT_ID AND E.ID <> L.ID AND O.AVERAGE_SCORE < N.AVERAGE_SCORE''',
                Integer, main) == 6
    }

    def "the sample notifications are recorded and not sent, and the sample reports are small files that say what they are"() {
        when:
        update(SAMPLE_DATA)
        def reports = jdbc.queryForList('SELECT FILE_NAME, CONTENT_TYPE, FILE_SIZE, CONTENT, NOTE FROM AGL_REPORT')

        then:
        jdbc.queryForList('SELECT DISTINCT KIND FROM AGL_NOTIFICATION ORDER BY KIND', String) == NOTIFICATIONS
        count("AGL_NOTIFICATION WHERE DELIVERY <> 'RECORDED' OR DELIVERY_DETAIL <> '$RECORDED'") == 0
        count("AGL_NOTIFICATION WHERE RECIPIENT NOT LIKE '%@example.com' OR CREATED_AT >= CURRENT_DATE") == 0
        jdbc.queryForObject("SELECT ATTACHMENTS FROM AGL_NOTIFICATION WHERE KIND = 'REPORT_REQUEST'", String) ==
                'XLSX,DOCX,PPTX'
        reports.every {
            String text = new String(it.CONTENT as byte[], ISO_8859_1)
            it.FILE_NAME.startsWith('Sample final report - ') && it.FILE_NAME.endsWith('.pdf') &&
                    it.CONTENT_TYPE == 'application/pdf' && it.FILE_SIZE == (it.CONTENT as byte[]).length &&
                    it.FILE_SIZE < 2000 && text.startsWith('%PDF-1.4') && text.endsWith('%%EOF\n') &&
                    text.contains('This document is sample data of ITSS COE OneView.') &&
                    it.NOTE == 'Sample data: a placeholder file, not a real report.'
        }
        count('''AGL_REPORT R JOIN AGL_MATURITY_ASSESSMENT M ON M.ID = R.ASSESSMENT_ID
                WHERE M.STAGE <> 'COMPLETED' OR R.UPLOADED_AT <> M.COMPLETED_AT OR R.UPLOADED_BY <> M.REVIEWER''') == 0
    }

    def "the sample metrics of the catalogue have a status, evidence links and measurements before today"() {
        when:
        update(SAMPLE_DATA)

        then:
        jdbc.queryForList('''SELECT P.CODE, M.METRIC_CODE, M.STATUS,
                (SELECT COUNT(*) FROM AGL_METRIC_EVIDENCE E WHERE E.METRIC_ID = M.ID) AS LINKS,
                (SELECT COUNT(*) FROM AGL_METRIC_MEASUREMENT V WHERE V.METRIC_ID = M.ID) AS MEASUREMENTS
                FROM AGL_METRIC M JOIN DSO_PRODUCT P ON P.ID = M.PRODUCT_ID ORDER BY P.CODE, M.METRIC_CODE''')
                .collect { [it.CODE, it.METRIC_CODE, it.STATUS, it.LINKS, it.MEASUREMENTS] } ==
                [['SAMPLE-ADX', 'M07', 'IMPLEMENTED', 2, 6], ['SAMPLE-ADX', 'M19', 'PLANNED', 0, 0],
                 ['SAMPLE-ADX', 'M31', 'IMPLEMENTED', 1, 5], ['SAMPLE-CUSTODY-LEDGER', 'M02', 'IMPLEMENTED', 1, 4],
                 ['SAMPLE-CUSTODY-LEDGER', 'M24', 'PLANNED', 0, 0], ['SAMPLE-SETTLEMENT', 'M17', 'NONE', 0, 3]]
        count("AGL_METRIC_EVIDENCE WHERE URL NOT LIKE 'https://%.example.com/%'") == 0
        count('AGL_METRIC_MEASUREMENT WHERE MEASURED_ON >= CURRENT_DATE') == 0
        count("AGL_METRIC WHERE STATUS = 'IMPLEMENTED' AND IMPLEMENTED_SINCE >= CURRENT_DATE") == 0
    }

    def "rolling the sample data back removes exactly its rows and leaves the rows of real applications as they were"() {
        given:
        update('')
        realApplication()
        def before = contents()

        when:
        update(SAMPLE_DATA)

        then:
        sampleChangesets() == ['EXECUTED'] * 17
        SAMPLE_ROWS.keySet().every { !before[it].isEmpty() }
        SAMPLE_ROWS.every { table, rows -> count(table) == before[table].size() + rows }

        when:
        rollBackSampleData()

        then:
        sampleChangesets().isEmpty()
        contents() == before

        when:
        update(SAMPLE_DATA)

        then:
        sampleChangesets() == ['EXECUTED'] * 17
        SAMPLE_ROWS.every { table, rows -> count(table) == before[table].size() + rows }
    }

    def "the sample data is skipped, not failed, on a database that already holds #clash, and rolls back without a trace"() {
        given:
        update('')
        realApplication()
        taken.each { jdbc.update(it) }
        def before = contents()

        when:
        update(SAMPLE_DATA)

        then:
        sampleChangesets() == ['MARK_RAN'] * 17
        contents() == before

        when:
        rollBackSampleData()

        then:
        sampleChangesets().isEmpty()
        contents() == before

        where:
        clash                                           | taken
        'one of its product codes'                      | ["UPDATE DSO_PRODUCT SET CODE = 'SAMPLE-ADX'"]
        'one of its product names in another case'      | ["UPDATE DSO_PRODUCT SET NAME = 'SAMPLE CUSTODY LEDGER'"]
        'one of its Apollo IDs in another case'         | ["UPDATE DSO_PRODUCT SET APOLLO_ID = 'sample-1004'"]
        'a line of business of a BBH business service'  | ["""INSERT INTO QA_DEPARTMENT (DEPARTMENT_ID, LINE_OF_BUSINESS, CREATED_AT, UPDATED_AT)
                                                               SELECT ID, 'Investor Services', SYSDATE, SYSDATE FROM DSO_DEPARTMENT WHERE NAME = 'Custody'"""]
        'a pillar of a BBH business service'            | ["""INSERT INTO AGL_DEPARTMENT (DEPARTMENT_ID, PILLAR, CREATED_AT, UPDATED_AT)
                                                               SELECT ID, 'Custody & Markets & AI Lab', SYSDATE, SYSDATE FROM DSO_DEPARTMENT WHERE NAME = 'AI Lab'"""]
        'a role of one of its people'                   | ["UPDATE AGL_ROLE_ASSIGNMENT SET EMAIL = 'Casey.Sample@example.com'"]
        'a renamed BBH business service'                | ["UPDATE DSO_DEPARTMENT SET NAME = 'Custody Services' WHERE NAME = 'Custody'"]
        'a questionnaire without one of the questions'  | ["DELETE FROM AGL_QUESTION WHERE CODE = 'Q52'"]
    }

    private void update(String contexts) {
        Scope.currentScope.getSingleton(FastCheckService).clearCache()
        liquibase.update(contexts)
    }

    private void rollBackSampleData() {
        liquibase.rollback(executedSince(SAMPLE_CHANGESETS), SAMPLE_DATA)
        Scope.currentScope.getSingleton(FastCheckService).clearCache()
    }

    private List<String> sampleChangesets() {
        jdbc.queryForList('SELECT EXECTYPE FROM DATABASECHANGELOG WHERE ID LIKE ?', String, SAMPLE_CHANGESETS + '%')
    }

    private int count(String rows) {
        jdbc.queryForObject("SELECT COUNT(*) FROM $rows".toString(), Integer)
    }

    private Map<String, List<List<Object>>> contents() {
        jdbc.queryForList("""SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'
                AND TABLE_TYPE = 'BASE TABLE' AND TABLE_NAME NOT LIKE 'DATABASECHANGELOG%'""", String)
                .collectEntries { String table ->
                    [table, jdbc.queryForList("SELECT * FROM $table".toString())
                            .collect { row -> row.values().collect { it instanceof byte[] ? it.toList() : it } }
                            .sort { it.toString() }]
                }
    }

    private static List snapshot(AssessmentSnapshot snapshot) {
        [snapshot.responses(), stored(snapshot.overall()), stored(snapshot.satisfaction()),
         snapshot.categories().collect { [it.categoryId(), stored(it.average()), stored(it.unknownShare())] } as Set]
    }

    private static BigDecimal stored(Double value) {
        value == null ? null : BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP)
    }

    private void realApplication() {
        long markets = insert('DSO_DEPARTMENT', [NAME: 'Markets'])
        long ledger = insert('DSO_PRODUCT', [CODE: 'LEDGER', NAME: 'Ledger', DEPARTMENT_ID: markets, APOLLO_ID: 'APM-77'])
        long category = jdbc.queryForObject("SELECT ID FROM AGL_CATEGORY WHERE CODE = 'VD'", Long)
        long question = jdbc.queryForObject("SELECT ID FROM AGL_QUESTION WHERE CODE = 'Q10'", Long)
        jdbc.update('''INSERT INTO QA_DEPARTMENT (DEPARTMENT_ID, LINE_OF_BUSINESS, CREATED_AT, UPDATED_AT)
                VALUES (?, 'Investor Services', SYSDATE, SYSDATE)''', markets)
        jdbc.update('''INSERT INTO AGL_DEPARTMENT (DEPARTMENT_ID, PILLAR, CREATED_AT, UPDATED_AT)
                VALUES (?, 'Custody & Markets & AI Lab', SYSDATE, SYSDATE)''', markets)
        jdbc.update('''INSERT INTO QA_APPLICATION (PRODUCT_ID, ENABLED, QA_LEAD, CREATED_AT, UPDATED_AT)
                VALUES (?, 1, 'Anna Lead', SYSDATE, SYSDATE)''', ledger)
        jdbc.update('''INSERT INTO AGL_APPLICATION (PRODUCT_ID, ENABLED, TEAM_NAME, COACH, CREATED_AT, UPDATED_AT)
                VALUES (?, 1, 'Ledger', 'Ewa Coach', SYSDATE, SYSDATE)''', ledger)
        insert('AGL_ROLE_ASSIGNMENT', [EMAIL: 'ewa.coach@bbh.com', ROLE_NAME: 'AGILE_COACH'])
        long assessment = insert('AGL_MATURITY_ASSESSMENT', [
                PRODUCT_ID       : ledger, STAGE: 'COMPLETED', REQUESTED_AT: new Date(0L), REQUESTED_BY: 'anna@bbh.com',
                THRESHOLD_PERCENT: 70, RESPONSE_COUNT: 1, OVERALL_SCORE: 3.00, SATISFACTION_SCORE: 4.00])
        jdbc.update('''INSERT INTO AGL_ASSESSMENT_CATEGORY (ASSESSMENT_ID, CATEGORY_ID, AVERAGE_SCORE, UNKNOWN_SHARE)
                VALUES (?, ?, 3.00, 0)''', assessment, category)
        jdbc.update('''INSERT INTO AGL_PARTICIPANT (ASSESSMENT_ID, EMAIL, TOKEN, INVITED_AT, COMPLETED_ON)
                VALUES (?, 'jan@bbh.com', 'ledger-token-0123456789-0123456789-0123456789', SYSDATE, SYSDATE)''',
                assessment)
        jdbc.update("INSERT INTO AGL_RESPONSE (ID, ASSESSMENT_ID, SATISFACTION, SUPPORT_NEEDS) VALUES (77, ?, 4, 'No')",
                assessment)
        jdbc.update('INSERT INTO AGL_RESPONSE_ANSWER (RESPONSE_ID, QUESTION_ID, ANSWER_LEVEL) VALUES (77, ?, 3)', question)
        jdbc.update("INSERT INTO AGL_RESPONSE_COMMENT (RESPONSE_ID, CATEGORY_ID, COMMENT_TEXT) VALUES (77, ?, 'Fine')",
                category)
        jdbc.update('''INSERT INTO AGL_REPORT (ASSESSMENT_ID, FILE_NAME, CONTENT_TYPE, FILE_SIZE, CONTENT, UPLOADED_BY,
                UPLOADED_AT) VALUES (?, 'Ledger.pdf', 'application/pdf', 5, X'255044462D', 'ewa.coach@bbh.com', SYSDATE)''',
                assessment)
        jdbc.update('''INSERT INTO AGL_NOTIFICATION (PRODUCT_ID, ASSESSMENT_ID, KIND, RECIPIENT, SUBJECT, BODY, DELIVERY,
                CREATED_AT) VALUES (?, ?, 'REMINDER', 'jan@bbh.com', 'Reminder', 'Please respond', 'SENT', SYSDATE)''',
                ledger, assessment)
        long metric = insert('AGL_METRIC', [PRODUCT_ID: ledger, METRIC_CODE: 'M07', STATUS: 'IMPLEMENTED'])
        jdbc.update("INSERT INTO AGL_METRIC_EVIDENCE (METRIC_ID, POSITION, URL) VALUES (?, 0, 'https://jira.bbh.com/ledger')",
                metric)
        jdbc.update('INSERT INTO AGL_METRIC_MEASUREMENT (METRIC_ID, MEASURED_ON, MEASURED_VALUE) VALUES (?, SYSDATE, 12.5)',
                metric)
    }
}
