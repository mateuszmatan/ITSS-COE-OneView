package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationDashboardView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationRow;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceDashboardView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceRow;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityDashboardUseCase;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityDashboardView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualitySummaryView;
import com.bbh.itss.coe.oneview.domain.qa.DefectSeverity;
import com.bbh.itss.coe.oneview.domain.qa.QualityChart;
import com.bbh.itss.coe.oneview.domain.qa.QualityChartCategory;
import com.bbh.itss.coe.oneview.domain.qa.QualityFigures;
import com.bbh.itss.coe.oneview.domain.qa.QualityPanel;
import com.bbh.itss.coe.oneview.domain.qa.QualityRange;
import com.bbh.itss.coe.oneview.domain.qa.QualitySource;
import com.bbh.itss.coe.oneview.domain.qa.QualityStatus;
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets;
import com.bbh.itss.coe.oneview.domain.qa.QualityTotals;
import com.bbh.itss.coe.oneview.domain.qa.QualityTrendPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/qa")
@RequiredArgsConstructor
public class QualityDashboardController {

    private final QualityDashboardUseCase dashboards;

    @GetMapping("/dashboard")
    public DashboardResponse dashboard(@RequestParam(required = false) String range,
                                       @RequestParam(required = false) String lineOfBusiness) {
        return DashboardResponse.of(dashboards.dashboard(QualityRange.of(range), lineOfBusiness));
    }

    @GetMapping("/dashboard/business-services/{departmentId}")
    public BusinessServiceDashboardResponse businessService(@PathVariable long departmentId,
                                                            @RequestParam(required = false) String range) {
        return BusinessServiceDashboardResponse.of(dashboards.businessService(departmentId, QualityRange.of(range)));
    }

    @GetMapping("/dashboard/applications/{productId}")
    public ApplicationDashboardResponse application(@PathVariable long productId,
                                                    @RequestParam(required = false) String range) {
        return ApplicationDashboardResponse.of(dashboards.application(productId, QualityRange.of(range)));
    }

    @GetMapping("/summary")
    public SummaryResponse summary(@RequestParam(required = false) Long departmentId,
                                   @RequestParam(required = false) Long productId) {
        return SummaryResponse.of(dashboards.summary(departmentId, productId));
    }

    public record TotalsResponse(int applications, long testCases, long testExecutions, long automatedExecutions,
                                 long manualExecutions, long passed, long failed, BigDecimal passRate,
                                 BigDecimal automationCoverage, long openDefects, long criticalDefects,
                                 long manualHoursSaved, QualityStatus status) {

        static TotalsResponse of(QualityTotals totals) {
            QualityFigures figures = totals.figures();
            return new TotalsResponse(figures.applications(), figures.testCases(), figures.testExecutions(),
                    figures.automatedExecutions(), figures.manualExecutions(), figures.passed(), figures.failed(),
                    figures.passRate(), figures.automationCoverage(), figures.openDefects(),
                    figures.criticalDefects(), figures.manualHoursSaved(), totals.status());
        }
    }

    public record TrendPointResponse(LocalDate date, long automatedExecutions, long manualExecutions, long passed,
                                     long failed, long openDefects, long newDefects, long resolvedDefects,
                                     BigDecimal automationCoverage) {

        static List<TrendPointResponse> of(List<QualityTrendPoint> trend) {
            return trend.stream()
                    .map(point -> new TrendPointResponse(point.date(), point.automatedExecutions(),
                            point.manualExecutions(), point.passed(), point.failed(), point.openDefects(),
                            point.newDefects(), point.resolvedDefects(), point.automationCoverage()))
                    .toList();
        }
    }

    public record BusinessServiceRowResponse(Long departmentId, String name, String lineOfBusiness,
                                             TotalsResponse totals) {

        static BusinessServiceRowResponse of(QualityBusinessServiceRow row) {
            return new BusinessServiceRowResponse(row.departmentId(), row.name(), row.lineOfBusiness(),
                    TotalsResponse.of(row.totals()));
        }
    }

    public record DashboardResponse(String range, QualitySource source, List<String> linesOfBusiness,
                                    TotalsResponse totals, List<TrendPointResponse> trend,
                                    List<BusinessServiceRowResponse> businessServices) {

        static DashboardResponse of(QualityDashboardView view) {
            return new DashboardResponse(view.range().code(), view.source(), view.linesOfBusiness(),
                    TotalsResponse.of(view.totals()), TrendPointResponse.of(view.trend()),
                    view.businessServices().stream().map(BusinessServiceRowResponse::of).toList());
        }
    }

    public record BusinessServiceResponse(long departmentId, String name, String lineOfBusiness) {

        static BusinessServiceResponse of(QualityBusinessServiceView view) {
            return new BusinessServiceResponse(view.departmentId(), view.name(), view.lineOfBusiness());
        }
    }

    public record ApplicationRowResponse(long productId, String name, String code, String apolloId,
                                         TotalsResponse totals) {

        static ApplicationRowResponse of(QualityApplicationRow row) {
            return new ApplicationRowResponse(row.productId(), row.name(), row.code(), row.apolloId(),
                    TotalsResponse.of(row.totals()));
        }
    }

    public record BusinessServiceDashboardResponse(String range, QualitySource source,
                                                   BusinessServiceResponse businessService, TotalsResponse totals,
                                                   List<TrendPointResponse> trend,
                                                   List<ApplicationRowResponse> applications) {

        static BusinessServiceDashboardResponse of(QualityBusinessServiceDashboardView view) {
            return new BusinessServiceDashboardResponse(view.range().code(), view.source(),
                    BusinessServiceResponse.of(view.businessService()), TotalsResponse.of(view.totals()),
                    TrendPointResponse.of(view.trend()),
                    view.applications().stream().map(ApplicationRowResponse::of).toList());
        }
    }

    public record ApplicationResponse(long productId, String name, String code, String apolloId, Long departmentId,
                                      String departmentName, String lineOfBusiness, String qaLead,
                                      boolean enabled) {

        static ApplicationResponse of(QualityApplicationView view) {
            return new ApplicationResponse(view.productId(), view.name(), view.code(), view.apolloId(),
                    view.departmentId(), view.departmentName(), view.lineOfBusiness(), view.profile().qaLead(),
                    view.profile().enabled());
        }
    }

    public record DefectCountResponse(DefectSeverity severity, long count) {

        static List<DefectCountResponse> of(Map<DefectSeverity, Long> bySeverity) {
            return bySeverity.entrySet().stream()
                    .map(entry -> new DefectCountResponse(entry.getKey(), entry.getValue()))
                    .toList();
        }
    }

    public record TargetsResponse(int coverageTarget, int passRateTarget, int maxCriticalDefects) {

        static TargetsResponse of(QualityTargets targets) {
            return new TargetsResponse(targets.coveragePercent(), targets.passRatePercent(),
                    targets.maxCriticalDefects());
        }
    }

    public record PanelResponse(QualityChart chart, QualityChartCategory category, String title, String embedUrl,
                                String dashboardUrl) {

        static PanelResponse of(QualityPanel panel) {
            return new PanelResponse(panel.chart(), panel.chart().category(), panel.chart().title(),
                    panel.embedUrl(), panel.dashboardUrl());
        }
    }

    public record ApplicationDashboardResponse(String range, QualitySource source, ApplicationResponse application,
                                               TotalsResponse totals, List<TrendPointResponse> trend,
                                               List<DefectCountResponse> defectsBySeverity, TargetsResponse targets,
                                               List<PanelResponse> panels) {

        static ApplicationDashboardResponse of(QualityApplicationDashboardView view) {
            return new ApplicationDashboardResponse(view.range().code(), view.source(),
                    ApplicationResponse.of(view.application()), TotalsResponse.of(view.totals()),
                    TrendPointResponse.of(view.trend()), DefectCountResponse.of(view.defectsBySeverity()),
                    TargetsResponse.of(view.application().effectiveTargets()),
                    view.panels().stream().map(PanelResponse::of).toList());
        }
    }

    public record SummaryResponse(QualitySource source, int applications, int notSetUp,
                                  BigDecimal automationCoverage, long openDefects, QualityStatus status) {

        static SummaryResponse of(QualitySummaryView view) {
            return new SummaryResponse(view.source(), view.applications(), view.notSetUp(),
                    view.totals().figures().automationCoverage(), view.totals().figures().openDefects(),
                    view.totals().status());
        }
    }
}
