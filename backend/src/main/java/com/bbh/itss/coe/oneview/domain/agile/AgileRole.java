package com.bbh.itss.coe.oneview.domain.agile;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AgileRole {

    ADMIN("Administrator"),
    EXECUTIVE("Executive / Pillar manager"),
    DEPARTMENT_HEAD("Department head"),
    SYSTEM_OWNER("System owner"),
    TEAM_OWNER("Team owner"),
    TEAM_MEMBER("Team member"),
    AGILE_COACH("Agile coach");

    private final String label;
}
