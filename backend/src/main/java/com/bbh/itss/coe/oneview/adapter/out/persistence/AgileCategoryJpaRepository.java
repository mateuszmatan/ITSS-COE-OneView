package com.bbh.itss.coe.oneview.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AgileCategoryJpaRepository extends JpaRepository<AgileCategoryEntity, Long> {

    List<AgileCategoryEntity> findAllByOrderByPositionAscIdAsc();

    @Query(value = "SELECT COUNT(*) FROM AGL_ASSESSMENT_CATEGORY WHERE CATEGORY_ID = :categoryId",
            nativeQuery = true)
    long countResults(@Param("categoryId") long categoryId);

    @Query(value = "SELECT COUNT(*) FROM AGL_RESPONSE_COMMENT WHERE CATEGORY_ID = :categoryId", nativeQuery = true)
    long countComments(@Param("categoryId") long categoryId);
}
