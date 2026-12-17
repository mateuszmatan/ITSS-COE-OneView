package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.qa.QualityDefaults;
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana;
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping;
import com.bbh.itss.coe.oneview.domain.qa.QualityTargets;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import java.util.List;

import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "QA_SETTINGS")
@NoArgsConstructor(access = PROTECTED)
public class QualitySettingsEntity extends SingletonEntity {

    private Integer coverageTarget;
    private Integer passRateTarget;
    private Integer maxCriticalDefects;
    private String dashboardUrl;
    private String dashboardVariable;

    static QualitySettingsEntity create() {
        QualitySettingsEntity entity = new QualitySettingsEntity();
        entity.apply(QualityDefaults.INITIAL.targets());
        return entity;
    }

    QualityDefaults toDomain() {
        return new QualityDefaults(new QualityTargets(coverageTarget, passRateTarget, maxCriticalDefects), version(),
                updatedAt());
    }

    QualityGrafana toGrafana(List<QualityPanelMapping> panels) {
        return new QualityGrafana(dashboardUrl, dashboardVariable, panels, version());
    }

    void apply(QualityTargets targets) {
        coverageTarget = targets.coveragePercent();
        passRateTarget = targets.passRatePercent();
        maxCriticalDefects = targets.maxCriticalDefects();
    }

    void apply(QualityGrafana grafana) {
        dashboardUrl = grafana.dashboardUrl();
        dashboardVariable = grafana.variable();
        if (!isNew()) {
            touch();
        }
    }
}
