package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileRole;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.util.List;
import java.util.Set;

public record AgileAccessView(Viewer viewer, boolean administrator, List<RoleAssignmentView> roles, boolean executive,
                              boolean configure, Set<AgileRole> dashboards) {

    public AgileAccessView(Viewer viewer, boolean administrator, List<RoleAssignmentView> roles, boolean executive,
                           boolean configure) {
        this(viewer, administrator, roles, executive, configure, Set.of());
    }

    public AgileAccessView {
        dashboards = Set.copyOf(dashboards);
    }

    public boolean opensDepartments(RoleAssignmentView role) {
        return dashboards.contains(role.assignment().role());
    }
}
