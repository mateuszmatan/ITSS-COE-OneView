package com.bbh.itss.coe.oneview.domain.qa

import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_30
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_7

class QualityPanelAddressSpec extends Specification {

    static final String DASHBOARD = 'https://grafana.bbh.com/d/qm-quality/quality-management'

    def "a panel is embedded from the single-panel address of its dashboard, for the application and the period"() {
        expect:
        QualityPanelAddress.embed(DASHBOARD, 12, 'apollo_id', 'APP-0042', DAYS_30) ==
                'https://grafana.bbh.com/d-solo/qm-quality/quality-management' +
                '?panelId=12&var-apollo_id=APP-0042&from=now-30d&to=now&theme=light'
    }

    def "the period of the page is the period of the panel: #range"() {
        expect:
        QualityPanelAddress.embed(DASHBOARD, 3, 'apollo_id', 'APP-1', range)
                .endsWith("?panelId=3&var-apollo_id=APP-1&from=now-${code}&to=now&theme=light")

        where:
        range << QualityRange.values().toList()
        code = range.code()
    }

    def "the dashboard #situation keeps #kept"() {
        expect:
        QualityPanelAddress.embed(dashboard, 5, 'apollo_id', 'APP-1', DAYS_7) == embedded

        where:
        situation                        | kept                  | dashboard                                                      || embedded
        'with a query'                   | 'its query'           | 'https://grafana.bbh.com/d/qm/quality?orgId=2&var-env=prod'    || 'https://grafana.bbh.com/d-solo/qm/quality?orgId=2&var-env=prod&panelId=5&var-apollo_id=APP-1&from=now-7d&to=now&theme=light'
        'under a path of the server'     | 'that path'           | 'https://tools.bbh.com/grafana/d/qm/quality'                   || 'https://tools.bbh.com/grafana/d-solo/qm/quality?panelId=5&var-apollo_id=APP-1&from=now-7d&to=now&theme=light'
        'without a name after its id'    | 'its id'              | 'http://grafana.test/d/qm'                                     || 'http://grafana.test/d-solo/qm?panelId=5&var-apollo_id=APP-1&from=now-7d&to=now&theme=light'
        'with an empty query'            | 'nothing of it'       | 'https://grafana.bbh.com/d/qm/quality?'                        || 'https://grafana.bbh.com/d-solo/qm/quality?panelId=5&var-apollo_id=APP-1&from=now-7d&to=now&theme=light'
        'with a fragment'                | 'no fragment'         | 'https://grafana.bbh.com/d/qm/quality?orgId=2#top'             || 'https://grafana.bbh.com/d-solo/qm/quality?orgId=2&panelId=5&var-apollo_id=APP-1&from=now-7d&to=now&theme=light'
        'with a second /d/ in its name'  | 'the later one'       | 'https://grafana.bbh.com/d/qm/a/d/b'                           || 'https://grafana.bbh.com/d-solo/qm/a/d/b?panelId=5&var-apollo_id=APP-1&from=now-7d&to=now&theme=light'
        'on a port'                      | 'the port'            | 'http://grafana.test:3000/d/qm/quality?orgId=1'                || 'http://grafana.test:3000/d-solo/qm/quality?orgId=1&panelId=5&var-apollo_id=APP-1&from=now-7d&to=now&theme=light'
    }

    def "what the page sets replaces the same parameter of the dashboard address"() {
        expect:
        QualityPanelAddress.embed('https://grafana.bbh.com/d/qm/quality?orgId=2&from=now-6h&to=now-1h&panelId=99' +
                '&theme=dark&var-apollo_id=OTHER&viewPanel=4', 5, 'apollo_id', 'APP-1', DAYS_30) ==
                'https://grafana.bbh.com/d-solo/qm/quality?orgId=2&viewPanel=4' +
                '&panelId=5&var-apollo_id=APP-1&from=now-30d&to=now&theme=light'
    }

    def "an application without an Apollo ID gets the panel without the variable and keeps one the address sets"() {
        expect:
        QualityPanelAddress.embed(DASHBOARD, 12, 'apollo_id', null, DAYS_30) ==
                'https://grafana.bbh.com/d-solo/qm-quality/quality-management?panelId=12&from=now-30d&to=now&theme=light'
        QualityPanelAddress.embed(DASHBOARD + '?var-apollo_id=FIXED', 12, 'apollo_id', null, DAYS_30) ==
                'https://grafana.bbh.com/d-solo/qm-quality/quality-management' +
                '?var-apollo_id=FIXED&panelId=12&from=now-30d&to=now&theme=light'
    }

    def "the Apollo ID goes to the variable the dashboard names"() {
        expect:
        QualityPanelAddress.embed(DASHBOARD, 12, 'application', 'APM:ledger_1.2', DAYS_30) ==
                'https://grafana.bbh.com/d-solo/qm-quality/quality-management' +
                '?panelId=12&var-application=APM:ledger_1.2&from=now-30d&to=now&theme=light'
    }

    def "a value that would break the address is written encoded"() {
        expect:
        QualityPanelAddress.embed(DASHBOARD, 12, 'apollo id', 'A&B=C d/é', DAYS_30) ==
                'https://grafana.bbh.com/d-solo/qm-quality/quality-management' +
                '?panelId=12&var-apollo%20id=A%26B%3DC%20d%2F%C3%A9&from=now-30d&to=now&theme=light'
    }

    def "no panel is embedded #situation"() {
        expect:
        QualityPanelAddress.embed(dashboard, panelId, 'apollo_id', 'APP-1', DAYS_30) == null

        where:
        situation                                      | dashboard                                         | panelId
        'for a chart without a panel id'               | DASHBOARD                                         | null
        'while no dashboard applies'                   | null                                              | 12
        'from an address without a /d/ segment'        | 'https://grafana.bbh.com/dashboards/qm'           | 12
        'from an address that is only a server'        | 'https://grafana.bbh.com'                         | 12
        'from a single-panel address'                  | 'https://grafana.bbh.com/d-solo/qm/quality'       | 12
        'from a server that is only called d'          | 'https://d/qm/quality'                            | 12
        'from an address with /d/ only in its query'   | 'https://grafana.bbh.com/goto?next=/d/qm/quality' | 12
        'from an address that ends in /d'              | 'https://grafana.bbh.com/d'                       | 12
    }

    def "the whole dashboard opens for the application and the period, with or without a panel"() {
        expect:
        QualityPanelAddress.dashboard(DASHBOARD, 'apollo_id', 'APP-0042', DAYS_30) ==
                DASHBOARD + '?var-apollo_id=APP-0042&from=now-30d&to=now'
        QualityPanelAddress.dashboard(DASHBOARD + '?orgId=2&from=now-6h#panel', 'apollo_id', null, DAYS_7) ==
                DASHBOARD + '?orgId=2&from=now-7d&to=now'
        QualityPanelAddress.dashboard('https://grafana.bbh.com/dashboards/qm', 'apollo_id', 'APP-1', DAYS_7) ==
                'https://grafana.bbh.com/dashboards/qm?var-apollo_id=APP-1&from=now-7d&to=now'
        QualityPanelAddress.dashboard(null, 'apollo_id', 'APP-1', DAYS_7) == null
    }
}
