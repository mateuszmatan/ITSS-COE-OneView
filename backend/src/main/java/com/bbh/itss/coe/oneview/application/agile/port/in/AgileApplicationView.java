package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileAssessment;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;

import java.util.List;

public record AgileApplicationView(long productId, String code, String name, Long departmentId, String departmentName,
                                   AgileProfile profile, List<AgileAssessment> assessments) {
}
