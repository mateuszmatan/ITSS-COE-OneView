package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.out.AgileMetricRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.MetricsCataloguePort
import com.bbh.itss.coe.oneview.domain.agile.MetricUse
import com.bbh.itss.coe.oneview.domain.agile.MetricsCatalogue
import com.bbh.itss.coe.oneview.domain.agile.MetricsSample

import java.time.Instant

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion

class MetricBook implements AgileMetricRepositoryPort, MetricsCataloguePort {

    static final byte[] CONTENT = '{"source":"Metrics Catalogue v3"}'.bytes

    final Map<List, MetricUse> uses = [:]
    final List<MetricUse> saved = []
    Instant now = MetricsSample.SAVED

    @Override
    MetricsCatalogue catalogue() {
        MetricsSample.CATALOGUE
    }

    @Override
    byte[] content() {
        CONTENT
    }

    @Override
    List<MetricUse> findMetrics(long productId) {
        uses.values().findAll { it.productId() == productId }.sort { it.metricCode() }.reverse()
    }

    @Override
    Optional<MetricUse> findMetric(long productId, String metricCode) {
        Optional.ofNullable(uses[[productId, metricCode]])
    }

    @Override
    MetricUse saveMetric(MetricUse use) {
        MetricUse current = uses[[use.productId(), use.metricCode()]]
        if (current?.version() != use.version()) {
            throw staleVersion()
        }
        MetricUse stored = use.withVersion(use.version() == null ? 0L : use.version() + 1).withUpdatedAt(now)
        uses[[use.productId(), use.metricCode()]] = stored
        saved << stored
        stored
    }

    MetricBook with(MetricUse... stored) {
        stored.each { uses[[it.productId(), it.metricCode()]] = it }
        this
    }
}
