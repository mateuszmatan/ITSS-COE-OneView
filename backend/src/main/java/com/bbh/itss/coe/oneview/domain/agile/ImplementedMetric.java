package com.bbh.itss.coe.oneview.domain.agile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static java.util.Locale.ROOT;
import static java.util.stream.Collectors.joining;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.apache.commons.lang3.StringUtils.trimToEmpty;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record ImplementedMetric(String code, String title, List<String> perspectives, MetricStatus status,
                                List<MetricEvidence> evidence, String unit, LocalDate measuredOn,
                                BigDecimal value) {

    public ImplementedMetric {
        perspectives = List.copyOf(emptyIfNull(perspectives));
        evidence = List.copyOf(emptyIfNull(evidence));
        unit = trimToNull(unit);
    }

    public boolean linked() {
        return status != MetricStatus.NONE;
    }

    public String current() {
        return value == null ? null : (value.stripTrailingZeros().toPlainString() + " " + trimToEmpty(unit)).trim();
    }

    public List<String> row() {
        String current = current();
        return List.of(String.join(", ", perspectives), code, title, status.label(),
                evidence.stream().map(MetricEvidence::described).collect(joining("\n")),
                current == null ? "" : current, measuredOn == null ? "" : measuredOn.toString());
    }

    public String line() {
        String current = current();
        return title + " - " + status.label().toLowerCase(ROOT)
                + (current == null ? "" : " (current: " + current + ")")
                + (evidence.isEmpty() ? "" : "; evidence: "
                + evidence.stream().map(MetricEvidence::named).collect(joining(", ")));
    }
}
