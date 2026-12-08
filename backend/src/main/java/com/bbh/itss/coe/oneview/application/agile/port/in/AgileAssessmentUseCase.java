package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileAssessment;
import com.bbh.itss.coe.oneview.domain.agile.AgileDimension;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface AgileAssessmentUseCase {

    List<AgileApplicationView> applications();

    AgileApplicationView application(long productId);

    AgileApplicationView changeProfile(long productId, Long version, AgileProfile changed);

    AgileAssessment recordAssessment(long productId, LocalDate assessedOn, String assessor,
                                     Map<AgileDimension, Integer> levels, String notes);

    AgileAssessment assessment(long assessmentId);

    void deleteAssessment(long assessmentId);
}
