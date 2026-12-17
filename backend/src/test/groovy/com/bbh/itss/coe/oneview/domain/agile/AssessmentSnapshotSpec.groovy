package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

class AssessmentSnapshotSpec extends Specification {

    def "a snapshot keeps the scores of the ADX sample unrounded"() {
        given:
        def questionnaire = AdxSample.questionnaire()
        def score = MaturityScore.of(questionnaire, AdxSample.responses(questionnaire))

        when:
        def snapshot = AssessmentSnapshot.of(score)

        then:
        snapshot.responses() == 21
        snapshot.overall() == score.overall()
        snapshot.satisfaction() == score.satisfaction()
        MaturityScale.score(snapshot.satisfaction()) == '3.52'
        snapshot.categories()*.categoryId() == score.categories()*.category()*.id()
        snapshot.categories()*.average() == score.categories()*.average()
        snapshot.categories()*.unknownShare() == score.categories()*.unknownShare()
        MaturityScale.score(snapshot.average(score.categories()[0].category().id())) == '2.21'
        snapshot.categories().every { it.unknownShare() >= 0d && it.unknownShare() <= 1d }
    }

    def "a category just below a limit keeps its label once the snapshot is taken"() {
        given: 'question averages 1.5, 2.0 and 17/9 give the category 1.7963, which is Just started'
        def category = new AgileCategory(1L, 'VD', 'Value Delivery', null, 1, true, 0L)
        def questions = (1..3).collect { new AgileQuestion(it as long, 1L, "Q$it", "Question $it", null, null,
                AdxSample.LEVEL_TEXTS, null, true, it, true, 0L) }
        def responses = (0..8).collect { index ->
            new ScoredResponse(3, null, [new ResponseAnswer(1L, [1, 2][index] as Integer),
                                         new ResponseAnswer(2L, index == 0 ? 2 : null),
                                         new ResponseAnswer(3L, index == 0 ? 1 : 2)], [])
        }
        def live = MaturityScore.of(Questionnaire.of([category], questions), responses)

        when:
        def recorded = live.recorded(AssessmentSnapshot.of(live))

        then:
        MaturityScale.score(live.categories()[0].average()) == '1.80'
        live.categories()[0].label() == 'Just started'
        recorded.categories()[0].label() == 'Just started'
        recorded.overallLabel() == live.overallLabel()
        recorded.categories()[0].average() == live.categories()[0].average()
    }

    def "a snapshot of no responses has no scores"() {
        given:
        def questionnaire = AdxSample.questionnaire()

        when:
        def snapshot = AssessmentSnapshot.of(MaturityScore.of(questionnaire, []))

        then:
        snapshot.responses() == 0
        snapshot.overall() == null
        snapshot.satisfaction() == null
        snapshot.categories().every { it.average() == null && it.unknownShare() == 0d }
        snapshot.average(snapshot.categories()[0].categoryId()) == null
    }

    def "the average of a category that was not scored is unknown"() {
        given:
        def snapshot = new AssessmentSnapshot(5, 2.0d, 3.0d, [new CategorySnapshot(1L, 2.5d, 0.1d),
                                                              new CategorySnapshot(2L, null, 0d)])

        expect:
        snapshot.average(1L) == 2.5d
        snapshot.average(2L) == null
        snapshot.average(3L) == null
        new AssessmentSnapshot(0, null, null, null).categories() == []
    }
}
