package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileQuestionnaireUseCase;
import com.bbh.itss.coe.oneview.application.agile.port.in.MyQuestionnaireView;
import com.bbh.itss.coe.oneview.application.agile.port.in.QuestionnaireView;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary;
import com.bbh.itss.coe.oneview.domain.agile.AnonymousResponse;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentMessages;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;
import com.bbh.itss.coe.oneview.domain.agile.Participant;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import com.bbh.itss.coe.oneview.domain.agile.ProductScope;
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState;
import com.bbh.itss.coe.oneview.domain.agile.QuestionnaireSubmission;
import com.bbh.itss.coe.oneview.domain.agile.RandomKeys;
import com.bbh.itss.coe.oneview.domain.agile.Viewer;
import com.bbh.itss.coe.oneview.domain.shared.Timestamps;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.random.RandomGenerator;

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT;
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.CLOSED;
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.COMPLETED;
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.OPEN;
import static com.bbh.itss.coe.oneview.domain.agile.QuestionnaireState.PREVIEW;
import static java.lang.String.CASE_INSENSITIVE_ORDER;
import static java.util.Comparator.comparing;
import static java.util.Comparator.naturalOrder;
import static java.util.Comparator.nullsLast;

@UseCase
public class AgileQuestionnaireService implements AgileQuestionnaireUseCase {

    public static final String UNKNOWN_LINK =
            "This questionnaire link is not known. Open the personal link of your invitation or ask for a new one.";
    private static final Comparator<MyQuestionnaireView> BY_DUE_DAY =
            comparing(MyQuestionnaireView::dueOn, nullsLast(naturalOrder()))
                    .thenComparing(MyQuestionnaireView::productName, CASE_INSENSITIVE_ORDER);

    private final AssessmentRepositoryPort assessments;
    private final Clock clock;
    private final AgileDirectory directory;
    private final AssessmentRecords records;
    private final AssessmentNotifier notifier;
    private final RandomGenerator random = new SecureRandom();

    public AgileQuestionnaireService(AssessmentRepositoryPort assessments, NotificationRepositoryPort notifications,
                                     AgileModelRepositoryPort model, AgileRepositoryPort repository,
                                     AgileAccessRepositoryPort roles,
                                     AssessmentLookupPort lookup, ProductRepositoryPort products,
                                     DepartmentRepositoryPort departments, Clock clock) {
        this.assessments = assessments;
        this.clock = clock;
        this.directory = new AgileDirectory(repository, roles, lookup, products, departments);
        this.records = new AssessmentRecords(assessments, model);
        this.notifier = new AssessmentNotifier(notifications, clock);
    }

    @Override
    @ReadOnly
    public List<MyQuestionnaireView> mine(Viewer viewer) {
        return assessments.findInvitations(viewer.email()).stream()
                .filter(participant -> !participant.completed())
                .map(participant -> mine(participant, records.stored(participant.assessmentId())))
                .flatMap(List::stream)
                .sorted(BY_DUE_DAY)
                .toList();
    }

    @Override
    @ReadOnly
    public QuestionnaireView questionnaire(String token) {
        Participant participant = participant(token);
        MaturityAssessment assessment = records.stored(participant.assessmentId());
        QuestionnaireState state = participant.completed() ? COMPLETED : assessment.takesResponses() ? OPEN : CLOSED;
        return view(token, state, directory.product(assessment.productId()), assessment.dueOn());
    }

    @Override
    @ReadOnly
    public QuestionnaireView preview(Viewer viewer, long productId) {
        ProductSummary product = directory.product(productId);
        directory.access(viewer).require(VIEW_PRODUCT, directory.scope(product));
        LocalDate dueOn = MaturityAssessment.current(assessments.findAssessments(productId))
                .filter(MaturityAssessment::takesResponses).map(MaturityAssessment::dueOn).orElse(null);
        return view(null, PREVIEW, product, dueOn);
    }

    @Override
    public List<OutgoingNotification> submit(String token, QuestionnaireSubmission submission) {
        Participant participant = participant(token);
        MaturityAssessment assessment = records.locked(participant.assessmentId());
        if (participant.completed()) {
            throw new IllegalStateException(Participant.ALREADY_SUBMITTED);
        }
        if (!assessment.takesResponses()) {
            throw new IllegalStateException(MaturityAssessment.NO_LONGER_TAKES_RESPONSES);
        }
        ProductSummary product = directory.product(assessment.productId());
        AnonymousResponse response = submission.validated(responseId(), assessment.id(),
                records.questionnaire(product.departmentId()));
        if (!assessments.markCompleted(participant.id(), LocalDate.now(clock))) {
            throw new IllegalStateException(Participant.ALREADY_SUBMITTED);
        }
        assessments.saveResponse(response);
        Participation participation = records.participation(assessment.id());
        if (records.reachesThreshold(assessment, participation, Timestamps.now(clock))
                && assessment.ownerEmail() != null) {
            return List.of(notifier.record(product.id(), assessment.id(), AssessmentMessages.thresholdReached(
                    AssessmentMessages.team(directory.profile(product.id()).teamName(), product.name()),
                    participation, assessment.thresholdPercent(), assessment.ownerEmail()), null));
        }
        return List.of();
    }

    private List<MyQuestionnaireView> mine(Participant participant, MaturityAssessment assessment) {
        if (!assessment.takesResponses()) {
            return List.of();
        }
        ProductSummary product = directory.product(assessment.productId());
        return List.of(new MyQuestionnaireView(participant.token(), product.id(), product.name(),
                directory.profile(product.id()).teamName(), product.departmentName(), assessment.dueOn()));
    }

    private QuestionnaireView view(String token, QuestionnaireState state, ProductSummary product, LocalDate dueOn) {
        ProductScope scope = directory.scope(product);
        return new QuestionnaireView(token, state, product.name(), directory.profile(product.id()).teamName(),
                product.departmentName(), scope.pillar(), dueOn, records.questionnaire(product.departmentId()));
    }

    private Participant participant(String token) {
        return assessments.findParticipant(token).orElseThrow(() -> new NoSuchElementException(UNKNOWN_LINK));
    }

    private long responseId() {
        long id = RandomKeys.responseId(random);
        while (assessments.responseExists(id)) {
            id = RandomKeys.responseId(random);
        }
        return id;
    }
}
