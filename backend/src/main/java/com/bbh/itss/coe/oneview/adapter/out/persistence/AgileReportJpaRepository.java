package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.UploadedReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AgileReportJpaRepository extends JpaRepository<AgileReportEntity, Long> {

    String SUMMARY = "SELECT new com.bbh.itss.coe.oneview.domain.agile.UploadedReport(r.id, r.assessmentId, "
            + "r.fileName, r.contentType, r.fileSize, r.note, r.uploadedBy, r.uploadedAt) FROM AgileReportEntity r ";

    @Query(SUMMARY + "WHERE r.assessmentId = :assessmentId ORDER BY r.uploadedAt DESC, r.id DESC")
    List<UploadedReport> findSummaries(@Param("assessmentId") long assessmentId);

    @Query(SUMMARY + "WHERE r.id = :id")
    Optional<UploadedReport> findSummary(@Param("id") long id);

    @Query("SELECT r.content FROM AgileReportEntity r WHERE r.id = :id")
    Optional<byte[]> findContent(@Param("id") long id);
}
