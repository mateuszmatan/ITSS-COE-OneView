package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.Participation;

public record AssessmentView(MaturityAssessment assessment, AssessmentStatus status, Participation participation,
                             boolean resultsVisible, Double overallScore, Double satisfaction, int reports) {

    public boolean thresholdReached() {
        return assessment.thresholdReached(participation);
    }

    public int responsesNeeded() {
        return assessment.responsesNeeded(participation);
    }
}
