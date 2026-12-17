package com.bbh.itss.coe.oneview.config

import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import spock.lang.Specification

import static org.springframework.boot.WebApplicationType.NONE

class ApplicationProfilesSpec extends Specification {

    static final Map ORACLE = [DB_URL     : 'jdbc:oracle:thin:@//oracle.bbh.test:1521/ONEVIEW',
                               DB_USERNAME: 'ONEVIEW', DB_PASSWORD: 'secret']

    def "without a profile the portal runs locally on port 8080 on a persistent H2 database in the home folder"() {
        when:
        def env = environment([], [:])

        then:
        env.activeProfiles as List == []
        env.defaultProfiles as List == ['local']
        env.getProperty('server.port') == '8080'
        env.getProperty('spring.datasource.url') == "jdbc:h2:file:${System.getProperty('user.home')}/bbh-itss-coe/oneview/oneview;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;AUTO_SERVER=TRUE"
        env.getProperty('spring.jpa.hibernate.ddl-auto') == 'none'
        env.getProperty('spring.liquibase.analytics-enabled') == 'false'
        env.getProperty('oneview.demo-data') == null
        env.getProperty('management.endpoint.health.show-details') == 'always'
        env.getProperty('spring.datasource.hikari.max-lifetime') == '0'
    }

    def "the local H2 database keeps the connections of its pool for the life of the application, also in the automated tests"() {
        expect:
        environment(profiles, [:], mainConfigurationOnly).getProperty('spring.datasource.hikari.max-lifetime') == '0'

        where:
        profiles  | mainConfigurationOnly
        []        | true
        ['local'] | true
        []        | false
        ['local'] | false
    }

    def "ONEVIEW_DATA_DIR moves the local H2 database files, for example onto a container volume"() {
        expect:
        environment([], [ONEVIEW_DATA_DIR: '/application/data']).getProperty('spring.datasource.url') ==
                'jdbc:h2:file:/application/data/oneview;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;AUTO_SERVER=TRUE'
    }

    def "the #profile profile runs on the Oracle database given by the environment"() {
        when:
        def env = environment([profile], ORACLE + variables)

        then:
        env.activeProfiles as List == [profile, 'oracle']
        env.getProperty('spring.datasource.url') == ORACLE.DB_URL
        env.getProperty('spring.datasource.username') == 'ONEVIEW'
        env.getProperty('spring.datasource.password') == 'secret'
        env.getProperty('spring.jpa.hibernate.ddl-auto') == 'validate'
        env.getProperty('spring.liquibase.analytics-enabled') == 'false'
        env.getProperty('spring.datasource.hikari.maximum-pool-size') == poolSize
        env.getProperty('spring.datasource.hikari.max-lifetime') == null
        env.getProperty('management.endpoint.health.show-details') == healthDetails
        env.getProperty('logging.level.com.bbh.itss.coe.oneview') == logLevel

        where:
        profile | variables            || poolSize | healthDetails | logLevel
        'rd'    | [:]                  || '5'      | 'always'      | 'DEBUG'
        'qc'    | [:]                  || '10'     | 'always'      | 'INFO'
        'prod'  | [:]                  || '20'     | 'never'       | 'INFO'
        'prod'  | [DB_POOL_SIZE: '40'] || '40'     | 'never'       | 'INFO'
    }

    def "the #profile profile does not start without the database address"() {
        when:
        environment([profile], [:]).getProperty('spring.datasource.url')

        then:
        def e = thrown(IllegalArgumentException)
        e.message.contains('DB_URL')

        where:
        profile << ['rd', 'qc', 'prod', 'oracle']
    }

    def "InfluxDB and Grafana are links to their own servers, given by the environment"() {
        when:
        def env = environment([], variables)

        then:
        ['url', 'token', 'org', 'bucket'].collect { env.getProperty("oneview.influx.$it") } == influx
        (0..1).collectMany { instance ->
            ['name', 'dashboard-url', 'security-dashboard-url'].collect { env.getProperty("oneview.grafana.instances[$instance].$it") }
        } == grafana

        where:
        variables << [[:], [INFLUX_URL: 'https://influx.bbh.com', INFLUX_TOKEN: 'token', INFLUX_ORG: 'BBH',
                            INFLUX_BUCKET: 'metrics', GRAFANA_DASHBOARD_URL: 'https://grafana.bbh.com/d/adzfc54123/p',
                            GRAFANA_SECURITY_DASHBOARD_URL: 'https://grafana.bbh.com/d/ad2trcm/s', GRAFANA_2_NAME: 'Grafana prod',
                            GRAFANA_2_DASHBOARD_URL: 'https://grafana-prod.bbh.com/d/adzfc54123/p']]
        influx << [['', '', 'DevSecOps', 'DORA-metrics'], ['https://influx.bbh.com', 'token', 'BBH', 'metrics']]
        grafana << [['Grafana', '', '', 'Grafana 2', '', ''],
                    ['Grafana', 'https://grafana.bbh.com/d/adzfc54123/p', 'https://grafana.bbh.com/d/ad2trcm/s',
                     'Grafana prod', 'https://grafana-prod.bbh.com/d/adzfc54123/p', '']]
    }

    def "notifications of Agile COE go to the delivery address of the environment and are only recorded without it"() {
        expect:
        environment(profiles, variables).getProperty('oneview.agile.delivery-url') == address

        where:
        profiles | variables                                                              || address
        []       | [:]                                                                    || ''
        ['rd']   | [DB_URL: 'jdbc:oracle:thin:@db:1521/ONEVIEW']                          || ''
        []       | [ONEVIEW_AGILE_DELIVERY_URL: 'https://flows.bbh.com/agile?sig=abc']     || 'https://flows.bbh.com/agile?sig=abc'
    }

    def "the local profile loads the sample data on its H2 database unless ONEVIEW_LIQUIBASE_CONTEXTS switches it off"() {
        expect:
        environment(profiles, variables).getProperty('spring.liquibase.contexts') == contexts

        where:
        profiles  | variables                            || contexts
        []        | [:]                                  || 'sample-data'
        ['local'] | [:]                                  || 'sample-data'
        []        | [ONEVIEW_LIQUIBASE_CONTEXTS: 'none'] || 'none'
        ['local'] | [ONEVIEW_LIQUIBASE_CONTEXTS: 'none'] || 'none'
        ['local'] | [ONEVIEW_LIQUIBASE_CONTEXTS: '']     || ''
    }

    def "the #profile profile never loads the sample data, even when ONEVIEW_LIQUIBASE_CONTEXTS asks for it"() {
        expect:
        environment([profile], ORACLE + variables).getProperty('spring.liquibase.contexts') == null

        where:
        profile  | variables
        'rd'     | [:]
        'qc'     | [:]
        'prod'   | [:]
        'rd'     | [ONEVIEW_LIQUIBASE_CONTEXTS: 'sample-data']
        'qc'     | [ONEVIEW_LIQUIBASE_CONTEXTS: 'sample-data']
        'prod'   | [ONEVIEW_LIQUIBASE_CONTEXTS: 'sample-data']
        'oracle' | [ONEVIEW_LIQUIBASE_CONTEXTS: 'sample-data']
    }

    def "the automated tests start the local profile without the sample data unless a spec asks for it"() {
        expect:
        environment([], [:], false).getProperty('spring.liquibase.contexts') == 'none'
        environment([], [ONEVIEW_LIQUIBASE_CONTEXTS: 'sample-data'], false).getProperty('spring.liquibase.contexts') ==
                'none'
        environment([], ['spring.liquibase.contexts': 'sample-data'], false, true)
                .getProperty('spring.liquibase.contexts') == 'sample-data'
    }

    def "the deployment takes the delivery address, which carries the signature of the flow, from an optional Secret"() {
        given:
        def kustomization = new File('../deploy/openshift/oneview/base/kustomization.yaml').readLines()*.trim()
        def deployment = new File('../deploy/openshift/oneview/base/deployment.yaml').readLines()*.trim()
        def secret = deployment.indexOf('name: oneview-agile')

        expect:
        kustomization.contains('- INFLUX_URL=')
        !kustomization.any { it.contains('ONEVIEW_AGILE_DELIVERY_URL') }
        deployment[secret - 1] == '- secretRef:'
        deployment[secret + 1] == 'optional: true'
        new File('../deploy/openshift/README.md').text.contains(
                "oc create secret generic oneview-agile --from-literal=ONEVIEW_AGILE_DELIVERY_URL='<address of the flow>'")
    }

    private static Environment environment(List<String> profiles, Map<String, String> variables,
                                           boolean mainConfigurationOnly = true, boolean asSpecProperties = false) {
        Map<String, Object> defaults = mainConfigurationOnly ? ['spring.config.location': 'classpath:/application.yml']
                : [:]
        def application = new SpringApplicationBuilder(Empty)
                .web(NONE)
                .logStartupInfo(false)
                .properties(defaults + (asSpecProperties ? [:] : variables) as Map<String, Object>)
        if (profiles) {
            application.profiles(profiles as String[])
        }
        def arguments = asSpecProperties ? variables.collect { name, value -> "--$name=$value" as String } : []
        def context = application.run(arguments as String[])
        def environment = context.environment
        context.close()
        environment
    }

    @Configuration(proxyBeanMethods = false)
    static class Empty {
    }
}
