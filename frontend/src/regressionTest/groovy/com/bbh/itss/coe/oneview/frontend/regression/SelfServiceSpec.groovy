package com.bbh.itss.coe.oneview.frontend.regression

import com.bbh.itss.coe.oneview.frontend.support.ProductStore
import com.microsoft.playwright.Locator
import com.microsoft.playwright.options.FilePayload
import groovy.json.JsonSlurper

import static com.bbh.itss.coe.oneview.frontend.support.StubApi.fixture
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import static com.microsoft.playwright.options.AriaRole.BUTTON

class SelfServiceSpec extends EditorSpecification {

    static final String API_APPLICATION = '4b1c2d3e-1111-4a5b-8c9d-0e1f2a3b4c5d'
    static final String ORDERS_APPLICATION = '6f0c2a9e-4b1d-4e57-9a43-0d8e2f6b7c10'
    static final String GUI_APPLICATION = '4b1c2d3e-2222-4a5b-8c9d-0e1f2a3b4c5d'
    static final String SAST_KEY_OF_GUI = '2c0ca4f4-a1a6-472a-9685-0c75f22fe713'
    static final String REPOSITORY = 'https://bitbucket.bbh.com/projects/TRADEARCHIVE/repos/archive-api'
    static final Map NOT_SET = [genericUser: null, oisHost: null, oisApiKeySet: false, ready: false,
                                missing    : ['the generic user', 'the OIS host', 'the OIS API key']]
    static final String SAST = 'SAST (Static Application Security Tests) - HCL AppScan'
    static final String OSA = 'OSA (Open Source Analysis) (NexusIQ with Golden Fix and Golden Pull Request)'

    def "a product manager adds a new product with a Security pipeline in five guided steps"() {
        given:
        recordClipboard()
        def store = ProductStore.created(api, 3)

        when:
        open('/monitoring')
        menuLink('Self-service').click()
        page.waitForURL('**/self-service')
        input(step(), 'Product name').fill('CertScanner')
        button('Next: Pipeline', true).click()

        then:
        assertThat(page.locator('h1')).hasText('DevSecOps Self-service')
        assertThat(page.locator('.step-bar .step-label'))
                .hasText(['Product', 'Pipeline', 'Services', 'Review', 'Next steps'] as String[])
        assertThat(currentStep()).hasText('Product')
        assertThat(radio(step(), 'A new product')).hasAttribute('aria-checked', 'true')
        hasErrors(step(), ['Business Service': 'Required',
                           'Product name'    : 'This product is already in the portal: choose "A product in the portal" above'])

        when:
        choose(step(), 'Business Service', 'Custody')
        fillIn(step(), ['Product name': 'Trade Archive', 'Apollo ID': 'APM0077001', 'Owner team': 'Custody Technology'])

        then:
        assertThat(hintOf(step(), 'Product name')).hasText('Its product code will be TRADEARCHIVE, the short name used in job names')

        when:
        button('Next: Pipeline', true).click()
        button('Next: Services', true).click()

        then:
        assertThat(currentStep()).hasText('Pipeline')
        assertThat(step().locator('h2')).hasText('Which pipeline does Trade Archive need?')
        assertThat(step().locator('.tile-label')).hasText([SAST, OSA, 'Security', 'Extended', 'Full'] as String[])
        assertThat(choiceError()).hasText('Choose a pipeline to continue')
        assertThat(input(step(), 'Jenkins agents')).hasValue('linux-agent')

        when:
        radio(step(), 'Security').click()
        input(step(), 'Jenkins agents').fill('linux-agent, docker')
        button('Next: Services', true).click()
        button('Next: Review', true).click()

        then:
        assertThat(step().locator('h2')).hasText('Which services does Trade Archive have?')
        assertThat(choiceError()).hasText('Add at least one service')

        when:
        button('Add a service', true).click()
        fillIn(dialog(), ['Service name': 'archive-api', 'Description': 'REST API of the archive'])
        showDialogSection('Build')
        choose(dialog(), 'Build tool', 'Maven')
        checkbox(dialog(), 'Build the frontend with Node.js first').check()
        input(dialog(), 'Folder with package.json').fill('frontend')
        showDialogSection('AppScan SAST and DAST')
        input(dialog(), 'AppScan application ID').fill(API_APPLICATION)

        then:
        assertThat(dialog().locator('.missing')).hasCount(0)
        assertThat(dialog().locator("ov-label:text-is('AppScan API key ID')")).hasCount(0)
        assertThat(dialogButton('Add service')).isEnabled()

        when:
        dialogButton('Add service').click()
        addService('archive-gui', GUI_APPLICATION, 'Gradle')

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(step().locator('.service-list strong')).hasText(['archive-api', 'archive-gui'] as String[])
        assertThat(serviceRow('archive-api')).containsText('REST API of the archive')

        when:
        button('Next: Review', true).click()

        then:
        assertThat(currentStep()).hasText('Review')
        assertThat(review('Business Service')).hasText('Custody')
        assertThat(review('Apollo ID')).hasText('APM0077001')
        assertThat(review('Pipeline')).hasText('Security')
        assertThat(review('Jenkins agents')).hasText('linux-agent, docker')

        when:
        button('Create the pipelines', true).click()

        then:
        assertThat(step().locator('h2')).hasText('Trade Archive is saved. Now do these steps in order')
        def request = awaitRequest('POST', '/api/products', 1)
        request.params() == [pipelineType: 'SECURITY']
        with(request.json() as Map) {
            code == 'TRADEARCHIVE'
            name == 'Trade Archive'
            apolloId == 'APM0077001'
            departmentId == 4
            ownerTeam == 'Custody Technology'
            agentLabels == ['linux-agent', 'docker']
            !containsKey('appScan')
            services*.name == ['archive-api', 'archive-gui']
            services*.appScan*.applicationId == [SelfServiceSpec.API_APPLICATION, SelfServiceSpec.GUI_APPLICATION]
            services.every { !(it.appScan as Map).containsKey('keyId') }
            services*.build*.tool == ['MAVEN', 'GRADLE']
            services*.nodeBuild*.enabled == [true, false]
            services[0].nodeBuild.directory == 'frontend'
            services[0].nodeBuild.commands == []
            services[0].nodeBuild.nexusIqScan == null
            services*.versionCatalogs == [[], []]
        }
        store.services*.pipelines*.type == [['SECURITY'], ['SECURITY']]
        assertThat(page.locator('.jenkinsfile .code-block')).hasText(store.services.collect { service ->
            "@Library('DevSecOpsJenkinsLibrary') _ devSecOpsSecurityPipeline(pipelineKey: '${store.generatedKeys[service.serviceName]}')".toString()
        } as String[])
        assertThat(link('Open Trade Archive in OneView Admin', true)).hasAttribute('href', '/admin/products/3')

        when:
        button('Copy the Jenkinsfile of archive-api', true).click()

        then:
        assertThat(snackBar()).containsText('Jenkinsfile copied to the clipboard')
        copiedTexts() == ["@Library('DevSecOpsJenkinsLibrary') _\n\ndevSecOpsSecurityPipeline(pipelineKey: '${store.generatedKeys['archive-api']}')\n".toString()]
        ownErrors().isEmpty()
    }

    def "a novice adds a Gradle service with a Node.js frontend by filling only what the portal cannot know"() {
        given:
        def store = ProductStore.created(api, 3)

        when:
        open('/self-service')
        choose(step(), 'Business Service', 'Custody')
        input(step(), 'Product name').fill('Trade Archive')

        then:
        assertThat(hintOf(step(), 'Product name')).hasText('Its product code will be TRADEARCHIVE, the short name used in job names')

        when:
        button('Next: Pipeline', true).click()
        radio(step(), OSA).click()
        button('Next: Services', true).click()
        button('Add a service', true).click()
        input(dialog(), 'Service name').fill('archive-web')
        showDialogSection('Build')
        checkbox(dialog(), 'Build the frontend with Node.js first').check()
        input(dialog(), 'Folder with package.json').fill('frontend')
        showDialogSection('AppScan SAST and DAST')
        input(dialog(), 'AppScan application ID').fill(GUI_APPLICATION)

        then:
        assertThat(dialog().locator("ov-advanced-settings .panel-toggle:text-is('Hide')")).hasCount(0)
        assertThat(dialog().locator('.missing')).hasCount(0)
        assertThat(dialogButton('Add service')).isEnabled()

        when:
        dialogButton('Add service').click()
        button('Next: Review', true).click()
        button('Create the pipelines', true).click()

        then:
        assertThat(step().locator('h2')).hasText('Trade Archive is saved. Now do these steps in order')
        def request = awaitRequest('POST', '/api/products', 1)
        request.params() == [pipelineType: 'NEXUS_IQ']
        with((request.json() as Map).services[0] as Map) {
            name == 'archive-web'
            build.tool == 'GRADLE'
            build.autoSetup == true
            nodeBuild.enabled == true
            nodeBuild.directory == 'frontend'
            nodeBuild.commands == []
            appScan.applicationId == SelfServiceSpec.GUI_APPLICATION
            !appScan.containsKey('keyId')
            scm.repositoryUrl == 'https://bitbucket.bbh.com/projects/TRADEARCHIVE/repos/tradearchive-archive-web'
            nexusIqApplications*.application == ['tradearchive-archive-web']
            nexusIqApplications*.scanPatterns == [['**/build/libs/*.jar']]
            versionCatalogs == []
        }
        assertThat(page.locator('.jenkinsfile .code-block')).hasText(
                "@Library('DevSecOpsJenkinsLibrary') _ devSecOpsNexusIqGoldenFixPipeline(pipelineKey: '${store.generatedKeys['archive-web']}')".toString())
        ownErrors().isEmpty()
    }

    def "a product in the portal gets a SAST pipeline next to the pipelines it has, a new service included"() {
        given:
        def store = ProductStore.recorded(api, 1)
        def stored = fixture('product-1.json') as Map

        when:
        openProduct('Corporate Technology', 'CertScanner (CERTSCANNER)')

        then:
        assertThat(currentStep()).hasText('Pipeline')
        assertThat(step().locator('.today li')).hasText(['gui · Full, SAST', 'backend-api · Full'] as String[])

        when:
        radio(step(), SAST).click()
        button('Next: Services', true).click()
        buttonIn(serviceRow('gui'), 'Change gui').click()

        then:
        assertThat(dialog().locator('h2')).hasText('Change gui')

        when:
        input(dialog(), 'Description').fill('Web front end')
        dialogButton('Save service').click()
        addService('scanner', API_APPLICATION, 'Maven')

        then:
        assertThat(step().locator('.service-list strong')).hasText(['gui', 'backend-api', 'scanner'] as String[])
        assertThat(step().locator('.service-list .tag')).hasText(['Changed', 'New'] as String[])

        when:
        button('Next: Review', true).click()
        button('Save the changes', true).click()

        then:
        assertThat(step().locator('h2')).hasText('CertScanner is saved. Now do these steps in order')
        def request = awaitRequest('PUT', '/api/products/1')
        request.params() == [pipelineType: 'SAST']
        with(request.json() as Map) {
            version == stored.version
            departmentId == stored.departmentId
            services*.id == [1, 2, null]
            services*.description == ['Web front end', stored.services[1].description, null]
            services[2].build.tool == 'MAVEN'
        }
        store.services*.pipelines*.type == [['FULL', 'SAST'], ['FULL', 'SAST'], ['SAST']]
        store.generatedKeys.keySet() == ['backend-api', 'scanner'] as Set
        assertThat(page.locator('.jenkinsfile .code-block')).containsText([SAST_KEY_OF_GUI, store.generatedKeys['backend-api'],
                                                                    store.generatedKeys['scanner']] as String[])

        when:
        button('Set up another product', true).click()

        then:
        assertThat(currentStep()).hasText('Product')
        assertThat(radio(step(), 'A new product')).hasAttribute('aria-checked', 'true')
        assertThat(input(step(), 'Product name')).hasValue('')
        ownErrors().isEmpty()
    }

    def "a Security pipeline of a new product gets a Liquibase service with its changelog and its databases"() {
        given:
        allowDatabases()
        def store = ProductStore.created(api, 3)

        when:
        startProduct('Orders Database', 'Security')

        then:
        assertThat(step().locator('.prepare li').last()).hasText('For a Liquibase service with database changes: its changelog file, the JDBC URL ' +
                'of each database with the ID of its Jenkins credential, and the Maven group ID of its package; the DBA and the ' +
                'DevSecOps team provide them')

        when:
        button('Next: Services', true).click()
        addDatabaseService()
        input(dialog(), 'Changelog file').fill('db/changelog-master.xml')

        then:
        assertThat(dialogButton('Add service')).isDisabled()
        assertThat(dialog().locator('.missing')).hasText('Complete these fields first: Group ID.')

        when:
        input(dialog(), 'Group ID').fill('com.bbh.orders')
        fillIn(databaseBlock('rd', dialog()), ['JDBC URL'      : 'jdbc:oracle:thin:@//rd-db.bbh.com:1521/ORDERS_RD',
                                               'Credentials ID': 'orders-db-rd'])
        dialogButton('Add service').click()

        then:
        assertThat(serviceRow('orders-db').locator('.muted')).hasText('Built with Liquibase (SQL / PL/SQL), deploys its changes to its databases.')

        when:
        button('Next: Review', true).click()
        button('Create the pipelines', true).click()

        then:
        assertThat(step().locator('h2')).hasText('Orders Database is saved. Now do these steps in order')
        def request = awaitRequest('POST', '/api/products', 1)
        request.params() == [pipelineType: 'SECURITY']
        with((request.json() as Map).services[0] as Map) {
            name == 'orders-db'
            build.tool == 'LIQUIBASE'
            database.changelogFile == 'db/changelog-master.xml'
            database.groupId == 'com.bbh.orders'
            database.nexusDelivery == true
            databaseTargets.keySet() == ['RD'] as Set
            databaseTargets.RD.url == 'jdbc:oracle:thin:@//rd-db.bbh.com:1521/ORDERS_RD'
            databaseTargets.RD.credentialsId == 'orders-db-rd'
            nexusIqApplications == []
        }
        store.services*.pipelines*.type == [['SECURITY']]
        assertThat(page.locator('.jenkinsfile .code-block')).hasText(
                "@Library('DevSecOpsJenkinsLibrary') _ devSecOpsSecurityPipeline(pipelineKey: '${store.generatedKeys['orders-db']}')".toString())
        ownErrors().isEmpty()
    }

    def "a Full pipeline of a new product gets a Liquibase service typed in the form, with its changelog, its databases and their parameters"() {
        given:
        allowDatabases()
        ProductStore.created(api, 3)

        when:
        startProduct('Orders Database', 'Full')
        button('Next: Services', true).click()
        button('Add a service', true).click()
        fillIn(dialog(), ['Service name': 'orders-db', 'Description': 'SQL and PL/SQL of the orders schema'])
        showDialogSection('Build')
        choose(dialog(), 'Build tool', 'Liquibase (SQL / PL/SQL)')
        checkbox(dialog(), 'Set up the build tool automatically').uncheck()
        input(dialog(), 'JDK path').fill('/usr/lib/jvm/java-17-openjdk')
        showDialogSection('Database changes')
        input(dialog(), 'Changelog file').fill('db/changelog-master.xml')

        then:
        assertThat(dialog().locator('.rail-item > span:not(.problem-mark)'))
                .hasText(['General', 'Bitbucket', 'Build', 'Database changes', 'Unit tests and coverage', 'Test jobs',
                          'AppScan SAST and DAST', 'SonarQube', 'Nexus IQ', 'GoldenFix', 'Monitoring'] as String[])

        when:
        input(dialog().locator('.pane > .form-fields').first(), 'Changelog parameters').fill('app_role=orders_app_role')
        input(dialog(), 'Group ID').fill('com.bbh.orders')
        fillIn(databaseBlock('test', dialog()), ['JDBC URL'      : 'jdbc:oracle:thin:@//dev-db.bbh.com:1521/ORDERS_CI',
                                                 'Credentials ID': 'orders-db-test'])
        checkbox(databaseBlock('test', dialog()), 'Run the utPLSQL tests').check()
        fillIn(databaseBlock('test', dialog()), ['Folder of the packages': 'db/code', 'Folder of the test packages': 'db/test'])
        fillIn(databaseBlock('rd', dialog()), ['JDBC URL'      : 'jdbc:oracle:thin:@//rd-db.bbh.com:1521/ORDERS_RD',
                                               'Credentials ID': 'orders-db-rd'])
        fillIn(databaseBlock('qc', dialog()), ['JDBC URL'      : 'jdbc:oracle:thin:@tcps://qc-db.bbh.com:2484/ORDERS_QC?ssl_server_dn_match=true',
                                               'Credentials ID': 'orders-db-qc'])
        dialog().locator('ov-advanced-settings .accordion-header button').click()
        input(dialog().locator("ov-advanced-settings h4:has(> code:text-is('database.qc')) + ov-fields"),
                'Changelog parameters').fill('app_role=orders_qc_role')
        showDialogSection('AppScan SAST and DAST')
        fillIn(dialog(), ['AppScan application ID': ORDERS_APPLICATION])
        showDialogSection('SonarQube')
        input(dialog(), 'Project key').fill('bbh-orders-db')
        showDialogSection('Bitbucket')
        input(dialog(), 'Repository URL').fill('https://bitbucket.bbh.com/projects/ORD/repos/orders')
        dialogButton('Add service').click()
        button('Next: Review', true).click()
        button('Create the pipelines', true).click()

        then:
        assertThat(step().locator('h2')).hasText('Orders Database is saved. Now do these steps in order')
        def request = awaitRequest('POST', '/api/products', 1)
        request.params() == [pipelineType: 'FULL']
        (request.json() as Map).services == [expected('new-database-service-request.json')]
        ownErrors().isEmpty()
    }

    def "the Services step imports every service of a config.yaml and opens each of them to be checked and added"() {
        given:
        def stored = (fixture('product-2.json') as Map).services as List<Map>
        api.respond('POST', '/api/service-configs/import', [
                services: [[name: 'ledger-api', service: stored.find { it.name == 'ledger' }, notes: []],
                           [name: 'gateway-api', service: stored.find { it.name == 'gateway' }, notes: []]],
                pipeline: [type: 'FULL', agentLabels: ['docker-agent']],
                notes   : []])
        ProductStore.created(api, 3)

        when:
        startProduct('Ledger Next', 'Full')
        button('Next: Services', true).click()

        then:
        assertThat(step().locator('.lead')).containsText('Add a service by hand, or import the services of a devsecops_config.yaml or config.yaml.')
        assertThat(step().locator('.no-services')).containsText('or import them from a devsecops_config.yaml or config.yaml')
        assertThat(button('Add a service', true)).isEnabled()
        assertThat(button('Import devsecops_config.yaml', true)).isEnabled()

        when:
        chooseFiles(new FilePayload('config.yaml', 'application/yaml', 'projects: {}'.getBytes('UTF-8')))

        then:
        assertThat(dialog().locator('h2')).hasText('Choose the service to import')
        assertThat(dialog().locator('.modal-body p')).hasText('The file describes 2 services. Import all of them, or choose one.')
        assertThat(dialog().locator('.choices button')).hasText(['All 2 services', 'ledger-api', 'gateway-api'] as String[])

        when:
        dialogButton('All 2 services').click()

        then:
        assertThat(dialog().locator('h2')).hasText('Add a service')
        assertThat(input(dialog(), 'Service name')).hasValue('ledger-api')
        assertThat(dialog().locator('ov-import-notes')).containsText('ledger-api was imported from config.yaml.')

        when:
        dialogButton('Add service').click()

        then:
        assertThat(input(dialog(), 'Service name')).hasValue('gateway-api')
        assertThat(dialog().locator('ov-import-notes')).containsText('gateway-api was imported from config.yaml.')

        when:
        dialogButton('Add service').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(step().locator('.service-list strong')).hasText(['ledger-api', 'gateway-api'] as String[])
        assertThat(step().locator('.service-list .tag')).hasText(['New', 'New'] as String[])
        api.requests('POST', '/api/service-configs/import').size() == 1

        when:
        button('Next: Review', true).click()

        then:
        assertThat(review('Jenkins agents')).hasText('docker-agent')

        when:
        button('Create the pipelines', true).click()

        then:
        assertThat(step().locator('h2')).hasText('Ledger Next is saved. Now do these steps in order')
        def request = awaitRequest('POST', '/api/products', 1)
        request.params() == [pipelineType: 'FULL']
        with(request.json() as Map) {
            agentLabels == ['docker-agent']
            services*.id == [null, null]
            services*.name == ['ledger-api', 'gateway-api']
            services*.build*.tool == ['GRADLE', 'MAVEN']
        }
        ownErrors().isEmpty()
    }

    def "the Services step imports devsecops_config.yaml from two chosen files and says that config.yaml was not read"() {
        given:
        def ledger = (fixture('product-2.json') as Map).services.find { it.name == 'ledger' }
        api.respond('POST', '/api/service-configs/import', [
                services: [[name: 'ledger-api', service: ledger, notes: []]],
                pipeline: [type: 'FULL', agentLabels: ['docker-agent']],
                notes   : []])

        when:
        startProduct('Ledger Next', 'Full')
        button('Next: Services', true).click()
        chooseFiles(new FilePayload('config.yaml', 'application/yaml', 'projects: {old: {}}'.getBytes('UTF-8')),
                new FilePayload('devsecops_config.yaml', 'application/yaml', 'projects: {}'.getBytes('UTF-8')))

        then:
        assertThat(dialog().locator('h2')).hasText('Add a service')
        assertThat(input(dialog(), 'Service name')).hasValue('ledger-api')
        assertThat(dialog().locator('ov-import-notes')).containsText('ledger-api was imported from devsecops_config.yaml.')
        assertThat(dialog().locator('ov-import-notes')).containsText(
                'The import did not read config.yaml: the DevSecOps library reads devsecops_config.yaml when a repository has both')
        api.requests('POST', '/api/service-configs/import')*.json()*.content == ['projects: {}']

        when:
        dialogButton('Cancel').click()

        then:
        assertThat(dialog()).hasCount(0)
        assertThat(step().locator('.service-list')).hasCount(0)
        ownErrors().isEmpty()
    }

    def "the link of a product page opens Self-service with the product chosen, and an Extended pipeline goes to the services that lack one"() {
        given:
        def store = ProductStore.recorded(api, 2)

        when:
        open('/self-service?product=2')

        then:
        assertThat(radio(step(), 'A product in the portal')).hasAttribute('aria-checked', 'true')
        assertThat(selected(step(), 'Business Service')).hasText('Fund Services')
        assertThat(selected(step(), 'Product')).hasText('Payments Hub (PAYHUB)')
        assertThat(step().locator('dl.rows')).isVisible()

        when:
        button('Next: Pipeline', true).click()

        then:
        assertThat(step().locator('.today li').first()).hasText('gateway · Full, Security, Extended')
        assertThat(step().locator('.tile-label')).hasText([SAST, OSA, 'Security', 'Extended', 'Full'] as String[])
        assertThat(radio(step(), 'Extended').locator('.tile-note')).hasText('1 of 4 services has it')
        assertThat(radio(step(), 'Extended').locator('.tile-description')).hasText('Started by the Security pipeline: lower test region ' +
                'deployment, regression, performance, smoke, DAST, *higher test region deployment')

        when:
        radio(step(), 'Extended').click()
        button('Next: Services', true).click()
        button('Next: Review', true).click()

        then:
        assertThat(currentStep()).hasText('Review')
        assertThat(review('Pipeline')).hasText('Extended')
        assertThat(step().locator('.review-list li').first()).containsText('Already has an Extended pipeline; nothing changes.')
        assertThat(step().locator('.review-list li').nth(1)).containsText('Gets an Extended pipeline with its own key; nothing else changes.')

        when:
        button('Save the changes', true).click()

        then:
        assertThat(step().locator('h2')).hasText('Payments Hub is saved. Now do these steps in order')
        awaitRequest('PUT', '/api/products/2').params() == [pipelineType: 'EXTENDED']
        store.services*.pipelines*.type == [['EXTENDED', 'FULL', 'SECURITY'], ['FULL', 'EXTENDED'], ['FULL', 'EXTENDED'],
                                            ['SAST', 'EXTENDED']]
        store.generatedKeys.keySet() == ['ledger', 'notifications', 'mobile-app'] as Set
        assertThat(step().locator('.next-steps > li h3').nth(2)).hasText('Name the Security and the Extended job in each other')
        assertThat(holdingText(step().locator('.next-steps > li'), 'Name the Security and the Extended job in each other'))
                .containsText('open Edit pipeline settings of each Extended pipeline and type the Jenkins job of the Security pipeline ' +
                        'of the service as Security pipeline job')
        assertThat(step().locator('.next-steps > li h3').nth(4)).hasText('Connect the tests and the deployment')
        assertThat(page.locator('.jenkinsfile .code-block').first()).containsText('devSecOpsExtendedPipeline(')
        ownErrors().isEmpty()
    }

    def "a Nexus IQ GoldenFix pipeline asks to remove a Liquibase service with database changes, which the library does not scan"() {
        when:
        startProduct('Orders Database', OSA)
        button('Next: Services', true).click()
        addDatabaseService()
        input(dialog(), 'Changelog file').fill('db/changelog-master.xml')
        dialogButton('Add service').click()
        button('Next: Review', true).click()

        then:
        assertThat(currentStep()).hasText('Services')
        assertThat(choiceError()).hasText('The library runs no Nexus IQ GoldenFix pipeline for a Liquibase service with database ' +
                'changes. Remove these services from this pipeline: orders-db')
        api.requests('POST', '/api/products').isEmpty()
        ownErrors().isEmpty()
    }

    def "Read sources fills a service from its repository and OneView creates its Jenkins job in the last step"() {
        given:
        def store = ProductStore.created(api, 3)

        when:
        startProduct('Trade Archive', 'Security')
        button('Next: Services', true).click()
        button('Add a service', true).click()
        input(dialog(), 'Service name').fill('archive-api')

        then: 'the Bitbucket section follows General'
        assertThat(dialog().locator('.rail-item > span:not(.problem-mark)').nth(1)).hasText('Bitbucket')

        when:
        showDialogSection('Bitbucket')
        input(dialog(), 'Repository URL').fill(REPOSITORY)
        buttonIn(autofill(), 'Read sources and autofill').click()

        then:
        assertThat(autofill().locator('.banner.success')).containsText('Read branch develop. Discovered stack: MAVEN (JAVA)')
        assertThat(autofill().locator('table.auto-resolved tbody tr')).hasCount(2)
        assertThat(autofill().locator('table.auto-resolved')).containsText('pom.xml found')
        api.requests('POST', '/api/pipeline-setup/sources').last().json() == [repositoryUrl: REPOSITORY, branch: null]

        when:
        showDialogSection('AppScan SAST and DAST')
        input(dialog(), 'AppScan application ID').fill(API_APPLICATION)
        dialogButton('Add service').click()
        button('Next: Review', true).click()
        button('Create the pipelines', true).click()

        then:
        assertThat(step().locator('h2')).hasText('Trade Archive is saved. Now do these steps in order')
        (awaitRequest('POST', '/api/products', 1).json() as Map).services[0].build.tool == 'MAVEN'
        assertThat(radio(step(), 'OneView creates the Jenkins jobs')).hasAttribute('aria-checked', 'true')
        assertThat(input(step(), 'Jenkins address')).hasValue('https://jenkins.bbh.com')
        assertThat(jobRow('archive-api')).containsText('Not created yet')

        when:
        input(step(), 'Jenkinsfile').fill('ci/Jenkinsfile')
        button('Create the Jenkins jobs', true).click()

        then:
        assertThat(jobRow('archive-api').locator('.tag')).hasText('Created')
        assertThat(jobRow('archive-api')).containsText('It reads ci/Jenkinsfile.')
        assertThat(button('Create the Jenkins jobs', true)).hasCount(0)
        def pipeline = store.services[0].pipelines[0] as Map
        with(awaitRequest('POST', "/api/pipelines/${pipeline.id}/jenkins-job", 1).json() as Map) {
            jenkinsUrl == 'https://jenkins.bbh.com'
            kind == 'PIPELINE'
            repositoryUrl == SelfServiceSpec.REPOSITORY
            branch == null
            scriptPath == 'ci/Jenkinsfile'
            name
        }
        ownErrors().isEmpty()
    }

    def "without the generic users of Admin the sources are not read and the Jenkins jobs are left to the Jenkins administrator"() {
        given:
        ProductStore.created(api, 3)
        api.respond('GET', '/api/bitbucket-automation', (fixture('bitbucket-automation.json') as Map) + NOT_SET)
        api.respond('GET', '/api/jenkins-automation', (fixture('jenkins-automation.json') as Map) + NOT_SET)

        when:
        startProduct('Trade Archive', 'Security')
        button('Next: Services', true).click()
        button('Add a service', true).click()
        input(dialog(), 'Service name').fill('archive-api')
        showDialogSection('Bitbucket')

        then:
        assertThat(buttonIn(autofill(), 'Read sources and autofill')).isDisabled()
        assertThat(autofill().locator('.banner.info')).containsText('Switched off: OneView has no generic user for Bitbucket yet.')
        assertThat(autofill().locator('.banner.info a')).hasAttribute('href', '/admin/bitbucket')

        when:
        showDialogSection('AppScan SAST and DAST')
        input(dialog(), 'AppScan application ID').fill(API_APPLICATION)
        dialogButton('Add service').click()
        button('Next: Review', true).click()
        button('Create the pipelines', true).click()

        then:
        assertThat(step().locator('h2')).hasText('Trade Archive is saved. Now do these steps in order')
        assertThat(radio(step(), 'OneView creates the Jenkins jobs')).isDisabled()
        assertThat(radio(step(), 'I ask my Jenkins administrator')).hasAttribute('aria-checked', 'true')
        assertThat(page.getByTestId('jobs-not-automated').locator('a')).hasAttribute('href', '/admin/jenkins')
        assertThat(button('Create the Jenkins jobs', true)).hasCount(0)
        api.requests('POST', '/api/pipeline-setup/sources').isEmpty()
        ownErrors().isEmpty()
    }

    void startProduct(String product, String pipeline) {
        open('/self-service')
        choose(step(), 'Business Service', 'Custody')
        input(step(), 'Product name').fill(product)
        button('Next: Pipeline', true).click()
        radio(step(), pipeline).click()
    }

    void addDatabaseService() {
        button('Add a service', true).click()
        input(dialog(), 'Service name').fill('orders-db')
        showDialogSection('Build')
        choose(dialog(), 'Build tool', 'Liquibase (SQL / PL/SQL)')
        showDialogSection('AppScan SAST and DAST')
        fillIn(dialog(), ['AppScan application ID': API_APPLICATION])
        showDialogSection('Database changes')
    }

    void chooseFiles(FilePayload... files) {
        step().locator('ov-config-import input[type=file]').setInputFiles(files)
    }

    static Object expected(String name) {
        new JsonSlurper().parse(SelfServiceSpec.getResource(name))
    }

    void openProduct(String department, String product) {
        open('/self-service')
        choose(step(), 'Business Service', department)
        radio(step(), 'A product in the portal').click()
        choose(step(), 'Product', product)
        assertThat(step().locator('dl.rows')).isVisible()
        button('Next: Pipeline', true).click()
    }

    void showDialogSection(String label) {
        dialog().locator(".rail-item:has(> span:text-is('${label}'))").click()
    }

    void addService(String name, String applicationId, String tool) {
        button('Add a service', true).click()
        input(dialog(), 'Service name').fill(name)
        showDialogSection('Build')
        choose(dialog(), 'Build tool', tool)
        showDialogSection('AppScan SAST and DAST')
        input(dialog(), 'AppScan application ID').fill(applicationId)
        dialogButton('Add service').click()
    }

    @Override
    Locator hintOf(Locator scope, String label) {
        formField(scope, label).locator('ov-hint')
    }

    Locator step() {
        page.locator('section.step')
    }

    Locator currentStep() {
        page.locator('.step-bar .current .step-label')
    }

    Locator choiceError() {
        step().locator('.choice-error')
    }

    Locator autofill() {
        dialog().getByTestId('autofill')
    }

    Locator jobRow(String names) {
        step().getByTestId("job-$names")
    }

    Locator review(String term) {
        step().locator("dl.rows dt:text-is('${term}') + dd")
    }

    Locator serviceRow(String name) {
        holding(step().locator('.service-list li'), "strong:text-is('${name}')")
    }
}
