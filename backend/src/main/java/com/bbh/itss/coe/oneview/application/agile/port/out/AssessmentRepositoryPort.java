package com.bbh.itss.coe.oneview.application.agile.port.out;

import com.bbh.itss.coe.oneview.domain.agile.AnonymousResponse;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.Participant;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import com.bbh.itss.coe.oneview.domain.agile.ScoredResponse;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AssessmentRepositoryPort {

    List<MaturityAssessment> findAssessments(long productId);

    Optional<MaturityAssessment> loadAssessment(long id);

    boolean lockProduct(long productId);

    Optional<MaturityAssessment> lockAssessment(long id);

    MaturityAssessment saveAssessment(MaturityAssessment assessment);

    boolean markThresholdReached(long assessmentId, Instant at);

    Map<Long, Participation> participation(Collection<Long> assessmentIds);

    Map<Long, Integer> reports(Collection<Long> assessmentIds);

    List<Participant> findParticipants(long assessmentId);

    List<Participant> findInvitations(String email);

    Optional<Participant> findParticipant(String token);

    Participant saveParticipant(Participant participant);

    void deleteParticipant(long id);

    boolean markCompleted(long participantId, LocalDate on);

    boolean responseExists(long id);

    void saveResponse(AnonymousResponse response);

    List<ScoredResponse> findResponses(long assessmentId);
}
