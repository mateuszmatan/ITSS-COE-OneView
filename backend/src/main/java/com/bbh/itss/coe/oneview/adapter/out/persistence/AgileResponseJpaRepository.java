package com.bbh.itss.coe.oneview.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgileResponseJpaRepository extends JpaRepository<AgileResponseEntity, Long> {

    List<AgileResponseEntity> findByAssessmentIdOrderById(long assessmentId);
}
