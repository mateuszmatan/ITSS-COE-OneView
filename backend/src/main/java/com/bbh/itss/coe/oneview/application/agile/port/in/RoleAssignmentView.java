package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment;

public record RoleAssignmentView(RoleAssignment assignment, String departmentName, String productName) {

    public String description() {
        return assignment.role().label() + " " + scope();
    }

    private String scope() {
        if (assignment.productId() != null) {
            return "of the product " + productName;
        }
        if (assignment.departmentId() != null) {
            return "of the department " + departmentName;
        }
        return assignment.pillar() == null ? "everywhere" : "of the pillar " + assignment.pillar();
    }
}
