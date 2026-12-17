package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.CONFIGURE;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_DEPARTMENT_DASHBOARD;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_EXECUTIVE_DASHBOARD;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT;
import static java.util.stream.Collectors.joining;

public final class AgileAccess {

    private static final String NEEDED = "You need the permission ";
    private static final String NO_PRODUCT = "You do not have access to this product. ";
    private static final String NO_DEPARTMENT = "You do not have access to this department. ";

    private final Viewer viewer;
    private final boolean administrator;
    private final List<RoleAssignment> roles;
    private final PermissionMatrix matrix;

    private AgileAccess(Viewer viewer, boolean administrator, List<RoleAssignment> roles, PermissionMatrix matrix) {
        this.viewer = viewer;
        this.administrator = administrator;
        this.roles = roles;
        this.matrix = matrix;
    }

    public static AgileAccess of(Viewer viewer, Collection<RoleAssignment> assignments,
                                 Collection<Long> participatedProducts, PermissionMatrix matrix) {
        List<RoleAssignment> assigned = assignments.stream()
                .filter(assignment -> assignment.heldBy(viewer.email()))
                .toList();
        List<RoleAssignment> roles = Stream.concat(assigned.stream(), participatedProducts.stream().sorted()
                        .map(productId -> RoleAssignment.teamMember(viewer.email(), productId))
                        .filter(member -> assigned.stream().noneMatch(member::sameAs)))
                .toList();
        boolean administrator = viewer.administrator() || assigned.stream().anyMatch(RoleAssignment::administrator);
        return new AgileAccess(viewer, administrator, roles, matrix);
    }

    public Viewer viewer() {
        return viewer;
    }

    public boolean administrator() {
        return administrator;
    }

    public List<RoleAssignment> roles() {
        return roles;
    }

    public Set<AgilePermission> permissions(ProductScope product) {
        return granted(role -> role.covers(product));
    }

    public Set<AgilePermission> permissions(DepartmentScope department) {
        return granted(role -> role.covers(department));
    }

    public boolean allows(AgilePermission permission, ProductScope product) {
        return permissions(product).contains(permission);
    }

    public boolean allows(AgilePermission permission, DepartmentScope department) {
        return permissions(department).contains(permission);
    }

    public boolean opens(DepartmentScope department) {
        return allows(VIEW_DEPARTMENT_DASHBOARD, department) || allows(VIEW_EXECUTIVE_DASHBOARD, department);
    }

    public boolean opensDepartments(RoleAssignment role) {
        return matrix.allows(role.role(), VIEW_DEPARTMENT_DASHBOARD) || executive(role);
    }

    public boolean executive() {
        return administrator || roles.stream().anyMatch(this::executive);
    }

    public boolean sees(DepartmentScope department) {
        return administrator || roles.stream().anyMatch(role -> executive(role) && role.covers(department));
    }

    public boolean seesProductsWithoutDepartment() {
        return administrator || roles.stream().anyMatch(role -> executive(role) && role.everywhere());
    }

    public boolean configure() {
        return administrator
                || roles.stream().anyMatch(role -> role.everywhere() && matrix.allows(role.role(), CONFIGURE));
    }

    public void require(AgilePermission permission, ProductScope product) {
        requireAny(product, permission);
    }

    public void requireAny(ProductScope product, AgilePermission... permissions) {
        Set<AgilePermission> granted = permissions(product);
        if (Arrays.stream(permissions).noneMatch(granted::contains)) {
            throw new AccessDeniedException(granted.contains(VIEW_PRODUCT)
                    ? NEEDED + labels(permissions) + " for " + product.name() + "."
                    : NO_PRODUCT + NEEDED + labels(permissions) + ".");
        }
    }

    public void requireOpen(DepartmentScope department) {
        if (!opens(department)) {
            throw new AccessDeniedException(NO_DEPARTMENT + NEEDED + VIEW_DEPARTMENT_DASHBOARD.label() + ".");
        }
    }

    public void requireExecutive() {
        if (!executive()) {
            throw new AccessDeniedException(NEEDED + VIEW_EXECUTIVE_DASHBOARD.label() + ".");
        }
    }

    public void requireConfigure() {
        if (!configure()) {
            throw new AccessDeniedException(NEEDED + CONFIGURE.label() + ".");
        }
    }

    private boolean executive(RoleAssignment role) {
        return matrix.allows(role.role(), VIEW_EXECUTIVE_DASHBOARD);
    }

    private Set<AgilePermission> granted(Predicate<RoleAssignment> covering) {
        if (administrator) {
            return Collections.unmodifiableSet(EnumSet.allOf(AgilePermission.class));
        }
        Set<AgilePermission> granted = EnumSet.noneOf(AgilePermission.class);
        roles.stream().filter(covering).forEach(role -> granted.addAll(matrix.permissions(role.role())));
        if (!configure()) {
            granted.remove(CONFIGURE);
        }
        return Collections.unmodifiableSet(granted);
    }

    private static String labels(AgilePermission... permissions) {
        List<String> labels = Arrays.stream(permissions).map(AgilePermission::label).toList();
        if (labels.size() == 1) {
            return labels.get(0);
        }
        return labels.stream().limit(labels.size() - 1L).collect(joining(", ")) + " or "
                + labels.get(labels.size() - 1);
    }
}
