package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

class QuestionnaireSpec extends Specification {

    static final List<String> LEVELS = ['Never', 'Rarely', 'Sometimes', 'Mostly', 'Always']
    static final AgileCategory DELIVERY = new AgileCategory(1L, 'VD', 'Value Delivery', null, 2, true, 0L)
    static final AgileCategory TEAM = new AgileCategory(2L, 'TE', 'Team Empowerment', null, 1, true, 0L)
    static final AgileCategory RETIRED = new AgileCategory(3L, 'OLD', 'Retired', null, 3, false, 0L)
    static final AgileCategory EMPTY = new AgileCategory(4L, 'NEW', 'Not filled yet', null, 4, true, 0L)
    static final AgileQuestion VALUE = question(10L, 1L, 'Q10', 'Business value measurement', 2, true)
    static final AgileQuestion PRODUCTS = question(11L, 1L, 'Q11', 'Better products than before', 1, true)
    static final AgileQuestion USAGE = question(12L, 1L, 'Q12', 'Customer usage', 3, false)
    static final AgileQuestion ESTIMATES = question(24L, 2L, 'Q24', 'Estimates', 1, true)
    static final AgileQuestion LEGACY = question(30L, 3L, 'Q30', 'Legacy', 1, true)
    static final AgileQuestion ORPHAN = question(40L, 9L, 'Q40', 'Of no category', 1, true)

    def "the questionnaire puts the categories and the questions of each in the order of their position"() {
        when:
        def questionnaire = Questionnaire.of([RETIRED, EMPTY, DELIVERY, TEAM], [USAGE, LEGACY, VALUE, ESTIMATES,
                                                                               PRODUCTS])

        then:
        questionnaire.categories()*.category()*.code() == ['TE', 'VD', 'OLD', 'NEW']
        questionnaire.categories().collect { it.questions()*.code() } == [['Q24'], ['Q11', 'Q10', 'Q12'], ['Q30'], []]
        questionnaire.questions()*.code() == ['Q24', 'Q11', 'Q10', 'Q12', 'Q30']
    }

    def "two categories at the same position stand in the order they were added"() {
        given:
        def twin = new AgileCategory(7L, 'TW', 'Twin', null, 1, true, 0L)

        expect:
        Questionnaire.of([twin, DELIVERY, TEAM], []).categories()*.category()*.code() == ['TE', 'TW', 'VD']
    }

    def "a question of a category that is not there is left out"() {
        expect:
        Questionnaire.of([DELIVERY], [ORPHAN, VALUE]).questions() == [VALUE]
    }

    def "what is asked leaves out the inactive categories with all their questions and the inactive questions"() {
        when:
        def asked = Questionnaire.of([RETIRED, EMPTY, DELIVERY, TEAM], [USAGE, LEGACY, VALUE, ESTIMATES, PRODUCTS])
                .active()

        then:
        asked.categories()*.category()*.code() == ['TE', 'VD', 'NEW']
        asked.categories().collect { it.questions()*.code() } == [['Q24'], ['Q11', 'Q10'], []]
    }

    def "a department reads its own wording text by text and the common text for the rest"() {
        given:
        def questionnaire = Questionnaire.of([DELIVERY, TEAM], [VALUE, PRODUCTS, ESTIMATES])
        def variants = [new QuestionVariant(10L, 3L, 'Fund value', null, [null, 'Hardly', null, null, null], 0L),
                        new QuestionVariant(24L, 3L, null, 'In story points.', null, 1L),
                        new QuestionVariant(11L, 4L, 'Of another department', 'Not ours', ['A', 'B', 'C', 'D', 'E'],
                                0L)]

        when:
        def worded = questionnaire.forDepartment(3L, variants)

        then:
        worded.categories()*.category() == questionnaire.categories()*.category()
        worded.questions()*.code() == ['Q24', 'Q11', 'Q10']
        worded.questions()*.title() == ['Estimates', 'Better products than before', 'Fund value']
        worded.questions()*.help() == ['In story points.', 'Common help of Q11', 'Common help of Q10']
        worded.questions()*.levels() == [LEVELS, LEVELS, ['Never', 'Hardly', 'Sometimes', 'Mostly', 'Always']]
        worded.questions()[1] == PRODUCTS
    }

    def "the wording changes nothing but the title, the help and the level texts"() {
        given:
        def variant = new QuestionVariant(10L, 3L, 'Fund value', 'For funds', ['A', 'B', 'C', 'D', 'E'], 6L)

        when:
        def worded = Questionnaire.of([DELIVERY], [VALUE]).forDepartment(3L, [variant]).questions().first()

        then:
        worded == new AgileQuestion(10L, 1L, 'Q10', 'Fund value', 'Short Q10', 'For funds', ['A', 'B', 'C', 'D', 'E'],
                'Advice of Q10', true, 2, true, 0L)
    }

    def "a department without wording and a questionnaire without department read the common text"() {
        given:
        def questionnaire = Questionnaire.of([DELIVERY, TEAM], [VALUE, PRODUCTS, ESTIMATES])
        def variants = [new QuestionVariant(10L, 3L, 'Fund value', null, null, 0L)]

        expect:
        questionnaire.forDepartment(departmentId, variants) == questionnaire

        where:
        departmentId << [4L, null]
    }

    def "the questionnaire does not follow later changes of the lists it was built from"() {
        given:
        def categories = [DELIVERY]
        def questions = [VALUE]

        when:
        def questionnaire = Questionnaire.of(categories, questions)
        questions << PRODUCTS
        categories << TEAM

        then:
        questionnaire.questions() == [VALUE]
        questionnaire.categories().size() == 1
    }

    def "the categories and the questions of a questionnaire are not changed from outside"() {
        given:
        def questionnaire = Questionnaire.of([DELIVERY], [VALUE])

        when:
        change(questionnaire)

        then:
        thrown(UnsupportedOperationException)

        where:
        change << [{ Questionnaire it -> it.categories().clear() },
                   { Questionnaire it -> it.categories().first().questions().clear() }]
    }

    private static AgileQuestion question(long id, long categoryId, String code, String title, int position,
                                          boolean active) {
        new AgileQuestion(id, categoryId, code, title, "Short $code", "Common help of $code", LEVELS,
                "Advice of $code", true, position, active, 0L)
    }
}
