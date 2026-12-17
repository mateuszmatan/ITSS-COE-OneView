package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.agile.MaturityAnalysis.Challenge
import spock.lang.Shared
import spock.lang.Specification

class MaturityAnalysisSpec extends Specification {

    static final String DEFINED = 'The team is applying well-defined agile processes and is consistently delivering ' +
            'value. The primary focus is to start measuring proper things and building a continuous improvement ' +
            'culture to increase maturity.'
    static final String NON_EXISTENT = "The team doesn't have agile-related knowledge or hasn't even started and " +
            'needs training to align all team members. Recommendation: basic trainings to build understanding of ' +
            'agile process and practices and start applying them.'
    static final String VALUE_DELIVERY_ADVICE = 'As there is lack of knowledge about value delivery tracking, meet ' +
            'with Product Management to learn about customer satisfaction trends and business value measurement.'
    static final List<AgileCategory> CATEGORIES = [category(1L, 'PL', 'Planning'), category(2L, 'DL', 'Delivery'),
                                                   category(3L, 'LD', 'Leadership')]
    static final List<AgileQuestion> QUESTIONS = [
            question(101L, 1L, 'Sprint planning', null, 'Plan together', true),
            question(102L, 1L, 'Roadmap is known and shared by everybody in the team', 'Roadmap', 'Share the roadmap',
                    false),
            question(103L, 1L, 'Capacity', null, null, false),
            question(201L, 2L, 'Releases', null, 'Release more often', true),
            question(202L, 2L, 'Testing', null, 'Automate the regression tests', true),
            question(203L, 2L, 'Monitoring', null, null, true),
            question(301L, 3L, 'Vision', null, 'Explain the vision', false),
            question(302L, 3L, 'Budget', null, 'Fund the teams, not the projects', false)]
    static final Questionnaire SQUAD = Questionnaire.of(CATEGORIES, QUESTIONS)
    static final List<List<Integer>> ANSWERS = [[1, 1, 2, null], [3, 3, 3, 3], [1, 1, 1, 1], [2, 2, 3, 3],
                                                [4, 4, 4, null], [1, 1, null, null], [1, 2, 2, 3],
                                                [null, null, null, null]]

    @Shared
    MaturityAnalysis adx = MaturityAnalysis.of(MaturityScore.of(AdxSample.questionnaire(), AdxSample.responses()))

    def "the ADX sample is at the level Defined, described with its averages and the categories people know little about"() {
        expect:
        adx.level() == AgileReference.level(2)
        adx.level().label() == 'Defined'
        adx.overview() == 'General level of the team\'s maturity is "Defined" (average 2.23 of 4; category ' +
                "averages 1.79-2.55). $DEFINED Some education or at least better communication with stakeholders " +
                'is required, as the share of "I don\'t know" answers is higher than expected in: Value Delivery ' +
                '(31%), Organizational & Leadership Support (22%), Technical Excellence (21%), Continuous ' +
                'Improvements (21%).'
    }

    def "the satisfaction and the support the ADX team asks for are put in a sentence each"() {
        expect:
        adx.satisfaction() == 'Average satisfaction with the current way of working is 3.52/5. 24% of respondents ' +
                'are dissatisfied (1-2/5) and 19% are strongly satisfied (5/5). There is moderate space for ' +
                'improvements.'
        adx.support() == 'Team members point out that they could use support mainly with: requirements gathering ' +
                'and refinement (24%), knowledge sharing (product) (14%), testing (14%), team building/integration ' +
                '(10%).'
    }

    def "the strengths of the ADX team are its best category and its three best questions that people know about"() {
        expect:
        adx.strengths() == 'The team is most mature in the "Adaptability & Responsiveness to Change" category ' +
                '(2.55). The strongest areas are: Work progress synchronization (3.65), Estimates (3.25), ' +
                'Communication outside the team (3.20).'
        adx.strengthList() == ['Work progress synchronization', 'Estimates', 'Communication outside the team']
    }

    def "the questions a quarter or more of the ADX team does not know about are named, the most unknown first"() {
        expect:
        adx.uncertainty() == 'High uncertainty ("I don\'t know" >= 25%) in: Promoting team behavior (67%), ' +
                'Customer usage (48%), Earliest Value (48%), Work in progress limits (33%), NFR approach (33%) - ' +
                'good to align knowledge within the team.'
    }

    def "a question or category is uncertain from a quarter of answers I don't know"() {
        expect:
        MaturityAnalysis.uncertain(0.25d)
        MaturityAnalysis.uncertain(1.0d)
        !MaturityAnalysis.uncertain(0.249d)
        MaturityAnalysis.UNCERTAIN_PERCENT == 25.0d
    }

    def "the low hanging fruits of the ADX team are its two weakest questions in its own hands, and value delivery"() {
        expect:
        adx.lowHanging() == [
                "Introduce and respect WIP limits to build a 'stop starting, start finishing' approach (Work in " +
                        'progress limits: 1.29).',
                'Protect capacity for experiments, spikes and prototypes (Space for experiments: 1.38).',
                VALUE_DELIVERY_ADVICE]
    }

    def "the highest needs of the ADX team are its lowest category and its four weakest questions outside its hands"() {
        expect:
        adx.highestNeeds() == [
                'The lowest category is "Continuous Improvements" (1.79).',
                'Increment review (1.50) - Engage stakeholders in regular increment reviews to get actionable ' +
                        'feedback.',
                'Product vision (1.58) - Facilitate a product vision and roadmap session with Product ' +
                        'Owners/Managers.',
                'Team decisiveness (1.69) - Clarify which delivery decisions the team can make without escalation.',
                'Self-organization boundaries (1.82) - Co-create decision-making boundaries with leaders (e.g. ' +
                        'delegation board).']
    }

    def "the gaps of the ADX team are its three weakest questions, the recommendations those of its seven weakest"() {
        expect:
        adx.gapList() == ['Work in progress limits (1.29)', 'Space for experiments (1.38)', 'Increment review (1.50)']
        adx.recommendations() == [
                "Introduce and respect WIP limits to build a 'stop starting, start finishing' approach",
                'Protect capacity for experiments, spikes and prototypes',
                'Engage stakeholders in regular increment reviews to get actionable feedback',
                'Facilitate a product vision and roadmap session with Product Owners/Managers',
                'Define non-functional requirements in parallel with functional ones',
                'Clarify which delivery decisions the team can make without escalation',
                'Make technical debt visible and reserve capacity to reduce it']
    }

    def "leadership is asked for the five weakest questions outside the hands of the ADX team that are not maturing yet"() {
        expect:
        adx.leadershipAsks() == [
                'Support: engage stakeholders in regular increment reviews to get actionable feedback',
                'Support: facilitate a product vision and roadmap session with Product Owners/Managers',
                'Support: clarify which delivery decisions the team can make without escalation',
                'Support: co-create decision-making boundaries with leaders (e.g. delegation board)',
                'Support: address workload peaks and overtime together with leadership']
    }

    def "the challenges of the ADX team are its three lowest categories with their two weakest questions"() {
        expect:
        adx.challenges() == [
                new Challenge('Continuous Improvements', 'Category average 1.79 (Just started). Weakest areas: ' +
                        'Space for experiments (1.38), Increment review (1.50). ~21% of answers were "I don\'t know".'),
                new Challenge('Technical Excellence', 'Category average 2.09 (Defined). Weakest areas: NFR ' +
                        'approach (1.64), Technical debt management (1.69). ~21% of answers were "I don\'t know".'),
                new Challenge('Value Delivery', 'Category average 2.21 (Defined). Weakest areas: Better products ' +
                        'than before (1.87), Proven Value (2.00). ~31% of answers were "I don\'t know".')]
    }

    def "a team is analysed from its averages, the short titles of its questions and their recommendations"() {
        when:
        def analysis = analysis([5, 4, 4, 5], ['no', 'Better coffee', '-', 'Other things'], ANSWERS)

        then:
        analysis.level().level() == 2
        analysis.overview() == 'General level of the team\'s maturity is "Defined" (average 2.09 of 4; category ' +
                "averages 1.78-2.50). $DEFINED Some education or at least better communication with stakeholders " +
                'is required, as the share of "I don\'t know" answers is higher than expected in: Delivery (25%), ' +
                'Leadership (50%).'
        analysis.satisfaction() == 'Average satisfaction with the current way of working is 4.50/5. 0% of ' +
                'respondents are dissatisfied (1-2/5) and 50% are strongly satisfied (5/5). The team is generally ' +
                'satisfied with its way of working.'
        analysis.support() == 'Team members did not point out specific areas where they need support.'
        analysis.strengths() == 'The team is most mature in the "Delivery" category (2.50). The strongest areas ' +
                'are: Testing (4.00), Roadmap (3.00), Releases (2.50).'
        analysis.uncertainty() == 'High uncertainty ("I don\'t know" >= 25%) in: Budget (100%), Monitoring (50%), ' +
                'Sprint planning (25%), Testing (25%) - good to align knowledge within the team.'
        analysis.strengthList() == ['Testing', 'Roadmap', 'Releases']
        analysis.gapList() == ['Capacity (1.00)', 'Monitoring (1.00)', 'Sprint planning (1.33)']
        analysis.challenges() == [
                new Challenge('Planning', 'Category average 1.78 (Just started). Weakest areas: Capacity (1.00), ' +
                        'Sprint planning (1.33).'),
                new Challenge('Leadership', 'Category average 2.00 (Defined). Weakest areas: Vision (2.00). ~50% ' +
                        'of answers were "I don\'t know".'),
                new Challenge('Delivery', 'Category average 2.50 (Defined). Weakest areas: Monitoring (1.00), ' +
                        'Releases (2.50). ~25% of answers were "I don\'t know".')]
    }

    def "a question without a recommendation is chosen like any other and left out where its recommendation would stand"() {
        when:
        def analysis = analysis([5, 4, 4, 5], ['no', 'Better coffee', '-', 'Other things'], ANSWERS)

        then: 'Monitoring is the weakest question in the hands of the team and has no recommendation'
        analysis.lowHanging() == ['Plan together (Sprint planning: 1.33).']

        and: 'Capacity is the weakest question outside its hands and has none either'
        analysis.highestNeeds() == ['The lowest category is "Planning" (1.78).', 'Capacity (1.00).',
                                    'Vision (2.00) - Explain the vision.', 'Roadmap (3.00) - Share the roadmap.']
        analysis.leadershipAsks() == ['Support: explain the vision']

        and: 'both are among the seven weakest'
        analysis.recommendations() == ['Plan together', 'Explain the vision', 'Release more often',
                                       'Share the roadmap', 'Automate the regression tests']
    }

    def "when people know little about the first category the advice about value delivery is added"() {
        given:
        def answers = ANSWERS.collect { it }
        answers[0] = [1, null, 2, null]
        answers[2] = [1, 1, 1, null]

        when:
        def analysis = analysis([1, 2, 4, 5], ['Roadmap and testing', 'More testing', 'no', 'Our vision'], answers)

        then:
        analysis.overview().endsWith('is higher than expected in: Planning (25%), Delivery (25%), Leadership (50%).')
        analysis.lowHanging() == ['Plan together (Sprint planning: 1.50).', VALUE_DELIVERY_ADVICE]
        analysis.uncertainty() == 'High uncertainty ("I don\'t know" >= 25%) in: Budget (100%), Sprint planning ' +
                '(50%), Monitoring (50%), Capacity (25%), Testing (25%) - good to align knowledge within the team.'
        analysis.challenges()[0] == new Challenge('Planning', 'Category average 1.83 (Defined). Weakest areas: ' +
                'Capacity (1.00), Sprint planning (1.50). ~25% of answers were "I don\'t know".')

        and: 'the topics people named, without those who need nothing or something else'
        analysis.support() == 'Team members point out that they could use support mainly with: testing (50%), ' +
                'product ownership & planning (50%).'
        analysis.satisfaction().endsWith('50% of respondents are dissatisfied (1-2/5) and 25% are strongly ' +
                'satisfied (5/5). It means the team sees a big space for improvements.')
    }

    def "questions and categories with the same average keep the order of the questionnaire"() {
        when:
        def analysis = analysis([3, 3], ['testing', 'data'], [[2, 2]] * 8)

        then:
        analysis.overview() == 'General level of the team\'s maturity is "Defined" (average 2.00 of 4; category ' +
                "averages 2.00-2.00). $DEFINED"
        analysis.strengths() == 'The team is most mature in the "Planning" category (2.00). The strongest areas ' +
                'are: Sprint planning (2.00), Roadmap (2.00), Capacity (2.00).'
        analysis.uncertainty() == ''
        analysis.lowHanging() == ['Plan together (Sprint planning: 2.00).', 'Release more often (Releases: 2.00).']
        analysis.highestNeeds() == ['The lowest category is "Leadership" (2.00).',
                                    'Roadmap (2.00) - Share the roadmap.', 'Capacity (2.00).',
                                    'Vision (2.00) - Explain the vision.',
                                    'Budget (2.00) - Fund the teams, not the projects.']
        analysis.strengthList() == ['Sprint planning', 'Roadmap', 'Capacity']
        analysis.gapList() == ['Sprint planning (2.00)', 'Roadmap (2.00)', 'Capacity (2.00)']
        analysis.recommendations() == ['Plan together', 'Share the roadmap', 'Release more often',
                                       'Automate the regression tests', 'Explain the vision']
        analysis.leadershipAsks() == ['Support: share the roadmap', 'Support: explain the vision',
                                      'Support: fund the teams, not the projects']
        analysis.challenges()*.title() == ['Planning', 'Delivery', 'Leadership']
        analysis.challenges()[2].text() == 'Category average 2.00 (Defined). Weakest areas: Vision (2.00), ' +
                'Budget (2.00).'
        analysis.support() == 'Team members point out that they could use support mainly with: testing (50%), ' +
                'data quality / environment (50%).'
    }

    def "a team that answered #happiness is told: #conclusion"() {
        given:
        def responses = happiness.collect { new ScoredResponse(it, '', [], []) }

        expect:
        MaturityAnalysis.of(MaturityScore.of(SQUAD, responses)).satisfaction() ==
                "Average satisfaction with the current way of working is $figures $conclusion"

        where:
        happiness       || figures                                                                                        | conclusion
        [5, 4, 4, 5]    || '4.50/5. 0% of respondents are dissatisfied (1-2/5) and 50% are strongly satisfied (5/5).'  | 'The team is generally satisfied with its way of working.'
        [4, 4, 4, 4]    || '4.00/5. 0% of respondents are dissatisfied (1-2/5) and 0% are strongly satisfied (5/5).'   | 'The team is generally satisfied with its way of working.'
        [1, 2, 4, 5]    || '3.00/5. 50% of respondents are dissatisfied (1-2/5) and 25% are strongly satisfied (5/5).' | 'It means the team sees a big space for improvements.'
        [2, 4, 4, 4]    || '3.50/5. 25% of respondents are dissatisfied (1-2/5) and 0% are strongly satisfied (5/5).'  | 'It means the team sees a big space for improvements.'
        [2, 4, 4, 4, 5] || '3.80/5. 20% of respondents are dissatisfied (1-2/5) and 20% are strongly satisfied (5/5).' | 'There is moderate space for improvements.'
        [3, 3, 3, 3]    || '3.00/5. 0% of respondents are dissatisfied (1-2/5) and 0% are strongly satisfied (5/5).'   | 'There is moderate space for improvements.'
    }

    def "without responses the analysis says so in the words of the lowest level"() {
        when:
        def analysis = MaturityAnalysis.of(MaturityScore.of(SQUAD, []))

        then:
        analysis.level() == AgileReference.level(0)
        analysis.overview() == 'General level of the team\'s maturity is "Non-existent" (average n/a of 4; ' +
                "category averages n/a-n/a). $NON_EXISTENT"
        analysis.satisfaction() == 'Average satisfaction with the current way of working is n/a/5. 0% of ' +
                'respondents are dissatisfied (1-2/5) and 0% are strongly satisfied (5/5). There is moderate space ' +
                'for improvements.'
        analysis.support() == 'Team members did not point out specific areas where they need support.'
        analysis.strengths() == ''
        analysis.uncertainty() == ''
        analysis.lowHanging() == []
        analysis.highestNeeds() == ['The lowest category is "" (n/a).']
        analysis.strengthList() == []
        analysis.gapList() == []
        analysis.recommendations() == []
        analysis.leadershipAsks() == []
        analysis.challenges() == []
    }

    def "a questionnaire without categories is analysed without failing"() {
        when:
        def analysis = MaturityAnalysis.of(MaturityScore.of(Questionnaire.of([], []), [new ScoredResponse(4, 'no', [], [])]))

        then:
        analysis.level().level() == 0
        analysis.lowHanging() == []
        analysis.challenges() == []
    }

    def "the lists of an analysis cannot be changed"() {
        when:
        change(adx)

        then:
        thrown(UnsupportedOperationException)

        where:
        change << [{ it.lowHanging().clear() }, { it.highestNeeds().clear() }, { it.strengthList().clear() },
                   { it.gapList().clear() }, { it.recommendations().clear() }, { it.leadershipAsks().clear() },
                   { it.challenges().clear() }]
    }

    private static MaturityAnalysis analysis(List<Integer> happiness, List<String> support,
                                             List<List<Integer>> answers) {
        def responses = (0..<happiness.size()).collect { int person ->
            new ScoredResponse(happiness[person], support[person],
                    (0..<QUESTIONS.size()).collect { new ResponseAnswer(QUESTIONS[it].id(), answers[it][person]) }, [])
        }
        MaturityAnalysis.of(MaturityScore.of(SQUAD, responses))
    }

    private static AgileCategory category(long id, String code, String name) {
        new AgileCategory(id, code, name, null, id as int, true, 0L)
    }

    private static AgileQuestion question(long id, long categoryId, String title, String shortTitle,
                                          String recommendation, boolean teamControlled) {
        new AgileQuestion(id, categoryId, "Q$id", title, shortTitle, null, AdxSample.LEVEL_TEXTS, recommendation,
                teamControlled, (id % 100) as int, true, 0L)
    }
}
