package com.bbh.itss.coe.oneview.domain.agile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AgileFramework {

    SCRUM("Scrum"),
    KANBAN("Kanban"),
    SAFE("SAFe"),
    OTHER("Other");

    private final String label;
}
