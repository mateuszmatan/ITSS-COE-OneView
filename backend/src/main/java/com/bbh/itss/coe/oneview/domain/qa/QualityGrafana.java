package com.bbh.itss.coe.oneview.domain.qa;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.apache.commons.lang3.ObjectUtils.firstNonNull;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record QualityGrafana(String dashboardUrl, String variable, List<QualityPanelMapping> panels, Long version) {

    public static final String DEFAULT_VARIABLE = "apollo_id";
    public static final int MAX_VARIABLE = 100;
    public static final String VARIABLE_RULE = "use letters, digits or '_', as in the name of the dashboard variable";
    public static final QualityGrafana NONE = new QualityGrafana(null, null, List.of(), null);
    private static final Pattern VARIABLE = Pattern.compile("^[A-Za-z0-9_]+$");

    public QualityGrafana {
        dashboardUrl = trimToNull(dashboardUrl);
        variable = trimToNull(variable);
        panels = everyChart(panels);
    }

    public QualityGrafana change(Long expectedVersion, String changedDashboardUrl, String changedVariable,
                                 List<QualityPanelMapping> changedPanels) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
        String nextDashboardUrl = trimToNull(changedDashboardUrl);
        String nextVariable = trimToNull(changedVariable);
        ValidationProblems problems = new ValidationProblems();
        DashboardAddress.check(problems, "dashboardUrl", nextDashboardUrl);
        problems.fits("variable", nextVariable, MAX_VARIABLE);
        if (nextVariable != null && !VARIABLE.matcher(nextVariable).matches()) {
            problems.add("variable", VARIABLE_RULE);
        }
        List<QualityPanelMapping> nextPanels = merged(emptyIfNull(changedPanels), problems);
        problems.throwIfAny();
        return new QualityGrafana(nextDashboardUrl, nextVariable, nextPanels, version);
    }

    public String effectiveVariable() {
        return getIfNull(variable, DEFAULT_VARIABLE);
    }

    public List<QualityPanelMapping> mappedPanels() {
        return panels.stream().filter(QualityPanelMapping::mapped).toList();
    }

    public List<QualityPanel> panelsOf(String applicationDashboardUrl, String apolloId, QualityRange range) {
        return panels.stream().map(panel -> {
            String dashboard = firstNonNull(panel.dashboardUrl(), applicationDashboardUrl, dashboardUrl);
            return new QualityPanel(panel.chart(),
                    QualityPanelAddress.embed(dashboard, panel.panelId(), effectiveVariable(), apolloId, range),
                    QualityPanelAddress.dashboard(dashboard, effectiveVariable(), apolloId, range));
        }).toList();
    }

    private List<QualityPanelMapping> merged(List<QualityPanelMapping> changes, ValidationProblems problems) {
        Map<QualityChart, QualityPanelMapping> next = byChart(panels);
        Set<QualityChart> named = EnumSet.noneOf(QualityChart.class);
        for (int i = 0; i < changes.size(); i++) {
            QualityPanelMapping change = changes.get(i);
            ValidationProblems at = problems.at("panels[" + i + "]");
            if (change == null || change.chart() == null) {
                at.add("chart", "choose the chart");
            } else if (!named.add(change.chart())) {
                at.add("chart", "is listed more than once");
            } else {
                change.check(at);
                next.put(change.chart(), change);
            }
        }
        return List.copyOf(next.values());
    }

    private static List<QualityPanelMapping> everyChart(List<QualityPanelMapping> panels) {
        Map<QualityChart, QualityPanelMapping> known = byChart(emptyIfNull(panels));
        return Arrays.stream(QualityChart.values())
                .map(chart -> known.getOrDefault(chart, QualityPanelMapping.unmapped(chart)))
                .toList();
    }

    private static Map<QualityChart, QualityPanelMapping> byChart(List<QualityPanelMapping> panels) {
        Map<QualityChart, QualityPanelMapping> byChart = new EnumMap<>(QualityChart.class);
        panels.forEach(panel -> byChart.put(panel.chart(), panel));
        return byChart;
    }
}
