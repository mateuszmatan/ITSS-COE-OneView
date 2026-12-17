package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.AgilePermission;
import com.bbh.itss.coe.oneview.domain.agile.AgileRole;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Enumerated;

import java.io.Serializable;

import static jakarta.persistence.EnumType.STRING;

@Embeddable
public record AgileRolePermissionId(@Enumerated(STRING) @Column(name = "ROLE_NAME") AgileRole role,
                                    @Enumerated(STRING) AgilePermission permission) implements Serializable {
}
