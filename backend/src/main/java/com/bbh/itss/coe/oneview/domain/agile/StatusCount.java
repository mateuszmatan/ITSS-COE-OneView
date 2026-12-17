package com.bbh.itss.coe.oneview.domain.agile;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

public record StatusCount(AssessmentStatus status, int products) {

    public static List<StatusCount> of(Collection<ProductStanding> standings) {
        return Arrays.stream(AssessmentStatus.values())
                .map(status -> new StatusCount(status,
                        (int) standings.stream().filter(standing -> standing.status() == status).count()))
                .toList();
    }
}
