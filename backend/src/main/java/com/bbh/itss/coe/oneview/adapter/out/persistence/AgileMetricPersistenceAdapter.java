package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.agile.port.out.AgileMetricRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.MetricUse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

import static com.bbh.itss.coe.oneview.adapter.out.persistence.AuditedEntity.current;

@Component
@RequiredArgsConstructor
class AgileMetricPersistenceAdapter implements AgileMetricRepositoryPort {

    private final AgileMetricJpaRepository metrics;

    @Override
    public List<MetricUse> findMetrics(long productId) {
        return metrics.findByProductIdOrderByMetricCode(productId).stream().map(AgileMetricEntity::toDomain).toList();
    }

    @Override
    public Optional<MetricUse> findMetric(long productId, String metricCode) {
        return metrics.findByProductIdAndMetricCode(productId, metricCode).map(AgileMetricEntity::toDomain);
    }

    @Override
    public MetricUse saveMetric(MetricUse use) {
        AgileMetricEntity entity = use.version() == null ? new AgileMetricEntity(use.productId(), use.metricCode())
                : current(metrics.findByProductIdAndMetricCode(use.productId(), use.metricCode()), use.version());
        entity.apply(use);
        return metrics.saveAndFlush(entity).toDomain();
    }
}
