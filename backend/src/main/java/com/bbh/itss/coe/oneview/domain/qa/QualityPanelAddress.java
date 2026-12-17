package com.bbh.itss.coe.oneview.domain.qa;

import lombok.NoArgsConstructor;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.stream.Collectors.joining;
import static lombok.AccessLevel.PRIVATE;
import static org.apache.commons.lang3.CharUtils.isAsciiAlphanumeric;
import static org.apache.commons.lang3.StringUtils.substringAfter;
import static org.apache.commons.lang3.StringUtils.substringBefore;

@NoArgsConstructor(access = PRIVATE)
public final class QualityPanelAddress {

    private static final String DASHBOARD_SEGMENT = "/d/";
    private static final String PANEL_SEGMENT = "/d-solo/";
    private static final String THEME = "light";
    private static final String PLAIN_SYMBOLS = "-._~:";
    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    public static String embed(String dashboard, Integer panelId, String variable, String apolloId,
                               QualityRange range) {
        if (dashboard == null || panelId == null) {
            return null;
        }
        String location = location(dashboard);
        int root = location.indexOf('/', location.indexOf("://") + 3);
        int segment = root < 0 ? -1 : location.indexOf(DASHBOARD_SEGMENT, root);
        if (segment < 0) {
            return null;
        }
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("panelId", String.valueOf(panelId));
        parameters.putAll(scope(variable, apolloId, range));
        parameters.put("theme", THEME);
        return location.substring(0, segment) + PANEL_SEGMENT
                + location.substring(segment + DASHBOARD_SEGMENT.length()) + query(dashboard, parameters);
    }

    public static String dashboard(String dashboard, String variable, String apolloId, QualityRange range) {
        return dashboard == null ? null : location(dashboard) + query(dashboard, scope(variable, apolloId, range));
    }

    private static Map<String, String> scope(String variable, String apolloId, QualityRange range) {
        Map<String, String> parameters = new LinkedHashMap<>();
        if (apolloId != null) {
            parameters.put("var-" + encode(variable), encode(apolloId));
        }
        parameters.put("from", "now-" + range.code());
        parameters.put("to", "now");
        return parameters;
    }

    private static String location(String address) {
        return substringBefore(substringBefore(address, "#"), "?");
    }

    private static String query(String address, Map<String, String> parameters) {
        Stream<String> kept = Arrays.stream(substringAfter(substringBefore(address, "#"), "?").split("&"))
                .filter(StringUtils::isNotEmpty)
                .filter(parameter -> !parameters.containsKey(substringBefore(parameter, "=")));
        Stream<String> added = parameters.entrySet().stream().map(entry -> entry.getKey() + "=" + entry.getValue());
        return "?" + Stream.concat(kept, added).collect(joining("&"));
    }

    private static String encode(String value) {
        StringBuilder encoded = new StringBuilder();
        for (byte b : value.getBytes(UTF_8)) {
            int c = b & 0xFF;
            if (isAsciiAlphanumeric((char) c) || (c < 0x80 && PLAIN_SYMBOLS.indexOf(c) >= 0)) {
                encoded.append((char) c);
            } else {
                encoded.append('%').append(HEX[c >> 4]).append(HEX[c & 0xF]);
            }
        }
        return encoded.toString();
    }
}
