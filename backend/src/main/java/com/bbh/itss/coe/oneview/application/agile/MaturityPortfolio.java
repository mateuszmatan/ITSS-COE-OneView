package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.domain.agile.AgileCategory;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AgileReference;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentPeriod;
import com.bbh.itss.coe.oneview.domain.agile.DashboardFilter;
import com.bbh.itss.coe.oneview.domain.agile.DepartmentScope;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import com.bbh.itss.coe.oneview.domain.agile.ProductScope;
import com.bbh.itss.coe.oneview.domain.agile.ProductStanding;
import com.bbh.itss.coe.oneview.domain.catalog.Department;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static java.lang.String.CASE_INSENSITIVE_ORDER;
import static java.util.Comparator.comparing;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

final class MaturityPortfolio {

    private final List<ProductSummary> products;
    private final Map<Long, AgileProfile> profiles;
    private final Map<Long, String> pillars;
    private final List<DepartmentScope> departments;
    private final Map<Long, List<MaturityAssessment>> assessments;
    private final Map<Long, Participation> participation;
    private final List<AgileCategory> categories;

    MaturityPortfolio(Collection<ProductSummary> products, Collection<AgileProfile> profiles,
                      Map<Long, String> pillars, Collection<Department> departments,
                      Collection<MaturityAssessment> assessments, Map<Long, Participation> participation,
                      Collection<AgileCategory> categories) {
        this.products = products.stream().sorted(comparing(ProductSummary::name, CASE_INSENSITIVE_ORDER)).toList();
        this.profiles = profiles.stream().collect(toMap(AgileProfile::productId, identity()));
        this.pillars = Map.copyOf(pillars);
        this.departments = departments.stream()
                .sorted(comparing(Department::name, CASE_INSENSITIVE_ORDER))
                .map(department -> new DepartmentScope(department.id(), department.name(),
                        pillars.get(department.id())))
                .toList();
        this.assessments = assessments.stream().collect(groupingBy(MaturityAssessment::productId));
        this.participation = Map.copyOf(participation);
        this.categories = List.copyOf(categories);
    }

    static List<String> pillarsOf(Collection<DepartmentScope> departments) {
        Set<String> used = departments.stream().map(DepartmentScope::pillar).filter(Objects::nonNull)
                .collect(toSet());
        return Stream.concat(AgileReference.PILLARS.stream().filter(used::contains),
                        used.stream().filter(pillar -> !AgileReference.PILLARS.contains(pillar))
                                .sorted(CASE_INSENSITIVE_ORDER.thenComparing(identity())))
                .toList();
    }

    List<ProductSummary> products() {
        return products;
    }

    List<ProductSummary> counted() {
        return products.stream().filter(this::counted).toList();
    }

    boolean counted(ProductSummary product) {
        AgileProfile profile = profiles.get(product.id());
        return profile != null && profile.enabled();
    }

    ProductSummary product(long productId) {
        return products.stream().filter(product -> product.id() == productId).findFirst()
                .orElseThrow(() -> notFound("Product", productId));
    }

    List<DepartmentScope> departments() {
        return departments;
    }

    boolean hasDepartment(long departmentId) {
        return departments.stream().anyMatch(department -> department.departmentId() == departmentId);
    }

    List<AgileCategory> categories() {
        return categories;
    }

    String teamName(ProductSummary product) {
        AgileProfile profile = profiles.get(product.id());
        return profile == null ? null : profile.teamName();
    }

    ProductScope scope(ProductSummary product) {
        return new ProductScope(product.id(), product.name(), product.departmentId(),
                product.departmentId() == null ? null : pillars.get(product.departmentId()));
    }

    List<AssessmentPeriod> periods(Collection<ProductSummary> shown) {
        return AssessmentPeriod.choices(shown.stream()
                .flatMap(product -> assessments.getOrDefault(product.id(), List.of()).stream())
                .toList());
    }

    List<Standing> standings(Collection<ProductSummary> shown, DashboardFilter filter, LocalDate today) {
        return shown.stream()
                .map(product -> new Standing(product, ProductStanding.of(product.id(),
                        assessments.getOrDefault(product.id(), List.of()), participation, filter.period(), today)))
                .filter(standing -> filter.showsStatus(standing.standing().status()))
                .toList();
    }

    static List<ProductStanding> of(Collection<Standing> standings) {
        return standings.stream().map(Standing::standing).toList();
    }

    record Standing(ProductSummary product, ProductStanding standing) {

        boolean in(Long departmentId) {
            return Objects.equals(product.departmentId(), departmentId);
        }
    }
}
