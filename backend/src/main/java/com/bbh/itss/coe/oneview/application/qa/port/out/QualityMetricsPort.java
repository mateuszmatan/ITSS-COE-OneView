package com.bbh.itss.coe.oneview.application.qa.port.out;

import com.bbh.itss.coe.oneview.domain.qa.QualityMeasurement;
import com.bbh.itss.coe.oneview.domain.qa.QualityRange;
import com.bbh.itss.coe.oneview.domain.qa.QualitySource;

public interface QualityMetricsPort {

    QualitySource source();

    QualityMeasurement measure(long productId, QualityRange range);
}
