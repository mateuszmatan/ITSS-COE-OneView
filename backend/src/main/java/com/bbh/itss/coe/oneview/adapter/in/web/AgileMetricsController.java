package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileMetricsUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.MetricSubject;
import com.bbh.itss.coe.oneview.domain.agile.BetterWhen;
import com.bbh.itss.coe.oneview.domain.agile.MetricEvidence;
import com.bbh.itss.coe.oneview.domain.agile.MetricMeasurement;
import com.bbh.itss.coe.oneview.domain.agile.MetricStatus;
import com.bbh.itss.coe.oneview.domain.agile.MetricUse;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static java.util.Locale.ROOT;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE;
import static org.springframework.http.MediaType.APPLICATION_JSON;

@RestController
@RequestMapping("/api/agile")
@RequiredArgsConstructor
public class AgileMetricsController {

    static final String METRIC = "AGILE_METRIC";
    static final String MEASUREMENT = "/products/{productId}/metrics/{metricCode}/measurements/{date}";

    private final AgileMetricsUseCase metrics;
    private final AgileViewer viewers;
    private final ActionRecorder actions;

    @GetMapping("/metrics/catalogue")
    public ResponseEntity<byte[]> catalogue() {
        return ResponseEntity.ok().contentType(APPLICATION_JSON).body(metrics.catalogue());
    }

    @GetMapping("/products/{productId}/metrics")
    public List<MetricUseResponse> metrics(@PathVariable long productId) {
        return metrics.metrics(viewers.current(), productId).stream().map(MetricUseResponse::of).toList();
    }

    @PutMapping("/products/{productId}/metrics/{metricCode}")
    public MetricUseResponse change(@PathVariable long productId, @PathVariable String metricCode,
                                    @RequestBody MetricUseRequest request) {
        Viewer viewer = viewers.current();
        MetricSubject subject = metrics.subject(productId, metricCode);
        return actions.record(record("UPDATE_AGILE_METRIC", subject),
                () -> MetricUseResponse.of(metrics.change(viewer, productId, subject.metricCode(),
                        request.version(), request.change())),
                (action, saved) -> action.done("Saved the metric " + subject.metricTitle() + " in Agile COE: "
                        + saved.status().label().toLowerCase(ROOT) + ", " + links(saved.evidence().size())));
    }

    @PutMapping(MEASUREMENT)
    public MetricUseResponse measure(@PathVariable long productId, @PathVariable String metricCode,
                                     @PathVariable @DateTimeFormat(iso = DATE) LocalDate date,
                                     @RequestBody(required = false) MeasurementRequest request) {
        Viewer viewer = viewers.current();
        MetricSubject subject = metrics.subject(productId, metricCode);
        BigDecimal value = request == null ? null : request.value();
        return MetricUseResponse.of(actions.record(record("RECORD_AGILE_METRIC_VALUE", subject),
                () -> metrics.measure(viewer, productId, subject.metricCode(), date, value),
                (action, saved) -> action.done("Recorded " + saved.reading(value) + " for "
                        + subject.metricTitle() + " on " + date + " in Agile COE")));
    }

    @DeleteMapping(MEASUREMENT)
    public MetricUseResponse removeMeasurement(@PathVariable long productId, @PathVariable String metricCode,
                                               @PathVariable @DateTimeFormat(iso = DATE) LocalDate date) {
        Viewer viewer = viewers.current();
        MetricSubject subject = metrics.subject(productId, metricCode);
        return MetricUseResponse.of(actions.record(record("REMOVE_AGILE_METRIC_VALUE", subject),
                () -> metrics.removeMeasurement(viewer, productId, subject.metricCode(), date),
                (action, saved) -> action.done("Removed the value of " + subject.metricTitle() + " on " + date
                        + " in Agile COE")));
    }

    static String links(int count) {
        return count == 1 ? "1 evidence link" : count + " evidence links";
    }

    private static ActionRecord record(String type, MetricSubject subject) {
        return AgileAssessmentController.productRecord(type, METRIC, subject.productId(), subject.productName(),
                subject.departmentId());
    }

    public record EvidenceRequest(String label, String url) {
    }

    public record MetricUseRequest(MetricStatus status, String owner, LocalDate implementedSince, String notes,
                                   String unit, BigDecimal target, BetterWhen betterWhen,
                                   List<EvidenceRequest> evidence, Long version) {

        MetricUse.Change change() {
            return new MetricUse.Change(status, owner, implementedSince, notes, unit, target, betterWhen,
                    emptyIfNull(evidence).stream()
                            .map(link -> link == null ? null : new MetricEvidence(link.label(), link.url()))
                            .toList());
        }
    }

    public record MeasurementRequest(BigDecimal value) {
    }

    public record EvidenceResponse(String label, String url) {
    }

    public record MeasurementResponse(LocalDate date, BigDecimal value) {

        static MeasurementResponse of(MetricMeasurement measurement) {
            return new MeasurementResponse(measurement.date(), measurement.value());
        }
    }

    public record MetricUseResponse(String metricCode, MetricStatus status, String owner, LocalDate implementedSince,
                                    String notes, String unit, BigDecimal target, BetterWhen betterWhen,
                                    List<EvidenceResponse> evidence, List<MeasurementResponse> measurements,
                                    Long version, Instant updatedAt) {

        static MetricUseResponse of(MetricUse use) {
            return new MetricUseResponse(use.metricCode(), use.status(), use.owner(), use.implementedSince(),
                    use.notes(), use.unit(), use.target(), use.betterWhen(),
                    use.evidence().stream().map(link -> new EvidenceResponse(link.label(), link.url())).toList(),
                    use.measurements().stream().map(MeasurementResponse::of).toList(), use.version(),
                    use.updatedAt());
        }
    }
}
