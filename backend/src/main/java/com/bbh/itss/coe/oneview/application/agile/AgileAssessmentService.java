package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileApplicationView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAssessmentUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileProductView;
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentStart;
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentSubject;
import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentView;
import com.bbh.itss.coe.oneview.application.agile.port.in.InvitationView;
import com.bbh.itss.coe.oneview.application.agile.port.in.MaturityResultsView;
import com.bbh.itss.coe.oneview.application.agile.port.in.Notified;
import com.bbh.itss.coe.oneview.application.agile.port.in.ParticipantView;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.domain.agile.AgileAccess;
import com.bbh.itss.coe.oneview.domain.agile.AgileNotification;
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile;
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentMessages;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentOpening;
import com.bbh.itss.coe.oneview.domain.agile.Invitations;
import com.bbh.itss.coe.oneview.domain.agile.Invitee;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore;
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;
import com.bbh.itss.coe.oneview.domain.agile.Participant;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import com.bbh.itss.coe.oneview.domain.agile.Person;
import com.bbh.itss.coe.oneview.domain.agile.ProductScope;
import com.bbh.itss.coe.oneview.domain.agile.RandomKeys;
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import com.bbh.itss.coe.oneview.domain.shared.Timestamps;
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.MANAGE_PARTICIPANTS;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REQUEST_ASSESSMENT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REVIEW_ASSESSMENT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.SEND_REMINDERS;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.START_ASSESSMENT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT;
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_RESULTS;
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.REQUESTED;
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED;
import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static org.apache.commons.collections4.ListUtils.emptyIfNull;
import static org.apache.commons.lang3.ObjectUtils.firstNonNull;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@UseCase
public class AgileAssessmentService implements AgileAssessmentUseCase {

    public static final int NOTIFICATIONS = 200;
    public static final String NOT_IN_PROGRESS = "People are invited only while the assessment is in progress.";
    public static final String NO_REMINDERS = "Reminders are sent only while the assessment is in progress.";
    public static final String NO_REMOVAL = "Invitations are taken back only while the assessment is in progress.";
    public static final String CHOOSE_PEOPLE = "enter at least one e-mail address";
    public static final String NOT_INVITED = "choose a person invited to this assessment";

    private final AssessmentRepositoryPort assessments;
    private final NotificationRepositoryPort notifications;
    private final AgileAccessRepositoryPort roles;
    private final Clock clock;
    private final AgileDirectory directory;
    private final AssessmentRecords records;
    private final AssessmentNotifier notifier;
    private final RandomGenerator random = new SecureRandom();

    public AgileAssessmentService(AssessmentRepositoryPort assessments, NotificationRepositoryPort notifications,
                                  AgileModelRepositoryPort model, AgileRepositoryPort repository,
                                  AgileAccessRepositoryPort roles,
                                  AssessmentLookupPort lookup, ProductRepositoryPort products,
                                  DepartmentRepositoryPort departments, Clock clock) {
        this.assessments = assessments;
        this.notifications = notifications;
        this.roles = roles;
        this.clock = clock;
        this.directory = new AgileDirectory(repository, roles, lookup, products, departments);
        this.records = new AssessmentRecords(assessments, model);
        this.notifier = new AssessmentNotifier(notifications, clock);
    }

    @Override
    @ReadOnly
    public AssessmentSubject subjectOfProduct(long productId) {
        ProductSummary product = directory.product(productId);
        return new AssessmentSubject(null, product.id(), product.name(), product.departmentId());
    }

    @Override
    @ReadOnly
    public AssessmentSubject subjectOfAssessment(long assessmentId) {
        ProductSummary product = directory.product(records.stored(assessmentId).productId());
        return new AssessmentSubject(assessmentId, product.id(), product.name(), product.departmentId());
    }

    @Override
    @ReadOnly
    public AgileProductView product(Viewer viewer, long productId) {
        ProductSummary product = directory.product(productId);
        ProductScope scope = directory.scope(product);
        AgileAccess access = directory.access(viewer);
        access.require(VIEW_PRODUCT, scope);
        List<MaturityAssessment> all = records.ofProduct(productId);
        List<AssessmentView> history = records.views(all, today(), access.allows(VIEW_RESULTS, scope));
        Optional<MaturityAssessment> current = MaturityAssessment.current(all);
        AssessmentView currentView = current.flatMap(assessment -> history.stream()
                .filter(view -> Objects.equals(view.assessment().id(), assessment.id())).findFirst()).orElse(null);
        Participant mine = current.flatMap(assessment -> assessments.findParticipants(assessment.id()).stream()
                .filter(participant -> participant.invites(viewer.email())).findFirst()).orElse(null);
        AgileApplicationView application = new AgileApplicationView(product.id(), product.code(), product.name(),
                product.apolloId(), product.departmentId(), product.departmentName(), scope.pillar(),
                directory.profile(productId), currentView == null ? NOT_STARTED : currentView.status());
        return new AgileProductView(application, currentView, history, MaturityAssessment.nextDueOn(all),
                directory.settings(), mine, access.permissions(scope));
    }

    @Override
    public Notified<AssessmentView> request(Viewer viewer, long productId, String note) {
        ProductSummary product = directory.product(productId);
        ProductScope scope = directory.scope(product);
        AgileAccess access = directory.access(viewer);
        access.require(REQUEST_ASSESSMENT, scope);
        AgileProfile profile = takingPart(product);
        assessments.lockProduct(productId);
        MaturityAssessment.requireNoneOpen(assessments.findAssessments(productId), product.name());
        MaturityAssessment saved = assessments.saveAssessment(MaturityAssessment.request(productId, viewer.email(),
                note, directory.settings().participationThreshold(), now()));
        List<String> owners = roles.findAssignments().stream()
                .filter(assignment -> assignment.role() == SYSTEM_OWNER && assignment.covers(scope))
                .map(RoleAssignment::email).distinct().sorted().toList();
        List<OutgoingNotification> outgoing = owners.isEmpty() ? List.of()
                : List.of(notifier.record(productId, saved.id(), AssessmentMessages.request(team(profile, product),
                        product.name(), viewer.displayName(), saved.requestNote(), owners), viewer.email()));
        return new Notified<>(records.view(saved, today(), access.allows(VIEW_RESULTS, scope)), outgoing);
    }

    @Override
    public AssessmentStart start(Viewer viewer, long productId, AssessmentOpening opening, List<Person> people) {
        ProductSummary product = directory.product(productId);
        ProductScope scope = directory.scope(product);
        AgileAccess access = directory.access(viewer);
        access.require(START_ASSESSMENT, scope);
        AgileProfile profile = takingPart(product);
        assessments.lockProduct(productId);
        Optional<MaturityAssessment> open = assessments.findAssessments(productId).stream()
                .filter(MaturityAssessment::open).min(MaturityAssessment.NEWEST_FIRST);
        if (open.isPresent() && open.get().stage() != REQUESTED) {
            throw new IllegalStateException(MaturityAssessment.alreadyOpen(product.name()));
        }
        LocalDate today = today();
        Instant now = now();
        ValidationProblems problems = opening.check(new ValidationProblems(), today);
        List<Invitee> invitees = Invitee.parse(problems, "participants", people);
        problems.throwIfAny();
        AgileSettings settings = directory.settings();
        MaturityAssessment requested = open.orElseGet(() -> MaturityAssessment.request(productId, viewer.email(),
                null, settings.participationThreshold(), now));
        MaturityAssessment started = assessments.saveAssessment(requested.start(viewer.email(), now, today, opening,
                settings));
        Invited invited = invite(viewer, product, profile, started, invitees, started.invitationText(), settings,
                now);
        return new AssessmentStart(records.view(started, today, access.allows(VIEW_RESULTS, scope)), open.isEmpty(),
                invited.outgoing());
    }

    @Override
    public AssessmentView cancel(Viewer viewer, long assessmentId, Long version) {
        MaturityAssessment assessment = records.stored(assessmentId);
        ProductScope scope = directory.scope(directory.product(assessment.productId()));
        AgileAccess access = directory.access(viewer);
        if (assessment.stage() == REQUESTED) {
            access.requireAny(scope, REQUEST_ASSESSMENT, START_ASSESSMENT);
        } else {
            access.require(START_ASSESSMENT, scope);
        }
        return records.view(assessments.saveAssessment(assessment.cancel(version, now())), today(),
                access.allows(VIEW_RESULTS, scope));
    }

    @Override
    @ReadOnly
    public List<ParticipantView> participants(Viewer viewer, long assessmentId) {
        MaturityAssessment assessment = records.stored(assessmentId);
        ProductScope scope = directory.scope(directory.product(assessment.productId()));
        AgileAccess access = directory.access(viewer);
        access.require(VIEW_PRODUCT, scope);
        boolean manage = access.allows(MANAGE_PARTICIPANTS, scope);
        if (!manage && !access.allows(VIEW_RESULTS, scope)) {
            return List.of();
        }
        return participants(assessment, manage, directory.settings());
    }

    @Override
    public InvitationView invite(Viewer viewer, long assessmentId, List<Person> people, String message) {
        MaturityAssessment assessment = records.locked(assessmentId);
        ProductSummary product = directory.product(assessment.productId());
        directory.access(viewer).require(MANAGE_PARTICIPANTS, directory.scope(product));
        if (!assessment.takesResponses()) {
            throw new IllegalStateException(NOT_IN_PROGRESS);
        }
        ValidationProblems problems = new ValidationProblems();
        if (emptyIfNull(people).isEmpty()) {
            problems.add("participants", CHOOSE_PEOPLE);
        }
        List<Invitee> invitees = Invitee.parse(problems, "participants", people);
        String text = trimToNull(message);
        problems.fits("message", text, MaturityAssessment.MAX_INVITATION_TEXT).throwIfAny();
        AgileSettings settings = directory.settings();
        Invited invited = invite(viewer, product, directory.profile(product.id()), assessment, invitees,
                firstNonNull(text, assessment.invitationText(), settings.invitationText()), settings, now());
        return new InvitationView(invited.invitations().added().size(), invited.invitations().alreadyInvited(),
                participants(assessment, true, settings), invited.outgoing());
    }

    @Override
    public List<OutgoingNotification> removeParticipant(Viewer viewer, long assessmentId, long participantId) {
        MaturityAssessment assessment = records.locked(assessmentId);
        ProductSummary product = directory.product(assessment.productId());
        directory.access(viewer).require(MANAGE_PARTICIPANTS, directory.scope(product));
        Participant participant = assessments.findParticipants(assessmentId).stream()
                .filter(invited -> Objects.equals(invited.id(), participantId)).findFirst()
                .orElseThrow(() -> notFound("Participant", participantId));
        if (participant.completed()) {
            throw new IllegalStateException(Participant.HAS_RESPONDED);
        }
        if (!assessment.takesResponses()) {
            throw new IllegalStateException(NO_REMOVAL);
        }
        assessments.deleteParticipant(participantId);
        Participation participation = records.participation(assessmentId);
        if (records.reachesThreshold(assessment, participation, now()) && assessment.ownerEmail() != null) {
            return List.of(notifier.record(product.id(), assessmentId, AssessmentMessages.thresholdReached(
                    team(directory.profile(product.id()), product), participation, assessment.thresholdPercent(),
                    assessment.ownerEmail()), viewer.email()));
        }
        return List.of();
    }

    @Override
    public Notified<Integer> remind(Viewer viewer, long assessmentId, List<Long> participantIds) {
        MaturityAssessment assessment = records.locked(assessmentId);
        ProductSummary product = directory.product(assessment.productId());
        directory.access(viewer).require(SEND_REMINDERS, directory.scope(product));
        if (!assessment.takesResponses()) {
            throw new IllegalStateException(NO_REMINDERS);
        }
        List<Participant> pending = chosen(assessments.findParticipants(assessmentId), participantIds).stream()
                .filter(participant -> !participant.completed()).toList();
        AgileSettings settings = directory.settings();
        String team = team(directory.profile(product.id()), product);
        Instant now = now();
        List<OutgoingNotification> outgoing = pending.stream().map(participant -> {
            assessments.saveParticipant(participant.reminded(now));
            return notifier.record(product.id(), assessmentId, AssessmentMessages.reminder(team, assessment.dueOn(),
                    settings.questionnaireLink(participant.token()), participant.email()), viewer.email());
        }).toList();
        return new Notified<>(pending.size(), outgoing);
    }

    @Override
    @ReadOnly
    public MaturityResultsView results(Viewer viewer, long assessmentId) {
        MaturityAssessment assessment = records.stored(assessmentId);
        ProductSummary product = directory.product(assessment.productId());
        ProductScope scope = directory.scope(product);
        AgileAccess access = directory.access(viewer);
        access.require(VIEW_RESULTS, scope);
        if (!assessment.resultsVisible()) {
            throw new IllegalStateException(MaturityAssessment.RESULTS_HIDDEN);
        }
        Participation participation = records.participation(assessmentId);
        MaturityScore score = records.score(assessment, product.departmentId());
        return new MaturityResultsView(assessment, participation, score,
                assessment.previous(assessments.findAssessments(product.id())).orElse(null),
                access.allows(REVIEW_ASSESSMENT, scope));
    }

    @Override
    @ReadOnly
    public List<AgileNotification> notifications(Viewer viewer, long productId) {
        ProductSummary product = directory.product(productId);
        directory.access(viewer).requireAny(directory.scope(product), MANAGE_PARTICIPANTS, REVIEW_ASSESSMENT);
        return notifications.findNotifications(productId, NOTIFICATIONS);
    }

    private Invited invite(Viewer viewer, ProductSummary product, AgileProfile profile, MaturityAssessment assessment,
                           List<Invitee> invitees, String message, AgileSettings settings, Instant now) {
        Invitations invitations = Invitations.of(assessments.findParticipants(assessment.id()), invitees);
        String team = team(profile, product);
        List<OutgoingNotification> outgoing = invitations.added().stream().map(invitee -> {
            Participant saved = assessments.saveParticipant(Participant.invite(assessment.id(), invitee,
                    RandomKeys.token(random), now));
            return notifier.record(product.id(), assessment.id(), AssessmentMessages.invitation(team, message,
                    settings.questionnaireLink(saved.token()), assessment.dueOn(), saved.email()), viewer.email());
        }).toList();
        return new Invited(invitations, outgoing);
    }

    private List<ParticipantView> participants(MaturityAssessment assessment, boolean manage, AgileSettings settings) {
        return assessments.findParticipants(assessment.id()).stream()
                .map(participant -> new ParticipantView(participant,
                        manage && assessment.takesResponses() && !participant.completed()
                        ? settings.questionnaireLink(participant.token()) : null))
                .toList();
    }

    private static List<Participant> chosen(List<Participant> participants, List<Long> ids) {
        if (ids == null) {
            return participants;
        }
        Set<Long> invited = new HashSet<>(participants.stream().map(Participant::id).toList());
        ValidationProblems problems = new ValidationProblems();
        for (int i = 0; i < ids.size(); i++) {
            if (!invited.contains(ids.get(i))) {
                problems.add("participantIds[" + i + "]", NOT_INVITED);
            }
        }
        problems.throwIfAny();
        return participants.stream().filter(participant -> ids.contains(participant.id())).toList();
    }

    private AgileProfile takingPart(ProductSummary product) {
        AgileProfile profile = directory.profile(product.id());
        if (!profile.enabled()) {
            throw new IllegalStateException(MaturityAssessment.notTakingPart(product.name()));
        }
        return profile;
    }

    private static String team(AgileProfile profile, ProductSummary product) {
        return AssessmentMessages.team(profile.teamName(), product.name());
    }

    private Instant now() {
        return Timestamps.now(clock);
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private record Invited(Invitations invitations, List<OutgoingNotification> outgoing) {
    }
}
