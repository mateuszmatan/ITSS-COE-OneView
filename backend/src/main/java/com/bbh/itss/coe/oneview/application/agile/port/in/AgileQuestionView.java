package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion;

public record AgileQuestionView(AgileQuestion question, int variants) {
}
