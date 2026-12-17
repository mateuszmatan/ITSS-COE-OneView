package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.AssessmentStage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static jakarta.persistence.LockModeType.PESSIMISTIC_WRITE;

public interface AgileMaturityAssessmentJpaRepository extends JpaRepository<AgileMaturityAssessmentEntity, Long> {

    List<AgileMaturityAssessmentEntity> findByProductIdOrderByRequestedAtDescIdDesc(long productId);

    @Lock(PESSIMISTIC_WRITE)
    @Query("select a from AgileMaturityAssessmentEntity a where a.id = :id")
    Optional<AgileMaturityAssessmentEntity> findForUpdate(@Param("id") long id);

    List<AgileMaturityAssessmentEntity> findByStageNot(AssessmentStage stage);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE AgileMaturityAssessmentEntity a SET a.thresholdReachedAt = :at "
            + "WHERE a.id = :id AND a.thresholdReachedAt IS NULL")
    int markThresholdReached(@Param("id") long id, @Param("at") Instant at);

    @Query(value = "SELECT ASSESSMENT_ID, COUNT(*) FROM AGL_REPORT WHERE ASSESSMENT_ID IN (:ids) "
            + "GROUP BY ASSESSMENT_ID", nativeQuery = true)
    List<Object[]> countReports(@Param("ids") Collection<Long> ids);

    @Query("SELECT DISTINCT a.productId FROM AgileMaturityAssessmentEntity a WHERE a.id IN "
            + "(SELECT p.assessmentId FROM AgileParticipantEntity p WHERE p.email = :email)")
    Set<Long> findProductsWithParticipant(@Param("email") String email);
}
