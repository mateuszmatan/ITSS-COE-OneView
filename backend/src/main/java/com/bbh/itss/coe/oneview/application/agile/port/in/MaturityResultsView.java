package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore;
import com.bbh.itss.coe.oneview.domain.agile.Participation;

public record MaturityResultsView(MaturityAssessment assessment, Participation participation, MaturityScore score,
                                  MaturityAssessment previous, boolean texts) {
}
