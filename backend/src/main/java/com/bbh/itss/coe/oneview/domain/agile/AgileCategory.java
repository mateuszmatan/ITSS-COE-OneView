package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static java.util.Comparator.comparingInt;
import static java.util.Comparator.naturalOrder;
import static java.util.Comparator.nullsLast;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record AgileCategory(Long id, String code, String name, String description, int position, boolean active,
                            Long version) {

    public static final int MAX_CODE = 20;
    public static final int MAX_NAME = 200;
    public static final int MAX_DESCRIPTION = 2000;
    public static final String CODE_PATTERN = "^[A-Za-z0-9][A-Za-z0-9._-]*$";
    public static final String CODE_RULE = "use letters, digits, '.', '_' or '-', starting with a letter or a digit";
    public static final String POSITION_RULE = "must be 1 or more";
    public static final String HAS_QUESTIONS = "The category has questions; move or delete them first.";
    public static final String HAS_RESULTS = "The category has results; make it inactive instead.";
    public static final Comparator<AgileCategory> BY_POSITION = comparingInt(AgileCategory::position)
            .thenComparing(AgileCategory::id, nullsLast(naturalOrder()));

    public AgileCategory {
        code = trimToNull(code);
        name = trimToNull(name);
        description = trimToNull(description);
    }

    public static AgileCategory create(Draft draft, Collection<AgileCategory> existing) {
        int last = existing.stream().mapToInt(AgileCategory::position).max().orElse(0);
        return new AgileCategory(null, draft.code(), draft.name(), draft.description(),
                getIfNull(draft.position(), last + 1), getIfNull(draft.active(), true), null).checked(existing);
    }

    public AgileCategory change(Long expectedVersion, Draft draft, Collection<AgileCategory> existing) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
        return new AgileCategory(id, draft.code(), draft.name(), draft.description(),
                getIfNull(draft.position(), position), getIfNull(draft.active(), active), version).checked(existing);
    }

    private AgileCategory checked(Collection<AgileCategory> existing) {
        ValidationProblems problems = new ValidationProblems()
                .require("code", code, "enter the code")
                .fits("code", code, MAX_CODE);
        if (code != null && !code.matches(CODE_PATTERN)) {
            problems.add("code", CODE_RULE);
        }
        problems.require("name", name, "enter the name")
                .fits("name", name, MAX_NAME)
                .fits("description", description, MAX_DESCRIPTION);
        if (position < 1) {
            problems.add("position", POSITION_RULE);
        }
        problems.throwIfAny();
        existing.stream()
                .filter(other -> !Objects.equals(other.id(), id) && code.equalsIgnoreCase(other.code()))
                .findFirst()
                .ifPresent(other -> {
                    throw new IllegalStateException("Category code " + other.code() + " is already used by "
                            + other.name() + ".");
                });
        return this;
    }

    public record Draft(String code, String name, String description, Integer position, Boolean active) {
    }
}
