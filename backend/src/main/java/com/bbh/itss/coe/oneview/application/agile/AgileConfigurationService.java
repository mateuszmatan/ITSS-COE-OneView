package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileApplicationView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileConfigurationUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDepartmentView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileSettingsView;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationDeliveryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.domain.agile.AgileAccess;
import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;
import com.bbh.itss.coe.oneview.domain.agile.ProductScope;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT;
import static com.bbh.itss.coe.oneview.domain.agile.DeliveryMode.RECORD_ONLY;
import static com.bbh.itss.coe.oneview.domain.agile.DeliveryMode.WEBHOOK;

@UseCase
public class AgileConfigurationService implements AgileConfigurationUseCase {

    private final AgileRepositoryPort repository;
    private final NotificationDeliveryPort delivery;
    private final Clock clock;
    private final AgileDirectory directory;

    public AgileConfigurationService(AgileRepositoryPort repository, AgileAccessRepositoryPort roles,
                                     AssessmentLookupPort assessments, NotificationDeliveryPort delivery,
                                     ProductRepositoryPort products, DepartmentRepositoryPort departments,
                                     Clock clock) {
        this.repository = repository;
        this.delivery = delivery;
        this.clock = clock;
        this.directory = new AgileDirectory(repository, roles, assessments, products, departments);
    }

    @Override
    @ReadOnly
    public AgileSettingsView settings(Viewer viewer) {
        directory.access(viewer).requireConfigure();
        return view(directory.settings());
    }

    @Override
    public AgileSettingsView changeSettings(Viewer viewer, Long version, AgileSettings.Change changed) {
        directory.access(viewer).requireConfigure();
        return view(repository.saveSettings(directory.settings().change(version, changed)));
    }

    @Override
    @ReadOnly
    public List<String> pillars() {
        return directory.pillars();
    }

    @Override
    @ReadOnly
    public List<AgileDepartmentView> departments(Viewer viewer) {
        directory.access(viewer).requireConfigure();
        return directory.departmentViews();
    }

    @Override
    @ReadOnly
    public AgileDepartmentView department(Viewer viewer, long departmentId) {
        directory.access(viewer).requireConfigure();
        return directory.departmentView(departmentId);
    }

    @Override
    public AgileDepartmentView changeDepartment(Viewer viewer, long departmentId, Long version, String pillar) {
        directory.access(viewer).requireConfigure();
        AgileDepartmentView current = directory.departmentView(departmentId);
        AgileDepartment saved = repository.saveDepartment(
                new AgileDepartment(departmentId, current.pillar(), current.version()).change(version, pillar));
        return new AgileDepartmentView(departmentId, current.name(), saved.pillar(), current.productCount(),
                saved.version());
    }

    @Override
    @ReadOnly
    public List<AgileApplicationView> applications(Viewer viewer) {
        AgileAccess access = directory.access(viewer);
        return directory.applications(today()).stream().map(view -> shown(access, view)).toList();
    }

    @Override
    @ReadOnly
    public AgileApplicationView application(Viewer viewer, long productId) {
        return shown(directory.access(viewer), directory.application(directory.product(productId),
                directory.profile(productId), today()));
    }

    @Override
    public AgileApplicationView changeProfile(Viewer viewer, long productId, Long version, AgileProfile changed) {
        directory.access(viewer).requireConfigure();
        ProductSummary product = directory.product(productId);
        AgileProfile saved = repository.saveProfile(directory.profile(productId).change(version, changed));
        return directory.application(product, saved, today());
    }

    private static AgileApplicationView shown(AgileAccess access, AgileApplicationView view) {
        ProductScope scope = new ProductScope(view.productId(), view.name(), view.departmentId(), view.pillar());
        if (access.configure() || access.allows(VIEW_PRODUCT, scope)) {
            return view;
        }
        AgileProfile profile = view.profile();
        return new AgileApplicationView(view.productId(), view.code(), view.name(), view.apolloId(),
                view.departmentId(), view.departmentName(), view.pillar(),
                new AgileProfile(profile.productId(), profile.enabled(), profile.teamName(), profile.framework(), null,
                        null, profile.version(), profile.updatedAt()), null);
    }

    private AgileSettingsView view(AgileSettings settings) {
        return new AgileSettingsView(settings, delivery.configured() ? WEBHOOK : RECORD_ONLY);
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
