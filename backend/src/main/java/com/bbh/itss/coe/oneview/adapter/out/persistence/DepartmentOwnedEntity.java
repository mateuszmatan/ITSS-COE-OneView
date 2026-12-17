package com.bbh.itss.coe.oneview.adapter.out.persistence;

import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import org.springframework.data.domain.Persistable;

import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;

@MappedSuperclass
public abstract class DepartmentOwnedEntity extends AuditedEntity implements Persistable<Long> {

    @Id
    private Long departmentId;

    protected DepartmentOwnedEntity() {
    }

    protected DepartmentOwnedEntity(long departmentId) {
        this.departmentId = departmentId;
    }

    @Override
    public Long getId() {
        return departmentId;
    }

    @Override
    public boolean isNew() {
        return createdAt() == null;
    }

    void requireVersion(Long expected) {
        if (!Objects.equals(isNew() ? null : version(), expected)) {
            throw staleVersion();
        }
    }
}
