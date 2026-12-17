package com.bbh.itss.coe.oneview.domain.agile;

import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;

import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
public final class MaturityScale {

    public static final String NOT_AVAILABLE = "n/a";
    public static final List<Double> QUESTION_LIMITS = List.of(0.6, 1.6, 2.6, 3.6);
    public static final List<Double> CATEGORY_LIMITS = List.of(0.8, 1.8, 2.8, 3.8);
    private static final int HUNDREDTHS = 2;
    private static final int STORED_DECIMALS = 6;
    private static final double TENTHS_OF_PERCENT = 1000.0;

    public static MaturityLevel ofQuestion(Double average) {
        return level(average, QUESTION_LIMITS);
    }

    public static MaturityLevel ofCategory(Double average) {
        return level(average, CATEGORY_LIMITS);
    }

    public static String questionLabel(Double average) {
        return label(ofQuestion(average));
    }

    public static String categoryLabel(Double average) {
        return label(ofCategory(average));
    }

    public static Double mean(Collection<Double> values) {
        double[] known = values.stream().filter(MaturityScale::known).mapToDouble(Double::doubleValue).toArray();
        if (known.length == 0) {
            return null;
        }
        double sum = 0;
        for (double value : known) {
            sum += value;
        }
        return sum / known.length;
    }

    public static Double rounded(Double value) {
        return known(value) ? Math.round(value * 100) / 100.0 : null;
    }

    public static double percent(double share) {
        return Math.round(share * TENTHS_OF_PERCENT) / 10.0;
    }

    public static String score(Double value) {
        return known(value) ? BigDecimal.valueOf(Math.round(value * 100), HUNDREDTHS).toPlainString() : NOT_AVAILABLE;
    }

    public static String share(Double value) {
        return known(value) ? Math.round(value * 100) + "%" : NOT_AVAILABLE;
    }

    private static boolean known(Double value) {
        return value != null && !value.isNaN();
    }

    private static MaturityLevel level(Double average, List<Double> limits) {
        if (!known(average)) {
            return null;
        }
        double stored = BigDecimal.valueOf(average).setScale(STORED_DECIMALS, RoundingMode.HALF_UP).doubleValue();
        return AgileReference.level((int) limits.stream().filter(limit -> stored >= limit).count());
    }

    private static String label(MaturityLevel level) {
        return level == null ? null : level.label();
    }
}
