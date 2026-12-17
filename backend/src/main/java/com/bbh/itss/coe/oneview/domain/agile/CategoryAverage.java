package com.bbh.itss.coe.oneview.domain.agile;

import java.util.Collection;
import java.util.List;

public record CategoryAverage(AgileCategory category, Double average, Double comparison) {

    public static List<CategoryAverage> of(Collection<AgileCategory> categories,
                                           Collection<ProductStanding> standings) {
        return categories.stream()
                .filter(AgileCategory::active)
                .sorted(AgileCategory.BY_POSITION)
                .map(category -> new CategoryAverage(category, average(category, standings), null))
                .toList();
    }

    public static List<CategoryAverage> of(Collection<AgileCategory> categories, Collection<ProductStanding> standings,
                                           Collection<ProductStanding> compared) {
        return of(categories, standings).stream()
                .map(average -> new CategoryAverage(average.category(), average.average(),
                        average(average.category(), compared)))
                .toList();
    }

    private static Double average(AgileCategory category, Collection<ProductStanding> standings) {
        return MaturityScale.mean(standings.stream()
                .map(standing -> standing.categoryAverage(category.id()))
                .toList());
    }
}
