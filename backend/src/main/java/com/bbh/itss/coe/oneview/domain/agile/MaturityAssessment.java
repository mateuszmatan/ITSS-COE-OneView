package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.With;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.COMPLETED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REPORT_REQUESTED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REQUESTED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.UNDER_REVIEW;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.OVERDUE;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.READY_FOR_REVIEW;
import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static java.util.Comparator.comparing;
import static java.util.Comparator.nullsFirst;
import static java.util.Comparator.reverseOrder;
import static java.util.Locale.ROOT;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@With
public record MaturityAssessment(Long id, long productId, AssessmentStage stage, Instant requestedAt,
                                 String requestedBy, String requestNote, Instant startedAt, String startedBy,
                                 String ownerEmail, LocalDate dueOn, String invitationText, int thresholdPercent,
                                 Instant thresholdReachedAt, Instant reportRequestedAt, String reportRequestedBy,
                                 String reportRecipient, String reportNote, Instant reviewStartedAt, String reviewer,
                                 Instant completedAt, LocalDate validUntil, Instant cancelledAt,
                                 AssessmentSnapshot snapshot, Long version) {

    public static final int MAX_NOTE = 2000;
    public static final int MAX_INVITATION_TEXT = AgileSettings.MAX_INVITATION_TEXT;
    public static final String NO_LONGER_TAKES_RESPONSES = "This assessment no longer takes responses.";
    public static final int MINIMUM_RESPONSES = 3;
    public static final String MINIMUM_REQUIRED = "At least " + MINIMUM_RESPONSES + " responses are required to "
            + "request a report, so that no single person's answers can be read.";
    public static final String RESULTS_HIDDEN = "Results are shown once the report is requested. Requesting the "
            + "report closes the questionnaire, so nobody can work out one person's answers from changes in the "
            + "results.";
    public static final Comparator<MaturityAssessment> NEWEST_FIRST =
            comparing(MaturityAssessment::requestedAt, reverseOrder())
                    .thenComparing(MaturityAssessment::id, nullsFirst(Comparator.<Long>naturalOrder().reversed()));

    public MaturityAssessment {
        requestedBy = EmailAddress.normalised(requestedBy);
        requestNote = trimToNull(requestNote);
        startedBy = EmailAddress.normalised(startedBy);
        ownerEmail = EmailAddress.normalised(ownerEmail);
        invitationText = trimToNull(invitationText);
    }

    public static MaturityAssessment request(long productId, String requestedBy, String note, int thresholdPercent,
                                             Instant now) {
        MaturityAssessment requested = new MaturityAssessment(null, productId, REQUESTED, now, requestedBy, note, null,
                null, null, null, null, thresholdPercent, null, null, null, null, null, null, null, null, null, null,
                null, null);
        new ValidationProblems().fits("note", requested.requestNote(), MAX_NOTE).throwIfAny();
        return requested;
    }

    public static Optional<MaturityAssessment> current(Collection<MaturityAssessment> assessments) {
        return assessments.stream().filter(assessment -> assessment.stage() != CANCELLED).min(NEWEST_FIRST);
    }

    public static LocalDate nextDueOn(Collection<MaturityAssessment> assessments) {
        return assessments.stream().filter(assessment -> assessment.stage() == COMPLETED).min(NEWEST_FIRST)
                .map(MaturityAssessment::validUntil).orElse(null);
    }

    public static void requireNoneOpen(Collection<MaturityAssessment> assessments, String productName) {
        if (assessments.stream().anyMatch(MaturityAssessment::open)) {
            throw new IllegalStateException(alreadyOpen(productName));
        }
    }

    public static String alreadyOpen(String productName) {
        return "An assessment of " + productName + " is already open.";
    }

    public static String notTakingPart(String productName) {
        return productName + " does not take part in Agile COE.";
    }

    public static String participationRequired(int thresholdPercent) {
        return "At least " + thresholdPercent + "% participation is required to request a report.";
    }

    public MaturityAssessment start(String startedBy, Instant now, LocalDate today, AssessmentOpening opening,
                                    AgileSettings settings) {
        requireMove(IN_PROGRESS);
        opening.check(new ValidationProblems(), today).throwIfAny();
        return withStage(IN_PROGRESS)
                .withStartedAt(now)
                .withStartedBy(startedBy)
                .withDueOn(getIfNull(opening.dueOn(), () -> today.plusDays(settings.responseDays())))
                .withOwnerEmail(getIfNull(opening.ownerEmail(), startedBy))
                .withInvitationText(getIfNull(opening.invitationText(), settings.invitationText()))
                .withThresholdPercent(settings.participationThreshold());
    }

    public MaturityAssessment cancel(Long expectedVersion, Instant now) {
        requireVersion(expectedVersion);
        if (!open()) {
            throw new IllegalStateException("The assessment is " + stage.label().toLowerCase(ROOT)
                    + " and can no longer be cancelled.");
        }
        requireMove(CANCELLED);
        return withStage(CANCELLED).withCancelledAt(now);
    }

    public MaturityAssessment requestReport(Long expectedVersion, String requestedBy, ReportRequest request,
                                            AssessmentSnapshot taken, Instant now) {
        requireVersion(expectedVersion);
        if (reportRequested()) {
            return this;
        }
        requireMove(REPORT_REQUESTED);
        return withStage(REPORT_REQUESTED)
                .withReportRequestedAt(now)
                .withReportRequestedBy(EmailAddress.normalised(requestedBy))
                .withReportRecipient(request.recipient())
                .withReportNote(request.note())
                .withSnapshot(taken);
    }

    public MaturityAssessment startReview(Long expectedVersion, String reviewedBy, Instant now) {
        requireVersion(expectedVersion);
        if (stage != REPORT_REQUESTED) {
            throw new IllegalStateException("Only an assessment whose report was requested is taken into review; "
                    + "this one is " + stage.label().toLowerCase(ROOT) + ".");
        }
        return withStage(UNDER_REVIEW).withReviewStartedAt(now).withReviewer(EmailAddress.normalised(reviewedBy));
    }

    public MaturityAssessment complete(String uploadedBy, Instant now, LocalDate today, int validityMonths) {
        requireFinalReport();
        if (stage == COMPLETED) {
            return this;
        }
        return withStage(COMPLETED)
                .withCompletedAt(now)
                .withValidUntil(today.plusMonths(validityMonths))
                .withReviewer(getIfNull(reviewer, EmailAddress.normalised(uploadedBy)));
    }

    public void requireReportable(Participation participation) {
        if (stage != IN_PROGRESS && !reportRequested()) {
            throw new IllegalStateException("A report is requested from an assessment in progress; this one is "
                    + stage.label().toLowerCase(ROOT) + ".");
        }
        if (!thresholdReached(participation)) {
            throw new IllegalStateException(participationRequired(thresholdPercent));
        }
        if (!enoughResponses(participation)) {
            throw new IllegalStateException(MINIMUM_REQUIRED);
        }
    }

    public void requireFinalReport() {
        if (!reportRequested() && stage != COMPLETED) {
            throw new IllegalStateException("A final report is uploaded once the report was requested; this "
                    + "assessment is " + stage.label().toLowerCase(ROOT) + ".");
        }
    }

    public boolean reportRequested() {
        return stage == REPORT_REQUESTED || stage == UNDER_REVIEW;
    }

    public boolean open() {
        return stage.open();
    }

    public boolean takesResponses() {
        return stage == IN_PROGRESS;
    }

    public boolean preliminary() {
        return stage != COMPLETED;
    }

    public boolean thresholdReached(Participation participation) {
        return participation.reached(thresholdPercent);
    }

    public boolean reportable(Participation participation) {
        return thresholdReached(participation) && enoughResponses(participation);
    }

    public int responsesNeeded(Participation participation) {
        return participation.needed(thresholdPercent);
    }

    public boolean resultsVisible() {
        return stage.closesQuestionnaire();
    }

    private static boolean enoughResponses(Participation participation) {
        return participation.responded() >= MINIMUM_RESPONSES;
    }

    public AssessmentStatus status(LocalDate today, Participation participation) {
        return status(today, participation, true);
    }

    public AssessmentStatus status(LocalDate today, Participation participation, boolean current) {
        AssessmentStatus status = rawStatus(today, participation);
        if (status != OVERDUE || current) {
            return status;
        }
        return switch (stage) {
            case COMPLETED -> AssessmentStatus.COMPLETED;
            case REQUESTED -> AssessmentStatus.REQUESTED;
            default -> reportable(participation) ? READY_FOR_REVIEW : AssessmentStatus.IN_PROGRESS;
        };
    }

    private AssessmentStatus rawStatus(LocalDate today, Participation participation) {
        return switch (stage) {
            case CANCELLED -> NOT_STARTED;
            case COMPLETED -> before(validUntil, today) ? OVERDUE : AssessmentStatus.COMPLETED;
            case REQUESTED -> before(dueOn, today) ? OVERDUE : AssessmentStatus.REQUESTED;
            case IN_PROGRESS -> before(dueOn, today) ? OVERDUE
                    : reportable(participation) ? READY_FOR_REVIEW : AssessmentStatus.IN_PROGRESS;
            case REPORT_REQUESTED -> AssessmentStatus.REPORT_REQUESTED;
            case UNDER_REVIEW -> AssessmentStatus.UNDER_REVIEW;
        };
    }

    public Optional<MaturityAssessment> previous(Collection<MaturityAssessment> ofProduct) {
        return ofProduct.stream()
                .filter(other -> other.productId() == productId && !Objects.equals(other.id(), id))
                .filter(other -> other.stage() != CANCELLED && other.snapshot() != null)
                .filter(other -> NEWEST_FIRST.compare(this, other) < 0)
                .min(NEWEST_FIRST);
    }

    private void requireVersion(Long expectedVersion) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
    }

    private void requireMove(AssessmentStage next) {
        if (!stage.movesTo(next)) {
            throw new IllegalStateException("The assessment is " + stage.label().toLowerCase(ROOT) + " and cannot be "
                    + next.label().toLowerCase(ROOT) + ".");
        }
    }

    private static boolean before(LocalDate day, LocalDate today) {
        return day != null && day.isBefore(today);
    }
}
