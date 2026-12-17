package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.assessment
import static com.bbh.itss.coe.oneview.domain.agile.DashboardSample.snapshot

class CategoryAverageSpec extends Specification {

    static final AgileCategory DELIVERY = new AgileCategory(10L, 'VD', 'Value Delivery', null, 1, true, 0L)
    static final AgileCategory TEAM = new AgileCategory(20L, 'TE', 'Team Empowerment', null, 3, true, 0L)
    static final AgileCategory OLD = new AgileCategory(30L, 'OL', 'Old category', null, 2, false, 0L)
    static final AgileCategory TECHNICAL = new AgileCategory(40L, 'TX', 'Technical Excellence', null, 3, true, 0L)

    def "each active category by position gets the mean of the snapshots that have a value for it"() {
        given:
        def standings = [standing(1L, [10L: 2.5d, 20L: 1.0d, 30L: 4.0d]),
                         standing(2L, [10L: 1.5d, 20L: null, 30L: 4.0d]),
                         standing(3L, [10L: 2.0d]),
                         new ProductStanding(4L, [], null, Participation.NONE, AssessmentStatus.NOT_STARTED, null,
                                 null, null)]

        when:
        def averages = CategoryAverage.of([TECHNICAL, TEAM, OLD, DELIVERY], standings)

        then:
        averages*.category() == [DELIVERY, TEAM, TECHNICAL]
        averages*.average() == [2.0d, 1.0d, null]
        averages*.comparison() == [null, null, null]
    }

    def "on the department dashboard the comparison is the mean of the products compared with"() {
        given:
        def department = [standing(1L, [10L: 3.0d, 20L: 2.0d])]
        def bbh = department + [standing(2L, [10L: 1.0d, 20L: 1.0d]), standing(3L, [10L: 2.0d])]

        when:
        def averages = CategoryAverage.of([DELIVERY, TEAM], department, bbh)

        then:
        averages*.average() == [3.0d, 2.0d]
        averages*.comparison() == [2.0d, 1.5d]
        CategoryAverage.of([DELIVERY], [], bbh)*.average() == [null]
        CategoryAverage.of([DELIVERY], [], [])*.comparison() == [null]
    }

    private static ProductStanding standing(long productId, Map<Long, Double> categories) {
        def rated = assessment(id: productId, productId: productId, stage: COMPLETED,
                snapshot: snapshot(2d, categories))
        new ProductStanding(productId, [rated], rated, Participation.NONE, AssessmentStatus.COMPLETED, rated, null,
                null)
    }
}
