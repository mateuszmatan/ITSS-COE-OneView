package com.bbh.itss.coe.oneview.domain.qa

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.AUTOMATION_COVERAGE
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.CODE_QUALITY
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.OPEN_DEFECTS
import static com.bbh.itss.coe.oneview.domain.qa.QualityChart.TEST_EXECUTION_TRENDS
import static com.bbh.itss.coe.oneview.domain.qa.QualityProfile.DASHBOARD_URL_MESSAGE
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_30
import static com.bbh.itss.coe.oneview.domain.qa.QualityRange.DAYS_90
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class QualityGrafanaSpec extends Specification {

    static final String DEFAULT = 'https://grafana.bbh.com/d/qm/quality'
    static final String OF_LEDGER = 'https://grafana.bbh.com/d/ledger/ledger-quality'
    static final String OF_DEFECTS = 'https://grafana.bbh.com/d/defects/defects?orgId=3'

    def "until Grafana is set up no chart has a panel, there is no dashboard and nothing was saved"() {
        expect:
        QualityGrafana.NONE.dashboardUrl() == null
        QualityGrafana.NONE.variable() == null
        QualityGrafana.NONE.version() == null
        QualityGrafana.NONE.panels() == QualityChart.values().collect { QualityPanelMapping.unmapped(it) }
        QualityGrafana.NONE.mappedPanels() == []
    }

    def "the settings always list the fourteen charts in their order, whatever is stored"() {
        when:
        def grafana = new QualityGrafana(" $DEFAULT ", ' app ', [new QualityPanelMapping(OPEN_DEFECTS, 7, null),
                                                                new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, OF_LEDGER)], 4L)

        then:
        grafana.dashboardUrl() == DEFAULT
        grafana.variable() == 'app'
        grafana.panels()*.chart() == QualityChart.values().toList()
        grafana.panels().findAll { it.mapped() } == [new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, OF_LEDGER),
                                                     new QualityPanelMapping(OPEN_DEFECTS, 7, null)]
        grafana.mappedPanels()*.chart() == [TEST_EXECUTION_TRENDS, OPEN_DEFECTS]
    }

    def "a chart without a panel keeps no dashboard of its own"() {
        expect:
        new QualityPanelMapping(CODE_QUALITY, null, OF_LEDGER) == QualityPanelMapping.unmapped(CODE_QUALITY)
        new QualityPanelMapping(CODE_QUALITY, 4, " $OF_LEDGER ").dashboardUrl() == OF_LEDGER
        new QualityPanelMapping(CODE_QUALITY, 4, '  ').dashboardUrl() == null
    }

    def "the Apollo ID goes to the variable apollo_id unless the settings name another"() {
        expect:
        QualityGrafana.NONE.effectiveVariable() == 'apollo_id'
        new QualityGrafana(null, ' ', [], null).effectiveVariable() == 'apollo_id'
        new QualityGrafana(null, 'application', [], null).effectiveVariable() == 'application'
    }

    def "a change sets the dashboard and the variable, maps the charts it names and leaves the others as they are"() {
        given:
        def stored = new QualityGrafana(DEFAULT, null, [new QualityPanelMapping(OPEN_DEFECTS, 7, null),
                                                        new QualityPanelMapping(CODE_QUALITY, 9, OF_DEFECTS)], 4L)

        when:
        def next = stored.change(4L, OF_LEDGER, ' application ', [
                new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, null),
                new QualityPanelMapping(CODE_QUALITY, null, null),
                new QualityPanelMapping(AUTOMATION_COVERAGE, 5, OF_DEFECTS)])

        then:
        next.dashboardUrl() == OF_LEDGER
        next.variable() == 'application'
        next.version() == 4L
        next.mappedPanels() == [new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, null),
                                new QualityPanelMapping(AUTOMATION_COVERAGE, 5, OF_DEFECTS),
                                new QualityPanelMapping(OPEN_DEFECTS, 7, null)]
        next.panels().size() == 14
    }

    def "a change without panels keeps every panel, and one without dashboard or variable clears them"() {
        given:
        def stored = new QualityGrafana(DEFAULT, 'application', [new QualityPanelMapping(OPEN_DEFECTS, 7, null)], 0L)

        expect:
        stored.change(0L, null, ' ', panels) == new QualityGrafana(null, null,
                [new QualityPanelMapping(OPEN_DEFECTS, 7, null)], 0L)

        where:
        panels << [null, []]
    }

    def "settings that are #problem are refused against their field"() {
        when:
        QualityGrafana.NONE.change(null, dashboardUrl, variable, panels)

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == problems

        where:
        problem                          | dashboardUrl      | variable       | panels                                                  || problems
        'linked to no web address'       | 'grafana/d/qm'    | null           | []                                                      || [new FieldProblem('dashboardUrl', DASHBOARD_URL_MESSAGE)]
        'linked with a space'            | "$DEFAULT now"    | null           | []                                                      || [new FieldProblem('dashboardUrl', DASHBOARD_URL_MESSAGE)]
        'linked too long'                | DEFAULT + 'q' * 1000 | null        | []                                                      || [new FieldProblem('dashboardUrl', 'is too long: it may take at most 1000 bytes')]
        'naming a variable with a space' | null              | 'apollo id'    | []                                                      || [new FieldProblem('variable', QualityGrafana.VARIABLE_RULE)]
        'naming a variable with a dash'  | null              | 'var-apollo'   | []                                                      || [new FieldProblem('variable', QualityGrafana.VARIABLE_RULE)]
        'naming a too long variable'     | null              | 'v' * 101      | []                                                      || [new FieldProblem('variable', 'is too long: it may take at most 100 bytes')]
        'mapping a panel below 1'        | null              | null           | [new QualityPanelMapping(OPEN_DEFECTS, 0, null)]        || [new FieldProblem('panels[0].panelId', 'must be 1 or more')]
        'mapping a negative panel'       | null              | null           | [new QualityPanelMapping(OPEN_DEFECTS, -3, null)]       || [new FieldProblem('panels[0].panelId', 'must be 1 or more')]
        'mapping to no web address'      | null              | null           | [new QualityPanelMapping(OPEN_DEFECTS, 3, 'd/qm')]      || [new FieldProblem('panels[0].dashboardUrl', DASHBOARD_URL_MESSAGE)]
        'naming no chart'                | null              | null           | [new QualityPanelMapping(null, 3, null), null]          || [new FieldProblem('panels[0].chart', 'choose the chart'),
                                                                                                                                         new FieldProblem('panels[1].chart', 'choose the chart')]
        'naming a chart twice'           | null              | null           | [new QualityPanelMapping(OPEN_DEFECTS, 3, null),
                                                                                 new QualityPanelMapping(OPEN_DEFECTS, 4, null)]         || [new FieldProblem('panels[1].chart', 'is listed more than once')]
        'wrong in several places'        | 'ftp://grafana'   | 'a b'          | [new QualityPanelMapping(OPEN_DEFECTS, 3, null),
                                                                                 new QualityPanelMapping(CODE_QUALITY, 0, 'x')]          || [new FieldProblem('dashboardUrl', DASHBOARD_URL_MESSAGE),
                                                                                                                                         new FieldProblem('variable', QualityGrafana.VARIABLE_RULE),
                                                                                                                                         new FieldProblem('panels[1].panelId', 'must be 1 or more'),
                                                                                                                                         new FieldProblem('panels[1].dashboardUrl', DASHBOARD_URL_MESSAGE)]
    }

    def "settings read at #based are not changed"() {
        when:
        new QualityGrafana(DEFAULT, null, [], stored).change(expected, DEFAULT, null, [])

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION

        where:
        based                             | stored | expected
        'an older version'                | 3L     | 2L
        'no version once they are saved'  | 3L     | null
        'a version before the first save' | null   | 0L
    }

    def "an application gets the fourteen panels, each from the dashboard that applies to it"() {
        given:
        def grafana = new QualityGrafana(DEFAULT, 'application', [new QualityPanelMapping(TEST_EXECUTION_TRENDS, 2, null),
                                                                  new QualityPanelMapping(OPEN_DEFECTS, 7, OF_DEFECTS)], 1L)

        when:
        def panels = grafana.panelsOf(null, 'APP-0042', DAYS_90)

        then:
        panels*.chart() == QualityChart.values().toList()
        panels[0] == new QualityPanel(TEST_EXECUTION_TRENDS,
                'https://grafana.bbh.com/d-solo/qm/quality?panelId=2&var-application=APP-0042&from=now-90d&to=now&theme=light',
                'https://grafana.bbh.com/d/qm/quality?var-application=APP-0042&from=now-90d&to=now')
        panels.find { it.chart() == OPEN_DEFECTS } == new QualityPanel(OPEN_DEFECTS,
                'https://grafana.bbh.com/d-solo/defects/defects?orgId=3&panelId=7&var-application=APP-0042&from=now-90d&to=now&theme=light',
                'https://grafana.bbh.com/d/defects/defects?orgId=3&var-application=APP-0042&from=now-90d&to=now')
        panels.find { it.chart() == CODE_QUALITY } == new QualityPanel(CODE_QUALITY, null,
                'https://grafana.bbh.com/d/qm/quality?var-application=APP-0042&from=now-90d&to=now')
        panels.count { it.embedUrl() != null } == 2
    }

    def "the dashboard of a chart is its own, then the application's, then the default: #situation"() {
        given:
        def grafana = new QualityGrafana(byDefault, null, [new QualityPanelMapping(OPEN_DEFECTS, 7, ofPanel)], 1L)

        when:
        def panel = grafana.panelsOf(ofApplication, 'APP-1', DAYS_30).find { it.chart() == OPEN_DEFECTS }

        then:
        panel.embedUrl() == embedded
        panel.dashboardUrl() == opened

        where:
        situation                      | ofPanel    | ofApplication | byDefault || embedded                                                                                                  | opened
        'all three are set'            | OF_DEFECTS | OF_LEDGER     | DEFAULT   || 'https://grafana.bbh.com/d-solo/defects/defects?orgId=3&panelId=7&var-apollo_id=APP-1&from=now-30d&to=now&theme=light' | 'https://grafana.bbh.com/d/defects/defects?orgId=3&var-apollo_id=APP-1&from=now-30d&to=now'
        'the panel has none'           | null       | OF_LEDGER     | DEFAULT   || 'https://grafana.bbh.com/d-solo/ledger/ledger-quality?panelId=7&var-apollo_id=APP-1&from=now-30d&to=now&theme=light'    | 'https://grafana.bbh.com/d/ledger/ledger-quality?var-apollo_id=APP-1&from=now-30d&to=now'
        'only the default is set'      | null       | null          | DEFAULT   || 'https://grafana.bbh.com/d-solo/qm/quality?panelId=7&var-apollo_id=APP-1&from=now-30d&to=now&theme=light'              | 'https://grafana.bbh.com/d/qm/quality?var-apollo_id=APP-1&from=now-30d&to=now'
        'only the application has one' | null       | OF_LEDGER     | null      || 'https://grafana.bbh.com/d-solo/ledger/ledger-quality?panelId=7&var-apollo_id=APP-1&from=now-30d&to=now&theme=light'    | 'https://grafana.bbh.com/d/ledger/ledger-quality?var-apollo_id=APP-1&from=now-30d&to=now'
        'none is set'                  | null       | null          | null      || null                                                                                                      | null
    }

    def "without an Apollo ID the variable is left out, and a chart without panel or on a dashboard that is no /d/ address is not embedded"() {
        given:
        def grafana = new QualityGrafana('https://grafana.bbh.com/dashboards/qm', null,
                [new QualityPanelMapping(OPEN_DEFECTS, 7, null), new QualityPanelMapping(CODE_QUALITY, 8, DEFAULT)], 1L)

        when:
        def panels = grafana.panelsOf(null, null, DAYS_30)

        then:
        panels.find { it.chart() == OPEN_DEFECTS } == new QualityPanel(OPEN_DEFECTS, null,
                'https://grafana.bbh.com/dashboards/qm?from=now-30d&to=now')
        panels.find { it.chart() == CODE_QUALITY }.embedUrl() ==
                'https://grafana.bbh.com/d-solo/qm/quality?panelId=8&from=now-30d&to=now&theme=light'
        panels.find { it.chart() == AUTOMATION_COVERAGE }.embedUrl() == null
    }
}
