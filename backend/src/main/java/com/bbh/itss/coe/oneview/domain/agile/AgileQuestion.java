package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import org.apache.commons.lang3.StringUtils;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static java.util.Comparator.comparingInt;
import static java.util.Comparator.naturalOrder;
import static java.util.Comparator.nullsLast;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record AgileQuestion(Long id, Long categoryId, String code, String title, String shortTitle, String help,
                            List<String> levels, String recommendation, boolean teamControlled, int position,
                            boolean active, Long version) {

    public static final int LEVELS = 5;
    public static final int MAX_CODE = AgileCategory.MAX_CODE;
    public static final int MAX_TITLE = 500;
    public static final int MAX_SHORT_TITLE = 200;
    public static final int MAX_HELP = 1000;
    public static final int MAX_LEVEL = 1000;
    public static final int MAX_RECOMMENDATION = 1000;
    public static final String LEVELS_RULE = "give exactly five texts, one for each maturity level from 0 to 4";
    public static final String UNKNOWN_CATEGORY = "choose an existing category";
    public static final String HAS_ANSWERS = "The question has answers; make it inactive instead.";
    public static final Comparator<AgileQuestion> BY_POSITION = comparingInt(AgileQuestion::position)
            .thenComparing(AgileQuestion::id, nullsLast(naturalOrder()));

    public AgileQuestion {
        code = trimToNull(code);
        title = trimToNull(title);
        shortTitle = trimToNull(shortTitle);
        help = trimToNull(help);
        levels = emptyIfNull(levels).stream().map(StringUtils::trimToNull).toList();
        recommendation = trimToNull(recommendation);
    }

    public static AgileQuestion create(Draft draft, Collection<AgileCategory> categories,
                                       Collection<AgileQuestion> existing) {
        int last = existing.stream()
                .filter(other -> Objects.equals(other.categoryId(), draft.categoryId()))
                .mapToInt(AgileQuestion::position).max().orElse(0);
        return new AgileQuestion(null, draft.categoryId(), draft.code(), draft.title(), draft.shortTitle(),
                draft.help(), draft.levels(), draft.recommendation(), getIfNull(draft.teamControlled(), false),
                getIfNull(draft.position(), last + 1), getIfNull(draft.active(), true), null)
                .checked(categories, existing);
    }

    public AgileQuestion change(Long expectedVersion, Draft draft, Collection<AgileCategory> categories,
                                Collection<AgileQuestion> existing) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
        return new AgileQuestion(id, draft.categoryId(), draft.code(), draft.title(), draft.shortTitle(),
                draft.help(), draft.levels(), draft.recommendation(),
                getIfNull(draft.teamControlled(), teamControlled), getIfNull(draft.position(), position),
                getIfNull(draft.active(), active), version).checked(categories, existing);
    }

    public String shortName() {
        return getIfNull(shortTitle, title);
    }

    public AgileQuestion worded(QuestionVariant variant) {
        List<String> texts = IntStream.range(0, levels.size())
                .mapToObj(level -> getIfNull(variant.level(level), levels.get(level)))
                .toList();
        return new AgileQuestion(id, categoryId, code, getIfNull(variant.title(), title), shortTitle,
                getIfNull(variant.help(), help), texts, recommendation, teamControlled, position, active, version);
    }

    private AgileQuestion checked(Collection<AgileCategory> categories, Collection<AgileQuestion> existing) {
        ValidationProblems problems = new ValidationProblems()
                .require("categoryId", categoryId, "choose the category");
        if (categoryId != null && categories.stream().noneMatch(category -> categoryId.equals(category.id()))) {
            problems.add("categoryId", UNKNOWN_CATEGORY);
        }
        problems.require("code", code, "enter the code")
                .fits("code", code, MAX_CODE);
        if (code != null && !code.matches(AgileCategory.CODE_PATTERN)) {
            problems.add("code", AgileCategory.CODE_RULE);
        }
        problems.require("title", title, "enter the title")
                .fits("title", title, MAX_TITLE)
                .fits("shortTitle", shortTitle, MAX_SHORT_TITLE)
                .fits("help", help, MAX_HELP);
        if (levels.size() == LEVELS) {
            IntStream.range(0, LEVELS).forEach(level -> problems
                    .require(levelField(level), levels.get(level), "enter the text of level " + level)
                    .fits(levelField(level), levels.get(level), MAX_LEVEL));
        } else {
            problems.add("levels", LEVELS_RULE);
        }
        problems.fits("recommendation", recommendation, MAX_RECOMMENDATION);
        if (position < 1) {
            problems.add("position", AgileCategory.POSITION_RULE);
        }
        problems.throwIfAny();
        existing.stream()
                .filter(other -> !Objects.equals(other.id(), id) && code.equalsIgnoreCase(other.code()))
                .findFirst()
                .ifPresent(other -> {
                    throw new IllegalStateException("Question code " + other.code() + " is already used by "
                            + other.title() + ".");
                });
        return this;
    }

    static String levelField(int level) {
        return "levels[" + level + "]";
    }

    public record Draft(Long categoryId, String code, String title, String shortTitle, String help,
                        List<String> levels, String recommendation, Boolean teamControlled, Integer position,
                        Boolean active) {
    }
}
