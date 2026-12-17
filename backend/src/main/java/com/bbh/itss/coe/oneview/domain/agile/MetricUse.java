package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.With;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static java.util.Comparator.comparing;
import static java.util.regex.Pattern.UNICODE_CHARACTER_CLASS;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@With
public record MetricUse(long productId, String metricCode, MetricStatus status, String owner,
                        LocalDate implementedSince, String notes, String unit, BigDecimal target,
                        BetterWhen betterWhen, List<MetricEvidence> evidence, List<MetricMeasurement> measurements,
                        Long version, Instant updatedAt) {

    public static final int MAX_OWNER = 200;
    public static final int MAX_NOTES = 4000;
    public static final int MAX_UNIT = 50;
    public static final int MAX_LABEL = 200;
    public static final int MAX_URL = 2000;
    public static final int MAX_EVIDENCE = 50;
    public static final int MAX_INTEGER_DIGITS = 15;
    public static final int MAX_DECIMALS = 4;
    public static final String CHOOSE_STATUS = "choose the status of the metric";
    public static final String ENTER_URL = "enter the address of the evidence";
    public static final String URL_MESSAGE = "must be an http:// or https:// address without spaces, double quotes, "
            + "angle brackets or backslashes";
    public static final String TOO_MANY_LINKS = "may hold at most " + MAX_EVIDENCE + " links";
    public static final String ENTER_VALUE = "enter the measured value";
    public static final String NUMBER_MESSAGE = "must be a number with at most " + MAX_INTEGER_DIGITS
            + " digits before and " + MAX_DECIMALS + " after the decimal point";
    private static final Pattern URL = Pattern.compile("^https?://[^\\s\\x{FEFF}\"\\\\<>]+$",
            UNICODE_CHARACTER_CLASS);

    public MetricUse {
        owner = trimToNull(owner);
        notes = trimToNull(notes);
        unit = trimToNull(unit);
        target = plain(target);
        evidence = List.copyOf(emptyIfNull(evidence));
        measurements = emptyIfNull(measurements).stream().sorted(comparing(MetricMeasurement::date)).toList();
    }

    public static MetricUse none(long productId, String metricCode) {
        return new MetricUse(productId, metricCode, MetricStatus.NONE, null, null, null, null, null, null, List.of(),
                List.of(), null, null);
    }

    public boolean stored() {
        return version != null;
    }

    public MetricUse change(Long expectedVersion, Change changed) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
        ValidationProblems problems = new ValidationProblems();
        problems.require("status", changed.status(), CHOOSE_STATUS)
                .fits("owner", changed.owner(), MAX_OWNER)
                .fits("notes", changed.notes(), MAX_NOTES)
                .fits("unit", changed.unit(), MAX_UNIT);
        number(problems, "target", changed.target());
        List<MetricEvidence> links = emptyIfNull(changed.evidence());
        if (links.size() > MAX_EVIDENCE) {
            problems.add("evidence", TOO_MANY_LINKS);
        }
        for (int index = 0; index < links.size(); index++) {
            evidence(problems.at("evidence[" + index + "]"), links.get(index));
        }
        problems.throwIfAny();
        return new MetricUse(productId, metricCode, changed.status(), changed.owner(), changed.implementedSince(),
                changed.notes(), changed.unit(), changed.target(), changed.betterWhen(), links, measurements, version,
                updatedAt);
    }

    public MetricUse measured(LocalDate date, BigDecimal value) {
        ValidationProblems problems = new ValidationProblems().require("value", value, ENTER_VALUE);
        number(problems, "value", value);
        problems.throwIfAny();
        return withMeasurements(Stream.concat(others(date), Stream.of(new MetricMeasurement(date, value))).toList());
    }

    public Optional<MetricMeasurement> measurement(LocalDate date) {
        return measurements.stream().filter(measurement -> measurement.date().equals(date)).findFirst();
    }

    public MetricUse withoutMeasurement(LocalDate date) {
        return withMeasurements(others(date).toList());
    }

    public Optional<MetricMeasurement> latest() {
        return measurements.isEmpty() ? Optional.empty() : Optional.of(measurements.getLast());
    }

    public ImplementedMetric implemented(MetricsCatalogue catalogue) {
        Optional<MetricMeasurement> latest = latest();
        return new ImplementedMetric(metricCode, catalogue.title(metricCode), catalogue.perspectiveNames(metricCode),
                status, evidence, unit, latest.map(MetricMeasurement::date).orElse(null),
                latest.map(MetricMeasurement::value).orElse(null));
    }

    public String reading(BigDecimal value) {
        String number = plain(value).toPlainString();
        return unit == null ? number : number + " " + unit;
    }

    static BigDecimal plain(BigDecimal value) {
        if (value == null) {
            return null;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }

    private Stream<MetricMeasurement> others(LocalDate date) {
        return measurements.stream().filter(measurement -> !measurement.date().equals(date));
    }

    private static void number(ValidationProblems problems, String field, BigDecimal value) {
        if (value == null) {
            return;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() > MAX_DECIMALS || stripped.precision() - stripped.scale() > MAX_INTEGER_DIGITS) {
            problems.add(field, NUMBER_MESSAGE);
        }
    }

    private static void evidence(ValidationProblems problems, MetricEvidence link) {
        if (link == null || link.url().isEmpty()) {
            problems.add("url", ENTER_URL);
            return;
        }
        problems.fits("url", link.url(), MAX_URL).fits("label", link.label(), MAX_LABEL);
        if (!URL.matcher(link.url()).matches()) {
            problems.add("url", URL_MESSAGE);
        }
    }

    public record Change(MetricStatus status, String owner, LocalDate implementedSince, String notes, String unit,
                         BigDecimal target, BetterWhen betterWhen, List<MetricEvidence> evidence) {
    }
}
