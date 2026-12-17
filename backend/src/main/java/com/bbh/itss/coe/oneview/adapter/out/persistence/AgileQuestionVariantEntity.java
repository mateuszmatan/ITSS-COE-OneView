package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.QuestionVariant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_QUESTION_VARIANT")
@NoArgsConstructor(access = PROTECTED)
public class AgileQuestionVariantEntity extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    private Long questionId;
    private Long departmentId;
    private String title;
    @Column(name = "HELP_TEXT")
    private String help;
    @Column(name = "LEVEL_0_TEXT")
    private String level0;
    @Column(name = "LEVEL_1_TEXT")
    private String level1;
    @Column(name = "LEVEL_2_TEXT")
    private String level2;
    @Column(name = "LEVEL_3_TEXT")
    private String level3;
    @Column(name = "LEVEL_4_TEXT")
    private String level4;

    AgileQuestionVariantEntity(long questionId, long departmentId) {
        this.questionId = questionId;
        this.departmentId = departmentId;
    }

    void requireVersion(Long expected) {
        if (!Objects.equals(createdAt() == null ? null : version(), expected)) {
            throw staleVersion();
        }
    }

    QuestionVariant toDomain() {
        return new QuestionVariant(questionId, departmentId, title, help,
                Arrays.asList(level0, level1, level2, level3, level4), version());
    }

    void apply(QuestionVariant variant) {
        title = variant.title();
        help = variant.help();
        level0 = variant.level(0);
        level1 = variant.level(1);
        level2 = variant.level(2);
        level3 = variant.level(3);
        level4 = variant.level(4);
    }
}
