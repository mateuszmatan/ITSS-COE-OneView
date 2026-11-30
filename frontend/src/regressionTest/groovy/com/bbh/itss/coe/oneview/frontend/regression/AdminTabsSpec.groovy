package com.bbh.itss.coe.oneview.frontend.regression

import com.bbh.itss.coe.oneview.frontend.support.OvSpecification
import com.microsoft.playwright.Locator

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat

class AdminTabsSpec extends OvSpecification {

    static final Map<String, Map<String, String>> PARTS = [
            'Catalog'                    : ['Business Services': '/admin/departments', Products: '/admin/products'],
            'DevSecOps'                  : ['Service template'    : '/admin/template', 'Library defaults': '/admin/settings',
                                            'Bitbucket automation': '/admin/bitbucket', 'Jenkins automation': '/admin/jenkins'],
            'QM Metric Tool'             : ['Applications and targets': '/admin/qa'],
            'Agile Assessment & Adoption': ['Teams and assessments': '/admin/agile']]

    def "the Admin page shows its heading, its description and its parts, with the pages of the open part below them"() {
        when:
        open('/admin/departments')

        then:
        assertThat(page.locator('h1')).hasText('OneView Admin')
        assertThat(page.locator('.page-header .page-description'))
                .hasText('Set up OneView for everyone: business services and their applications, what a new DevSecOps service gets and the settings every pipeline shares, the quality targets of the QM Metric Tool and the agile teams and their assessments.')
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

    def "the parts of the QM Metric Tool and of Agile Assessment & Adoption open their administration"() {
        given:
        open('/admin/template')

        when:
        part('QM Metric Tool').click()
        page.waitForURL('**/admin/qa')

        then:
        isOpen('QM Metric Tool')
        assertThat(page).hasTitle('QM Metric Tool · OneView Admin · BBH ITSS COE OneView')
        assertThat(page.locator('.bbh h2')).hasText('BBH quality targets')
        assertThat(contextBar()).isVisible()

        when:
        part('Agile Assessment & Adoption').click()
        page.waitForURL('**/admin/agile')

        then:
        isOpen('Agile Assessment & Adoption')
        assertThat(page).hasTitle('Agile Assessment & Adoption · OneView Admin · BBH ITSS COE OneView')
        assertThat(page.locator('.teams h2')).hasText('Application teams')

        when:
        part('DevSecOps').click()
        page.waitForURL('**/admin/template')

        then:
        isOpen('DevSecOps', 'Service template')
        assertThat(contextBar()).hasCount(0)
        ownErrors().isEmpty()
    }

    Locator tabs() {
        page.locator('nav.tab-bar a')
    }

    /** The part is the open one and, when it has more than one page, so is the page. */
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
