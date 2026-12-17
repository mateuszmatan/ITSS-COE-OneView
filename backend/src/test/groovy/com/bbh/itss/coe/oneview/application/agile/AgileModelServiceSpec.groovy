package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.in.AgileCategoryView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileModelView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileQuestionView
import com.bbh.itss.coe.oneview.application.agile.port.in.QuestionVariantView
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory
import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion
import com.bbh.itss.coe.oneview.domain.agile.AgileReference
import com.bbh.itss.coe.oneview.domain.agile.PermissionEntry
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant.Wording
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.catalog.Department
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.CONFIGURE
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileModelServiceSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final String NO_CONFIGURE = 'You need the permission Configure Agile COE.'
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final List<String> LEVELS = ['Never', 'Rarely', 'Sometimes', 'Mostly', 'Always']
    static final List<String> NO_LEVELS = [null, null, null, null, null]
    static final AgileCategory DELIVERY = new AgileCategory(1L, 'VD', 'Value Delivery', 'What reaches the client.', 1,
            true, 2L)
    static final AgileCategory TEAM = new AgileCategory(2L, 'TE', 'Team Empowerment', null, 2, true, 0L)
    static final AgileCategory RETIRED = new AgileCategory(3L, 'OLD', 'Retired', null, 3, false, 1L)
    static final AgileQuestion VALUE = question(10L, 1L, 'Q10', 'Business value measurement', 1, true)
    static final AgileQuestion PRODUCTS = question(11L, 1L, 'Q11', 'Better products than before', 2, true)
    static final AgileQuestion USAGE = question(12L, 1L, 'Q12', 'Customer usage', 3, false)
    static final AgileQuestion ESTIMATES = question(24L, 2L, 'Q24', 'Estimates', 1, true)
    static final AgileQuestion LEGACY = question(30L, 3L, 'Q30', 'Legacy', 1, true)
    static final Department CUSTODY = new Department(3L, 'Custody', 0)
    static final Department LAB = new Department(5L, 'AI Lab', 4)
    static final Department TREASURY = new Department(8L, 'treasury', 0)
    static final QuestionVariant VALUE_OF_CUSTODY = new QuestionVariant(10L, 3L, 'Value for the funds', null,
            [null, 'Hardly', null, null, null], 4L)
    static final QuestionVariant VALUE_OF_LAB = new QuestionVariant(10L, 5L, null, 'Think of the models.', null, 0L)
    static final QuestionVariant VALUE_OF_TREASURY = new QuestionVariant(10L, 8L, 'Cash value', null, null, 0L)
    static final QuestionVariant ESTIMATES_OF_CUSTODY = new QuestionVariant(24L, 3L, null, 'In story points.', null,
            1L)
    static final AgileCategory.Draft CATEGORY_DRAFT = new AgileCategory.Draft(' CX ', ' Client Experience ', null,
            null, null)
    static final AgileQuestion.Draft QUESTION_DRAFT = new AgileQuestion.Draft(2L, ' Q25 ', ' Shared goals ', null,
            null, LEVELS, null, true, null, null)

    AgileModelRepositoryPort model = Mock()
    AgileRepositoryPort repository = Stub()
    AgileAccessRepositoryPort roles = Mock()
    AssessmentLookupPort assessments = Stub()
    ProductRepositoryPort products = Stub()
    DepartmentRepositoryPort departments = Stub() {
        findAll() >> [TREASURY, CUSTODY, LAB]
        load(3L) >> Optional.of(CUSTODY)
        load(5L) >> Optional.of(LAB)
        load(_) >> Optional.empty()
    }
    def service = new AgileModelService(model, repository, roles, assessments, products, departments)

    def setup() {
        roles.loadMatrix() >> PermissionMatrix.DEFAULT
        roles.findAssignmentsOf(_) >> []
        model.findCategories() >> [TEAM, RETIRED, DELIVERY]
        model.findQuestions() >> [ESTIMATES, USAGE, LEGACY, PRODUCTS, VALUE]
        model.loadCategory(1L) >> Optional.of(DELIVERY)
        model.loadCategory(2L) >> Optional.of(TEAM)
        model.loadCategory(3L) >> Optional.of(RETIRED)
        model.loadCategory(_) >> Optional.empty()
        model.loadQuestion(10L) >> Optional.of(VALUE)
        model.loadQuestion(24L) >> Optional.of(ESTIMATES)
        model.loadQuestion(_) >> Optional.empty()
    }

    def "the model lists every category by position, also what is not asked, and how many departments word a question their own way"() {
        given:
        model.findVariants() >> [VALUE_OF_CUSTODY, ESTIMATES_OF_CUSTODY, VALUE_OF_LAB]
        repository.findDepartments() >> [new AgileDepartment(3L, 'Markets', 0L),
                                         new AgileDepartment(5L, 'IT Shared Services', 0L),
                                         new AgileDepartment(8L, null, 0L), new AgileDepartment(9L, 'audit', 1L)]

        expect:
        service.model() == new AgileModelView([
                new AgileCategoryView(DELIVERY, [new AgileQuestionView(VALUE, 2), new AgileQuestionView(PRODUCTS, 0),
                                                 new AgileQuestionView(USAGE, 0)]),
                new AgileCategoryView(TEAM, [new AgileQuestionView(ESTIMATES, 1)]),
                new AgileCategoryView(RETIRED, [new AgileQuestionView(LEGACY, 0)])],
                AgileReference.PILLARS + ['audit', 'Markets'])
    }

    def "the model and the questionnaire are read by everybody: nobody's roles are asked for"() {
        given:
        model.findVariants() >> []
        model.findVariantsOfDepartment(3L) >> []

        when:
        service.model()
        service.questionnaire(3L)
        service.questionnaire(null)

        then:
        0 * roles._
    }

    def "the questionnaire of a department asks what is active, by position, in the wording of the department where it has one"() {
        when:
        def questionnaire = service.questionnaire(3L)

        then:
        1 * model.findVariantsOfDepartment(3L) >> [VALUE_OF_CUSTODY, ESTIMATES_OF_CUSTODY]
        0 * model.findVariants()
        questionnaire.categories()*.category() == [DELIVERY, TEAM]
        questionnaire.categories().collect { it.questions()*.code() } == [['Q10', 'Q11'], ['Q24']]
        questionnaire.questions()*.title() == ['Value for the funds', 'Better products than before', 'Estimates']
        questionnaire.questions()*.help() == ['Common help of Q10', 'Common help of Q11', 'In story points.']
        questionnaire.questions()*.levels() == [['Never', 'Hardly', 'Sometimes', 'Mostly', 'Always'], LEVELS, LEVELS]
        questionnaire.questions()[1] == PRODUCTS
    }

    def "a department without wording of its own is asked the common questionnaire"() {
        when:
        def questionnaire = service.questionnaire(5L)

        then:
        1 * model.findVariantsOfDepartment(5L) >> []
        questionnaire.questions() == [VALUE, PRODUCTS, ESTIMATES]
    }

    def "a product without department is asked the common questionnaire and no wording is read"() {
        when:
        def questionnaire = service.questionnaire(null)

        then:
        0 * model.findVariantsOfDepartment(_)
        0 * model.findVariants()
        questionnaire.categories()*.category()*.code() == ['VD', 'TE']
        questionnaire.questions() == [VALUE, PRODUCTS, ESTIMATES]
    }

    def "#action is refused to a person who may not configure and nothing is read or stored"() {
        when:
        call(service)

        then:
        def e = thrown(AccessDeniedException)
        e.message == NO_CONFIGURE
        0 * model._

        where:
        action                    | call
        'reading a category'      | { it.category(VIEWED, 1L) }
        'a new category'          | { it.createCategory(VIEWED, CATEGORY_DRAFT) }
        'a change of a category'  | { it.changeCategory(VIEWED, 1L, 2L, CATEGORY_DRAFT) }
        'removing a category'     | { it.deleteCategory(VIEWED, 1L) }
        'reading a question'      | { it.question(VIEWED, 10L) }
        'a new question'          | { it.createQuestion(VIEWED, QUESTION_DRAFT) }
        'a change of a question'  | { it.changeQuestion(VIEWED, 10L, 0L, QUESTION_DRAFT) }
        'removing a question'     | { it.deleteQuestion(VIEWED, 10L) }
        'reading the wordings'    | { it.variants(VIEWED, 10L) }
        'a wording'               | { it.changeVariant(VIEWED, 10L, 3L, null, new Wording('Value', null, null)) }
        'removing a wording'      | { it.deleteVariant(VIEWED, 10L, 3L) }
    }

    def "a person whose role may configure administers the questionnaire"() {
        given:
        def saved = new AgileCategory(7L, 'CX', 'Client Experience', null, 4, true, 0L)

        when:
        def view = service.createCategory(VIEWED, CATEGORY_DRAFT)

        then:
        1 * roles.findAssignmentsOf(ANNA) >> [new RoleAssignment(10L, ANNA, AGILE_COACH, null, null, null, 0L)]
        1 * roles.loadMatrix() >> PermissionMatrix.of([new PermissionEntry(AGILE_COACH, CONFIGURE, true)])
        1 * model.saveCategory(new AgileCategory(null, 'CX', 'Client Experience', null, 4, true, null)) >> saved
        view == new AgileCategoryView(saved, [])
    }

    def "a category is read with its questions by position and the number of wordings of each"() {
        given:
        model.findVariants() >> [VALUE_OF_CUSTODY, VALUE_OF_LAB, ESTIMATES_OF_CUSTODY]

        expect:
        service.category(ADMINISTRATOR, 1L) == new AgileCategoryView(DELIVERY, [
                new AgileQuestionView(VALUE, 2), new AgileQuestionView(PRODUCTS, 0), new AgileQuestionView(USAGE, 0)])
    }

    def "a new category goes last unless it says where, and starts without questions"() {
        given:
        def saved = new AgileCategory(7L, 'CX', 'Client Experience', null, position, active, 0L)

        when:
        def view = service.createCategory(ADMINISTRATOR, new AgileCategory.Draft('CX', 'Client Experience', null,
                requested, asked))

        then:
        1 * model.saveCategory(new AgileCategory(null, 'CX', 'Client Experience', null, position, active, null)) >>
                saved
        view == new AgileCategoryView(saved, [])

        where:
        requested | asked || position | active
        null      | null  || 4        | true
        2         | false || 2        | false
    }

    def "a new category #problem is not stored"() {
        when:
        service.createCategory(ADMINISTRATOR, new AgileCategory.Draft(code, name, null, null, null))

        then:
        def e = thrown(failure)
        e.message == message
        0 * model.saveCategory(_)

        where:
        problem                        | code | name     || failure                 | message
        'without name'                 | 'CX' | ' '      || InvalidRequestException | 'enter the name'
        'without code and name'        | null | null     || InvalidRequestException | '2 fields are invalid'
        'with the code of another one' | 'te' | 'Tempo'  || IllegalStateException   | 'Category code TE is already used by Team Empowerment.'
    }

    def "a changed category is stored at the version it was read at and answers with its questions"() {
        given:
        model.findVariants() >> [ESTIMATES_OF_CUSTODY]
        def changed = new AgileCategory(2L, 'TE', 'Team Empowerment and Trust', 'Who decides.', 5, false, 0L)
        def saved = new AgileCategory(2L, 'TE', 'Team Empowerment and Trust', 'Who decides.', 5, false, 1L)

        when:
        def view = service.changeCategory(ADMINISTRATOR, 2L, 0L, new AgileCategory.Draft('TE',
                ' Team Empowerment and Trust ', ' Who decides. ', 5, false))

        then:
        1 * model.saveCategory(changed) >> saved
        view == new AgileCategoryView(saved, [new AgileQuestionView(ESTIMATES, 1)])
    }

    def "a change of a category #problem is not stored"() {
        when:
        service.changeCategory(ADMINISTRATOR, id, version, new AgileCategory.Draft(code, 'Team Empowerment', null,
                null, null))

        then:
        def e = thrown(failure)
        e.message == message
        0 * model.saveCategory(_)

        where:
        problem                        | id  | version | code  || failure                 | message
        'that is not there'            | 99L | 0L      | 'TE'  || NoSuchElementException  | 'Category 99 does not exist'
        'read at an older version'     | 1L  | 1L      | 'VD'  || IllegalStateException   | STALE_VERSION
        'to the code of another one'   | 2L  | 0L      | 'vd'  || IllegalStateException   | 'Category code VD is already used by Value Delivery.'
        'to a code of two words'       | 2L  | 0L      | 'T E' || InvalidRequestException | AgileCategory.CODE_RULE
    }

    def "a category without questions and results is removed"() {
        given:
        def empty = new AgileCategory(7L, 'CX', 'Client Experience', null, 4, true, 0L)

        when:
        service.deleteCategory(ADMINISTRATOR, 7L)

        then:
        1 * model.loadCategory(7L) >> Optional.of(empty)
        1 * model.categoryHasResults(7L) >> false
        1 * model.deleteCategory(7L)
    }

    def "a category #state is not removed"() {
        when:
        service.deleteCategory(ADMINISTRATOR, id)

        then:
        model.loadCategory(7L) >> Optional.of(new AgileCategory(7L, 'CX', 'Client Experience', null, 4, true, 0L))
        model.categoryHasResults(7L) >> true
        def e = thrown(failure)
        e.message == message
        0 * model.deleteCategory(_)

        where:
        state                                    | id  || failure                | message
        'with questions'                         | 1L  || IllegalStateException  | 'The category has questions; move or delete them first.'
        'with questions that are not asked'      | 3L  || IllegalStateException  | 'The category has questions; move or delete them first.'
        'with results of an earlier assessment'  | 7L  || IllegalStateException  | 'The category has results; make it inactive instead.'
        'that is not there'                      | 99L || NoSuchElementException | 'Category 99 does not exist'
    }

    def "a question is read with the number of departments that word it their own way"() {
        given:
        model.findVariantsOfQuestion(10L) >> [VALUE_OF_CUSTODY, VALUE_OF_LAB]
        model.findVariantsOfQuestion(24L) >> []

        expect:
        service.question(ADMINISTRATOR, 10L) == new AgileQuestionView(VALUE, 2)
        service.question(ADMINISTRATOR, 24L) == new AgileQuestionView(ESTIMATES, 0)
    }

    def "a new question goes last in its category unless it says where, and starts in the common wording"() {
        given:
        def created = new AgileQuestion(null, 2L, 'Q25', 'Shared goals', null, null, LEVELS, null, true, 2, true, null)
        def saved = new AgileQuestion(25L, 2L, 'Q25', 'Shared goals', null, null, LEVELS, null, true, 2, true, 0L)

        when:
        def view = service.createQuestion(ADMINISTRATOR, QUESTION_DRAFT)

        then:
        1 * model.saveQuestion(created) >> saved
        view == new AgileQuestionView(saved, 0)
    }

    def "a new question #problem is not stored"() {
        when:
        service.createQuestion(ADMINISTRATOR, new AgileQuestion.Draft(categoryId, code, 'Shared goals', null, null,
                levels, null, null, null, null))

        then:
        def e = thrown(failure)
        e.message == message
        0 * model.saveQuestion(_)

        where:
        problem                            | categoryId | code  | levels         || failure                 | message
        'of a category that is not there'  | 99L        | 'Q25' | LEVELS         || InvalidRequestException | 'choose an existing category'
        'with four level texts'            | 2L         | 'Q25' | LEVELS.take(4) || InvalidRequestException | AgileQuestion.LEVELS_RULE
        'with the code of another one'     | 2L         | 'q10' | LEVELS         || IllegalStateException   | 'Question code Q10 is already used by Business value measurement.'
    }

    def "a changed question is stored at the version it was read at, also in another category, and keeps its wordings"() {
        given:
        model.findVariantsOfQuestion(10L) >> [VALUE_OF_CUSTODY, VALUE_OF_LAB]
        def changed = new AgileQuestion(10L, 2L, 'Q10', 'Value measurement', 'Value', 'How is it measured?',
                LEVELS.reverse(), 'Agree the measure', false, 4, false, 0L)
        def saved = new AgileQuestion(10L, 2L, 'Q10', 'Value measurement', 'Value', 'How is it measured?',
                LEVELS.reverse(), 'Agree the measure', false, 4, false, 1L)

        when:
        def view = service.changeQuestion(ADMINISTRATOR, 10L, 0L, new AgileQuestion.Draft(2L, 'Q10',
                ' Value measurement ', ' Value ', ' How is it measured? ', LEVELS.reverse(), ' Agree the measure ',
                false, 4, false))

        then:
        1 * model.saveQuestion(changed) >> saved
        view == new AgileQuestionView(saved, 2)
    }

    def "a change of a question #problem is not stored"() {
        when:
        service.changeQuestion(ADMINISTRATOR, id, version, new AgileQuestion.Draft(categoryId, code, 'Estimates', null,
                null, LEVELS, null, null, null, null))

        then:
        def e = thrown(failure)
        e.message == message
        0 * model.saveQuestion(_)

        where:
        problem                           | id  | version | categoryId | code  || failure                 | message
        'that is not there'               | 99L | 0L      | 2L         | 'Q24' || NoSuchElementException  | 'Question 99 does not exist'
        'read at an older version'        | 24L | 3L      | 2L         | 'Q24' || IllegalStateException   | STALE_VERSION
        'to a category that is not there' | 24L | 0L      | 99L        | 'Q24' || InvalidRequestException | 'choose an existing category'
        'to the code of another one'      | 24L | 0L      | 2L         | 'Q11' || IllegalStateException   | 'Question code Q11 is already used by Better products than before.'
    }

    def "a question nobody answered is removed"() {
        when:
        service.deleteQuestion(ADMINISTRATOR, 24L)

        then:
        1 * model.questionHasAnswers(24L) >> false
        1 * model.deleteQuestion(24L)
    }

    def "a question #state is not removed"() {
        when:
        service.deleteQuestion(ADMINISTRATOR, id)

        then:
        model.questionHasAnswers(10L) >> true
        def e = thrown(failure)
        e.message == message
        0 * model.deleteQuestion(_)

        where:
        state               | id  || failure                | message
        'with answers'      | 10L || IllegalStateException  | 'The question has answers; make it inactive instead.'
        'that is not there' | 99L || NoSuchElementException | 'Question 99 does not exist'
    }

    def "the wordings of a question are listed by the name of their department"() {
        when:
        def variants = service.variants(ADMINISTRATOR, 10L)

        then:
        1 * model.findVariantsOfQuestion(10L) >> [VALUE_OF_TREASURY, VALUE_OF_CUSTODY, VALUE_OF_LAB]
        variants == [new QuestionVariantView(VALUE_OF_LAB, 'AI Lab'),
                     new QuestionVariantView(VALUE_OF_CUSTODY, 'Custody'),
                     new QuestionVariantView(VALUE_OF_TREASURY, 'treasury')]
    }

    def "a question in the common wording everywhere has no wordings, an unknown question is not found"() {
        given:
        model.findVariantsOfQuestion(24L) >> []

        expect:
        service.variants(ADMINISTRATOR, 24L) == []

        when:
        service.variants(ADMINISTRATOR, 99L)

        then:
        def e = thrown(NoSuchElementException)
        e.message == 'Question 99 does not exist'
    }

    def "the first wording of a department is stored without a version"() {
        given:
        def saved = new QuestionVariant(24L, 5L, 'Estimates of models', null, NO_LEVELS, 0L)

        when:
        def view = service.changeVariant(ADMINISTRATOR, 24L, 5L, null, new Wording(' Estimates of models ', ' ',
                null))

        then:
        1 * model.loadVariant(24L, 5L) >> Optional.empty()
        1 * model.saveVariant(new QuestionVariant(24L, 5L, 'Estimates of models', null, NO_LEVELS, null)) >> saved
        view == new QuestionVariantView(saved, 'AI Lab')
    }

    def "a changed wording replaces every text at the version it was read at"() {
        given:
        def saved = new QuestionVariant(10L, 3L, null, 'For the funds.', [null, null, null, null, 'Every time'], 5L)

        when:
        def view = service.changeVariant(ADMINISTRATOR, 10L, 3L, 4L, new Wording(null, 'For the funds.',
                [null, null, null, null, 'Every time']))

        then:
        1 * model.loadVariant(10L, 3L) >> Optional.of(VALUE_OF_CUSTODY)
        1 * model.saveVariant(new QuestionVariant(10L, 3L, null, 'For the funds.',
                [null, null, null, null, 'Every time'], 4L)) >> saved
        view == new QuestionVariantView(saved, 'Custody')
    }

    def "a wording #problem is not stored"() {
        when:
        service.changeVariant(ADMINISTRATOR, questionId, departmentId, version, new Wording(title, null, null))

        then:
        model.loadVariant(10L, 3L) >> Optional.of(VALUE_OF_CUSTODY)
        model.loadVariant(_, _) >> Optional.empty()
        def e = thrown(failure)
        e.message == message
        0 * model.saveVariant(_)

        where:
        problem                              | questionId | departmentId | version | title   || failure                 | message
        'of a question that is not there'    | 99L        | 3L           | null    | 'Value' || NoSuchElementException  | 'Question 99 does not exist'
        'of a department that is not there'  | 10L        | 99L          | null    | 'Value' || NoSuchElementException  | 'Department 99 does not exist'
        'read at an older version'           | 10L        | 3L           | 3L      | 'Value' || IllegalStateException   | STALE_VERSION
        'sent as the first one when there is one' | 10L   | 3L           | null    | 'Value' || IllegalStateException   | STALE_VERSION
        'sent as a change when there is none' | 10L       | 5L           | 0L      | 'Value' || IllegalStateException   | STALE_VERSION
        'without any text'                   | 10L        | 5L           | null    | ' '     || InvalidRequestException | QuestionVariant.NO_TEXT
    }

    def "a wording without any text names the field the page shows the problem at"() {
        when:
        service.changeVariant(ADMINISTRATOR, 10L, 5L, null, new Wording(null, null, [' ', null, null, null, null]))

        then:
        model.loadVariant(10L, 5L) >> Optional.empty()
        def e = thrown(InvalidRequestException)
        e.problems() == [new FieldProblem('texts', "enter at least one text of the department's own, or remove its wording")]
    }

    def "a removed wording gives the department the common wording again, also when it had none"() {
        when:
        service.deleteVariant(ADMINISTRATOR, 10L, departmentId)

        then:
        1 * model.deleteVariant(10L, departmentId)

        where:
        departmentId << [3L, 5L]
    }

    def "the wording of #problem is not removed"() {
        when:
        service.deleteVariant(ADMINISTRATOR, questionId, departmentId)

        then:
        def e = thrown(NoSuchElementException)
        e.message == message
        0 * model.deleteVariant(*_)

        where:
        problem                            | questionId | departmentId || message
        'a question that is not there'     | 99L        | 3L           || 'Question 99 does not exist'
        'a department that is not there'   | 10L        | 99L          || 'Department 99 does not exist'
    }

    private static AgileQuestion question(long id, long categoryId, String code, String title, int position,
                                          boolean active) {
        new AgileQuestion(id, categoryId, code, title, null, "Common help of $code", LEVELS, "Advice of $code", false,
                position, active, 0L)
    }
}
