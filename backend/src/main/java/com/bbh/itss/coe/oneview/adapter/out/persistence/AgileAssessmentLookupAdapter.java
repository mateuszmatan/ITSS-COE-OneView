package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus;
import com.bbh.itss.coe.oneview.domain.agile.EmailAddress;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.CANCELLED;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

@Component
@RequiredArgsConstructor
class AgileAssessmentLookupAdapter implements AssessmentLookupPort {

    private final AgileMaturityAssessmentJpaRepository assessments;
    private final AgileParticipantJpaRepository participants;

    @Override
    public Map<Long, AssessmentStatus> statusOfProducts(LocalDate today) {
        Map<Long, Participation> participation =
                AgileAssessmentPersistenceAdapter.participationPerAssessment(participants.countByAssessment());
        return assessments.findByStageNot(CANCELLED).stream()
                .map(AgileMaturityAssessmentEntity::toDomain)
                .collect(groupingBy(MaturityAssessment::productId))
                .entrySet().stream()
                .collect(toMap(Map.Entry::getKey, products -> MaturityAssessment.current(products.getValue())
                        .map(current -> current.status(today,
                                participation.getOrDefault(current.id(), Participation.NONE)))
                        .orElseThrow()));
    }

    @Override
    public Set<Long> participatedProducts(String email) {
        String address = EmailAddress.normalised(email);
        return address == null ? Set.of() : assessments.findProductsWithParticipant(address);
    }
}
