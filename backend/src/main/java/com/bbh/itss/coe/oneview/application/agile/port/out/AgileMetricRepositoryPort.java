package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.MetricUse;

import java.util.List;
import java.util.Optional;

public interface AgileMetricRepositoryPort {

    List<MetricUse> findMetrics(long productId);

    Optional<MetricUse> findMetric(long productId, String metricCode);

    MetricUse saveMetric(MetricUse use);
}
