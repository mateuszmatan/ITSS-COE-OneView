package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;

import static org.apache.commons.lang3.ObjectUtils.getIfNull;

public record CategoryScore(AgileCategory category, List<QuestionScore> questions, Double average, String label,
                            double unknownShare) {

    public CategoryScore {
        questions = List.copyOf(questions);
    }

    static CategoryScore of(AgileCategory category, List<QuestionScore> questions) {
        Double average = MaturityScale.mean(questions.stream().map(QuestionScore::average).toList());
        return new CategoryScore(category, questions, average, MaturityScale.categoryLabel(average),
                getIfNull(MaturityScale.mean(questions.stream().map(QuestionScore::unknownShare).toList()), 0.0));
    }
}
