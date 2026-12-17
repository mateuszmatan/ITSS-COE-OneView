package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.AnonymousResponse;
import com.bbh.itss.coe.oneview.domain.agile.EmailAddress;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.Participant;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import com.bbh.itss.coe.oneview.domain.agile.ScoredResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.bbh.itss.coe.oneview.adapter.out.persistence.AuditedEntity.current;
import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static java.util.stream.Collectors.toMap;

@Component
@RequiredArgsConstructor
class AgileAssessmentPersistenceAdapter implements AssessmentRepositoryPort {

    private final AgileMaturityAssessmentJpaRepository assessments;
    private final AgileParticipantJpaRepository participants;
    private final AgileResponseJpaRepository responses;
    private final AgileApplicationJpaRepository applications;

    static Map<Long, Participation> participationPerAssessment(List<Object[]> counts) {
        return counts.stream().collect(toMap(row -> ((Number) row[0]).longValue(),
                row -> new Participation(((Number) row[1]).intValue(), ((Number) row[2]).intValue())));
    }

    @Override
    public List<MaturityAssessment> findAssessments(long productId) {
        return assessments.findByProductIdOrderByRequestedAtDescIdDesc(productId).stream()
                .map(AgileMaturityAssessmentEntity::toDomain).toList();
    }

    @Override
    public Optional<MaturityAssessment> loadAssessment(long id) {
        return assessments.findById(id).map(AgileMaturityAssessmentEntity::toDomain);
    }

    @Override
    public boolean lockProduct(long productId) {
        return applications.findForUpdate(productId).isPresent();
    }

    @Override
    public Optional<MaturityAssessment> lockAssessment(long id) {
        return assessments.findForUpdate(id).map(AgileMaturityAssessmentEntity::toDomain);
    }

    @Override
    public MaturityAssessment saveAssessment(MaturityAssessment assessment) {
        AgileMaturityAssessmentEntity entity = assessment.id() == null ? AgileMaturityAssessmentEntity.create()
                : current(assessments.findById(assessment.id()), assessment.version());
        entity.apply(assessment);
        return assessments.saveAndFlush(entity).toDomain();
    }

    @Override
    public boolean markThresholdReached(long assessmentId, Instant at) {
        return assessments.markThresholdReached(assessmentId, at) > 0;
    }

    @Override
    public Map<Long, Participation> participation(Collection<Long> assessmentIds) {
        return assessmentIds.isEmpty() ? Map.of()
                : participationPerAssessment(participants.countByAssessmentIn(assessmentIds));
    }

    @Override
    public Map<Long, Integer> reports(Collection<Long> assessmentIds) {
        return assessmentIds.isEmpty() ? Map.of() : assessments.countReports(assessmentIds).stream()
                .collect(toMap(row -> ((Number) row[0]).longValue(), row -> ((Number) row[1]).intValue()));
    }

    @Override
    public List<Participant> findParticipants(long assessmentId) {
        return participants.findByAssessmentIdOrderById(assessmentId).stream()
                .map(AgileParticipantEntity::toDomain).toList();
    }

    @Override
    public List<Participant> findInvitations(String email) {
        String address = EmailAddress.normalised(email);
        return address == null ? List.of() : participants.findByEmailOrderById(address).stream()
                .map(AgileParticipantEntity::toDomain).toList();
    }

    @Override
    public Optional<Participant> findParticipant(String token) {
        return participants.findByToken(token).map(AgileParticipantEntity::toDomain);
    }

    @Override
    public Participant saveParticipant(Participant participant) {
        AgileParticipantEntity entity = participant.id() == null ? AgileParticipantEntity.create()
                : participants.findById(participant.id())
                .orElseThrow(() -> notFound("Participant", participant.id()));
        entity.apply(participant);
        return participants.saveAndFlush(entity).toDomain();
    }

    @Override
    public void deleteParticipant(long id) {
        participants.findById(id).ifPresent(participants::delete);
    }

    @Override
    public boolean markCompleted(long participantId, LocalDate on) {
        return participants.markCompleted(participantId, on) > 0;
    }

    @Override
    public boolean responseExists(long id) {
        return responses.existsById(id);
    }

    @Override
    public void saveResponse(AnonymousResponse response) {
        responses.saveAndFlush(AgileResponseEntity.of(response));
    }

    @Override
    public List<ScoredResponse> findResponses(long assessmentId) {
        return responses.findByAssessmentIdOrderById(assessmentId).stream().map(AgileResponseEntity::scored).toList();
    }
}
