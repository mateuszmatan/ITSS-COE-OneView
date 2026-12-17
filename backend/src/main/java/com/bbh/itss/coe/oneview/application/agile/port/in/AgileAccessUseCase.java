package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.PermissionEntry;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.util.List;

public interface AgileAccessUseCase {

    AgileAccessView access(Viewer viewer);

    List<String> people(Viewer actual);

    AgileRolesView roles(Viewer viewer);

    RoleAssignmentView assignment(Viewer viewer, long id);

    RoleAssignmentView assign(Viewer viewer, RoleAssignmentCommand command);

    RoleAssignmentView changeAssignment(Viewer viewer, long id, Long version, RoleAssignmentCommand command);

    void removeAssignment(Viewer viewer, long id);

    AgileRolesView changeMatrix(Viewer viewer, List<PermissionEntry> entries);
}
