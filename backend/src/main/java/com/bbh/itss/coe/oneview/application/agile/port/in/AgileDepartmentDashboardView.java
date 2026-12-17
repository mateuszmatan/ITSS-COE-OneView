package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgilePermission;
import com.bbh.itss.coe.oneview.domain.agile.AgileTotals;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentPeriod;
import com.bbh.itss.coe.oneview.domain.agile.CategoryAverage;
import com.bbh.itss.coe.oneview.domain.agile.DepartmentScope;
import com.bbh.itss.coe.oneview.domain.agile.StatusCount;

import java.util.List;
import java.util.Set;

public record AgileDepartmentDashboardView(DepartmentScope department, AssessmentPeriod period,
                                           List<AssessmentPeriod> periods, AgileTotals totals,
                                           List<StatusCount> statusDistribution, List<CategoryAverage> categories,
                                           List<ProductMaturityView> products, Set<AgilePermission> permissions,
                                           boolean sample) {

    public AgileDepartmentDashboardView {
        periods = List.copyOf(periods);
        statusDistribution = List.copyOf(statusDistribution);
        categories = List.copyOf(categories);
        products = List.copyOf(products);
    }
}
