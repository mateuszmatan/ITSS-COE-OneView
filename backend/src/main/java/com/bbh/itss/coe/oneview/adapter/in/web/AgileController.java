package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileApplicationView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileConfigurationUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDepartmentView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileSettingsView;
import com.bbh.itss.coe.oneview.domain.agile.AgileFramework;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryMode;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/agile")
@RequiredArgsConstructor
public class AgileController {

    private final AgileConfigurationUseCase agile;
    private final AgileViewer viewers;
    private final ActionRecorder actions;

    @GetMapping("/settings")
    public SettingsResponse settings() {
        return SettingsResponse.of(agile.settings(viewers.current()));
    }

    @PutMapping("/settings")
    public SettingsResponse changeSettings(@RequestBody SettingsRequest request) {
        Viewer viewer = viewers.current();
        return actions.record(ActionRecord.of("UPDATE_AGILE_SETTINGS", "AGILE_SETTINGS", "Agile COE settings", null),
                () -> SettingsResponse.of(agile.changeSettings(viewer, request.version(), request.change())),
                (action, saved) -> action.done("Saved the settings of Agile COE: " + describe(saved)));
    }

    @GetMapping("/departments")
    public List<DepartmentPillarResponse> departments() {
        return agile.departments(viewers.current()).stream().map(DepartmentPillarResponse::of).toList();
    }

    @PutMapping("/departments/{departmentId}")
    public DepartmentPillarResponse changeDepartment(@PathVariable long departmentId,
                                                     @RequestBody PillarRequest request) {
        Viewer viewer = viewers.current();
        AgileDepartmentView current = agile.department(viewer, departmentId);
        return actions.record(ActionRecord.of("UPDATE_AGILE_DEPARTMENT", "AGILE_DEPARTMENT", current.name(),
                        departmentId),
                () -> DepartmentPillarResponse.of(agile.changeDepartment(viewer, departmentId, request.version(),
                        request.pillar())),
                (action, saved) -> action.done(saved.pillar() == null ? "Belongs to no pillar in Agile COE"
                        : "Belongs to the pillar " + saved.pillar() + " in Agile COE"));
    }

    @GetMapping("/applications")
    public List<ApplicationResponse> applications() {
        return agile.applications(viewers.current()).stream().map(ApplicationResponse::of).toList();
    }

    @GetMapping("/applications/{productId}")
    public ApplicationResponse application(@PathVariable long productId) {
        return ApplicationResponse.of(agile.application(viewers.current(), productId));
    }

    @PutMapping("/applications/{productId}")
    public ApplicationResponse changeProfile(@PathVariable long productId, @RequestBody ProfileRequest request) {
        Viewer viewer = viewers.current();
        AgileApplicationView current = agile.application(viewer, productId);
        return actions.record(ActionRecord.of("UPDATE_AGILE_APPLICATION", "AGILE_APPLICATION", current.name(),
                                current.departmentId()).withProductId(productId),
                () -> ApplicationResponse.of(agile.changeProfile(viewer, productId, request.version(),
                        request.profile(productId))),
                (action, saved) -> action.done(saved.enabled() ? "Takes part in Agile COE" + team(saved)
                        : "Does not take part in Agile COE"));
    }

    static String describe(SettingsResponse settings) {
        return "a report can be requested from " + settings.participationThreshold() + "% participation, an assessment "
                + "is valid for " + settings.validityMonths() + " months, a reminder is due after "
                + settings.reminderAfterDays() + " days, " + settings.responseDays() + " days to respond";
    }

    private static String team(ApplicationResponse saved) {
        return saved.teamName() == null ? "" : " with the team " + saved.teamName();
    }

    public record SettingsRequest(Integer participationThreshold, Integer validityMonths, Integer reminderAfterDays,
                                  Integer responseDays, String coachEmail, String portalUrl, String invitationText,
                                  Long version) {

        AgileSettings.Change change() {
            return new AgileSettings.Change(participationThreshold, validityMonths, reminderAfterDays, responseDays,
                    coachEmail, portalUrl, invitationText);
        }
    }

    public record DeliveryResponse(DeliveryMode mode) {
    }

    public record SettingsResponse(int participationThreshold, int minimumResponses, int validityMonths,
                                   boolean validityConfirmed, int reminderAfterDays, int responseDays,
                                   String coachEmail, String portalUrl, String invitationText,
                                   DeliveryResponse delivery, Long version) {

        static SettingsResponse of(AgileSettingsView view) {
            AgileSettings settings = view.settings();
            return new SettingsResponse(settings.participationThreshold(), MaturityAssessment.MINIMUM_RESPONSES,
                    settings.validityMonths(),
                    settings.validityConfirmed(), settings.reminderAfterDays(), settings.responseDays(),
                    settings.coachEmail(), settings.portalUrl(), settings.invitationText(),
                    new DeliveryResponse(view.deliveryMode()), settings.version());
        }
    }

    public record PillarRequest(String pillar, Long version) {
    }

    public record DepartmentPillarResponse(long departmentId, String name, String pillar, int productCount,
                                           Long version) {

        static DepartmentPillarResponse of(AgileDepartmentView view) {
            return new DepartmentPillarResponse(view.departmentId(), view.name(), view.pillar(), view.productCount(),
                    view.version());
        }
    }

    public record ProfileRequest(boolean enabled, String teamName, AgileFramework framework, String coach,
                                 String coachEmail, Long version) {

        AgileProfile profile(long productId) {
            return new AgileProfile(productId, enabled, teamName, framework, coach, coachEmail, version, null);
        }
    }

    public record ApplicationResponse(long productId, String code, String name, String apolloId, Long departmentId,
                                      String departmentName, String pillar, boolean enabled, boolean setUp,
                                      String teamName, AgileFramework framework, String coach, String coachEmail,
                                      AssessmentStatus status, Long version, Instant updatedAt) {

        static ApplicationResponse of(AgileApplicationView view) {
            AgileProfile profile = view.profile();
            return new ApplicationResponse(view.productId(), view.code(), view.name(), view.apolloId(),
                    view.departmentId(), view.departmentName(), view.pillar(), profile.enabled(), profile.setUp(),
                    profile.teamName(), profile.framework(), profile.coach(), profile.coachEmail(), view.status(),
                    profile.version(), profile.updatedAt());
        }
    }
}
