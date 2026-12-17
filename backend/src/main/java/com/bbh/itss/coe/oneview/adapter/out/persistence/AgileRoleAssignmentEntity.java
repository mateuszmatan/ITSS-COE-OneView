package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.AgileRole;
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import static jakarta.persistence.EnumType.STRING;
import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_ROLE_ASSIGNMENT")
@NoArgsConstructor(access = PROTECTED)
public class AgileRoleAssignmentEntity extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    private String email;
    @Enumerated(STRING)
    @Column(name = "ROLE_NAME")
    private AgileRole role;
    private String pillar;
    private Long departmentId;
    private Long productId;

    RoleAssignment toDomain() {
        return new RoleAssignment(id, email, role, pillar, departmentId, productId, version());
    }

    void apply(RoleAssignment assignment) {
        email = assignment.email();
        role = assignment.role();
        pillar = assignment.pillar();
        departmentId = assignment.departmentId();
        productId = assignment.productId();
    }
}
