package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus;

public record AgileApplicationView(long productId, String code, String name, String apolloId, Long departmentId,
                                   String departmentName, String pillar, AgileProfile profile,
                                   AssessmentStatus status) {
}
