package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileTotals;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentPeriod;
import com.bbh.itss.coe.oneview.domain.agile.CategoryAverage;
import com.bbh.itss.coe.oneview.domain.agile.CompletionMonth;
import com.bbh.itss.coe.oneview.domain.agile.MaturityCount;
import com.bbh.itss.coe.oneview.domain.agile.StatusCount;

import java.util.List;

public record AgileExecutiveDashboardView(AssessmentPeriod period, List<AssessmentPeriod> periods,
                                          List<String> pillars, AgileTotals totals,
                                          List<StatusCount> statusDistribution, List<CategoryAverage> categories,
                                          List<DepartmentMaturityView> maturityByDepartment,
                                          List<CompletionMonth> completionTrend,
                                          List<DepartmentMaturityView> departments,
                                          List<MaturityCount> maturityDistribution, boolean sample) {

    public AgileExecutiveDashboardView {
        periods = List.copyOf(periods);
        pillars = List.copyOf(pillars);
        statusDistribution = List.copyOf(statusDistribution);
        categories = List.copyOf(categories);
        maturityByDepartment = List.copyOf(maturityByDepartment);
        completionTrend = List.copyOf(completionTrend);
        departments = List.copyOf(departments);
        maturityDistribution = List.copyOf(maturityDistribution);
    }
}
