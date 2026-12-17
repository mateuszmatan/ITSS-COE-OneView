package com.bbh.itss.coe.oneview.frontend.regression

import com.bbh.itss.coe.oneview.frontend.support.OvSpecification
import com.microsoft.playwright.Locator

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat

class AdminTabsSpec extends OvSpecification {

    static final Map<String, Map<String, String>> PARTS = [
            'Catalog'                    : ['Business Services': '/admin/departments', Products: '/admin/products'],
            'DevSecOps'                  : ['Service template'    : '/admin/template', 'Library defaults': '/admin/settings',
                                            'Bitbucket automation': '/admin/bitbucket', 'Jenkins automation': '/admin/jenkins'],
            'QM Metrics'                 : ['Applications and targets': '/admin/qa/applications', 'Business services': '/admin/qa/business-services',
                                            'Grafana panels'          : '/admin/qa/grafana'],
            'Agile COE'                  : [Teams                  : '/admin/agile/teams', Departments: '/admin/agile/departments',
                                            Questionnaire          : '/admin/agile/questionnaire', 'Roles and permissions': '/admin/agile/roles',
                                            Settings               : '/admin/agile/settings']]

    static final Map<String, String> AGILE_HEADINGS = [Departments            : 'Departments and their pillar', Questionnaire: 'Questionnaire',
                                                       'Roles and permissions': 'Roles of people', Settings: 'Assessments', Teams: 'Teams']

    def "the Admin page shows its heading, its description and its parts, with the pages of the open part below them"() {
        when:
        open('/admin/departments')

        then:
        assertThat(page.locator('h1')).hasText('OneView Admin')
        assertThat(page.locator('.page-header .page-description'))
                .hasText('Set up OneView for everyone: business services and their applications, what a new DevSecOps service gets and the settings every pipeline shares, the applications and quality targets of QM Metrics and the teams and assessments of Agile COE.')
        assertThat(page.locator('nav.part-bar a')).hasText(PARTS.keySet() as String[])
        PARTS.every { label, pages ->
            assertThat(part(label)).hasAttribute('href', pages.values().first())
            true
        }
        assertThat(page.locator('nav.part-bar')).hasAttribute('aria-label', 'OneView Admin')
        assertThat(page.locator('nav.tab-bar')).hasAttribute('aria-label', 'Catalog')
        isOpen('Catalog', 'Business Services')
        assertThat(page).hasTitle('Business Services · OneView Admin · BBH ITSS COE OneView')
        assertThat(page.locator('nav.sidebar a.active')).hasText('Admin')
        assertThat(menuLinks()).hasCount(0)
        ownErrors().isEmpty()
    }

    def "every part opens on its first page and lists its own pages only; a part with one page shows no second row"() {
        given:
        open('/admin/departments')

        expect:
        PARTS.every { label, pages ->
            part(label).click()
            page.waitForURL("**${pages.values().first()}")
            assertThat(page.locator('nav.part-bar a.active')).hasText(label)
            if (pages.size() == 1) {
                assertThat(tabs()).hasCount(0)
            } else {
                assertThat(tabs()).hasText(pages.keySet() as String[])
                pages.each { name, path -> assertThat(tab(name)).hasAttribute('href', path) }
            }
            true
        }
        ownErrors().isEmpty()
    }

    def "the parts and their pages switch between the departments, the products and the Library defaults, and Back returns"() {
        given:
        open('/admin/products')

        when:
        tab('Business Services').click()
        page.waitForURL('**/admin/departments')

        then:
        isOpen('Catalog', 'Business Services')
        assertThat(gridRows().locator('.name').first()).hasText('AI Lab')
        assertThat(page).hasTitle(~'^Business Services · OneView Admin')

        when:
        part('DevSecOps').click()
        page.waitForURL('**/admin/template')
        tab('Library defaults').click()
        page.waitForURL('**/admin/settings')

        then:
        isOpen('DevSecOps', 'Library defaults')
        assertThat(field('Jenkins URL')).hasValue('https://jenkins.bbh.com')
        assertThat(page).hasTitle(~'^Library defaults · OneView Admin')

        when:
        part('Catalog').click()
        page.waitForURL('**/admin/departments')
        tab('Products').click()
        page.waitForURL('**/admin/products')

        then:
        isOpen('Catalog', 'Products')
        assertThat(page.locator('section.department h2').first()).hasText('AI Lab')

        when:
        page.goBack()
        page.goBack()
        page.waitForURL('**/admin/settings')

        then:
        isOpen('DevSecOps', 'Library defaults')
        assertThat(page.locator('h1')).hasText('OneView Admin')
        ownErrors().isEmpty()
    }

    def "the parts of QM Metrics and of Agile COE open their administration"() {
        given:
        open('/admin/template')

        when:
        part('QM Metrics').click()
        page.waitForURL('**/admin/qa/applications')

        then:
        isOpen('QM Metrics', 'Applications and targets')
        assertThat(page).hasTitle('Applications and targets · QM Metrics · OneView Admin · BBH ITSS COE OneView')
        assertThat(page.locator('.bbh h2')).hasText('BBH quality targets')
        assertThat(contextBar()).isVisible()

        when:
        tab('Business services').click()
        page.waitForURL('**/admin/qa/business-services')

        then:
        isOpen('QM Metrics', 'Business services')
        assertThat(page).hasTitle('Business services · QM Metrics · OneView Admin · BBH ITSS COE OneView')
        assertThat(page.locator('.business-services h2')).hasText('Business services and their line of business')
        assertThat(contextBar()).hasCount(0)

        when:
        tab('Grafana panels').click()
        page.waitForURL('**/admin/qa/grafana')

        then:
        isOpen('QM Metrics', 'Grafana panels')
        assertThat(page).hasTitle('Grafana panels · QM Metrics · OneView Admin · BBH ITSS COE OneView')
        assertThat(page.locator('.dashboard h2')).hasText('Quality dashboard in Grafana')
        assertThat(contextBar()).hasCount(0)

        when:
        part('Agile COE').click()
        page.waitForURL('**/admin/agile/teams')

        then:
        isOpen('Agile COE', 'Teams')
        assertThat(page).hasTitle('Teams · Agile COE · OneView Admin · BBH ITSS COE OneView')
        assertThat(page.locator('.teams h2')).hasText('Teams')
        assertThat(page.locator('ov-agile-view-as')).isVisible()

        and:
        AGILE_HEADINGS.every { String name, String heading ->
            tab(name).click()
            page.waitForURL("**${PARTS['Agile COE'][name]}")
            isOpen('Agile COE', name)
            assertThat(page).hasTitle("${name} · Agile COE · OneView Admin · BBH ITSS COE OneView".toString())
            assertThat(page.locator('main h2').first()).hasText(heading)
            assertThat(page.locator('ov-agile-view-as')).isVisible()
            true
        }

        when:
        part('DevSecOps').click()
        page.waitForURL('**/admin/template')

        then:
        isOpen('DevSecOps', 'Service template')
        assertThat(contextBar()).hasCount(0)
        ownErrors().isEmpty()
    }

    def "the former address of the QM Metrics administration forwards to its first page and keeps its query parameters"() {
        when:
        open('/admin/qa?range=90d')
        page.waitForURL('**/admin/qa/applications?range=90d')

        then:
        isOpen('QM Metrics', 'Applications and targets')
        assertThat(page.locator('.bbh h2')).hasText('BBH quality targets')
        ownErrors().isEmpty()
    }

    Locator tabs() {
        page.locator('nav.tab-bar a')
    }

    void isOpen(String part, String tab = null) {
        assertThat(page.locator('nav.part-bar a.active')).hasText(part)
        assertThat(page.locator('nav.part-bar a[aria-current]')).hasCount(1)
        if (tab) {
            assertThat(page.locator('nav.tab-bar a.active')).hasText(tab)
            assertThat(this.tab(tab)).hasAttribute('aria-current', 'page')
            assertThat(page.locator('nav.tab-bar a[aria-current]')).hasCount(1)
        } else {
            assertThat(tabs()).hasCount(0)
        }
    }
}
