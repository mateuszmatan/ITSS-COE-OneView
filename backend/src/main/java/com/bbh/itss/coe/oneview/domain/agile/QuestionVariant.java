package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import org.apache.commons.lang3.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.bbh.itss.coe.oneview.domain.agile.AgileQuestion.LEVELS;
import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record QuestionVariant(long questionId, long departmentId, String title, String help, List<String> levels,
                              Long version) {

    public static final String LEVELS_RULE = "give exactly five texts, one for each maturity level from 0 to 4;"
            + " leave a text empty to keep the common one";
    public static final String NO_TEXT = "enter at least one text of the department's own, or remove its wording";

    public QuestionVariant {
        title = trimToNull(title);
        help = trimToNull(help);
        levels = levels == null ? Collections.<String>nCopies(LEVELS, null)
                : levels.stream().map(StringUtils::trimToNull).toList();
    }

    public static QuestionVariant none(long questionId, long departmentId) {
        return new QuestionVariant(questionId, departmentId, null, null, null, null);
    }

    public QuestionVariant change(Long expectedVersion, Wording wording) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
        QuestionVariant next = new QuestionVariant(questionId, departmentId, wording.title(), wording.help(),
                wording.levels(), version);
        ValidationProblems problems = new ValidationProblems()
                .fits("title", next.title(), AgileQuestion.MAX_TITLE)
                .fits("help", next.help(), AgileQuestion.MAX_HELP);
        if (next.levels().size() != LEVELS) {
            problems.add("levels", LEVELS_RULE);
        } else if (next.ownTexts().isEmpty()) {
            problems.add("texts", NO_TEXT);
        } else {
            IntStream.range(0, LEVELS).forEach(level -> problems.fits(AgileQuestion.levelField(level),
                    next.level(level), AgileQuestion.MAX_LEVEL));
        }
        problems.throwIfAny();
        return next;
    }

    public String level(int level) {
        return level < levels.size() ? levels.get(level) : null;
    }

    public List<String> ownTexts() {
        return Stream.concat(Stream.of(title == null ? null : "title", help == null ? null : "help"),
                        IntStream.range(0, levels.size()).mapToObj(level -> levels.get(level) == null ? null
                                : "level " + level))
                .filter(Objects::nonNull)
                .toList();
    }

    public record Wording(String title, String help, List<String> levels) {
    }
}
