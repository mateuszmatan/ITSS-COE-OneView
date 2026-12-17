package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStage;
import com.bbh.itss.coe.oneview.domain.agile.CategorySnapshot;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

import static jakarta.persistence.EnumType.STRING;
import static jakarta.persistence.FetchType.EAGER;
import static jakarta.persistence.GenerationType.IDENTITY;
import static java.math.RoundingMode.HALF_UP;
import static java.util.Comparator.comparing;
import static java.util.stream.Collectors.toMap;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_MATURITY_ASSESSMENT")
@NoArgsConstructor(access = PROTECTED)
public class AgileMaturityAssessmentEntity extends AuditedEntity {

    private static final int SCORE_PRECISION = 9;
    private static final int SCORE_SCALE = 6;

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    private Long productId;
    @Enumerated(STRING)
    private AssessmentStage stage;
    private Instant requestedAt;
    private String requestedBy;
    private String requestNote;
    private Instant startedAt;
    private String startedBy;
    private String ownerEmail;
    private LocalDate dueOn;
    private String invitationText;
    private int thresholdPercent;
    private Instant thresholdReachedAt;
    private Instant reportRequestedAt;
    private String reportRequestedBy;
    private String reportRecipient;
    private String reportNote;
    private Instant reviewStartedAt;
    private String reviewer;
    private Instant completedAt;
    private LocalDate validUntil;
    private Instant cancelledAt;
    private Integer responseCount;
    @Column(precision = SCORE_PRECISION, scale = SCORE_SCALE)
    private BigDecimal overallScore;
    @Column(precision = SCORE_PRECISION, scale = SCORE_SCALE)
    private BigDecimal satisfactionScore;

    @ElementCollection(fetch = EAGER)
    @CollectionTable(name = "AGL_ASSESSMENT_CATEGORY", joinColumns = @JoinColumn(name = "ASSESSMENT_ID"))
    @MapKeyColumn(name = "CATEGORY_ID")
    private Map<Long, CategoryEmbeddable> categories = new HashMap<>();

    static AgileMaturityAssessmentEntity create() {
        return new AgileMaturityAssessmentEntity();
    }

    MaturityAssessment toDomain() {
        return new MaturityAssessment(id, productId, stage, requestedAt, requestedBy, requestNote, startedAt, startedBy,
                ownerEmail, dueOn, invitationText, thresholdPercent, thresholdReachedAt, reportRequestedAt,
                reportRequestedBy, reportRecipient, reportNote, reviewStartedAt, reviewer, completedAt, validUntil,
                cancelledAt, snapshot(), version());
    }

    void apply(MaturityAssessment assessment) {
        productId = assessment.productId();
        stage = assessment.stage();
        requestedAt = assessment.requestedAt();
        requestedBy = assessment.requestedBy();
        requestNote = assessment.requestNote();
        startedAt = assessment.startedAt();
        startedBy = assessment.startedBy();
        ownerEmail = assessment.ownerEmail();
        dueOn = assessment.dueOn();
        invitationText = assessment.invitationText();
        thresholdPercent = assessment.thresholdPercent();
        thresholdReachedAt = assessment.thresholdReachedAt();
        reportRequestedAt = assessment.reportRequestedAt();
        reportRequestedBy = assessment.reportRequestedBy();
        reportRecipient = assessment.reportRecipient();
        reportNote = assessment.reportNote();
        reviewStartedAt = assessment.reviewStartedAt();
        reviewer = assessment.reviewer();
        completedAt = assessment.completedAt();
        validUntil = assessment.validUntil();
        cancelledAt = assessment.cancelledAt();
        apply(assessment.snapshot());
    }

    private void apply(AssessmentSnapshot snapshot) {
        responseCount = snapshot == null ? null : snapshot.responses();
        overallScore = snapshot == null ? null : decimal(snapshot.overall(), SCORE_SCALE);
        satisfactionScore = snapshot == null ? null : decimal(snapshot.satisfaction(), SCORE_SCALE);
        replace(categories, snapshot == null ? Map.of() : snapshot.categories().stream()
                .collect(toMap(CategorySnapshot::categoryId, CategoryEmbeddable::of)));
    }

    private AssessmentSnapshot snapshot() {
        if (responseCount == null) {
            return null;
        }
        return new AssessmentSnapshot(responseCount, number(overallScore), number(satisfactionScore),
                categories.entrySet().stream().sorted(comparing(Entry::getKey))
                        .map(entry -> entry.getValue().toDomain(entry.getKey())).toList());
    }

    private static BigDecimal decimal(Double value, int scale) {
        return value == null ? null : BigDecimal.valueOf(value).setScale(scale, HALF_UP);
    }

    private static Double number(BigDecimal value) {
        return value == null ? null : value.doubleValue();
    }

    @Embeddable
    public record CategoryEmbeddable(
            @Column(precision = SCORE_PRECISION, scale = SCORE_SCALE) BigDecimal averageScore,
            @Column(precision = SCORE_PRECISION, scale = SCORE_SCALE) BigDecimal unknownShare) {

        static CategoryEmbeddable of(CategorySnapshot snapshot) {
            return new CategoryEmbeddable(decimal(snapshot.average(), SCORE_SCALE),
                    decimal(snapshot.unknownShare(), SCORE_SCALE));
        }

        CategorySnapshot toDomain(long categoryId) {
            return new CategorySnapshot(categoryId, number(averageScore),
                    unknownShare == null ? 0 : unknownShare.doubleValue());
        }
    }
}
