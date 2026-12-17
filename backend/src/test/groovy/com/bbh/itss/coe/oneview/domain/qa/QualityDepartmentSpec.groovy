package com.bbh.itss.coe.oneview.domain.qa

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class QualityDepartmentSpec extends Specification {

    def "a business service belongs to no line of business until one is set"() {
        expect:
        QualityDepartment.none(3L) == new QualityDepartment(3L, null, null)
    }

    def "the line of business is kept trimmed, a blank one as none, at the version it was read at"() {
        expect:
        QualityDepartment.none(3L).change(null, ' Investor Services ') == new QualityDepartment(3L, 'Investor Services', null)
        new QualityDepartment(3L, 'Investor Services', 2L).change(2L, '  ') == new QualityDepartment(3L, null, 2L)
        new QualityDepartment(3L, 'Investor Services', 2L).change(2L, null) == new QualityDepartment(3L, null, 2L)
        new QualityDepartment(3L, null, 0L).change(0L, 'L' * 200).lineOfBusiness().length() == 200
    }

    def "a line of business longer than 200 bytes is refused"() {
        when:
        QualityDepartment.none(3L).change(null, 'L' * 201)

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == [new FieldProblem('lineOfBusiness', 'is too long: it may take at most 200 bytes')]
    }

    def "a line of business read at #based is not changed"() {
        when:
        new QualityDepartment(3L, 'Markets', stored).change(expected, 'Custody')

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
