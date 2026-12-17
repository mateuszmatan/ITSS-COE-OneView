package com.bbh.itss.coe.oneview.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgileRoleAssignmentJpaRepository extends JpaRepository<AgileRoleAssignmentEntity, Long> {

    List<AgileRoleAssignmentEntity> findByEmailOrderById(String email);
}
