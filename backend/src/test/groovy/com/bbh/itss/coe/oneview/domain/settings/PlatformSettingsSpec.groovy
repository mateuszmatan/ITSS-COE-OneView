package com.bbh.itss.coe.oneview.domain.settings

import com.bbh.itss.coe.oneview.domain.shared.ConfigTree
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.settings.GlobalSettingsValues.bbhDefaults
import static com.bbh.itss.coe.oneview.support.CatalogFixtures.copy

class PlatformSettingsSpec extends Specification {

    static final String LINUX_CLIENT = 'https://tools.bbh.com/nexus/repository/releases/com/bbh/appscan/SAClientUtil/' +
            '%098.0.1744_Linux/SAClientUtil-%098.0.1744_Linux.zip'
    static final String WINDOWS_CLIENT = 'https://tools.bbh.com/nexus/repository/releases/com/bbh/appscan/SAClientUtil/' +
            '8.0.1744_Win/SAClientUtil-8.0.1744_Win.zip'
    static final String INFLUX_WRITE = 'http://qcwsecopsmon1.testbbh.com:8086/api/v2/write?org=DevSecOps&bucket=DORA-metrics&precision=s'

    def bbh = bbhDefaults().platform()

    def "the platform section holds the BBH tools and the environment the library sets for AppScan"() {
        when:
        def config = bbh.toConfig()

        then:
        config.keySet() as List == ['jenkinsLibrary', 'environment', 'oisHost', 'nexusSnapshotRepositoryUrl',
                                    'nexusSnapshotRepositoryId', 'iosBuildAgent']
        config.jenkinsLibrary == 'DevSecOpsJenkinsLibrary'
        config.oisHost == 'qcoisapi.bbh.com'
        config.nexusSnapshotRepositoryUrl == 'http://tools.bbh.com/nexus/content/repositories/snapshots/'
        config.nexusSnapshotRepositoryId == 'bbh-snapshots'
        config.iosBuildAgent == 'mac002.bbh.com'
        (config.environment as Map).keySet() as List == ['APPSCAN_SERVER_URL', 'APPSCAN_HOST', 'SA_LINUX_URL',
                                                         'SA_WIN_URL', 'PROXY_HOST', 'PROXY_PORT', 'PROXY_USER']
        config.environment == [APPSCAN_SERVER_URL: 'https://bbh.cloud.appscan.com',
                               APPSCAN_HOST      : 'bbh.cloud.appscan.com',
                               SA_LINUX_URL      : LINUX_CLIENT,
                               SA_WIN_URL        : WINDOWS_CLIENT,
                               PROXY_HOST        : 'tstproxy.bbh.com',
                               PROXY_PORT        : '9090',
                               PROXY_USER        : 'PROXY_ASOCJenk']
    }

    def "the AppScan host is #host for the AppScan URL #url"() {
        expect:
        copy(bbh, asocUrl: url).toConfig().environment.APPSCAN_HOST == host

        where:
        url                                    || host
        'https://eu.cloud.appscan.com/api/v4'  || 'eu.cloud.appscan.com'
        'http://appscan.bbh.com:8443'          || 'appscan.bbh.com'
        'https://bbh cloud appscan.com'        || null
        'https:///no-host'                     || null
    }

    def "a platform without AppScan or proxy has no environment, and without a port only host and user are passed"() {
        given:
        def bare = copy(bbh, asocUrl: null, appScanClientLinuxUrl: null, appScanClientWindowsUrl: null, proxyHost: null,
                proxyPort: null, proxyUser: null, oisHost: null, nexusSnapshotRepositoryUrl: null,
                nexusSnapshotRepositoryId: null, iosBuildAgent: ' ')

        expect:
        bare.toConfig() == [jenkinsLibrary: 'DevSecOpsJenkinsLibrary']
        copy(bbh, proxyPort: null).toConfig().environment.subMap(['PROXY_HOST', 'PROXY_PORT', 'PROXY_USER']) ==
                [PROXY_HOST: 'tstproxy.bbh.com', PROXY_USER: 'PROXY_ASOCJenk']
    }

    def "blank values are stored as null and the others trimmed"() {
        when:
        def platform = PlatformSettings.builder().jenkinsUrl(' https://jenkins.bbh.com ')
                .jenkinsLibrary(' DevSecOpsJenkinsLibrary ').asocUrl(' ').appScanClientLinuxUrl('')
                .proxyHost(' tstproxy.bbh.com ').proxyPort(9090).proxyUser('  ').oisHost(' oisapi.bbh.com ')
                .sonarServerUrl(' https://tools.bbh.com/sonar ').sonarInstallationName(' SonarQube ')
                .nexusIqServerUrl(' https://tools.bbh.com/IQ ').nexusIqCredentialsId(' nexusiqP ')
                .nexusSnapshotRepositoryUrl(' ').nexusSnapshotRepositoryId(' ').influxWriteUrl(' ')
                .influxCredentialsId(' ').iosBuildAgent(' mac002.bbh.com ').influxOrg(' ').grafanaName(' Grafana ')
                .build()

        then:
        platform == PlatformSettings.builder().jenkinsUrl('https://jenkins.bbh.com')
                .jenkinsLibrary('DevSecOpsJenkinsLibrary').proxyHost('tstproxy.bbh.com').proxyPort(9090)
                .oisHost('oisapi.bbh.com').sonarServerUrl('https://tools.bbh.com/sonar')
                .sonarInstallationName('SonarQube').nexusIqServerUrl('https://tools.bbh.com/IQ')
                .nexusIqCredentialsId('nexusiqP').iosBuildAgent('mac002.bbh.com').grafanaName('Grafana').build()
    }

    def "changing the Jenkins URL keeps every other value and puts the URL first"() {
        when:
        def changed = bbh.withJenkinsUrl('  https://jenkins.bbh.com/  ')

        then:
        changed == copy(bbh, jenkinsUrl: 'https://jenkins.bbh.com/')
        (changed.toConfig().keySet() as List).first() == 'jenkinsUrl'
        bbh.jenkinsUrl() == null
        changed.withJenkinsUrl(' ').jenkinsUrl() == null
    }

    def "every project entry names the tool servers and credentials that are set"() {
        given:
        def tree = new ConfigTree()
        def bare = new ConfigTree()

        when:
        bbh.writeProjectDefaults(tree)
        copy(bbh, influxWriteUrl: null, influxCredentialsId: null).writeProjectDefaults(bare)

        then:
        tree.toMap() == [asoc  : [url: 'https://bbh.cloud.appscan.com'],
                         influx: [url: INFLUX_WRITE, credentialsId: 'influxdb-token'],
                         tools : [sonar  : [serverUrl: 'https://tools.bbh.com/sonar', installationName: 'SonarQube'],
                                  nexusIq: [serverUrl: 'https://tools.bbh.com/IQ', credentialsId: 'nexusiqP']]]
        bare.toMap() == tree.toMap().findAll { it.key != 'influx' }
    }

    def "the lookup of the credentials in OIS is rendered only where it differs from the defaults of the library"() {
        expect:
        !bbh.toConfig().containsKey('ois')
        bbh.oisLookupEnabled() && bbh.oisLookupByAccountName() && !bbh.oisInsecure()
        bbh.oisCertificate() == 'PROXY_ASOCJenk' && bbh.oisCaBundle() == null && bbh.oisCredentials() == null
        copy(bbh, oisLookupEnabled: false, oisCertificate: ' A2A_DevSecOps ', oisLookupByAccountName: false,
                oisCaBundle: ' /etc/ssl/certs/bbh-ca.pem ', oisInsecure: true).toConfig().ois ==
                [enabled : false, certificate: 'A2A_DevSecOps', lookupByAccountName: false,
                 caBundle: '/etc/ssl/certs/bbh-ca.pem', insecure: true]
        copy(bbh, oisLookupEnabled: null, oisCertificate: ' ', oisLookupByAccountName: null, oisCaBundle: ' ',
                oisInsecure: null, oisCredentials: ' \n ') == bbh
        (copy(bbh, oisInsecure: true).toConfig().keySet() as List) ==
                ['jenkinsLibrary', 'environment', 'oisHost', 'ois', 'nexusSnapshotRepositoryUrl',
                 'nexusSnapshotRepositoryId', 'iosBuildAgent']
    }

    def "the credentials in OIS are one line each: an A2A key, an account, a user name, or off"() {
        given:
        def listed = copy(bbh, oisCredentials: ' sonar-token   apiKey=KEY1 \n\n' +
                ' nexusiqP username=svc_nexusiq account=svc_iq apiKey=KEY2\r\n' +
                'bitbucket-user account=svc_bitbucket\ninflux-token off\n')

        expect:
        listed.oisCredentials() == 'sonar-token apiKey=KEY1\nnexusiqP username=svc_nexusiq account=svc_iq apiKey=KEY2\n' +
                'bitbucket-user account=svc_bitbucket\ninflux-token off'
        listed.toConfig().ois == [credentials: ['sonar-token'   : 'KEY1',
                                                nexusiqP        : [apiKey: 'KEY2', account: 'svc_iq', username: 'svc_nexusiq'],
                                                'bitbucket-user': [account: 'svc_bitbucket'],
                                                'influx-token'  : false]]
        (listed.toConfig().ois.credentials.keySet() as List) == ['sonar-token', 'nexusiqP', 'bitbucket-user', 'influx-token']
        problems(listed) == []
        problems(bbh) == []
    }

    def "a line of the credentials in OIS that cannot be read is refused and not rendered: #text"() {
        given:
        def platform = copy(bbh, oisCredentials: text)

        expect:
        problems(platform)*.field() == ['oisCredentials']
        problems(platform)[0].message().contains(reason)
        rendered == (platform.toConfig().ois?.credentials?.keySet() ?: []) as List

        where:
        text                                      || reason                                                    | rendered
        'sonar-token'                             || 'names no A2A key, account or user and is not switched off' | []
        'sonar-token KEY1'                        || "holds 'KEY1', which is not apiKey=, account= or username=" | []
        'sonar-token apiKey='                     || "holds 'apiKey=', which is not"                            | []
        'sonar-token password=secret'             || "holds 'password=secret', which is not"                    | []
        'sonar-token off apiKey=KEY1'             || "holds 'off', which is not"                                | []
        'sonar-token apiKey=K1 apiKey=K2'         || 'sets apiKey twice'                                        | []
        'sonar-token apiKey=K1\nsonar-token off'  || 'is listed twice'                                          | ['sonar-token']
        'influx-token off\nsonar-token'           || "line 'sonar-token' names no A2A key"                      | ['influx-token']
    }

    def "the credentials in OIS may take 4000 bytes"() {
        expect:
        problems(copy(bbh, oisCredentials: 'sonar-token account=' + 'a' * 3980)) == []
        problems(copy(bbh, oisCredentials: 'sonar-token account=' + 'a' * 3981))*.message() ==
                ['is too long: all lines together may take at most 4000 bytes']
    }

    private static List<FieldProblem> problems(PlatformSettings platform) {
        def problems = new ValidationProblems()
        platform.validate(problems)
        problems.list()
    }
}
