package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

class RecordedScoreSpec extends Specification {

    def live = ReportSample.score()

    def "a score without a snapshot stays the live score"() {
        expect:
        live.recorded(null).is(live)
    }

    def "the snapshot decides the responses, the averages and the labels of a closed assessment"() {
        given:
        def valueDelivery = live.categories()[0].category().id()
        def improvements = live.categories()[5].category().id()
        def snapshot = new AssessmentSnapshot(19, 2.4d, 3.25d,
                [new CategorySnapshot(valueDelivery, 3.1d, 0.05d), new CategorySnapshot(improvements, 0.5d, 0.4d)])

        when:
        def recorded = live.recorded(snapshot)

        then:
        recorded.responses() == 19
        recorded.overall() == 2.4d
        recorded.overallLabel() == 'Defined'
        recorded.satisfaction() == 3.25d
        recorded.categories()[0].average() == 3.1d
        recorded.categories()[0].label() == 'Maturing'
        recorded.categories()[0].unknownShare() == 0.05d
        recorded.categories()[5].average() == 0.5d
        recorded.categories()[5].label() == 'Non-existent'
        recorded.lowestCategory() == 0.5d
        recorded.highestCategory() == 3.1d

        and: 'categories the snapshot does not hold and the details of the answers stay live'
        recorded.categories()[1] == live.categories()[1]
        recorded.categories()*.questions() == live.categories()*.questions()
        recorded.supportTopics() == live.supportTopics()
        recorded.comments() == live.comments()
        recorded.distribution() == live.distribution()
        recorded.satisfactionDistribution() == live.satisfactionDistribution()
    }

    def "a snapshot taken from the live score gives the live score rounded to two decimals"() {
        when:
        def recorded = live.recorded(AssessmentSnapshot.of(live))

        then:
        recorded.responses() == live.responses()
        MaturityScale.score(recorded.overall()) == MaturityScale.score(live.overall())
        recorded.categories()*.label() == live.categories()*.label()
        recorded.categories().collect { MaturityScale.score(it.average()) } ==
                live.categories().collect { MaturityScale.score(it.average()) }
    }
}
