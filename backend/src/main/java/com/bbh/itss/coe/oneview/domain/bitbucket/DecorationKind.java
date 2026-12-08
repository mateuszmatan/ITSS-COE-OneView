package com.bbh.itss.coe.oneview.domain.bitbucket;

import java.util.Arrays;

import static java.util.Locale.ROOT;
import static org.apache.commons.lang3.StringUtils.trimToEmpty;

public enum DecorationKind {

    BRANCH,

    STATIC,

    DAST;

    public static DecorationKind of(String name) {
        String wanted = trimToEmpty(name).toUpperCase(ROOT);
        return Arrays.stream(values()).filter(kind -> kind.name().equals(wanted)).findFirst().orElse(null);
    }
}
