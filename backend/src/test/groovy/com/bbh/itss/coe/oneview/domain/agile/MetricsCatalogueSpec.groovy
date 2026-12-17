package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.MetricsSample.CATALOGUE

class MetricsCatalogueSpec extends Specification {

    def "a metric of the catalogue is found by its code, any other code is not found"() {
        expect:
        CATALOGUE.find('M02').get() == new MetricsCatalogue.Entry('M02', 'Lead Time', ['flow', 'qual'])
        CATALOGUE.require('M10').title() == 'Deployment Frequency'
        CATALOGUE.find('m02').empty
        CATALOGUE.find(null).empty

        when:
        CATALOGUE.require('X99')

        then:
        def unknown = thrown(NoSuchElementException)
        unknown.message == 'Metric X99 does not exist'
    }

    def "metrics are named and grouped by the catalogue; a code it does not know keeps its code"() {
        expect:
        CATALOGUE.title('M01') == 'Code Review Time'
        CATALOGUE.title('X99') == 'X99'
        CATALOGUE.perspectiveNames('M01') == ['Quality & Stability', 'Team Efficacy']
        CATALOGUE.perspectiveNames('X99') == []
        new MetricsCatalogue(null, [], [new MetricsCatalogue.Entry('M01', 'Code Review Time', ['gone'])])
                .perspectiveNames('M01') == ['gone']
    }

    def "the order of the catalogue comes first, unknown codes last and by code"() {
        expect:
        ['X99', 'M10', 'A00', 'M01', 'M03'].sort(false, CATALOGUE.order { it }) == ['M01', 'M03', 'M10', 'A00', 'X99']
        CATALOGUE.position('M03') == 2
        CATALOGUE.position('X99') == 4
    }

    def "every perspective counts the metrics of the catalogue that belong to it"() {
        expect:
        CATALOGUE.perspectiveCounts() == [new MetricPerspective('Flow & Speed', 3),
                                          new MetricPerspective('Quality & Stability', 3),
                                          new MetricPerspective('Team Efficacy', 1)]
    }

    def "the summary of a product is the mockup's metricsSummary: rows, lines and groups of the linked metrics"() {
        given:
        def uses = [MetricsSample.cycleTime(), MetricsSample.leadTime(), MetricsSample.reviewTime()]

        when:
        def summary = CATALOGUE.summary(uses)

        then:
        summary.metrics()*.code() == ['M01', 'M02', 'M03']
        summary.linked()*.code() == ['M01', 'M02']
        summary.rows() == [
                ['Quality & Stability, Team Efficacy', 'M01', 'Code Review Time', 'Implemented',
                 'Review board: https://grafana.bbh.com/d/reviews\nhttps://jira.bbh.com/browse/ADX-1', '4.5 h',
                 '2026-12-14'],
                ['Flow & Speed, Quality & Stability', 'M02', 'Lead Time', 'Planned / in progress', '', '', '']]
        summary.lines() == ['Code Review Time - implemented (current: 4.5 h); evidence: Review board, Jira',
                            'Lead Time - planned / in progress']
        summary.groups() == [['Flow & Speed', '0 / 3', '1', 'Cycle Time'],
                             ['Quality & Stability', '1 / 3', '1', 'Code Review Time'],
                             ['Team Efficacy', '1 / 1', '0', 'Code Review Time']]
    }

    def "a product whose metrics are all not implemented has nothing to report"() {
        when:
        def summary = CATALOGUE.summary([MetricsSample.cycleTime()])

        then:
        summary.empty()
        summary.rows() == []
        summary.lines() == []
        summary.groups() == []
        CATALOGUE.summary([]).perspectives() == CATALOGUE.perspectiveCounts()
    }

    def "the catalogue keeps copies of its lists"() {
        given:
        def perspectives = [new MetricsCatalogue.Perspective('flow', 'Flow & Speed')]
        def keys = ['flow']
        def catalogue = new MetricsCatalogue('v3', perspectives, [new MetricsCatalogue.Entry('M03', 'Cycle', keys)])

        when:
        perspectives.clear()
        keys.clear()

        then:
        catalogue.perspectives().size() == 1
        catalogue.metrics()[0].perspectives() == ['flow']
        new MetricsCatalogue(null, null, null).metrics() == []
        new MetricsCatalogue.Entry('M01', 'Code Review Time', null).perspectives() == []
    }
}
