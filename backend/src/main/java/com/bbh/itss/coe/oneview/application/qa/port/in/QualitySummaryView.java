package com.bbh.itss.coe.oneview.application.qa.port.in;

import com.bbh.itss.coe.oneview.domain.qa.QualitySource;
import com.bbh.itss.coe.oneview.domain.qa.QualityTotals;

public record QualitySummaryView(QualitySource source, int applications, int notSetUp, QualityTotals totals) {
}
