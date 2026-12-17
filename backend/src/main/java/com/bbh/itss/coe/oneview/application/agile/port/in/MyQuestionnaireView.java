package com.bbh.itss.coe.oneview.application.agile.port.in;

import java.time.LocalDate;

public record MyQuestionnaireView(String token, long productId, String productName, String teamName,
                                  String departmentName, LocalDate dueOn) {
}
