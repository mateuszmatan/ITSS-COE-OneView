package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.AssessmentStage;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AgileDashboardJpaRepository extends Repository<AgileMaturityAssessmentEntity, Long> {

    @Query("SELECT a FROM AgileMaturityAssessmentEntity a LEFT JOIN FETCH a.categories WHERE a.stage <> :stage")
    List<AgileMaturityAssessmentEntity> findWithCategoriesByStageNot(@Param("stage") AssessmentStage stage);
}
