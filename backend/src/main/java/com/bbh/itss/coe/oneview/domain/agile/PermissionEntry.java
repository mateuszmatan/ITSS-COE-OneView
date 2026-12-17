package com.bbh.itss.coe.oneview.domain.agile;

public record PermissionEntry(AgileRole role, AgilePermission permission, Boolean allowed) {
}
