package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.AssessmentResponse;
import com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.NotifiedAssessmentResponse;
import com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.VersionRequest;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAssessmentUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDeliveryUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileReportUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentSubject;
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportRequestCommand;
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportRequestPreview;
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportRequested;
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportUploaded;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome;
import com.bbh.itss.coe.oneview.domain.agile.DocumentKind;
import com.bbh.itss.coe.oneview.domain.agile.ReportContent;
import com.bbh.itss.coe.oneview.domain.agile.ReportDocument;
import com.bbh.itss.coe.oneview.domain.agile.ReportUpload;
import com.bbh.itss.coe.oneview.domain.agile.UploadedReport;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.List;

import static com.bbh.itss.coe.oneview.adapter.in.web.AgileAssessmentController.record;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE;

@RestController
@RequestMapping("/api/agile")
@RequiredArgsConstructor
public class AgileReportController {

    static final String ASSESSMENT = AgileAssessmentController.ASSESSMENT;
    static final String REPORT = "AGILE_REPORT";
    private static final String IN_AGILE_COE = AgileAssessmentController.IN_AGILE_COE;

    private final AgileReportUseCase reports;
    private final AgileAssessmentUseCase assessments;
    private final AgileViewer viewers;
    private final ActionRecorder actions;
    private final AgileDeliveryUseCase deliveries;

    @GetMapping("/assessments/{id}/report-request/preview")
    public ReportRequestPreviewResponse preview(@PathVariable long id) {
        return ReportRequestPreviewResponse.of(reports.preview(viewers.current(), id));
    }

    @PostMapping("/assessments/{id}/report-request")
    public NotifiedAssessmentResponse requestReport(@PathVariable long id, @RequestBody ReportRequestBody request) {
        Viewer viewer = viewers.current();
        AssessmentSubject subject = assessments.subjectOfAssessment(id);
        Delivered<ReportRequested> requested = actions.record(record("REQUEST_AGILE_REPORT", ASSESSMENT, subject),
                () -> {
                    ReportRequested done = reports.requestReport(viewer, id, request.command());
                    return Delivered.of(done, List.of(done.outgoing()), deliveries);
                },
                (action, done) -> action.done(requested(done.value(), done.outcome())));
        return NotifiedAssessmentResponse.of(requested.value().assessment(), requested.outcome());
    }

    static String requested(ReportRequested requested, DeliveryOutcome outcome) {
        String from = IN_AGILE_COE + " from " + requested.outgoing().notification().recipient();
        if (!requested.again()) {
            return "Requested the report" + from + DeliveryResponse.told(outcome);
        }
        return outcome.allSent() ? "Sent the report request again" + from
                : "Recorded the report request again" + from + DeliveryResponse.told(outcome);
    }

    @GetMapping("/assessments/{id}/documents/{kind}")
    public ResponseEntity<byte[]> document(@PathVariable long id, @PathVariable String kind) {
        ReportDocument document = reports.document(viewers.current(), id, ReportDocument.kind(kind));
        return file(document.fileName(), document.contentType(), document.content());
    }

    @PostMapping("/assessments/{id}/review")
    public AssessmentResponse review(@PathVariable long id, @RequestBody(required = false) VersionRequest request) {
        Viewer viewer = viewers.current();
        AssessmentSubject subject = assessments.subjectOfAssessment(id);
        Long version = request == null ? null : request.version();
        return actions.record(record("REVIEW_AGILE_ASSESSMENT", ASSESSMENT, subject),
                () -> AssessmentResponse.of(reports.review(viewer, id, version)),
                "Took the assessment into review" + IN_AGILE_COE);
    }

    @PostMapping(path = "/assessments/{id}/reports", consumes = MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(CREATED)
    public ReportResponse upload(@PathVariable long id, @RequestPart(name = "file", required = false) MultipartFile file,
                                 @RequestParam(name = "note", required = false) String note) {
        Viewer viewer = viewers.current();
        AssessmentSubject subject = assessments.subjectOfAssessment(id);
        ReportUpload upload = new ReportUpload(file == null ? null : file.getOriginalFilename(), bytes(file), note);
        Delivered<ReportUploaded> uploaded = actions.record(record("UPLOAD_AGILE_REPORT", REPORT, subject),
                () -> {
                    ReportUploaded done = reports.upload(viewer, id, upload);
                    return Delivered.of(done, done.outgoing(), deliveries);
                },
                (action, done) -> action.done("Uploaded the final report " + done.value().report().fileName()
                        + IN_AGILE_COE + (done.value().completed() ? "; the assessment is completed" : " as a new version")
                        + DeliveryResponse.told(done.outcome())));
        return ReportResponse.of(uploaded.value().report());
    }

    @GetMapping("/assessments/{id}/reports")
    public List<ReportResponse> reports(@PathVariable long id) {
        return reports.reports(viewers.current(), id).stream().map(ReportResponse::of).toList();
    }

    @GetMapping("/reports/{reportId}/content")
    public ResponseEntity<byte[]> content(@PathVariable long reportId) {
        ReportContent content = reports.content(viewers.current(), reportId);
        return file(content.report().fileName(), content.report().contentType(), content.content());
    }

    static ResponseEntity<byte[]> file(String fileName, String contentType, byte[] content) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName, UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(contentType))
                .contentLength(content.length)
                .body(content);
    }

    private static byte[] bytes(MultipartFile file) {
        if (file == null) {
            return null;
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public record ReportRequestBody(String recipient, String copyTo, String subject, String note, Long version) {

        ReportRequestCommand command() {
            return new ReportRequestCommand(recipient, copyTo, subject, note, version);
        }
    }

    public record ReportRequestPreviewResponse(String recipient, String copyTo, String subject, int invited,
                                               int responded, Double participationRate,
                                               List<DocumentResponse> documents) {

        static ReportRequestPreviewResponse of(ReportRequestPreview preview) {
            return new ReportRequestPreviewResponse(preview.recipient(), preview.copyTo(), preview.subject(),
                    preview.participation().invited(), preview.participation().responded(),
                    preview.participation().rate(),
                    preview.documents().entrySet().stream()
                            .map(entry -> new DocumentResponse(entry.getKey(), entry.getValue())).toList());
        }
    }

    public record DocumentResponse(DocumentKind kind, String fileName) {
    }

    public record ReportResponse(long id, long assessmentId, String fileName, String contentType, long size,
                                 String note, String uploadedBy, Instant uploadedAt) {

        static ReportResponse of(UploadedReport report) {
            return new ReportResponse(report.id(), report.assessmentId(), report.fileName(), report.contentType(),
                    report.size(), report.note(), report.uploadedBy(), report.uploadedAt());
        }
    }
}
