package com.bbh.itss.coe.oneview.adapter.out.persistence

import com.bbh.itss.coe.oneview.domain.agile.AdxSample
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory
import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion
import com.bbh.itss.coe.oneview.domain.agile.MaturityAnalysis
import com.bbh.itss.coe.oneview.domain.agile.MaturityScale
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant
import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant.Wording
import com.bbh.itss.coe.oneview.domain.agile.Questionnaire
import com.bbh.itss.coe.oneview.domain.catalog.Product
import com.bbh.itss.coe.oneview.domain.catalog.ServiceDraft
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION
import static com.bbh.itss.coe.oneview.support.CatalogFixtures.details
import static com.bbh.itss.coe.oneview.support.Fixtures.settings
import static org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase.Replace.NONE

@DataJpaTest(properties = [
        'spring.datasource.url=jdbc:h2:mem:agile-model-adapter;MODE=Oracle;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1',
        'spring.datasource.username=sa'])
@AutoConfigureTestDatabase(replace = NONE)
@Import([DepartmentPersistenceAdapter, ProductPersistenceAdapter, AgileModelPersistenceAdapter])
class AgileModelPersistenceAdapterSpec extends Specification {

    static final List<String> LEVELS = ['Never', 'Rarely', 'Sometimes', 'Mostly', 'Always']
    static final List<String> NO_LEVELS = [null, null, null, null, null]
    static final List<String> SEEDED_CODES = ['VD', 'AR', 'TE', 'OL', 'TX', 'CI']

    @Autowired
    AgileModelPersistenceAdapter model

    @Autowired
    ProductPersistenceAdapter products

    @Autowired
    TestEntityManager entities

    @Autowired
    JdbcTemplate jdbc

    def "the questionnaire BBH starts with is the one of the mockup: six categories and 38 questions, all asked"() {
        given:
        def mockup = AdxSample.seededCategories()
        def mockupQuestions = mockup.collectMany { it.questions as List<Map> }

        when:
        def questionnaire = Questionnaire.of(model.findCategories(), model.findQuestions())

        then:
        questionnaire.categories()*.category()*.code() == SEEDED_CODES
        questionnaire.categories()*.category()*.code() == mockup*.code
        questionnaire.categories()*.category()*.name() == mockup*.name
        questionnaire.categories()*.category()*.position() == [1, 2, 3, 4, 5, 6]
        questionnaire.categories().every { it.category().active() && it.category().version() == 0L }
        questionnaire.categories().collect { it.questions()*.code() } == mockup.collect { it.questions*.code }

        and:
        questionnaire.questions().size() == 38
        questionnaire.questions()*.title() == mockupQuestions*.title
        questionnaire.questions()*.shortTitle() == mockupQuestions*.shortTitle
        questionnaire.questions()*.recommendation() == mockupQuestions*.recommendation
        questionnaire.questions()*.teamControlled() == mockupQuestions*.teamControlled
        questionnaire.questions().every { it.active() && it.version() == 0L }
        questionnaire.questions().every { it.levels().size() == 5 && it.levels().every { text -> text } }
        questionnaire.active() == questionnaire
    }

    def "the stored questionnaire scores the ADX sample of the mockup as the mockup does"() {
        given:
        def questionnaire = Questionnaire.of(model.findCategories(), model.findQuestions()).active()

        when:
        def score = MaturityScore.of(questionnaire, AdxSample.responses(questionnaire))

        then:
        score.responses() == 21
        score.categories().collectEntries { [(it.category().code()): MaturityScale.score(it.average())] } ==
                [VD: '2.21', AR: '2.55', TE: '2.54', OL: '2.22', TX: '2.09', CI: '1.79']
        category('VD').name() == 'Value Delivery'
        category('CI').name() == 'Continuous Improvements'
        MaturityScale.score(score.satisfaction()) == '3.52'
        MaturityScale.score(score.overall()) == '2.23'
        MaturityAnalysis.of(score).level().label() == 'Defined'
    }

    def "a new category gets its id, starts at version 0 and stands where its position says"() {
        when:
        def saved = model.saveCategory(AgileCategory.create(new AgileCategory.Draft('CX', 'Client Experience',
                'How clients feel.', null, null), model.findCategories()))
        entities.clear()

        then:
        saved == new AgileCategory(saved.id(), 'CX', 'Client Experience', 'How clients feel.', 7, true, 0L)
        saved.id() != null
        model.loadCategory(saved.id()) == Optional.of(saved)
        model.findCategories()*.code() == SEEDED_CODES + ['CX']
    }

    def "a category is changed at the version it was read at and shares a position behind the older category"() {
        given:
        def improvements = category('CI')

        when:
        def changed = model.saveCategory(improvements.change(0L, new AgileCategory.Draft('KAIZEN', 'Improvements',
                'Getting better.', 2, false), model.findCategories()))
        entities.clear()

        then:
        changed == new AgileCategory(improvements.id(), 'KAIZEN', 'Improvements', 'Getting better.', 2, false, 1L)
        model.loadCategory(improvements.id()) == Optional.of(changed)
        model.findCategories()*.code() == ['VD', 'AR', 'KAIZEN', 'TE', 'OL', 'TX']
    }

    def "a category somebody else changed in the meantime is not overwritten"() {
        given:
        def read = category('CI')
        model.saveCategory(read.change(0L, new AgileCategory.Draft('CI', 'Improvements', null, null, null),
                model.findCategories()))

        when:
        model.saveCategory(read.change(0L, new AgileCategory.Draft('CI', 'Kaizen', null, null, null),
                model.findCategories()))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
        category('CI').name() == 'Improvements'
    }

    def "a removed category is gone, removing one that is not there changes nothing"() {
        given:
        def saved = model.saveCategory(AgileCategory.create(new AgileCategory.Draft('CX', 'Client Experience', null,
                null, null), model.findCategories()))

        when:
        model.deleteCategory(saved.id())
        model.deleteCategory(saved.id())
        entities.flush()
        entities.clear()

        then:
        model.loadCategory(saved.id()) == Optional.empty()
        model.findCategories()*.code() == SEEDED_CODES
    }

    def "a category has results once #reason"() {
        given:
        def delivery = category('VD')
        def assessmentId = assessment()

        expect:
        !model.categoryHasResults(delivery.id())

        when:
        if (scored) {
            jdbc.update('INSERT INTO AGL_ASSESSMENT_CATEGORY (ASSESSMENT_ID, CATEGORY_ID, AVERAGE_SCORE, ' +
                    'UNKNOWN_SHARE) VALUES (?, ?, 2.21, 0.3056)', assessmentId, delivery.id())
        } else {
            jdbc.update('INSERT INTO AGL_RESPONSE (ID, ASSESSMENT_ID) VALUES (501, ?)', assessmentId)
            jdbc.update('INSERT INTO AGL_RESPONSE_COMMENT (RESPONSE_ID, CATEGORY_ID, COMMENT_TEXT) VALUES (501, ?, ' +
                    "'Well planned.')", delivery.id())
        }

        then:
        model.categoryHasResults(delivery.id())
        !model.categoryHasResults(category('CI').id())

        where:
        reason                           | scored
        'an assessment stored its score' | true
        'a respondent commented on it'   | false
    }

    def "a new question gets its id, starts at version 0 and keeps its five level texts in their order"() {
        given:
        def delivery = category('VD')

        when:
        def saved = model.saveQuestion(AgileQuestion.create(new AgileQuestion.Draft(delivery.id(), 'Q99',
                'Shared goals', 'Goals', 'Why?', LEVELS, 'Agree the goals', true, null, null),
                model.findCategories(), model.findQuestions()))
        entities.clear()

        then:
        saved == new AgileQuestion(saved.id(), delivery.id(), 'Q99', 'Shared goals', 'Goals', 'Why?', LEVELS,
                'Agree the goals', true, lastPosition(delivery) + 1, true, 0L)
        saved.id() != null
        model.loadQuestion(saved.id()) == Optional.of(saved)
        model.findQuestions().size() == 39
        Questionnaire.of(model.findCategories(), model.findQuestions()).categories().first().questions().last() ==
                saved
    }

    def "a question is changed at the version it was read at, also into another category"() {
        given:
        def value = question('Q10')
        def improvements = category('CI')

        when:
        def changed = model.saveQuestion(value.change(0L, new AgileQuestion.Draft(improvements.id(), 'Q10b',
                'Value', null, null, LEVELS.reverse(), null, !value.teamControlled(), 40, false),
                model.findCategories(), model.findQuestions()))
        entities.clear()

        then:
        changed == new AgileQuestion(value.id(), improvements.id(), 'Q10b', 'Value', null, null, LEVELS.reverse(),
                null, !value.teamControlled(), 40, false, 1L)
        model.loadQuestion(value.id()) == Optional.of(changed)
        Questionnaire.of(model.findCategories(), model.findQuestions()).categories().last().questions().last() ==
                changed
    }

    def "a question somebody else changed in the meantime is not overwritten"() {
        given:
        def read = question('Q10')
        model.saveQuestion(read.change(0L, draft(read, 'First change'), model.findCategories(),
                model.findQuestions()))

        when:
        model.saveQuestion(read.change(0L, draft(read, 'Second change'), model.findCategories(),
                model.findQuestions()))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
        question('Q10').title() == 'First change'
    }

    def "a question has answers once a respondent answered it, also with 'I don't know'"() {
        given:
        def value = question('Q10')
        jdbc.update('INSERT INTO AGL_RESPONSE (ID, ASSESSMENT_ID) VALUES (501, ?)', assessment())

        expect:
        !model.questionHasAnswers(value.id())

        when:
        jdbc.update('INSERT INTO AGL_RESPONSE_ANSWER (RESPONSE_ID, QUESTION_ID, ANSWER_LEVEL) VALUES (501, ?, ?)',
                value.id(), level)

        then:
        model.questionHasAnswers(value.id())
        !model.questionHasAnswers(question('Q11').id())

        where:
        level << [3, null]
    }

    def "the first wording of a department starts at version 0 and keeps the common texts empty"() {
        given:
        def value = question('Q10')
        def custody = department('Custody')

        when:
        def saved = model.saveVariant(QuestionVariant.none(value.id(), custody)
                .change(null, new Wording('Value for the funds', null, [null, 'Hardly', null, null, 'Every time'])))
        entities.clear()

        then:
        saved == new QuestionVariant(value.id(), custody, 'Value for the funds', null,
                [null, 'Hardly', null, null, 'Every time'], 0L)
        model.loadVariant(value.id(), custody) == Optional.of(saved)
        model.loadVariant(value.id(), department('AI Lab')) == Optional.empty()
    }

    def "the wordings are found by question, by department and all together"() {
        given:
        def value = question('Q10')
        def better = question('Q11')
        def custody = department('Custody')
        def lab = department('AI Lab')
        def valueOfCustody = wording(value.id(), custody, 'Value for the funds')
        def valueOfLab = wording(value.id(), lab, 'Value of the models')
        def productsOfCustody = wording(better.id(), custody, 'Better funds')
        entities.clear()

        expect:
        model.findVariantsOfQuestion(value.id()) == [valueOfCustody, valueOfLab]
        model.findVariantsOfQuestion(better.id()) == [productsOfCustody]
        model.findVariantsOfQuestion(question('Q13').id()) == []
        model.findVariantsOfDepartment(custody) == [valueOfCustody, productsOfCustody]
        model.findVariantsOfDepartment(lab) == [valueOfLab]
        model.findVariants() as Set == [valueOfCustody, valueOfLab, productsOfCustody] as Set
    }

    def "the stored wording gives a department its questionnaire text by text"() {
        given:
        def value = question('Q10')
        def custody = department('Custody')
        model.saveVariant(QuestionVariant.none(value.id(), custody)
                .change(null, new Wording(null, 'Think of the funds.', [null, null, 'Now and then', null, null])))
        entities.clear()

        when:
        def worded = Questionnaire.of(model.findCategories(), model.findQuestions()).active()
                .forDepartment(custody, model.findVariantsOfDepartment(custody)).questions()

        then:
        worded.size() == 38
        worded.findAll { it.id() != value.id() } as Set ==
                model.findQuestions().findAll { it.id() != value.id() } as Set
        worded.find { it.id() == value.id() } == new AgileQuestion(value.id(), value.categoryId(), 'Q10',
                value.title(), value.shortTitle(), 'Think of the funds.',
                value.levels().take(2) + ['Now and then'] + value.levels().drop(3), value.recommendation(),
                value.teamControlled(), value.position(), true, 0L)
    }

    def "a wording is changed at the version it was read at and every text is replaced"() {
        given:
        def value = question('Q10')
        def custody = department('Custody')
        def first = wording(value.id(), custody, 'Value for the funds')

        when:
        def changed = model.saveVariant(first.change(0L, new Wording(null, 'Think of the funds.', null)))
        entities.clear()

        then:
        changed == new QuestionVariant(value.id(), custody, null, 'Think of the funds.', NO_LEVELS, 1L)
        model.loadVariant(value.id(), custody) == Optional.of(changed)
        model.findVariants().size() == 1
    }

    def "a wording stored #meantime is not overwritten"() {
        given:
        def value = question('Q10')
        def custody = department('Custody')
        wording(value.id(), custody, 'Value for the funds')

        when:
        model.saveVariant(new QuestionVariant(value.id(), custody, 'Fund value', null, null, version))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
        model.loadVariant(value.id(), custody).get().title() == 'Value for the funds'

        where:
        meantime                                       | version
        'by somebody else as the first of the department' | null
        'at a newer version than the one that was read' | 3L
    }

    def "a first wording sent at a version meets the one somebody removed in the meantime"() {
        when:
        model.saveVariant(new QuestionVariant(question('Q10').id(), department('Custody'), 'Fund value', null, null,
                0L))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION
        model.findVariants() == []
    }

    def "a removed wording is gone, removing one that is not there changes nothing"() {
        given:
        def value = question('Q10')
        def custody = department('Custody')
        def lab = department('AI Lab')
        wording(value.id(), custody, 'Value for the funds')
        def kept = wording(value.id(), lab, 'Value of the models')

        when:
        model.deleteVariant(value.id(), custody)
        model.deleteVariant(value.id(), custody)
        entities.flush()
        entities.clear()

        then:
        model.loadVariant(value.id(), custody) == Optional.empty()
        model.findVariants() == [kept]
    }

    def "a removed question takes the wordings of the departments with it"() {
        given:
        def delivery = category('VD')
        def saved = model.saveQuestion(AgileQuestion.create(new AgileQuestion.Draft(delivery.id(), 'Q99',
                'Shared goals', null, null, LEVELS, null, null, null, null), model.findCategories(),
                model.findQuestions()))
        wording(saved.id(), department('Custody'), 'Shared goals of the funds')
        wording(saved.id(), department('AI Lab'), 'Shared goals of the models')
        def kept = wording(question('Q10').id(), department('Fund Services'), 'Value of the funds')

        when:
        model.deleteQuestion(saved.id())
        model.deleteQuestion(saved.id())
        entities.flush()
        entities.clear()

        then:
        model.loadQuestion(saved.id()) == Optional.empty()
        model.findQuestions().size() == 38
        model.findVariants() == [kept]
        jdbc.queryForObject('SELECT COUNT(*) FROM AGL_QUESTION_VARIANT', Integer) == 1
    }

    def "a deleted department takes its wording with it"() {
        given:
        def value = question('Q10')
        def treasury = newDepartment('Treasury')
        wording(value.id(), treasury, 'Cash value')
        def kept = wording(value.id(), department('AI Lab'), 'Value of the models')
        entities.clear()

        when:
        jdbc.update('DELETE FROM DSO_DEPARTMENT WHERE ID = ?', treasury)

        then:
        model.loadVariant(value.id(), treasury) == Optional.empty()
        model.findVariantsOfQuestion(value.id()) == [kept]
        model.findVariantsOfDepartment(treasury) == []
    }

    private AgileCategory category(String code) {
        model.findCategories().find { it.code() == code }
    }

    private AgileQuestion question(String code) {
        model.findQuestions().find { it.code() == code }
    }

    private int lastPosition(AgileCategory category) {
        model.findQuestions().findAll { it.categoryId() == category.id() && it.code() != 'Q99' }*.position().max()
    }

    private QuestionVariant wording(long questionId, long departmentId, String title) {
        model.saveVariant(QuestionVariant.none(questionId, departmentId).change(null, new Wording(title, null, null)))
    }

    private long department(String name) {
        jdbc.queryForObject('SELECT ID FROM DSO_DEPARTMENT WHERE NAME = ?', Long, name)
    }

    private long newDepartment(String name) {
        jdbc.update('INSERT INTO DSO_DEPARTMENT (NAME, CREATED_AT, UPDATED_AT) VALUES (?, CURRENT_TIMESTAMP, ' +
                'CURRENT_TIMESTAMP)', name)
        department(name)
    }

    private long assessment() {
        def productId = products.save(Product.create(details(code: 'LEDGER', name: 'Ledger'),
                [new ServiceDraft(null, 'api', null, settings())], products)).id()
        jdbc.update('INSERT INTO AGL_MATURITY_ASSESSMENT (PRODUCT_ID, STAGE, REQUESTED_AT, REQUESTED_BY, ' +
                "THRESHOLD_PERCENT, CREATED_AT, UPDATED_AT) VALUES (?, 'IN_PROGRESS', CURRENT_TIMESTAMP, " +
                "'anna.kowalska@bbh.com', 70, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", productId)
        jdbc.queryForObject('SELECT ID FROM AGL_MATURITY_ASSESSMENT WHERE PRODUCT_ID = ?', Long, productId)
    }

    private static AgileQuestion.Draft draft(AgileQuestion question, String title) {
        new AgileQuestion.Draft(question.categoryId(), question.code(), title, question.shortTitle(),
                question.help(), question.levels(), question.recommendation(), question.teamControlled(),
                question.position(), question.active())
    }
}
