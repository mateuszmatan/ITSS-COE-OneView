package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Shared
import spock.lang.Specification

import java.math.RoundingMode

class MaturityScoreSpec extends Specification {

    static final double PRECISION = 1e-9d
    static final List<String> LEVELS = AdxSample.LEVEL_TEXTS
    static final AgileCategory DELIVERY = new AgileCategory(1L, 'VD', 'Value Delivery', null, 1, true, 0L)
    static final AgileCategory TEAM = new AgileCategory(2L, 'TE', 'Team Empowerment', null, 2, true, 0L)
    static final AgileCategory RETIRED = new AgileCategory(3L, 'OLD', 'Retired practices', null, 3, false, 0L)
    static final AgileQuestion VALUE = question(10L, 1L, 'Q10', 1, true)
    static final AgileQuestion USAGE = question(11L, 1L, 'Q11', 2, true)
    static final AgileQuestion DROPPED = question(12L, 1L, 'Q12', 3, false)
    static final AgileQuestion ESTIMATES = question(20L, 2L, 'Q20', 1, true)
    static final AgileQuestion LEGACY = question(30L, 3L, 'Q30', 1, true)
    static final Questionnaire SMALL = Questionnaire.of([TEAM, RETIRED, DELIVERY],
            [ESTIMATES, LEGACY, DROPPED, USAGE, VALUE])

    @Shared
    Questionnaire adx = AdxSample.questionnaire()
    @Shared
    List<ScoredResponse> sampled = AdxSample.responses(adx)
    @Shared
    MaturityScore score = MaturityScore.of(adx, sampled)

    def "the ADX sample of the mockup is 21 responses that answer all 38 questions and add up to its counts"() {
        expect:
        sampled.size() == 21
        sampled.every { it.answers()*.questionId() == adx.questions()*.id() }
        score.responses() == 21
        score.questions()*.question()*.code() == adx.questions()*.code()
        score.questions()*.counts() == AdxSample.sample().counts
        score.questions().every { it.answers() == 21 }
    }

    def "the counts of a question are spread over the responses level by level, seven places further for every question"() {
        expect: 'Q10 with the counts 0, 7, 1, 6, 1 and 6 starts at the first response'
        answers('Q10') == [1] * 7 + [2] + [3] * 6 + [4] + [null] * 6

        and: 'Q11 with the counts 2, 2, 7, 4, 0 and 6 starts seven places further'
        answers('Q11') == [2] * 4 + [3] * 4 + [null] * 6 + [0] * 2 + [1] * 2 + [2] * 3

        and: 'Q13, the fourth question, starts 21 places further, which is the first response again'
        answers('Q13') == [1] * 7 + [2] * 3 + [3] * 3 + [4] * 5 + [null] * 3
    }

    def "the three comments of the sample land on the responses the mockup puts them on"() {
        expect:
        sampled.findIndexValues { !it.comments().empty } == [6L, 16L, 20L]
        sampled[6].comments() == [new ResponseComment(5L, '45. too little QA capacity to cover more by automation tests.')]
        sampled[16].comments()*.categoryId() == [1L]
        sampled[20].comments() == [new ResponseComment(4L, '39. test env issue')]
    }

    def "the ADX sample scores Value Delivery 2.21, Continuous Improvements 1.79 and the satisfaction 3.52"() {
        expect:
        MaturityScale.score(category('VD').average()) == '2.21'
        MaturityScale.score(category('CI').average()) == '1.79'
        MaturityScale.score(score.satisfaction()) == '3.52'

        and: 'as numbers of two decimals'
        MaturityScale.rounded(category('VD').average()) == 2.21d
        MaturityScale.rounded(category('CI').average()) == 1.79d
        MaturityScale.rounded(score.satisfaction()) == 3.52d

        and: 'to the last digit the workbook of the mockup shows'
        category('VD').average() == 2.2111111111111112d
        category('CI').average() == 1.790731424148607d
        score.satisfaction() == 3.5238095238095237d
    }

    def "the three validated figures are the ones worked out by hand from the sample"() {
        expect: 'Value Delivery: its six questions average 31/15, 28/15, 26/11, 42/18, 34/17 and 29/11'
        near(category('VD').average(), (31 / 15 + 28 / 15 + 26 / 11 + 42 / 18 + 34 / 17 + 29 / 11) / 6)

        and: 'Continuous Improvements: its four questions average 38/17, 39/19, 21/14 and 22/16'
        near(category('CI').average(), (38 / 17 + 39 / 19 + 21 / 14 + 22 / 16) / 4)

        and: 'satisfaction: the 21 answers add up to 74'
        (AdxSample.sample().happiness as List<Integer>).sum() == 74
        near(score.satisfaction(), 74 / 21)
    }

    def "the overall maturity of the ADX sample is 2.23, the mean of its six category averages"() {
        given: 'by hand: the weighted mean of the levels per question, the mean of the questions per category'
        def counts = AdxSample.sample().counts as List<List<Integer>>
        def questionAverages = counts.collect { (it[1] + 2 * it[2] + 3 * it[3] + 4 * it[4]) / it[0..4].sum() }
        def sizes = adx.categories()*.questions()*.size()
        def categoryAverages = []
        sizes.inject(0) { int from, int size ->
            categoryAverages << questionAverages[from..<(from + size)].sum() / size
            from + size
        }

        expect:
        sizes == [6, 4, 9, 9, 6, 4]
        categoryAverages.collect { it.setScale(2, RoundingMode.HALF_UP).toPlainString() } ==
                ['2.21', '2.55', '2.54', '2.22', '2.09', '1.79']
        near(score.overall(), categoryAverages.sum() / 6)

        and:
        score.overall() == 2.2335172308039524d
        MaturityScale.score(score.overall()) == '2.23'
        score.overallLabel() == 'Defined'
        score.lowestCategory() == category('CI').average()
        score.highestCategory() == category('AR').average()
        MaturityScale.score(score.highestCategory()) == '2.55'
    }

    def "the ADX sample scores #name at #average, #label, with #unknown of the answers being 'I don't know'"() {
        given:
        def scored = category(code)

        expect:
        scored.category().name() == name
        scored.questions().size() == questions
        MaturityScale.score(scored.average()) == average
        scored.label() == label
        MaturityScale.share(scored.unknownShare()) == unknown

        where:
        code | name                                      | questions || average | label          | unknown
        'VD' | 'Value Delivery'                          | 6         || '2.21'  | 'Defined'      | '31%'
        'AR' | 'Adaptability & Responsiveness to Change' | 4         || '2.55'  | 'Defined'      | '7%'
        'TE' | 'Team Empowerment'                        | 9         || '2.54'  | 'Defined'      | '15%'
        'OL' | 'Organizational & Leadership Support'     | 9         || '2.22'  | 'Defined'      | '22%'
        'TX' | 'Technical Excellence'                    | 6         || '2.09'  | 'Defined'      | '21%'
        'CI' | 'Continuous Improvements'                 | 4         || '1.79'  | 'Just started' | '21%'
    }

    def "the question #code of the ADX sample averages #average, is #label and unknown to #unknown"() {
        given:
        def scored = score.questions().find { it.question().code() == code }

        expect:
        MaturityScale.score(scored.average()) == average
        scored.label() == label
        MaturityScale.share(scored.unknownShare()) == unknown

        where:
        code  || average | label          | unknown
        'Q10' || '2.07'  | 'Defined'      | '29%'
        'Q15' || '2.64'  | 'Maturing'     | '48%'
        'Q17' || '2.19'  | 'Defined'      | '0%'
        'Q25' || '1.29'  | 'Just started' | '33%'
        'Q26' || '3.65'  | 'Seasoned'     | '5%'
        'Q35' || '3.14'  | 'Maturing'     | '67%'
        'Q52' || '1.38'  | 'Just started' | '24%'
    }

    def "the satisfaction of the ADX sample is spread over the values 1 to 5"() {
        expect:
        score.satisfactionDistribution() == [0, 5, 4, 8, 4]
        score.satisfactionAnswers() == 21
    }

    def "the support the ADX team asks for is counted per topic, the most named first"() {
        expect:
        score.supportTopics().collect { [it.name(), it.count()] } == [
                ['No/Not sure', 8], ['Requirements gathering and refinement', 5], ['Knowledge sharing (product)', 3],
                ['Testing', 3], ['Team building/integration', 2], ['Agile knowledge', 2],
                ['Product ownership & planning', 2], ['Data quality / environment', 1]]
        score.supportTopics()*.share() == [8, 5, 3, 3, 2, 2, 2, 1].collect { it / 21d }
        score.supportTopics()[0].texts() == []
        score.supportTopics()[3].texts() == ['Testing Business requirements gathering', 'manual testing',
                                             (AdxSample.sample().support as List<String>).last()]
                .sort(false, String.CASE_INSENSITIVE_ORDER)
        score.supportTopics()[1].texts().size() == 5

        and: 'the answers that ask for something are kept as they were given, in the order of their text'
        score.supportTexts().size() == 13
        score.supportTexts() == score.supportTexts().sort(false, String.CASE_INSENSITIVE_ORDER)
        score.supportTexts().contains('Missing requirements in stories. Better understanding business logic from BA side')
        !score.supportTexts().contains("I don't see any need for support.")
    }

    def "the comments of the ADX sample are listed with the category they were given for, in the order of the categories"() {
        expect:
        score.comments() == [
                new ScoredComment('Value Delivery',
                        'I am a new joiner, so far the project seems to be well coordinated and planned.'),
                new ScoredComment('Organizational & Leadership Support', '39. test env issue'),
                new ScoredComment('Technical Excellence', '45. too little QA capacity to cover more by automation tests.')]
    }

    def "the 38 questions of the ADX sample are spread over the five maturity labels, a fifth of the answers is 'I don't know'"() {
        expect:
        score.distribution() == [new LabelCount(0, 'Non-existent', 0), new LabelCount(1, 'Just started', 4),
                                 new LabelCount(2, 'Defined', 25), new LabelCount(3, 'Maturing', 8),
                                 new LabelCount(4, 'Seasoned', 1)]
        score.unknown().answers() == 160
        score.unknown().total() == 38 * 21
        score.unknown().share() == 160 / 798d
    }

    def "without responses nothing is scored"() {
        when:
        def empty = MaturityScore.of(adx, [])

        then:
        empty.responses() == 0
        empty.questions().size() == 38
        empty.questions().every { it.counts() == [0] * 6 && it.average() == null && it.label() == null }
        empty.questions().every { it.unknownShare() == 0d && it.answers() == 0 }
        empty.categories().every { it.average() == null && it.label() == null && it.unknownShare() == 0d }
        empty.overall() == null
        empty.overallLabel() == null
        empty.lowestCategory() == null
        empty.highestCategory() == null
        empty.satisfaction() == null
        empty.satisfactionDistribution() == [0] * 5
        empty.satisfactionAnswers() == 0
        empty.supportTopics() == []
        empty.supportTexts() == []
        empty.comments() == []
        empty.distribution()*.questions() == [0] * 5
        empty.unknown() == new UnknownAnswers(0, 0, 0d)
    }

    def "a questionnaire without questions scores nothing either"() {
        when:
        def empty = MaturityScore.of(Questionnaire.of([DELIVERY], []), [response(4, 'No', [10L: 3])])

        then:
        empty.responses() == 1
        empty.questions() == []
        empty.categories()*.average() == [null]
        empty.categories()*.unknownShare() == [0d]
        empty.overall() == null
        empty.satisfaction() == 4d
        empty.unknown() == new UnknownAnswers(0, 0, 0d)
    }

    def "an answer of 'I don't know' counts for the unknown share and not for the average"() {
        when:
        def scored = MaturityScore.of(SMALL, [response(5, null, [10L: 4, 11L: null, 20L: 0]),
                                              response(4, null, [10L: null, 11L: null, 20L: 1]),
                                              response(3, null, [10L: null, 20L: 1]),
                                              response(2, null, [10L: 2, 20L: 4])])

        then: 'the question average is the mean of the known answers, the unknown share is of all answers to it'
        scored.questions()*.question() == [VALUE, USAGE, ESTIMATES]
        scored.questions()*.counts() == [[0, 0, 1, 0, 1, 2], [0, 0, 0, 0, 0, 2], [1, 2, 0, 0, 1, 0]]
        scored.questions()*.average() == [3d, null, 1.5d]
        scored.questions()*.label() == ['Maturing', null, 'Just started']
        scored.questions()*.unknownShare() == [0.5d, 1d, 0d]

        and: 'the category average is the mean of its questions that have one, the unknown share the mean of all'
        scored.categories()*.category() == [DELIVERY, TEAM]
        scored.categories()*.average() == [3d, 1.5d]
        scored.categories()*.label() == ['Maturing', 'Just started']
        scored.categories()*.unknownShare() == [0.75d, 0d]

        and: 'the overall maturity is the mean of the categories and takes the label of a category'
        scored.overall() == 2.25d
        scored.overallLabel() == 'Defined'
        scored.lowestCategory() == 1.5d
        scored.highestCategory() == 3d
        scored.distribution()*.questions() == [0, 1, 0, 1, 0]
        scored.unknown() == new UnknownAnswers(4, 10, 0.4d)
    }

    def "a question and a category that are not asked any more are left out with their answers"() {
        when:
        def scored = MaturityScore.of(SMALL, [response(4, null, [10L: 2, 12L: 4, 30L: 4, 99L: 4]),
                                              response(4, null, [10L: 4, 12L: null, 30L: null])])

        then:
        scored.categories()*.category() == [DELIVERY, TEAM]
        scored.questions()*.question() == [VALUE, USAGE, ESTIMATES]
        scored.questions()*.counts() == [[0, 0, 1, 0, 1, 0], [0] * 6, [0] * 6]
        scored.overall() == 3d
        scored.unknown() == new UnknownAnswers(0, 2, 0d)
    }

    def "an answer that is no level from 0 to 4 is not counted"() {
        when:
        def scored = MaturityScore.of(SMALL, [response(4, null, [10L: 5, 11L: -1, 20L: 4])])

        then:
        scored.questions()*.counts() == [[0] * 6, [0] * 6, [0, 0, 0, 0, 1, 0]]
        scored.overall() == 4d
        scored.overallLabel() == 'Seasoned'
    }

    def "a satisfaction that is missing or not from 1 to 5 is left out"() {
        when:
        def scored = MaturityScore.of(SMALL, [response(5, null, [:]), response(null, null, [:]),
                                              response(0, null, [:]), response(6, null, [:]),
                                              response(2, null, [:]), response(2, null, [:])])

        then:
        scored.responses() == 6
        scored.satisfaction() == 3d
        scored.satisfactionDistribution() == [0, 2, 0, 0, 1]
        scored.satisfactionAnswers() == 3
    }

    def "topics named equally often stay in the order they were first named, each with its share of the respondents and its texts in the order of the text"() {
        when:
        def scored = MaturityScore.of(SMALL, [response(3, ' Better coffee ', [:]),
                                              response(3, 'Roadmap and testing', [:]),
                                              response(3, 'no', [:]),
                                              response(3, 'More testing', [:]),
                                              response(3, null, [:]),
                                              response(3, 'Our vision', [:])])

        then:
        scored.supportTopics().collect { [it.name(), it.count(), it.share()] } == [
                ['Testing', 2, 2 / 6d], ['Product ownership & planning', 2, 2 / 6d], ['No/Not sure', 2, 2 / 6d],
                ['Other', 1, 1 / 6d]]
        scored.supportTopics()*.texts() == [['More testing', 'Roadmap and testing'],
                                            ['Our vision', 'Roadmap and testing'], [], ['Better coffee']]
        scored.supportTexts() == ['Better coffee', 'More testing', 'Our vision', 'Roadmap and testing']
    }

    def "comments are listed per category in the order of their text, never respondent by respondent, trimmed and without the empty ones"() {
        given:
        def first = new ScoredResponse(3, null, [], [new ResponseComment(2L, ' Zero trust in estimates. '),
                                                     new ResponseComment(1L, 'Value is not measured.')])
        def second = new ScoredResponse(3, null, [], [new ResponseComment(1L, '   '),
                                                      new ResponseComment(3L, 'We miss the old practices.'),
                                                      new ResponseComment(2L, 'fine.'),
                                                      new ResponseComment(1L, null)])
        def third = new ScoredResponse(3, null, [], [new ResponseComment(2L, 'Above all, fine.'),
                                                     new ResponseComment(1L, 'Many handovers.')])

        expect:
        MaturityScore.of(SMALL, [first, second, third]).comments() == [
                new ScoredComment('Value Delivery', 'Many handovers.'),
                new ScoredComment('Value Delivery', 'Value is not measured.'),
                new ScoredComment('Team Empowerment', 'Above all, fine.'),
                new ScoredComment('Team Empowerment', 'fine.'),
                new ScoredComment('Team Empowerment', 'Zero trust in estimates.'),
                new ScoredComment('General', 'We miss the old practices.')]
        MaturityScore.of(SMALL, [third, second, first]).comments() ==
                MaturityScore.of(SMALL, [first, second, third]).comments()
    }

    def "the lists of a score cannot be changed"() {
        when:
        change(score)

        then:
        thrown(UnsupportedOperationException)

        where:
        change << [{ it.categories().clear() }, { it.satisfactionDistribution().clear() },
                   { it.supportTopics().clear() }, { it.supportTexts().clear() }, { it.comments().clear() },
                   { it.distribution().clear() }, { it.categories()[0].questions().clear() },
                   { it.questions()[0].counts().clear() }, { it.supportTopics()[1].texts().clear() }]
    }

    private CategoryScore category(String code) {
        score.categories().find { it.category().code() == code }
    }

    private List<Integer> answers(String code) {
        def id = adx.questions().find { it.code() == code }.id()
        sampled.collect { response -> response.answers().find { it.questionId() == id }.level() }
    }

    private static boolean near(Double value, BigDecimal byHand) {
        Math.abs(value - byHand.doubleValue()) < PRECISION
    }

    private static ScoredResponse response(Integer satisfaction, String supportNeeds, Map<Long, Integer> answers) {
        new ScoredResponse(satisfaction, supportNeeds,
                answers.collect { new ResponseAnswer(it.key, it.value) }, [])
    }

    private static AgileQuestion question(long id, long categoryId, String code, int position, boolean active) {
        new AgileQuestion(id, categoryId, code, "Question $code", null, null, LEVELS, null, true, position, active, 0L)
    }
}
