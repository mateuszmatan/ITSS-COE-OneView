package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.qa.QualityChart;
import com.bbh.itss.coe.oneview.domain.qa.QualityPanelMapping;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "QA_PANEL")
@NoArgsConstructor(access = PROTECTED)
public class QualityPanelEntity extends AuditedEntity implements Persistable<String> {

    @Id
    private String chart;
    private int panelId;
    private String dashboardUrl;

    QualityPanelEntity(QualityChart chart) {
        this.chart = chart.name();
    }

    @Override
    public String getId() {
        return chart;
    }

    @Override
    public boolean isNew() {
        return createdAt() == null;
    }

    QualityPanelMapping toDomain() {
        return new QualityPanelMapping(QualityChart.valueOf(chart), panelId, dashboardUrl);
    }

    void apply(QualityPanelMapping mapping) {
        panelId = mapping.panelId();
        dashboardUrl = mapping.dashboardUrl();
    }
}
