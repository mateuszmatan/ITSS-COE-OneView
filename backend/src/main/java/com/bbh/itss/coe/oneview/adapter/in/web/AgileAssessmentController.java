package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileApplicationView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAssessmentUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDeliveryUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileProductView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentStart;
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentSubject;
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentView;
import com.bbh.itss.coe.oneview.application.agile.port.in.InvitationView;
import com.bbh.itss.coe.oneview.application.agile.port.in.MaturityResultsView;
import com.bbh.itss.coe.oneview.application.agile.port.in.Notified;
import com.bbh.itss.coe.oneview.application.agile.port.in.ParticipantView;
import com.bbh.itss.coe.oneview.domain.agile.AgileFramework;
import com.bbh.itss.coe.oneview.domain.agile.AgileNotification;
import com.bbh.itss.coe.oneview.domain.agile.AgilePermission;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentOpening;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStage;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus;
import com.bbh.itss.coe.oneview.domain.agile.CategoryScore;
import com.bbh.itss.coe.oneview.domain.agile.Delivery;
import com.bbh.itss.coe.oneview.domain.agile.DeliveryOutcome;
import com.bbh.itss.coe.oneview.domain.agile.DocumentKind;
import com.bbh.itss.coe.oneview.domain.agile.LabelCount;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAnalysis;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScale;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore;
import com.bbh.itss.coe.oneview.domain.agile.NotificationKind;
import com.bbh.itss.coe.oneview.domain.agile.Participant;
import com.bbh.itss.coe.oneview.domain.agile.Person;
import com.bbh.itss.coe.oneview.domain.agile.QuestionScore;
import com.bbh.itss.coe.oneview.domain.agile.SampleProducts;
import com.bbh.itss.coe.oneview.domain.agile.ScoredComment;
import com.bbh.itss.coe.oneview.domain.agile.SupportTopicCount;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.NO_CONTENT;
import static org.springframework.http.HttpStatus.OK;

@RestController
@RequestMapping("/api/agile")
@RequiredArgsConstructor
public class AgileAssessmentController {

    static final String ASSESSMENT = "AGILE_ASSESSMENT";
    static final String PARTICIPANTS = "AGILE_PARTICIPANTS";
    static final String IN_AGILE_COE = " in Agile COE";

    private final AgileAssessmentUseCase assessments;
    private final AgileViewer viewers;
    private final ActionRecorder actions;
    private final AgileDeliveryUseCase deliveries;

    @GetMapping("/products/{productId}")
    public ProductDashboardResponse product(@PathVariable long productId) {
        return ProductDashboardResponse.of(assessments.product(viewers.current(), productId));
    }

    @PostMapping("/products/{productId}/assessments")
    @ResponseStatus(CREATED)
    public NotifiedAssessmentResponse request(@PathVariable long productId,
                                              @RequestBody(required = false) AssessmentRequest request) {
        Viewer viewer = viewers.current();
        AssessmentSubject subject = assessments.subjectOfProduct(productId);
        String note = request == null ? null : request.note();
        Delivered<AssessmentView> requested = actions.record(record("REQUEST_AGILE_ASSESSMENT", ASSESSMENT, subject),
                () -> delivered(assessments.request(viewer, productId, note)),
                (action, saved) -> action.done("Requested an assessment" + IN_AGILE_COE
                        + DeliveryResponse.told(saved.outcome())));
        return NotifiedAssessmentResponse.of(requested.value(), requested.outcome());
    }

    @PostMapping("/products/{productId}/assessments/start")
    public ResponseEntity<NotifiedAssessmentResponse> start(@PathVariable long productId,
                                                            @RequestBody StartRequest request) {
        Viewer viewer = viewers.current();
        AssessmentSubject subject = assessments.subjectOfProduct(productId);
        Delivered<AssessmentStart> started = actions.record(record("START_AGILE_ASSESSMENT", ASSESSMENT, subject),
                () -> {
                    AssessmentStart start = assessments.start(viewer, productId, request.opening(), request.people());
                    return Delivered.of(start, start.outgoing(), deliveries);
                },
                (action, saved) -> action.done("Started the assessment" + IN_AGILE_COE + " with "
                        + people(saved.value().assessment().participation().invited()) + " invited, responses due on "
                        + saved.value().assessment().assessment().dueOn() + DeliveryResponse.told(saved.outcome())));
        return ResponseEntity.status(started.value().created() ? CREATED : OK)
                .body(NotifiedAssessmentResponse.of(started.value().assessment(), started.outcome()));
    }

    @PostMapping("/assessments/{id}/cancel")
    public AssessmentResponse cancel(@PathVariable long id, @RequestBody(required = false) VersionRequest request) {
        Viewer viewer = viewers.current();
        AssessmentSubject subject = assessments.subjectOfAssessment(id);
        Long version = request == null ? null : request.version();
        return actions.record(record("CANCEL_AGILE_ASSESSMENT", ASSESSMENT, subject),
                () -> AssessmentResponse.of(assessments.cancel(viewer, id, version)),
                (action, saved) -> action.done("Cancelled the assessment" + IN_AGILE_COE));
    }

    @GetMapping("/assessments/{id}/participants")
    public List<ParticipantResponse> participants(@PathVariable long id) {
        return assessments.participants(viewers.current(), id).stream().map(ParticipantResponse::of).toList();
    }

    @PostMapping("/assessments/{id}/participants")
    public InvitationResponse invite(@PathVariable long id, @RequestBody InviteRequest request) {
        Viewer viewer = viewers.current();
        AssessmentSubject subject = assessments.subjectOfAssessment(id);
        Delivered<InvitationView> invited = actions.record(record("INVITE_AGILE_PARTICIPANTS", PARTICIPANTS,
                        subject),
                () -> {
                    InvitationView view = assessments.invite(viewer, id, request.people(), request.message());
                    return Delivered.of(view, view.outgoing(), deliveries);
                },
                (action, done) -> action.done("Invited " + people(done.value().added()) + " to the assessment"
                        + IN_AGILE_COE + already(done.value().alreadyInvited().size())
                        + DeliveryResponse.told(done.outcome())));
        return InvitationResponse.of(invited.value(), invited.outcome());
    }

    @DeleteMapping("/assessments/{id}/participants/{participantId}")
    @ResponseStatus(NO_CONTENT)
    public void removeParticipant(@PathVariable long id, @PathVariable long participantId) {
        Viewer viewer = viewers.current();
        AssessmentSubject subject = assessments.subjectOfAssessment(id);
        actions.record(record("REMOVE_AGILE_PARTICIPANT", PARTICIPANTS, subject),
                () -> deliveries.deliver(assessments.removeParticipant(viewer, id, participantId)),
                (action, outcome) -> action.done("Took back an invitation to the assessment" + IN_AGILE_COE
                        + DeliveryResponse.told(outcome)));
    }

    @PostMapping("/assessments/{id}/reminders")
    public RemindersResponse remind(@PathVariable long id, @RequestBody(required = false) RemindRequest request) {
        Viewer viewer = viewers.current();
        AssessmentSubject subject = assessments.subjectOfAssessment(id);
        List<Long> chosen = request == null ? null : request.participantIds();
        Delivered<Integer> reminded = actions.record(record("REMIND_AGILE_PARTICIPANTS", PARTICIPANTS, subject),
                () -> delivered(assessments.remind(viewer, id, chosen)),
                (action, sent) -> action.done(reminded(sent.value(), sent.outcome())));
        return new RemindersResponse(reminded.value(), DeliveryResponse.of(reminded.outcome()));
    }

    @GetMapping("/assessments/{id}/results")
    public MaturityResultsResponse results(@PathVariable long id) {
        return MaturityResultsResponse.of(assessments.results(viewers.current(), id));
    }

    @GetMapping("/products/{productId}/notifications")
    public List<NotificationResponse> notifications(@PathVariable long productId) {
        return assessments.notifications(viewers.current(), productId).stream().map(NotificationResponse::of)
                .toList();
    }

    static String people(int count) {
        return count == 1 ? "1 person" : count + " people";
    }

    private <T> Delivered<T> delivered(Notified<T> notified) {
        return Delivered.of(notified.value(), notified.outgoing(), deliveries);
    }

    static String reminded(int count, DeliveryOutcome outcome) {
        String reminders = (count == 1 ? "1 reminder" : count + " reminders") + " for the assessment" + IN_AGILE_COE;
        if (outcome.allSent() || count == 0) {
            return "Sent " + reminders;
        }
        return "Recorded " + reminders + (outcome.total() == 0 ? "" : " (" + outcome.summary() + ")");
    }

    private static String already(int count) {
        return count == 0 ? "" : ", " + people(count) + " already invited";
    }

    static ActionRecord record(String type, String resource, AssessmentSubject subject) {
        return productRecord(type, resource, subject.productId(), subject.productName(), subject.departmentId());
    }

    static ActionRecord productRecord(String type, String resource, long productId, String productName,
                                      Long departmentId) {
        return ActionRecord.of(type, resource, productName, departmentId).withProductId(productId);
    }

    public record AssessmentRequest(String note) {
    }

    public record PersonRequest(String email, String name) {

        Person person() {
            return new Person(email, name);
        }
    }

    public record StartRequest(LocalDate dueOn, String ownerEmail, String invitationText,
                               List<PersonRequest> participants) {

        AssessmentOpening opening() {
            return new AssessmentOpening(dueOn, ownerEmail, invitationText);
        }

        List<Person> people() {
            return emptyIfNull(participants).stream().map(person -> person == null ? null : person.person()).toList();
        }
    }

    public record InviteRequest(List<PersonRequest> participants, String message) {

        List<Person> people() {
            return emptyIfNull(participants).stream().map(person -> person == null ? null : person.person()).toList();
        }
    }

    public record VersionRequest(Long version) {
    }

    public record RemindRequest(List<Long> participantIds) {
    }

    public record RemindersResponse(int reminded, DeliveryResponse delivery) {
    }

    public record NotifiedAssessmentResponse(@JsonUnwrapped AssessmentResponse assessment, DeliveryResponse delivery) {

        static NotifiedAssessmentResponse of(AssessmentView view, DeliveryOutcome outcome) {
            return new NotifiedAssessmentResponse(AssessmentResponse.of(view), DeliveryResponse.of(outcome));
        }
    }

    public record AssessmentResponse(long id, long productId, AssessmentStage stage, AssessmentStatus status,
                                     Instant requestedAt, String requestedBy, String requestNote, Instant startedAt,
                                     String startedBy, String ownerEmail, LocalDate dueOn, String invitationText,
                                     int thresholdPercent, int minimumResponses, int invited, int responded,
                                     Double participationRate,
                                     boolean thresholdReached, int responsesNeeded, Instant thresholdReachedAt,
                                     Instant reportRequestedAt, String reportRequestedBy, String reportRecipient,
                                     String reportNote, Instant reviewStartedAt, String reviewer,
                                     Instant completedAt, LocalDate validUntil, Instant cancelledAt,
                                     boolean resultsVisible, boolean preliminary, Double overallScore,
                                     String overallLabel, Double satisfaction, int reports, long version) {

        static AssessmentResponse of(AssessmentView view) {
            if (view == null) {
                return null;
            }
            MaturityAssessment assessment = view.assessment();
            return new AssessmentResponse(assessment.id(), assessment.productId(), assessment.stage(), view.status(),
                    assessment.requestedAt(), assessment.requestedBy(), assessment.requestNote(),
                    assessment.startedAt(), assessment.startedBy(), assessment.ownerEmail(), assessment.dueOn(),
                    assessment.invitationText(), assessment.thresholdPercent(), MaturityAssessment.MINIMUM_RESPONSES,
                    view.participation().invited(),
                    view.participation().responded(), view.participation().rate(), view.thresholdReached(),
                    view.responsesNeeded(), assessment.thresholdReachedAt(), assessment.reportRequestedAt(),
                    assessment.reportRequestedBy(), assessment.reportRecipient(), assessment.reportNote(),
                    assessment.reviewStartedAt(), assessment.reviewer(), assessment.completedAt(),
                    assessment.validUntil(), assessment.cancelledAt(), view.resultsVisible(),
                    assessment.preliminary(), MaturityScale.rounded(view.overallScore()),
                    MaturityScale.categoryLabel(view.overallScore()), MaturityScale.rounded(view.satisfaction()),
                    view.reports(), assessment.version());
        }
    }

    public record ProductResponse(long productId, String name, String code, String apolloId, Long departmentId,
                                  String departmentName, String pillar, boolean enabled, String teamName,
                                  AgileFramework framework, String coach, String coachEmail, boolean sample) {

        static ProductResponse of(AgileApplicationView view) {
            AgileProfile profile = view.profile();
            return new ProductResponse(view.productId(), view.name(), view.code(), view.apolloId(),
                    view.departmentId(), view.departmentName(), view.pillar(), profile.enabled(), profile.teamName(),
                    profile.framework(), profile.coach(), profile.coachEmail(), SampleProducts.isSample(view.code()));
        }
    }

    public record ProductSettingsResponse(int participationThreshold, int minimumResponses, int validityMonths,
                                          boolean validityConfirmed, int reminderAfterDays, int responseDays,
                                          String coachEmail, String invitationText) {

        static ProductSettingsResponse of(AgileSettings settings) {
            return new ProductSettingsResponse(settings.participationThreshold(),
                    MaturityAssessment.MINIMUM_RESPONSES, settings.validityMonths(),
                    settings.validityConfirmed(), settings.reminderAfterDays(), settings.responseDays(),
                    settings.coachEmail(), settings.invitationText());
        }
    }

    public record MyInvitationResponse(String token, boolean completed) {

        static MyInvitationResponse of(Participant participant) {
            return participant == null ? null : new MyInvitationResponse(participant.token(), participant.completed());
        }
    }

    public record ProductDashboardResponse(ProductResponse product, AssessmentStatus status,
                                           AssessmentResponse current, List<AssessmentResponse> history,
                                           LocalDate nextAssessmentDueOn, ProductSettingsResponse settings,
                                           MyInvitationResponse myQuestionnaire,
                                           Set<AgilePermission> permissions) {

        static ProductDashboardResponse of(AgileProductView view) {
            return new ProductDashboardResponse(ProductResponse.of(view.product()), view.product().status(),
                    AssessmentResponse.of(view.current()),
                    view.history().stream().map(AssessmentResponse::of).toList(), view.nextAssessmentDueOn(),
                    ProductSettingsResponse.of(view.settings()), MyInvitationResponse.of(view.myInvitation()),
                    view.permissions());
        }
    }

    public record ParticipantResponse(long id, String email, String name, Instant invitedAt, LocalDate completedOn,
                                      int reminders, Instant remindedAt, String link) {

        static ParticipantResponse of(ParticipantView view) {
            Participant participant = view.participant();
            return new ParticipantResponse(participant.id(), participant.email(), participant.name(),
                    participant.invitedAt(), participant.completedOn(), participant.reminders(),
                    participant.remindedAt(), view.link());
        }
    }

    public record InvitationResponse(int added, List<String> alreadyInvited, List<ParticipantResponse> participants,
                                     DeliveryResponse delivery) {

        static InvitationResponse of(InvitationView view, DeliveryOutcome outcome) {
            return new InvitationResponse(view.added(), view.alreadyInvited(),
                    view.participants().stream().map(ParticipantResponse::of).toList(), DeliveryResponse.of(outcome));
        }
    }

    public record NotificationResponse(long id, Long assessmentId, NotificationKind kind, String recipient,
                                       String copyTo, String subject, String body, List<DocumentKind> attachments,
                                       Delivery delivery, String deliveryDetail, Instant createdAt,
                                       String createdBy) {

        static NotificationResponse of(AgileNotification notification) {
            return new NotificationResponse(notification.id(), notification.assessmentId(), notification.kind(),
                    notification.recipient(), notification.copyTo(), notification.subject(), notification.body(),
                    notification.attachments(), notification.delivery(), notification.deliveryDetail(),
                    notification.createdAt(), notification.createdBy());
        }
    }

    public record QuestionResultResponse(long questionId, String code, String title, String shortTitle,
                                         Double average, String label, double unknownShare, List<Integer> counts,
                                         boolean uncertain) {

        static QuestionResultResponse of(QuestionScore score) {
            return new QuestionResultResponse(score.question().id(), score.question().code(), score.question().title(),
                    score.question().shortTitle(), MaturityScale.rounded(score.average()), score.label(),
                    MaturityScale.percent(score.unknownShare()), score.counts(),
                    MaturityAnalysis.uncertain(score.unknownShare()));
        }
    }

    public record CategoryResultResponse(long categoryId, String code, String name, Double average, String label,
                                         double unknownShare, Double previousAverage,
                                         List<QuestionResultResponse> questions, boolean uncertain) {

        static CategoryResultResponse of(CategoryScore score, AssessmentSnapshot previous) {
            long categoryId = score.category().id();
            return new CategoryResultResponse(categoryId, score.category().code(), score.category().name(),
                    MaturityScale.rounded(score.average()), score.label(), MaturityScale.percent(score.unknownShare()),
                    previous == null ? null : MaturityScale.rounded(previous.average(categoryId)),
                    score.questions().stream().map(QuestionResultResponse::of).toList(),
                    MaturityAnalysis.uncertain(score.unknownShare()));
        }
    }

    public record UnknownResponse(int answers, int total, double share) {
    }

    public record PreviousResponse(long assessmentId, Instant completedAt, Double overall, String overallLabel) {

        static PreviousResponse of(MaturityAssessment previous) {
            if (previous == null) {
                return null;
            }
            Double overall = previous.snapshot().overall();
            return new PreviousResponse(previous.id(), previous.completedAt(), MaturityScale.rounded(overall),
                    MaturityScale.categoryLabel(overall));
        }
    }

    public record SupportTopicResponse(String name, int count, double share) {

        static SupportTopicResponse of(SupportTopicCount topic) {
            return new SupportTopicResponse(topic.name(), topic.count(), MaturityScale.percent(topic.share()));
        }
    }

    public record MaturityResultsResponse(long assessmentId, boolean preliminary, int responses, int invited,
                                          Double overall, String overallLabel, Double satisfaction,
                                          List<Integer> satisfactionDistribution,
                                          List<CategoryResultResponse> categories, List<LabelCount> distribution,
                                          UnknownResponse unknown, PreviousResponse previous,
                                          List<SupportTopicResponse> supportTopics, List<ScoredComment> comments,
                                          List<String> supportTexts, double uncertainPercent) {

        static MaturityResultsResponse of(MaturityResultsView view) {
            MaturityScore score = view.score();
            AssessmentSnapshot previous = view.previous() == null ? null : view.previous().snapshot();
            return new MaturityResultsResponse(view.assessment().id(), view.assessment().preliminary(),
                    score.responses(), view.participation().invited(), MaturityScale.rounded(score.overall()),
                    score.overallLabel(), MaturityScale.rounded(score.satisfaction()),
                    score.satisfactionDistribution(),
                    score.categories().stream().map(category -> CategoryResultResponse.of(category, previous))
                            .toList(),
                    score.distribution(),
                    new UnknownResponse(score.unknown().answers(), score.unknown().total(),
                            MaturityScale.percent(score.unknown().share())),
                    PreviousResponse.of(view.previous()),
                    score.supportTopics().stream().map(SupportTopicResponse::of).toList(),
                    view.texts() ? score.comments() : List.of(),
                    view.texts() ? score.supportTexts() : List.of(), MaturityAnalysis.UNCERTAIN_PERCENT);
        }
    }
}
