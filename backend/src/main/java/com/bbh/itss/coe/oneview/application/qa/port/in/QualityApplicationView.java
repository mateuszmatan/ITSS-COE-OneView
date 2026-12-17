package com.bbh.itss.coe.oneview.application.qa.port.in;

import com.bbh.itss.coe.oneview.domain.qa.QualityProfile;
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets;

public record QualityApplicationView(long productId, String code, String name, String apolloId, Long departmentId,
                                     String departmentName, String lineOfBusiness, QualityProfile profile,
                                     QualityTargets effectiveTargets) {
}
