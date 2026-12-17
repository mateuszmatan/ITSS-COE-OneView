package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.agile.AgileCategory.Draft
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileCategorySpec extends Specification {

    static final String TOO_LONG = 'is too long: it may take at most '
    static final AgileCategory DELIVERY = new AgileCategory(1L, 'VD', 'Value Delivery', 'Value comes first.', 1, true, 0L)
    static final AgileCategory TEAM = new AgileCategory(2L, 'TE', 'Team Empowerment', null, 4, false, 3L)
    static final List<AgileCategory> EXISTING = [DELIVERY, TEAM]

    def "a new category is trimmed, asked by default and put after the last one unless it says where it goes"() {
        expect:
        AgileCategory.create(new Draft(' RK ', ' Risk ', '  ', null, null), EXISTING) ==
                new AgileCategory(null, 'RK', 'Risk', null, 5, true, null)
        AgileCategory.create(new Draft('RK', 'Risk', ' Known risks. ', 2, false), EXISTING) ==
                new AgileCategory(null, 'RK', 'Risk', 'Known risks.', 2, false, null)
        AgileCategory.create(new Draft('RK', 'Risk', null, null, null), []).position() == 1
    }

    def "a category takes a code of 20 bytes, a name of 200 and a description of 2000"() {
        when:
        def created = AgileCategory.create(new Draft('C' * 20, 'N' * 200, 'D' * 2000, 1, true), EXISTING)

        then:
        created.code().length() == 20
        created.name().length() == 200
        created.description().length() == 2000
    }

    def "a new category #problem is refused"() {
        when:
        AgileCategory.create(draft, EXISTING)

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == problems

        where:
        problem                    | draft                                            || problems
        'without code'             | new Draft(' ', 'Risk', null, null, null)         || [new FieldProblem('code', 'enter the code')]
        'with a code too long'     | new Draft('C' * 21, 'Risk', null, null, null)    || [new FieldProblem('code', TOO_LONG + '20 bytes')]
        'with a code of two words' | new Draft('R K', 'Risk', null, null, null)       || [new FieldProblem('code', AgileCategory.CODE_RULE)]
        'with a code that starts with a dash' | new Draft('-RK', 'Risk', null, null, null) || [new FieldProblem('code', AgileCategory.CODE_RULE)]
        'without name'             | new Draft('RK', null, null, null, null)          || [new FieldProblem('name', 'enter the name')]
        'with a name too long'     | new Draft('RK', 'N' * 201, null, null, null)     || [new FieldProblem('name', TOO_LONG + '200 bytes')]
        'with a description too long' | new Draft('RK', 'Risk', 'D' * 2001, null, null) || [new FieldProblem('description', TOO_LONG + '2000 bytes')]
        'at position 0'            | new Draft('RK', 'Risk', null, 0, null)           || [new FieldProblem('position', 'must be 1 or more')]
        'without anything'         | new Draft(null, null, null, -1, null)            || [new FieldProblem('code', 'enter the code'), new FieldProblem('name', 'enter the name'), new FieldProblem('position', 'must be 1 or more')]
    }

    def "the code #code is accepted"() {
        expect:
        AgileCategory.create(new Draft(code, 'Risk', null, null, null), EXISTING).code() == code

        where:
        code << ['RK', 'rk', '9', 'R.K', 'R_K', 'R-K', 'Q10']
    }

    def "a code is used once, whatever its case"() {
        when:
        AgileCategory.create(new Draft(code, 'Risk', null, null, null), EXISTING)

        then:
        def e = thrown(IllegalStateException)
        e.message == 'Category code VD is already used by Value Delivery.'

        where:
        code << ['VD', 'vd', ' Vd ']
    }

    def "a change keeps the id and the version and takes the rest, the position and the activity only when given"() {
        expect:
        TEAM.change(3L, new Draft(' TM ', ' Teams ', ' Who decides. ', 2, true), EXISTING) ==
                new AgileCategory(2L, 'TM', 'Teams', 'Who decides.', 2, true, 3L)
        TEAM.change(3L, new Draft('TE', 'Team Empowerment', null, null, null), EXISTING) == TEAM
        TEAM.change(3L, new Draft('te', 'Team Empowerment', null, null, null), EXISTING).code() == 'te'
    }

    def "a change is validated like a new category and may not take the code of another one"() {
        when:
        TEAM.change(3L, draft, EXISTING)

        then:
        def e = thrown(failure)
        e.message == message

        where:
        draft                                             || failure                 | message
        new Draft(null, 'Teams', null, null, null)        || InvalidRequestException | 'enter the code'
        new Draft('TE', 'Teams', null, 0, null)           || InvalidRequestException | 'must be 1 or more'
        new Draft('vd', 'Teams', null, null, null)        || IllegalStateException   | 'Category code VD is already used by Value Delivery.'
    }

    def "a category read at #based is not changed"() {
        when:
        new AgileCategory(2L, 'TE', 'Team Empowerment', null, 4, false, stored)
                .change(expected, new Draft('TE', 'Teams', null, null, null), EXISTING)

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION

        where:
        based              | stored | expected
        'an older version' | 3L     | 2L
        'no version'       | 3L     | null
    }

    def "categories are put in the order of their position, the older one first when two share a position"() {
        expect:
        [new AgileCategory(7L, 'C', 'C', null, 2, true, 0L), new AgileCategory(3L, 'B', 'B', null, 2, true, 0L),
         new AgileCategory(null, 'N', 'N', null, 2, true, null), new AgileCategory(9L, 'A', 'A', null, 1, true, 0L)]
                .toSorted(AgileCategory.BY_POSITION)*.code() == ['A', 'B', 'C', 'N']
    }
}
