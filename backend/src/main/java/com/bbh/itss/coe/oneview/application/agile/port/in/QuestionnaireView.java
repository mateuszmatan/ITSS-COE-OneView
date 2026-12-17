package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.Questionnaire;
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState;

import java.time.LocalDate;

public record QuestionnaireView(String token, QuestionnaireState state, String productName, String teamName,
                                String departmentName, String pillar, LocalDate dueOn, Questionnaire questionnaire) {
}
