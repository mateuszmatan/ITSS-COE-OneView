package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgileRole;

public record RoleAssignmentCommand(String email, AgileRole role, String pillar, Long departmentId, Long productId) {
}
