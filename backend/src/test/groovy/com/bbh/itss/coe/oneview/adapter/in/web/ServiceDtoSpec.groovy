package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.RecordMapper
import com.bbh.itss.coe.oneview.domain.catalog.DatabaseSettings
import com.bbh.itss.coe.oneview.domain.catalog.FlutterSettings
import com.bbh.itss.coe.oneview.domain.catalog.GoldenFixPolicy
import com.bbh.itss.coe.oneview.domain.catalog.MetricsSettings
import com.bbh.itss.coe.oneview.domain.catalog.NexusDeliverySettings
import com.bbh.itss.coe.oneview.domain.catalog.NexusIqApplication
import com.bbh.itss.coe.oneview.domain.catalog.NexusIqSettings
import com.bbh.itss.coe.oneview.domain.catalog.NodeBuildSettings
import com.bbh.itss.coe.oneview.domain.catalog.OpenShiftTarget
import com.bbh.itss.coe.oneview.domain.catalog.ScmSettings
import com.bbh.itss.coe.oneview.domain.catalog.Service
import com.bbh.itss.coe.oneview.domain.catalog.ServiceSettings
import com.bbh.itss.coe.oneview.domain.catalog.SonarSettings
import com.bbh.itss.coe.oneview.domain.catalog.SshTarget
import com.bbh.itss.coe.oneview.domain.catalog.TestJob
import com.bbh.itss.coe.oneview.domain.catalog.TestSettings
import com.bbh.itss.coe.oneview.domain.catalog.ToolCommand
import com.bbh.itss.coe.oneview.domain.catalog.UnitTestSettings
import com.bbh.itss.coe.oneview.domain.catalog.UrbanCodeApplicationSettings
import com.bbh.itss.coe.oneview.domain.catalog.UrbanCodeComponent
import com.bbh.itss.coe.oneview.domain.catalog.UrbanCodeSettings
import jakarta.validation.Validator
import spock.lang.Shared
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.ABSOLUTE_FOLDER_MESSAGE
import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.COMMAND_MESSAGE
import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.IMAGE_TAG_MESSAGE
import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.POWERSHELL_PATH_MESSAGE
import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.RELATIVE_FOLDER_MESSAGE
import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.REPOSITORY_FILE_MESSAGE
import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.REPOSITORY_PATH_MESSAGE
import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.SHELL_SAFE_MESSAGE
import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.TOOL_PATH_MESSAGE
import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.URL_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.BuildTool.MAVEN
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.CHANGELOG_PATH_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.CHANGELOG_SUFFIX_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.CONTEXTS_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.CREDENTIALS_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.IGNORE_OBJECT_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.MAVEN_HOME_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.MAVEN_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.ORACLE_VERSION_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.REPOSITORY_URL_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.SCHEMA_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.SEARCH_PATH_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.SEARCH_ROOT_PATH_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.DatabaseFormats.UTPLSQL_PATHS_MESSAGE
import static com.bbh.itss.coe.oneview.domain.catalog.FlutterPlatform.WEB
import static com.bbh.itss.coe.oneview.domain.catalog.GoldenFixPolicy.INHERITED
import static com.bbh.itss.coe.oneview.domain.catalog.Region.QC
import static com.bbh.itss.coe.oneview.domain.catalog.Region.RD
import static com.bbh.itss.coe.oneview.domain.catalog.TestSettings.DEFAULTS
import static com.bbh.itss.coe.oneview.domain.catalog.TestStage.SMOKE
import static com.bbh.itss.coe.oneview.domain.catalog.UnitTestSettings.NONE
import static com.bbh.itss.coe.oneview.support.ApiJson.APP_ID
import static com.bbh.itss.coe.oneview.support.ApiJson.build as buildJson
import static com.bbh.itss.coe.oneview.support.ApiJson.databaseService as databaseJson
import static com.bbh.itss.coe.oneview.support.ApiJson.service as serviceJson
import static com.bbh.itss.coe.oneview.support.Json.toJson
import static com.bbh.itss.coe.oneview.support.Fixtures.appScan
import static com.bbh.itss.coe.oneview.support.Fixtures.build
import static com.bbh.itss.coe.oneview.support.Fixtures.command
import static com.bbh.itss.coe.oneview.support.Fixtures.deployment
import static jakarta.validation.Validation.buildDefaultValidatorFactory

class ServiceDtoSpec extends Specification {

    static final String SCAN_NAME_MESSAGE = 'may contain letters, digits, \'.\', \'_\', \'-\' and the placeholder ${GIT_BRANCH}'

    @Shared
    Validator validator = buildDefaultValidatorFactory().validator

    @Shared
    JsonMapper json = JsonMapper.builder().build()

    def "a service with every section travels through the API and back unchanged"() {
        given:
        def settings = fullSettings()

        when:
        def dto = ServiceDto.from(new Service(7L, 'gui', ' Angular front end ', 0, settings))

        then:
        dto.description() == 'Angular front end'
        dto.sshTargets().keySet() as List == [RD, QC]
        dto.scm().repoSlug() == 'cert-gui'
        request(json.writeValueAsString(dto)) == dto
        validator.validate(dto).isEmpty()
        with(dto.toDraft()) {
            id() == 7L
            name() == 'gui'
            it.settings() == settings
        }
    }

    def "a request with only the required sections gets the defaults of the others"() {
        when:
        def settings = request(toJson(serviceJson(sshTargets: [RD: null, QC: [host: 'qc.host']]))).toDraft().settings()

        then:
        settings.unitTests() == NONE
        settings.tests() == DEFAULTS
        settings.goldenFix() == INHERITED
        settings.metrics() == MetricsSettings.DEFAULTS
        settings.sshTargets() == [(QC): SshTarget.builder().host('qc.host').build()]
        settings.openShiftTargets() == [:]
    }

    def "a request is normalised the way the domain normalises before it is validated"() {
        when:
        def dto = request(toJson(serviceJson(
                appScan: [applicationId: " ${APP_ID.toUpperCase()} ", includedDirs: [' src ', '', 'src']],
                scm: [reviewers: [' alice ', 'alice']],
                sshTargets: [QC: [host: ' qc.host ', user: ' ']],
                urbanCodeApplications: [[applicationName: ' Cert ', environments: [' RD ', 'RD']]],
                testJobs: [[stage: 'SMOKE', job: ' CERT/smoke ', parameters: ' A=1 ']])))

        then:
        validator.validate(dto).isEmpty()
        dto.appScan().applicationId() == APP_ID
        dto.appScan().includedDirs() == ['src']
        dto.appScan().compile()
        dto.appScan().compileCommand() ==
                ServiceDto.ToolCommandDto.builder().tasks([]).flags([]).environment([]).returnStdout(false).build()
        dto.scm().reviewers() == ['alice']
        dto.sshTargets()[QC] == ServiceDto.SshTargetDto.builder().host('qc.host').build()
        dto.urbanCodeApplications()[0].applicationName() == 'Cert'
        dto.urbanCodeApplications()[0].environments() == ['RD']
        dto.urbanCodeApplications()[0].components() == []
        dto.testJobs()[0].job() == 'CERT/smoke'
        dto.testJobs()[0].parameters() == 'A=1'
        dto.metrics() == null
    }

    def "bean validation rejects #description and says what it expects"() {
        expect:
        validator.validate(request(toJson(serviceJson(changes)))).collect { [it.propertyPath.toString(), it.message] } ==
                [[property, message]]

        where:
        description                   | changes                                                       || property                                         | message
        'a service name with a space' | [name: 'Gui app']                                             || 'name'                                           | "use letters, digits, '.', '-' or '_', starting with a letter or digit"
        'a missing build tool'        | [build: [javaPath: '/jdk']]                                   || 'build.tool'                                     | 'must not be null'
        'more than 30 build tasks'    | [build: buildJson(command: [tasks: names(31)])]               || 'build.command.tasks'                            | 'size must be between 0 and 30'
        'a variable without a value'  | [build: buildJson(command: [environment: ['JAVA']])]          || 'build.command.environment[0].<list element>'    | 'write each variable as NAME=value'
        'a test job without time'     | [testJobs: [[stage: 'SMOKE', job: 'j', timeoutMinutes: 0]]]   || 'testJobs[0].timeoutMinutes'                    | 'must be greater than or equal to 1'
        'an SSH host with a space'    | [sshTargets: [RD: [host: 'rd host']]]                         || 'sshTargets[RD].host'                            | SHELL_SAFE_MESSAGE
        'a build path with a command' | [build: buildJson(buildPath: 'target/*.jar;rm')]              || 'build.buildPath'                                | SHELL_SAFE_MESSAGE
        'a .NET tool without a folder' | [dotnetTools: [msbuild: 'MSBuild.exe']]                      || 'dotnetTools.msbuild'                            | TOOL_PATH_MESSAGE
        'a .NET tool path in quotes'  | [dotnetTools: [dotnet: '"C:\\Program Files\\dotnet"']]         || 'dotnetTools.dotnet'                             | TOOL_PATH_MESSAGE
        'a Dockerfile with a space'   | [openShiftTargets: [RD: [dockerFilePath: 'my Dockerfile']]]   || 'openShiftTargets[RD].dockerFilePath'            | SHELL_SAFE_MESSAGE
        'a component without a name'  | [urbanCodeApplications: [[applicationName: 'C', components: [[:]]]]] || 'urbanCodeApplications[0].components[0].componentName' | 'must not be blank'
        'a DAST URL without http'     | [appScan: [applicationId: APP_ID, dastTargetUrl: 'ftp://x']]  || 'appScan.dastTargetUrl'                          | URL_MESSAGE
        'a workspace with a space'    | [scm: [workspace: 'ta workspace']]                            || 'scm.workspace'                                  | 'must not contain whitespace'
        'an author email without @'   | [goldenFix: [commitAuthorEmail: 'goldenfix.bbh.com']]         || 'goldenFix.commitAuthorEmail'                    | 'must be a well-formed email address'
        'a build tag with a space'    | [openShiftTargets: [QC: [buildTag: '1.0 rc']]]                || 'openShiftTargets[QC].buildTag'                  | IMAGE_TAG_MESSAGE
        'an image URL with a ~'       | [openShiftTargets: [QC: [internalDockerUrl: 'registry/~cert']]] || 'openShiftTargets[QC].internalDockerUrl'       | IMAGE_TAG_MESSAGE
        'an InfluxDB URL without http'| [metrics: [influxUrl: 'influx:8086']]                         || 'metrics.influxUrl'                              | URL_MESSAGE
        'a URL with a command'        | [scm: [repositoryUrl: 'https://bitbucket/$(id)']]             || 'scm.repositoryUrl'                              | URL_MESSAGE
        'a URL with a backtick'       | [metrics: [influxUrl: 'http://influx/`id`']]                  || 'metrics.influxUrl'                              | URL_MESSAGE
        'a URL with a double quote'   | [testJobs: [[stage: 'SMOKE', job: 'j', remoteJenkinsUrl: 'https://j/"x']]] || 'testJobs[0].remoteJenkinsUrl'     | URL_MESSAGE
        'a URL with a backslash'      | [appScan: [applicationId: APP_ID, dastTargetUrl: 'https://cert\\x']] || 'appScan.dastTargetUrl'                | URL_MESSAGE
        'a Nexus IQ app without name' | [nexusIqApplications: [[scanPatterns: ['**/*.jar']]]]         || 'nexusIqApplications[0].application'            | 'must not be blank'
        'a poll interval of zero'     | [tests: [smokePollIntervalSec: 0]]                            || 'tests.smokePollIntervalSec'                     | 'must be greater than or equal to 1'
        'a Maven home with a command' | [build: buildJson(command: [mavenHome: '/opt/maven;id'])]     || 'build.command.mavenHome'                        | SHELL_SAFE_MESSAGE
        'a Flutter plugin with $()'   | [flutter: [deliveryPlugin: 'deploy:deploy-file$(id)']]        || 'flutter.deliveryPlugin'                         | SHELL_SAFE_MESSAGE
        'an AppScan client with a ;'  | [appScan: [applicationId: APP_ID, clientPath: 'bin/appscan.bat;id']] || 'appScan.clientPath'                    | POWERSHELL_PATH_MESSAGE
        'a folder with a quote'       | [appScan: [applicationId: APP_ID, includedDirs: ["it's"]]]    || 'appScan.includedDirs[0].<list element>'        | 'one folder per entry, without commas or quotes'
        'a SAST scan name with a /'   | [appScan: [applicationId: APP_ID, scanName: 'cert/gui']]      || 'appScan.scanName'                               | SCAN_NAME_MESSAGE
        'another placeholder'         | [appScan: [applicationId: APP_ID, scanName: 'cert-${BUILD_NUMBER}']] || 'appScan.scanName'                    | SCAN_NAME_MESSAGE
        'a SAST wait of zero'         | [appScan: [applicationId: APP_ID, pollTimeoutMinutes: 0]]     || 'appScan.pollTimeoutMinutes'                     | 'must be greater than or equal to 1'
        'a SAST wait over a day'      | [appScan: [applicationId: APP_ID, pollTimeoutMinutes: 1441]]  || 'appScan.pollTimeoutMinutes'                     | 'must be less than or equal to 1440'
        'a SAST check over an hour'   | [appScan: [applicationId: APP_ID, pollIntervalSeconds: 3601]] || 'appScan.pollIntervalSeconds'                    | 'must be less than or equal to 3600'
        'a scan client without http'  | [appScan: [applicationId: APP_ID, clientLinuxUrl: 'nexus/sa.zip']] || 'appScan.clientLinuxUrl'              | URL_MESSAGE
        'a scan client with a backtick' | [appScan: [applicationId: APP_ID, clientWindowsUrl: 'https://nexus/`id`.zip']] || 'appScan.clientWindowsUrl' | URL_MESSAGE
        'a long scan client address'  | [appScan: [applicationId: APP_ID, clientLinuxUrl: 'https://n/' + 'a' * 991]] || 'appScan.clientLinuxUrl'  | 'size must be between 0 and 1000'
        'a quality gate wait of zero' | [sonar: [qualityGateTimeoutMinutes: 0]]                       || 'sonar.qualityGateTimeoutMinutes'                | 'must be greater than or equal to 1'
        'a quality gate wait over a day' | [sonar: [qualityGateTimeoutMinutes: 1441]]                 || 'sonar.qualityGateTimeoutMinutes'                | 'must be less than or equal to 1440'
        'two Nexus IQ applications'   | [nexusIqApplications: [[application: 'a', scanPatterns: ['*.jar']], [application: 'b', scanPatterns: ['*.war']]]] || 'nexusIqApplications' | 'a service scans one Nexus IQ application'
        'a Node.js folder above'      | [nodeBuild: [directory: 'web/../..']]                         || 'nodeBuild.directory'                            | RELATIVE_FOLDER_MESSAGE
        'an absolute Node.js folder'  | [nodeBuild: [directory: '/opt/web']]                          || 'nodeBuild.directory'                            | RELATIVE_FOLDER_MESSAGE
        'a Node.js folder on a drive' | [nodeBuild: [directory: 'C:\\work\\app\\frontend']]          || 'nodeBuild.directory'                            | RELATIVE_FOLDER_MESSAGE
        'a Node.js folder of drive D' | [nodeBuild: [directory: 'D:web']]                             || 'nodeBuild.directory'                            | RELATIVE_FOLDER_MESSAGE
        'a Node.js folder with quotes'| [nodeBuild: [directory: '"web"']]                             || 'nodeBuild.directory'                            | RELATIVE_FOLDER_MESSAGE
        'a relative Node.js home'     | [nodeBuild: [nodePath: 'tools/node-20']]                      || 'nodeBuild.nodePath'                             | ABSOLUTE_FOLDER_MESSAGE
        'a Node.js home with a quote' | [nodeBuild: [nodePath: "/opt/node'20"]]                       || 'nodeBuild.nodePath'                             | ABSOLUTE_FOLDER_MESSAGE
        'two commands on one line'    | [nodeBuild: [commands: ['npm ci\nnpm test']]]                 || 'nodeBuild.commands[0].<list element>'           | COMMAND_MESSAGE
        'a long command'              | [nodeBuild: [commands: ['n' * 501]]]                          || 'nodeBuild.commands[0].<list element>'           | 'size must be between 0 and 500'
        'more than 20 commands'       | [nodeBuild: [commands: names(21)]]                            || 'nodeBuild.commands'                             | 'size must be between 0 and 20'
        'a Node.js variable alone'    | [nodeBuild: [environment: ['CI']]]                            || 'nodeBuild.environment[0].<list element>'        | 'write each variable as NAME=value'
        'more than 30 variables'      | [nodeBuild: [environment: names(31).collect { "$it=1" as String }]] || 'nodeBuild.environment'                | 'size must be between 0 and 30'
        'an npm registry without http'| [nodeBuild: [registry: 'nexus.bbh.com/npm-group']]            || 'nodeBuild.registry'                             | URL_MESSAGE
        'a long Node.js installation' | [nodeBuild: [installationName: 'n' * 201]]                    || 'nodeBuild.installationName'                     | 'size must be between 0 and 200'
        'a long .npmrc credentials ID'| [nodeBuild: [npmrcCredentialsId: 'n' * 201]]                  || 'nodeBuild.npmrcCredentialsId'                   | 'size must be between 0 and 200'
        'a Node.js timeout over 4 h'  | [nodeBuild: [timeoutMinutes: 241]]                            || 'nodeBuild.timeoutMinutes'                       | 'must be less than or equal to 240'
        'a Node.js timeout of zero'   | [nodeBuild: [timeoutMinutes: 0]]                              || 'nodeBuild.timeoutMinutes'                       | 'must be greater than or equal to 1'
        'an absolute version catalog' | [versionCatalogs: ['/gradle/libs.versions.toml']]             || 'versionCatalogs[0].<list element>'              | REPOSITORY_PATH_MESSAGE
        'a catalog above the root'    | [versionCatalogs: ['gradle/../../libs.versions.toml']]        || 'versionCatalogs[0].<list element>'              | REPOSITORY_PATH_MESSAGE
        'a catalog with a backslash'  | [versionCatalogs: ['gradle\\libs.versions.toml']]             || 'versionCatalogs[0].<list element>'              | REPOSITORY_PATH_MESSAGE
        'a catalog with a space'      | [versionCatalogs: ['my catalog.toml']]                        || 'versionCatalogs[0].<list element>'              | REPOSITORY_PATH_MESSAGE
        'a catalog folder'            | [versionCatalogs: ['platform/bom/']]                          || 'versionCatalogs[0].<list element>'              | REPOSITORY_FILE_MESSAGE
        'the root folder as a catalog'| [versionCatalogs: ['./']]                                     || 'versionCatalogs[0].<list element>'              | REPOSITORY_FILE_MESSAGE
        'a glob of catalog folders'   | [versionCatalogs: ['**/']]                                    || 'versionCatalogs[0].<list element>'              | REPOSITORY_FILE_MESSAGE
        'an empty version catalog'    | [versionCatalogs: ['']]                                       || 'versionCatalogs[0].<list element>'              | 'size must be between 1 and 300'
        'more than 20 catalogs'       | [versionCatalogs: names(21)]                                  || 'versionCatalogs'                                | 'size must be between 0 and 20'
        'a Liquibase step of 31 commands' | [build: buildJson(liquibase: [tasks: names(31)])]         || 'build.liquibase.tasks'                          | 'size must be between 0 and 30'
        'a step variable without value' | [unitTests: [liquibase: [environment: ['LIQUIBASE_LOG_LEVEL']]]] || 'unitTests.liquibase.environment[0].<list element>' | 'write each variable as NAME=value'
        'a long label of a scan step' | [appScan: [applicationId: APP_ID, liquibaseCompileCommand: [label: 'l' * 201]]] || 'appScan.liquibaseCompileCommand.label' | 'size must be between 0 and 200'
        'a SonarScanner version with a space' | [sonar: [sonarScannerVersion: '5.0 beta']]           || 'sonar.sonarScannerVersion'                      | ServiceDto.SCANNER_VERSION_MESSAGE
        'a 51-character SonarScanner version' | [sonar: [sonarScannerVersion: '5' * 51]]             || 'sonar.sonarScannerVersion'                      | 'size must be between 0 and 50'
        'an old Flutter version with a /' | [build: buildJson(tool: 'FLUTTER', javaPath: null, command: null), flutter: [sonarScannerVersion: '../5.0']] || 'sonar.sonarScannerVersion' | ServiceDto.SCANNER_VERSION_MESSAGE
    }

    def "a Flutter service sent with its SonarScanner version in the old place, under flutter, keeps it under sonar and there: #description"() {
        when:
        def dto = request(toJson(serviceJson([build  : buildJson(tool: 'FLUTTER', javaPath: null, command: null),
                                               flutter: [platform: 'WEB', modules: ['app'], sonarScannerVersion: old]]
                + (sonar == null ? [:] : [sonar: sonar]))))

        then:
        validator.validate(dto).isEmpty()
        dto.sonar()?.sonarScannerVersion() == expected
        dto.sonar()?.projectKey() == sonar?.projectKey
        dto.flutter().sonarScannerVersion() == expected
        dto.flutter().modules() == ['app']
        dto.toDraft().settings().sonar().sonarScannerVersion() == expected

        where:
        description                       | old            | sonar                                                  || expected
        'only the old place'              | '5.0.1.3006'   | null                                                   || '5.0.1.3006'
        'the old place and a project key' | ' 5.0.1.3006 ' | [projectKey: 'cert-app']                               || '5.0.1.3006'
        'both places, the new one wins'   | '4.8.0.2856'   | [projectKey: 'cert-app', sonarScannerVersion: '5.0.1.3006'] || '5.0.1.3006'
        'a blank new place'               | '4.8.0.2856'   | [sonarScannerVersion: ' ']                             || '4.8.0.2856'
        'only the new place'              | null           | [sonarScannerVersion: '5.0.1.3006']                    || '5.0.1.3006'
        'a blank old place'               | ' '            | null                                                   || null
    }

    def "a #tool service sent with a SonarScanner version under flutter ignores it, as the portal always did, and keeps its own"() {
        when:
        def dto = request(toJson(serviceJson(build: buildJson(tool: tool), flutter: [sonarScannerVersion: '4.8.0.2856'],
                sonar: [projectKey: 'cert', command: [tasks: ['sonar']], sonarScannerVersion: own])))

        then:
        dto.sonar().sonarScannerVersion() == own
        dto.flutter().sonarScannerVersion() == null
        dto.toDraft().settings().sonar().sonarScannerVersion() == own

        where:
        tool     | own
        'GRADLE' | null
        'MAVEN'  | '5.0.1.3006'
        'DOTNET' | null
    }

    def "a response of a Maven service carries the SonarScanner version under sonar only, and the Liquibase steps in their sections"() {
        when:
        Map body = json.readValue(json.writeValueAsString(ServiceDto.from(new Service(7L, 'gui', null, 0, fullSettings()))),
                Map)

        then:
        body.sonar.sonarScannerVersion == '5.0.1.3006'
        (body.flutter as Map).containsKey('sonarScannerVersion')
        body.flutter.sonarScannerVersion == null
        body.build.liquibase.tasks == ['validate']
        body.unitTests.liquibase.flags == ['--url=offline:oracle']
        body.appScan.liquibaseCompileCommand.tasks == ['updateSQL']
    }

    def "a response of a Flutter service carries its SonarScanner version under flutter as well, where clients of the earlier API read it"() {
        given:
        def settings = request(toJson(serviceJson(build: buildJson(tool: 'FLUTTER', javaPath: null, command: null),
                flutter: [platform: 'WEB', modules: ['app']], sonar: [sonarScannerVersion: '5.0.1.3006']))).toDraft().settings()

        when:
        Map body = json.readValue(json.writeValueAsString(ServiceDto.from(new Service(7L, 'mobile', null, 0, settings))),
                Map)

        then:
        body.sonar.sonarScannerVersion == '5.0.1.3006'
        body.flutter.sonarScannerVersion == '5.0.1.3006'
        body.flutter.modules == ['app']

        when: 'a client of the earlier API sends it back as it read it, without a version under sonar'
        def sent = request(toJson(body + [sonar: (body.sonar as Map).findAll { it.key != 'sonarScannerVersion' }]))

        then:
        sent.sonar().sonarScannerVersion() == '5.0.1.3006'
        sent.toDraft().settings().sonar().sonarScannerVersion() == '5.0.1.3006'
    }

    def "a service sent without Liquibase steps gets none, as before"() {
        when:
        def settings = request(toJson(serviceJson())).toDraft().settings()

        then:
        settings.build().liquibase() == ToolCommand.NONE
        settings.unitTests().liquibase() == ToolCommand.NONE
        settings.appScan().liquibaseCompileCommand() == ToolCommand.NONE
        settings.sonar().sonarScannerVersion() == null
    }

    def "bean validation rejects the database setting #description and says what it expects"() {
        expect:
        validator.validate(request(toJson(databaseJson(database: DATABASE + change)))).collect {
            [it.propertyPath.toString(), it.message]
        } == [['database.' + change.keySet()[0] + suffix, message]]

        where:
        description                   | change                                               | suffix                    || message
        'a changelog above the root'  | [changelogFile: '../x.xml']                          | ''                        || CHANGELOG_PATH_MESSAGE
        'an absolute changelog'       | [changelogFile: '/abs.xml']                          | ''                        || CHANGELOG_PATH_MESSAGE
        'a changelog of text'         | [changelogFile: 'db/x.txt']                          | ''                        || CHANGELOG_SUFFIX_MESSAGE
        'a search folder above'       | [searchPath: 'db/../..']                             | ''                        || SEARCH_PATH_MESSAGE
        'contexts with an ampersand'  | [contexts: 'a & b']                                  | ''                        || CONTEXTS_MESSAGE
        'an Oracle version 19c'       | [oracleVersion: '19c']                               | ''                        || ORACLE_VERSION_MESSAGE
        'a schema with a dash'        | [defaultSchema: 'APP-1']                             | ''                        || SCHEMA_MESSAGE
        'an object with a space'      | [ignoreObjects: ['PKG A']]                           | '[0].<list element>'      || IGNORE_OBJECT_MESSAGE
        'an ignored file above'       | [ignoreFiles: ['../x.sql']]                          | '[0].<list element>'      || SEARCH_ROOT_PATH_MESSAGE
        'a group ID with a space'     | [groupId: 'com bbh']                                 | ''                        || MAVEN_MESSAGE
        'a relative Maven home'       | [mvnPath: 'opt/maven']                               | ''                        || MAVEN_HOME_MESSAGE
        'a 501-character Maven home'  | [mvnPath: '/' + 'm' * 500]                           | ''                        || MAVEN_HOME_MESSAGE
        'a repository over http'      | [snapshotRepositoryUrl: 'http://nexus.bbh.com/s']    | ''                        || REPOSITORY_URL_MESSAGE
        'utPLSQL paths with a blank'  | [utplsqlPaths: 'orders tests']                       | ''                        || UTPLSQL_PATHS_MESSAGE
        'a test folder above'         | [utplsqlTestPath: '../test']                         | ''                        || SEARCH_ROOT_PATH_MESSAGE
        'a lock wait over an hour'    | [lockWaitMinutes: 61]                                | ''                        || 'must be less than or equal to 60'
        'more than 50 parameters'     | [parameters: names(51).collect { "$it=1" as String }] | ''                       || 'size must be between 0 and 50'
    }

    def "bean validation rejects the database #description and says what it expects"() {
        expect:
        validator.validate(request(toJson(databaseJson(databaseTargets: [RD: TARGET + change])))).collect {
            [it.propertyPath.toString(), it.message]
        } == [['databaseTargets[RD].' + change.keySet()[0], message]]

        where:
        description                   | change                                 || message
        '1001-character URL'          | [url: 'j' * 1001]                      || 'size must be between 0 and 1000'
        'credentials ID with a blank' | [credentialsId: 'orders db']           || CREDENTIALS_MESSAGE
        'labels with a semicolon'     | [labels: 'core;x']                     || CONTEXTS_MESSAGE
        'Liquibase schema with a dot' | [liquibaseSchema: 'LB.X']              || SCHEMA_MESSAGE
        'timeout of zero'             | [timeoutMinutes: 0]                    || 'must be greater than or equal to 1'
    }

    def "a database service accepts the values of the library's layouts, @ contexts and empty optional fields"() {
        when:
        def dto = request(toJson(databaseJson(database: DATABASE + [contexts: '@test, !rd', labels: '', searchPath: '.',
                oracleVersion: '', groupId: '', mvnPath: '/opt/maven', ignoreFiles: ['db/legacy/old.sql'],
                snapshotRepositoryUrl: 'https://tools.bbh.com/nexus/repository/db-snapshots', utplsqlPaths: 'orders:ut'])))

        then:
        validator.validate(dto).isEmpty()
        dto.toDraft().settings().database().oracleVersion() == null
        dto.toDraft().settings().databaseTargets().keySet()*.name() == ['TEST', 'RD', 'QC']
        request(toJson(serviceJson())).toDraft().settings().database() == DatabaseSettings.NONE
    }

    def "a Node.js build may run any command line from a Windows or Unix home and catalogs may be globs"() {
        expect:
        validator.validate(request(toJson(serviceJson(nodeBuild: [enabled: true, directory: 'web/app',
                commands: ['npm ci --prefer-offline', 'npm run build -- --configuration=production && echo "done"'],
                nodePath: nodePath, environment: ['NODE_OPTIONS=--max-old-space-size=4096'],
                registry: 'https://nexus.bbh.com/repository/npm-group/', timeoutMinutes: 240],
                versionCatalogs: ['gradle/libs.versions.toml', '**/*.versions.toml', './platform/pom.xml', 'catalog/*'])))).isEmpty()

        where:
        nodePath << ['/opt/node-20', 'C:\\Program Files\\nodejs', 'D:/tools/node', '\\\\agent-share\\node 20']
    }

    def "a service sent without its Node.js build or shared catalogs gets none"() {
        when:
        def settings = request(toJson(serviceJson())).toDraft().settings()

        then:
        settings.nodeBuild() == NodeBuildSettings.NONE
        settings.versionCatalogs() == []
        request(toJson(serviceJson(nodeBuild: [directory: 'web']))).toDraft().settings().nodeBuild() ==
                NodeBuildSettings.builder().directory('web').build()
    }

    def "a SAST scan name may hold the branch of the run, and a refused one is told so with the placeholder spelled out"() {
        expect:
        validator.validate(request(toJson(serviceJson(appScan: [applicationId: APP_ID,
                scanName: 'cert-${GIT_BRANCH}-sast'])))).isEmpty()
        validator.validate(request(toJson(serviceJson(appScan: [applicationId: APP_ID,
                scanName: '${GIT_BRANCH}'])))).isEmpty()
    }

    def "an AppScan client path may use Windows separators"() {
        expect:
        validator.validate(request(toJson(serviceJson(appScan: [applicationId: APP_ID,
                clientPath: '\\SAClientUtil\\bin\\appscan.bat'])))).isEmpty()
    }

    def "the path of a .NET tool may be #description"() {
        expect:
        validator.validate(request(toJson(serviceJson(dotnetTools: [msbuild: path])))).isEmpty()

        where:
        description                              | path
        'a folder on a Windows agent'            | 'C:\\Program Files\\Microsoft Visual Studio\\2022\\BuildTools\\MSBuild\\Current\\Bin'
        'the file of the tool'                   | 'C:\\BuildTools\\MSBuild\\Current\\Bin\\MSBuild.exe'
        'a folder on a Linux agent'              | '/usr/lib64/dotnet'
        'a network share'                        | '\\\\build-tools\\msbuild\\bin'
        'a folder under a Windows variable'      | '%ProgramFiles(x86)%\\Microsoft Visual Studio\\2019\\BuildTools\\MSBuild\\Current\\Bin'
        'a folder under a variable of the agent' | '$DOTNET_ROOT/sdk'
        'a folder under a variable in braces'    | '${TOOLS_HOME}/msbuild'
        'left empty'                             | ''
    }

    static final Map DATABASE = databaseJson().database as Map
    static final Map TARGET = [url: 'jdbc:oracle:thin:@//rd-db.bbh.com:1521/ORDERS_RD', credentialsId: 'orders-db-rd']

    private ServiceDto request(String body) {
        RecordMapper.map(json.readValue(body, ServiceDto), ServiceDto)
    }

    private static List<String> names(int count) {
        (1..count).collect { "t$it" as String }
    }

    static ServiceSettings fullSettings() {
        ServiceSettings.builder()
                .build(build(tool: MAVEN, buildPath: 'target/gui.war',
                        liquibase: command(['validate'], ['--changelog-file=db/changelog.xml'])))
                .nodeBuild(new NodeBuildSettings(true, 'frontend', ['npm ci', 'npm run build'], 'NodeJS-20', null,
                        ['CI=true'], 'https://nexus.bbh.com/repository/npm-group/', 'npmrc-file', 30, false))
                .unitTests(UnitTestSettings.builder().command(command(['test'])).resultPattern('**/TEST-*.xml')
                        .allowEmptyResults(true).liquibase(command(['status'], ['--url=offline:oracle']))
                        .failPipelineOnTestFailure(true).build())
                .tests(TestSettings.builder().maxParallel(5).smokeMaxParallel(1).regressionMaxParallel(2)
                        .performanceMaxParallel(3).smokeRequired(true).regressionRequired(true)
                        .performanceRequired(true).build())
                .testJobs([TestJob.of(SMOKE, 'smoke', null, 'CERT/gui-smoke', 10)])
                .deployment(deployment(appName: 'gui', nexusDeliveryDisabled: true))
                .delivery(command(['deploy:deploy-file']))
                .nexusDelivery(NexusDeliverySettings.builder().useProjectVersion(true).build())
                .urbanCode(new UrbanCodeSettings('BBH-RD', 'Deploy', true, false, true, false, true, 'desc', 'a=b'))
                .urbanCodeApplications([UrbanCodeApplicationSettings.of('Cert', 1, ['RD'], 'snap',
                        [UrbanCodeComponent.builder().componentName('cert-gui').baseDir('build/libs')
                                .fileIncludePatterns('*.war').incrementalVersion(false).build()])])
                .sshTargets([(QC): SshTarget.builder().host('qc.host').build(),
                             (RD): SshTarget.builder().host('rd.host').build()])
                .openShiftTargets([(QC): OpenShiftTarget.builder().dockerRepoPull('pull/cert')
                        .projectDeployment('cert-qc').skipConfigDeploy(true).build()])
                .appScan(appScan(dastEnabled: true, dastTargetUrl: 'https://rdl1.testbbh.com',
                        compileCommand: command(['compile']), scanName: 'cert-gui-${GIT_BRANCH}',
                        liquibaseCompileCommand: command(['updateSQL'], ['--url=offline:oracle']),
                        pollTimeoutMinutes: 90, pollIntervalSeconds: 20,
                        clientLinuxUrl: 'https://downloads.bbh.com/appscan/linux.zip',
                        clientWindowsUrl: 'https://downloads.bbh.com/appscan/windows.zip'))
                .sonar(SonarSettings.builder().projectName('Cert').projectKey('cert-gui').command(command(['sonar:sonar']))
                        .badgeCredentialsId('sonar-badge').sonarScannerVersion('5.0.1.3006').waitForQualityGate(false)
                        .qualityGateTimeoutMinutes(15).build())
                .nexusIq(new NexusIqSettings('https://iq.bbh.com', 'iq-creds'))
                .nexusIqApplications([NexusIqApplication.of('cert', ['**/*.war'])])
                .scm(ScmSettings.builder().repositoryUrl('https://bitbucket.bbh.com/scm/ta/cert.git')
                        .credentialsId('bb-creds').apiUrl('https://bitbucket.bbh.com/rest/api/1.0')
                        .workspace('ta-workspace').projectKey('TA').repoSlug('cert-gui').build())
                .goldenFix(GoldenFixPolicy.inherit(false))
                .versionCatalogs(['gradle/libs.versions.toml'])
                .metrics(new MetricsSettings(false, 'cert-gui', 'qc', null, null))
                .flutter(FlutterSettings.builder().platform(WEB).modules(['app']).testModules([]).testSubmodules([])
                        .testSubplugins([]).signingPasswordCredentialsId('s').prodLicenseCredentialsId('p')
                        .testLicenseCredentialsId('t').sonarFlutterPlugin(true).build())
                .build()
    }
}
