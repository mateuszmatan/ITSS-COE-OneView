package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.Agreement.NOT_SURE
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.NO
import static com.bbh.itss.coe.oneview.domain.agile.Agreement.YES
import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.ORGANIZATION_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.SHARE_DETAILS
import static com.bbh.itss.coe.oneview.domain.agile.AgreementQuestion.TEAM_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireSubmission.Answer
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireSubmission.Comment

class QuestionnaireSubmissionSpec extends Specification {

    static final List<String> LEVELS = AdxSample.LEVEL_TEXTS
    static final AgileCategory DELIVERY = new AgileCategory(1L, 'VD', 'Value Delivery', null, 1, true, 0L)
    static final AgileCategory TEAM = new AgileCategory(2L, 'TE', 'Team Empowerment', null, 2, true, 0L)
    static final AgileCategory RETIRED = new AgileCategory(3L, 'OLD', 'Retired practices', null, 3, false, 0L)
    static final Questionnaire QUESTIONNAIRE = Questionnaire.of([DELIVERY, TEAM, RETIRED], [
            question(10L, 1L, 'Q10', 1, true), question(11L, 1L, 'Q11', 2, true), question(12L, 1L, 'Q12', 3, false),
            question(20L, 2L, 'Q20', 1, true), question(30L, 3L, 'Q30', 1, true)])
    static final Map AGREEMENTS = [(TEAM_RESULTS): YES, (ORGANIZATION_RESULTS): NO, (SHARE_DETAILS): NOT_SURE]
    static final List<Answer> ANSWERS = [new Answer(20L, 4), new Answer(10L, 0), new Answer(11L, null)]

    def "a complete response keeps the answers in the order of the questionnaire and nothing about the person"() {
        given:
        def submission = new QuestionnaireSubmission([' Developer ', 'Tester', 'Developer'], ' Fund Services ',
                AGREEMENTS, ' anna.kowalska@bbh.com ', 4, '  More time for refinement  ', ANSWERS,
                [new Comment(2L, ' Good retrospectives '), new Comment(1L, '   ')])

        when:
        def response = submission.validated(81L, 5L, QUESTIONNAIRE)

        then:
        response == new AnonymousResponse(81L, 5L, ['Developer', 'Tester'], 'Fund Services', YES, NO, NOT_SURE,
                'anna.kowalska@bbh.com', 4, 'More time for refinement',
                [new ResponseAnswer(10L, 0), new ResponseAnswer(11L, null), new ResponseAnswer(20L, 4)],
                [new ResponseComment(2L, 'Good retrospectives')])
        response.scored() == new ScoredResponse(4, 'More time for refinement', response.answers(), response.comments())
    }

    def "a response has a random id and the assessment, and no participant, address, token or time"() {
        expect:
        AnonymousResponse.recordComponents*.name == ['id', 'assessmentId', 'roles', 'organization', 'teamResults',
                                                     'organizationResults', 'shareDetails', 'contact', 'satisfaction',
                                                     'supportNeeds', 'answers', 'comments']
    }

    def "an empty response names every field that needs an answer"() {
        when:
        new QuestionnaireSubmission(null, null, null, null, null, '  ', null, null).validated(81L, 5L, QUESTIONNAIRE)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [
                new FieldProblem('roles', QuestionnaireSubmission.CHOOSE_ROLE),
                new FieldProblem('agreements.TEAM_RESULTS', QuestionnaireSubmission.CHOOSE_AGREEMENT),
                new FieldProblem('agreements.ORGANIZATION_RESULTS', QuestionnaireSubmission.CHOOSE_AGREEMENT),
                new FieldProblem('agreements.SHARE_DETAILS', QuestionnaireSubmission.CHOOSE_AGREEMENT),
                new FieldProblem('satisfaction', QuestionnaireSubmission.CHOOSE_SATISFACTION),
                new FieldProblem('supportNeeds', QuestionnaireSubmission.ANSWER),
                new FieldProblem('answers[10]', QuestionnaireSubmission.UNANSWERED),
                new FieldProblem('answers[11]', QuestionnaireSubmission.UNANSWERED),
                new FieldProblem('answers[20]', QuestionnaireSubmission.UNANSWERED)]
    }

    def "only the roles of the questionnaire are accepted"() {
        when:
        submission(roles: ['Developer', 'Astronaut', null, 'Product Owner']).validated(81L, 5L, QUESTIONNAIRE)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [new FieldProblem('roles[1]', QuestionnaireSubmission.UNKNOWN_ROLE)]
    }

    def "the satisfaction #satisfaction is #verdict"() {
        expect:
        problemsOf(submission(satisfaction: satisfaction)) == expected

        where:
        satisfaction || expected
        1            || []
        5            || []
        0            || [new FieldProblem('satisfaction', QuestionnaireSubmission.CHOOSE_SATISFACTION)]
        6            || [new FieldProblem('satisfaction', QuestionnaireSubmission.CHOOSE_SATISFACTION)]
        verdict = expected ? 'refused' : 'accepted'
    }

    def "an agreement that is not given is asked for"() {
        when:
        submission(agreements: [(TEAM_RESULTS): YES, (SHARE_DETAILS): null]).validated(81L, 5L, QUESTIONNAIRE)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [
                new FieldProblem('agreements.ORGANIZATION_RESULTS', QuestionnaireSubmission.CHOOSE_AGREEMENT),
                new FieldProblem('agreements.SHARE_DETAILS', QuestionnaireSubmission.CHOOSE_AGREEMENT)]
    }

    def "texts longer than their columns are refused"() {
        when:
        submission(organization: 'o' * 201, contact: 'c' * 321, supportNeeds: 's' * 4001,
                comments: [new Comment(1L, 't' * 4001)]).validated(81L, 5L, QUESTIONNAIRE)

        then:
        def problem = thrown(InvalidRequestException)
        problem.problems() == [
                new FieldProblem('organization', 'is too long: it may take at most 200 bytes'),
                new FieldProblem('contact', 'is too long: it may take at most 320 bytes'),
                new FieldProblem('supportNeeds', 'is too long: it may take at most 4000 bytes'),
                new FieldProblem('comments[1]', 'is too long: it may take at most 4000 bytes')]
    }

    def "an answer to #what is refused at the question"() {
        expect:
        problemsOf(submission(answers: ANSWERS + extra)) == expected

        where:
        what                                  | extra                                                  || expected
        'an inactive question'                | [new Answer(12L, 2)]                                   || [new FieldProblem('answers[12]', QuestionnaireSubmission.NOT_ASKED)]
        'a question of an inactive category'  | [new Answer(30L, 2)]                                   || [new FieldProblem('answers[30]', QuestionnaireSubmission.NOT_ASKED)]
        'an unknown question'                 | [new Answer(999L, 2)]                                  || [new FieldProblem('answers[999]', QuestionnaireSubmission.NOT_ASKED)]
        'no question'                         | [new Answer(null, 2)]                                  || [new FieldProblem('answers', QuestionnaireSubmission.NO_QUESTION)]
        'a question answered three times'     | [new Answer(10L, 1), new Answer(10L, 2)]               || [new FieldProblem('answers[10]', QuestionnaireSubmission.TWICE)]
        'nothing more, which is fine'         | [null]                                                 || []
    }

    def "a level outside 0 to 4 is refused and the question does not count as unanswered: #level"() {
        expect:
        problemsOf(submission(answers: [new Answer(10L, level), new Answer(11L, 1), new Answer(20L, 2)])) == [new FieldProblem('answers[10]', QuestionnaireSubmission.CHOOSE_LEVEL)]

        where:
        level << [-1, 5, 99]
    }

    def "a missing answer is named by the question id"() {
        expect:
        problemsOf(submission(answers: [new Answer(10L, 1)])) == [new FieldProblem('answers[11]', QuestionnaireSubmission.UNANSWERED),
                       new FieldProblem('answers[20]', QuestionnaireSubmission.UNANSWERED)]
    }

    def "comments belong to one active category each and blank ones are left out"() {
        expect:
        problemsOf(submission(comments: [new Comment(3L, 'Old'), new Comment(null, 'Lost'), new Comment(2L, ' '),
                                         new Comment(2L, 'First'), new Comment(2L, 'Second'),
                                         new Comment(2L, 'Third'), new Comment(null, ' '), null])) == [new FieldProblem('comments[3]', QuestionnaireSubmission.NOT_A_CATEGORY),
                       new FieldProblem('comments', QuestionnaireSubmission.NO_CATEGORY),
                       new FieldProblem('comments[2]', QuestionnaireSubmission.COMMENTED_TWICE)]
    }

    def "a blank comment before a real one keeps the real one"() {
        when:
        def response = submission(comments: [new Comment(1L, ''), new Comment(1L, 'Clear goals')])
                .validated(81L, 5L, QUESTIONNAIRE)

        then:
        response.comments() == [new ResponseComment(1L, 'Clear goals')]
    }

    def "the department wording does not change what is answered"() {
        given:
        def worded = QUESTIONNAIRE.forDepartment(9L, [new QuestionVariant(10L, 9L, 'Other words', null, [], 0L)])

        when:
        def response = submission([:]).validated(81L, 5L, worded)

        then:
        response.answers()*.questionId() == [10L, 11L, 20L]
    }

    static List<FieldProblem> problemsOf(QuestionnaireSubmission submission) {
        try {
            submission.validated(81L, 5L, QUESTIONNAIRE)
            []
        } catch (InvalidRequestException failure) {
            failure.problems()
        }
    }

    static QuestionnaireSubmission submission(Map values) {
        new QuestionnaireSubmission(values.roles ?: ['Developer'], values.organization as String,
                values.agreements ?: AGREEMENTS, values.contact as String,
                values.containsKey('satisfaction') ? values.satisfaction as Integer : 3,
                values.supportNeeds ?: 'Nothing', values.answers ?: ANSWERS, values.comments as List)
    }

    private static AgileQuestion question(long id, long categoryId, String code, int position, boolean active) {
        new AgileQuestion(id, categoryId, code, "Question $code", null, null, LEVELS, null, true, position, active, 0L)
    }
}
