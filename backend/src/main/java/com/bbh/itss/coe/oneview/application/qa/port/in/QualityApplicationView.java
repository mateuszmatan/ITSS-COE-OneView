package com.bbh.itss.coe.oneview.application.qa.port.in;

import com.bbh.itss.coe.oneview.domain.qa.QualityProfile;
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets;

public record QualityApplicationView(long productId, String code, String name, Long departmentId,
                                     String departmentName, QualityProfile profile, QualityTargets effectiveTargets) {
}
