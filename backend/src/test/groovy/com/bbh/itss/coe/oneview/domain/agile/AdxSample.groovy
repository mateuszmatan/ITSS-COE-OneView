package com.bbh.itss.coe.oneview.domain.agile

import groovy.json.JsonSlurper

final class AdxSample {

    static final Map<Integer, String> CATEGORY_OF_COMMENT_QUESTION = [16: 'VD', 21: 'AR', 31: 'TE', 41: 'OL', 48: 'TX',
                                                                      53: 'CI']
    static final List<String> LEVEL_TEXTS = ['Not at all', 'Rarely', 'Sometimes', 'Mostly', 'Always']
    static final int DONT_KNOW = 5
    static final int SHIFT_PER_QUESTION = 7
    static final int SHIFT_PER_COMMENT = 5

    private AdxSample() {
    }

    static Map sample() {
        new JsonSlurper().parse(AdxSample.getResource('/agile/adx-sample.json')) as Map
    }

    static List<Map> seededCategories() {
        new JsonSlurper().parse(AdxSample.getResource('/agile/questionnaire.json')) as List<Map>
    }

    static Questionnaire questionnaire() {
        List<AgileCategory> categories = []
        List<AgileQuestion> questions = []
        seededCategories().eachWithIndex { Map category, int index ->
            long categoryId = index + 1L
            categories << new AgileCategory(categoryId, category.code as String, category.name as String, null,
                    index + 1, true, 0L)
            (category.questions as List<Map>).eachWithIndex { Map question, int position ->
                questions << new AgileQuestion((question.code as String).substring(1) as Long, categoryId,
                        question.code as String, question.title as String, question.shortTitle as String, null,
                        LEVEL_TEXTS, question.recommendation as String, question.teamControlled as boolean,
                        position + 1, true, 0L)
            }
        }
        Questionnaire.of(categories, questions)
    }

    static List<ScoredResponse> responses(Questionnaire questionnaire = questionnaire()) {
        def sample = sample()
        int people = (sample.happiness as List).size()
        List<List<ResponseAnswer>> answers = (0..<people).collect { [] }
        questionnaire.questions().eachWithIndex { AgileQuestion question, int index ->
            List<Integer> spread = []
            (0..DONT_KNOW).each { int level ->
                (sample.counts[index][level] as int).times { spread << (level == DONT_KNOW ? null : level) }
            }
            (0..<people).each { int person ->
                answers[person] << new ResponseAnswer(question.id(),
                        spread[(person + index * SHIFT_PER_QUESTION) % spread.size()])
            }
        }
        Map<String, Long> categoryIds = questionnaire.categories()
                .collectEntries { [(it.category().code()): it.category().id()] }
        List<SortedMap<Integer, String>> comments = (0..<people).collect { new TreeMap<Integer, String>() }
        (sample.comments as Map<String, List<String>>).each { String commentQuestion, List<String> texts ->
            texts.eachWithIndex { String text, int index ->
                comments[(index * SHIFT_PER_COMMENT + (commentQuestion as int)) % people][commentQuestion as int] = text
            }
        }
        (0..<people).collect { int person ->
            new ScoredResponse(sample.happiness[person] as Integer, sample.support[person] as String,
                    answers[person], comments[person].collect { int commentQuestion, String text ->
                new ResponseComment(categoryIds[CATEGORY_OF_COMMENT_QUESTION[commentQuestion]], text)
            })
        }
    }
}
