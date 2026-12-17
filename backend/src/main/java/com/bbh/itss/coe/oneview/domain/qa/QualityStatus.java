package com.bbh.itss.coe.oneview.domain.qa;

import java.math.BigDecimal;
import java.util.Collection;

import static java.math.BigDecimal.ZERO;
import static java.util.Comparator.naturalOrder;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;

public enum QualityStatus {

    ON_TARGET,
    NEEDS_ATTENTION,
    AT_RISK,
    NO_DATA;

    public static final int AT_RISK_MARGIN = 10;

    public static QualityStatus of(QualityFigures figures, QualityTargets targets) {
        if (figures.testExecutions() == 0) {
            return NO_DATA;
        }
        BigDecimal passRate = getIfNull(figures.passRate(), ZERO);
        BigDecimal coverage = getIfNull(figures.automationCoverage(), ZERO);
        if (figures.criticalDefects() > targets.maxCriticalDefects()
                || below(passRate, targets.passRatePercent() - AT_RISK_MARGIN)) {
            return AT_RISK;
        }
        if (below(passRate, targets.passRatePercent()) || below(coverage, targets.coveragePercent())) {
            return NEEDS_ATTENTION;
        }
        return ON_TARGET;
    }

    public static QualityStatus worst(Collection<QualityStatus> statuses) {
        return statuses.stream().filter(status -> status != NO_DATA).max(naturalOrder()).orElse(NO_DATA);
    }

    private static boolean below(BigDecimal value, int target) {
        return value.compareTo(BigDecimal.valueOf(target)) < 0;
    }
}
