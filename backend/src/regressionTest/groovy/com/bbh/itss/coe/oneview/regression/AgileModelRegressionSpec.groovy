package com.bbh.itss.coe.oneview.regression

import com.bbh.itss.coe.oneview.support.OneViewClient
import com.bbh.itss.coe.oneview.support.OneViewSpecification

import static com.bbh.itss.coe.oneview.support.ApiJson.product
import static com.bbh.itss.coe.oneview.support.ApiJson.service

class AgileModelRegressionSpec extends OneViewSpecification {

    static final String VIEW_AS = 'X-OneView-View-As'
    static final String NO_CONFIGURE = 'You need the permission Configure Agile COE.'
    static final String STALE = 'The record was changed by someone else in the meantime. Reload it and apply your change again.'
    static final String TOO_LONG = 'is too long: it may take at most '
    static final String CODE_RULE = "use letters, digits, '.', '_' or '-', starting with a letter or a digit"
    static final String FIVE_TEXTS = 'give exactly five texts, one for each maturity level from 0 to 4'
    static final String NO_TEXT = "enter at least one text of the department's own, or remove its wording"
    static final String QUESTIONNAIRE = 'of the questionnaire of Agile COE'
    static final List<String> LEVELS = ['Never', 'Rarely', 'Sometimes', 'Mostly', 'Always']
    static final List<String> NO_LEVELS = [null, null, null, null, null]
    static final List<String> MODEL = ['levels', 'categories', 'respondentRoles', 'agreements', 'pillars', 'frameworks',
                                       'statuses', 'roles', 'permissions']
    static final List<String> CATEGORY = ['id', 'code', 'name', 'description', 'position', 'active', 'version',
                                          'questions']
    static final List<String> QUESTION = ['id', 'categoryId', 'code', 'title', 'shortTitle', 'help', 'levels',
                                          'recommendation', 'teamControlled', 'position', 'active', 'variants',
                                          'version']
    static final List<String> SEEDED_CATEGORIES = ['VD', 'AR', 'TE', 'OL', 'TX', 'CI']
    static final List<String> PILLARS = ['IT Shared Services', 'Custody & Markets & AI Lab', 'Fund Services & ETF',
                                         'Capital Partners Technology', 'Corporate Technology', 'Other']
    static final List<String> ROLES = ['ADMIN', 'EXECUTIVE', 'DEPARTMENT_HEAD', 'SYSTEM_OWNER', 'TEAM_OWNER',
                                       'TEAM_MEMBER', 'AGILE_COACH']
    static final List<String> PERMISSIONS = ['VIEW_EXECUTIVE_DASHBOARD', 'VIEW_DEPARTMENT_DASHBOARD', 'VIEW_PRODUCT',
                                             'VIEW_RESULTS', 'VIEW_REPORTS', 'REQUEST_ASSESSMENT', 'START_ASSESSMENT',
                                             'MANAGE_PARTICIPANTS', 'SEND_REMINDERS', 'REQUEST_REPORT',
                                             'REVIEW_ASSESSMENT', 'MANAGE_METRICS', 'CONFIGURE']

    def "everybody reads the model of Agile COE: the levels, the questionnaire BBH starts with and the lists the pages choose from"() {
        when:
        def response = api.get('/api/agile/model')
        def model = response.json as Map
        def questions = model.categories.collectMany { it.questions }

        then:
        response.status == 200
        model.keySet() == MODEL as Set
        model.levels*.level == [0, 1, 2, 3, 4]
        model.levels*.label == ['Non-existent', 'Just started', 'Defined', 'Maturing', 'Seasoned']
        model.levels.every { it.keySet() == ['level', 'name', 'label', 'description'] as Set && it.name && it.description }

        and: 'the six categories and 38 questions of the mockup, every question with a text for each level'
        model.categories*.code == SEEDED_CATEGORIES
        model.categories*.position == [1, 2, 3, 4, 5, 6]
        model.categories.every { it.keySet() == CATEGORY as Set && it.active && it.name && it.description }
        model.categories.first().name == 'Value Delivery'
        model.categories.last().name == 'Continuous Improvements'
        model.categories.every { category -> category.questions.every { it.categoryId == category.id } }
        questions.size() == 38
        questions*.code.toSet().size() == 38
        questions.every { it.keySet() == QUESTION as Set && it.active && it.title && it.recommendation }
        questions.every { it.levels.size() == 5 && it.levels.every { text -> text } }
        questions.every { it.variants == 0 }
        questions.find { it.code == 'Q10' }.title == 'Business value measurement'

        and: 'the lists of the mockup and the names the pages show for the keys'
        model.respondentRoles == ['Business Analyst', 'System Analyst', 'Agile/Scrum Master', 'Product Owner',
                                  'Product Manager', 'Developer', 'Tester', 'Project Manager', 'Delivery Manager',
                                  'People Manager', 'Technical Lead', 'Other']
        model.agreements*.key == ['TEAM_RESULTS', 'ORGANIZATION_RESULTS', 'SHARE_DETAILS']
        model.agreements.first().text == "I'd like to see the results of assessment for my team"
        model.pillars.take(6) == PILLARS
        model.pillars.toSet().size() == model.pillars.size()
        model.frameworks == [[key: 'SCRUM', label: 'Scrum'], [key: 'KANBAN', label: 'Kanban'],
                             [key: 'SAFE', label: 'SAFe'], [key: 'OTHER', label: 'Other']]
        model.statuses*.key == ['NOT_STARTED', 'REQUESTED', 'IN_PROGRESS', 'READY_FOR_REVIEW', 'REPORT_REQUESTED',
                                'UNDER_REVIEW', 'COMPLETED', 'OVERDUE']
        model.statuses.every { it.label }
        model.roles*.key == ROLES
        model.roles.find { it.key == 'AGILE_COACH' }.label == 'Agile coach'
        model.permissions*.key == PERMISSIONS
        model.permissions.every { it.label && it.description }

        and: 'a person without any role in Agile COE reads the same'
        viewedAs(person('nobody')).get('/api/agile/model').json == model
    }

    def "the pillar a department is given joins the six pillars of the model while it is in use"() {
        given:
        def department = newDepartment('Pillars')
        def pillar = "Pillar ${uniqueCode()}".toString()

        when:
        def saved = api.put("/api/agile/departments/$department.id", [pillar: pillar, version: null])
        def pillars = api.get('/api/agile/model').json.pillars as List

        then:
        saved.status == 200
        pillars.take(6) == PILLARS
        pillars.drop(6).contains(pillar)
        pillars.toSet().size() == pillars.size()

        when:
        def moved = api.put("/api/agile/departments/$department.id", [pillar: 'Other', version: 0])
        def after = api.get('/api/agile/model').json.pillars as List

        then:
        moved.status == 200
        !after.contains(pillar)
        after.count('Other') == 1

        cleanup:
        department && api.delete("/api/departments/$department.id")
    }

    def "a category is added to the questionnaire, changed at the version it was read at and removed once it has no questions"() {
        given:
        def code = uniqueCode('CAT')
        def name = "Client Experience $code".toString()
        Map question = null

        when:
        def created = api.post('/api/agile/categories', [code: " $code ".toString(), name: " $name ".toString(),
                description: ' How clients feel. ', position: null, active: null, version: null])
        def id = created.json.id

        then:
        created.status == 201
        created.json == [id      : id, code: code, name: name, description: 'How clients feel.',
                         position: 7, active: true, version: 0, questions: []]
        api.get('/api/agile/model').json.categories*.code == SEEDED_CATEGORIES + [code]

        when:
        def twice = api.post('/api/agile/categories', [code: code.toLowerCase(), name: 'Another'])
        def invalid = api.post('/api/agile/categories', [code: 'two words', name: ' ', description: 'D' * 2001,
                                                         position: 0])

        then:
        twice.status == 409
        twice.json.detail == "Category code $code is already used by ${name}."
        invalid.status == 400
        invalid.json.errors == [[field: 'code', message: CODE_RULE], [field: 'name', message: 'enter the name'],
                                [field: 'description', message: TOO_LONG + '2000 bytes'],
                                [field: 'position', message: 'must be 1 or more']]
        api.get('/api/agile/model').json.categories.size() == 7

        when:
        def changed = api.put("/api/agile/categories/$id", [code: code, name: "$name 2".toString(), description: null,
                position: 1, active: false, version: 0])

        then:
        changed.status == 200
        changed.json == [id      : id, code: code, name: "$name 2".toString(), description: null, position: 1,
                         active  : false, version: 1, questions: []]
        api.get('/api/agile/model').json.categories*.code == ['VD', code] + SEEDED_CATEGORIES.drop(1)

        when:
        def stale = api.put("/api/agile/categories/$id", [code: code, name: name, version: 0])
        def taken = api.put("/api/agile/categories/$id", [code: 'vd', name: name, version: 1])
        def unknown = api.put('/api/agile/categories/999999', [code: code, name: name, version: 0])

        then:
        stale.status == 409
        stale.json.detail == STALE
        taken.status == 409
        taken.json.detail == 'Category code VD is already used by Value Delivery.'
        unknown.status == 404
        unknown.json.detail == 'Category 999999 does not exist'

        when:
        question = api.post('/api/agile/questions', [categoryId: id, code: uniqueCode('Q'), title: 'Shared goals',
                levels: LEVELS]).json as Map
        def kept = api.delete("/api/agile/categories/$id")

        then:
        kept.status == 409
        kept.json.detail == 'The category has questions; move or delete them first.'
        api.get('/api/agile/model').json.categories.find { it.id == id }.questions*.id == [question.id]

        when:
        def emptied = api.delete("/api/agile/questions/$question.id")
        def removed = api.delete("/api/agile/categories/$id")
        def again = api.delete("/api/agile/categories/$id")

        then:
        emptied.status == 204
        removed.status == 204
        again.status == 404
        again.json.detail == "Category $id does not exist"
        api.get('/api/agile/model').json.categories*.code == SEEDED_CATEGORIES

        and: 'the action history has every attempt that reached the category'
        api.get('/api/action-history').json.findAll { it.resourceType == 'AGILE_CATEGORY' && it.resourceName in
                [name, "$name 2".toString(), 'Another', 'two words'] }
                .collect { [it.actionType, it.resourceName, it.status, it.details] } == [
                ['DELETE_AGILE_CATEGORY', "$name 2".toString(), 'SUCCESS',
                 "Removed the category $code from the questionnaire of Agile COE".toString()],
                ['DELETE_AGILE_CATEGORY', "$name 2".toString(), 'FAILURE', kept.json.detail],
                ['UPDATE_AGILE_CATEGORY', "$name 2".toString(), 'FAILURE', taken.json.detail],
                ['UPDATE_AGILE_CATEGORY', "$name 2".toString(), 'FAILURE', STALE],
                ['UPDATE_AGILE_CATEGORY', "$name 2".toString(), 'SUCCESS',
                 "Is category $code at position 1 $QUESTIONNAIRE, not asked for now".toString()],
                ['CREATE_AGILE_CATEGORY', 'two words', 'FAILURE', '4 fields are invalid'],
                ['CREATE_AGILE_CATEGORY', 'Another', 'FAILURE', twice.json.detail],
                ['CREATE_AGILE_CATEGORY', name, 'SUCCESS',
                 "Added as category $code at position 7 $QUESTIONNAIRE".toString()]]

        cleanup:
        question && api.delete("/api/agile/questions/$question.id")
        created?.status == 201 && api.delete("/api/agile/categories/${created.json.id}")
    }

    def "a question is added to a category, changed at the version it was read at and removed while nobody answered it"() {
        given:
        def category = newCategory()
        def code = uniqueCode('Q')
        def title = "Shared goals $code".toString()

        when:
        def created = api.post('/api/agile/questions', [categoryId: category.id, code: " $code ".toString(),
                title: " $title ".toString(), shortTitle: ' Goals ', help: ' Why? ', levels: LEVELS.collect { " $it " },
                recommendation: ' Agree the goals ', teamControlled: true, position: null, active: null, version: null])
        def id = created.json.id
        def second = api.post('/api/agile/questions', [categoryId: category.id, code: uniqueCode('Q'),
                title: 'Shared plans', levels: LEVELS])

        then:
        created.status == 201
        created.json == [id            : id, categoryId: category.id, code: code, title: title, shortTitle: 'Goals',
                         help          : 'Why?', levels: LEVELS, recommendation: 'Agree the goals',
                         teamControlled: true, position: 1, active: true, variants: 0, version: 0]
        second.status == 201
        second.json.subMap(['shortTitle', 'help', 'recommendation', 'teamControlled', 'position', 'active']) ==
                [shortTitle: null, help: null, recommendation: null, teamControlled: false, position: 2, active: true]
        api.get('/api/agile/model').json.categories.find { it.id == category.id }.questions ==
                [created.json, second.json]

        when:
        def fourLevels = api.post('/api/agile/questions', [categoryId: category.id, code: uniqueCode('Q'),
                title: 'Four levels', levels: LEVELS.take(4)])
        def incomplete = api.post('/api/agile/questions', [categoryId: category.id, code: 'two words', title: ' ',
                levels: ['Never', 'Rarely', ' ', 'Mostly', 'L' * 1001], position: 0])
        def nowhere = api.post('/api/agile/questions', [categoryId: 999999, code: uniqueCode('Q'), title: 'Nowhere',
                levels: LEVELS])
        def taken = api.post('/api/agile/questions', [categoryId: category.id, code: 'q10', title: 'Taken',
                levels: LEVELS])

        then:
        fourLevels.status == 400
        fourLevels.json.errors == [[field: 'levels', message: FIVE_TEXTS]]
        incomplete.status == 400
        incomplete.json.errors == [[field: 'code', message: CODE_RULE], [field: 'title', message: 'enter the title'],
                                   [field: 'levels[2]', message: 'enter the text of level 2'],
                                   [field: 'levels[4]', message: TOO_LONG + '1000 bytes'],
                                   [field: 'position', message: 'must be 1 or more']]
        nowhere.status == 400
        nowhere.json.errors == [[field: 'categoryId', message: 'choose an existing category']]
        taken.status == 409
        taken.json.detail == 'Question code Q10 is already used by Business value measurement.'

        when:
        def changed = api.put("/api/agile/questions/$id", [categoryId: category.id, code: code,
                title: "$title 2".toString(), shortTitle: null, help: null, levels: LEVELS.reverse(),
                recommendation: null, teamControlled: false, position: 3, active: true, version: 0])
        def stale = api.put("/api/agile/questions/$id", [categoryId: category.id, code: code, title: title,
                levels: LEVELS, version: 0])
        def unknown = api.put('/api/agile/questions/999999', [categoryId: category.id, code: code, title: title,
                levels: LEVELS, version: 0])

        then:
        changed.status == 200
        changed.json == [id            : id, categoryId: category.id, code: code, title: "$title 2".toString(),
                         shortTitle    : null, help: null, levels: LEVELS.reverse(), recommendation: null,
                         teamControlled: false, position: 3, active: true, variants: 0, version: 1]
        stale.status == 409
        stale.json.detail == STALE
        unknown.status == 404
        unknown.json.detail == 'Question 999999 does not exist'
        api.get('/api/agile/model').json.categories.find { it.id == category.id }.questions*.id ==
                [second.json.id, id]

        when:
        def removed = api.delete("/api/agile/questions/$id")
        def again = api.delete("/api/agile/questions/$id")

        then:
        removed.status == 204
        again.status == 404
        again.json.detail == "Question $id does not exist"
        api.get('/api/agile/model').json.categories.find { it.id == category.id }.questions*.id == [second.json.id]

        and: 'the action history has every attempt that reached the question'
        api.get('/api/action-history').json.findAll { it.resourceType == 'AGILE_QUESTION' && it.resourceName in
                [title, "$title 2".toString(), 'Four levels', 'two words', 'Nowhere', 'Taken'] }
                .collect { [it.actionType, it.resourceName, it.status, it.details] } == [
                ['DELETE_AGILE_QUESTION', "$title 2".toString(), 'SUCCESS',
                 "Removed the question $code from the questionnaire of Agile COE".toString()],
                ['UPDATE_AGILE_QUESTION', "$title 2".toString(), 'FAILURE', STALE],
                ['UPDATE_AGILE_QUESTION', "$title 2".toString(), 'SUCCESS',
                 "Is question $code at position 3 of its category $QUESTIONNAIRE".toString()],
                ['CREATE_AGILE_QUESTION', 'Taken', 'FAILURE', taken.json.detail],
                ['CREATE_AGILE_QUESTION', 'Nowhere', 'FAILURE', nowhere.json.detail],
                ['CREATE_AGILE_QUESTION', 'two words', 'FAILURE', '5 fields are invalid'],
                ['CREATE_AGILE_QUESTION', 'Four levels', 'FAILURE', fourLevels.json.detail],
                ['CREATE_AGILE_QUESTION', title, 'SUCCESS',
                 "Added as question $code at position 1 of its category $QUESTIONNAIRE".toString()]]

        cleanup:
        removeCategory(category)
    }

    def "a question somebody answered is not removed, it is made inactive instead"() {
        given:
        def category = newCategory()
        def question = api.post('/api/agile/questions', [categoryId: category.id, code: uniqueCode('Q'),
                title: 'Shared goals', levels: LEVELS]).json as Map
        def department = newDepartment('Answers')
        def code = uniqueCode('ANS')
        def answered = createProduct(product(code: code, name: "Answers $code".toString(),
                departmentId: department.id, services: [service(name: 'api')]))
        def responseId = 900_000_000L + (System.nanoTime() % 1_000_000L)
        jdbc.update('INSERT INTO AGL_MATURITY_ASSESSMENT (PRODUCT_ID, STAGE, REQUESTED_AT, REQUESTED_BY, ' +
                "THRESHOLD_PERCENT, CREATED_AT, UPDATED_AT) VALUES (?, 'IN_PROGRESS', CURRENT_TIMESTAMP, " +
                "'anna.kowalska@bbh.com', 70, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", answered.id)
        def assessmentId = jdbc.queryForObject('SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID = ?', Long,
                answered.id)
        jdbc.update('INSERT INTO AGL_RESPONSE (ID, ASSESSMENT_ID) VALUES (?, ?)', responseId, assessmentId)
        jdbc.update('INSERT INTO AGL_RESPONSE_ANSWER (RESPONSE_ID, QUESTION_ID, ANSWER_LEVEL) VALUES (?, ?, 3)',
                responseId, question.id)
        jdbc.update("INSERT INTO AGL_RESPONSE_COMMENT (RESPONSE_ID, CATEGORY_ID, COMMENT_TEXT) VALUES (?, ?, " +
                "'Well planned.')", responseId, category.id)

        when:
        def kept = api.delete("/api/agile/questions/$question.id")

        then:
        kept.status == 409
        kept.json.detail == 'The question has answers; make it inactive instead.'

        when:
        def inactive = api.put("/api/agile/questions/$question.id", [categoryId: category.id, code: question.code,
                title: question.title, levels: LEVELS, active: false, version: 0])

        then:
        inactive.status == 200
        !inactive.json.active
        !api.get('/api/agile/model').json.categories.find { it.id == category.id }.questions.first().active

        when: 'the answers are gone but a respondent commented on the category'
        jdbc.update('DELETE FROM AGL_RESPONSE_ANSWER WHERE RESPONSE_ID = ?', responseId)
        def removed = api.delete("/api/agile/questions/$question.id")
        def commented = api.delete("/api/agile/categories/$category.id")

        then:
        removed.status == 204
        commented.status == 409
        commented.json.detail == 'The category has results; make it inactive instead.'

        when: 'the assessment with the comment is gone'
        jdbc.update('DELETE FROM AGL_MATURITY_ASSESSMENT WHERE ID = ?', assessmentId)
        def emptied = api.delete("/api/agile/categories/$category.id")

        then:
        emptied.status == 204
        api.get('/api/agile/model').json.categories*.code == SEEDED_CATEGORIES
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_RESPONSE WHERE ID = ?', Integer, responseId) == 0

        cleanup:
        assessmentId && jdbc.update('DELETE FROM AGL_MATURITY_ASSESSMENT WHERE ID = ?', assessmentId)
        answered && api.delete("/api/products/$answered.id")
        department && api.delete("/api/departments/$department.id")
        removeCategory(category)
    }

    def "a department words a question its own way, text by text, and reads the common wording again once that is removed"() {
        given:
        def suffix = uniqueCode()
        def funds = newDepartment("Wording A $suffix")
        def lab = newDepartment("Wording B $suffix")
        def value = api.get('/api/agile/model').json.categories.first().questions.find { it.code == 'Q10' } as Map
        def path = "/api/agile/questions/$value.id/variants".toString()

        expect:
        api.get(path).status == 200
        api.get(path).json == []

        when:
        def ofLab = api.put("$path/$lab.id", [help: ' Think of the models. ', version: null])
        def ofFunds = api.put("$path/$funds.id", [title: ' Value for the funds ', help: null,
                levels: [null, ' Hardly ', '', null, null], version: null])

        then:
        ofLab.status == 200
        ofLab.json == [questionId: value.id, departmentId: lab.id, departmentName: lab.name, title: null,
                       help      : 'Think of the models.', levels: NO_LEVELS, version: 0]
        ofFunds.status == 200
        ofFunds.json == [questionId: value.id, departmentId: funds.id, departmentName: funds.name,
                         title     : 'Value for the funds', help: null, levels: [null, 'Hardly', null, null, null],
                         version   : 0]
        api.get(path).json == [ofFunds.json, ofLab.json]
        questionOf(value.id) == value + [variants: 2]

        when:
        def changed = api.put("$path/$funds.id", [title: null, help: 'For the funds.',
                levels: [null, null, null, null, 'Every time'], version: 0])
        def stale = api.put("$path/$funds.id", [title: 'Late', version: 0])
        def asFirst = api.put("$path/$funds.id", [title: 'First again', version: null])

        then:
        changed.status == 200
        changed.json == [questionId: value.id, departmentId: funds.id, departmentName: funds.name, title: null,
                         help      : 'For the funds.', levels: [null, null, null, null, 'Every time'], version: 1]
        stale.status == 409
        stale.json.detail == STALE
        asFirst.status == 409
        api.get(path).json == [changed.json, ofLab.json]

        when:
        def empty = api.put("$path/$funds.id", [title: ' ', help: null, levels: NO_LEVELS, version: 1])
        def fourLevels = api.put("$path/$funds.id", [title: 'Value', levels: ['A', 'B', 'C', 'D'], version: 1])
        def tooLong = api.put("$path/$funds.id", [title: 'T' * 501, levels: ['L' * 1001, null, null, null, null],
                                                  version: 1])
        def noQuestion = api.put("/api/agile/questions/999999/variants/$funds.id", [title: 'Value', version: null])
        def noDepartment = api.put("$path/999999", [title: 'Value', version: null])

        then:
        empty.status == 400
        empty.json.errors == [[field: 'texts', message: NO_TEXT]]
        fourLevels.status == 400
        fourLevels.json.errors == [[field  : 'levels',
                                    message: FIVE_TEXTS + '; leave a text empty to keep the common one']]
        tooLong.status == 400
        tooLong.json.errors == [[field: 'title', message: TOO_LONG + '500 bytes'],
                                [field: 'levels[0]', message: TOO_LONG + '1000 bytes']]
        noQuestion.status == 404
        noQuestion.json.detail == 'Question 999999 does not exist'
        noDepartment.status == 404
        noDepartment.json.detail == 'Department 999999 does not exist'
        api.get('/api/agile/questions/999999/variants').status == 404
        api.get(path).json == [changed.json, ofLab.json]

        when:
        def removed = api.delete("$path/$funds.id")
        def again = api.delete("$path/$funds.id")

        then:
        removed.status == 204
        again.status == 204
        api.get(path).json == [ofLab.json]
        questionOf(value.id) == value + [variants: 1]

        and: 'the action history has every attempt under the department'
        api.get('/api/action-history').json.findAll { it.resourceType == 'AGILE_QUESTION_WORDING' && it.departmentId == funds.id }
                .collect { [it.actionType, it.resourceName, it.departmentName, it.status, it.details] } == [
                ['DELETE_AGILE_QUESTION_WORDING', value.title, funds.name, 'SUCCESS',
                 'The department reads the common wording of the question Q10 in Agile COE'],
                ['DELETE_AGILE_QUESTION_WORDING', value.title, funds.name, 'SUCCESS',
                 'The department reads the common wording of the question Q10 in Agile COE'],
                ['UPDATE_AGILE_QUESTION_WORDING', value.title, funds.name, 'FAILURE', tooLong.json.detail],
                ['UPDATE_AGILE_QUESTION_WORDING', value.title, funds.name, 'FAILURE', fourLevels.json.detail],
                ['UPDATE_AGILE_QUESTION_WORDING', value.title, funds.name, 'FAILURE', empty.json.detail],
                ['UPDATE_AGILE_QUESTION_WORDING', value.title, funds.name, 'FAILURE', STALE],
                ['UPDATE_AGILE_QUESTION_WORDING', value.title, funds.name, 'FAILURE', STALE],
                ['UPDATE_AGILE_QUESTION_WORDING', value.title, funds.name, 'SUCCESS',
                 'The department has its own help and level 4 of the question Q10 in Agile COE'],
                ['UPDATE_AGILE_QUESTION_WORDING', value.title, funds.name, 'SUCCESS',
                 'The department has its own title and level 1 of the question Q10 in Agile COE']]

        when: 'the other department is deleted'
        def deleted = api.delete("/api/departments/$lab.id")

        then:
        deleted.status == 204
        api.get(path).json == []
        questionOf(value.id) == value
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_QUESTION_VARIANT WHERE DEPARTMENT_ID IN (?, ?)', Integer,
                funds.id, lab.id) == 0

        cleanup:
        funds && api.delete("/api/departments/$funds.id")
        lab && api.delete("/api/departments/$lab.id")
    }

    def "a person who may not configure Agile COE reads the model and is refused every change of the questionnaire"() {
        given:
        def anna = person('anna')
        def coach = api.post('/api/agile/roles/assignments', [email: anna, role: 'AGILE_COACH']).json as Map
        def viewed = viewedAs(anna)
        def department = newDepartment('Refused')
        def before = api.get('/api/agile/model').json as Map
        def delivery = before.categories.first() as Map
        def value = delivery.questions.first() as Map
        def name = "Refused ${uniqueCode()}".toString()

        when:
        def refused = [viewed.post('/api/agile/categories', [code: uniqueCode('CAT'), name: name]),
                       viewed.put("/api/agile/categories/$delivery.id", [code: delivery.code, name: name, version: delivery.version]),
                       viewed.delete("/api/agile/categories/$delivery.id"),
                       viewed.post('/api/agile/questions', [categoryId: delivery.id, code: uniqueCode('Q'), title: name, levels: LEVELS]),
                       viewed.put("/api/agile/questions/$value.id", [categoryId: delivery.id, code: value.code, title: name, levels: LEVELS, version: value.version]),
                       viewed.delete("/api/agile/questions/$value.id"),
                       viewed.get("/api/agile/questions/$value.id/variants"),
                       viewed.put("/api/agile/questions/$value.id/variants/$department.id", [title: name, version: null]),
                       viewed.delete("/api/agile/questions/$value.id/variants/$department.id")]

        then:
        refused*.status == [403] * 9
        refused.every { it.header('Content-Type').startsWith('application/problem+json') }
        refused*.json.every { [it.title, it.status, it.detail] == ['Forbidden', 403, NO_CONFIGURE] }

        and: 'nothing was changed and the model is still read'
        viewed.get('/api/agile/model').status == 200
        viewed.get('/api/agile/model').json == before
        api.get("/api/agile/questions/$value.id/variants").json == []

        and: 'what was refused before anything was read is in the action history as failed, by the administrator who viewed'
        api.get('/api/action-history').json.findAll { it.resourceName == name }
                .collect { [it.actionType, it.resourceType, it.username, it.status, it.details] } == [
                ['CREATE_AGILE_QUESTION', 'AGILE_QUESTION', 'mateusz.matan', 'FAILURE', NO_CONFIGURE],
                ['CREATE_AGILE_CATEGORY', 'AGILE_CATEGORY', 'mateusz.matan', 'FAILURE', NO_CONFIGURE]]

        cleanup:
        coach && api.delete("/api/agile/roles/assignments/$coach.id")
        department && api.delete("/api/departments/$department.id")
    }

    private Map questionOf(long id) {
        api.get('/api/agile/model').json.categories.collectMany { it.questions }.find { it.id == id } as Map
    }

    private Map newCategory() {
        def code = uniqueCode('CAT')
        def response = api.post('/api/agile/categories', [code: code, name: "Regression $code".toString()])
        assert response.status == 201: response
        response.json as Map
    }

    private void removeCategory(Map category) {
        if (category) {
            api.get('/api/agile/model').json.categories.find { it.id == category.id }?.questions
                    ?.each { api.delete("/api/agile/questions/$it.id") }
            api.delete("/api/agile/categories/$category.id")
        }
    }

    private Map newDepartment(String name) {
        def response = api.post('/api/departments', [name: "$name ${uniqueCode()}".toString()])
        assert response.status == 201: response
        response.json as Map
    }

    private OneViewClient viewedAs(String email) {
        api.withHeader(VIEW_AS, email)
    }

    private static String person(String name) {
        "${name}.${uniqueCode('p').toLowerCase()}@bbh.com".toString()
    }
}
