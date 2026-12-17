package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix;
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment;

import java.util.List;
import java.util.Optional;

public interface AgileAccessRepositoryPort {

    List<RoleAssignment> findAssignments();

    List<RoleAssignment> findAssignmentsOf(String email);

    Optional<RoleAssignment> loadAssignment(long id);

    RoleAssignment saveAssignment(RoleAssignment assignment);

    void deleteAssignment(long id);

    PermissionMatrix loadMatrix();

    PermissionMatrix saveMatrix(PermissionMatrix matrix);
}
