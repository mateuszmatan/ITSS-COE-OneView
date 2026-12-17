package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.DashboardFilter;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

public interface AgileDashboardUseCase {

    AgileExecutiveDashboardView executive(Viewer viewer, DashboardFilter filter);

    AgileDepartmentDashboardView department(Viewer viewer, long departmentId, DashboardFilter filter);

    AgileSummaryView summary(Viewer viewer, Long departmentId, Long productId);
}
