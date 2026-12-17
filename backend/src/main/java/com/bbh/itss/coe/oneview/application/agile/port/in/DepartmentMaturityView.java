package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileTotals;

public record DepartmentMaturityView(Long departmentId, String name, String pillar, AgileTotals totals) {

    public static final String NO_DEPARTMENT = "No department";
}
