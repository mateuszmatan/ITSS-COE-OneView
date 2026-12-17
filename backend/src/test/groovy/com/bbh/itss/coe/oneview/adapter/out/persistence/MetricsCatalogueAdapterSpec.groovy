package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.agile.MetricPerspective
import com.bbh.itss.coe.oneview.domain.agile.MetricsCatalogue
import spock.lang.Specification

class MetricsCatalogueAdapterSpec extends Specification {

    def adapter = new MetricsCatalogueAdapter()

    def "the catalogue of the classpath has its 33 metrics in six perspectives"() {
        when:
        def catalogue = adapter.catalogue()

        then:
        catalogue.metrics().size() == 33
        catalogue.metrics()*.code() == (1..33).collect { String.format('M%02d', it) }
        catalogue.perspectives()*.key() == ['flow', 'pred', 'qual', 'val', 'team', 'learn']
        catalogue.perspectiveCounts() == [new MetricPerspective('Flow & Speed', 8),
                                          new MetricPerspective('Predictability', 7),
                                          new MetricPerspective('Quality & Stability', 7),
                                          new MetricPerspective('Value & Customer', 8),
                                          new MetricPerspective('Team Efficacy', 12),
                                          new MetricPerspective('Learning & Improvement', 6)]
        catalogue.title('M01') == 'Code Review Time'
        catalogue.title('M02') == 'Defect resolution time'
        catalogue.perspectiveNames('M01') == ['Quality & Stability', 'Team Efficacy', 'Learning & Improvement']
        catalogue.source() != null
    }

    def "the content is the resource byte for byte and cannot be changed from outside"() {
        given:
        byte[] resource = getClass().classLoader.getResourceAsStream(MetricsCatalogueAdapter.RESOURCE).bytes

        when:
        def content = adapter.content()
        content[0] = (byte) 0

        then:
        adapter.content() == resource
    }

    def "a catalogue without names, titles or a source falls back to the keys and codes"() {
        given:
        def adapter = new MetricsCatalogueAdapter('''{"perspectives": [{"key": "flow"}],
                "metrics": [{"code": "M01", "perspectives": ["flow"]}, {"code": "M02", "title": "Lead Time"}]}'''
                .getBytes('UTF-8'))

        when:
        def catalogue = adapter.catalogue()

        then:
        catalogue == new MetricsCatalogue(null, [new MetricsCatalogue.Perspective('flow', 'flow')],
                [new MetricsCatalogue.Entry('M01', 'M01', ['flow']), new MetricsCatalogue.Entry('M02', 'Lead Time', [])])
    }

    def "an unknown code is not in the catalogue"() {
        when:
        adapter.catalogue().require('X99')

        then:
        def missing = thrown(NoSuchElementException)
        missing.message == 'Metric X99 does not exist'
    }
}
