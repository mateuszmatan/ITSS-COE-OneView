package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireSubmission;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.util.List;

public interface AgileQuestionnaireUseCase {

    List<MyQuestionnaireView> mine(Viewer viewer);

    QuestionnaireView questionnaire(String token);

    QuestionnaireView preview(Viewer viewer, long productId);

    List<OutgoingNotification> submit(String token, QuestionnaireSubmission submission);
}
