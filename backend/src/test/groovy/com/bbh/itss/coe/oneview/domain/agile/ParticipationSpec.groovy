package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

class ParticipationSpec extends Specification {

    def "#responded of #invited invited people is a participation rate of #rate%"() {
        expect:
        new Participation(invited, responded).rate() == rate

        where:
        invited | responded || rate
        0       | 0         || null
        3       | 2         || 66.7d
        3       | 1         || 33.3d
        8       | 1         || 12.5d
        10      | 7         || 70.0d
        6       | 6         || 100.0d
    }

    def "the share is a fraction and zero without invited people"() {
        expect:
        new Participation(4, 1).share() == 0.25d
        Participation.NONE.share() == 0d
        Participation.NONE == new Participation(0, 0)
    }

    def "the threshold is reached when #responded of #invited is at least #threshold%, counted without rounding"() {
        given:
        def participation = new Participation(invited, responded)

        expect:
        participation.reached(threshold) == reached
        participation.needed(threshold) == needed

        where:
        invited | responded | threshold || reached | needed
        10      | 7         | 70        || true    | 0
        10      | 6         | 70        || false   | 1
        10      | 0         | 70        || false   | 7
        3       | 2         | 70        || false   | 1
        3       | 2         | 66        || true    | 0
        3       | 2         | 67        || false   | 1
        7       | 5         | 70        || true    | 0
        7       | 4         | 70        || false   | 1
        20      | 13        | 70        || false   | 1
        20      | 14        | 70        || true    | 0
        1       | 1         | 100       || true    | 0
        2       | 1         | 100       || false   | 1
        10      | 10        | 70        || true    | 0
        0       | 0         | 1         || false   | 0
        0       | 0         | 70        || false   | 0
    }

    def "large numbers of people do not overflow the threshold arithmetic"() {
        given:
        def participation = new Participation(Integer.MAX_VALUE, Integer.MAX_VALUE - 1)

        expect:
        participation.reached(99)
        !participation.reached(100)
        participation.needed(100) == 1
    }
}
