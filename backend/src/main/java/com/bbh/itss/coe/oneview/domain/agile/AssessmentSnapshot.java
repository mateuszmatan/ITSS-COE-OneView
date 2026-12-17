package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;
import java.util.Objects;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;

public record AssessmentSnapshot(int responses, Double overall, Double satisfaction,
                                 List<CategorySnapshot> categories) {

    public AssessmentSnapshot {
        categories = List.copyOf(emptyIfNull(categories));
    }

    public static AssessmentSnapshot of(MaturityScore score) {
        return new AssessmentSnapshot(score.responses(), score.overall(), score.satisfaction(),
                score.categories().stream()
                        .map(category -> new CategorySnapshot(category.category().id(), category.average(),
                                category.unknownShare()))
                        .toList());
    }

    public Double average(long categoryId) {
        return categories.stream().filter(category -> category.categoryId() == categoryId)
                .map(CategorySnapshot::average).filter(Objects::nonNull).findFirst().orElse(null);
    }
}
