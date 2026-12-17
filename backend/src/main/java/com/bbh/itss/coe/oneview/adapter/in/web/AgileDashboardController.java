package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDashboardUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDepartmentDashboardView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileExecutiveDashboardView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileSummaryView;
import com.bbh.itss.coe.oneview.application.agile.port.in.DepartmentMaturityView;
import com.bbh.itss.coe.oneview.application.agile.port.in.ProductMaturityView;
import com.bbh.itss.coe.oneview.domain.agile.AgilePermission;
import com.bbh.itss.coe.oneview.domain.agile.AgileTotals;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentPeriod;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus;
import com.bbh.itss.coe.oneview.domain.agile.CategoryAverage;
import com.bbh.itss.coe.oneview.domain.agile.CompletionMonth;
import com.bbh.itss.coe.oneview.domain.agile.DashboardFilter;
import com.bbh.itss.coe.oneview.domain.agile.DepartmentScope;
import com.bbh.itss.coe.oneview.domain.agile.MaturityCount;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScale;
import com.bbh.itss.coe.oneview.domain.agile.ProductStanding;
import com.bbh.itss.coe.oneview.domain.agile.StatusCount;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/agile")
@RequiredArgsConstructor
public class AgileDashboardController {

    private final AgileDashboardUseCase dashboards;
    private final AgileViewer viewers;

    @GetMapping("/dashboard")
    public ExecutiveDashboardResponse dashboard(@RequestParam(required = false) String pillar,
                                                @RequestParam(required = false) String period,
                                                @RequestParam(required = false) String status) {
        DashboardFilter filter = DashboardFilter.of(pillar, period, status);
        return ExecutiveDashboardResponse.of(dashboards.executive(viewers.current(), filter));
    }

    @GetMapping("/dashboard/departments/{departmentId}")
    public DepartmentDashboardResponse department(@PathVariable long departmentId,
                                                  @RequestParam(required = false) String period,
                                                  @RequestParam(required = false) String status) {
        DashboardFilter filter = DashboardFilter.of(null, period, status);
        return DepartmentDashboardResponse.of(dashboards.department(viewers.current(), departmentId, filter));
    }

    @GetMapping("/summary")
    public SummaryResponse summary(@RequestParam(required = false) Long departmentId,
                                   @RequestParam(required = false) Long productId) {
        return SummaryResponse.of(dashboards.summary(viewers.current(), departmentId, productId));
    }

    public record TotalsResponse(int products, int requested, int inProgress, int completed, int overdue,
                                 int notStarted, Double averageMaturity, String maturityLabel,
                                 Double participationRate) {

        static TotalsResponse of(AgileTotals totals) {
            return new TotalsResponse(totals.products(), totals.requested(), totals.inProgress(), totals.completed(),
                    totals.overdue(), totals.notStarted(), MaturityScale.rounded(totals.averageMaturity()),
                    totals.maturityLabel(), totals.participationRate());
        }
    }

    public record PeriodResponse(String key, String label) {

        static List<PeriodResponse> of(List<AssessmentPeriod> periods) {
            return periods.stream().map(period -> new PeriodResponse(period.key(), period.label())).toList();
        }
    }

    public record CategoryAverageResponse(long categoryId, String code, String name, Double average,
                                          Double comparison) {

        static List<CategoryAverageResponse> of(List<CategoryAverage> averages) {
            return averages.stream()
                    .map(average -> new CategoryAverageResponse(average.category().id(), average.category().code(),
                            average.category().name(), MaturityScale.rounded(average.average()),
                            MaturityScale.rounded(average.comparison())))
                    .toList();
        }
    }

    public record DepartmentRowResponse(Long departmentId, String name, String pillar, TotalsResponse totals) {

        static List<DepartmentRowResponse> of(List<DepartmentMaturityView> rows) {
            return rows.stream()
                    .map(row -> new DepartmentRowResponse(row.departmentId(), row.name(), row.pillar(),
                            TotalsResponse.of(row.totals())))
                    .toList();
        }
    }

    public record DepartmentMaturityResponse(Long departmentId, String name, Double average) {

        static List<DepartmentMaturityResponse> of(List<DepartmentMaturityView> rows) {
            return rows.stream()
                    .map(row -> new DepartmentMaturityResponse(row.departmentId(), row.name(),
                            MaturityScale.rounded(row.totals().averageMaturity())))
                    .toList();
        }
    }

    public record CompletionMonthResponse(String month, int requested, int completed) {

        static List<CompletionMonthResponse> of(List<CompletionMonth> trend) {
            return trend.stream()
                    .map(month -> new CompletionMonthResponse(month.month().toString(), month.requested(),
                            month.completed()))
                    .toList();
        }
    }

    public record ExecutiveDashboardResponse(String period, List<PeriodResponse> periods, List<String> pillars,
                                             TotalsResponse totals, List<StatusCount> statusDistribution,
                                             List<CategoryAverageResponse> categories,
                                             List<DepartmentMaturityResponse> maturityByDepartment,
                                             List<CompletionMonthResponse> completionTrend,
                                             List<DepartmentRowResponse> departments,
                                             List<MaturityCount> maturityDistribution, boolean sample) {

        static ExecutiveDashboardResponse of(AgileExecutiveDashboardView view) {
            return new ExecutiveDashboardResponse(view.period().key(), PeriodResponse.of(view.periods()),
                    view.pillars(), TotalsResponse.of(view.totals()), view.statusDistribution(),
                    CategoryAverageResponse.of(view.categories()),
                    DepartmentMaturityResponse.of(view.maturityByDepartment()),
                    CompletionMonthResponse.of(view.completionTrend()), DepartmentRowResponse.of(view.departments()),
                    view.maturityDistribution(), view.sample());
        }
    }

    public record DepartmentResponse(long departmentId, String name, String pillar) {

        static DepartmentResponse of(DepartmentScope department) {
            return new DepartmentResponse(department.departmentId(), department.name(), department.pillar());
        }
    }

    public record ProductRowResponse(long productId, String name, String code, String apolloId, String teamName,
                                     AssessmentStatus status, Long assessmentId, int invited, int responded,
                                     Double participationRate, Double maturity, String maturityLabel,
                                     boolean preliminary, LocalDate lastAssessmentOn, LocalDate nextAssessmentDueOn,
                                     Set<AgilePermission> permissions, boolean open) {

        static ProductRowResponse of(ProductMaturityView row) {
            ProductStanding standing = row.standing();
            return new ProductRowResponse(row.productId(), row.name(), row.code(), row.apolloId(), row.teamName(),
                    standing.status(), standing.assessmentId(), standing.participation().invited(),
                    standing.participation().responded(), standing.participation().rate(),
                    MaturityScale.rounded(standing.maturity()), standing.maturityLabel(), standing.preliminary(),
                    standing.lastAssessmentOn(), standing.nextAssessmentDueOn(), row.permissions(),
                    standing.open());
        }
    }

    public record DepartmentDashboardResponse(DepartmentResponse department, String period,
                                              List<PeriodResponse> periods, TotalsResponse totals,
                                              List<StatusCount> statusDistribution,
                                              List<CategoryAverageResponse> categories,
                                              List<ProductRowResponse> products,
                                              Set<AgilePermission> permissions, boolean sample) {

        static DepartmentDashboardResponse of(AgileDepartmentDashboardView view) {
            return new DepartmentDashboardResponse(DepartmentResponse.of(view.department()), view.period().key(),
                    PeriodResponse.of(view.periods()), TotalsResponse.of(view.totals()), view.statusDistribution(),
                    CategoryAverageResponse.of(view.categories()),
                    view.products().stream().map(ProductRowResponse::of).toList(), view.permissions(),
                    view.sample());
        }
    }

    public record SummaryResponse(int products, int notTakingPart, int inProgress, int completed, int overdue,
                                  Double averageMaturity, String maturityLabel, boolean sample) {

        static SummaryResponse of(AgileSummaryView view) {
            AgileTotals totals = view.totals();
            return new SummaryResponse(totals.products(), view.notTakingPart(), totals.inProgress(),
                    totals.completed(), totals.overdue(), MaturityScale.rounded(totals.averageMaturity()),
                    totals.maturityLabel(), view.sample());
        }
    }
}
