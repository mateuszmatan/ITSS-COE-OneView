package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.Participation;

import java.util.List;
import java.util.Map;

public interface AgileDashboardRepositoryPort {

    List<MaturityAssessment> findAssessmentsNotCancelled();

    Map<Long, Participation> findParticipation();
}
