package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion.Draft
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileQuestionSpec extends Specification {

    static final String TOO_LONG = 'is too long: it may take at most '
    static final List<String> LEVELS = ['Never', 'Rarely', 'Sometimes', 'Mostly', 'Always']
    static final AgileCategory DELIVERY = new AgileCategory(1L, 'VD', 'Value Delivery', null, 1, true, 0L)
    static final AgileCategory TEAM = new AgileCategory(2L, 'TE', 'Team Empowerment', null, 2, true, 0L)
    static final List<AgileCategory> CATEGORIES = [DELIVERY, TEAM]
    static final AgileQuestion VALUE = new AgileQuestion(10L, 1L, 'Q10', 'Business value measurement', null,
            'How value is measured.', LEVELS, 'Agree how value is measured', false, 1, true, 0L)
    static final AgileQuestion PRODUCTS = new AgileQuestion(11L, 1L, 'Q11',
            'The team is producing better products than before', 'Better products than before', null, LEVELS,
            'Share the trends', false, 4, true, 2L)
    static final AgileQuestion ESTIMATES = new AgileQuestion(24L, 2L, 'Q24', 'Estimates', null, null, LEVELS, null,
            true, 9, false, 5L)
    static final List<AgileQuestion> EXISTING = [VALUE, PRODUCTS, ESTIMATES]

    def "a new question is trimmed, asked by default, outside the hands of the team by default and put last in its category"() {
        expect:
        AgileQuestion.create(new Draft(1L, ' Q12 ', ' Customer usage ', '  ', ' Who uses it? ',
                LEVELS.collect { " $it ".toString() }, ' Show the usage ', null, null, null), CATEGORIES, EXISTING) ==
                new AgileQuestion(null, 1L, 'Q12', 'Customer usage', null, 'Who uses it?', LEVELS, 'Show the usage',
                        false, 5, true, null)
        AgileQuestion.create(draft(categoryId: 2L), CATEGORIES, EXISTING).position() == 10
        AgileQuestion.create(draft([:]), CATEGORIES, []).position() == 1
    }

    def "a new question says where it goes, whether it is asked and whether it is in the hands of the team"() {
        when:
        def created = AgileQuestion.create(draft(shortTitle: 'Usage', teamControlled: true, position: 2,
                active: false), CATEGORIES, EXISTING)

        then:
        created.shortTitle() == 'Usage'
        created.teamControlled()
        created.position() == 2
        !created.active()
        created.id() == null
        created.version() == null
    }

    def "a question takes a title of 500 bytes, a short title of 200 and texts of 1000"() {
        when:
        def created = AgileQuestion.create(draft(code: 'C' * 20, title: 'T' * 500, shortTitle: 'S' * 200,
                help: 'H' * 1000, levels: ['L' * 1000] * 5, recommendation: 'R' * 1000), CATEGORIES, EXISTING)

        then:
        created.title().length() == 500
        created.levels()*.length() == [1000] * 5
    }

    def "a new question #problem is refused"() {
        when:
        AgileQuestion.create(draft(changes), CATEGORIES, EXISTING)

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == problems

        where:
        problem                          | changes                                  || problems
        'without category'               | [categoryId: null]                       || [new FieldProblem('categoryId', 'choose the category')]
        'of a category that is not there' | [categoryId: 99L]                       || [new FieldProblem('categoryId', 'choose an existing category')]
        'without code'                   | [code: ' ']                              || [new FieldProblem('code', 'enter the code')]
        'with a code too long'           | [code: 'Q' * 21]                         || [new FieldProblem('code', TOO_LONG + '20 bytes')]
        'with a code of two words'       | [code: 'Q 12']                           || [new FieldProblem('code', AgileCategory.CODE_RULE)]
        'without title'                  | [title: null]                            || [new FieldProblem('title', 'enter the title')]
        'with a title too long'          | [title: 'T' * 501]                       || [new FieldProblem('title', TOO_LONG + '500 bytes')]
        'with a short title too long'    | [shortTitle: 'S' * 201]                  || [new FieldProblem('shortTitle', TOO_LONG + '200 bytes')]
        'with a help too long'           | [help: 'H' * 1001]                       || [new FieldProblem('help', TOO_LONG + '1000 bytes')]
        'without level texts'            | [levels: null]                           || [new FieldProblem('levels', AgileQuestion.LEVELS_RULE)]
        'with four level texts'          | [levels: LEVELS.take(4)]                 || [new FieldProblem('levels', AgileQuestion.LEVELS_RULE)]
        'with six level texts'           | [levels: LEVELS + ['Beyond']]            || [new FieldProblem('levels', AgileQuestion.LEVELS_RULE)]
        'with an empty level text'       | [levels: ['Never', ' ', 'Sometimes', null, 'Always']] || [new FieldProblem('levels[1]', 'enter the text of level 1'), new FieldProblem('levels[3]', 'enter the text of level 3')]
        'with a level text too long'     | [levels: LEVELS.take(4) + ['L' * 1001]]  || [new FieldProblem('levels[4]', TOO_LONG + '1000 bytes')]
        'with a recommendation too long' | [recommendation: 'R' * 1001]             || [new FieldProblem('recommendation', TOO_LONG + '1000 bytes')]
        'at position 0'                  | [position: 0]                            || [new FieldProblem('position', 'must be 1 or more')]
    }

    def "everything that is wrong with a question is reported at once, in the order of the form"() {
        when:
        AgileQuestion.create(new Draft(null, null, null, 'S' * 201, null, [], 'R' * 1001, null, -3, null), CATEGORIES,
                EXISTING)

        then:
        def e = thrown(InvalidRequestException)
        e.problems()*.field() == ['categoryId', 'code', 'title', 'shortTitle', 'levels', 'recommendation', 'position']
    }

    def "a code is used by one question of the whole questionnaire, whatever its case"() {
        when:
        AgileQuestion.create(draft(code: code, categoryId: 2L), CATEGORIES, EXISTING)

        then:
        def e = thrown(IllegalStateException)
        e.message == 'Question code Q10 is already used by Business value measurement.'

        where:
        code << ['Q10', 'q10']
    }

    def "a change keeps the id and the version and takes the rest, also another category"() {
        expect:
        PRODUCTS.change(2L, new Draft(2L, ' Q11b ', ' Better products ', null, ' Compared to a year ago. ',
                LEVELS.reverse(), null, true, 3, false), CATEGORIES, EXISTING) ==
                new AgileQuestion(11L, 2L, 'Q11b', 'Better products', null, 'Compared to a year ago.', LEVELS.reverse(),
                        null, true, 3, false, 2L)
    }

    def "a change that does not say them keeps the position, the activity and whose hands the question is in"() {
        expect:
        ESTIMATES.change(5L, new Draft(2L, 'Q24', 'Estimates', null, null, LEVELS, null, null, null, null),
                CATEGORIES, EXISTING) == ESTIMATES
    }

    def "a change is validated like a new question and may not take the code of another one"() {
        when:
        PRODUCTS.change(2L, draft(changes), CATEGORIES, EXISTING)

        then:
        def e = thrown(failure)
        e.message == message

        where:
        changes            || failure                 | message
        [title: ' ']       || InvalidRequestException | 'enter the title'
        [categoryId: 3L]   || InvalidRequestException | 'choose an existing category'
        [code: 'q24']      || IllegalStateException   | 'Question code Q24 is already used by Estimates.'
    }

    def "a question read at #based is not changed"() {
        when:
        PRODUCTS.change(expected, draft([:]), CATEGORIES, EXISTING)

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION

        where:
        based              | expected
        'an older version' | 1L
        'no version'       | null
    }

    def "a question is named by its short title when it has one"() {
        expect:
        VALUE.shortName() == 'Business value measurement'
        PRODUCTS.shortName() == 'Better products than before'
    }

    def "the wording of a department replaces the texts it sets and keeps the common ones for the rest"() {
        given:
        def variant = new QuestionVariant(10L, 3L, title, help, levels, 0L)

        expect:
        VALUE.worded(variant) == new AgileQuestion(10L, 1L, 'Q10', wordedTitle, null, wordedHelp, wordedLevels,
                'Agree how value is measured', false, 1, true, 0L)

        where:
        title         | help        | levels                                     || wordedTitle                  | wordedHelp               | wordedLevels
        null          | null        | null                                       || 'Business value measurement' | 'How value is measured.' | LEVELS
        'Fund value'  | null        | [null] * 5                                 || 'Fund value'                 | 'How value is measured.' | LEVELS
        null          | 'For funds' | [null, 'Hardly', null, null, 'Every time'] || 'Business value measurement' | 'For funds'              | ['Never', 'Hardly', 'Sometimes', 'Mostly', 'Every time']
        ' Fund value ' | '  '       | ['A', 'B', 'C', 'D', 'E']                  || 'Fund value'                 | 'How value is measured.' | ['A', 'B', 'C', 'D', 'E']
    }

    def "questions are put in the order of their position, the older one first when two share a position"() {
        expect:
        [ESTIMATES, PRODUCTS, new AgileQuestion(5L, 1L, 'Q5', 'Early', null, null, LEVELS, null, false, 4, true, 0L),
         VALUE].toSorted(AgileQuestion.BY_POSITION)*.code() == ['Q10', 'Q5', 'Q11', 'Q24']
    }

    private static Draft draft(Map changes) {
        def values = [categoryId: 1L, code: 'Q12', title: 'Customer usage', shortTitle: null, help: null,
                      levels: LEVELS, recommendation: null, teamControlled: null, position: null,
                      active: null] + changes
        new Draft(values.categoryId as Long, values.code as String, values.title as String,
                values.shortTitle as String, values.help as String, values.levels as List<String>,
                values.recommendation as String, values.teamControlled as Boolean, values.position as Integer,
                values.active as Boolean)
    }
}
