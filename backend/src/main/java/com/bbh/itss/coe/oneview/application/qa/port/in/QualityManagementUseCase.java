package com.bbh.itss.coe.oneview.application.qa.port.in;

import com.bbh.itss.coe.oneview.domain.qa.QualityDefaults;
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile;
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets;

import java.util.List;

public interface QualityManagementUseCase {

    QualityDefaults defaults();

    QualityDefaults changeDefaults(Long version, QualityTargets targets);

    List<QualityApplicationView> applications();

    QualityApplicationView application(long productId);

    QualityApplicationView change(long productId, Long version, QualityProfile changed);
}
