package com.bbh.itss.coe.oneview.application.qa.port.in;

import com.bbh.itss.coe.oneview.domain.qa.QualityTotals;

public record QualityApplicationRow(long productId, String name, String code, String apolloId, QualityTotals totals) {
}
