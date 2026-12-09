package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.catalog.DotnetTools
import com.bbh.itss.coe.oneview.domain.settings.DatabaseDefaults
import com.bbh.itss.coe.oneview.domain.settings.GlobalSettings
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.annotation.Transactional

import static com.bbh.itss.coe.oneview.support.CatalogFixtures.copy
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE
import static org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:file:./build/global-settings-migration/db;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH',
        'spring.datasource.username=sa',
        'spring.liquibase.enabled=false'])
@AutoConfigureTestDatabase(replace = NONE)
@Transactional(propagation = NOT_SUPPORTED)
@Import(GlobalSettingsPersistenceAdapter)
class GlobalSettingsMigrationSpec extends MigrationSpecification {

    static final List<String> SCA = ['SCA_ENABLED', 'SCA_POLL_TIMEOUT_MIN', 'SCA_POLL_INTERVAL_SEC']
    static final String PARALLEL_SCANS = 'CK_DSO_GLOBAL_PARALLEL_SCANS'
    static final String PARALLEL_TESTS = 'CK_DSO_GLOBAL_PARALLEL_TESTS'
    static final String PLUGIN_REPOS = 'CK_DSO_GLOBAL_PLUGIN_REPOS'
    static final List<String> PLUGIN_COLUMNS = ['PLUGIN_REPOSITORIES_ENABLED', 'GRADLE_PLUGIN_REPOSITORY',
                                                'MAVEN_PLUGIN_REPOSITORY']
    static final String RELEASE = 'CK_DSO_GLOBAL_RELEASE'
    static final List<String> RELEASE_COLUMNS = ['DELIVERY_RELEASE_ENABLED', 'DELIVERY_RELEASE_REPOSITORY_URL',
                                                 'DELIVERY_RELEASE_REPOSITORY_ID', 'DELIVERY_RELEASE_CREDENTIALS_ID']
    static final List<String> OIS_COLUMNS = ['OIS_LOOKUP_ENABLED', 'OIS_CERTIFICATE', 'OIS_LOOKUP_BY_ACCOUNT_NAME',
                                             'OIS_CA_BUNDLE', 'OIS_INSECURE', 'OIS_CREDENTIALS']
    static final List<String> CHECKS = ['CK_DSO_GLOBAL_BUILD_TOOL', 'CK_DSO_GLOBAL_DEPLOY_TARGET', 'CK_DSO_GLOBAL_FLAGS',
                                        PARALLEL_SCANS, PARALLEL_TESTS, PLUGIN_REPOS, RELEASE,
                                        'CK_DSO_GLOBAL_SETTINGS_ROW']

    @Autowired
    GlobalSettingsPersistenceAdapter settings

    @Override
    protected String changelogFile() {
        'db/changelog/global-settings-history.yaml'
    }

    def "023 resets a renamed release gate state file and 024 drops the SCA settings in the run that upgrades the database"() {
        given:
        jdbc.execute('DROP ALL OBJECTS')
        liquibase.update('')
        settings.save(GlobalSettings.bbhDefaults())
        rollBackSince('023-')
        jdbc.update("UPDATE DSO_GLOBAL_SETTINGS SET RELEASE_GATE_STATE_FILE = 'dso-release-gate.json', SCA_ENABLED = 0")
        reopen()

        expect:
        columns('DSO_GLOBAL_SETTINGS').containsAll(SCA)

        when:
        liquibase.update('')
        def stored = settings.load().get()
        def saved = settings.save(stored.change(stored.version(), copy(stored.values(),
                scans: copy(stored.values().scans(), coverageMinLine: 70))))

        then:
        stored.values().releaseGate().stateFile() == 'release-gate.json'
        SCA.every { !(it in columns('DSO_GLOBAL_SETTINGS')) }
        saved.values().scans().coverageMinLine() == 70
        checks() == CHECKS

        when:
        jdbc.update(statement)

        then:
        thrown(DataIntegrityViolationException)

        where:
        statement << ['UPDATE DSO_GLOBAL_SETTINGS SET GOLDEN_FIX_ENABLED = 2',
                      "UPDATE DSO_GLOBAL_SETTINGS SET DEFAULT_BUILD_TOOL = 'ANT'",
                      "UPDATE DSO_GLOBAL_SETTINGS SET DEFAULT_DEPLOY_TARGET = 'MAINFRAME'"]
    }

    def "024 rolls back to the SCA settings with the values the portal used to write"() {
        given:
        jdbc.execute('DROP ALL OBJECTS')
        liquibase.update('')
        settings.save(GlobalSettings.bbhDefaults())

        when:
        rollBackSince('024-')

        then:
        jdbc.queryForMap('SELECT SCA_ENABLED, SCA_POLL_TIMEOUT_MIN, SCA_POLL_INTERVAL_SEC FROM DSO_GLOBAL_SETTINGS') ==
                [SCA_ENABLED: 1, SCA_POLL_TIMEOUT_MIN: 40, SCA_POLL_INTERVAL_SEC: 30]
        checks() == CHECKS - PARALLEL_SCANS - PARALLEL_TESTS - PLUGIN_REPOS - RELEASE

        when:
        jdbc.update('UPDATE DSO_GLOBAL_SETTINGS SET SCA_ENABLED = 2')

        then:
        thrown(DataIntegrityViolationException)

        when:
        liquibase.update('')

        then:
        SCA.every { !(it in columns('DSO_GLOBAL_SETTINGS')) }
        settings.load().get().values() == GlobalSettings.bbhDefaults().values()
    }

    def "033 adds the switch of the static stages at the same time, which 059 leaves off for saved settings, refuses other values, and its rollback removes the column"() {
        given:
        jdbc.execute('DROP ALL OBJECTS')
        liquibase.update('')
        settings.save(GlobalSettings.bbhDefaults())

        when:
        rollBackSince('033-')

        then:
        !('PARALLEL_STATIC_ANALYSIS' in columns('DSO_GLOBAL_SETTINGS'))
        checks() == CHECKS - PARALLEL_SCANS - PARALLEL_TESTS - PLUGIN_REPOS - RELEASE

        when:
        liquibase.update('')

        then:
        !settings.load().get().values().scans().parallelStaticAnalysis()
        !nullable('DSO_GLOBAL_SETTINGS', 'PARALLEL_STATIC_ANALYSIS')
        checks() == CHECKS

        when:
        jdbc.update('UPDATE DSO_GLOBAL_SETTINGS SET PARALLEL_STATIC_ANALYSIS = 2')

        then:
        thrown(DataIntegrityViolationException)
    }

    def "042 adds the switch of the tests and DAST at the same time, which 059 leaves off for saved settings, refuses other values, and its rollback removes the column"() {
        given:
        jdbc.execute('DROP ALL OBJECTS')
        liquibase.update('')
        settings.save(GlobalSettings.bbhDefaults())

        when:
        rollBackSince('042-')

        then:
        !('PARALLEL_DYNAMIC_ANALYSIS' in columns('DSO_GLOBAL_SETTINGS'))
        checks() == CHECKS - PARALLEL_TESTS - PLUGIN_REPOS - RELEASE

        when:
        liquibase.update('')

        then:
        !settings.load().get().values().scans().parallelDynamicAnalysis()
        !nullable('DSO_GLOBAL_SETTINGS', 'PARALLEL_DYNAMIC_ANALYSIS')
        checks() == CHECKS

        when:
        jdbc.update('UPDATE DSO_GLOBAL_SETTINGS SET PARALLEL_DYNAMIC_ANALYSIS = 2')

        then:
        thrown(DataIntegrityViolationException)
    }

    def "043 retries a step that misses a plugin with the BBH Nexus for saved settings, refuses other values, and its rollback removes the columns"() {
        given:
        jdbc.execute('DROP ALL OBJECTS')
        liquibase.update('')
        settings.save(GlobalSettings.bbhDefaults())

        when:
        rollBackSince('043-')

        then:
        PLUGIN_COLUMNS.every { !(it in columns('DSO_GLOBAL_SETTINGS')) }
        checks() == CHECKS - PLUGIN_REPOS - RELEASE

        when:
        liquibase.update('')
        def defaults = settings.load().get().values().serviceDefaults()

        then:
        defaults.pluginRepositoriesEnabled()
        defaults.gradlePluginRepository() == 'https://tools.bbh.com/nexus/repository/gradle-plugins/'
        defaults.mavenPluginRepository() == 'https://tools.bbh.com/nexus/repository/maven-public/'
        !nullable('DSO_GLOBAL_SETTINGS', 'PLUGIN_REPOSITORIES_ENABLED')
        nullable('DSO_GLOBAL_SETTINGS', 'GRADLE_PLUGIN_REPOSITORY')
        nullable('DSO_GLOBAL_SETTINGS', 'MAVEN_PLUGIN_REPOSITORY')
        checks() == CHECKS

        when:
        jdbc.update('UPDATE DSO_GLOBAL_SETTINGS SET PLUGIN_REPOSITORIES_ENABLED = 2')

        then:
        thrown(DataIntegrityViolationException)
    }

    def "049 releases the safe artifact for saved settings without a release repository, refuses other values, and its rollback removes the columns"() {
        given:
        jdbc.execute('DROP ALL OBJECTS')
        liquibase.update('')
        settings.save(GlobalSettings.bbhDefaults())

        when:
        rollBackSince('049-')

        then:
        RELEASE_COLUMNS.every { !(it in columns('DSO_GLOBAL_SETTINGS')) }
        serviceReleaseColumns() == []
        checks() == CHECKS - RELEASE

        when:
        liquibase.update('')
        def defaults = settings.load().get().values().serviceDefaults()

        then:
        defaults.releaseEnabled()
        [defaults.releaseRepositoryUrl(), defaults.releaseRepositoryId(), defaults.releaseCredentialsId()] ==
                [null, null, null]
        !nullable('DSO_GLOBAL_SETTINGS', 'DELIVERY_RELEASE_ENABLED')
        RELEASE_COLUMNS.drop(1).every { nullable('DSO_GLOBAL_SETTINGS', it) }
        serviceReleaseColumns().size() == 9
        serviceReleaseColumns().every { nullable('DSO_SERVICE', it) }
        checks() == CHECKS

        when:
        jdbc.update('UPDATE DSO_GLOBAL_SETTINGS SET DELIVERY_RELEASE_ENABLED = 2')

        then:
        thrown(DataIntegrityViolationException)
    }

    def "059 runs the stages one after another for saved settings and adds the lookup of the credentials in OIS with its defaults, and its rollback removes the columns"() {
        given:
        jdbc.execute('DROP ALL OBJECTS')
        liquibase.update('')
        settings.save(GlobalSettings.bbhDefaults())

        when:
        rollBackSince('059-')
        jdbc.update('UPDATE DSO_GLOBAL_SETTINGS SET PARALLEL_STATIC_ANALYSIS = 1, PARALLEL_DYNAMIC_ANALYSIS = 1')

        then:
        OIS_COLUMNS.every { !(it in columns('DSO_GLOBAL_SETTINGS')) }
        'OIS_HOST' in columns('DSO_GLOBAL_SETTINGS')
        checks() == CHECKS

        when:
        liquibase.update('')
        def stored = settings.load().get()
        def platform = stored.values().platform()

        then:
        !stored.values().scans().parallelStaticAnalysis()
        !stored.values().scans().parallelDynamicAnalysis()
        columns('DSO_GLOBAL_SETTINGS').containsAll(OIS_COLUMNS)
        OIS_COLUMNS.every { nullable('DSO_GLOBAL_SETTINGS', it) }
        platform.oisLookupEnabled() && platform.oisLookupByAccountName() && !platform.oisInsecure()
        platform.oisCertificate() == 'PROXY_ASOCJenk'
        platform.oisCaBundle() == null && platform.oisCredentials() == null
        !platform.toConfig().containsKey('ois')
        checks() == CHECKS

        when:
        def saved = settings.save(stored.change(stored.version(), copy(stored.values(),
                platform: copy(platform, oisLookupByAccountName: false, oisCertificate: 'A2A_DevSecOps',
                        oisCaBundle: '/etc/ssl/certs/bbh-ca.pem', oisInsecure: true,
                        oisCredentials: 'sonar-token apiKey=KEY1\ninfluxdb-token off'),
                scans: copy(stored.values().scans(), parallelStaticAnalysis: true))))
        def read = settings.load().get().values()

        then:
        saved.values() == read
        read.scans().parallelStaticAnalysis() && !read.scans().parallelDynamicAnalysis()
        read.platform().toConfig().ois == [certificate: 'A2A_DevSecOps', lookupByAccountName: false,
                                           caBundle   : '/etc/ssl/certs/bbh-ca.pem', insecure: true,
                                           credentials: ['sonar-token': 'KEY1', 'influxdb-token': false]]
        jdbc.queryForObject('SELECT OIS_CREDENTIALS FROM DSO_GLOBAL_SETTINGS', String) ==
                'sonar-token apiKey=KEY1\ninfluxdb-token off'
    }

    def "037 adds the Library defaults (Liquibase database changes), empty for saved settings, and its rollback removes the columns"() {
        given:
        jdbc.execute('DROP ALL OBJECTS')
        liquibase.update('')
        settings.save(GlobalSettings.bbhDefaults())

        when:
        rollBackSince('037-')

        then:
        columns('DSO_GLOBAL_SETTINGS').findAll { it.startsWith('DB_') } == []
        checks() == CHECKS - PARALLEL_TESTS - PLUGIN_REPOS - RELEASE

        when:
        liquibase.update('')

        then:
        settings.load().get().values().database() == DatabaseDefaults.NONE
        columns('DSO_GLOBAL_SETTINGS').count { it.startsWith('DB_') } == 15
        checks() == CHECKS

        when:
        jdbc.update("UPDATE DSO_GLOBAL_SETTINGS SET DEFAULT_BUILD_TOOL = 'LIQUIBASE'")

        then:
        jdbc.queryForObject('SELECT DEFAULT_BUILD_TOOL FROM DSO_GLOBAL_SETTINGS', String) == 'LIQUIBASE'
    }

    def "058 adds the paths of the .NET build tools, empty for saved settings, and its rollback removes the columns of the settings and of the services"() {
        given:
        jdbc.execute('DROP ALL OBJECTS')
        liquibase.update('')
        settings.save(GlobalSettings.bbhDefaults())

        when:
        rollBackSince('058-')

        then:
        dotnetToolColumns('DSO_GLOBAL_SETTINGS') == []
        dotnetToolColumns('DSO_SERVICE') == []

        when:
        liquibase.update('')

        then:
        settings.load().get().values().dotnetTools() == DotnetTools.NONE
        dotnetToolColumns('DSO_GLOBAL_SETTINGS') == ['DOTNET_TOOL_DOTCOVER', 'DOTNET_TOOL_DOTNET', 'DOTNET_TOOL_MSBUILD',
                                                     'DOTNET_TOOL_MSTEST', 'DOTNET_TOOL_NUGET', 'DOTNET_TOOL_NUNIT',
                                                     'DOTNET_TOOL_OPENCOVER', 'DOTNET_TOOL_SONAR_SCANNER',
                                                     'DOTNET_TOOL_VSTEST', 'DOTNET_TOOL_XUNIT']
        dotnetToolColumns('DSO_SERVICE') == dotnetToolColumns('DSO_GLOBAL_SETTINGS')
    }

    private List<String> dotnetToolColumns(String table) {
        columns(table).findAll { it.startsWith('DOTNET_TOOL_') }.sort()
    }

    private List<String> serviceReleaseColumns() {
        columns('DSO_SERVICE').findAll { it.startsWith('NEXUS_DELIVERY_RELEASE_') || it.startsWith('NEXUS_DELIVERY_NUGET_') }
    }

    private List<String> checks() {
        jdbc.queryForList('''SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
                WHERE TABLE_NAME = 'DSO_GLOBAL_SETTINGS' AND CONSTRAINT_TYPE = 'CHECK' ''', String).sort()
    }
}
