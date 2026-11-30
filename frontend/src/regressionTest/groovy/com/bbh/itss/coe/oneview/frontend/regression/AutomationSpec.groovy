package com.bbh.itss.coe.oneview.frontend.regression

import com.bbh.itss.coe.oneview.frontend.support.OvSpecification
import com.microsoft.playwright.Locator

import static com.bbh.itss.coe.oneview.frontend.support.StubApi.fixture
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat

class AutomationSpec extends OvSpecification {

    static final String REPOSITORY = 'https://bitbucket.bbh.com/projects/CERT/repos/certscanner-api'
    static final Map NOT_SET = [genericUser: null, oisHost: null, oisApiKeySet: false, ready: false,
                                missing    : ['the generic user', 'the OIS host', 'the OIS API key']]

    def "the administrator sets the generic user of the Bitbucket automation and checks that it reads a repository"() {
        given:
        api.respond('GET', '/api/bitbucket-automation', (fixture('bitbucket-automation.json') as Map) + NOT_SET)

        when:
        open('/admin/bitbucket')

        then:
        assertThat(page).hasTitle(~'^Bitbucket automation · OneView Admin')
        assertThat(card().locator('h2')).hasText('Bitbucket automation')
        assertThat(page.getByTestId('automation-state')).hasText('Not set up')
        assertThat(card().locator('.banner.info')).containsText('Still needed before OneView can read Bitbucket repositories by itself: ' +
                'the generic user, the OIS host, the OIS API key')
        assertThat(button('Check the connection', true)).isDisabled()

        when:
        fillIn(card(), ['Generic user': 'svc-oneview-bitbucket', 'OIS host': 'ois-qc.bbh.com', 'OIS API key': 'the-api-key'])
        button('Save', true).click()

        then:
        assertThat(snackBar()).containsText('Bitbucket automation saved. OneView can now read Bitbucket repositories by itself.')
        assertThat(page.getByTestId('automation-state')).hasText('Ready')
        assertThat(input(card(), 'OIS API key')).hasValue('')
        with(api.requests('PUT', '/api/bitbucket-automation').last().json() as Map) {
            genericUser == 'svc-oneview-bitbucket'
            oisHost == 'ois-qc.bbh.com'
            oisApiKey == 'the-api-key'
        }

        when:
        input(card(), 'Repository address').fill(REPOSITORY)
        button('Check the connection', true).click()

        then:
        assertThat(page.getByTestId('check-result')).containsText("Bitbucket let svc-oneview-bitbucket read $REPOSITORY")
        api.requests('POST', '/api/bitbucket-automation/check').last().json() == [repositoryUrl: REPOSITORY]
        ownErrors().isEmpty()
    }

    def "the administrator sets the generic user of the Jenkins automation and checks the connection"() {
        when:
        open('/admin/jenkins')

        then:
        assertThat(page).hasTitle(~'^Jenkins automation · OneView Admin')
        assertThat(page.getByTestId('automation-state')).hasText('Ready')
        assertThat(input(card(), 'Generic user')).hasValue('svc-oneview')

        when:
        input(card(), 'Looks for changes').fill('H/10 * * * *')
        button('Save', true).click()

        then:
        assertThat(snackBar()).containsText('Jenkins automation saved. OneView can now create Jenkins jobs by itself.')
        api.requests('PUT', '/api/jenkins-automation').last().json().pollSchedule == 'H/10 * * * *'

        when:
        input(card(), 'Jenkins address').fill('https://jenkins.bbh.com')
        button('Check the connection', true).click()

        then:
        assertThat(page.getByTestId('check-result')).containsText('Jenkins at https://jenkins.bbh.com accepted svc-oneview')
        ownErrors().isEmpty()
    }

    private Locator card() {
        page.locator('section.automation')
    }
}
