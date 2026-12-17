package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileReportUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentView;
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportRequestCommand;
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportRequestPreview;
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportRequested;
import com.bbh.itss.coe.oneview.application.agile.port.in.ReportUploaded;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileMetricRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentDocumentPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.MetricsCataloguePort;
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.ReportRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.domain.agile.AgileAccess;
import com.bbh.itss.coe.oneview.domain.agile.AgilePermission;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentMessages;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentReport;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot;
import com.bbh.itss.coe.oneview.domain.agile.DocumentKind;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAnalysis;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore;
import com.bbh.itss.coe.oneview.domain.agile.MetricsSummary;
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import com.bbh.itss.coe.oneview.domain.agile.ProductScope;
import com.bbh.itss.coe.oneview.domain.agile.ReportContent;
import com.bbh.itss.coe.oneview.domain.agile.ReportDocument;
import com.bbh.itss.coe.oneview.domain.agile.ReportMessages;
import com.bbh.itss.coe.oneview.domain.agile.ReportRequest;
import com.bbh.itss.coe.oneview.domain.agile.ReportUpload;
import com.bbh.itss.coe.oneview.domain.agile.UploadedReport;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import com.bbh.itss.coe.oneview.domain.shared.Timestamps;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REQUEST_REPORT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REVIEW_ASSESSMENT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_REPORTS;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_RESULTS;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED;
import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static org.apache.commons.lang3.ObjectUtils.firstNonNull;

@UseCase
public class AgileReportService implements AgileReportUseCase {

    private static final AgilePermission[] DOCUMENT_READERS = {REQUEST_REPORT, REVIEW_ASSESSMENT, VIEW_REPORTS};

    private final AssessmentRepositoryPort assessments;
    private final ReportRepositoryPort reports;
    private final AssessmentDocumentPort documents;
    private final AgileMetricRepositoryPort metrics;
    private final MetricsCataloguePort catalogue;
    private final Clock clock;
    private final AgileDirectory directory;
    private final AssessmentRecords records;
    private final AssessmentNotifier notifier;

    public AgileReportService(AssessmentRepositoryPort assessments, ReportRepositoryPort reports,
                              AssessmentDocumentPort documents, AgileMetricRepositoryPort metrics,
                              MetricsCataloguePort catalogue, NotificationRepositoryPort notifications,
                              AgileModelRepositoryPort model, AgileRepositoryPort repository,
                              AgileAccessRepositoryPort roles, AssessmentLookupPort lookup,
                              ProductRepositoryPort products, DepartmentRepositoryPort departments, Clock clock) {
        this.assessments = assessments;
        this.reports = reports;
        this.documents = documents;
        this.metrics = metrics;
        this.catalogue = catalogue;
        this.clock = clock;
        this.directory = new AgileDirectory(repository, roles, lookup, products, departments);
        this.records = new AssessmentRecords(assessments, model);
        this.notifier = new AssessmentNotifier(notifications, clock);
    }

    @Override
    @ReadOnly
    public ReportRequestPreview preview(Viewer viewer, long assessmentId) {
        Subject subject = subject(viewer, assessmentId);
        subject.access().require(REQUEST_REPORT, subject.scope());
        Participation participation = records.participation(assessmentId);
        subject.assessment().requireReportable(participation);
        AssessmentReport report = new AssessmentReport(team(subject.product()), subject.product().name(),
                subject.assessment(), participation, null, null, null, today(), false);
        AgileProfile profile = directory.profile(subject.product().id());
        return new ReportRequestPreview(firstNonNull(profile.coachEmail(), directory.settings().coachEmail()),
                subject.assessment().ownerEmail(), report.subject(), participation, report.fileNames());
    }

    @Override
    public ReportRequested requestReport(Viewer viewer, long assessmentId, ReportRequestCommand command) {
        Subject subject = subject(viewer, records.locked(assessmentId));
        subject.access().require(REQUEST_REPORT, subject.scope());
        MaturityAssessment assessment = subject.assessment();
        Participation participation = records.participation(assessmentId);
        assessment.requireReportable(participation);
        ReportRequest request = ReportRequest.of(command.recipient(), command.copyTo(), command.subject(),
                command.note());
        boolean again = assessment.reportRequested();
        Long departmentId = subject.product().departmentId();
        AssessmentSnapshot taken = again ? assessment.snapshot()
                : AssessmentSnapshot.of(records.liveScore(assessment, departmentId));
        MaturityAssessment requested = assessment.requestReport(command.version(), viewer.email(), request, taken,
                now());
        MaturityAssessment saved = again ? requested : assessments.saveAssessment(requested);
        AssessmentReport report = report(new Subject(saved, subject.product(), subject.scope(), subject.access()),
                participation, records.score(saved, departmentId), true);
        List<ReportDocument> files = Arrays.stream(DocumentKind.values()).map(kind -> document(kind, report))
                .toList();
        OutgoingNotification outgoing = notifier.record(saved.productId(), saved.id(),
                ReportMessages.reportRequest(request, firstNonNull(request.subject(), report.subject()),
                        report.text(viewer.email(), request.note())),
                files, viewer.email());
        return new ReportRequested(records.view(saved, today(), scores(subject)), again, outgoing);
    }

    @Override
    @ReadOnly
    public ReportDocument document(Viewer viewer, long assessmentId, DocumentKind kind) {
        Subject subject = subject(viewer, assessmentId);
        subject.access().requireAny(subject.scope(), DOCUMENT_READERS);
        if (!subject.assessment().resultsVisible()) {
            throw new IllegalStateException(MaturityAssessment.RESULTS_HIDDEN);
        }
        return document(kind, report(subject, records.participation(assessmentId),
                records.score(subject.assessment(), subject.product().departmentId()),
                subject.access().allows(REVIEW_ASSESSMENT, subject.scope())));
    }

    @Override
    public AssessmentView review(Viewer viewer, long assessmentId, Long version) {
        Subject subject = subject(viewer, assessmentId);
        subject.access().require(REVIEW_ASSESSMENT, subject.scope());
        return records.view(assessments.saveAssessment(subject.assessment().startReview(version, viewer.email(),
                now())), today(), scores(subject));
    }

    @Override
    public ReportUploaded upload(Viewer viewer, long assessmentId, ReportUpload upload) {
        Subject subject = subject(viewer, assessmentId);
        subject.access().require(REVIEW_ASSESSMENT, subject.scope());
        MaturityAssessment assessment = subject.assessment();
        assessment.requireFinalReport();
        Instant now = now();
        UploadedReport saved = reports.saveReport(upload.checked(assessmentId, viewer.email(), now),
                upload.content());
        boolean first = assessment.stage() != COMPLETED;
        MaturityAssessment completed = first ? assessments.saveAssessment(assessment.complete(viewer.email(), now,
                today(), directory.settings().validityMonths())) : assessment;
        ProductSummary product = subject.product();
        List<OutgoingNotification> outgoing = completed.ownerEmail() == null ? List.of()
                : List.of(notifier.record(product.id(), assessmentId, ReportMessages.reportUploaded(team(product),
                        product.name(), saved, completed, first, completed.ownerEmail()), viewer.email()));
        return new ReportUploaded(saved, first, outgoing);
    }

    @Override
    @ReadOnly
    public List<UploadedReport> reports(Viewer viewer, long assessmentId) {
        Subject subject = subject(viewer, assessmentId);
        subject.access().require(VIEW_REPORTS, subject.scope());
        return reports.findReports(assessmentId).stream().sorted(UploadedReport.NEWEST_FIRST).toList();
    }

    @Override
    @ReadOnly
    public ReportContent content(Viewer viewer, long reportId) {
        UploadedReport report = reports.loadReport(reportId).orElseThrow(() -> notFound("Report", reportId));
        Subject subject = subject(viewer, report.assessmentId());
        subject.access().require(VIEW_REPORTS, subject.scope());
        return new ReportContent(report, reports.loadContent(reportId));
    }

    private ReportDocument document(DocumentKind kind, AssessmentReport report) {
        return new ReportDocument(kind, report.fileName(kind), documents.render(kind, report));
    }

    private AssessmentReport report(Subject subject, Participation participation, MaturityScore score,
                                    boolean texts) {
        ProductSummary product = subject.product();
        MetricsSummary summary = catalogue.catalogue().summary(metrics.findMetrics(product.id()));
        return new AssessmentReport(team(product), product.name(), subject.assessment(), participation, score,
                MaturityAnalysis.of(score), summary, today(), texts);
    }

    private static boolean scores(Subject subject) {
        return subject.access().allows(VIEW_RESULTS, subject.scope());
    }

    private Subject subject(Viewer viewer, long assessmentId) {
        return subject(viewer, records.stored(assessmentId));
    }

    private Subject subject(Viewer viewer, MaturityAssessment assessment) {
        ProductSummary product = directory.product(assessment.productId());
        return new Subject(assessment, product, directory.scope(product), directory.access(viewer));
    }

    private String team(ProductSummary product) {
        return AssessmentMessages.team(directory.profile(product.id()).teamName(), product.name());
    }

    private Instant now() {
        return Timestamps.now(clock);
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private record Subject(MaturityAssessment assessment, ProductSummary product, ProductScope scope,
                           AgileAccess access) {
    }
}
