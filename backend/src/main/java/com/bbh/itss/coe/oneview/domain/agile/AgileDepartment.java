package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record AgileDepartment(long departmentId, String pillar, Long version) {

    public static final int MAX_PILLAR = 200;

    public AgileDepartment {
        pillar = trimToNull(pillar);
    }

    public static AgileDepartment none(long departmentId) {
        return new AgileDepartment(departmentId, null, null);
    }

    public AgileDepartment change(Long expectedVersion, String changed) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
        AgileDepartment next = new AgileDepartment(departmentId, changed, version);
        new ValidationProblems().fits("pillar", next.pillar(), MAX_PILLAR).throwIfAny();
        return next;
    }
}
