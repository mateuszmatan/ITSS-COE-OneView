package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

import static com.bbh.itss.coe.oneview.adapter.out.persistence.SingletonEntity.ID;

@Component
@RequiredArgsConstructor
class AgilePersistenceAdapter implements AgileRepositoryPort {

    private final AgileSettingsJpaRepository settings;
    private final AgileDepartmentJpaRepository departments;
    private final AgileApplicationJpaRepository applications;

    @Override
    public Optional<AgileSettings> loadSettings() {
        return settings.findById(ID).map(AgileSettingsEntity::toDomain);
    }

    @Override
    public AgileSettings saveSettings(AgileSettings changed) {
        AgileSettingsEntity entity = settings.findById(ID).orElseGet(AgileSettingsEntity::create);
        entity.requireVersion(changed.version());
        entity.apply(changed);
        return settings.saveAndFlush(entity).toDomain();
    }

    @Override
    public List<AgileDepartment> findDepartments() {
        return departments.findAll().stream().map(AgileDepartmentEntity::toDomain).toList();
    }

    @Override
    public Optional<AgileDepartment> loadDepartment(long departmentId) {
        return departments.findById(departmentId).map(AgileDepartmentEntity::toDomain);
    }

    @Override
    public AgileDepartment saveDepartment(AgileDepartment department) {
        AgileDepartmentEntity entity = departments.findById(department.departmentId())
                .orElseGet(() -> new AgileDepartmentEntity(department.departmentId()));
        entity.requireVersion(department.version());
        entity.apply(department);
        return departments.saveAndFlush(entity).toDomain();
    }

    @Override
    public List<AgileProfile> findProfiles() {
        return applications.findAll().stream().map(AgileApplicationEntity::toDomain).toList();
    }

    @Override
    public Optional<AgileProfile> loadProfile(long productId) {
        return applications.findById(productId).map(AgileApplicationEntity::toDomain);
    }

    @Override
    public AgileProfile saveProfile(AgileProfile profile) {
        AgileApplicationEntity entity = applications.findById(profile.productId())
                .orElseGet(() -> new AgileApplicationEntity(profile.productId()));
        entity.requireVersion(profile.version());
        entity.apply(profile);
        return applications.saveAndFlush(entity).toDomain();
    }
}
