package com.bbh.itss.coe.oneview.application.agile;

import com.bbh.itss.coe.oneview.application.agile.port.in.AssessmentView;
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort;
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentRepositoryPort;
import com.bbh.itss.coe.oneview.domain.agile.AssessmentSnapshot;
import com.bbh.itss.coe.oneview.domain.agile.MaturityAssessment;
import com.bbh.itss.coe.oneview.domain.agile.MaturityScore;
import com.bbh.itss.coe.oneview.domain.agile.Participation;
import com.bbh.itss.coe.oneview.domain.agile.Questionnaire;
import com.bbh.itss.coe.oneview.domain.agile.ScoredResponse;
import lombok.RequiredArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;

@RequiredArgsConstructor
final class AssessmentRecords {

    private final AssessmentRepositoryPort assessments;
    private final AgileModelRepositoryPort model;

    MaturityAssessment stored(long id) {
        return assessments.loadAssessment(id).orElseThrow(() -> notFound("Assessment", id));
    }

    MaturityAssessment locked(long id) {
        return assessments.lockAssessment(id).orElseThrow(() -> notFound("Assessment", id));
    }

    List<MaturityAssessment> ofProduct(long productId) {
        return assessments.findAssessments(productId).stream().sorted(MaturityAssessment.NEWEST_FIRST).toList();
    }

    Questionnaire questionnaire(Long departmentId) {
        return worded(Questionnaire.of(model.findCategories(), model.findQuestions()).active(), departmentId);
    }

    MaturityScore score(MaturityAssessment assessment, Long departmentId) {
        AssessmentSnapshot snapshot = assessment.snapshot();
        if (snapshot == null) {
            return liveScore(assessment, departmentId);
        }
        List<ScoredResponse> responses = assessments.findResponses(assessment.id());
        Questionnaire taken = worded(Questionnaire.of(model.findCategories(), model.findQuestions()), departmentId)
                .takenWith(snapshot, responses);
        return MaturityScore.asked(taken, responses).recorded(snapshot);
    }

    MaturityScore liveScore(MaturityAssessment assessment, Long departmentId) {
        return MaturityScore.of(questionnaire(departmentId), assessments.findResponses(assessment.id()));
    }

    private Questionnaire worded(Questionnaire questionnaire, Long departmentId) {
        return departmentId == null ? questionnaire
                : questionnaire.forDepartment(departmentId, model.findVariantsOfDepartment(departmentId));
    }

    boolean reachesThreshold(MaturityAssessment assessment, Participation participation, Instant now) {
        return assessment.reportable(participation) && assessments.markThresholdReached(assessment.id(), now);
    }

    Participation participation(long assessmentId) {
        return assessments.participation(List.of(assessmentId)).getOrDefault(assessmentId, Participation.NONE);
    }

    AssessmentView view(MaturityAssessment assessment, LocalDate today, boolean scores) {
        return views(List.of(assessment), today, scores).get(0);
    }

    List<AssessmentView> views(Collection<MaturityAssessment> shown, LocalDate today, boolean scores) {
        List<Long> ids = shown.stream().map(MaturityAssessment::id).toList();
        Map<Long, Participation> participation = assessments.participation(ids);
        Map<Long, Integer> reports = assessments.reports(ids);
        boolean live = scores && shown.stream()
                .anyMatch(assessment -> assessment.snapshot() == null && assessment.resultsVisible());
        Questionnaire questionnaire = live ? questionnaire(null) : null;
        Long current = MaturityAssessment.current(shown).map(MaturityAssessment::id).orElse(null);
        return shown.stream()
                .map(assessment -> view(assessment, participation.getOrDefault(assessment.id(), Participation.NONE),
                        reports.getOrDefault(assessment.id(), 0), today, questionnaire,
                        Objects.equals(assessment.id(), current), scores))
                .toList();
    }

    private AssessmentView view(MaturityAssessment assessment, Participation participation, int reports,
                                LocalDate today, Questionnaire questionnaire, boolean current, boolean scores) {
        boolean visible = assessment.resultsVisible();
        Double overall = null;
        Double satisfaction = null;
        if (scores && visible && assessment.snapshot() != null) {
            overall = assessment.snapshot().overall();
            satisfaction = assessment.snapshot().satisfaction();
        } else if (scores && visible) {
            MaturityScore score = MaturityScore.of(questionnaire, assessments.findResponses(assessment.id()));
            overall = score.overall();
            satisfaction = score.satisfaction();
        }
        return new AssessmentView(assessment, assessment.status(today, participation, current), participation,
                visible, overall, satisfaction, reports);
    }
}
