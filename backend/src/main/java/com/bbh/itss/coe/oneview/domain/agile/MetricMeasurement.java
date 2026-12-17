package com.bbh.itss.coe.oneview.domain.agile;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MetricMeasurement(LocalDate date, BigDecimal value) {

    public MetricMeasurement {
        value = MetricUse.plain(value);
    }
}
