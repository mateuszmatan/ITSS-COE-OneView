package com.bbh.itss.coe.oneview.application.qa.port.in;

import com.bbh.itss.coe.oneview.domain.qa.QualityRange;
import com.bbh.itss.coe.oneview.domain.qa.QualitySource;
import com.bbh.itss.coe.oneview.domain.qa.QualityTotals;
import com.bbh.itss.coe.oneview.domain.qa.QualityTrendPoint;

import java.util.List;

public record QualityDashboardView(QualityRange range, QualitySource source, List<String> linesOfBusiness,
                                   QualityTotals totals, List<QualityTrendPoint> trend,
                                   List<QualityBusinessServiceRow> businessServices) {
}
