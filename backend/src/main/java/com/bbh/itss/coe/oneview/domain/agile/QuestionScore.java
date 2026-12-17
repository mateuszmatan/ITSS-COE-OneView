package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;
import java.util.stream.IntStream;

public record QuestionScore(AgileQuestion question, List<Integer> counts, Double average, String label,
                            double unknownShare) {

    public static final int UNKNOWN = AgileQuestion.LEVELS;

    public QuestionScore {
        counts = List.copyOf(counts);
    }

    static QuestionScore of(AgileQuestion question, int[] counts) {
        int known = IntStream.range(0, UNKNOWN).map(level -> counts[level]).sum();
        int answers = known + counts[UNKNOWN];
        Double average = known == 0 ? null
                : (double) IntStream.range(0, UNKNOWN).map(level -> level * counts[level]).sum() / known;
        return new QuestionScore(question, IntStream.of(counts).boxed().toList(), average,
                MaturityScale.questionLabel(average), answers == 0 ? 0 : (double) counts[UNKNOWN] / answers);
    }

    public int answers() {
        return counts.stream().mapToInt(Integer::intValue).sum();
    }

    public int unknownAnswers() {
        return counts.get(UNKNOWN);
    }
}
