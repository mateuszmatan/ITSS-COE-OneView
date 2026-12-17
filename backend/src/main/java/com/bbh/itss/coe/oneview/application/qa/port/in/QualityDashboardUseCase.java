package com.bbh.itss.coe.oneview.application.qa.port.in;

import com.bbh.itss.coe.oneview.domain.qa.QualityRange;

public interface QualityDashboardUseCase {

    QualityDashboardView dashboard(QualityRange range, String lineOfBusiness);

    QualityBusinessServiceDashboardView businessService(long departmentId, QualityRange range);

    QualityApplicationDashboardView application(long productId, QualityRange range);

    QualitySummaryView summary(Long departmentId, Long productId);
}
