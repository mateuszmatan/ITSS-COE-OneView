package com.bbh.itss.coe.oneview.application.qa.port.in;

import com.bbh.itss.coe.oneview.domain.qa.QualityTotals;

public record QualityBusinessServiceRow(Long departmentId, String name, String lineOfBusiness, QualityTotals totals) {

    public static final String NO_BUSINESS_SERVICE = "No business service";
}
