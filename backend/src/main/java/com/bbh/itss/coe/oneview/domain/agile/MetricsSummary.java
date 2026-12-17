package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;

public record MetricsSummary(List<MetricPerspective> perspectives, List<ImplementedMetric> metrics) {

    public static final MetricsSummary NONE = new MetricsSummary(List.of(), List.of());
    public static final String NOTHING = "-";

    public MetricsSummary {
        perspectives = List.copyOf(emptyIfNull(perspectives));
        metrics = List.copyOf(emptyIfNull(metrics));
    }

    public boolean empty() {
        return linked().isEmpty();
    }

    public List<ImplementedMetric> linked() {
        return metrics.stream().filter(ImplementedMetric::linked).toList();
    }

    public List<List<String>> rows() {
        return linked().stream().map(ImplementedMetric::row).toList();
    }

    public List<String> lines() {
        return linked().stream().map(ImplementedMetric::line).toList();
    }

    public List<List<String>> groups() {
        if (empty()) {
            return List.of();
        }
        return perspectives.stream().map(this::group).toList();
    }

    private List<String> group(MetricPerspective perspective) {
        List<ImplementedMetric> inPerspective = metrics.stream()
                .filter(metric -> metric.perspectives().contains(perspective.name())).toList();
        long implemented = inPerspective.stream().filter(metric -> metric.status() == MetricStatus.IMPLEMENTED)
                .count();
        long planned = inPerspective.stream().filter(metric -> metric.status() == MetricStatus.PLANNED).count();
        String withEvidence = String.join(", ", inPerspective.stream()
                .filter(metric -> !metric.evidence().isEmpty()).map(ImplementedMetric::title).toList());
        return List.of(perspective.name(), implemented + " / " + perspective.metrics(), String.valueOf(planned),
                withEvidence.isEmpty() ? NOTHING : withEvidence);
    }
}
