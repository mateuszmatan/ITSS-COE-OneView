package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant.Wording
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class QuestionVariantSpec extends Specification {

    static final String TOO_LONG = 'is too long: it may take at most '
    static final List<String> NO_LEVELS = [null, null, null, null, null]

    def "a department without wording of its own reads the common text everywhere"() {
        when:
        def none = QuestionVariant.none(10L, 3L)

        then:
        none == new QuestionVariant(10L, 3L, null, null, NO_LEVELS, null)
        none.ownTexts() == []
        (0..4).every { none.level(it) == null }
    }

    def "the texts of a wording are trimmed and an empty one means the common text"() {
        expect:
        new QuestionVariant(10L, 3L, ' Fund value ', '  ', [' Hardly ', '', null, ' ', 'Every time'], 2L) ==
                new QuestionVariant(10L, 3L, 'Fund value', null, ['Hardly', null, null, null, 'Every time'], 2L)
    }

    def "the first wording of a department is written without a version"() {
        expect:
        QuestionVariant.none(10L, 3L).change(null, new Wording(' Fund value ', null, null)) ==
                new QuestionVariant(10L, 3L, 'Fund value', null, NO_LEVELS, null)
    }

    def "a change replaces every text and keeps the question, the department and the version"() {
        given:
        def stored = new QuestionVariant(10L, 3L, 'Fund value', 'For funds', ['A', null, null, null, null], 4L)

        expect:
        stored.change(4L, new Wording(null, ' For the funds ', [null, 'B', null, null, ' E '])) ==
                new QuestionVariant(10L, 3L, null, 'For the funds', [null, 'B', null, null, 'E'], 4L)
    }

    def "a wording takes a title of 500 bytes and a help and level texts of 1000"() {
        when:
        def changed = QuestionVariant.none(10L, 3L)
                .change(null, new Wording('T' * 500, 'H' * 1000, ['L' * 1000] * 5))

        then:
        changed.title().length() == 500
        changed.help().length() == 1000
        changed.levels()*.length() == [1000] * 5
    }

    def "a wording #problem is refused"() {
        when:
        QuestionVariant.none(10L, 3L).change(null, new Wording(title, help, levels))

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == problems

        where:
        problem                      | title     | help       | levels                         || problems
        'without any text'           | null      | null       | null                           || [new FieldProblem('texts', QuestionVariant.NO_TEXT)]
        'of blanks only'             | ' '       | ''         | [' ', '', null, null, null]    || [new FieldProblem('texts', QuestionVariant.NO_TEXT)]
        'with four level texts'      | 'Value'   | null       | ['A', 'B', 'C', 'D']           || [new FieldProblem('levels', QuestionVariant.LEVELS_RULE)]
        'with six level texts'       | null      | null       | ['A', 'B', 'C', 'D', 'E', 'F'] || [new FieldProblem('levels', QuestionVariant.LEVELS_RULE)]
        'with no level texts at all' | 'Value'   | null       | []                             || [new FieldProblem('levels', QuestionVariant.LEVELS_RULE)]
        'with a title too long'      | 'T' * 501 | null       | null                           || [new FieldProblem('title', TOO_LONG + '500 bytes')]
        'with a help too long'       | null      | 'H' * 1001 | null                           || [new FieldProblem('help', TOO_LONG + '1000 bytes')]
        'with a level text too long' | null      | null       | [null, null, 'L' * 1001, null, null] || [new FieldProblem('levels[2]', TOO_LONG + '1000 bytes')]
        'too long everywhere'        | 'T' * 501 | 'H' * 1001 | ['L' * 1001, null, null, null, 'L' * 1001] || [new FieldProblem('title', TOO_LONG + '500 bytes'), new FieldProblem('help', TOO_LONG + '1000 bytes'), new FieldProblem('levels[0]', TOO_LONG + '1000 bytes'), new FieldProblem('levels[4]', TOO_LONG + '1000 bytes')]
    }

    def "a wording read at #based is not changed"() {
        when:
        new QuestionVariant(10L, 3L, 'Fund value', null, null, 4L).change(expected, new Wording('Value', null, null))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION

        where:
        based              | expected
        'an older version' | 3L
        'no version'       | null
    }

    def "a first wording sent with a version meets the one somebody removed in between"() {
        when:
        QuestionVariant.none(10L, 3L).change(0L, new Wording('Value', null, null))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
    }

    def "a wording names the texts the department has of its own"() {
        expect:
        new QuestionVariant(10L, 3L, title, help, levels, 0L).ownTexts() == own

        where:
        title   | help   | levels                       || own
        'Value' | null   | null                         || ['title']
        null    | 'Help' | null                         || ['help']
        'Value' | 'Help' | [null, null, 'C', null, 'E'] || ['title', 'help', 'level 2', 'level 4']
        null    | null   | ['A', 'B', 'C', 'D', 'E']    || ['level 0', 'level 1', 'level 2', 'level 3', 'level 4']
    }

    def "a level beyond the texts of a wording has no text of its own"() {
        expect:
        new QuestionVariant(10L, 3L, null, null, ['A', 'B'], 0L).level(1) == 'B'
        new QuestionVariant(10L, 3L, null, null, ['A', 'B'], 0L).level(2) == null
    }
}
