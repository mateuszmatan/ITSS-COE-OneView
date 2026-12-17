package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.MetricUse;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface AgileMetricsUseCase {

    byte[] catalogue();

    MetricSubject subject(long productId, String metricCode);

    List<MetricUse> metrics(Viewer viewer, long productId);

    MetricUse change(Viewer viewer, long productId, String metricCode, Long version, MetricUse.Change changed);

    MetricUse measure(Viewer viewer, long productId, String metricCode, LocalDate date, BigDecimal value);

    MetricUse removeMeasurement(Viewer viewer, long productId, String metricCode, LocalDate date);
}
