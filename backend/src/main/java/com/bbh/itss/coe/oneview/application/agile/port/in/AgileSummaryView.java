package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileTotals;

public record AgileSummaryView(int notTakingPart, AgileTotals totals, boolean sample) {
}
