package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.UploadedReport;
import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import java.time.Instant;

import static jakarta.persistence.FetchType.LAZY;
import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_REPORT")
@NoArgsConstructor(access = PROTECTED)
public class AgileReportEntity {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    private long assessmentId;
    private String fileName;
    private String contentType;
    private long fileSize;
    @Lob
    @Basic(fetch = LAZY)
    private byte[] content;
    private String note;
    private String uploadedBy;
    private Instant uploadedAt;

    static AgileReportEntity of(UploadedReport report, byte[] content) {
        AgileReportEntity entity = new AgileReportEntity();
        entity.assessmentId = report.assessmentId();
        entity.fileName = report.fileName();
        entity.contentType = report.contentType();
        entity.fileSize = report.size();
        entity.content = content.clone();
        entity.note = report.note();
        entity.uploadedBy = report.uploadedBy();
        entity.uploadedAt = report.uploadedAt();
        return entity;
    }

    UploadedReport toDomain() {
        return new UploadedReport(id, assessmentId, fileName, contentType, fileSize, note, uploadedBy, uploadedAt);
    }
}
