package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;

public record QuestionnaireCategory(AgileCategory category, List<AgileQuestion> questions) {

    public QuestionnaireCategory {
        questions = List.copyOf(questions);
    }
}
