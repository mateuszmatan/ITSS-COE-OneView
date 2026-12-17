package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED;
import static java.time.ZoneOffset.UTC;
import static java.util.Comparator.comparing;
import static java.util.Locale.ROOT;
import static org.apache.commons.lang3.StringUtils.trimToEmpty;

public record AssessmentPeriod(String key) {

    public static final String LATEST_KEY = "LATEST";
    public static final AssessmentPeriod LATEST = new AssessmentPeriod(LATEST_KEY);
    public static final String LATEST_LABEL = "Latest assessment";
    public static final String RULE = "choose LATEST or a half-year such as 2026-H2";
    public static final Comparator<AssessmentPeriod> NEWEST_FIRST =
            comparing(AssessmentPeriod::key, Comparator.<String>naturalOrder().reversed());
    private static final Pattern HALF_YEAR = Pattern.compile("^\\d{4}-H[12]$");
    private static final int FIRST_HALF_ENDS = 6;

    public static AssessmentPeriod of(String key) {
        return parse(key).orElseThrow(() -> InvalidRequestException.of("period", RULE));
    }

    public static Optional<AssessmentPeriod> parse(String key) {
        String wanted = trimToEmpty(key).toUpperCase(ROOT);
        if (wanted.isEmpty() || wanted.equals(LATEST_KEY)) {
            return Optional.of(LATEST);
        }
        return HALF_YEAR.matcher(wanted).matches() ? Optional.of(new AssessmentPeriod(wanted)) : Optional.empty();
    }

    public static AssessmentPeriod containing(Instant at) {
        LocalDate day = LocalDate.ofInstant(at, UTC);
        return new AssessmentPeriod(day.getYear() + "-H" + (day.getMonthValue() <= FIRST_HALF_ENDS ? 1 : 2));
    }

    public static List<AssessmentPeriod> choices(Collection<MaturityAssessment> assessments) {
        return Stream.concat(Stream.of(LATEST), assessments.stream()
                        .filter(assessment -> assessment.stage() != CANCELLED)
                        .map(assessment -> containing(assessment.requestedAt()))
                        .distinct()
                        .sorted(NEWEST_FIRST))
                .toList();
    }

    public boolean latest() {
        return LATEST_KEY.equals(key);
    }

    public boolean includes(MaturityAssessment assessment) {
        return latest() || equals(containing(assessment.requestedAt()));
    }

    public String label() {
        return latest() ? LATEST_LABEL : key.replace('-', ' ');
    }
}
