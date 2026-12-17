package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.agile.MaturityPortfolio.Standing;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDashboardUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDepartmentDashboardView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileExecutiveDashboardView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileSummaryView;
import com.bbh.itss.coe.oneview.application.agile.port.in.DepartmentMaturityView;
import com.bbh.itss.coe.oneview.application.agile.port.in.ProductMaturityView;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileDashboardRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.domain.agile.AgileAccess;
import com.bbh.itss.coe.oneview.domain.agile.AgileTotals;
import com.bbh.itss.coe.oneview.domain.agile.CategoryAverage;
import com.bbh.itss.coe.oneview.domain.agile.CompletionMonth;
import com.bbh.itss.coe.oneview.domain.agile.DashboardFilter;
import com.bbh.itss.coe.oneview.domain.agile.DepartmentScope;
import com.bbh.itss.coe.oneview.domain.agile.MaturityCount;
import com.bbh.itss.coe.oneview.domain.agile.SampleProducts;
import com.bbh.itss.coe.oneview.domain.agile.StatusCount;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static com.bbh.itss.coe.oneview.application.agile.port.in.DepartmentMaturityView.NO_DEPARTMENT;
import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_RESULTS;
import static java.util.stream.Collectors.toSet;

@UseCase
public class AgileDashboardService implements AgileDashboardUseCase {

    private final AgileDashboardRepositoryPort dashboards;
    private final AgileModelRepositoryPort model;
    private final AgileRepositoryPort repository;
    private final ProductRepositoryPort products;
    private final DepartmentRepositoryPort departments;
    private final Clock clock;
    private final AgileDirectory directory;

    public AgileDashboardService(AgileDashboardRepositoryPort dashboards, AgileModelRepositoryPort model,
                                 AgileRepositoryPort repository, AgileAccessRepositoryPort roles,
                                 AssessmentLookupPort lookup, ProductRepositoryPort products,
                                 DepartmentRepositoryPort departments, Clock clock) {
        this.dashboards = dashboards;
        this.model = model;
        this.repository = repository;
        this.products = products;
        this.departments = departments;
        this.clock = clock;
        this.directory = new AgileDirectory(repository, roles, lookup, products, departments);
    }

    @Override
    @ReadOnly
    public AgileExecutiveDashboardView executive(Viewer viewer, DashboardFilter filter) {
        AgileAccess access = directory.access(viewer);
        access.requireExecutive();
        LocalDate today = today();
        MaturityPortfolio portfolio = portfolio();
        List<DepartmentScope> visible = portfolio.departments().stream().filter(access::sees).toList();
        Set<Long> visibleIds = ids(visible);
        boolean withoutDepartment = access.seesProductsWithoutDepartment();
        List<ProductSummary> seen = portfolio.counted().stream()
                .filter(product -> product.departmentId() == null ? withoutDepartment
                        : visibleIds.contains(product.departmentId()))
                .toList();
        List<DepartmentScope> shown = visible.stream()
                .filter(department -> filter.showsPillar(department.pillar()))
                .toList();
        Set<Long> shownIds = ids(shown);
        List<Standing> standings = portfolio.standings(seen.stream()
                .filter(product -> product.departmentId() == null ? filter.pillar() == null
                        : shownIds.contains(product.departmentId()))
                .toList(), filter, today);
        List<DepartmentMaturityView> rows = rows(shown, standings);
        return new AgileExecutiveDashboardView(filter.period(), portfolio.periods(seen),
                MaturityPortfolio.pillarsOf(visible), AgileTotals.of(MaturityPortfolio.of(standings)),
                StatusCount.of(MaturityPortfolio.of(standings)),
                CategoryAverage.of(portfolio.categories(), MaturityPortfolio.of(standings)),
                rows.stream().filter(row -> row.totals().products() > 0).toList(),
                CompletionMonth.trend(MaturityPortfolio.of(standings), today), rows,
                MaturityCount.of(MaturityPortfolio.of(standings)), sample(standings));
    }

    @Override
    @ReadOnly
    public AgileDepartmentDashboardView department(Viewer viewer, long departmentId, DashboardFilter filter) {
        DepartmentScope scope = directory.scope(directory.department(departmentId));
        AgileAccess access = directory.access(viewer);
        access.requireOpen(scope);
        LocalDate today = today();
        MaturityPortfolio portfolio = portfolio();
        List<ProductSummary> counted = portfolio.counted();
        List<Standing> bbh = portfolio.standings(counted, filter, today);
        List<Standing> standings = bbh.stream().filter(standing -> standing.in(departmentId)).toList();
        List<ProductMaturityView> rows = standings.stream()
                .map(standing -> new ProductMaturityView(standing.product().id(), standing.product().name(),
                        standing.product().code(), standing.product().apolloId(),
                        portfolio.teamName(standing.product()), standing.standing(),
                        access.permissions(portfolio.scope(standing.product()))))
                .toList();
        return new AgileDepartmentDashboardView(scope, filter.period(),
                portfolio.periods(counted.stream()
                        .filter(product -> Objects.equals(product.departmentId(), departmentId)).toList()),
                AgileTotals.of(MaturityPortfolio.of(standings)), StatusCount.of(MaturityPortfolio.of(standings)),
                CategoryAverage.of(portfolio.categories(), MaturityPortfolio.of(standings),
                        MaturityPortfolio.of(bbh)),
                rows, access.permissions(scope), sample(standings));
    }

    @Override
    @ReadOnly
    public AgileSummaryView summary(Viewer viewer, Long departmentId, Long productId) {
        AgileAccess access = directory.access(viewer);
        MaturityPortfolio portfolio = portfolio();
        List<ProductSummary> inScope = scope(portfolio, access, departmentId, productId);
        List<ProductSummary> counted = inScope.stream().filter(portfolio::counted).toList();
        List<ProductSummary> scored = counted.stream()
                .filter(product -> access.allows(VIEW_RESULTS, portfolio.scope(product)))
                .toList();
        return new AgileSummaryView(inScope.size() - counted.size(),
                AgileTotals.of(MaturityPortfolio.of(portfolio.standings(counted, DashboardFilter.ALL, today())))
                        .withMaturityOf(MaturityPortfolio.of(portfolio.standings(scored, DashboardFilter.ALL,
                                today()))),
                SampleProducts.anySample(counted.stream().map(ProductSummary::code).toList()));
    }

    private MaturityPortfolio portfolio() {
        return new MaturityPortfolio(products.summaries(), repository.findProfiles(),
                directory.pillarOfDepartments(), departments.findAll(), dashboards.findAssessmentsNotCancelled(),
                dashboards.findParticipation(), model.findCategories());
    }

    private static List<ProductSummary> scope(MaturityPortfolio portfolio, AgileAccess access, Long departmentId,
                                              Long productId) {
        if (productId != null) {
            ProductSummary product = portfolio.product(productId);
            access.require(VIEW_PRODUCT, portfolio.scope(product));
            return List.of(product);
        }
        List<ProductSummary> viewable = portfolio.products().stream()
                .filter(product -> access.allows(VIEW_PRODUCT, portfolio.scope(product)))
                .toList();
        if (departmentId == null) {
            return viewable;
        }
        DepartmentScope department = portfolio.departments().stream()
                .filter(scope -> scope.departmentId() == departmentId).findFirst()
                .orElseThrow(() -> notFound("Department", departmentId));
        List<ProductSummary> inDepartment = viewable.stream()
                .filter(product -> departmentId.equals(product.departmentId()))
                .toList();
        if (inDepartment.isEmpty()) {
            access.requireOpen(department);
        }
        return inDepartment;
    }

    private static List<DepartmentMaturityView> rows(List<DepartmentScope> shown, List<Standing> standings) {
        List<DepartmentMaturityView> rows = new ArrayList<>();
        shown.forEach(department -> rows.add(new DepartmentMaturityView(department.departmentId(),
                department.name(), department.pillar(), AgileTotals.of(MaturityPortfolio.of(standings.stream()
                .filter(standing -> standing.in(department.departmentId())).toList())))));
        List<Standing> without = standings.stream().filter(standing -> standing.in(null)).toList();
        if (!without.isEmpty()) {
            rows.add(new DepartmentMaturityView(null, NO_DEPARTMENT, null,
                    AgileTotals.of(MaturityPortfolio.of(without))));
        }
        return rows;
    }

    private static boolean sample(List<Standing> standings) {
        return SampleProducts.anySample(standings.stream().map(standing -> standing.product().code()).toList());
    }

    private static Set<Long> ids(List<DepartmentScope> departments) {
        return departments.stream().map(DepartmentScope::departmentId).collect(toSet());
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
