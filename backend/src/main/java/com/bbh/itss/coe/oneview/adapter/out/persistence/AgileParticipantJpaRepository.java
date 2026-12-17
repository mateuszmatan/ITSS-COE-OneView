package com.bbh.itss.coe.oneview.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AgileParticipantJpaRepository extends JpaRepository<AgileParticipantEntity, Long> {

    List<AgileParticipantEntity> findByAssessmentIdOrderById(long assessmentId);

    List<AgileParticipantEntity> findByEmailOrderById(String email);

    Optional<AgileParticipantEntity> findByToken(String token);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE AgileParticipantEntity p SET p.completedOn = :on WHERE p.id = :id AND p.completedOn IS NULL")
    int markCompleted(@Param("id") long id, @Param("on") LocalDate on);

    @Query("SELECT p.assessmentId, COUNT(p), COUNT(p.completedOn) FROM AgileParticipantEntity p "
            + "WHERE p.assessmentId IN :ids GROUP BY p.assessmentId")
    List<Object[]> countByAssessmentIn(@Param("ids") Collection<Long> ids);

    @Query("SELECT p.assessmentId, COUNT(p), COUNT(p.completedOn) FROM AgileParticipantEntity p "
            + "GROUP BY p.assessmentId")
    List<Object[]> countByAssessment();
}
