package com.bbh.itss.coe.oneview.domain.agile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum MetricStatus {

    NONE("Not implemented"),
    PLANNED("Planned / in progress"),
    IMPLEMENTED("Implemented");

    private final String label;
}
