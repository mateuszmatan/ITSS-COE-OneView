package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.Comparator;
import java.util.Objects;
import java.util.stream.Stream;

import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.ADMIN;
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_MEMBER;
import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static java.util.Comparator.comparing;
import static java.util.Comparator.naturalOrder;
import static java.util.Comparator.nullsFirst;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record RoleAssignment(Long id, String email, AgileRole role, String pillar, Long departmentId, Long productId,
                             Long version) {

    public static final int MAX_PILLAR = AgileDepartment.MAX_PILLAR;
    public static final String ONE_SCOPE = "choose a pillar, a department or a product, not more than one of them";
    public static final Comparator<RoleAssignment> BY_EMAIL_AND_ROLE = comparing(RoleAssignment::email)
            .thenComparing(RoleAssignment::role)
            .thenComparing(RoleAssignment::id, nullsFirst(naturalOrder()));

    public RoleAssignment {
        email = EmailAddress.normalised(email);
        pillar = trimToNull(pillar);
    }

    public static RoleAssignment create(String email, AgileRole role, String pillar, Long departmentId,
                                        Long productId) {
        return new RoleAssignment(null, email, role, pillar, departmentId, productId, null).checked();
    }

    public static RoleAssignment teamMember(String email, long productId) {
        return new RoleAssignment(null, email, TEAM_MEMBER, null, null, productId, null);
    }

    public RoleAssignment change(Long expectedVersion, String email, AgileRole role, String pillar, Long departmentId,
                                 Long productId) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
        return new RoleAssignment(id, email, role, pillar, departmentId, productId, version).checked();
    }

    public boolean heldBy(String address) {
        return EmailAddress.same(email, trimToNull(address));
    }

    public boolean everywhere() {
        return pillar == null && departmentId == null && productId == null;
    }

    public boolean administrator() {
        return role == ADMIN && everywhere();
    }

    public boolean covers(ProductScope product) {
        if (productId != null) {
            return productId == product.productId();
        }
        return coversDepartment(product.departmentId(), product.pillar());
    }

    public boolean covers(DepartmentScope department) {
        return productId == null && coversDepartment(department.departmentId(), department.pillar());
    }

    public boolean sameAs(RoleAssignment other) {
        return Objects.equals(email, other.email) && role == other.role && Objects.equals(pillar, other.pillar)
                && Objects.equals(departmentId, other.departmentId) && Objects.equals(productId, other.productId);
    }

    private boolean coversDepartment(Long department, String pillarOfDepartment) {
        if (departmentId != null) {
            return departmentId.equals(department);
        }
        return pillar == null || pillar.equals(pillarOfDepartment);
    }

    private RoleAssignment checked() {
        ValidationProblems problems = new ValidationProblems()
                .require("email", email, "enter the e-mail address of the person");
        EmailAddress.check(problems, "email", email);
        problems.require("role", role, "choose the role").fits("pillar", pillar, MAX_PILLAR);
        if (Stream.of(pillar, departmentId, productId).filter(Objects::nonNull).count() > 1) {
            problems.add("scope", ONE_SCOPE);
        }
        problems.throwIfAny();
        return this;
    }
}
