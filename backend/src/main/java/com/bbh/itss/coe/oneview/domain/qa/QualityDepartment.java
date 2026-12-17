package com.bbh.itss.coe.oneview.domain.qa;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record QualityDepartment(long departmentId, String lineOfBusiness, Long version) {

    public static final int MAX_LINE_OF_BUSINESS = 200;

    public QualityDepartment {
        lineOfBusiness = trimToNull(lineOfBusiness);
    }

    public static QualityDepartment none(long departmentId) {
        return new QualityDepartment(departmentId, null, null);
    }

    public QualityDepartment change(Long expectedVersion, String changed) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
        QualityDepartment next = new QualityDepartment(departmentId, changed, version);
        new ValidationProblems().fits("lineOfBusiness", next.lineOfBusiness(), MAX_LINE_OF_BUSINESS).throwIfAny();
        return next;
    }
}
