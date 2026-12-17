package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_DEPARTMENT")
@NoArgsConstructor(access = PROTECTED)
public class AgileDepartmentEntity extends DepartmentOwnedEntity {

    private String pillar;

    AgileDepartmentEntity(long departmentId) {
        super(departmentId);
    }

    AgileDepartment toDomain() {
        return new AgileDepartment(getId(), pillar, version());
    }

    void apply(AgileDepartment department) {
        pillar = department.pillar();
    }
}
