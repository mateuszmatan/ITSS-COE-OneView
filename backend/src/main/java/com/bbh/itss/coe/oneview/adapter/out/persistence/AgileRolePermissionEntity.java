package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.PermissionEntry;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_ROLE_PERMISSION")
@NoArgsConstructor(access = PROTECTED)
public class AgileRolePermissionEntity {

    @EmbeddedId
    private AgileRolePermissionId id;

    private boolean allowed;

    static AgileRolePermissionEntity of(PermissionEntry entry) {
        AgileRolePermissionEntity entity = new AgileRolePermissionEntity();
        entity.id = idOf(entry);
        entity.allowed = entry.allowed();
        return entity;
    }

    static AgileRolePermissionId idOf(PermissionEntry entry) {
        return new AgileRolePermissionId(entry.role(), entry.permission());
    }

    AgileRolePermissionId id() {
        return id;
    }

    PermissionEntry toDomain() {
        return new PermissionEntry(id.role(), id.permission(), allowed);
    }

    void allow(boolean allowed) {
        this.allowed = allowed;
    }
}
