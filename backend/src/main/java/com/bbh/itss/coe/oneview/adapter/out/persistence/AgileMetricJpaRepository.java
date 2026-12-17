package com.bbh.itss.coe.oneview.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AgileMetricJpaRepository extends JpaRepository<AgileMetricEntity, Long> {

    List<AgileMetricEntity> findByProductIdOrderByMetricCode(Long productId);

    Optional<AgileMetricEntity> findByProductIdAndMetricCode(Long productId, String metricCode);
}
