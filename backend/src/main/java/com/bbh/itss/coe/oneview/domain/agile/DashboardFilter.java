package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.Arrays;
import java.util.Optional;

import static java.util.Locale.ROOT;
import static java.util.stream.Collectors.joining;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;
import static org.apache.commons.lang3.StringUtils.trimToEmpty;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record DashboardFilter(String pillar, AssessmentPeriod period, AssessmentStatus status) {

    public static final DashboardFilter ALL = new DashboardFilter(null, AssessmentPeriod.LATEST, null);
    public static final String STATUS_RULE = "use one of " + Arrays.stream(AssessmentStatus.values())
            .map(AssessmentStatus::name).collect(joining(", "));

    public DashboardFilter {
        pillar = trimToNull(pillar);
        period = getIfNull(period, AssessmentPeriod.LATEST);
    }

    public static DashboardFilter of(String pillar, String period, String status) {
        ValidationProblems problems = new ValidationProblems();
        Optional<AssessmentPeriod> chosen = AssessmentPeriod.parse(period);
        if (chosen.isEmpty()) {
            problems.add("period", AssessmentPeriod.RULE);
        }
        String wanted = trimToEmpty(status).toUpperCase(ROOT);
        Optional<AssessmentStatus> shown = Arrays.stream(AssessmentStatus.values())
                .filter(candidate -> candidate.name().equals(wanted)).findFirst();
        if (!wanted.isEmpty() && shown.isEmpty()) {
            problems.add("status", STATUS_RULE);
        }
        problems.throwIfAny();
        return new DashboardFilter(pillar, chosen.orElseThrow(), shown.orElse(null));
    }

    public boolean showsPillar(String pillarOfDepartment) {
        return pillar == null || pillar.equals(pillarOfDepartment);
    }

    public boolean showsStatus(AssessmentStatus statusOfProduct) {
        return status == null || status == statusOfProduct;
    }
}
