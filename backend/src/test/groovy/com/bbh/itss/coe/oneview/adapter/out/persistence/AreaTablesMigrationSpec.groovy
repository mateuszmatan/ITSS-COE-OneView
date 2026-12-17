package com.bbh.itss.coe.oneview.adapter.out.persistence

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.annotation.Transactional

import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE
import static org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:area-tables;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa',
        'spring.liquibase.enabled=false'])
@AutoConfigureTestDatabase(replace = NONE)
@Transactional(propagation = NOT_SUPPORTED)
class AreaTablesMigrationSpec extends MigrationSpecification {

    static final List<String> AREA_TABLES = ['QA_SETTINGS', 'QA_APPLICATION', 'AGL_APPLICATION', 'AGL_ASSESSMENT',
                                             'AGL_ASSESSMENT_LEVEL']
    static final List<String> QM_METRICS_TABLES = ['QA_DEPARTMENT', 'QA_PANEL']
    static final List<String> GRAFANA_COLUMNS = ['DASHBOARD_URL', 'DASHBOARD_VARIABLE']
    static final List<String> FORMER_ASSESSMENT_TABLES = ['AGL_ASSESSMENT', 'AGL_ASSESSMENT_LEVEL']
    static final List<String> AGILE_COE_TABLES = ['AGL_SETTINGS', 'AGL_DEPARTMENT', 'AGL_CATEGORY', 'AGL_QUESTION',
                                                  'AGL_QUESTION_VARIANT', 'AGL_MATURITY_ASSESSMENT',
                                                  'AGL_ASSESSMENT_CATEGORY', 'AGL_PARTICIPANT', 'AGL_RESPONSE',
                                                  'AGL_RESPONSE_ANSWER', 'AGL_RESPONSE_COMMENT', 'AGL_REPORT',
                                                  'AGL_NOTIFICATION', 'AGL_ROLE_ASSIGNMENT', 'AGL_ROLE_PERMISSION',
                                                  'AGL_METRIC', 'AGL_METRIC_EVIDENCE', 'AGL_METRIC_MEASUREMENT']
    static final List<String> CATEGORIES = ['VD', 'AR', 'TE', 'OL', 'TX', 'CI']
    static final Map<String, Integer> QUESTIONS_PER_CATEGORY = [VD: 6, AR: 4, TE: 9, OL: 9, TX: 6, CI: 4]
    static final List<String> QUESTIONS = ((10..52) - [16, 21, 31, 41, 48]).collect { "Q$it".toString() }
    static final String NEW_SETTINGS = '''INSERT INTO AGL_SETTINGS (ID, PARTICIPATION_THRESHOLD, VALIDITY_MONTHS,
            REMINDER_AFTER_DAYS, RESPONSE_DAYS, CREATED_AT, UPDATED_AT) VALUES (?, ?, ?, ?, ?, SYSDATE, SYSDATE)'''
    static final String NEW_PERMISSION = 'INSERT INTO AGL_ROLE_PERMISSION (ROLE_NAME, PERMISSION, ALLOWED) VALUES (?, ?, ?)'

    @Override
    protected String changelogFile() {
        'db/changelog/db.changelog-master.yaml'
    }

    def "047 adds the QM Metrics and agile tables, 048 the business service and application of each action, and both roll back"() {
        given:
        liquibase.update('')
        rollBackSince('047-')
        jdbc.update('''INSERT INTO DSO_ACTION_LOG (CREATED_AT, USERNAME, USER_DISPLAY_NAME, ACTION_TYPE, RESOURCE_TYPE, RESOURCE_NAME, STATUS)
                VALUES (SYSDATE, 'anna', 'Anna', 'CREATE_PRODUCT', 'PRODUCT', 'Ledger', 'SUCCESS')''')
        long action = jdbc.queryForObject('SELECT MAX(ID) FROM DSO_ACTION_LOG', Long)

        expect:
        tables().disjoint(AREA_TABLES)
        !columns('DSO_ACTION_LOG').contains('PRODUCT_ID')

        when:
        liquibase.update('')

        then:
        tables().containsAll(AREA_TABLES)
        columns('DSO_ACTION_LOG').containsAll(['DEPARTMENT_ID', 'PRODUCT_ID'])
        jdbc.queryForMap('SELECT DEPARTMENT_ID, PRODUCT_ID FROM DSO_ACTION_LOG WHERE ID = ?', action) ==
                [DEPARTMENT_ID: null, PRODUCT_ID: null]

        when:
        rollBackSince('047-')

        then:
        tables().disjoint(AREA_TABLES)
        !columns('DSO_ACTION_LOG').contains('DEPARTMENT_ID')
        jdbc.queryForObject('SELECT RESOURCE_NAME FROM DSO_ACTION_LOG WHERE ID = ?', String, action) == 'Ledger'
    }

    def "the area tables keep one row of BBH targets, flags of 0 or 1, known frameworks, levels from 1 to 5 and rows of existing products"() {
        given:
        liquibase.update('')
        long product = insert('DSO_PRODUCT', [CODE: 'LEDGER', NAME: 'Ledger'])
        long assessment = insert('AGL_ASSESSMENT', [PRODUCT_ID: product, ASSESSED_ON: new java.sql.Date(0L),
                                                    ASSESSOR: 'Ewa'])

        when:
        jdbc.update("""INSERT INTO QA_SETTINGS (ID, COVERAGE_TARGET, PASS_RATE_TARGET, MAX_CRITICAL_DEFECTS, CREATED_AT,
                UPDATED_AT) VALUES (2, 80, 95, 0, SYSDATE, SYSDATE)""")

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update('INSERT INTO QA_APPLICATION (PRODUCT_ID, ENABLED, CREATED_AT, UPDATED_AT) VALUES (?, 2, SYSDATE, SYSDATE)',
                product)

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update('INSERT INTO AGL_APPLICATION (PRODUCT_ID, ENABLED, CREATED_AT, UPDATED_AT) VALUES (?, 2, SYSDATE, SYSDATE)',
                product)

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update("""INSERT INTO AGL_APPLICATION (PRODUCT_ID, FRAMEWORK, CREATED_AT, UPDATED_AT)
                VALUES (?, 'XP', SYSDATE, SYSDATE)""", product)

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update("INSERT INTO AGL_ASSESSMENT_LEVEL (ASSESSMENT_ID, DIMENSION, LEVEL_REACHED) VALUES (?, 'TEAM', 6)",
                assessment)

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update('INSERT INTO QA_APPLICATION (PRODUCT_ID, CREATED_AT, UPDATED_AT) VALUES (999999, SYSDATE, SYSDATE)')

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update("INSERT INTO AGL_ASSESSMENT_LEVEL (ASSESSMENT_ID, DIMENSION, LEVEL_REACHED) VALUES (?, 'TEAM', 5)",
                assessment)
        jdbc.update('DELETE FROM DSO_PRODUCT WHERE ID = ?', product)

        then:
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_ASSESSMENT_LEVEL', Integer) == 0
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_ASSESSMENT', Integer) == 0
    }

    def "060 lets applications be hidden and adds the Grafana settings, the lines of business and the panels, and rolls back"() {
        given:
        liquibase.update('')
        rollBackSince('060-')
        jdbc.update('DELETE FROM QA_SETTINGS')
        long product = insert('DSO_PRODUCT', [CODE: 'QMHIDE', NAME: 'Hidden Ledger'])
        jdbc.update('INSERT INTO QA_APPLICATION (PRODUCT_ID, ENABLED, CREATED_AT, UPDATED_AT) VALUES (?, 1, SYSDATE, SYSDATE)',
                product)
        jdbc.update("""INSERT INTO QA_SETTINGS (ID, COVERAGE_TARGET, PASS_RATE_TARGET, MAX_CRITICAL_DEFECTS, CREATED_AT,
                UPDATED_AT) VALUES (1, 75, 90, 2, SYSDATE, SYSDATE)""")

        expect:
        tables().disjoint(QM_METRICS_TABLES)
        !columns('QA_APPLICATION').contains('VISIBLE')
        columns('QA_SETTINGS').disjoint(GRAFANA_COLUMNS)

        when:
        liquibase.update('')

        then: 'the applications that were there stay visible and the BBH targets keep their values'
        tables().containsAll(QM_METRICS_TABLES)
        !nullable('QA_APPLICATION', 'VISIBLE')
        jdbc.queryForMap('SELECT ENABLED, VISIBLE FROM QA_APPLICATION WHERE PRODUCT_ID = ?', product) ==
                [ENABLED: 1, VISIBLE: 1]
        jdbc.queryForMap('SELECT COVERAGE_TARGET, PASS_RATE_TARGET, MAX_CRITICAL_DEFECTS, DASHBOARD_URL, ' +
                'DASHBOARD_VARIABLE FROM QA_SETTINGS') ==
                [COVERAGE_TARGET   : 75, PASS_RATE_TARGET: 90, MAX_CRITICAL_DEFECTS: 2, DASHBOARD_URL: null,
                 DASHBOARD_VARIABLE: null]
        nullable('QA_SETTINGS', 'DASHBOARD_URL')
        nullable('QA_SETTINGS', 'DASHBOARD_VARIABLE')
        columns('QA_DEPARTMENT') as Set ==
                ['DEPARTMENT_ID', 'LINE_OF_BUSINESS', 'CREATED_AT', 'UPDATED_AT', 'VERSION'] as Set
        nullable('QA_DEPARTMENT', 'LINE_OF_BUSINESS')
        columns('QA_PANEL') as Set ==
                ['CHART', 'PANEL_ID', 'DASHBOARD_URL', 'CREATED_AT', 'UPDATED_AT', 'VERSION'] as Set
        !nullable('QA_PANEL', 'PANEL_ID')
        nullable('QA_PANEL', 'DASHBOARD_URL')

        when:
        jdbc.update('UPDATE QA_APPLICATION SET VISIBLE = 0 WHERE PRODUCT_ID = ?', product)
        jdbc.update("""UPDATE QA_SETTINGS SET DASHBOARD_URL = 'https://grafana.bbh.com/d/qm/quality',
                DASHBOARD_VARIABLE = 'apollo_id'""")
        jdbc.update("""INSERT INTO QA_PANEL (CHART, PANEL_ID, CREATED_AT, UPDATED_AT)
                VALUES ('OPEN_DEFECTS', 12, SYSDATE, SYSDATE)""")
        rollBackSince('060-')

        then: 'what was there before 060 is still there'
        tables().disjoint(QM_METRICS_TABLES)
        !columns('QA_APPLICATION').contains('VISIBLE')
        columns('QA_SETTINGS').disjoint(GRAFANA_COLUMNS)
        jdbc.queryForObject('SELECT ENABLED FROM QA_APPLICATION WHERE PRODUCT_ID = ?', Integer, product) == 1
        jdbc.queryForMap('SELECT COVERAGE_TARGET, PASS_RATE_TARGET, MAX_CRITICAL_DEFECTS FROM QA_SETTINGS') ==
                [COVERAGE_TARGET: 75, PASS_RATE_TARGET: 90, MAX_CRITICAL_DEFECTS: 2]

        when:
        liquibase.update('')

        then: 'and 060 runs again on the rolled back database'
        tables().containsAll(QM_METRICS_TABLES)
        jdbc.queryForObject('SELECT VISIBLE FROM QA_APPLICATION WHERE PRODUCT_ID = ?', Integer, product) == 1
        jdbc.queryForObject('SELECT COUNT(*) FROM QA_PANEL', Integer) == 0

        cleanup:
        jdbc.update('DELETE FROM QA_SETTINGS')
        jdbc.update('DELETE FROM DSO_PRODUCT WHERE CODE = ?', 'QMHIDE')
    }

    def "the QM Metrics tables keep visible at 0 or 1, panel ids above 0, one panel per chart and lines of business of existing business services"() {
        given:
        liquibase.update('')
        long product = insert('DSO_PRODUCT', [CODE: 'QMCHECK', NAME: 'Checked Ledger'])
        long department = insert('DSO_DEPARTMENT', [NAME: 'Quality Checks'])

        when:
        jdbc.update('INSERT INTO QA_APPLICATION (PRODUCT_ID, VISIBLE, CREATED_AT, UPDATED_AT) VALUES (?, 2, SYSDATE, SYSDATE)',
                product)

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update('INSERT INTO QA_APPLICATION (PRODUCT_ID, VISIBLE, CREATED_AT, UPDATED_AT) VALUES (?, 0, SYSDATE, SYSDATE)',
                product)

        then:
        jdbc.queryForMap('SELECT ENABLED, VISIBLE FROM QA_APPLICATION WHERE PRODUCT_ID = ?', product) ==
                [ENABLED: 0, VISIBLE: 0]

        when:
        jdbc.update("INSERT INTO QA_PANEL (CHART, PANEL_ID, CREATED_AT, UPDATED_AT) VALUES ('OPEN_DEFECTS', 0, SYSDATE, SYSDATE)")

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update("INSERT INTO QA_PANEL (CHART, CREATED_AT, UPDATED_AT) VALUES ('OPEN_DEFECTS', SYSDATE, SYSDATE)")

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update("INSERT INTO QA_PANEL (CHART, PANEL_ID, CREATED_AT, UPDATED_AT) VALUES ('OPEN_DEFECTS', 12, SYSDATE, SYSDATE)")
        jdbc.update("INSERT INTO QA_PANEL (CHART, PANEL_ID, CREATED_AT, UPDATED_AT) VALUES ('OPEN_DEFECTS', 13, SYSDATE, SYSDATE)")

        then:
        thrown(DataIntegrityViolationException)
        jdbc.queryForMap('SELECT PANEL_ID, DASHBOARD_URL, VERSION FROM QA_PANEL') ==
                [PANEL_ID: 12, DASHBOARD_URL: null, VERSION: 0]

        when:
        jdbc.update('INSERT INTO QA_DEPARTMENT (DEPARTMENT_ID, CREATED_AT, UPDATED_AT) VALUES (999999, SYSDATE, SYSDATE)')

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update("""INSERT INTO QA_DEPARTMENT (DEPARTMENT_ID, LINE_OF_BUSINESS, CREATED_AT, UPDATED_AT)
                VALUES (?, 'Investor Services', SYSDATE, SYSDATE)""", department)
        jdbc.update("""INSERT INTO QA_DEPARTMENT (DEPARTMENT_ID, LINE_OF_BUSINESS, CREATED_AT, UPDATED_AT)
                VALUES (?, 'Markets', SYSDATE, SYSDATE)""", department)

        then:
        thrown(DataIntegrityViolationException)
        jdbc.queryForObject('SELECT LINE_OF_BUSINESS FROM QA_DEPARTMENT WHERE DEPARTMENT_ID = ?', String, department) ==
                'Investor Services'

        when:
        jdbc.update('DELETE FROM DSO_DEPARTMENT WHERE ID = ?', department)

        then:
        jdbc.queryForObject('SELECT COUNT(*) FROM QA_DEPARTMENT', Integer) == 0

        cleanup:
        jdbc.update('DELETE FROM QA_PANEL')
        jdbc.update('DELETE FROM DSO_DEPARTMENT WHERE NAME = ?', 'Quality Checks')
        jdbc.update('DELETE FROM DSO_PRODUCT WHERE CODE = ?', 'QMCHECK')
    }

    def "061 adds the Agile COE tables and the e-mail of the coach, 062 the 6 categories and 38 questions, and both roll back"() {
        given:
        liquibase.update('')
        rollBackSince('061-')
        long product = insert('DSO_PRODUCT', [CODE: 'AGLCOE', NAME: 'Agile Ledger'])
        jdbc.update("""INSERT INTO AGL_APPLICATION (PRODUCT_ID, ENABLED, TEAM_NAME, COACH, CREATED_AT, UPDATED_AT)
                VALUES (?, 1, 'Ledger Squad', 'Ewa', SYSDATE, SYSDATE)""", product)
        long former = insert('AGL_ASSESSMENT', [PRODUCT_ID: product, ASSESSED_ON: new java.sql.Date(0L), ASSESSOR: 'Ewa'])
        jdbc.update("INSERT INTO AGL_ASSESSMENT_LEVEL (ASSESSMENT_ID, DIMENSION, LEVEL_REACHED) VALUES (?, 'TEAM', 3)", former)

        expect:
        tables().disjoint(AGILE_COE_TABLES)
        !columns('AGL_APPLICATION').contains('COACH_EMAIL')

        when:
        liquibase.update('')

        then: 'the teams that were there keep their values and have no e-mail of the coach yet'
        tables().containsAll(AGILE_COE_TABLES)
        nullable('AGL_APPLICATION', 'COACH_EMAIL')
        jdbc.queryForMap('SELECT ENABLED, TEAM_NAME, COACH, COACH_EMAIL FROM AGL_APPLICATION WHERE PRODUCT_ID = ?', product) ==
                [ENABLED: 1, TEAM_NAME: 'Ledger Squad', COACH: 'Ewa', COACH_EMAIL: null]

        and: 'the former assessments stay in the database untouched'
        tables().containsAll(FORMER_ASSESSMENT_TABLES)
        jdbc.queryForMap('SELECT ASSESSOR, LEVEL_REACHED FROM AGL_ASSESSMENT JOIN AGL_ASSESSMENT_LEVEL ' +
                'ON ASSESSMENT_ID = ID WHERE ID = ?', former) == [ASSESSOR: 'Ewa', LEVEL_REACHED: 3]

        and: 'the questionnaire is there, everything else starts empty'
        jdbc.queryForList('SELECT CODE FROM AGL_CATEGORY ORDER BY POSITION', String) == CATEGORIES
        jdbc.queryForList('SELECT POSITION FROM AGL_CATEGORY ORDER BY POSITION', Integer) == [1, 2, 3, 4, 5, 6]
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_CATEGORY WHERE ACTIVE = 1 AND DESCRIPTION IS NOT NULL', Integer) == 6
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_QUESTION', Integer) == 38
        jdbc.queryForList('SELECT CODE FROM AGL_QUESTION ORDER BY CODE', String) == QUESTIONS
        questionsPerCategory() == QUESTIONS_PER_CATEGORY
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_QUESTION WHERE ACTIVE = 1 AND VERSION = 0', Integer) == 38
        jdbc.queryForObject('SELECT COUNT(*) FROM (SELECT CATEGORY_ID, POSITION FROM AGL_QUESTION ' +
                'GROUP BY CATEGORY_ID, POSITION HAVING COUNT(*) > 1)', Integer) == 0
        (AGILE_COE_TABLES - ['AGL_CATEGORY', 'AGL_QUESTION']).every {
            jdbc.queryForObject("SELECT COUNT(*) FROM $it".toString(), Integer) == 0
        }

        when:
        jdbc.update("UPDATE AGL_APPLICATION SET COACH_EMAIL = 'ewa.coach@bbh.com' WHERE PRODUCT_ID = ?", product)
        jdbc.update(NEW_SETTINGS, 1, 70, 6, 7, 14)
        insert('AGL_ROLE_ASSIGNMENT', [EMAIL: 'anna@bbh.com', ROLE_NAME: 'SYSTEM_OWNER', PRODUCT_ID: product])
        rollBackSince('061-')

        then: 'what was there before 061 is still there'
        tables().disjoint(AGILE_COE_TABLES)
        !columns('AGL_APPLICATION').contains('COACH_EMAIL')
        jdbc.queryForMap('SELECT ENABLED, TEAM_NAME, COACH FROM AGL_APPLICATION WHERE PRODUCT_ID = ?', product) ==
                [ENABLED: 1, TEAM_NAME: 'Ledger Squad', COACH: 'Ewa']
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_ASSESSMENT_LEVEL WHERE ASSESSMENT_ID = ?', Integer, former) == 1

        when:
        liquibase.update('')

        then: 'and 061 and 062 run again on the rolled back database'
        tables().containsAll(AGILE_COE_TABLES)
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_CATEGORY', Integer) == 6
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_QUESTION', Integer) == 38
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_SETTINGS', Integer) == 0
        jdbc.queryForObject('SELECT COACH_EMAIL FROM AGL_APPLICATION WHERE PRODUCT_ID = ?', String, product) == null

        cleanup:
        jdbc.update('DELETE FROM DSO_PRODUCT WHERE CODE = ?', 'AGLCOE')
    }

    def "settings of Agile COE with #column at #value are refused by the database"() {
        given:
        liquibase.update('')
        def row = [ID: 1, PARTICIPATION_THRESHOLD: 70, VALIDITY_MONTHS: 6, REMINDER_AFTER_DAYS: 7, RESPONSE_DAYS: 14] +
                [(column): value]

        when:
        jdbc.update(NEW_SETTINGS, row.ID, row.PARTICIPATION_THRESHOLD, row.VALIDITY_MONTHS, row.REMINDER_AFTER_DAYS,
                row.RESPONSE_DAYS)

        then:
        thrown(DataIntegrityViolationException)
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_SETTINGS', Integer) == 0

        where:
        column                    | value
        'ID'                      | 2
        'PARTICIPATION_THRESHOLD' | 0
        'PARTICIPATION_THRESHOLD' | 101
        'VALIDITY_MONTHS'         | 0
        'VALIDITY_MONTHS'         | 61
        'REMINDER_AFTER_DAYS'     | 0
        'REMINDER_AFTER_DAYS'     | 91
        'RESPONSE_DAYS'           | 0
        'RESPONSE_DAYS'           | 181
    }

    def "the settings of Agile COE take the limits themselves and are one row"() {
        given:
        liquibase.update('')

        when:
        jdbc.update(NEW_SETTINGS, 1, 100, 60, 90, 180)

        then:
        jdbc.queryForMap('SELECT COACH_EMAIL, PORTAL_URL, INVITATION_TEXT, VERSION FROM AGL_SETTINGS') ==
                [COACH_EMAIL: null, PORTAL_URL: null, INVITATION_TEXT: null, VERSION: 0]

        when:
        jdbc.update(NEW_SETTINGS, 1, 70, 6, 7, 14)

        then:
        thrown(DataIntegrityViolationException)

        cleanup:
        jdbc.update('DELETE FROM AGL_SETTINGS')
    }

    def "the Agile COE tables keep pillars of existing departments, known roles for existing departments and products, and one answer per role and permission"() {
        given:
        liquibase.update('')
        long department = insert('DSO_DEPARTMENT', [NAME: 'Agile Checks'])
        long product = insert('DSO_PRODUCT', [CODE: 'AGLCHECK', NAME: 'Checked Squad'])

        when:
        jdbc.update('INSERT INTO AGL_DEPARTMENT (DEPARTMENT_ID, CREATED_AT, UPDATED_AT) VALUES (999999, SYSDATE, SYSDATE)')

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update("""INSERT INTO AGL_DEPARTMENT (DEPARTMENT_ID, PILLAR, CREATED_AT, UPDATED_AT)
                VALUES (?, 'IT Shared Services', SYSDATE, SYSDATE)""", department)
        jdbc.update("""INSERT INTO AGL_DEPARTMENT (DEPARTMENT_ID, PILLAR, CREATED_AT, UPDATED_AT)
                VALUES (?, 'Other', SYSDATE, SYSDATE)""", department)

        then:
        thrown(DataIntegrityViolationException)
        jdbc.queryForMap('SELECT PILLAR, VERSION FROM AGL_DEPARTMENT WHERE DEPARTMENT_ID = ?', department) ==
                [PILLAR: 'IT Shared Services', VERSION: 0]

        when:
        insert('AGL_ROLE_ASSIGNMENT', [EMAIL: 'anna@bbh.com', ROLE_NAME: 'SCRUM_MASTER'])

        then:
        thrown(DataIntegrityViolationException)

        when:
        insert('AGL_ROLE_ASSIGNMENT', [EMAIL: 'anna@bbh.com', ROLE_NAME: 'DEPARTMENT_HEAD', DEPARTMENT_ID: 999999L])

        then:
        thrown(DataIntegrityViolationException)

        when:
        insert('AGL_ROLE_ASSIGNMENT', [EMAIL: 'anna@bbh.com', ROLE_NAME: 'SYSTEM_OWNER', PRODUCT_ID: 999999L])

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update(NEW_PERMISSION, 'TEAM_MEMBER', 'VIEW_RESULTS', 2)

        then:
        thrown(DataIntegrityViolationException)

        when:
        jdbc.update(NEW_PERMISSION, 'TEAM_MEMBER', 'VIEW_RESULTS', 1)
        jdbc.update(NEW_PERMISSION, 'TEAM_MEMBER', 'VIEW_RESULTS', 0)

        then:
        thrown(DataIntegrityViolationException)
        jdbc.queryForObject('SELECT ALLOWED FROM AGL_ROLE_PERMISSION', Integer) == 1

        when:
        jdbc.update("""INSERT INTO AGL_APPLICATION (PRODUCT_ID, COACH_EMAIL, CREATED_AT, UPDATED_AT)
                VALUES (?, 'ewa.coach@bbh.com', SYSDATE, SYSDATE)""", product)
        insert('AGL_ROLE_ASSIGNMENT', [EMAIL: 'anna@bbh.com', ROLE_NAME: 'AGILE_COACH'])
        insert('AGL_ROLE_ASSIGNMENT', [EMAIL: 'anna@bbh.com', ROLE_NAME: 'EXECUTIVE', PILLAR: 'IT Shared Services'])
        insert('AGL_ROLE_ASSIGNMENT', [EMAIL: 'anna@bbh.com', ROLE_NAME: 'DEPARTMENT_HEAD', DEPARTMENT_ID: department])
        insert('AGL_ROLE_ASSIGNMENT', [EMAIL: 'anna@bbh.com', ROLE_NAME: 'SYSTEM_OWNER', PRODUCT_ID: product])
        jdbc.update('DELETE FROM DSO_PRODUCT WHERE ID = ?', product)
        jdbc.update('DELETE FROM DSO_DEPARTMENT WHERE ID = ?', department)

        then: 'a deleted department or product takes what belongs to it along, the other roles stay'
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_DEPARTMENT', Integer) == 0
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_APPLICATION WHERE PRODUCT_ID = ?', Integer, product) == 0
        jdbc.queryForList('SELECT ROLE_NAME FROM AGL_ROLE_ASSIGNMENT ORDER BY ROLE_NAME', String) ==
                ['AGILE_COACH', 'EXECUTIVE']

        cleanup:
        jdbc.update('DELETE FROM AGL_ROLE_ASSIGNMENT')
        jdbc.update('DELETE FROM AGL_ROLE_PERMISSION')
        jdbc.update('DELETE FROM DSO_DEPARTMENT WHERE NAME = ?', 'Agile Checks')
        jdbc.update('DELETE FROM DSO_PRODUCT WHERE CODE = ?', 'AGLCHECK')
    }

    private Map<String, Integer> questionsPerCategory() {
        jdbc.queryForList('SELECT C.CODE, COUNT(*) AS QUESTIONS FROM AGL_QUESTION Q JOIN AGL_CATEGORY C ' +
                'ON C.ID = Q.CATEGORY_ID GROUP BY C.CODE').collectEntries { [(it.CODE): it.QUESTIONS as int] }
    }
}
