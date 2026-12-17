package com.bbh.itss.coe.oneview.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

import static jakarta.persistence.LockModeType.PESSIMISTIC_WRITE;

public interface AgileApplicationJpaRepository extends JpaRepository<AgileApplicationEntity, Long> {

    @Lock(PESSIMISTIC_WRITE)
    @Query("select a from AgileApplicationEntity a where a.productId = :productId")
    Optional<AgileApplicationEntity> findForUpdate(@Param("productId") long productId);
}
