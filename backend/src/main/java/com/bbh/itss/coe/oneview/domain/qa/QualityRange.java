package com.bbh.itss.coe.oneview.domain.qa;

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static java.time.temporal.ChronoUnit.DAYS;
import static java.time.temporal.ChronoUnit.MONTHS;
import static java.time.temporal.ChronoUnit.WEEKS;
import static java.util.stream.Collectors.joining;
import static org.apache.commons.lang3.StringUtils.trimToEmpty;

@Getter
@RequiredArgsConstructor
public enum QualityRange {

    DAYS_7(7, DAYS),
    DAYS_30(30, DAYS),
    DAYS_90(90, WEEKS),
    DAYS_180(180, WEEKS),
    DAYS_365(365, MONTHS);

    public static final QualityRange DEFAULT = DAYS_30;

    private final int days;
    private final ChronoUnit bucket;

    public static QualityRange of(String code) {
        String wanted = trimToEmpty(code);
        if (wanted.isEmpty()) {
            return DEFAULT;
        }
        return Arrays.stream(values()).filter(range -> range.code().equals(wanted)).findFirst()
                .orElseThrow(() -> InvalidRequestException.of("range", "use one of "
                        + Arrays.stream(values()).map(QualityRange::code).collect(joining(", "))));
    }

    public String code() {
        return days + "d";
    }

    public LocalDate start(LocalDate today) {
        return today.minusDays(days - 1L);
    }

    public List<Bucket> buckets(LocalDate today) {
        LocalDate start = start(today);
        List<Bucket> newestFirst = new ArrayList<>();
        for (int back = 0; !today.minus(back, bucket).isBefore(start); back++) {
            LocalDate before = today.minus(back + 1L, bucket);
            newestFirst.add(new Bucket(before.isBefore(start) ? start : before.plusDays(1), today.minus(back, bucket)));
        }
        return List.copyOf(newestFirst.reversed());
    }

    public record Bucket(LocalDate from, LocalDate to) {

        public Stream<LocalDate> days() {
            return from.datesUntil(to.plusDays(1));
        }
    }
}
