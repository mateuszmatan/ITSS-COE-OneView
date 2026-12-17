package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAccessUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAccessView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileRolesView;
import com.bbh.itss.coe.oneview.application.agile.port.in.RoleAssignmentCommand;
import com.bbh.itss.coe.oneview.application.agile.port.in.RoleAssignmentView;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.domain.agile.AgileAccess;
import com.bbh.itss.coe.oneview.domain.agile.PermissionEntry;
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix;
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import com.bbh.itss.coe.oneview.domain.catalog.Department;
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

@UseCase
public class AgileAccessService implements AgileAccessUseCase {

    private final AgileAccessRepositoryPort roles;
    private final ProductRepositoryPort products;
    private final DepartmentRepositoryPort departments;
    private final AgileDirectory directory;

    public AgileAccessService(AgileRepositoryPort repository, AgileAccessRepositoryPort roles,
                              AssessmentLookupPort assessments, ProductRepositoryPort products,
                              DepartmentRepositoryPort departments) {
        this.roles = roles;
        this.products = products;
        this.departments = departments;
        this.directory = new AgileDirectory(repository, roles, assessments, products, departments);
    }

    @Override
    @ReadOnly
    public AgileAccessView access(Viewer viewer) {
        AgileAccess access = directory.access(viewer);
        return new AgileAccessView(viewer, access.administrator(), views(access.roles()), access.executive(),
                access.configure(), access.roles().stream().filter(access::opensDepartments)
                .map(RoleAssignment::role).collect(toSet()));
    }

    @Override
    @ReadOnly
    public List<String> people(Viewer actual) {
        if (!actual.administrator()) {
            return List.of();
        }
        return roles.findAssignments().stream().map(RoleAssignment::email).distinct().sorted().toList();
    }

    @Override
    @ReadOnly
    public AgileRolesView roles(Viewer viewer) {
        directory.access(viewer).requireConfigure();
        return roles(roles.loadMatrix());
    }

    @Override
    @ReadOnly
    public RoleAssignmentView assignment(Viewer viewer, long id) {
        directory.access(viewer).requireConfigure();
        return views(List.of(stored(id))).get(0);
    }

    @Override
    public RoleAssignmentView assign(Viewer viewer, RoleAssignmentCommand command) {
        directory.access(viewer).requireConfigure();
        return saved(RoleAssignment.create(command.email(), command.role(), command.pillar(), command.departmentId(),
                command.productId()));
    }

    @Override
    public RoleAssignmentView changeAssignment(Viewer viewer, long id, Long version, RoleAssignmentCommand command) {
        directory.access(viewer).requireConfigure();
        return saved(stored(id).change(version, command.email(), command.role(), command.pillar(),
                command.departmentId(), command.productId()));
    }

    @Override
    public void removeAssignment(Viewer viewer, long id) {
        directory.access(viewer).requireConfigure();
        roles.deleteAssignment(stored(id).id());
    }

    @Override
    public AgileRolesView changeMatrix(Viewer viewer, List<PermissionEntry> entries) {
        directory.access(viewer).requireConfigure();
        return roles(roles.saveMatrix(roles.loadMatrix().change(entries)));
    }

    private AgileRolesView roles(PermissionMatrix matrix) {
        return new AgileRolesView(views(roles.findAssignments().stream().sorted(RoleAssignment.BY_EMAIL_AND_ROLE)
                .toList()), matrix.cells());
    }

    private RoleAssignment stored(long id) {
        return roles.loadAssignment(id).orElseThrow(() -> notFound("Role assignment", id));
    }

    private RoleAssignmentView saved(RoleAssignment assignment) {
        RoleAssignmentView requested = views(List.of(assignment)).get(0);
        ValidationProblems problems = new ValidationProblems();
        if (assignment.departmentId() != null && requested.departmentName() == null) {
            problems.add("departmentId", "choose an existing department");
        }
        if (assignment.productId() != null && requested.productName() == null) {
            problems.add("productId", "choose an existing product");
        }
        problems.throwIfAny();
        if (roles.findAssignmentsOf(assignment.email()).stream()
                .anyMatch(other -> !Objects.equals(other.id(), assignment.id()) && other.sameAs(assignment))) {
            throw new IllegalStateException(assignment.email() + " already is " + requested.description() + ".");
        }
        RoleAssignment saved = roles.saveAssignment(assignment);
        return new RoleAssignmentView(saved, requested.departmentName(), requested.productName());
    }

    private List<RoleAssignmentView> views(Collection<RoleAssignment> assignments) {
        Map<Long, String> departmentNames = assignments.stream().anyMatch(role -> role.departmentId() != null)
                ? departments.findAll().stream().collect(toMap(Department::id, Department::name)) : Map.of();
        Map<Long, String> productNames = assignments.stream().anyMatch(role -> role.productId() != null)
                ? products.summaries().stream().collect(toMap(ProductSummary::id, ProductSummary::name)) : Map.of();
        return assignments.stream()
                .map(role -> new RoleAssignmentView(role,
                        role.departmentId() == null ? null : departmentNames.get(role.departmentId()),
                        role.productId() == null ? null : productNames.get(role.productId())))
                .toList();
    }
}
