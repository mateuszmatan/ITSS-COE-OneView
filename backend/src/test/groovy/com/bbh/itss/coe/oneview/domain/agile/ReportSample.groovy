package com.bbh.itss.coe.oneview.domain.agile

import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStage.IN_PROGRESS

final class ReportSample {

    static final Instant STARTED = Instant.parse('2026-11-30T23:30:00Z')
    static final LocalDate DUE = LocalDate.parse('2026-12-20')
    static final LocalDate GENERATED = LocalDate.parse('2026-12-16')
    static final Participation PARTICIPATION = new Participation(25, 21)
    static final MetricsSummary METRICS = new MetricsSummary(
            [new MetricPerspective('Flow & Speed', 3), new MetricPerspective('Quality', 2)],
            [new ImplementedMetric('M01', 'Code Review Time', ['Quality'], MetricStatus.IMPLEMENTED,
                    [new MetricEvidence('Review board', 'https://grafana.bbh.com/d/reviews'),
                     new MetricEvidence(null, 'https://jira.bbh.com/browse/ADX-1')], 'h', GENERATED.minusDays(2),
                    new BigDecimal('4.5000')),
             new ImplementedMetric('M02', 'Lead Time', ['Flow & Speed', 'Quality'], MetricStatus.PLANNED, [], null,
                     null, null),
             new ImplementedMetric('M03', 'Cycle Time', ['Flow & Speed'], MetricStatus.NONE, [], null, null, null)])

    private ReportSample() {
    }

    static MaturityScore score() {
        MaturityScore.of(AdxSample.questionnaire(), AdxSample.responses())
    }

    static MaturityAssessment assessment() {
        MaturityAssessment.request(1L, 'owner@bbh.com', null, 70, STARTED.minusSeconds(86_400))
                .withId(9L)
                .withStage(IN_PROGRESS)
                .withStartedAt(STARTED)
                .withStartedBy('owner@bbh.com')
                .withOwnerEmail('owner@bbh.com')
                .withDueOn(DUE)
                .withVersion(2L)
    }

    static AssessmentReport report(Map values = [:]) {
        MaturityScore score = values.containsKey('score') ? values.score as MaturityScore : score()
        new AssessmentReport(values.containsKey('team') ? values.team as String : 'ADX',
                values.containsKey('product') ? values.product as String : 'ADX Platform',
                values.containsKey('assessment') ? values.assessment as MaturityAssessment : assessment(),
                values.containsKey('participation') ? values.participation as Participation : PARTICIPATION,
                score, MaturityAnalysis.of(score),
                values.containsKey('metrics') ? values.metrics as MetricsSummary : MetricsSummary.NONE, GENERATED,
                values.containsKey('texts') ? values.texts as boolean : true)
    }
}
