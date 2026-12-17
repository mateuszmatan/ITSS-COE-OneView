package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.MetricsCatalogue;

public interface MetricsCataloguePort {

    MetricsCatalogue catalogue();

    byte[] content();
}
