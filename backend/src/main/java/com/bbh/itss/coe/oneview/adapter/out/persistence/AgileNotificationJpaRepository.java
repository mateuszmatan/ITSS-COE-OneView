package com.bbh.itss.coe.oneview.adapter.out.persistence;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgileNotificationJpaRepository extends JpaRepository<AgileNotificationEntity, Long> {

    List<AgileNotificationEntity> findByProductIdOrderByCreatedAtDescIdDesc(Long productId, Pageable page);
}
