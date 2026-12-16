package com.bbh.itss.coe.oneview.frontend.regression

import com.bbh.itss.coe.oneview.frontend.support.StubResponse
import com.microsoft.playwright.options.SelectOption

import java.util.regex.Pattern

import static com.bbh.itss.coe.oneview.frontend.support.ApiData.ISSUED_AT
import static com.bbh.itss.coe.oneview.frontend.support.ApiData.activeKey
import static com.bbh.itss.coe.oneview.frontend.support.ApiData.hint
import static com.bbh.itss.coe.oneview.frontend.support.ApiData.keyValue
import static com.bbh.itss.coe.oneview.frontend.support.ApiData.revokedKey
import static com.bbh.itss.coe.oneview.frontend.support.StubApi.fixture
import static com.bbh.itss.coe.oneview.frontend.support.StubResponse.problem
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat

class PipelineKeysSpec extends ProductPageSpecification {

    static final String GUI_FULL_KEY = '7b62170e-5c42-4bec-8cbc-035977e3299e'
    static final String REGENERATED_KEY = '3f9d2c4e-8a1b-4c7d-9e2f-5b6a7c8d1e04'
    static final Pattern KEY_VALUE = ~/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/

    def "keys show by their hint until shown, and are copied whole"() {
        given:
        recordClipboard()
        open('/admin/products/1')

        expect:
        assertThat(keyOf('gui', 'Full')).hasText('7b62170e…299e')
        assertThat(keyOf('gui', 'SAST scanning')).hasText('2c0ca4f4…e713')
        !page.locator('main').textContent().contains(GUI_FULL_KEY)

        when:
        pipelineButton('gui', 'Full', 'Show the key of the full pipeline').click()

        then:
        assertThat(pipelineButton('gui', 'Full', 'Hide the key of the full pipeline')).hasText('Hide key')
        assertThat(keyOf('gui', 'Full')).hasText(GUI_FULL_KEY)
        assertThat(keyOf('gui', 'SAST scanning')).hasText('2c0ca4f4…e713')

        when:
        pipelineButton('gui', 'Full', 'Hide the key of the full pipeline').click()
        pipelineButton('gui', 'Full', 'Copy the key of the full pipeline').click()

        then:
        assertThat(keyOf('gui', 'Full')).hasText('7b62170e…299e')
        assertThat(snackBar()).containsText('Key copied to the clipboard')
        copiedTexts() == [GUI_FULL_KEY]
        ownErrors().isEmpty()
    }

    def "the product page adds no pipeline of its own and opens Self-service with the product chosen"() {
        when:
        open('/admin/products/1')

        then:
        assertThat(page.locator('section.service')).hasCount(2)
        assertThat(button('Add pipeline')).hasCount(0)
        assertThat(page.locator('.services-intro')).containsText('A new service, or another pipeline for these services, is added in ' +
                'Self-service, by hand or from a devsecops_config.yaml or config.yaml.')
        assertThat(page.locator('.generated')).hasCount(0)

        when:
        page.locator('.services-intro a').click()
        page.waitForURL('**/self-service?product=1')

        then:
        assertThat(page.locator('h1')).hasText('DevSecOps Self-service')
        assertThat(radio(page.locator('section.step'), 'A product in the portal')).hasAttribute('aria-checked', 'true')
        assertThat(selected(page.locator('section.step'), 'Business Service')).hasText('Corporate Technology')
        assertThat(selected(page.locator('section.step'), 'Product')).hasText('CertScanner (CERTSCANNER)')
        ownErrors().isEmpty()
    }

    def "the settings of a Security pipeline are saved from the product page after its field errors are fixed"() {
        given:
        def stored = ((fixture('product-2-pipelines.json') as List<Map>)[0].pipelines as List<Map>).find { it.type == 'SECURITY' }
        def saved = stored + [agentLabels: ['linux-agent', 'docker'], jenkinsJob: 'DevSecOps/PAYHUB/gateway-security-scan',
                              jenkinsJobUrl: 'https://jenkins.bbh.com/job/DevSecOps/job/PAYHUB/job/gateway-security-scan/',
                              extendedPipelineJob: 'DevSecOps/PAYHUB/gateway-extended-run', description: 'Nightly security scan',
                              optionalSteps: ['unitTests', 'sonarQube'], version: 1]
        api.respond('PUT', '/api/pipelines/5', problem(400, 'Bad Request', 'Some values are not valid',
                [errors: [[field: 'jenkinsJob', message: 'another pipeline already runs in this Jenkins job']]]))
        open('/admin/products/2')

        when:
        pipelineAction('gateway', 'Security', 'Edit pipeline settings')

        then:
        assertThat(dialog().locator('h2')).containsText('Settings of the pipeline')
        assertThat(dialog().locator('.intro')).hasText('Where and how Jenkins runs this pipeline of gateway. Its type cannot be changed.')
        assertThat(input(dialog(), 'Pipeline type')).isDisabled()
        optionsOf(dialog(), 'Pipeline type') == ['Security']
        assertThat(input(dialog(), 'Jenkins job')).hasValue('DevSecOps/PAYHUB/gateway-security')
        assertThat(input(dialog(), 'Extended pipeline job')).hasValue('DevSecOps/PAYHUB/gateway-extended')
        assertThat(dialog().locator("ov-label:text-is('Security pipeline job')")).hasCount(0)
        input(dialog(), 'Steps a pipeline of its own design may leave out').locator('option').allTextContents()*.trim() ==
                ['Unit tests', 'Dependencies scan (Nexus IQ)', 'SAST (AppScan)', 'SonarQube']

        when:
        input(dialog(), 'Jenkins agents').fill('linux-agent, docker')
        input(dialog(), 'Extended pipeline job').fill('DevSecOps/../gateway-extended')
        input(dialog(), 'Description').fill('Nightly security scan')
        input(dialog(), 'Steps a pipeline of its own design may leave out')
                .selectOption([new SelectOption().setLabel('SonarQube'), new SelectOption().setLabel('Unit tests')] as SelectOption[])
        dialogButton('Save settings').click()

        then:
        assertThat(errorOf(dialog(), 'Extended pipeline job')).hasText("A job path such as DevSecOps/CERT/backend-api-extended, without '..'")
        api.requests('PUT', '/api/pipelines/5').isEmpty()

        when:
        input(dialog(), 'Extended pipeline job').fill('DevSecOps/PAYHUB/gateway-extended-run')
        dialogButton('Save settings').click()

        then:
        assertThat(errorOf(dialog(), 'Jenkins job')).hasText('another pipeline already runs in this Jenkins job')
        assertThat(dialog()).isVisible()

        when:
        api.respond('PUT', '/api/pipelines/5', saved)
        input(dialog(), 'Jenkins job').fill('DevSecOps/PAYHUB/gateway-security-scan')
        dialogButton('Save settings').click()

        then:
        assertThat(dialog()).hasCount(0)
        api.requests('PUT', '/api/pipelines/5').size() == 2
        api.lastRequest('PUT', '/api/pipelines/5').json() == [
                type               : 'SECURITY', agentLabels: ['linux-agent', 'docker'],
                extendedPipelineJob: 'DevSecOps/PAYHUB/gateway-extended-run', securityPipelineJob: null,
                jenkinsJob         : 'DevSecOps/PAYHUB/gateway-security-scan', description: 'Nightly security scan',
                version            : 0, optionalSteps: ['unitTests', 'sonarQube']]
        assertThat(snackBar()).containsText('Pipeline settings saved. Jenkins uses them the next time the pipeline runs.')
        assertThat(pipelineRow('gateway', 'Security')).containsText('DevSecOps/PAYHUB/gateway-security-scan')
        assertThat(pipelineTypes('gateway')).hasCount(3)
        ownErrors().findAll { !it.contains('400') }.isEmpty()
    }

    def "a key invalidated with a reason is regenerated from its history, and the old key stays invalidated"() {
        given:
        def original = fixture('pipeline-2.json') as Map
        def oldKey = original.activeKey as Map
        def revoked = original + [enabled: false, activeKey: null, keys: null]
        def history = revoked + [keys: [revokedKey(oldKey, 'Key printed in a build log', '2026-10-05T09:30:00Z')]]
        def newValue = keyValue(42)
        def newKey = activeKey(42, newValue, '2026-10-05T09:45:00Z')
        def regenerated = original + [enabled: true, activeKey: newKey, keys: [newKey] + (history.keys as List)]
        api.respond('POST', '/api/pipelines/2/keys/revoke', revoked)
        api.respond('GET', '/api/pipelines/2', history)
        api.respond('POST', '/api/pipelines/2/keys', regenerated)
        open('/admin/products/1')

        when:
        pipelineAction('gui', 'SAST scanning', 'Invalidate key')

        then:
        assertThat(dialog().locator('h2')).hasText('Invalidate the key of the pipeline gui · SAST scanning?')
        assertThat(dialog().locator('.banner')).containsText('The SAST scanning pipeline of gui is refused its settings from now on and stops at its next start.')

        when:
        dialogButton('Invalidate key').click()

        then:
        assertThat(errorOf(dialog(), 'Reason')).hasText('Required')
        api.requests('POST', '/api/pipelines/2/keys/revoke').isEmpty()

        when:
        input(dialog(), 'Reason').fill('  Key printed in a build log  ')
        dialogButton('Invalidate key').click()

        then:
        assertThat(dialog()).hasCount(0)
        awaitRequest('POST', '/api/pipelines/2/keys/revoke').json() == [reason: 'Key printed in a build log']
        assertThat(snackBar()).containsText('Key invalidated. The pipeline gui · SAST scanning is refused its settings and stops at its next start.')
        assertThat(pipelineRow('gui', 'SAST scanning').locator('.key-state')).hasText('Key invalidated')
        assertThat(pipelineRow('gui', 'SAST scanning').locator('.revoked-note'))
                .hasText('The pipeline is refused its settings and stops until a new key is issued.')
        assertThat(pipelineButton('gui', 'SAST scanning', 'Regenerate key of the SAST scanning pipeline')).isVisible()
        assertThat(fact('Pipelines')).hasText('3, 1 key invalidated')

        when:
        pipelineAction('gui', 'SAST scanning', 'Key history')
        dialogButton('Regenerate key').click()

        then:
        assertThat(dialog().locator('.key-status')).containsText('New key')
        assertThat(dialog().locator('.key-status .key-value')).hasText(newValue)
        assertThat(gridRows(dialog())).hasCount(2)
        keyRows([[hint(newValue), 'Active'],
                 ['2c0ca4f4…e713', 'Invalidated', 'Key printed in a build log']])
        awaitRequest('POST', '/api/pipelines/2/keys').json() == [:]

        when:
        dialogButton('Close').click()

        then:
        assertThat(keyOf('gui', 'SAST scanning')).hasText(newValue)
        assertThat(pipelineRow('gui', 'SAST scanning').locator('.key-state')).hasText('Key active')
        assertThat(button('Regenerate key')).hasCount(0)
        assertThat(fact('Pipelines')).hasText('3, all active')
        api.requests('POST', '/api/pipelines/2/keys').size() == 1
        ownErrors().isEmpty()
    }
}
