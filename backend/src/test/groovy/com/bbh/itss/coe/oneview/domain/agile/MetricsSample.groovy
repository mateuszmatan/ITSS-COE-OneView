package com.bbh.itss.coe.oneview.domain.agile

import java.time.Instant
import java.time.LocalDate

final class MetricsSample {

    static final LocalDate MEASURED = LocalDate.parse('2026-12-14')
    static final Instant SAVED = Instant.parse('2026-12-15T09:00:00Z')
    static final MetricsCatalogue CATALOGUE = new MetricsCatalogue('Metrics Catalogue v3', [
            new MetricsCatalogue.Perspective('flow', 'Flow & Speed'),
            new MetricsCatalogue.Perspective('qual', 'Quality & Stability'),
            new MetricsCatalogue.Perspective('team', 'Team Efficacy')], [
            new MetricsCatalogue.Entry('M01', 'Code Review Time', ['qual', 'team']),
            new MetricsCatalogue.Entry('M02', 'Lead Time', ['flow', 'qual']),
            new MetricsCatalogue.Entry('M03', 'Cycle Time', ['flow']),
            new MetricsCatalogue.Entry('M10', 'Deployment Frequency', ['flow', 'qual'])])

    private MetricsSample() {
    }

    static MetricUse reviewTime(long productId = 1L) {
        new MetricUse(productId, 'M01', MetricStatus.IMPLEMENTED, 'Anna Kowalska', MEASURED.minusMonths(3),
                'Measured per merged pull request', 'h', new BigDecimal('4'), BetterWhen.LOWER,
                [new MetricEvidence('Review board', 'https://grafana.bbh.com/d/reviews'),
                 new MetricEvidence(null, 'https://jira.bbh.com/browse/ADX-1')],
                [new MetricMeasurement(MEASURED, new BigDecimal('4.5')),
                 new MetricMeasurement(MEASURED.minusDays(7), new BigDecimal('6.25'))], 3L, SAVED)
    }

    static MetricUse leadTime(long productId = 1L) {
        MetricUse.none(productId, 'M02').withStatus(MetricStatus.PLANNED).withVersion(0L)
    }

    static MetricUse cycleTime(long productId = 1L) {
        MetricUse.none(productId, 'M03').withEvidence([new MetricEvidence('Flow board', 'https://jira.bbh.com/b/7')])
                .withVersion(1L)
    }

    static MetricUse.Change change(Map values = [:]) {
        new MetricUse.Change(values.containsKey('status') ? values.status as MetricStatus : MetricStatus.IMPLEMENTED,
                values.owner as String, values.implementedSince as LocalDate, values.notes as String,
                values.unit as String, values.target as BigDecimal, values.betterWhen as BetterWhen,
                values.containsKey('evidence') ? values.evidence as List<MetricEvidence> : [])
    }
}
