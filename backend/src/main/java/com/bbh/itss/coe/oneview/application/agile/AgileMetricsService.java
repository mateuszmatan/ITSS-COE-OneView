package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileMetricsUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.MetricSubject;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileMetricRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.MetricsCataloguePort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.domain.agile.AgilePermission;
import com.bbh.itss.coe.oneview.domain.agile.MetricUse;
import com.bbh.itss.coe.oneview.domain.agile.MetricsCatalogue;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.UnaryOperator;

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.MANAGE_METRICS;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT;

@UseCase
public class AgileMetricsService implements AgileMetricsUseCase {

    private final AgileMetricRepositoryPort metrics;
    private final MetricsCataloguePort catalogue;
    private final AgileDirectory directory;

    public AgileMetricsService(AgileMetricRepositoryPort metrics, MetricsCataloguePort catalogue,
                               AgileRepositoryPort repository, AgileAccessRepositoryPort roles,
                               AssessmentLookupPort lookup, ProductRepositoryPort products,
                               DepartmentRepositoryPort departments) {
        this.metrics = metrics;
        this.catalogue = catalogue;
        this.directory = new AgileDirectory(repository, roles, lookup, products, departments);
    }

    @Override
    @ReadOnly
    public byte[] catalogue() {
        return catalogue.content();
    }

    @Override
    @ReadOnly
    public MetricSubject subject(long productId, String metricCode) {
        ProductSummary product = directory.product(productId);
        MetricsCatalogue.Entry metric = catalogue.catalogue().require(metricCode);
        return new MetricSubject(product.id(), product.name(), product.departmentId(), metric.code(),
                metric.title());
    }

    @Override
    @ReadOnly
    public List<MetricUse> metrics(Viewer viewer, long productId) {
        ProductSummary product = directory.product(productId);
        require(viewer, VIEW_PRODUCT, product);
        return metrics.findMetrics(productId).stream()
                .sorted(catalogue.catalogue().order(MetricUse::metricCode))
                .toList();
    }

    @Override
    public MetricUse change(Viewer viewer, long productId, String metricCode, Long version,
                           MetricUse.Change changed) {
        return save(viewer, productId, metricCode, use -> use.change(version, changed));
    }

    @Override
    public MetricUse measure(Viewer viewer, long productId, String metricCode, LocalDate date, BigDecimal value) {
        return save(viewer, productId, metricCode, use -> use.measured(date, value));
    }

    @Override
    public MetricUse removeMeasurement(Viewer viewer, long productId, String metricCode, LocalDate date) {
        MetricUse current = managed(viewer, productId, metricCode);
        if (current.measurement(date).isEmpty()) {
            return current;
        }
        return metrics.saveMetric(current.withoutMeasurement(date));
    }

    private MetricUse save(Viewer viewer, long productId, String metricCode, UnaryOperator<MetricUse> change) {
        return metrics.saveMetric(change.apply(managed(viewer, productId, metricCode)));
    }

    private MetricUse managed(Viewer viewer, long productId, String metricCode) {
        ProductSummary product = directory.product(productId);
        String code = catalogue.catalogue().require(metricCode).code();
        require(viewer, MANAGE_METRICS, product);
        return metrics.findMetric(productId, code).orElseGet(() -> MetricUse.none(productId, code));
    }

    private void require(Viewer viewer, AgilePermission permission, ProductSummary product) {
        directory.access(viewer).require(permission, directory.scope(product));
    }
}
