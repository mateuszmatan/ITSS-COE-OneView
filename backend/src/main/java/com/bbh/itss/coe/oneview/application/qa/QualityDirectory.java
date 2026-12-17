package com.bbh.itss.coe.oneview.application.qa;

import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceView;
import com.bbh.itss.coe.oneview.application.qa.port.out.QualityRepositoryPort;
import com.bbh.itss.coe.oneview.domain.catalog.Department;
import com.bbh.itss.coe.oneview.domain.qa.QualityDefaults;
import com.bbh.itss.coe.oneview.domain.qa.QualityDepartment;
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static java.lang.String.CASE_INSENSITIVE_ORDER;
import static java.util.Comparator.comparing;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

@RequiredArgsConstructor
final class QualityDirectory {

    private final QualityRepositoryPort repository;
    private final ProductRepositoryPort products;
    private final DepartmentRepositoryPort departments;

    QualityDefaults defaults() {
        return repository.loadDefaults().orElse(QualityDefaults.INITIAL);
    }

    List<QualityApplicationView> applications() {
        QualityDefaults defaults = defaults();
        Map<Long, QualityProfile> profiles = repository.findProfiles().stream()
                .collect(toMap(QualityProfile::productId, identity()));
        Map<Long, QualityDepartment> stored = storedDepartments();
        return products.summaries().stream()
                .sorted(ProductSummary.BY_DEPARTMENT_AND_NAME)
                .map(product -> view(product, profiles.getOrDefault(product.id(), QualityProfile.none(product.id())),
                        defaults, stored.get(product.departmentId())))
                .toList();
    }

    List<QualityApplicationView> applicationsOf(long departmentId) {
        return applications().stream()
                .filter(application -> Objects.equals(application.departmentId(), departmentId))
                .toList();
    }

    QualityApplicationView application(long productId) {
        return application(product(productId), profile(productId));
    }

    QualityApplicationView application(ProductSummary product, QualityProfile profile) {
        QualityDepartment department = product.departmentId() == null ? null
                : repository.loadDepartment(product.departmentId()).orElse(null);
        return view(product, profile, defaults(), department);
    }

    QualityProfile profile(long productId) {
        return repository.loadProfile(productId).orElse(QualityProfile.none(productId));
    }

    ProductSummary product(long productId) {
        return products.summaries().stream().filter(product -> product.id() == productId).findFirst()
                .orElseThrow(() -> notFound("Product", productId));
    }

    List<QualityBusinessServiceView> businessServices() {
        Map<Long, QualityDepartment> stored = storedDepartments();
        Map<Long, Long> applications = products.summaries().stream()
                .filter(product -> product.departmentId() != null)
                .collect(groupingBy(ProductSummary::departmentId, counting()));
        return departments.findAll().stream()
                .sorted(comparing(Department::name, CASE_INSENSITIVE_ORDER))
                .map(department -> businessService(department,
                        stored.getOrDefault(department.id(), QualityDepartment.none(department.id())),
                        applications.getOrDefault(department.id(), 0L)))
                .toList();
    }

    QualityBusinessServiceView businessService(long departmentId) {
        return businessServices().stream().filter(service -> service.departmentId() == departmentId).findFirst()
                .orElseThrow(() -> notFound("Business service", departmentId));
    }

    private Map<Long, QualityDepartment> storedDepartments() {
        return repository.findDepartments().stream().collect(toMap(QualityDepartment::departmentId, identity()));
    }

    private static QualityBusinessServiceView businessService(Department department, QualityDepartment stored,
                                                              long applications) {
        return new QualityBusinessServiceView(department.id(), department.name(), stored.lineOfBusiness(),
                Math.toIntExact(applications), stored.version());
    }

    private static QualityApplicationView view(ProductSummary product, QualityProfile profile,
                                               QualityDefaults defaults, QualityDepartment department) {
        return new QualityApplicationView(product.id(), product.code(), product.name(), product.apolloId(),
                product.departmentId(), product.departmentName(),
                department == null ? null : department.lineOfBusiness(), profile, profile.effectiveTargets(defaults));
    }
}
