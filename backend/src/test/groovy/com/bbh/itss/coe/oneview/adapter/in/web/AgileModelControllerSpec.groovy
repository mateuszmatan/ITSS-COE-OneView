package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.in.web.AgileModelController.CategoryRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileModelController.QuestionRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileModelController.VariantRequest
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionLogUseCase
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileCategoryView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileModelUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileModelView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileQuestionView
import com.bbh.itss.coe.oneview.application.agile.port.in.QuestionVariantView
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant.Wording
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import groovy.json.JsonSlurper
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.bind.annotation.ResponseStatus
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileModelControllerSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final String NO_CONFIGURE = 'You need the permission Configure Agile COE.'
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final List<String> LEVELS = ['Never', 'Rarely', 'Sometimes', 'Mostly', 'Always']
    static final AgileCategory DELIVERY = new AgileCategory(1L, 'VD', 'Value Delivery', 'What reaches the client.', 1,
            true, 2L)
    static final AgileCategory RETIRED = new AgileCategory(3L, 'OLD', 'Retired', null, 3, false, 0L)
    static final AgileQuestion VALUE = new AgileQuestion(10L, 1L, 'Q10', 'Business value measurement', 'Value',
            'How value is measured.', LEVELS, 'Agree how value is measured', false, 1, true, 4L)
    static final AgileQuestion ESTIMATES = new AgileQuestion(24L, 1L, 'Q24', 'Estimates', null, null, LEVELS, null,
            true, 2, false, 0L)
    static final AgileCategoryView DELIVERY_VIEW = new AgileCategoryView(DELIVERY, [new AgileQuestionView(VALUE, 2),
                                                                                    new AgileQuestionView(ESTIMATES, 0)])
    static final Map VALUE_JSON = [id            : 10, categoryId: 1, code: 'Q10', title: 'Business value measurement',
                                   shortTitle    : 'Value', help: 'How value is measured.', levels: LEVELS,
                                   recommendation: 'Agree how value is measured', teamControlled: false, position: 1,
                                   active        : true, variants: 2, version: 4]
    static final Map ESTIMATES_JSON = [id            : 24, categoryId: 1, code: 'Q24', title: 'Estimates',
                                       shortTitle    : null, help: null, levels: LEVELS, recommendation: null,
                                       teamControlled: true, position: 2, active: false, variants: 0, version: 0]
    static final CategoryRequest CATEGORY_REQUEST = new CategoryRequest('CX', 'Client Experience', 'How clients feel.',
            4, true, null)
    static final AgileCategory.Draft CATEGORY_DRAFT = new AgileCategory.Draft('CX', 'Client Experience',
            'How clients feel.', 4, true)
    static final QuestionRequest QUESTION_REQUEST = new QuestionRequest(1L, 'Q25', 'Shared goals', 'Goals', 'Why?',
            LEVELS, 'Agree the goals', true, 3, false, null)
    static final AgileQuestion.Draft QUESTION_DRAFT = new AgileQuestion.Draft(1L, 'Q25', 'Shared goals', 'Goals',
            'Why?', LEVELS, 'Agree the goals', true, 3, false)

    AgileModelUseCase model = Mock()
    ActionLogUseCase actionLog = Mock()
    UserProfile user = UserProfile.defaultAdmin()
    CurrentUserProvider users = Stub() {
        getCurrentUser() >> user
    }
    def request = new MockHttpServletRequest()
    def controller = new AgileModelController(model, new AgileViewer(users, request),
            new ActionRecorder(actionLog, users))

    def "the model answers with the questionnaire and every list the pages of Agile COE choose from"() {
        given:
        model.model() >> new AgileModelView([DELIVERY_VIEW, new AgileCategoryView(RETIRED, [])],
                ['IT Shared Services', 'Other', 'Markets'])

        when:
        def answer = json(controller.model())

        then:
        answer.keySet() == ['levels', 'categories', 'respondentRoles', 'agreements', 'pillars', 'frameworks',
                            'statuses', 'roles', 'permissions'] as Set
        answer.levels*.level == [0, 1, 2, 3, 4]
        answer.levels*.name == ['NON-EXISTENT', 'JUST STARTED / initial', 'DEFINED / Agile process in place',
                                'MATURING / Developing in agile manner', 'SEASONED / Agile applied']
        answer.levels*.label == ['Non-existent', 'Just started', 'Defined', 'Maturing', 'Seasoned']
        answer.levels.every { it.keySet() == ['level', 'name', 'label', 'description'] as Set && it.description }
        answer.categories == [
                [id       : 1, code: 'VD', name: 'Value Delivery', description: 'What reaches the client.', position: 1,
                 active   : true, version: 2, questions: [VALUE_JSON, ESTIMATES_JSON]],
                [id       : 3, code: 'OLD', name: 'Retired', description: null, position: 3, active: false,
                 version  : 0, questions: []]]
        answer.respondentRoles == ['Business Analyst', 'System Analyst', 'Agile/Scrum Master', 'Product Owner',
                                   'Product Manager', 'Developer', 'Tester', 'Project Manager', 'Delivery Manager',
                                   'People Manager', 'Technical Lead', 'Other']
        answer.agreements == [
                [key: 'TEAM_RESULTS', text: "I'd like to see the results of assessment for my team"],
                [key: 'ORGANIZATION_RESULTS', text: "I'd like to see the results of assessment for the whole organization"],
                [key: 'SHARE_DETAILS', text: "I'd like to share more details about my team's way of working"]]
        answer.pillars == ['IT Shared Services', 'Other', 'Markets']
        answer.frameworks == [[key: 'SCRUM', label: 'Scrum'], [key: 'KANBAN', label: 'Kanban'],
                              [key: 'SAFE', label: 'SAFe'], [key: 'OTHER', label: 'Other']]
        answer.statuses == [[key: 'NOT_STARTED', label: 'Not started'], [key: 'REQUESTED', label: 'Requested'],
                            [key: 'IN_PROGRESS', label: 'In progress'],
                            [key: 'READY_FOR_REVIEW', label: 'Ready for review'],
                            [key: 'REPORT_REQUESTED', label: 'Report requested'],
                            [key: 'UNDER_REVIEW', label: 'Under review'], [key: 'COMPLETED', label: 'Completed'],
                            [key: 'OVERDUE', label: 'Overdue']]
        answer.roles == [[key: 'ADMIN', label: 'Administrator'], [key: 'EXECUTIVE', label: 'Executive / Pillar manager'],
                         [key: 'DEPARTMENT_HEAD', label: 'Department head'], [key: 'SYSTEM_OWNER', label: 'System owner'],
                         [key: 'TEAM_OWNER', label: 'Team owner'], [key: 'TEAM_MEMBER', label: 'Team member'],
                         [key: 'AGILE_COACH', label: 'Agile coach']]
        answer.permissions*.key == ['VIEW_EXECUTIVE_DASHBOARD', 'VIEW_DEPARTMENT_DASHBOARD', 'VIEW_PRODUCT',
                                    'VIEW_RESULTS', 'VIEW_REPORTS', 'REQUEST_ASSESSMENT', 'START_ASSESSMENT',
                                    'MANAGE_PARTICIPANTS', 'SEND_REMINDERS', 'REQUEST_REPORT', 'REVIEW_ASSESSMENT',
                                    'MANAGE_METRICS', 'CONFIGURE']
        answer.permissions.last() == [key        : 'CONFIGURE', label: 'Configure Agile COE',
                                      description: 'Change the settings, the questionnaire, the teams, the ' +
                                              'departments, the roles and the permissions.']
    }

    def "the model is read without asking who reads it"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.model()

        then:
        1 * model.model() >> new AgileModelView([], [])
        0 * model._
        0 * actionLog._
    }

    def "a new category answers 201 with the stored category and is recorded under its name"() {
        given:
        def saved = new AgileCategory(7L, 'CX', 'Client Experience', 'How clients feel.', 4, active, 0L)

        when:
        def response = controller.createCategory(new CategoryRequest('CX', ' Client Experience ',
                'How clients feel.', 4, active, null))

        then:
        1 * model.createCategory(ADMINISTRATOR, new AgileCategory.Draft('CX', ' Client Experience ',
                'How clients feel.', 4, active)) >> new AgileCategoryView(saved, [])
        1 * actionLog.record(ActionRecord.of('CREATE_AGILE_CATEGORY', 'AGILE_CATEGORY', 'Client Experience', null)
                .withUser(user).done(details))
        json(response) == [id      : 7, code: 'CX', name: 'Client Experience', description: 'How clients feel.',
                           position: 4, active: active, version: 0, questions: []]
        status('createCategory', CategoryRequest) == HttpStatus.CREATED

        where:
        active || details
        true   || 'Added as category CX at position 4 of the questionnaire of Agile COE'
        false  || 'Added as category CX at position 4 of the questionnaire of Agile COE, not asked for now'
    }

    def "a new category refused because #reason is recorded as failed under the name that was sent"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.createCategory(CATEGORY_REQUEST)

        then:
        1 * model.createCategory(VIEWED, CATEGORY_DRAFT) >> { throw failure }
        1 * actionLog.record(ActionRecord.of('CREATE_AGILE_CATEGORY', 'AGILE_CATEGORY', 'Client Experience', null)
                .withUser(user).failed(failure.message))
        thrown(failure.class)

        where:
        reason                         | failure
        'the person may not configure' | new AccessDeniedException(NO_CONFIGURE)
        'the code is missing'          | InvalidRequestException.of('code', 'enter the code')
        'the code is taken'            | new IllegalStateException('Category code CX is already used by Client Experience.')
    }

    def "a new category sent with the name #name and the code #code is recorded as failed under #recordedAs"() {
        given:
        def failure = InvalidRequestException.of('name', 'enter the name')

        when:
        controller.createCategory(new CategoryRequest(code, name, null, null, null, null))

        then:
        1 * model.createCategory(ADMINISTRATOR, new AgileCategory.Draft(code, name, null, null, null)) >> {
            throw failure
        }
        1 * actionLog.record(ActionRecord.of('CREATE_AGILE_CATEGORY', 'AGILE_CATEGORY', recordedAs, null)
                .withUser(user).failed(failure.message))
        thrown(InvalidRequestException)

        where:
        name | code || recordedAs
        null | 'CX' || 'CX'
        ' '  | 'CX' || 'CX'
        null | null || 'New category'
        ''   | ' '  || 'New category'
    }

    def "a changed category is recorded under its new name with where it stands now"() {
        given:
        def saved = new AgileCategory(1L, 'VD', 'Value Delivered', null, 2, false, 3L)

        when:
        def response = controller.changeCategory(1L, new CategoryRequest('VD', 'Value Delivered', null, 2, false, 2L))

        then:
        1 * model.category(ADMINISTRATOR, 1L) >> DELIVERY_VIEW
        1 * model.changeCategory(ADMINISTRATOR, 1L, 2L, new AgileCategory.Draft('VD', 'Value Delivered', null, 2,
                false)) >> new AgileCategoryView(saved, DELIVERY_VIEW.questions())
        1 * actionLog.record(ActionRecord.of('UPDATE_AGILE_CATEGORY', 'AGILE_CATEGORY', 'Value Delivered', null)
                .withUser(user)
                .done('Is category VD at position 2 of the questionnaire of Agile COE, not asked for now'))
        json(response) == [id      : 1, code: 'VD', name: 'Value Delivered', description: null, position: 2,
                           active  : false, version: 3, questions: [VALUE_JSON, ESTIMATES_JSON]]
    }

    def "a stale change of a category is recorded as failed under the name it still has"() {
        when:
        controller.changeCategory(1L, new CategoryRequest('VD', 'Value Delivered', null, 2, false, 1L))

        then:
        1 * model.category(ADMINISTRATOR, 1L) >> DELIVERY_VIEW
        1 * model.changeCategory(ADMINISTRATOR, 1L, 1L, _) >> { throw new IllegalStateException(STALE_VERSION) }
        1 * actionLog.record(ActionRecord.of('UPDATE_AGILE_CATEGORY', 'AGILE_CATEGORY', 'Value Delivery', null)
                .withUser(user).failed(STALE_VERSION))
        thrown(IllegalStateException)
    }

    def "a removed category answers 204 and is recorded with its code"() {
        when:
        controller.deleteCategory(3L)

        then:
        1 * model.category(ADMINISTRATOR, 3L) >> new AgileCategoryView(RETIRED, [])
        1 * model.deleteCategory(ADMINISTRATOR, 3L)
        1 * actionLog.record(ActionRecord.of('DELETE_AGILE_CATEGORY', 'AGILE_CATEGORY', 'Retired', null)
                .withUser(user).done('Removed the category OLD from the questionnaire of Agile COE'))
        status('deleteCategory', Long.TYPE) == HttpStatus.NO_CONTENT
    }

    def "a category that still has questions is not removed and the refusal is recorded"() {
        when:
        controller.deleteCategory(1L)

        then:
        1 * model.category(ADMINISTRATOR, 1L) >> DELIVERY_VIEW
        1 * model.deleteCategory(ADMINISTRATOR, 1L) >> { throw new IllegalStateException(AgileCategory.HAS_QUESTIONS) }
        1 * actionLog.record(ActionRecord.of('DELETE_AGILE_CATEGORY', 'AGILE_CATEGORY', 'Value Delivery', null)
                .withUser(user).failed('The category has questions; move or delete them first.'))
        thrown(IllegalStateException)
    }

    def "a new question answers 201 with the stored question and is recorded under its title"() {
        given:
        def saved = new AgileQuestion(25L, 1L, 'Q25', 'Shared goals', 'Goals', 'Why?', LEVELS, 'Agree the goals', true,
                3, active, 0L)

        when:
        def response = controller.createQuestion(QUESTION_REQUEST)

        then:
        1 * model.createQuestion(ADMINISTRATOR, QUESTION_DRAFT) >> new AgileQuestionView(saved, 0)
        1 * actionLog.record(ActionRecord.of('CREATE_AGILE_QUESTION', 'AGILE_QUESTION', 'Shared goals', null)
                .withUser(user).done(details))
        json(response) == [id            : 25, categoryId: 1, code: 'Q25', title: 'Shared goals', shortTitle: 'Goals',
                           help          : 'Why?', levels: LEVELS, recommendation: 'Agree the goals',
                           teamControlled: true, position: 3, active: active, variants: 0, version: 0]
        status('createQuestion', QuestionRequest) == HttpStatus.CREATED

        where:
        active || details
        true   || 'Added as question Q25 at position 3 of its category of the questionnaire of Agile COE'
        false  || 'Added as question Q25 at position 3 of its category of the questionnaire of Agile COE, not asked for now'
    }

    def "a new question refused because #reason is recorded as failed under the title that was sent"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.createQuestion(QUESTION_REQUEST)

        then:
        1 * model.createQuestion(VIEWED, QUESTION_DRAFT) >> { throw failure }
        1 * actionLog.record(ActionRecord.of('CREATE_AGILE_QUESTION', 'AGILE_QUESTION', 'Shared goals', null)
                .withUser(user).failed(failure.message))
        thrown(failure.class)

        where:
        reason                         | failure
        'the person may not configure' | new AccessDeniedException(NO_CONFIGURE)
        'a level text is missing'      | InvalidRequestException.of('levels[2]', 'enter the text of level 2')
        'the code is taken'            | new IllegalStateException('Question code Q25 is already used by Shared goals.')
    }

    def "a new question sent with the title #title and the code #code is recorded as failed under #recordedAs"() {
        given:
        def failure = InvalidRequestException.of('title', 'enter the title')

        when:
        controller.createQuestion(new QuestionRequest(1L, code, title, null, null, LEVELS, null, null, null, null,
                null))

        then:
        1 * model.createQuestion(ADMINISTRATOR, new AgileQuestion.Draft(1L, code, title, null, null, LEVELS, null,
                null, null, null)) >> { throw failure }
        1 * actionLog.record(ActionRecord.of('CREATE_AGILE_QUESTION', 'AGILE_QUESTION', recordedAs, null)
                .withUser(user).failed(failure.message))
        thrown(InvalidRequestException)

        where:
        title | code  || recordedAs
        null  | 'Q25' || 'Q25'
        ' '   | 'Q25' || 'Q25'
        null  | null  || 'New question'
        ''    | ' '   || 'New question'
    }

    def "a changed question is recorded under its new title and keeps the number of its wordings"() {
        given:
        def saved = new AgileQuestion(10L, 1L, 'Q10', 'Value measurement', null, null, LEVELS, null, true, 5, true, 5L)

        when:
        def response = controller.changeQuestion(10L, new QuestionRequest(1L, 'Q10', 'Value measurement', null, null,
                LEVELS, null, true, 5, true, 4L))

        then:
        1 * model.question(ADMINISTRATOR, 10L) >> new AgileQuestionView(VALUE, 2)
        1 * model.changeQuestion(ADMINISTRATOR, 10L, 4L, new AgileQuestion.Draft(1L, 'Q10', 'Value measurement', null,
                null, LEVELS, null, true, 5, true)) >> new AgileQuestionView(saved, 2)
        1 * actionLog.record(ActionRecord.of('UPDATE_AGILE_QUESTION', 'AGILE_QUESTION', 'Value measurement', null)
                .withUser(user)
                .done('Is question Q10 at position 5 of its category of the questionnaire of Agile COE'))
        json(response) == [id            : 10, categoryId: 1, code: 'Q10', title: 'Value measurement',
                           shortTitle    : null, help: null, levels: LEVELS, recommendation: null,
                           teamControlled: true, position: 5, active: true, variants: 2, version: 5]
    }

    def "a stale change of a question is recorded as failed under the title it still has"() {
        when:
        controller.changeQuestion(10L, new QuestionRequest(1L, 'Q10', 'Value measurement', null, null, LEVELS, null,
                true, 5, true, 3L))

        then:
        1 * model.question(ADMINISTRATOR, 10L) >> new AgileQuestionView(VALUE, 2)
        1 * model.changeQuestion(ADMINISTRATOR, 10L, 3L, _) >> { throw new IllegalStateException(STALE_VERSION) }
        1 * actionLog.record(ActionRecord.of('UPDATE_AGILE_QUESTION', 'AGILE_QUESTION',
                'Business value measurement', null).withUser(user).failed(STALE_VERSION))
        thrown(IllegalStateException)
    }

    def "a removed question answers 204 and is recorded with its code"() {
        when:
        controller.deleteQuestion(24L)

        then:
        1 * model.question(ADMINISTRATOR, 24L) >> new AgileQuestionView(ESTIMATES, 0)
        1 * model.deleteQuestion(ADMINISTRATOR, 24L)
        1 * actionLog.record(ActionRecord.of('DELETE_AGILE_QUESTION', 'AGILE_QUESTION', 'Estimates', null)
                .withUser(user).done('Removed the question Q24 from the questionnaire of Agile COE'))
        status('deleteQuestion', Long.TYPE) == HttpStatus.NO_CONTENT
    }

    def "a question with answers is not removed and the refusal is recorded"() {
        when:
        controller.deleteQuestion(10L)

        then:
        1 * model.question(ADMINISTRATOR, 10L) >> new AgileQuestionView(VALUE, 2)
        1 * model.deleteQuestion(ADMINISTRATOR, 10L) >> { throw new IllegalStateException(AgileQuestion.HAS_ANSWERS) }
        1 * actionLog.record(ActionRecord.of('DELETE_AGILE_QUESTION', 'AGILE_QUESTION',
                'Business value measurement', null).withUser(user)
                .failed('The question has answers; make it inactive instead.'))
        thrown(IllegalStateException)
    }

    def "the wordings of a question answer with the department and the texts it has of its own"() {
        given:
        model.variants(ADMINISTRATOR, 10L) >> [
                new QuestionVariantView(new QuestionVariant(10L, 5L, null, 'Think of the models.', null, 0L),
                        'AI Lab'),
                new QuestionVariantView(new QuestionVariant(10L, 3L, 'Value for the funds', null,
                        [null, 'Hardly', null, null, 'Every time'], 4L), 'Custody')]

        expect:
        json(controller.variants(10L)) == [
                [questionId: 10, departmentId: 5, departmentName: 'AI Lab', title: null,
                 help      : 'Think of the models.', levels: [null, null, null, null, null], version: 0],
                [questionId: 10, departmentId: 3, departmentName: 'Custody', title: 'Value for the funds', help: null,
                 levels    : [null, 'Hardly', null, null, 'Every time'], version: 4]]
    }

    def "a wording is recorded for its department with the texts it has of its own: #texts"() {
        given:
        def saved = new QuestionVariant(10L, 3L, title, help, levels, 5L)

        when:
        def response = controller.changeVariant(10L, 3L, new VariantRequest(title, help, levels, 4L))

        then:
        1 * model.question(ADMINISTRATOR, 10L) >> new AgileQuestionView(VALUE, 2)
        1 * model.changeVariant(ADMINISTRATOR, 10L, 3L, 4L, new Wording(title, help, levels)) >>
                new QuestionVariantView(saved, 'Custody')
        1 * actionLog.record(ActionRecord.of('UPDATE_AGILE_QUESTION_WORDING', 'AGILE_QUESTION_WORDING',
                'Business value measurement', 3L).withUser(user)
                .done("The department has its own $texts of the question Q10 in Agile COE"))
        json(response) == [questionId: 10, departmentId: 3, departmentName: 'Custody', title: title, help: help,
                           levels    : saved.levels(), version: 5]

        where:
        title        | help        | levels                               || texts
        'Fund value' | null        | null                                 || 'title'
        null         | 'For funds' | [null, null, 'Now and then', null, null] || 'help and level 2'
        'Fund value' | 'For funds' | ['A', null, null, null, 'E']         || 'title, help, level 0 and level 4'
    }

    def "a wording refused because #reason is recorded as failed for its department"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.changeVariant(10L, 3L, new VariantRequest(null, null, null, null))

        then:
        1 * model.question(VIEWED, 10L) >> new AgileQuestionView(VALUE, 2)
        1 * model.changeVariant(VIEWED, 10L, 3L, null, new Wording(null, null, null)) >> { throw failure }
        1 * actionLog.record(ActionRecord.of('UPDATE_AGILE_QUESTION_WORDING', 'AGILE_QUESTION_WORDING',
                'Business value measurement', 3L).withUser(user).failed(failure.message))
        thrown(failure.class)

        where:
        reason                        | failure
        'it has no text'              | InvalidRequestException.of('texts', QuestionVariant.NO_TEXT)
        'the department is not there' | new NoSuchElementException('Department 3 does not exist')
        'somebody changed it'         | new IllegalStateException(STALE_VERSION)
    }

    def "a removed wording answers 204 and is recorded for its department"() {
        when:
        controller.deleteVariant(10L, 3L)

        then:
        1 * model.question(ADMINISTRATOR, 10L) >> new AgileQuestionView(VALUE, 2)
        1 * model.deleteVariant(ADMINISTRATOR, 10L, 3L)
        1 * actionLog.record(ActionRecord.of('DELETE_AGILE_QUESTION_WORDING', 'AGILE_QUESTION_WORDING',
                'Business value measurement', 3L).withUser(user)
                .done('The department reads the common wording of the question Q10 in Agile COE'))
        status('deleteVariant', Long.TYPE, Long.TYPE) == HttpStatus.NO_CONTENT
    }

    def "#action #problem changes nothing and records nothing"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        call(controller)

        then:
        (category ? 1 : 0) * model.category(VIEWED, 99L) >> { throw failure }
        (category ? 0 : 1) * model.question(VIEWED, 99L) >> { throw failure }
        0 * model._
        0 * actionLog._
        thrown(failure.class)

        where:
        action                    | category | call
        'the change of a category' | true    | { it.changeCategory(99L, CATEGORY_REQUEST) }
        'the removal of a category' | true   | { it.deleteCategory(99L) }
        'the change of a question' | false   | { it.changeQuestion(99L, QUESTION_REQUEST) }
        'the removal of a question' | false  | { it.deleteQuestion(99L) }
        'the wording of a question' | false  | { it.changeVariant(99L, 3L, new VariantRequest('Value', null, null, null)) }
        'the removal of a wording' | false   | { it.deleteVariant(99L, 3L) }
        'the change of a category' | true    | { it.changeCategory(99L, CATEGORY_REQUEST) }
        'the removal of a question' | false  | { it.deleteQuestion(99L) }

        problem << ['that is not there'] * 6 + ['by a person who may not configure'] * 2
        failure << [new NoSuchElementException('Category 99 does not exist')] * 2 +
                [new NoSuchElementException('Question 99 does not exist')] * 4 +
                [new AccessDeniedException(NO_CONFIGURE)] * 2
    }

    def "the wordings are not listed to a person who may not configure"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)
        model.variants(VIEWED, 10L) >> { throw new AccessDeniedException(NO_CONFIGURE) }

        when:
        controller.variants(10L)

        then:
        def e = thrown(AccessDeniedException)
        e.message == NO_CONFIGURE
        0 * actionLog._
    }

    def "the requests are read from the JSON the page sends"() {
        given:
        def mapper = JsonMapper.builder().build()

        expect:
        mapper.readValue('''{"code": "CX", "name": "Client Experience", "description": "How clients feel.",
            "position": 4, "active": true, "version": null}''', CategoryRequest) == CATEGORY_REQUEST
        mapper.readValue('{"code": "CX", "name": "Client Experience"}', CategoryRequest).draft() ==
                new AgileCategory.Draft('CX', 'Client Experience', null, null, null)
        mapper.readValue('''{"categoryId": 1, "code": "Q25", "title": "Shared goals", "shortTitle": "Goals",
            "help": "Why?", "levels": ["Never", "Rarely", "Sometimes", "Mostly", "Always"],
            "recommendation": "Agree the goals", "teamControlled": true, "position": 3, "active": false,
            "version": 6}''', QuestionRequest) ==
                new QuestionRequest(1L, 'Q25', 'Shared goals', 'Goals', 'Why?', LEVELS, 'Agree the goals', true, 3,
                        false, 6L)
        mapper.readValue('''{"categoryId": 1, "code": "Q25", "title": "Shared goals", "shortTitle": "Goals",
            "help": "Why?", "levels": ["Never", "Rarely", "Sometimes", "Mostly", "Always"],
            "recommendation": "Agree the goals", "teamControlled": true, "position": 3, "active": false,
            "version": null}''', QuestionRequest).draft() == QUESTION_DRAFT
        mapper.readValue('''{"title": null, "help": "For funds", "levels": [null, "Hardly", null, null, null],
            "version": 2}''', VariantRequest) ==
                new VariantRequest(null, 'For funds', [null, 'Hardly', null, null, null], 2L)
        mapper.readValue('{"title": "Fund value"}', VariantRequest).wording() == new Wording('Fund value', null, null)
    }

    private static HttpStatus status(String method, Class... parameters) {
        AgileModelController.getMethod(method, parameters).getAnnotation(ResponseStatus).value()
    }

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
