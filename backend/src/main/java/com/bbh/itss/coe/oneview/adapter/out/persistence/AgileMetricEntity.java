package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.BetterWhen;
import com.bbh.itss.coe.oneview.domain.agile.MetricEvidence;
import com.bbh.itss.coe.oneview.domain.agile.MetricMeasurement;
import com.bbh.itss.coe.oneview.domain.agile.MetricStatus;
import com.bbh.itss.coe.oneview.domain.agile.MetricUse;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static jakarta.persistence.EnumType.STRING;
import static jakarta.persistence.FetchType.EAGER;
import static jakarta.persistence.GenerationType.IDENTITY;
import static java.util.stream.Collectors.toMap;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_METRIC")
@NoArgsConstructor(access = PROTECTED)
public class AgileMetricEntity extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    private Long productId;
    private String metricCode;
    @Enumerated(STRING)
    private MetricStatus status;
    @Column(name = "METRIC_OWNER")
    private String owner;
    private LocalDate implementedSince;
    private String notes;
    private String unit;
    @Column(name = "TARGET_VALUE")
    private BigDecimal target;
    @Enumerated(STRING)
    private BetterWhen betterWhen;

    @ElementCollection(fetch = EAGER)
    @CollectionTable(name = "AGL_METRIC_EVIDENCE", joinColumns = @JoinColumn(name = "METRIC_ID"))
    @OrderColumn(name = "POSITION")
    private List<EvidenceEmbeddable> evidence = new ArrayList<>();

    @ElementCollection(fetch = EAGER)
    @CollectionTable(name = "AGL_METRIC_MEASUREMENT", joinColumns = @JoinColumn(name = "METRIC_ID"))
    @MapKeyColumn(name = "MEASURED_ON")
    @Column(name = "MEASURED_VALUE")
    private Map<LocalDate, BigDecimal> measurements = new HashMap<>();

    AgileMetricEntity(long productId, String metricCode) {
        this.productId = productId;
        this.metricCode = metricCode;
    }

    MetricUse toDomain() {
        return new MetricUse(productId, metricCode, status, owner, implementedSince, notes, unit, target, betterWhen,
                evidence.stream().map(link -> new MetricEvidence(link.label(), link.url())).toList(),
                measurements.entrySet().stream()
                        .map(measured -> new MetricMeasurement(measured.getKey(), measured.getValue())).toList(),
                version(), updatedAt());
    }

    void apply(MetricUse use) {
        status = use.status();
        owner = use.owner();
        implementedSince = use.implementedSince();
        notes = use.notes();
        unit = use.unit();
        target = use.target();
        betterWhen = use.betterWhen();
        List<EvidenceEmbeddable> links = use.evidence().stream()
                .map(link -> new EvidenceEmbeddable(link.label(), link.url())).toList();
        Map<LocalDate, BigDecimal> values = use.measurements().stream()
                .collect(toMap(MetricMeasurement::date, MetricMeasurement::value));
        if (!evidence.equals(links)) {
            replace(evidence, links);
            touch();
        }
        if (!same(values)) {
            measurements.clear();
            measurements.putAll(values);
            touch();
        }
    }

    private boolean same(Map<LocalDate, BigDecimal> values) {
        return measurements.size() == values.size() && values.entrySet().stream()
                .allMatch(entry -> measurements.containsKey(entry.getKey())
                        && measurements.get(entry.getKey()).compareTo(entry.getValue()) == 0);
    }

    @Embeddable
    public record EvidenceEmbeddable(String label, String url) {
    }
}
