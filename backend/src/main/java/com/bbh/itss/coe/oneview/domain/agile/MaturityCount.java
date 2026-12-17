package com.bbh.itss.coe.oneview.domain.agile;

import java.util.Collection;
import java.util.List;

public record MaturityCount(int level, String label, int products) {

    public static List<MaturityCount> of(Collection<ProductStanding> standings) {
        return AgileReference.LEVELS.stream()
                .map(level -> new MaturityCount(level.level(), level.label(), (int) standings.stream()
                        .filter(standing -> level.label().equals(standing.maturityLabel())).count()))
                .toList();
    }
}
