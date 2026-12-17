package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileCategory;

import java.util.List;

public record AgileCategoryView(AgileCategory category, List<AgileQuestionView> questions) {

    public AgileCategoryView {
        questions = List.copyOf(questions);
    }
}
