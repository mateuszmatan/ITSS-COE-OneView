package com.bbh.itss.coe.oneview.frontend.regression

import com.bbh.itss.coe.oneview.frontend.support.OvSpecification
import com.microsoft.playwright.Locator

import static com.bbh.itss.coe.oneview.frontend.support.StubResponse.problem
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat

class QualitySpec extends OvSpecification {

    static final List<String> BBH_TARGETS = ['Code coverage (%)', 'Test pass rate (%)', 'Open critical defects (at most)']

    def "QM Metrics shows all business services, then one business service, then one application with its charts"() {
        when:
        open('/qa')

        then:
        assertThat(page.locator('h1')).hasText('QM Metrics')
        assertThat(page.locator('.page-header .page-subtitle')).hasText('Quality Management Overview')
        assertThat(page.locator('.page-header .page-description')).hasText('Testing and quality in one place: test executions, test automation, manual testing, defects and the manual hours saved by automation, for all business services, one business service or one application, with the charts of Grafana.')
        assertThat(link('Set up in OneView Admin', true)).hasAttribute('href', '/admin/qa')
        assertThat(crumbs()).hasText(['QM Metrics'] as String[])
        assertThat(page.locator('ov-sample-data')).hasText('Sample data. These figures are examples that show how the page works; they are not production metrics. They come from a sample source until the test and defect tools are connected.')
        assertThat(stat('Total applications')).hasText('1')
        assertThat(stat('Total test executions')).hasText('8,200')
        assertThat(stat('Test automation coverage')).hasText('80%')
        assertThat(stat('Open defects')).hasText('12')
        assertThat(stat('Manual hours saved')).hasText('1,093 h')
        assertThat(page.locator('.charts h2')).hasText(['Test execution trends', 'Manual vs automated testing', 'Defect trends', 'Quality overview by business service'] as String[])
        assertThat(page.locator('.table .card-header .muted')).hasText('5 business services · the last 30 days')
        assertThat(gridHeaders()).hasText(['Business service', 'Applications', 'Test executions', 'Automation coverage', 'Open defects', 'Quality status'] as String[])
        assertThat(gridCells(page.locator('body'), 'name')).hasText(['AI Lab', 'Capital Partners', 'Corporate Technology', 'Custody', 'Fund Services'] as String[])
        assertThat(gridCell(gridRow(page.locator('body'), 'Corporate Technology'), 'automationCoverage')).hasText('80%')
        assertThat(gridCell(gridRow(page.locator('body'), 'Corporate Technology'), 'status')).hasText('On target')
        assertThat(gridCell(gridRow(page.locator('body'), 'Fund Services'), 'status')).hasText('No data')
        optionsOf(filters(), 'Line of business (LOB)') == ['All lines of business', 'Investor Services', 'Technology']
        optionsOf(filters(), 'Business service') == ['All business services', 'AI Lab', 'Capital Partners', 'Corporate Technology', 'Custody', 'Fund Services']
        fitsTheWindow()

        when:
        toggle(filters(), '90 days')

        then:
        assertThat(page.locator('.table .card-header .muted')).hasText('5 business services · the last 90 days')
        page.url().endsWith('/qa?range=90d')
        api.lastRequest('GET', '/api/qa/dashboard').params().range == '90d'

        when:
        button('Open the dashboard of Corporate Technology', true).click()

        then:
        assertThat(selected(contextBar(), 'Business service')).hasText('Corporate Technology')
        assertThat(crumbs()).hasText(['QM Metrics', 'Corporate Technology'] as String[])
        assertThat(page.locator('.level-header h2')).hasText('Corporate Technology')
        assertThat(page.locator('.level-header .chip')).hasText('On target')
        facts() == ['LOB: Technology']
        assertThat(stat('Applications')).hasText('1')
        assertThat(stat('Test executions')).hasText('8,200')
        assertThat(stat('Automated tests')).hasText('6,560')
        assertThat(stat('Manual tests')).hasText('1,640')
        assertThat(page.locator('.charts h2')).hasText(['Testing activity over time', 'Automation vs manual testing', 'Defects by application', 'Test results overview'] as String[])
        assertThat(gridHeaders()).hasText(['Application', 'Apollo ID', 'Automated tests', 'Manual tests', 'Test results', 'Open defects', 'Quality status'] as String[])
        assertThat(gridCells(page.locator('body'), 'name')).hasText(['CertScanner CERTSCANNER'] as String[])
        assertThat(gridCells(page.locator('body'), 'apolloId')).hasText(['APL-1001'] as String[])
        assertThat(gridCells(page.locator('body'), 'results')).hasText(['8,036 passed · 164 failed (98%)'] as String[])
        api.lastRequest('GET', '/api/qa/dashboard/business-services/3').params().range == '90d'

        when:
        button('Open the dashboard of CertScanner', true).click()

        then:
        assertThat(selected(contextBar(), 'Application')).hasText('CertScanner')
        assertThat(crumbs()).hasText(['QM Metrics', 'Corporate Technology', 'CertScanner'] as String[])
        assertThat(page.locator('.level-header h2')).hasText('CertScanner CERTSCANNER')
        assertThat(page.locator('.level-header .chip')).hasText('On target')
        facts() == ['Apollo ID: APL-1001', 'Business service: Corporate Technology', 'LOB: Technology', 'QA lead: Ann Lee']
        assertThat(page.locator('.level-header .targets')).hasText('Quality targets: a pass rate of at least 95%, an automation coverage of at least 85% and at most 0 open critical defects. The thresholds of the quality status are provisional.')
        assertThat(stat('Total test cases')).hasText('1,200')
        assertThat(stat('Test executions')).hasText('8,200')
        assertThat(stat('Passed tests')).hasText('8,036')
        assertThat(stat('Failed tests')).hasText('164')
        assertThat(stat('Open defects')).hasText('12')
        assertThat(stat('Manual hours saved')).hasText('1,093 h')
        assertThat(page.locator('.category h2')).hasText(['Test execution', 'Automated testing', 'Manual testing', 'Quality issues'] as String[])
        assertThat(page.locator('.category .card-header .muted')).hasText(['0 of 3 charts from Grafana', '0 of 3 charts from Grafana', '0 of 4 charts from Grafana', '0 of 4 charts from Grafana'] as String[])
        assertThat(page.locator('ov-grafana-panel')).hasCount(14)
        assertThat(page.locator('ov-grafana-panel .placeholder-label')).hasCount(14)
        assertThat(page.locator('ov-grafana-panel .placeholder-label').first()).hasText('Placeholder: no Grafana panel is configured for this chart')
        assertThat(page.locator('ov-grafana-panel .placeholder-hint').first()).hasText('For the administrator: set the panel of this chart under Admin, QM Metrics, Grafana panels.')
        assertThat(page.locator('ov-grafana-panel iframe')).hasCount(0)
        assertThat(page.locator('ov-sample-data')).containsText('The key figures and the placeholder charts come from a sample source')
        optionsOf(filters(), 'Application') == ['CertScanner']
        api.lastRequest('GET', '/api/qa/dashboard/applications/1').params().range == '90d'

        when:
        buttonIn(page.locator('ov-level-breadcrumb'), 'QM Metrics').click()

        then:
        assertThat(selected(contextBar(), 'Business service')).hasText('All business services')
        assertThat(selected(contextBar(), 'Application')).hasText('All applications')
        assertThat(crumbs()).hasText(['QM Metrics'] as String[])
        assertThat(stat('Total applications')).hasText('1')
        ownErrors().isEmpty()
    }

    def "an application that does not take part and a business service without applications say so"() {
        given:
        open('/qa')

        when:
        chooseBusinessService('Fund Services')

        then:
        assertThat(page.locator('.level-header h2')).hasText('Fund Services')
        assertThat(page.locator('.level-header .chip')).hasText('No data')
        assertThat(page.locator('.no-applications h3')).hasText('No applications of Fund Services take part in QM Metrics yet')
        assertThat(page.locator('ov-kpi-cards')).hasCount(0)
        assertThat(page.locator('ov-grid')).hasCount(0)

        when:
        chooseApplication('Payments Hub')

        then:
        assertThat(crumbs()).hasText(['QM Metrics', 'Fund Services', 'Payments Hub'] as String[])
        assertThat(page.locator('.level-header h2')).hasText('Payments Hub PAYHUB')
        assertThat(page.locator('.level-header .chip')).hasText('Does not take part')
        assertThat(page.locator('.not-taking-part h3')).hasText('Payments Hub does not take part in QM Metrics')
        assertThat(page.locator('.not-taking-part a')).hasAttribute('href', '/admin/qa')
        assertThat(page.locator('ov-kpi-cards')).hasCount(0)
        assertThat(page.locator('ov-grafana-panel')).hasCount(0)
        assertThat(page.locator('ov-sample-data')).hasCount(0)
        ownErrors().isEmpty()
    }

    def "an administrator changes the BBH targets, and they apply to every application without its own"() {
        when:
        open('/admin/qa/applications')

        then:
        assertThat(page.locator('h1')).hasText('OneView Admin')
        assertThat(bbh().locator('.summary')).hasText('Not changed yet: the targets OneView starts with')
        hasValues(bbh(), [(BBH_TARGETS[0]): '80', (BBH_TARGETS[1]): '95', (BBH_TARGETS[2]): '0'])
        assertThat(buttonIn(bbh(), 'Save BBH targets')).isDisabled()

        when:
        input(bbh(), 'Test pass rate (%)').fill('')
        buttonIn(bbh(), 'Save BBH targets').click()

        then:
        assertThat(errorOf(bbh(), 'Test pass rate (%)')).hasText('Required')
        api.requests('PUT', '/api/qa/defaults').isEmpty()

        when:
        input(bbh(), 'Test pass rate (%)').fill('90')
        input(bbh(), 'Code coverage (%)').fill('75')
        buttonIn(bbh(), 'Save BBH targets').click()

        then:
        assertThat(snackBar()).containsText('BBH quality targets saved. Every application without targets of its own works to them now.')
        assertThat(bbh().locator('.summary')).hasText('Last saved just now')
        awaitRequest('PUT', '/api/qa/defaults').json() == [targets: [coveragePercent: 75, passRatePercent: 90, maxCriticalDefects: 0], version: null]
        assertThat(buttonIn(bbh(), 'Save BBH targets')).isDisabled()

        when:
        input(bbh(), 'Open critical defects (at most)').fill('2')
        sideLink('QM Metrics').click()

        then: 'leaving with a change asks first'
        assertThat(dialog()).containsText('Discard your changes?')

        when:
        dialogButton('Discard').click()
        page.waitForURL('**/qa')
        chooseApplication('CertScanner')

        then: 'the application keeps its own coverage target and takes the pass rate of BBH'
        assertThat(page.locator('.level-header .targets')).hasText('Quality targets: a pass rate of at least 90%, an automation coverage of at least 85% and at most 0 open critical defects. The thresholds of the quality status are provisional.')
        api.requests('PUT', '/api/qa/defaults').size() == 1
        ownErrors().isEmpty()
    }

    def "an administrator sets up an application with its QA lead, its dashboard and a target of its own"() {
        when:
        open('/admin/qa/applications')

        then:
        assertThat(applications().locator('.summary')).hasText('BBH · 1 of 2 applications take part')
        assertThat(gridHeaders(applications())).hasText(['Application', 'Apollo ID', 'Business service', 'LOB', 'QM Metrics', 'Visible', 'QA lead', 'Targets',
                                                         'Last changed', ''] as String[])
        assertThat(gridCells(applications(), 'actions')).hasText(['Edit', 'Set up'] as String[])
        fitsTheWindow()

        when:
        button('Set up Payments Hub', true).click()

        then:
        assertThat(dialog().locator('h2')).hasText('Set up Payments Hub in QM Metrics')
        assertThat(checkbox(dialog(), 'Takes part in QM Metrics')).isChecked()
        assertThat(hintOf(dialog(), 'Code coverage (%)')).containsText('BBH target: at least 80%')
        BBH_TARGETS.collect { input(dialog(), it).boundingBox().y }.unique().size() == 1

        when:
        input(dialog(), 'Grafana dashboard').fill('grafana/pay')
        dialogButton('Set up').click()

        then:
        assertThat(errorOf(dialog(), 'Grafana dashboard')).isVisible()
        api.requests('PUT', '/api/qa/applications/2').isEmpty()

        when:
        fillIn(dialog(), ['QA lead'               : 'Eve Ray', 'SonarQube project key': 'com.bbh:payments-hub',
                          'Defect project key'    : 'PAY', 'Grafana dashboard': 'https://grafana.bbh.com/d/pay-quality',
                          'Code coverage (%)'     : '70'])
        dialogButton('Set up').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(snackBar()).containsText('Payments Hub saved. It takes part in QM Metrics.')
        with(awaitRequest('PUT', '/api/qa/applications/2').json() as Map) {
            enabled == true
            visible == true
            qaLead == 'Eve Ray'
            sonarProjectKey == 'com.bbh:payments-hub'
            defectProjectKey == 'PAY'
            dashboardUrl == 'https://grafana.bbh.com/d/pay-quality'
            targets == [coveragePercent: 70, passRatePercent: null, maxCriticalDefects: null]
            version == null
        }
        assertThat(applications().locator('.summary')).hasText('BBH · 2 of 2 applications take part')
        assertThat(gridCell(gridRow(applications(), 'Payments Hub'), 'qaLead')).hasText('Eve Ray')
        assertThat(gridCell(gridRow(applications(), 'Payments Hub'), 'actions')).hasText('Edit')

        when:
        open('/qa')
        chooseApplication('Payments Hub')

        then:
        assertThat(page.locator('.level-header h2')).hasText('Payments Hub PAYHUB')
        assertThat(page.locator('.level-header .chip')).hasText('On target')
        assertThat(page.locator('.not-taking-part')).hasCount(0)
        assertThat(page.locator('.level-header .targets')).containsText('a pass rate of at least 95%, an automation coverage of at least 70% and at most 0 open critical defects')
        assertThat(stat('Total test cases')).hasText('1,200')
        facts() == ['Apollo ID: Not mapped', 'Business service: Fund Services', 'LOB: Investor Services', 'QA lead: Eve Ray']
        ownErrors().isEmpty()
    }

    def "an administrator maps an application to its Apollo ID and hides it; the Apollo ID of another application is refused at the field"() {
        when:
        open('/admin/qa/applications')

        then:
        assertThat(gridCells(applications(), 'apolloId')).hasText(['APL-1001', 'Not mapped'] as String[])
        assertThat(gridCells(applications(), 'lineOfBusiness')).hasText(['Technology', 'Investor Services'] as String[])
        assertThat(gridCells(applications(), 'visible')).hasText(['Visible', 'Visible'] as String[])

        when: 'the name of an application opens its dialog as well'
        button('Open the QM Metrics settings of Payments Hub', true).click()

        then:
        assertThat(dialog().locator('h2')).hasText('Set up Payments Hub in QM Metrics')
        assertThat(checkbox(dialog(), 'Visible in QM Metrics')).isChecked()
        assertThat(hintOf(dialog(), 'Apollo ID')).hasText('The identifier shared with DevSecOps and Agile COE; a change here shows there too')

        when:
        input(dialog(), 'Apollo ID').fill('APL 1001')
        dialogButton('Set up').click()

        then:
        assertThat(errorOf(dialog(), 'Apollo ID')).hasText('Letters, digits and . _ : - only, starting with a letter or a digit')
        api.requests('PUT', '/api/products/2/apollo-id').isEmpty()

        when:
        input(dialog(), 'Apollo ID').fill('APL-1001')
        dialogButton('Set up').click()

        then:
        assertThat(errorOf(dialog(), 'Apollo ID')).hasText('Apollo ID APL-1001 is already used by CertScanner')
        awaitRequest('PUT', '/api/products/2/apollo-id').json() == [apolloId: 'APL-1001']
        api.requests('PUT', '/api/qa/applications/2').isEmpty()

        when:
        input(dialog(), 'Apollo ID').fill('APL-2002')
        checkbox(dialog(), 'Visible in QM Metrics').uncheck()
        dialogButton('Set up').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(snackBar()).containsText('Payments Hub saved. It takes part in QM Metrics but is hidden, so no dashboard shows it.')
        awaitRequest('PUT', '/api/products/2/apollo-id', 2).json() == [apolloId: 'APL-2002']
        with(awaitRequest('PUT', '/api/qa/applications/2').json() as Map) {
            enabled == true
            visible == false
            version == null
        }
        assertThat(applications().locator('.summary')).hasText('BBH · 2 of 2 applications take part, 1 hidden')
        assertThat(gridCell(gridRow(applications(), 'Payments Hub'), 'apolloId')).hasText('APL-2002')
        assertThat(gridCell(gridRow(applications(), 'Payments Hub'), 'visible')).hasText('Hidden')
        ownErrors().findAll { !it.contains('409') }.isEmpty()
    }

    def "an administrator gives a business service a line of business that is already in use, and its applications show it"() {
        when:
        open('/admin/qa/business-services')

        then:
        assertThat(businessServices().locator('.summary')).hasText('2 of 5 business services have a LOB')
        assertThat(gridHeaders(businessServices())).hasText(['Business service', 'LOB', 'Applications', ''] as String[])
        assertThat(gridCells(businessServices(), 'name')).hasText(['AI Lab', 'Capital Partners', 'Corporate Technology', 'Custody', 'Fund Services'] as String[])
        assertThat(gridCells(businessServices(), 'lineOfBusiness'))
                .hasText(['Not assigned', 'Not assigned', 'Technology', 'Not assigned', 'Investor Services'] as String[])
        assertThat(gridCells(businessServices(), 'applicationCount')).hasText(['0', '0', '1', '0', '1'] as String[])
        assertThat(gridCells(businessServices(), 'actions')).hasText(['Set LOB', 'Set LOB', 'Change LOB', 'Set LOB', 'Change LOB'] as String[])

        when:
        button('Set the LOB of Custody', true).click()

        then:
        assertThat(dialog().locator('h2')).hasText('Line of business of Custody')
        assertThat(dialog().locator('.suggestions button')).hasText(['Investor Services', 'Technology'] as String[])
        assertThat(input(dialog(), 'Line of business (LOB)')).hasValue('')

        when:
        buttonIn(dialog(), 'Investor Services').click()

        then:
        assertThat(input(dialog(), 'Line of business (LOB)')).hasValue('Investor Services')

        when:
        dialogButton('Save').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(snackBar()).containsText('Custody saved. It belongs to the line of business Investor Services now.')
        awaitRequest('PUT', '/api/qa/business-services/4').json() == [lineOfBusiness: 'Investor Services', version: null]
        assertThat(businessServices().locator('.summary')).hasText('3 of 5 business services have a LOB')
        assertThat(gridCell(gridRow(businessServices(), 'Custody'), 'lineOfBusiness')).hasText('Investor Services')
        assertThat(gridCell(gridRow(businessServices(), 'Custody'), 'actions')).hasText('Change LOB')

        when:
        button('Change the LOB of Fund Services', true).click()
        input(dialog(), 'Line of business (LOB)').fill('')
        dialogButton('Save').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(snackBar()).containsText('Fund Services saved. It belongs to no line of business now.')
        awaitRequest('PUT', '/api/qa/business-services/5').json() == [lineOfBusiness: null, version: 0]

        when:
        tab('Applications and targets').click()
        page.waitForURL('**/admin/qa/applications')

        then:
        assertThat(gridCell(gridRow(applications(), 'Payments Hub'), 'lineOfBusiness')).hasText('Not assigned')
        assertThat(gridCell(gridRow(applications(), 'CertScanner'), 'lineOfBusiness')).hasText('Technology')
        ownErrors().isEmpty()
    }

    def "an administrator sets the quality dashboard and the panels of the charts, and each chart says what becomes of it"() {
        when:
        open('/admin/qa/grafana')

        then:
        assertThat(page.locator('.dashboard .summary')).hasText('0 of 14 charts have a panel')
        assertThat(page.locator('.category h2')).hasText(['Test execution', 'Automated testing', 'Manual testing', 'Quality issues'] as String[])
        assertThat(page.locator('.chart')).hasCount(14)
        assertThat(fate('Test execution trends')).hasText('No panel id: QM Metrics shows a labelled placeholder in place of this chart.')
        assertThat(button('Save Grafana panels', true)).isDisabled()

        when:
        input(chart('Test execution trends'), 'Panel id').fill('2')

        then:
        assertThat(chart('Test execution trends').locator('.fate .chip')).hasText('Placeholder')
        assertThat(fate('Test execution trends')).hasText('No default dashboard is set. Only an application with a dashboard of its own shows panel 2 of that dashboard.')

        when:
        field('Default quality dashboard').fill('https://grafana.bbh.com/d/qm-quality/quality')

        then:
        assertThat(chart('Test execution trends').locator('.fate .chip')).hasText('Embedded')
        assertThat(fate('Test execution trends'))
                .hasText('Panel 2 of the default dashboard is shown in QM Metrics; an application with a dashboard of its own shows panel 2 of that dashboard instead.')

        when:
        input(chart('Open defects'), 'Own dashboard').fill('https://grafana.bbh.com/d/qm-defects/defects')
        button('Save Grafana panels', true).click()

        then:
        assertThat(errorOf(chart('Open defects'), 'Panel id')).hasText('Give the panel id, or clear the dashboard of this chart')
        assertThat(saveError()).hasText('Nothing was saved: correct the marked values first.')
        api.requests('PUT', '/api/qa/grafana').isEmpty()

        when:
        input(chart('Open defects'), 'Panel id').fill('14')
        button('Save Grafana panels', true).click()

        then:
        assertThat(snackBar()).containsText('Grafana panels saved. 2 of 14 charts have a panel; the other charts show a placeholder.')
        with(awaitRequest('PUT', '/api/qa/grafana').json() as Map) {
            dashboardUrl == 'https://grafana.bbh.com/d/qm-quality/quality'
            variable == null
            (panels as List<Map>).size() == 14
            (panels as List<Map>).find { it.chart == 'TEST_EXECUTION_TRENDS' } == [chart: 'TEST_EXECUTION_TRENDS', panelId: 2, dashboardUrl: null]
            (panels as List<Map>).find { it.chart == 'OPEN_DEFECTS' } ==
                    [chart: 'OPEN_DEFECTS', panelId: 14, dashboardUrl: 'https://grafana.bbh.com/d/qm-defects/defects']
            (panels as List<Map>).count { it.panelId == null } == 12
            version == null
        }
        assertThat(page.locator('.dashboard .summary')).hasText('2 of 14 charts have a panel')
        assertThat(fate('Open defects')).hasText('Panel 14 of the dashboard of this chart is shown in QM Metrics.')
        assertThat(button('Save Grafana panels', true)).isDisabled()

        when:
        input(chart('Code quality'), 'Panel id').fill('21')
        sideLink('QM Metrics').click()

        then: 'leaving with a change asks first'
        assertThat(dialog()).containsText('Discard your changes?')

        when:
        dialogButton('Cancel').click()

        then:
        assertThat(input(chart('Code quality'), 'Panel id')).hasValue('21')
        ownErrors().isEmpty()
    }

    def "the Grafana panels and the BBH targets are stored together: a save of the one in between is said on the other, and Reload continues"() {
        given:
        open('/admin/qa/grafana')

        when: 'someone else saves the BBH targets in between'
        api.handle('PUT', '/api/qa/defaults', null, '{"targets":{"coveragePercent":75,"passRatePercent":90,"maxCriticalDefects":0},"version":null}')
        input(chart('Code quality'), 'Panel id').fill('21')
        button('Save Grafana panels', true).click()

        then:
        assertThat(page.locator('.conflict .banner-text')).containsText('Someone else saved the Grafana panels or the BBH quality targets after you opened this page.')
        assertThat(saveError()).hasText('Not saved: someone else saved the Grafana panels or the BBH quality targets after you opened this page.')
        assertThat(button('Save Grafana panels', true)).isDisabled()

        when:
        buttonIn(page.locator('.conflict'), 'Reload').click()

        then:
        assertThat(page.locator('.conflict')).hasCount(0)
        assertThat(input(chart('Code quality'), 'Panel id')).hasValue('')

        when:
        input(chart('Code quality'), 'Panel id').fill('21')
        button('Save Grafana panels', true).click()

        then:
        assertThat(snackBar()).containsText('Grafana panels saved. 1 of 14 charts have a panel; the other charts show a placeholder.')
        awaitRequest('PUT', '/api/qa/grafana', 2).json().version == 0
        ownErrors().findAll { !it.contains('409') }.isEmpty()
    }

    def "someone else saving the BBH targets first is said, and Reload shows their targets"() {
        given:
        open('/admin/qa/applications')
        def theirs = [targets: [coveragePercent: 85, passRatePercent: 97, maxCriticalDefects: 0], version: 4, updatedAt: '2026-11-22T09:00:00Z']

        when:
        api.on('PUT', '/api/qa/defaults') { problem(409, 'Conflict', 'The BBH quality targets were changed by someone else') }
        api.get('/api/qa/defaults') { theirs }
        input(bbh(), 'Code coverage (%)').fill('70')
        buttonIn(bbh(), 'Save BBH targets').click()

        then:
        assertThat(bbh().locator('.conflict .banner-text')).containsText('Someone else saved the BBH targets or the Grafana panels after you opened this page.')

        when:
        buttonIn(bbh(), 'Reload').click()

        then:
        assertThat(bbh().locator('.conflict')).hasCount(0)
        assertThat(input(bbh(), 'Code coverage (%)')).hasValue('85')
        assertThat(input(bbh(), 'Test pass rate (%)')).hasValue('97')
        ownErrors().findAll { !it.contains('409') }.isEmpty()
    }

    Locator bbh() {
        page.locator('.bbh')
    }

    Locator applications() {
        page.locator('section.applications')
    }

    Locator businessServices() {
        page.locator('section.business-services')
    }

    Locator chart(String title) {
        holding(page.locator('.chart'), ".chart-title:text-is('${title}')")
    }

    Locator fate(String title) {
        chart(title).locator('.fate-text')
    }

    Locator filters() {
        page.locator('.filters')
    }

    Locator crumbs() {
        page.locator('.breadcrumb .crumb, .breadcrumb .here')
    }

    List<String> facts() {
        page.locator('.level-header dt').all().collect { term ->
            "${term.textContent().trim()}: ${term.locator('xpath=following-sibling::dd[1]').textContent().trim()}".toString()
        }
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
