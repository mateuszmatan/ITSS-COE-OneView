package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.qa.port.out.QualityRepositoryPort;
import com.bbh.itss.coe.oneview.domain.qa.QualityDefaults;
import com.bbh.itss.coe.oneview.domain.qa.QualityDepartment;
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana;
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping;
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.bbh.itss.coe.oneview.adapter.out.persistence.SingletonEntity.ID;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;

@Component
@RequiredArgsConstructor
class QualityPersistenceAdapter implements QualityRepositoryPort {

    private final QualitySettingsJpaRepository settings;
    private final QualityApplicationJpaRepository applications;
    private final QualityDepartmentJpaRepository departments;
    private final QualityPanelJpaRepository panels;

    @Override
    public Optional<QualityDefaults> loadDefaults() {
        return settings.findById(ID).map(QualitySettingsEntity::toDomain);
    }

    @Override
    public QualityDefaults saveDefaults(QualityDefaults defaults) {
        QualitySettingsEntity entity = settings.findById(ID).orElseGet(QualitySettingsEntity::create);
        entity.requireVersion(defaults.version());
        entity.apply(defaults.targets());
        return settings.saveAndFlush(entity).toDomain();
    }

    @Override
    public List<QualityProfile> findProfiles() {
        return applications.findAll().stream().map(QualityApplicationEntity::toDomain).toList();
    }

    @Override
    public Optional<QualityProfile> loadProfile(long productId) {
        return applications.findById(productId).map(QualityApplicationEntity::toDomain);
    }

    @Override
    public QualityProfile saveProfile(QualityProfile profile) {
        QualityApplicationEntity entity = applications.findById(profile.productId())
                .orElseGet(() -> new QualityApplicationEntity(profile.productId()));
        entity.requireVersion(profile.version());
        entity.apply(profile);
        return applications.saveAndFlush(entity).toDomain();
    }

    @Override
    public List<QualityDepartment> findDepartments() {
        return departments.findAll().stream().map(QualityDepartmentEntity::toDomain).toList();
    }

    @Override
    public Optional<QualityDepartment> loadDepartment(long departmentId) {
        return departments.findById(departmentId).map(QualityDepartmentEntity::toDomain);
    }

    @Override
    public QualityDepartment saveDepartment(QualityDepartment department) {
        QualityDepartmentEntity entity = departments.findById(department.departmentId())
                .orElseGet(() -> new QualityDepartmentEntity(department.departmentId()));
        entity.requireVersion(department.version());
        entity.apply(department);
        return departments.saveAndFlush(entity).toDomain();
    }

    @Override
    public Optional<QualityGrafana> loadGrafana() {
        return settings.findById(ID).map(entity -> entity.toGrafana(mappings()));
    }

    @Override
    public QualityGrafana saveGrafana(QualityGrafana grafana) {
        QualitySettingsEntity entity = settings.findById(ID).orElseGet(QualitySettingsEntity::create);
        entity.requireVersion(grafana.version());
        entity.apply(grafana);
        Map<String, QualityPanelEntity> stored = panels.findAll().stream()
                .collect(toMap(QualityPanelEntity::getId, identity()));
        for (QualityPanelMapping mapping : grafana.panels()) {
            QualityPanelEntity panel = stored.get(mapping.chart().name());
            if (mapping.mapped()) {
                QualityPanelEntity kept = panel == null ? new QualityPanelEntity(mapping.chart()) : panel;
                kept.apply(mapping);
                panels.save(kept);
            } else if (panel != null) {
                panels.delete(panel);
            }
        }
        panels.flush();
        return settings.saveAndFlush(entity).toGrafana(mappings());
    }

    private List<QualityPanelMapping> mappings() {
        return panels.findAll().stream().map(QualityPanelEntity::toDomain).toList();
    }
}
