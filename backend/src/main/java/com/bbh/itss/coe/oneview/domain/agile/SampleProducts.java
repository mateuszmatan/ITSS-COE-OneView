package com.bbh.itss.coe.oneview.domain.agile;

import lombok.NoArgsConstructor;

import java.util.Collection;
import java.util.Locale;

import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
public final class SampleProducts {

    public static final String CODE_PREFIX = "SAMPLE-";

    public static boolean isSample(String code) {
        return code != null && code.toUpperCase(Locale.ROOT).startsWith(CODE_PREFIX);
    }

    public static boolean anySample(Collection<String> codes) {
        return codes.stream().anyMatch(SampleProducts::isSample);
    }
}
