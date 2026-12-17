package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.PermissionCell;

import java.util.List;

public record AgileRolesView(List<RoleAssignmentView> assignments, List<PermissionCell> matrix) {
}
