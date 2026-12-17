package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.qa.QualityDepartment;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "QA_DEPARTMENT")
@NoArgsConstructor(access = PROTECTED)
public class QualityDepartmentEntity extends DepartmentOwnedEntity {

    private String lineOfBusiness;

    QualityDepartmentEntity(long departmentId) {
        super(departmentId);
    }

    QualityDepartment toDomain() {
        return new QualityDepartment(getId(), lineOfBusiness, version());
    }

    void apply(QualityDepartment department) {
        lineOfBusiness = department.lineOfBusiness();
    }
}
