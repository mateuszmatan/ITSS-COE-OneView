package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import java.time.LocalDate

class MetricsSummarySpec extends Specification {

    def "only metrics that are planned or implemented are listed in the reports"() {
        given:
        def summary = ReportSample.METRICS

        expect:
        !summary.empty()
        summary.linked()*.code() == ['M01', 'M02']
        summary.rows() == [
                ['Quality', 'M01', 'Code Review Time', 'Implemented',
                 'Review board: https://grafana.bbh.com/d/reviews\nhttps://jira.bbh.com/browse/ADX-1', '4.5 h',
                 '2026-12-14'],
                ['Flow & Speed, Quality', 'M02', 'Lead Time', 'Planned / in progress', '', '', '']]
        summary.lines() == ['Code Review Time - implemented (current: 4.5 h); evidence: Review board, Jira',
                            'Lead Time - planned / in progress']
    }

    def "each perspective counts its implemented and planned metrics and names those with evidence"() {
        expect:
        ReportSample.METRICS.groups() == [['Flow & Speed', '0 / 3', '1', '-'],
                                          ['Quality', '1 / 2', '1', 'Code Review Time']]
    }

    def "a product without linked metrics has no groups"() {
        given:
        def summary = new MetricsSummary([new MetricPerspective('Quality', 2)],
                [new ImplementedMetric('M03', 'Cycle Time', ['Quality'], MetricStatus.NONE, [], null, null, null)])

        expect:
        summary.empty()
        summary.groups() == []
        summary.rows() == []
        MetricsSummary.NONE.empty()
        new MetricsSummary(null, null).metrics() == []
    }

    def "the current value is the last measurement with its unit and without trailing zeros"() {
        expect:
        new ImplementedMetric('M01', 'Deployments', [], MetricStatus.IMPLEMENTED, [], unit, LocalDate.parse('2026-12-01'),
                value).current() == current

        where:
        value                    | unit      || current
        new BigDecimal('12.0000') | ' / week' || '12 / week'
        new BigDecimal('0.2500') | '%'       || '0.25 %'
        new BigDecimal('100')    | null      || '100'
        null                     | 'h'       || null
    }

    def "a link of evidence is named by its label or else by the tool it points to: #url"() {
        expect:
        new MetricEvidence(null, url).type() == type
        new MetricEvidence(null, url).named() == type
        new MetricEvidence(' Board ', url).named() == 'Board'
        new MetricEvidence(' Board ', url).described() == 'Board: ' + url.trim()

        where:
        url                                                        || type
        'https://app.powerbi.com/groups/me/reports/1'              || 'Power BI'
        'https://grafana.bbh.com/d/abc'                            || 'Grafana'
        'https://monitor.bbh.com/d-solo/abc'                       || 'Grafana'
        'https://sonar.bbh.com/dashboard?id=adx'                   || 'SonarQube'
        'https://jenkins.bbh.com/job/adx'                          || 'Jenkins'
        'https://confluence.bbh.com/display/ADX'                   || 'Confluence'
        'https://bbh.atlassian.net/wiki/spaces/ADX'                || 'Confluence'
        'https://jira.bbh.com/browse/ADX-1'                        || 'Jira'
        'https://tracker.bbh.com/secure/RapidView.jspa'            || 'Jira'
        'https://forms.office.com/r/abc'                           || 'Forms'
        'https://bbh.sharepoint.com/:x:/r/sites/adx/scores.xlsx'   || 'Excel'
        'https://bbh.sharepoint.com/:p:/r/sites/adx/deck'          || 'PowerPoint'
        'https://bbh-my.sharepoint.com/personal/brief.docx'        || 'Word'
        'https://bbh.sharepoint.com/sites/adx'                     || 'SharePoint'
        'https://onedrive.live.com/edit?id=1'                      || 'SharePoint'
        ' https://example.com/metrics '                            || 'Link'
    }

    def "a link without a label is described by its address"() {
        expect:
        new MetricEvidence('  ', 'https://example.com').described() == 'https://example.com'
        new MetricEvidence(null, null).url() == ''
    }
}
