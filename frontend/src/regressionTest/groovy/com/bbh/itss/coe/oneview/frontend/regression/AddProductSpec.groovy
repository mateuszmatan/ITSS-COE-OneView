package com.bbh.itss.coe.oneview.frontend.regression

import com.bbh.itss.coe.oneview.frontend.support.ProductStore
import groovy.json.JsonSlurper

import static com.bbh.itss.coe.oneview.frontend.support.StubResponse.problem
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat

class AddProductSpec extends EditorSpecification {

    def "a new product starts from its department and name, and its code follows the name until the code is typed"() {
        when:
        open('/admin/products/new')
        dialogButton('Cancel').click()
        page.waitForURL('**/admin/products')

        then:
        assertThat(page.locator('h1')).hasText('OneView Admin')

        when:
        open('/admin/products/new')
        dialogButton('Continue').click()

        then:
        assertThat(errorOf(dialog(), 'Business Service')).hasText('Required')
        assertThat(errorOf(dialog(), 'Product name')).hasText('Required')

        when:
        choose(dialog(), 'Business Service', 'Fund Services')
        input(dialog(), 'Product name').fill('Cert Scanner')
        dialogButton('Continue').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(selected(productFields(), 'Business Service')).hasText('Fund Services')
        assertThat(input(productFields(), 'Name')).hasValue('Cert Scanner')
        assertThat(input(productFields(), 'Code')).hasValue('CERTSCANNER')

        when:
        input(productFields(), 'Name').fill('Cert Scanner Next')

        then:
        assertThat(input(productFields(), 'Code')).hasValue('CERTSCANNERNEXT')

        when:
        input(productFields(), 'Code').fill('CERTNEXT')
        input(productFields(), 'Name').fill('Cert Scanner Two')
        page.waitForTimeout(600)

        then:
        assertThat(input(productFields(), 'Code')).hasValue('CERTNEXT')
        api.requests('GET', '/api/products/code-suggestion')*.params()*.name == ['Cert Scanner', 'Cert Scanner Next']
        ownErrors().isEmpty()
    }

    def "a product is added with its details alone after the server's field errors are corrected, and its page leads to Self-service"() {
        given:
        api.respond('POST', '/api/products', problem(400, 'Bad Request', 'Some values are not valid', [errors: [
                [field: 'code', message: 'another product already uses this code'],
                [field: 'version', message: 'must be empty for a new product']]]))
        startProduct('CertScanner Next')

        expect:
        assertThat(page.locator('.page-description')).hasText('Describe the product. Its services and pipelines are added in ' +
                'Self-service, by hand or from a devsecops_config.yaml or config.yaml.')
        assertThat(page.locator('section.services')).hasCount(0)
        assertThat(button('Add service', true)).hasCount(0)
        assertThat(button('Import devsecops_config.yaml', true)).hasCount(0)
        assertThat(productFields().locator("ov-label:text-is('Jenkins agents')")).hasCount(0)

        when:
        input(productFields(), 'Code').clear()
        input(productFields(), 'Code').pressSequentially('cert-2')
        fillIn(productFields(), ['Name'          : 'CertScanner Next', 'Owner team': 'Technology Architecture',
                                 'Description'   : 'The next generation of the certificate scanner',
                                 'Contact e-mail': 'ta-team@bbh.com'])

        then:
        assertThat(input(productFields(), 'Code')).hasValue('CERT-2')

        when:
        button('Add product', true).click()

        then:
        assertThat(saveError()).hasText('The portal did not accept some values. They are marked in the form.')
        assertThat(errorOf(productFields(), 'Code')).hasText('another product already uses this code')
        assertThat(page.locator('.banner .problems li')).hasText(['version: must be empty for a new product'] as String[])
        api.requests('POST', '/api/products').size() == 1

        when:
        ProductStore.created(api, 3)
        input(productFields(), 'Code').fill('CERTNEXT')

        then:
        assertThat(errorOf(productFields(), 'Code')).hasCount(0)

        when:
        button('Add product', true).click()
        page.waitForURL('**/admin/products/3')

        then:
        api.requests('POST', '/api/products').size() == 2
        api.lastRequest('POST', '/api/products').params() == [:]
        api.lastRequest('POST', '/api/products').json() == expected('new-product-request.json')
        assertThat(page.locator('h1')).hasText('CertScanner Next')
        assertThat(snackBar()).containsText('CertScanner Next added. Add its services and pipelines in Self-service.')
        assertThat(page.locator('.empty-state h3')).hasText('This product has no services yet')
        assertThat(link('Add services and pipelines', true)).hasAttribute('href', '/self-service?product=3')
        assertThat(page.locator('.generated')).hasCount(0)
        ownErrors().findAll { !it.contains('400') }.isEmpty()
    }

    static Object expected(String name) {
        new JsonSlurper().parse(AddProductSpec.getResource(name))
    }
}
