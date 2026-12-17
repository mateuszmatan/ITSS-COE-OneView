package com.bbh.itss.coe.oneview.domain.agile;

public record PermissionCell(AgileRole role, AgilePermission permission, boolean allowed, boolean byDefault) {
}
