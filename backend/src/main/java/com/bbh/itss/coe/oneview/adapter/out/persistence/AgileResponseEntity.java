package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.Agreement;
import com.bbh.itss.coe.oneview.domain.agile.AnonymousResponse;
import com.bbh.itss.coe.oneview.domain.agile.ResponseAnswer;
import com.bbh.itss.coe.oneview.domain.agile.ResponseComment;
import com.bbh.itss.coe.oneview.domain.agile.ScoredResponse;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static jakarta.persistence.EnumType.STRING;
import static jakarta.persistence.FetchType.EAGER;
import static java.util.Comparator.comparingLong;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_RESPONSE")
@NoArgsConstructor(access = PROTECTED)
public class AgileResponseEntity implements Persistable<Long> {

    @Id
    private Long id;

    private Long assessmentId;
    private String organization;
    @Column(name = "RESPONDENT_ROLES")
    private List<String> roles = new ArrayList<>();
    @Enumerated(STRING)
    @Column(name = "WANTS_TEAM_RESULTS")
    private Agreement teamResults;
    @Enumerated(STRING)
    @Column(name = "WANTS_ORGANIZATION_RESULTS")
    private Agreement organizationResults;
    @Enumerated(STRING)
    @Column(name = "WANTS_TO_SHARE_DETAILS")
    private Agreement shareDetails;
    private String contact;
    private Integer satisfaction;
    private String supportNeeds;

    @ElementCollection(fetch = EAGER)
    @CollectionTable(name = "AGL_RESPONSE_ANSWER", joinColumns = @JoinColumn(name = "RESPONSE_ID"))
    private Set<AnswerEmbeddable> answers = new HashSet<>();

    @ElementCollection(fetch = EAGER)
    @CollectionTable(name = "AGL_RESPONSE_COMMENT", joinColumns = @JoinColumn(name = "RESPONSE_ID"))
    private Set<CommentEmbeddable> comments = new HashSet<>();

    @Transient
    private boolean fresh;

    static AgileResponseEntity of(AnonymousResponse response) {
        AgileResponseEntity entity = new AgileResponseEntity();
        entity.fresh = true;
        entity.id = response.id();
        entity.assessmentId = response.assessmentId();
        entity.organization = response.organization();
        entity.roles = new ArrayList<>(response.roles());
        entity.teamResults = response.teamResults();
        entity.organizationResults = response.organizationResults();
        entity.shareDetails = response.shareDetails();
        entity.contact = response.contact();
        entity.satisfaction = response.satisfaction();
        entity.supportNeeds = response.supportNeeds();
        response.answers().forEach(answer -> entity.answers.add(new AnswerEmbeddable(answer.questionId(),
                answer.level())));
        response.comments().forEach(comment -> entity.comments.add(new CommentEmbeddable(comment.categoryId(),
                comment.text())));
        return entity;
    }

    @Override
    public Long getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return fresh;
    }

    AnonymousResponse toDomain() {
        return new AnonymousResponse(id, assessmentId, roles, organization, teamResults, organizationResults,
                shareDetails, contact, satisfaction == null ? 0 : satisfaction, supportNeeds, answers(), comments());
    }

    ScoredResponse scored() {
        return new ScoredResponse(satisfaction, supportNeeds, answers(), comments());
    }

    private List<ResponseAnswer> answers() {
        return answers.stream().sorted(comparingLong(AnswerEmbeddable::questionId))
                .map(answer -> new ResponseAnswer(answer.questionId(), answer.answerLevel())).toList();
    }

    private List<ResponseComment> comments() {
        return comments.stream().sorted(comparingLong(CommentEmbeddable::categoryId))
                .map(comment -> new ResponseComment(comment.categoryId(), comment.commentText())).toList();
    }

    @Embeddable
    public record AnswerEmbeddable(long questionId, Integer answerLevel) {
    }

    @Embeddable
    public record CommentEmbeddable(long categoryId, String commentText) {
    }
}
