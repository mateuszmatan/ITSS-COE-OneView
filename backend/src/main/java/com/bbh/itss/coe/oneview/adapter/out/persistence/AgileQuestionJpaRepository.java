package com.bbh.itss.coe.oneview.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AgileQuestionJpaRepository extends JpaRepository<AgileQuestionEntity, Long> {

    List<AgileQuestionEntity> findAllByOrderByPositionAscIdAsc();

    @Query(value = "SELECT COUNT(*) FROM AGL_RESPONSE_ANSWER WHERE QUESTION_ID = :questionId", nativeQuery = true)
    long countAnswers(@Param("questionId") long questionId);
}
