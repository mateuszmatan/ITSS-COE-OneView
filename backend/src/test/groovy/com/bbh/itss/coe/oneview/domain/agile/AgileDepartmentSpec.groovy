package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileDepartmentSpec extends Specification {

    def "a department belongs to no pillar until one is set"() {
        expect:
        AgileDepartment.none(3L) == new AgileDepartment(3L, null, null)
    }

    def "the pillar is kept trimmed, a blank one as none, at the version it was read at"() {
        expect:
        AgileDepartment.none(3L).change(null, ' IT Shared Services ') == new AgileDepartment(3L, 'IT Shared Services', null)
        new AgileDepartment(3L, 'IT Shared Services', 2L).change(2L, '  ') == new AgileDepartment(3L, null, 2L)
        new AgileDepartment(3L, 'IT Shared Services', 2L).change(2L, null) == new AgileDepartment(3L, null, 2L)
        new AgileDepartment(3L, null, 0L).change(0L, 'P' * 200).pillar().length() == 200
    }

    def "a pillar longer than 200 bytes is refused"() {
        when:
        AgileDepartment.none(3L).change(null, 'P' * 201)

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == [new FieldProblem('pillar', 'is too long: it may take at most 200 bytes')]
    }

    def "a pillar read at #based is not changed"() {
        when:
        new AgileDepartment(3L, 'Other', stored).change(expected, 'Corporate Technology')

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION

        where:
        based                          | stored | expected
        'an older version'             | 3L     | 2L
        'no version once it is saved'  | 3L     | null
        'a version before it is saved' | null   | 0L
    }
}
