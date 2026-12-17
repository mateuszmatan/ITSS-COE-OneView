package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.agile.port.out.AgileDashboardRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED;

@Component
@RequiredArgsConstructor
class AgileDashboardPersistenceAdapter implements AgileDashboardRepositoryPort {

    private final AgileDashboardJpaRepository assessments;
    private final AgileParticipantJpaRepository participants;

    @Override
    public List<MaturityAssessment> findAssessmentsNotCancelled() {
        return assessments.findWithCategoriesByStageNot(CANCELLED).stream()
                .map(AgileMaturityAssessmentEntity::toDomain)
                .toList();
    }

    @Override
    public Map<Long, Participation> findParticipation() {
        return AgileAssessmentPersistenceAdapter.participationPerAssessment(participants.countByAssessment());
    }
}
