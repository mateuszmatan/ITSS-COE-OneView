package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.agile.port.in.AgileApplicationView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDepartmentView;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.domain.agile.AgileAccess;
import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AgileReference;
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus;
import com.bbh.itss.coe.oneview.domain.agile.DepartmentScope;
import com.bbh.itss.coe.oneview.domain.agile.ProductScope;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import com.bbh.itss.coe.oneview.domain.catalog.Department;
import lombok.RequiredArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED;
import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static java.lang.String.CASE_INSENSITIVE_ORDER;
import static java.util.Comparator.comparing;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

@RequiredArgsConstructor
final class AgileDirectory {

    private final AgileRepositoryPort repository;
    private final AgileAccessRepositoryPort roles;
    private final AssessmentLookupPort assessments;
    private final ProductRepositoryPort products;
    private final DepartmentRepositoryPort departments;

    AgileAccess access(Viewer viewer) {
        return AgileAccess.of(viewer, roles.findAssignmentsOf(viewer.email()),
                assessments.participatedProducts(viewer.email()), roles.loadMatrix());
    }

    AgileSettings settings() {
        return repository.loadSettings().orElse(AgileSettings.INITIAL);
    }

    List<String> pillars() {
        return Stream.concat(AgileReference.PILLARS.stream(),
                        pillarOfDepartments().values().stream().sorted(CASE_INSENSITIVE_ORDER))
                .distinct()
                .toList();
    }

    Map<Long, String> pillarOfDepartments() {
        return repository.findDepartments().stream()
                .filter(department -> department.pillar() != null)
                .collect(toMap(AgileDepartment::departmentId, AgileDepartment::pillar));
    }

    ProductSummary product(long productId) {
        return products.summaries().stream().filter(product -> product.id() == productId).findFirst()
                .orElseThrow(() -> notFound("Product", productId));
    }

    Department department(long departmentId) {
        return departments.load(departmentId).orElseThrow(() -> notFound("Department", departmentId));
    }

    ProductScope scope(ProductSummary product) {
        return new ProductScope(product.id(), product.name(), product.departmentId(), pillarOf(product));
    }

    DepartmentScope scope(Department department) {
        return new DepartmentScope(department.id(), department.name(), stored(department.id()).pillar());
    }

    AgileProfile profile(long productId) {
        return repository.loadProfile(productId).orElse(AgileProfile.none(productId));
    }

    List<AgileApplicationView> applications(LocalDate today) {
        Map<Long, AgileProfile> profiles = repository.findProfiles().stream()
                .collect(toMap(AgileProfile::productId, identity()));
        Map<Long, String> pillars = pillarOfDepartments();
        Map<Long, AssessmentStatus> statuses = assessments.statusOfProducts(today);
        return products.summaries().stream()
                .sorted(ProductSummary.BY_DEPARTMENT_AND_NAME)
                .map(product -> application(product, profiles.getOrDefault(product.id(), AgileProfile.none(product.id())),
                        product.departmentId() == null ? null : pillars.get(product.departmentId()),
                        statuses.getOrDefault(product.id(), NOT_STARTED)))
                .toList();
    }

    AgileApplicationView application(ProductSummary product, AgileProfile profile, LocalDate today) {
        return application(product, profile, pillarOf(product),
                assessments.statusOfProducts(today).getOrDefault(product.id(), NOT_STARTED));
    }

    List<AgileDepartmentView> departmentViews() {
        Map<Long, AgileDepartment> stored = repository.findDepartments().stream()
                .collect(toMap(AgileDepartment::departmentId, identity()));
        Map<Long, Long> productCounts = products.summaries().stream()
                .filter(product -> product.departmentId() != null)
                .collect(groupingBy(ProductSummary::departmentId, counting()));
        return departments.findAll().stream()
                .sorted(comparing(Department::name, CASE_INSENSITIVE_ORDER))
                .map(department -> departmentView(department,
                        stored.getOrDefault(department.id(), AgileDepartment.none(department.id())),
                        productCounts.getOrDefault(department.id(), 0L)))
                .toList();
    }

    AgileDepartmentView departmentView(long departmentId) {
        return departmentViews().stream().filter(view -> view.departmentId() == departmentId).findFirst()
                .orElseThrow(() -> notFound("Department", departmentId));
    }

    AgileDepartment stored(long departmentId) {
        return repository.loadDepartment(departmentId).orElse(AgileDepartment.none(departmentId));
    }

    private String pillarOf(ProductSummary product) {
        return product.departmentId() == null ? null : stored(product.departmentId()).pillar();
    }

    private static AgileDepartmentView departmentView(Department department, AgileDepartment stored, long products) {
        return new AgileDepartmentView(department.id(), department.name(), stored.pillar(),
                Math.toIntExact(products), stored.version());
    }

    private static AgileApplicationView application(ProductSummary product, AgileProfile profile, String pillar,
                                                    AssessmentStatus status) {
        return new AgileApplicationView(product.id(), product.code(), product.name(), product.apolloId(),
                product.departmentId(), product.departmentName(), pillar, profile, status);
    }
}
