package com.bbh.itss.coe.oneview.application.qa;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationDashboardView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationRow;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityApplicationView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceDashboardView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceRow;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityDashboardUseCase;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualityDashboardView;
import com.bbh.itss.coe.oneview.application.qa.port.in.QualitySummaryView;
import com.bbh.itss.coe.oneview.application.qa.port.out.QualityMetricsPort;
import com.bbh.itss.coe.oneview.application.qa.port.out.QualityRepositoryPort;
import com.bbh.itss.coe.oneview.domain.qa.QualityGrafana;
import com.bbh.itss.coe.oneview.domain.qa.QualityMeasurement;
import com.bbh.itss.coe.oneview.domain.qa.QualityProfile;
import com.bbh.itss.coe.oneview.domain.qa.QualityRange;
import com.bbh.itss.coe.oneview.domain.qa.QualityTotals;
import com.bbh.itss.coe.oneview.domain.qa.QualityTrendPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.stream.Stream;

import static com.bbh.itss.coe.oneview.application.qa.port.in.QualityBusinessServiceRow.NO_BUSINESS_SERVICE;
import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static java.lang.String.CASE_INSENSITIVE_ORDER;
import static java.util.Comparator.comparing;
import static java.util.Comparator.naturalOrder;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@UseCase
public class QualityDashboardService implements QualityDashboardUseCase {

    private final QualityRepositoryPort repository;
    private final ProductRepositoryPort products;
    private final QualityMetricsPort metrics;
    private final QualityDirectory directory;

    public QualityDashboardService(QualityRepositoryPort repository, ProductRepositoryPort products,
                                   DepartmentRepositoryPort departments, QualityMetricsPort metrics) {
        this.repository = repository;
        this.products = products;
        this.metrics = metrics;
        this.directory = new QualityDirectory(repository, products, departments);
    }

    @Override
    @ReadOnly
    public QualityDashboardView dashboard(QualityRange range, String lineOfBusiness) {
        String wanted = trimToNull(lineOfBusiness);
        List<QualityBusinessServiceView> services = directory.businessServices();
        List<Measured> measured = measure(directory.applications().stream()
                .filter(application -> wanted == null || wanted.equals(application.lineOfBusiness())), range);
        List<QualityBusinessServiceRow> rows = new ArrayList<>(services.stream()
                .filter(service -> wanted == null || wanted.equals(service.lineOfBusiness()))
                .map(service -> new QualityBusinessServiceRow(service.departmentId(), service.name(),
                        service.lineOfBusiness(), totals(of(measured, service.departmentId()))))
                .toList());
        List<Measured> unassigned = of(measured, null);
        if (!unassigned.isEmpty()) {
            rows.add(new QualityBusinessServiceRow(null, NO_BUSINESS_SERVICE, null, totals(unassigned)));
        }
        return new QualityDashboardView(range, metrics.source(), linesOfBusiness(services), totals(measured),
                trend(measured), List.copyOf(rows));
    }

    @Override
    @ReadOnly
    public QualityBusinessServiceDashboardView businessService(long departmentId, QualityRange range) {
        QualityBusinessServiceView service = directory.businessService(departmentId);
        List<Measured> measured = measure(directory.applicationsOf(departmentId).stream(), range);
        return new QualityBusinessServiceDashboardView(range, metrics.source(), service, totals(measured),
                trend(measured), measured.stream()
                .map(one -> new QualityApplicationRow(one.application().productId(), one.application().name(),
                        one.application().code(), one.application().apolloId(), one.totals()))
                .sorted(comparing(QualityApplicationRow::name, CASE_INSENSITIVE_ORDER))
                .toList());
    }

    @Override
    @ReadOnly
    public QualityApplicationDashboardView application(long productId, QualityRange range) {
        QualityApplicationView application = directory.application(productId);
        QualityProfile profile = application.profile();
        if (!profile.visible()) {
            throw new NoSuchElementException(application.name() + " is not shown in QM Metrics");
        }
        QualityMeasurement measurement = profile.enabled() ? metrics.measure(productId, range)
                : QualityMeasurement.NONE;
        QualityTotals totals = profile.enabled() ? QualityTotals.of(measurement, application.effectiveTargets())
                : QualityTotals.NONE;
        return new QualityApplicationDashboardView(range, metrics.source(), application, totals,
                measurement.trend(), measurement.openDefects(), repository.loadGrafana().orElse(QualityGrafana.NONE)
                .panelsOf(profile.dashboardUrl(), application.apolloId(), range));
    }

    @Override
    @ReadOnly
    public QualitySummaryView summary(Long departmentId, Long productId) {
        List<QualityApplicationView> shown = scope(departmentId, productId).stream()
                .filter(application -> application.profile().visible())
                .toList();
        List<Measured> measured = measure(shown.stream(), QualityRange.DEFAULT);
        return new QualitySummaryView(metrics.source(), measured.size(), shown.size() - measured.size(),
                totals(measured));
    }

    private List<QualityApplicationView> scope(Long departmentId, Long productId) {
        if (productId != null) {
            return List.of(directory.application(productId));
        }
        if (departmentId == null) {
            return directory.applications();
        }
        if (!products.departmentExists(departmentId)) {
            throw notFound("Business service", departmentId);
        }
        return directory.applicationsOf(departmentId);
    }

    private List<Measured> measure(Stream<QualityApplicationView> applications, QualityRange range) {
        return applications.filter(application -> application.profile().counted())
                .map(application -> {
                    QualityMeasurement measurement = metrics.measure(application.productId(), range);
                    return new Measured(application, measurement,
                            QualityTotals.of(measurement, application.effectiveTargets()));
                })
                .toList();
    }

    private static List<Measured> of(List<Measured> measured, Long departmentId) {
        return measured.stream().filter(one -> Objects.equals(one.application().departmentId(), departmentId))
                .toList();
    }

    private static QualityTotals totals(List<Measured> measured) {
        return QualityTotals.sum(measured.stream().map(Measured::totals).toList());
    }

    private static List<QualityTrendPoint> trend(List<Measured> measured) {
        return QualityTrendPoint.sum(measured.stream().map(one -> one.measurement().trend()).toList());
    }

    private static List<String> linesOfBusiness(List<QualityBusinessServiceView> services) {
        return services.stream().map(QualityBusinessServiceView::lineOfBusiness).filter(Objects::nonNull).distinct()
                .sorted(CASE_INSENSITIVE_ORDER.thenComparing(naturalOrder()))
                .toList();
    }

    private record Measured(QualityApplicationView application, QualityMeasurement measurement,
                            QualityTotals totals) {
    }
}
