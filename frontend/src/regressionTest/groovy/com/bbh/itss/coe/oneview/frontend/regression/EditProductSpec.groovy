package com.bbh.itss.coe.oneview.frontend.regression

import com.bbh.itss.coe.oneview.frontend.support.ProductStore

import static com.bbh.itss.coe.oneview.frontend.support.ApiData.noFlutterSettings
import static com.bbh.itss.coe.oneview.frontend.support.ApiData.withoutResponseFields
import static com.bbh.itss.coe.oneview.frontend.support.StubApi.fixture
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat

class EditProductSpec extends EditorSpecification {

    def "saving product #id unchanged sends back exactly what was loaded, version included"() {
        given:
        def loaded = fixture("product-${id}.json") as Map
        ProductStore.recorded(api, id)
        open("/admin/products/$id/edit")

        when:
        button('Save changes', true).click()
        page.waitForURL("**/admin/products/$id")

        then:
        def body = awaitRequest('PUT', "/api/products/$id").json() as Map
        body == withoutResponseFields(loaded)
        body.version == loaded.version
        (loaded.services as List<Map>).findAll { (it.build as Map).tool != 'FLUTTER' }*.flutter.every { it == noFlutterSettings() }
        assertThat(snackBar()).containsText("${loaded.name} saved. Its pipelines get the new settings the next time they run.")
        ownErrors().isEmpty()

        where:
        id << [1]
    }

    def "services are moved and removed, and the save sends them in the new order; new services are left to Self-service"() {
        given:
        def loaded = withoutResponseFields(fixture('product-2.json') as Map)
        ProductStore.recorded(api, 2)
        open('/admin/products/2/edit')

        expect:
        assertThat(serviceNames()).hasText(['gateway', 'ledger', 'notifications', 'mobile-app'] as String[])
        assertThat(button('Add service', true)).hasCount(0)
        assertThat(button('Import devsecops_config.yaml', true)).hasCount(0)
        assertThat(link('Add services and pipelines', true)).hasAttribute('href', '/self-service?product=2')

        when:
        expandService('ledger')
        button('Move ledger up', true).click()

        then:
        assertThat(serviceNames()).hasText(['ledger', 'gateway', 'notifications', 'mobile-app'] as String[])
        assertThat(openService().locator('.service-name')).hasText('ledger')
        assertThat(button('Move ledger up', true)).isDisabled()
        assertThat(buttonIn(openService(), 'Duplicate service')).hasCount(0)
        assertThat(openService().locator("ov-label:text-is('Copy values from')")).hasCount(0)

        when:
        expandService('gateway')
        buttonIn(openService(), 'Remove service').click()

        then:
        assertThat(dialog().locator('h2')).hasText('Remove the service gateway?')
        assertThat(dialog()).containsText("Saving the product deletes the service's 3 pipelines and keys.")

        when:
        dialogButton('Remove service').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(serviceNames()).hasText(['ledger', 'notifications', 'mobile-app'] as String[])

        when:
        button('Save changes', true).click()
        page.waitForURL('**/admin/products/2')

        then:
        def request = awaitRequest('PUT', '/api/products/2')
        def body = request.json() as Map
        def byName = (loaded.services as List<Map>).collectEntries { [(it.name): it] }
        request.params() == [:]
        body.services == [byName.ledger, byName.notifications, byName['mobile-app']]
        body.findAll { it.key != 'services' } == loaded.findAll { it.key != 'services' }
        assertThat(page.locator('.service h2')).hasText(['ledger', 'notifications', 'mobile-app'] as String[])
        assertThat(page.locator('.generated')).hasCount(0)
        ownErrors().isEmpty()
    }

    def "several coverage reports are typed one per line and saved as typed"() {
        given:
        ProductStore.recorded(api, 1)
        open('/admin/products/1/edit')

        when:
        expandService('gui')
        showSection('Unit tests and coverage')
        input(openService(), 'Coverage reports').fill('**/build/reports/jacoco/test/*.xml\ngui/coverage/gui/lcov.info')
        button('Save changes', true).click()
        page.waitForURL('**/admin/products/1')

        then:
        ((awaitRequest('PUT', '/api/products/1').json().services as List<Map>)[0].unitTests as Map).coverageReportPath ==
                '**/build/reports/jacoco/test/*.xml\ngui/coverage/gui/lcov.info'
        ownErrors().isEmpty()
    }

    def "a Gradle service switched to Liquibase shows Database changes, drops its deployment once its changelog file is set, and switched back saves what was loaded"() {
        given:
        def loaded = fixture('product-1.json') as Map
        def gradle = ['General', 'Bitbucket', 'Build', 'Unit tests and coverage', 'Test jobs', 'Deployment', 'UrbanCode Deploy',
                      'SSH targets', 'AppScan SAST and DAST', 'SonarQube', 'Nexus IQ', 'GoldenFix', 'Monitoring'] as String[]
        ProductStore.recorded(api, 1)
        open('/admin/products/1/edit')
        expandService('gui')
        showSection('Build')

        expect:
        assertThat(sectionNames()).hasText(gradle)

        when:
        choose(openService(), 'Build tool', 'Liquibase (SQL / PL/SQL)')

        then:
        assertThat(sectionNames()).hasText((gradle[0..2] + 'Database changes' + gradle[3..-1]) as String[])

        when:
        showSection('Database changes')
        input(openService(), 'Changelog file').fill('db/changelog-master.xml')

        then:
        assertThat(sectionNames()).hasText(['General', 'Bitbucket', 'Build', 'Database changes', 'Unit tests and coverage', 'Test jobs',
                                            'AppScan SAST and DAST', 'SonarQube', 'Nexus IQ', 'GoldenFix',
                                            'Monitoring'] as String[])

        when:
        showSection('Build')
        choose(openService(), 'Build tool', 'Gradle')

        then:
        assertThat(sectionNames()).hasText(gradle)
        assertThat(input(openService(), 'Artifact path')).hasValue('build/libs/*.jar')

        when:
        button('Save changes', true).click()
        page.waitForURL('**/admin/products/1')

        then:
        awaitRequest('PUT', '/api/products/1').json() == withoutResponseFields(loaded)
        ownErrors().isEmpty()
    }
}
