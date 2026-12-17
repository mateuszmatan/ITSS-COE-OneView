package com.bbh.itss.coe.oneview.frontend.regression

import com.bbh.itss.coe.oneview.frontend.support.AgileStub
import com.bbh.itss.coe.oneview.frontend.support.OneViewStubApi
import com.bbh.itss.coe.oneview.frontend.support.OvSpecification
import com.microsoft.playwright.Locator
import com.microsoft.playwright.Page

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import static com.microsoft.playwright.options.AriaRole.TAB

class AgileSpec extends OvSpecification {

    static final List<String> TABS = ['Overview', 'Questionnaire', 'Participants & responses', 'Maturity results', 'Reports', 'Metrics',
                                      'Notifications']

    static final List<String> TEAM = (1..10).collect { String.format('cert.member%02d@bbh.com', it) }

    static final String LOCKED = 'Results are shown once the report is requested. Requesting the report closes the questionnaire, so nobody can work out one person\'s answers from changes in the results.'

    def "Agile COE shows all departments, then one department, then one product"() {
        when:
        open('/agile')

        then:
        assertThat(page.locator('h1')).hasText('Agile COE')
        assertThat(page.locator('.page-header .page-subtitle')).hasText('Agile Maturity Overview')
        assertThat(stat('Total products')).hasText('1')
        assertThat(stat('Assessments in progress')).hasText('0')
        assertThat(stat('Completed assessments')).hasText('1')
        assertThat(stat('Average agile maturity')).containsText('2.23')
        assertThat(stat('Overdue assessments')).hasText('0')
        assertThat(page.locator('.charts h2')).hasText(['Agile maturity overview', 'Assessment status distribution',
                                                        'Agile maturity by department', 'Assessment completion trends'] as String[])
        assertThat(page.locator('.radar h3')).hasText('Maturity distribution across products')
        assertThat(page.locator('ov-sample-data')).hasCount(0)
        assertThat(column('name')).hasText(['Corporate Technology'] as String[])
        fitsTheWindow()

        when:
        button('Open the dashboard of Corporate Technology', true).click()

        then:
        assertThat(selected(contextBar(), 'Business service')).hasText('Corporate Technology')
        assertThat(page.locator('.level-header h2')).hasText('Corporate Technology')
        assertThat(stat('Total products')).hasText('1')
        assertThat(stat('Average maturity')).containsText('2.23')
        assertThat(page.locator('.participation .progress-row')).containsText('21 of 25 invited people responded · threshold reached')
        assertThat(column('name')).hasText(['CertScanner CERTSCANNER'] as String[])
        assertThat(column('status')).hasText(['Completed'] as String[])
        assertThat(column('maturity')).hasText(['2.23 Defined'] as String[])
        assertThat(button('Request an assessment of CertScanner', true)).isEnabled()
        awaitRequest('GET', '/api/agile/dashboard/departments/3')
        fitsTheWindow()

        when:
        button('Open the assessment of CertScanner', true).click()

        then:
        assertThat(selected(contextBar(), 'Application')).hasText('CertScanner')
        assertThat(page.locator('.level-header h2')).hasText('CertScanner CERTSCANNER')
        assertThat(page.locator('.level-header .chip')).hasText('Completed')
        assertThat(page.locator('[role=tab]')).hasText(TABS as String[])
        assertThat(page.locator('.lifecycle-note')).hasText('The final report is uploaded and the assessment is completed.')
        awaitRequest('GET', '/api/agile/products/1')
        fitsTheWindow()
        ownErrors().isEmpty()
    }

    def "the tabs of a product show its questionnaire, its participants, its results, its report, its metrics and its notifications"() {
        given:
        product(3, 1)
        open('/agile')

        when:
        productTab('Questionnaire')

        then:
        assertThat(panel()).containsText('6 categories · 38 questions')
        assertThat(panel()).containsText('Shown in the wording of Corporate Technology, as the team of CertScanner sees it.')
        assertThat(page).hasURL(~/tab=questionnaire/)

        when:
        productTab('Participants & responses')

        then:
        assertThat(panel()).containsText('21 of 25 invited people completed the questionnaire')
        assertThat(panel()).containsText('Copy link: Personal links work only while the assessment is in progress.')
        assertThat(panel().locator('tbody tr')).hasCount(25)

        when:
        productTab('Maturity results')

        then:
        assertThat(panel()).containsText('Previous assessment, completed on 9 May 2026: 1.67 Just started')
        assertThat(holdingText(panel().locator('tr'), 'Value Delivery').first()).containsText('2.21')
        awaitRequest('GET', '/api/agile/assessments/31/results')
        [WIDTH, 1120, 800].every { int width ->
            page.setViewportSize(width, 900)
            categoriesFit()
        }
        page.setViewportSize(WIDTH, 900)

        when:
        productTab('Reports')

        then:
        assertThat(panel()).containsText('Final report - CertScanner - second check.pdf')
        assertThat(panel()).containsText('Valid until')
        awaitRequest('GET', '/api/agile/assessments/31/reports')

        when:
        productTab('Metrics')

        then:
        assertThat(panel()).containsText('2 of 33 catalogue metrics implemented, 1 planned')
        assertThat(panel().locator('tr.metric-row button.name')).hasText(['Lead Time', 'Test coverage/code coverage', 'Deployment Frequency'] as String[])

        when:
        productTab('Notifications')

        then:
        assertThat(panel()).containsText('Final report: Agile maturity self-assessment - Cert Squad')
        assertThat(panel()).containsText('Recorded, not sent')

        when:
        productTab('Overview')

        then:
        assertThat(page).not().hasURL(~/tab=/)
        assertThat(panel()).containsText('21 of 25 invited people completed the questionnaire')
        ownErrors().isEmpty()
    }

    def "a product that does not take part says so on its page"() {
        given:
        product(5, 2)

        when:
        open('/agile')

        then:
        assertThat(page.locator('.level-header h2')).hasText('Payments Hub PAYHUB')
        assertThat(page.locator('.level-header .chip')).hasText('Does not take part')
        assertThat(page.locator('.not-taking-part h3')).hasText('Payments Hub does not take part in Agile COE')
        ownErrors().isEmpty()
    }

    def "an assessment is requested on the dashboard of a department, and the department and the product show it as requested"() {
        given:
        page.addInitScript("localStorage.setItem('oneview.department', '3')")
        open('/agile')

        when:
        button('Request an assessment of CertScanner', true).click()

        then:
        assertThat(dialog().locator('h2')).hasText('Request assessment')

        when:
        dialog().locator('textarea').fill('Before the next planning.')
        dialogButton('Request assessment').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(snackBar()).containsText('An assessment of CertScanner was requested. A system owner of the product starts it.')
        awaitRequest('POST', '/api/agile/products/1/assessments').json() == [note: 'Before the next planning.']
        assertThat(column('status')).hasText(['Requested'] as String[])
        assertThat(button('Request an assessment of CertScanner', true)).isDisabled()
        assertThat(page.locator('#request-reason-1')).hasText('An assessment of CertScanner is already open.')
        assertThat(stat('Assessments requested')).hasText('1')

        when:
        button('Open the assessment of CertScanner', true).click()

        then:
        assertThat(page.locator('.level-header .chip')).hasText('Requested')
        assertThat(panel()).containsText('Before the next planning.')
        ownErrors().isEmpty()
    }

    def "below the participation threshold the report cannot be requested, and the page says why"() {
        given:
        agile().startedAssessment(1, TEAM, 3)
        product(3, 1)

        when:
        open('/agile')

        then:
        assertThat(page.locator('.level-header .chip')).hasText('In progress')
        assertThat(panel()).containsText('3 of 10 invited people completed the questionnaire')
        assertThat(panel()).containsText('4 more responses needed to unlock the report request.')

        when:
        productTab('Reports')

        then:
        assertThat(button('Request report', true)).isDisabled()
        assertThat(describedBy(button('Request report', true))).hasText('At least 70% participation is required to request a report.')

        when:
        productTab('Maturity results')

        then:
        assertThat(panel()).containsText(LOCKED)
        ownErrors().isEmpty()
    }

    def "once enough people answered, the report is requested, the questionnaire closes and the results are shown"() {
        given:
        agile().startedAssessment(1, TEAM, 7)
        product(3, 1)
        open('/agile?tab=reports')

        when:
        button('Request report', true).click()

        then:
        assertThat(dialog().locator('h2')).hasText('Request report')
        assertThat(input(dialog(), 'To')).hasValue('joe.coach@bbh.com')
        assertThat(dialog()).containsText('Agile maturity self-assessment - Cert Squad team.xlsx')

        when:
        dialogButton('Request report').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(snackBar()).containsText('The report request of CertScanner was recorded for joe.coach@bbh.com. The questionnaire is closed.')
        awaitRequest('POST', '/api/agile/assessments/\\d+/report-request').json().subMap(['recipient', 'version']) ==
                [recipient: 'joe.coach@bbh.com', version: 0]
        assertThat(page.locator('.level-header .chip')).hasText('Report requested')

        when:
        productTab('Maturity results')

        then:
        assertThat(panel()).containsText('2.23')
        assertThat(panel()).not().containsText(LOCKED)
        ownErrors().isEmpty()
    }

    def "a participant opens the personal link, answers the questionnaire and sees the confirmation; the participation follows"() {
        given:
        recordClipboard()
        agile().startedAssessment(1, TEAM, 3)
        product(3, 1)
        open('/agile?tab=participants')

        when:
        button("Copy the personal link of ${TEAM[4]}", true).click()

        then:
        assertThat(snackBar()).containsText("The personal link of Cert Member05 (${TEAM[4]}) was copied to the clipboard.")
        copiedTexts() == [url(agile().linkOf(TEAM[4]))]

        when:
        def link = copiedTexts()[0]
        page.navigate(link)

        then:
        assertThat(page.locator('h1, h2').filter(new Locator.FilterOptions().setHasText('Agile maturity self-assessment')).first()).isVisible()
        assertThat(page.locator('main')).containsText('CertScanner · team Cert Squad · Corporate Technology')

        when:
        button('Start', true).click()
        button('Next', true).click()

        then:
        assertThat(page.locator('.missing-note').first()).isVisible()

        when:
        page.locator('.roles input[type=checkbox]').first().check()
        page.locator('fieldset.agreement').all().each { it.locator('input[type=radio]').first().check() }
        page.locator('.satisfaction input[type=radio]').nth(3).check()
        page.locator('.support textarea').fill('More time for refinement.')
        button('Next', true).click()
        def headings = (1..6).collect { int step ->
            assertThat(page.locator('fieldset.maturity').first()).isVisible()
            def heading = page.locator('.step-heading').innerText().trim()
            page.locator('fieldset.maturity').all().eachWithIndex { Locator question, int index ->
                question.locator('input[type=radio]').nth((index + step) % 5).check()
            }
            button('Next', true).click()
            page.waitForFunction('h => document.querySelector(".step-heading")?.textContent?.trim() !== h', heading)
            heading
        }

        then:
        headings == ['Value Delivery', 'Adaptability & Responsiveness to Change', 'Team Empowerment', 'Organizational & Leadership Support',
                     'Technical Excellence', 'Continuous Improvements']
        assertThat(button('Submit answers', false)).isVisible()

        when:
        button('Submit answers', false).click()

        then:
        assertThat(page.locator('main')).containsText('Thank you')
        def sent = awaitRequest('POST', '/api/agile/questionnaires/.+/responses').json() as Map
        (sent.answers as List).size() == 38
        sent.satisfaction == 4
        sent.supportNeeds == 'More time for refinement.'

        when:
        page.navigate(link)

        then:
        assertThat(page.locator('main')).containsText('You have already answered this questionnaire')

        when:
        open('/agile?tab=participants')

        then:
        assertThat(panel()).containsText('4 of 10 invited people completed the questionnaire')
        ownErrors().isEmpty()
    }

    def "a metric of the product gets a new measurement, and the table shows it as the current value"() {
        given:
        product(3, 1)
        open('/agile?tab=metrics')

        when:
        holdingText(panel().locator('button.name'), 'Lead Time').click()

        then:
        assertThat(dialog().locator('h2')).hasText('Lead Time')
        assertThat(dialog().locator('tr.measurement').first()).containsText('11.9')

        when:
        fillIn(dialog(), ['Measured on': '2026-12-01', Value: '10.4'])
        dialogButton('Add measurement').click()

        then:
        assertThat(dialog().locator('.measure-note')).hasText('Measurement of 1 Dec 2026 saved.')
        awaitRequest('PUT', '/api/agile/products/1/metrics/M07/measurements/2026-12-01').json() == [value: 10.4]
        assertThat(dialog().locator('tr.measurement').first()).containsText('10.4')

        when:
        input(dialog(), 'Notes').fill('Measured from Ready to Done on the team board, every four weeks.')
        dialogButton('Save changes').click()

        then:
        assertThat(snackBar()).containsText('Lead Time of CertScanner saved.')
        def saved = awaitRequest('PUT', '/api/agile/products/1/metrics/M07').json() as Map
        saved.subMap(['status', 'notes', 'unit', 'target', 'betterWhen', 'version']) ==
                [status: 'IMPLEMENTED', notes: 'Measured from Ready to Done on the team board, every four weeks.', unit: 'days', target: 10,
                 betterWhen: 'LOWER', version: 1]

        when:
        dialogButton('Close').click()

        then:
        assertThat(holdingText(panel().locator('tr.metric-row'), 'Lead Time').locator('td.value')).containsText('10.4')
        ownErrors().isEmpty()
    }

    def "an administrator sets up the team of a product with its agile coach"() {
        when:
        open('/admin/agile')

        then:
        assertThat(section('teams').locator('.summary')).hasText('BBH · 1 of 2 products take part')
        assertThat(gridCell(gridRow(section('teams'), 'Payments Hub'), 'enabled')).hasText('Not set up')
        fitsTheWindow()

        when:
        button('Set up the team of Payments Hub', true).click()

        then:
        assertThat(dialog().locator('h2')).hasText('Set up the team of Payments Hub')

        when:
        checkbox(dialog(), 'Takes part in Agile COE').check()
        fillIn(dialog(), [Team: 'Pay Squad', 'Agile coach': 'Ann Coach', 'Coach e-mail': 'ann.coach@bbh.com'])
        choose(dialog(), 'Way of working', 'Kanban')
        dialogButton('Set up').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(snackBar()).containsText('The team of Payments Hub saved. It takes part in Agile COE.')
        awaitRequest('PUT', '/api/agile/applications/2').json().subMap(['enabled', 'teamName', 'framework', 'coach', 'coachEmail', 'version']) ==
                [enabled: true, teamName: 'Pay Squad', framework: 'KANBAN', coach: 'Ann Coach', coachEmail: 'ann.coach@bbh.com', version: null]
        assertThat(section('teams').locator('.summary')).hasText('BBH · 2 of 2 products take part')
        assertThat(gridCell(gridRow(section('teams'), 'Payments Hub'), 'enabled')).hasText('Takes part')
        ownErrors().isEmpty()
    }

    def "an administrator gives a department its pillar"() {
        when:
        open('/admin/agile/departments')

        then:
        assertThat(page.locator('.page-header, main').first()).isVisible()
        assertThat(gridCell(gridRow(page.locator('body'), 'Fund Services'), 'pillar')).hasText('Not assigned')

        when:
        button('Set the pillar of Fund Services', true).click()

        then:
        assertThat(dialog().locator('h2')).hasText('Pillar of Fund Services')

        when:
        input(dialog(), 'Pillar').fill('Fund Services & ETF')
        dialogButton('Save').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(snackBar()).containsText('Fund Services saved. It belongs to the pillar Fund Services & ETF now.')
        awaitRequest('PUT', '/api/agile/departments/5').json() == [pillar: 'Fund Services & ETF', version: null]
        assertThat(gridCell(gridRow(page.locator('body'), 'Fund Services'), 'pillar')).hasText('Fund Services & ETF')
        ownErrors().isEmpty()
    }

    def "an administrator adds a category to the questionnaire"() {
        when:
        open('/admin/agile/questionnaire')

        then:
        assertThat(page.locator('main')).containsText('6 categories, 38 questions')

        when:
        button('Add category', true).click()

        then:
        assertThat(dialog().locator('h2')).hasText('Add a category')

        when:
        fillIn(dialog(), [Code: 'DX', Name: 'Developer Experience'])
        dialogButton('Add category').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(snackBar()).containsText('Category added: DX Developer Experience.')
        awaitRequest('POST', '/api/agile/categories').json().subMap(['code', 'name', 'position', 'active']) ==
                [code: 'DX', name: 'Developer Experience', position: 7, active: true]
        assertThat(page.locator('main')).containsText('7 categories, 38 questions')
        ownErrors().isEmpty()
    }

    def "an administrator gives a person a role for one product, and the person can be viewed as"() {
        when:
        open('/admin/agile/roles')

        then:
        assertThat(page.locator('main')).containsText('4 roles of 4 people')

        when:
        button('Add a role', true).click()
        input(dialog(), 'E-mail').fill('Nina.New@bbh.com')
        choose(dialog(), 'Role', 'Team owner')
        choose(dialog(), 'Scope', 'Product')
        choose(dialog(), 'Product', 'CertScanner (CERTSCANNER) · Corporate Technology')
        dialogButton('Add role').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(snackBar()).containsText('Role given:')
        awaitRequest('POST', '/api/agile/roles/assignments').json() ==
                [email: 'Nina.New@bbh.com', role: 'TEAM_OWNER', pillar: null, departmentId: null, productId: 1]
        assertThat(page.locator('main')).containsText('5 roles of 5 people')
        assertThat(holdingText(page.locator('tr, .ag-row'), 'nina.new@bbh.com').first()).containsText('Product CertScanner')

        when:
        page.reload()

        then:
        assertThat(page.locator("ov-agile-view-as option[value='nina.new@bbh.com']")).hasCount(1)
        ownErrors().isEmpty()
    }

    def "an administrator changes the participation threshold and sends a test notification"() {
        when:
        open('/admin/agile/settings')

        then:
        assertThat(field('Participation threshold (%)')).hasValue('70')

        when:
        field('Participation threshold (%)').fill('75')
        button('Save settings', true).click()

        then:
        assertThat(snackBar()).containsText('The settings of Agile COE saved. They apply to the assessments started from now on.')
        awaitRequest('PUT', '/api/agile/settings').json().subMap(['participationThreshold', 'validityMonths', 'version']) ==
                [participationThreshold: 75, validityMonths: 6, version: null]

        when:
        field('Recipient of the test').fill('ann.lee@bbh.com')
        button('Send a test notification', true).click()

        then:
        assertThat(page.locator('main')).containsText(AgileStub.RECORDED)
        awaitRequest('POST', '/api/agile/settings/delivery-test').json() == [recipient: 'ann.lee@bbh.com']
        ownErrors().findAll { !it.contains('403') }.isEmpty()
    }

    def "an administrator views Agile COE as a team member without access to the overview, follows the offered product and goes back"() {
        given:
        open('/agile')

        when:
        choose(page.locator('ov-agile-view-as'), 'View as', 'jo.member@bbh.com')

        then:
        assertThat(page.locator('ov-agile-view-as .roles li')).hasText(['Team member · CertScanner'] as String[])
        assertThat(page.locator('.no-access h3')).hasText('You do not have access')
        assertThat(page.locator('.no-access .reason')).hasText('You need the permission View executive dashboard.')
        api.lastRequest('GET', '/api/agile/dashboard').headers['x-oneview-view-as'] == 'jo.member@bbh.com'

        when:
        buttonIn(page.locator('.no-access'), 'Product CertScanner').click()

        then:
        assertThat(page.locator('.level-header h2')).hasText('CertScanner CERTSCANNER')
        assertThat(selected(contextBar(), 'Application')).hasText('CertScanner')
        assertThat(page.locator('[role=tab]')).hasText(TABS as String[])

        when:
        button('Back to administrator', true).click()
        chooseBusinessService('All business services')

        then:
        assertThat(page.locator('.no-access')).hasCount(0)
        assertThat(stat('Total products')).hasText('1')
        page.evaluate("() => sessionStorage.getItem('oneview.agile.viewAs')") == null
        consoleErrors.findAll { !it.contains('403') }.isEmpty()
    }

    AgileStub agile() {
        (api as OneViewStubApi).agile
    }

    void product(int departmentId, int productId) {
        page.addInitScript("localStorage.setItem('oneview.department', '$departmentId'); localStorage.setItem('oneview.application', '$productId')")
    }

    void productTab(String name) {
        page.getByRole(TAB, new Page.GetByRoleOptions().setName(name).setExact(true)).click()
    }

    Locator panel() {
        page.locator('.tab-panel')
    }

    Locator describedBy(Locator control) {
        page.locator("[id='${control.getAttribute('aria-describedby')}']")
    }

    Locator column(String name) {
        gridCells(page.locator('body'), name)
    }

    Locator section(String name) {
        page.locator("section.$name")
    }

    private boolean categoriesFit() {
        assertThat(panel().locator('.categories th', new Locator.LocatorOptions().setHasText('Previous'))).isVisible()
        def fit = page.evaluate('''() => {
            const box = document.querySelector('.categories .table-scroll');
            const table = box.querySelector('table');
            const cut = [...table.querySelectorAll('th, td')].filter((cell) => cell.scrollWidth > cell.clientWidth + 1);
            return { overflow: Math.max(0, box.scrollWidth - box.clientWidth),
                     outside: Math.max(0, Math.round(table.getBoundingClientRect().right - box.getBoundingClientRect().right)), cut: cut.length };
        }''') as Map
        assert fit == [overflow: 0, outside: 0, cut: 0]
        true
    }

    private boolean fitsTheWindow() {
        def fit = page.evaluate('''() => {
            const scroll = [...document.querySelectorAll('.ag-center-cols-viewport')].map((grid) => grid.scrollWidth - grid.clientWidth);
            const footer = document.querySelector('footer').getBoundingClientRect().bottom + window.scrollY;
            return { scroll: Math.max(0, ...scroll), below: Math.max(0, Math.round(document.documentElement.scrollHeight - footer)) };
        }''') as Map
        assert fit == [scroll: 0, below: 0]
        true
    }
}
