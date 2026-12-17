package com.bbh.itss.coe.oneview.domain.qa;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import static org.apache.commons.lang3.StringUtils.trimToNull;

public record QualityPanelMapping(QualityChart chart, Integer panelId, String dashboardUrl) {

    public QualityPanelMapping {
        dashboardUrl = panelId == null ? null : trimToNull(dashboardUrl);
    }

    public static QualityPanelMapping unmapped(QualityChart chart) {
        return new QualityPanelMapping(chart, null, null);
    }

    public boolean mapped() {
        return panelId != null;
    }

    void check(ValidationProblems problems) {
        if (panelId != null && panelId < 1) {
            problems.add("panelId", "must be 1 or more");
        }
        DashboardAddress.check(problems, "dashboardUrl", dashboardUrl);
    }
}
