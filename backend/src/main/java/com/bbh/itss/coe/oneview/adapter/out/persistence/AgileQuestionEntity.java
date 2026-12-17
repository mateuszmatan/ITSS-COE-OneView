package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.AgileQuestion;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import java.util.Arrays;

import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_QUESTION")
@NoArgsConstructor(access = PROTECTED)
public class AgileQuestionEntity extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    private Long categoryId;
    private String code;
    private String title;
    private String shortTitle;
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
    private String recommendation;
    private boolean teamControlled;
    private int position;
    private boolean active;

    static AgileQuestionEntity create() {
        return new AgileQuestionEntity();
    }

    AgileQuestion toDomain() {
        return new AgileQuestion(id, categoryId, code, title, shortTitle, help,
                Arrays.asList(level0, level1, level2, level3, level4), recommendation, teamControlled, position,
                active, version());
    }

    void apply(AgileQuestion question) {
        categoryId = question.categoryId();
        code = question.code();
        title = question.title();
        shortTitle = question.shortTitle();
        help = question.help();
        level0 = question.levels().get(0);
        level1 = question.levels().get(1);
        level2 = question.levels().get(2);
        level3 = question.levels().get(3);
        level4 = question.levels().get(4);
        recommendation = question.recommendation();
        teamControlled = question.teamControlled();
        position = question.position();
        active = question.active();
    }
}
