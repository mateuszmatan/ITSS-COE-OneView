package com.bbh.itss.coe.oneview.domain.qa;

import java.util.Collection;

public record QualityTotals(QualityFigures figures, QualityStatus status) {

    public static final QualityTotals NONE = new QualityTotals(QualityFigures.NONE, QualityStatus.NO_DATA);

    public static QualityTotals of(QualityMeasurement measurement, QualityTargets targets) {
        QualityFigures figures = measurement.figures();
        return new QualityTotals(figures, QualityStatus.of(figures, targets));
    }

    public static QualityTotals sum(Collection<QualityTotals> parts) {
        return new QualityTotals(parts.stream().map(QualityTotals::figures).reduce(QualityFigures.NONE,
                QualityFigures::plus), QualityStatus.worst(parts.stream().map(QualityTotals::status).toList()));
    }
}
