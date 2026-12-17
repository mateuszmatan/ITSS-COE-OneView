package com.bbh.itss.coe.oneview.application.qa.port.in;

import com.bbh.itss.coe.oneview.domain.qa.QualityDefaults;
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana;
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping;
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile;
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets;

import java.util.List;

public interface QualityManagementUseCase {

    QualityDefaults defaults();

    QualityDefaults changeDefaults(Long version, QualityTargets targets);

    List<QualityApplicationView> applications();

    QualityApplicationView application(long productId);

    QualityApplicationView change(long productId, Long version, QualityProfile changed);

    List<QualityBusinessServiceView> businessServices();

    QualityBusinessServiceView businessService(long departmentId);

    QualityBusinessServiceView changeBusinessService(long departmentId, Long version, String lineOfBusiness);

    QualityGrafana grafana();

    QualityGrafana changeGrafana(Long version, String dashboardUrl, String variable, List<QualityPanelMapping> panels);
}
