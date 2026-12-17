package com.bbh.itss.coe.oneview.domain.agile;

import lombok.NoArgsConstructor;

import java.util.List;
import java.util.regex.Pattern;

import static java.util.Locale.ROOT;
import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
public final class SupportNeeds {

    public static final String NONE = "No/Not sure";
    public static final String OTHER = "Other";
    private static final int SHORTEST = 3;
    private static final Pattern NO_SUPPORT =
            Pattern.compile("^(no|not sure|no sure|none|n/a|-|nothing|i don't see|i dont see)\\b");

    public static String trimmed(String text) {
        if (text == null) {
            return "";
        }
        int start = 0;
        int end = text.length();
        while (start < end && blank(text.charAt(start))) {
            start++;
        }
        while (end > start && blank(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    public static boolean none(String text) {
        String answer = trimmed(text).toLowerCase(ROOT);
        return answer.length() < SHORTEST || NO_SUPPORT.matcher(answer).find();
    }

    public static List<String> topics(String text) {
        if (none(text)) {
            return List.of(NONE);
        }
        String answer = " " + text.toLowerCase(ROOT) + " ";
        List<String> named = AgileReference.SUPPORT_TOPICS.stream()
                .filter(topic -> topic.keywords().stream().anyMatch(answer::contains))
                .map(SupportTopic::name)
                .toList();
        return named.isEmpty() ? List.of(OTHER) : named;
    }

    private static boolean blank(char character) {
        return character == '\uFEFF' || Character.isSpaceChar(character) || character >= '\t' && character <= '\r';
    }
}
