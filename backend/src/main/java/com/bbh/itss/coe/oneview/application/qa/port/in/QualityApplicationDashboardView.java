package com.bbh.itss.coe.oneview.application.qa.port.in;

import com.bbh.itss.coe.oneview.domain.qa.DefectSeverity;
import com.bbh.itss.coe.oneview.domain.qa.QualityPanel;
import com.bbh.itss.coe.oneview.domain.qa.QualityRange;
import com.bbh.itss.coe.oneview.domain.qa.QualitySource;
import com.bbh.itss.coe.oneview.domain.qa.QualityTotals;
import com.bbh.itss.coe.oneview.domain.qa.QualityTrendPoint;

import java.util.List;
import java.util.Map;

public record QualityApplicationDashboardView(QualityRange range, QualitySource source,
                                              QualityApplicationView application, QualityTotals totals,
                                              List<QualityTrendPoint> trend,
                                              Map<DefectSeverity, Long> defectsBySeverity,
                                              List<QualityPanel> panels) {
}
