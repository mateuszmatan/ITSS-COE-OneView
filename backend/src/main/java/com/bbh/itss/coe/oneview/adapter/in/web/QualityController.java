package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityManagementUseCase;
import com.bbh.itss.coe.oneview.domain.qa.QualityChart;
import com.bbh.itss.coe.oneview.domain.qa.QualityChartCategory;
import com.bbh.itss.coe.oneview.domain.qa.QualityDefaults;
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana;
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping;
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile;
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

import static java.lang.Boolean.FALSE;

@RestController
@RequestMapping("/api/qa")
@RequiredArgsConstructor
public class QualityController {

    private static final String SETTINGS = "QA_SETTINGS";

    private final QualityManagementUseCase quality;
    private final ActionRecorder actions;

    @GetMapping("/defaults")
    public DefaultsResponse defaults() {
        return DefaultsResponse.of(quality.defaults());
    }

    @PutMapping("/defaults")
    public DefaultsResponse changeDefaults(@RequestBody DefaultsRequest request) {
        return actions.record(ActionRecord.of("UPDATE_QA_DEFAULTS", SETTINGS, "QM Metrics targets", null),
                () -> DefaultsResponse.of(quality.changeDefaults(request.version(), request.targets())),
                (action, saved) -> action.done("Saved the BBH quality targets: " + describe(saved.targets())));
    }

    @GetMapping("/applications")
    public List<ApplicationResponse> applications() {
        return quality.applications().stream().map(ApplicationResponse::of).toList();
    }

    @GetMapping("/applications/{productId}")
    public ApplicationResponse application(@PathVariable long productId) {
        return ApplicationResponse.of(quality.application(productId));
    }

    @PutMapping("/applications/{productId}")
    public ApplicationResponse change(@PathVariable long productId, @RequestBody ApplicationRequest request) {
        QualityApplicationView current = quality.application(productId);
        return actions.record(ActionRecord.of("UPDATE_QA_APPLICATION", "QA_APPLICATION", current.name(),
                                current.departmentId()).withProductId(productId),
                () -> ApplicationResponse.of(quality.change(productId, request.version(), request.profile(productId))),
                (action, saved) -> action.done(participation(saved) + (saved.visible() ? "" : "; hidden in QM Metrics")));
    }

    @GetMapping("/business-services")
    public List<BusinessServiceResponse> businessServices() {
        return quality.businessServices().stream().map(BusinessServiceResponse::of).toList();
    }

    @PutMapping("/business-services/{departmentId}")
    public BusinessServiceResponse changeBusinessService(@PathVariable long departmentId,
                                                         @RequestBody BusinessServiceRequest request) {
        QualityBusinessServiceView current = quality.businessService(departmentId);
        return actions.record(ActionRecord.of("UPDATE_QA_BUSINESS_SERVICE", "QA_BUSINESS_SERVICE", current.name(),
                        departmentId),
                () -> BusinessServiceResponse.of(quality.changeBusinessService(departmentId, request.version(),
                        request.lineOfBusiness())),
                (action, saved) -> action.done(saved.lineOfBusiness() == null
                        ? "Belongs to no line of business in QM Metrics"
                        : "Belongs to the line of business " + saved.lineOfBusiness() + " in QM Metrics"));
    }

    @GetMapping("/grafana")
    public GrafanaResponse grafana() {
        return GrafanaResponse.of(quality.grafana());
    }

    @PutMapping("/grafana")
    public GrafanaResponse changeGrafana(@RequestBody GrafanaRequest request) {
        return GrafanaResponse.of(actions.record(
                ActionRecord.of("UPDATE_QA_GRAFANA", SETTINGS, "QM Metrics Grafana panels", null),
                () -> quality.changeGrafana(request.version(), request.dashboardUrl(), request.variable(),
                        request.panels()),
                (action, saved) -> action.done("Saved the Grafana panels of QM Metrics: " + describe(saved))));
    }

    static String describe(QualityTargets targets) {
        return "code coverage at least " + targets.coveragePercent() + "%, test pass rate at least "
                + targets.passRatePercent() + "%, at most " + targets.maxCriticalDefects() + " open critical defects";
    }

    static String describe(QualityGrafana grafana) {
        return grafana.mappedPanels().size() + " of " + grafana.panels().size() + " charts show a panel, "
                + (grafana.dashboardUrl() == null ? "no default dashboard"
                : "default dashboard " + grafana.dashboardUrl());
    }

    private static String participation(ApplicationResponse saved) {
        return saved.enabled() ? "Takes part in QM Metrics with the targets " + describe(saved.effectiveTargets())
                : "Does not take part in QM Metrics";
    }

    public record DefaultsRequest(QualityTargets targets, Long version) {
    }

    public record DefaultsResponse(QualityTargets targets, Long version, Instant updatedAt) {

        static DefaultsResponse of(QualityDefaults defaults) {
            return new DefaultsResponse(defaults.targets(), defaults.version(), defaults.updatedAt());
        }
    }

    public record ApplicationRequest(boolean enabled, Boolean visible, String qaLead, String sonarProjectKey,
                                     String defectProjectKey, String dashboardUrl, QualityTargets targets,
                                     Long version) {

        QualityProfile profile(long productId) {
            return new QualityProfile(productId, enabled, !FALSE.equals(visible), qaLead, sonarProjectKey,
                    defectProjectKey, dashboardUrl, targets, version, null);
        }
    }

    public record ApplicationResponse(long productId, String code, String name, String apolloId, Long departmentId,
                                      String departmentName, String lineOfBusiness, boolean enabled, boolean visible,
                                      boolean setUp, String qaLead, String sonarProjectKey, String defectProjectKey,
                                      String dashboardUrl, QualityTargets targets, QualityTargets effectiveTargets,
                                      Long version, Instant updatedAt) {

        static ApplicationResponse of(QualityApplicationView view) {
            QualityProfile profile = view.profile();
            return new ApplicationResponse(view.productId(), view.code(), view.name(), view.apolloId(),
                    view.departmentId(), view.departmentName(), view.lineOfBusiness(), profile.enabled(),
                    profile.visible(), profile.setUp(), profile.qaLead(), profile.sonarProjectKey(),
                    profile.defectProjectKey(), profile.dashboardUrl(), profile.targets(), view.effectiveTargets(),
                    profile.version(), profile.updatedAt());
        }
    }

    public record BusinessServiceRequest(String lineOfBusiness, Long version) {
    }

    public record BusinessServiceResponse(long departmentId, String name, String lineOfBusiness, int applicationCount,
                                          Long version) {

        static BusinessServiceResponse of(QualityBusinessServiceView view) {
            return new BusinessServiceResponse(view.departmentId(), view.name(), view.lineOfBusiness(),
                    view.applicationCount(), view.version());
        }
    }

    public record GrafanaRequest(String dashboardUrl, String variable, List<QualityPanelMapping> panels,
                                 Long version) {
    }

    public record GrafanaResponse(String dashboardUrl, String variable, List<PanelResponse> panels, Long version) {

        static GrafanaResponse of(QualityGrafana grafana) {
            return new GrafanaResponse(grafana.dashboardUrl(), grafana.variable(),
                    grafana.panels().stream().map(PanelResponse::of).toList(), grafana.version());
        }
    }

    public record PanelResponse(QualityChart chart, QualityChartCategory category, String title, Integer panelId,
                                String dashboardUrl) {

        static PanelResponse of(QualityPanelMapping panel) {
            return new PanelResponse(panel.chart(), panel.chart().category(), panel.chart().title(), panel.panelId(),
                    panel.dashboardUrl());
        }
    }
}
