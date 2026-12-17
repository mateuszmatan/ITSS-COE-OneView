package com.bbh.itss.coe.oneview.frontend.smoke

import com.bbh.itss.coe.oneview.frontend.support.OneViewStubApi
import com.bbh.itss.coe.oneview.frontend.support.OvSpecification
import com.microsoft.playwright.Page
import spock.lang.IgnoreIf

import static com.bbh.itss.coe.oneview.frontend.support.StubApi.fixture
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat

class GuiSmokeSpec extends OvSpecification {

    static final List<Map<String, String>> SECTIONS = [
            [label      : 'Pipelines', heading: 'DevSecOps Pipelines', path: '/pipelines',
             description: 'Every automated build, test and security pipeline of the business service or application chosen above. Open one to see its key, its Jenkinsfile and its latest runs.'],
            [label      : 'Self-service', heading: 'DevSecOps Self-service', path: '/self-service',
             description: 'Set up the DevSecOps pipelines of your product, or change them, in five guided steps: OneView fills the settings of a service from its repository and can create the Jenkins jobs for you. No DevSecOps knowledge needed.'],
            [label      : 'Pipeline Monitoring', heading: 'DevSecOps Pipeline Monitoring', path: '/monitoring',
             description: 'How the pipelines of every product are doing: whether their latest runs passed, and how often and how safely changes reach production.'],
            [label      : 'OWASP SAMM', heading: 'DevSecOps OWASP SAMM', path: '/samm',
             description: 'Software Assurance Maturity Model (OWASP SAMM v2.0) across BBH applications and business services. Continuous security posture scoring derived from pipeline health and verification gates.']]

    static final List<Map<String, String>> TOOL_SECTIONS = [
            [label      : 'Action history', heading: 'OneView Action History', path: '/history',
             description: 'History and audit log of all operations in OneView, in every area: who, when, what was done and the result.'],
            [label      : 'Admin', heading: 'OneView Admin', path: '/admin/products',
             description: 'Set up OneView for everyone: business services and their applications, what a new DevSecOps service gets and the settings every pipeline shares, the applications and quality targets of QM Metrics and the teams and assessments of Agile COE.']]

    static final Map<String, Map<String, String>> ADMIN_PARTS = [
            'Catalog'                    : ['Business Services': '/admin/departments', Products: '/admin/products'],
            'DevSecOps'                  : ['Service template'    : '/admin/template', 'Library defaults': '/admin/settings',
                                            'Bitbucket automation': '/admin/bitbucket', 'Jenkins automation': '/admin/jenkins'],
            'QM Metrics'                 : ['Applications and targets': '/admin/qa/applications', 'Business services': '/admin/qa/business-services',
                                            'Grafana panels'          : '/admin/qa/grafana'],
            'Agile COE'                  : [Teams                  : '/admin/agile/teams', Departments: '/admin/agile/departments',
                                            Questionnaire          : '/admin/agile/questionnaire', 'Roles and permissions': '/admin/agile/roles',
                                            Settings               : '/admin/agile/settings']]

    static final String REGENERATED_KEY = '3f9d2c4e-8a1b-4c7d-9e2f-5b6a7c8d1e04'

    static final String GENERATED_KEY = '9c4e1a7b-2d3f-4e5a-8b6c-7d8e9f0a1b2c'

    static final String CORPORATE_TECHNOLOGY = "localStorage.setItem('oneview.department', '3')"

    def "the portal shows its title, the areas in its side menu, the DevSecOps sections at the top and the footer"() {
        when:
        open('/monitoring')

        then:
        assertThat(page.locator('header .brand-name')).hasText('BBH ITSS COE OneView')
        assertThat(sideLinks()).hasText(SIDE_MENU as String[])
        assertThat(page.locator('nav.sidebar a.active')).hasText('DevSecOps')
        assertThat(menuLinks()).hasText(MENU as String[])
        assertThat(activeMenuLink()).hasText('Pipeline Monitoring')
        !page.locator('header.topbar').textContent().contains('Beadle')
        (SECTIONS + TOOL_SECTIONS).every { section -> !page.locator('header.topbar').textContent().contains(section.description) }
        assertThat(page.locator('footer')).containsText('BBH 2026')

        when:
        open('/admin/products')

        then:
        assertThat(page.locator('nav.sidebar a.active')).hasText('Admin')
        assertThat(menuLinks()).hasCount(0)
        ownErrors().isEmpty()
    }

    def "the product list groups the products by department with the tally of their pipelines"() {
        when:
        open('/admin/products')

        then:
        assertThat(page.locator('section.department h2').first()).isVisible()
        assertThat(page.locator('section.department .tally').first())
                .hasText(~/^\d+ products?, \d+ pipelines?(, \d+ keys? invalidated)?$/)
        assertThat(page.locator('.toolbar .summary'))
                .hasText(~/^\d+ products? in \d+ business services?(, \d+ not in a business service)?$/)
        ownErrors().isEmpty()
    }

    def "every menu link and admin tab opens its section with the heading and active state"() {
        given:
        open('/monitoring')

        expect:
        (SECTIONS.drop(2) + SECTIONS.take(2)).every { section ->
            menuLink(section.label).click()
            page.waitForURL("**${section.path}")
            assertThat(page.locator('h1')).hasText(section.heading)
            assertThat(page.locator('.page-header .page-description')).hasText(section.description)
            assertThat(activeMenuLink()).hasText(section.label)
            true
        }

        and:
        TOOL_SECTIONS.every { section ->
            sideLink(section.label).click()
            page.waitForURL("**${section.path}")
            assertThat(page.locator('h1')).hasText(section.heading)
            assertThat(page.locator('.page-header .page-description')).hasText(section.description)
            assertThat(page.locator('nav.sidebar a.active')).hasText(section.label)
            true
        }

        and:
        open('/admin/departments')
        assertThat(page.locator('nav.part-bar a')).hasText(ADMIN_PARTS.keySet() as String[])
        ADMIN_PARTS.every { name, pages ->
            part(name).click()
            page.waitForURL("**${pages.values().first()}")
            assertThat(page.locator('nav.part-bar a.active')).hasText(name)
            pages.size() == 1 || pages.every { label, path ->
                tab(label).click()
                page.waitForURL("**$path")
                assertThat(page.locator('h1')).hasText('OneView Admin')
                assertThat(page.locator('nav.tab-bar a.active')).hasText(label)
                assertThat(tab(label)).hasAttribute('aria-current', 'page')
                true
            }
        }
        ownErrors().isEmpty()
    }

    @IgnoreIf({ OvSpecification.remoteBaseUrl() })
    def "key pages open from direct links, render API data without stray icons, and fit narrow viewports"() {
        given:
        page.addInitScript(CORPORATE_TECHNOLOGY)

        expect:
        [['/pipelines', 'DevSecOps Pipelines'],
         ['/pipelines/1', 'Full pipeline'],
         ['/history', 'OneView Action History'],
         ['/qa', 'QM Metrics'],
         ['/agile', 'Agile COE'],
         ['/admin/qa', 'OneView Admin'],
         ['/admin/qa/business-services', 'OneView Admin'],
         ['/admin/qa/grafana', 'OneView Admin'],
         ['/admin/agile', 'OneView Admin'],
         ['/admin/products/1', 'CertScanner'],
         ['/monitoring/products/1', 'CertScanner'],
         ['/monitoring/pipelines/1', 'Full pipeline']].every { List<String> pair ->
            def (path, heading) = pair
            open(path)
            assertThat(page.locator('h1').first()).containsText(heading)
            assert page.locator('svg-icon').count() == page.locator('ov-help svg-icon').count()
            true
        }

        and:
        page.setViewportSize(800, 900)
        ['/', '/pipelines', '/self-service', '/monitoring', '/qa', '/agile', '/admin/products', '/admin/qa', '/admin/qa/business-services',
         '/admin/qa/grafana', '/admin/agile'].every { String path ->
            open(path)
            assert (page.evaluate('() => document.documentElement.scrollWidth - document.documentElement.clientWidth') as int) == 0
            true
        }
        ownErrors().isEmpty()
    }

    @IgnoreIf({ OvSpecification.remoteBaseUrl() })
    def "every page of Agile COE opens from a direct link: the three levels, the tabs of a product, a personal questionnaire link and the administration"() {
        given:
        open('/')
        def link = (api as OneViewStubApi).agile.with {
            startedAssessment(1, ['cert.member01@bbh.com', 'cert.member02@bbh.com', 'cert.member03@bbh.com'], 1)
            linkOf('cert.member03@bbh.com')
        }
        def pages = [['/agile', null, 'Agile maturity by department'],
                     ['/agile', 3, 'Maturity by product'],
                     ['/agile', 1, 'Agile maturity assessment']] +
                ['questionnaire', 'participants', 'results', 'reports', 'metrics', 'notifications'].collect { ["/agile?tab=$it".toString(), 1, 'Agile maturity assessment'] } +
                [[link, null, 'Introduction'],
                 ['/admin/agile/teams', null, 'Teams'],
                 ['/admin/agile/departments', null, 'Departments and their pillar'],
                 ['/admin/agile/questionnaire', null, 'Value Delivery'],
                 ['/admin/agile/roles', null, 'Permissions of the roles'],
                 ['/admin/agile/settings', null, 'Delivery of notifications']]

        expect:
        [WIDTH, 800].every { int width ->
            page.setViewportSize(width, 900)
            pages.every { List entry ->
                def (path, scope, text) = entry
                page.evaluate("""() => {
                    localStorage.removeItem('oneview.department');
                    localStorage.removeItem('oneview.application');
                    ${scope == 3 ? "localStorage.setItem('oneview.department', '3');" : ''}
                    ${scope == 1 ? "localStorage.setItem('oneview.department', '3'); localStorage.setItem('oneview.application', '1');" : ''}
                }""".toString())
                open(path as String)
                assertThat(page.locator('main')).containsText(text as String)
                assert page.locator('svg-icon').count() == page.locator('ov-help svg-icon').count()
                assert (page.evaluate('() => document.documentElement.scrollWidth - document.documentElement.clientWidth') as int) == 0
                true
            }
        }
        ownErrors().isEmpty()
    }

    @IgnoreIf({ OvSpecification.remoteBaseUrl() })
    def "a grid wider than its box shows whole cells and scrolls horizontally"() {
        given: 'the Action History in a window narrower than its columns'
        page.setViewportSize(600, 900)
        open('/history')
        page.locator('ov-grid .ag-row').first().waitFor()

        expect: 'columns fit their content, the grid scrolls instead and no style shrinks the bar ag-grid sized'
        def bar = page.evaluate('''() => {
            const viewport = document.querySelector('ov-grid .ag-body-horizontal-scroll-viewport');
            const cut = [...document.querySelectorAll('ov-grid .ag-cell')].filter((cell) => cell.scrollWidth > cell.clientWidth + 1);
            return { wider: viewport.scrollWidth > viewport.clientWidth, cut: cut.length,
                     height: getComputedStyle(viewport).height, sized: viewport.style.height };
        }''') as Map
        bar.wider
        bar.cut == 0
        bar.height == bar.sized
        ownErrors().isEmpty()
    }

    @IgnoreIf({ OvSpecification.remoteBaseUrl() })
    def "the service editor keeps icons to its vertical section menu and the help of its fields"() {
        when:
        open('/admin/products/1/edit')
        page.locator('ov-panel .accordion-button').first().click()

        then:
        assertThat(page.locator('.rail svg-icon svg').first()).isVisible()
        assertThat(page.locator('ov-help svg-icon svg').first()).isVisible()
        page.locator('svg-icon').count() == page.locator('.rail svg-icon').count() + page.locator('ov-help svg-icon').count()
        ownErrors().isEmpty()
    }

    @IgnoreIf({ OvSpecification.remoteBaseUrl() })
    def "an invalidated pipeline key is regenerated with a visible text button"() {
        given:
        api.respond('POST', '/api/pipelines/9/keys', fixture('pipeline-9-regenerated.json'))

        when:
        open('/admin/products/2')
        def regenerate = button('Regenerate key of the SAST scanning pipeline')

        then:
        assertThat(regenerate).hasCount(1)
        assertThat(regenerate).isVisible()
        regenerate.locator('svg-icon').count() == 0

        when:
        regenerate.click()

        then:
        assertThat(page.locator('.key-value', new Page.LocatorOptions().setHasText(REGENERATED_KEY))).isVisible()
        assertThat(snackBar())
                .containsText('SAST scanning pipeline of mobile-app has a new key')
        assertThat(button('Regenerate key')).hasCount(0)
        api.requests('POST', '/api/pipelines/9/keys').size() == 1
        ownErrors().isEmpty()
    }

    @IgnoreIf({ OvSpecification.remoteBaseUrl() })
    def "the product page leads to Self-service, where a new service gets its pipeline and the Jenkinsfile with its key"() {
        given:
        def saved = fixture('product-1.json') as Map
        def services = saved.services as List<Map>
        saved.services = [services[0], services[1], services[0] + [id: 7, name: 'gui-copy']]
        saved.version = (saved.version as int) + 1
        api.on('PUT', '/api/products/1') { saved }
        api.get('/api/products/1') { productSaved() ? saved : fixture('product-1.json') }
        api.get('/api/products/1/pipelines') {
            fixture(productSaved() ? 'product-1-pipelines-with-new-service.json' : 'product-1-pipelines.json')
        }

        when:
        open('/admin/products/1')
        page.locator('.services-intro a').click()
        page.waitForURL('**/self-service?product=1')
        assertThat(radio(page.locator('section.step'), 'A product in the portal')).hasAttribute('aria-checked', 'true')
        assertThat(page.locator('section.step dl.rows')).isVisible()
        button('Next: Pipeline').click()
        radio(page.locator('section.step'), 'Full').click()
        button('Next: Services').click()
        button('Add a service').click()
        choose(dialog(), 'Copy values from', 'gui')
        input(dialog(), 'Service name').fill('gui-copy')
        dialogButton('Add service').click()
        button('Next: Review').click()
        button('Save the changes').click()

        then:
        assertThat(page.locator('section.step h2')).hasText('CertScanner is saved. Now do these steps in order')
        assertThat(page.locator('.jenkinsfile .code-block', new Page.LocatorOptions().setHasText(GENERATED_KEY))).isVisible()
        api.lastRequest('PUT', '/api/products/1').params() == [pipelineType: 'FULL']
        api.lastRequest('PUT', '/api/products/1').json().services*.id == [1, 2, null]
        ownErrors().isEmpty()
    }

    def "the landing page has a card for every area and the side menu opens each of them"() {
        when:
        open('/')

        then:
        assertThat(page.locator('h1')).hasText('ITSS COE OneView')
        assertThat(sideLinks()).hasText(SIDE_MENU as String[])
        assertThat(page.locator('nav.sidebar a.active')).hasText('Main Landing Page')
        assertThat(page.locator('a.area-card h2')).hasText(AREAS as String[])
        assertThat(menuLinks()).hasCount(0)
        assertThat(page.locator('header nav.areas')).hasCount(0)

        when:
        page.locator('a.area-card', new Page.LocatorOptions().setHasText('QM Metrics')).click()

        then:
        page.waitForURL('**/qa')
        assertThat(page.locator('h1')).hasText('QM Metrics')
        assertThat(page.locator('nav.sidebar a.active')).hasText('QM Metrics')

        when:
        sideLink('Agile COE').click()

        then:
        page.waitForURL('**/agile')
        assertThat(page.locator('h1')).hasText('Agile COE')

        when:
        sideLink('DevSecOps').click()

        then:
        page.waitForURL('**/monitoring')
        assertThat(page.locator('h1')).hasText('DevSecOps Pipeline Monitoring')
        assertThat(menuLinks()).hasText(MENU as String[])

        when:
        sideLink('Main Landing Page').click()

        then:
        page.waitForURL(url('/'))
        assertThat(page.locator('a.area-card')).hasCount(3)
        ownErrors().isEmpty()
    }

    def "an unknown address falls back to the landing page"() {
        when:
        open('/no-such-page')

        then:
        page.waitForURL(url('/'))
        assertThat(page.locator('h1')).hasText('ITSS COE OneView')
    }

    boolean productSaved() {
        !api.requests('PUT', '/api/products/1').isEmpty()
    }
}
