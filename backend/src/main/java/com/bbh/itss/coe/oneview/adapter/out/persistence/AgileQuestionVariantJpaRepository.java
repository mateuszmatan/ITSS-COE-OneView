package com.bbh.itss.coe.oneview.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AgileQuestionVariantJpaRepository extends JpaRepository<AgileQuestionVariantEntity, Long> {

    List<AgileQuestionVariantEntity> findByQuestionIdOrderById(Long questionId);

    List<AgileQuestionVariantEntity> findByDepartmentIdOrderById(Long departmentId);

    Optional<AgileQuestionVariantEntity> findByQuestionIdAndDepartmentId(Long questionId, Long departmentId);
}
