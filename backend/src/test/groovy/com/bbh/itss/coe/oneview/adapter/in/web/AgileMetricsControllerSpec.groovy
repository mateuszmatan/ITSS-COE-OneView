package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.in.web.AgileMetricsController.EvidenceRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileMetricsController.MeasurementRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileMetricsController.MetricUseRequest
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionLogUseCase
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileMetricsUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.MetricSubject
import com.bbh.itss.coe.oneview.domain.agile.BetterWhen
import com.bbh.itss.coe.oneview.domain.agile.MetricEvidence
import com.bbh.itss.coe.oneview.domain.agile.MetricStatus
import com.bbh.itss.coe.oneview.domain.agile.MetricUse
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import groovy.json.JsonSlurper
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.HttpHeaders
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.MetricsSample.MEASURED
import static com.bbh.itss.coe.oneview.domain.agile.MetricsSample.cycleTime
import static com.bbh.itss.coe.oneview.domain.agile.MetricsSample.reviewTime
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileMetricsControllerSpec extends Specification {

    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final MetricSubject REVIEW_TIME = new MetricSubject(1L, 'Ledger', 3L, 'M01', 'Code Review Time')
    static final String CATALOGUE = '{"source":"Metrics Catalogue","metrics":[]}'

    AgileMetricsUseCase metrics = Mock()
    ActionLogUseCase actionLog = Mock()
    UserProfile user = UserProfile.defaultAdmin()
    CurrentUserProvider users = Stub() {
        getCurrentUser() >> user
    }
    def request = new MockHttpServletRequest()
    def controller = new AgileMetricsController(metrics, new AgileViewer(users, request),
            new ActionRecorder(actionLog, users))

    def "the routes are those of the contract"() {
        expect:
        AgileMetricsController.getAnnotation(RequestMapping).value() == ['/api/agile'] as String[]
        route('catalogue', GetMapping) == ['/metrics/catalogue']
        route('metrics', GetMapping) == ['/products/{productId}/metrics']
        route('change', PutMapping) == ['/products/{productId}/metrics/{metricCode}']
        route('measure', PutMapping) == ['/products/{productId}/metrics/{metricCode}/measurements/{date}']
        route('removeMeasurement', DeleteMapping) == ['/products/{productId}/metrics/{metricCode}/measurements/{date}']
        AgileMetricsController.methods.find { it.name == 'measure' }.parameterAnnotations[2]
                .find { it instanceof DateTimeFormat }.iso() == DateTimeFormat.ISO.DATE
    }

    def "the catalogue is served as the JSON it is stored in"() {
        given:
        metrics.catalogue() >> CATALOGUE.bytes

        when:
        def answer = controller.catalogue()

        then:
        answer.headers.getFirst(HttpHeaders.CONTENT_TYPE) == 'application/json'
        new String(answer.body, 'UTF-8') == CATALOGUE
        0 * actionLog._
    }

    def "the metrics of a product are listed with their evidence and measurements for the viewer"() {
        given:
        request.addHeader('X-OneView-View-As', 'lead@bbh.com')
        def lead = new Viewer('lead@bbh.com', 'lead@bbh.com', false)
        metrics.metrics(lead, 1L) >> [reviewTime(), cycleTime()]

        when:
        def answer = json(controller.metrics(1L))

        then:
        answer.size() == 2
        answer[0].keySet() == ['metricCode', 'status', 'owner', 'implementedSince', 'notes', 'unit', 'target',
                               'betterWhen', 'evidence', 'measurements', 'version', 'updatedAt'] as Set
        answer[0] == [metricCode : 'M01', status: 'IMPLEMENTED', owner: 'Anna Kowalska', implementedSince: '2026-09-14',
                      notes      : 'Measured per merged pull request', unit: 'h', target: 4, betterWhen: 'LOWER',
                      evidence   : [[label: 'Review board', url: 'https://grafana.bbh.com/d/reviews'],
                                    [label: null, url: 'https://jira.bbh.com/browse/ADX-1']],
                      measurements: [[date: '2026-12-07', value: 6.25], [date: '2026-12-14', value: 4.5]],
                      version    : 3, updatedAt: '2026-12-15T09:00:00Z']
        answer[1].status == 'NONE'
        answer[1].measurements == []
        answer[1].owner == null
        0 * actionLog._
    }

    def "a change is passed on with its version and evidence and recorded with the title of the metric"() {
        given:
        def body = new MetricUseRequest(MetricStatus.IMPLEMENTED, 'Anna Kowalska', LocalDate.parse('2026-09-14'),
                'Notes', 'h', 4G, BetterWhen.LOWER, evidence, 3L)

        when:
        def answer = controller.change(1L, 'm01', body)

        then:
        1 * metrics.subject(1L, 'm01') >> REVIEW_TIME
        1 * metrics.change(ADMINISTRATOR, 1L, 'M01', 3L, new MetricUse.Change(MetricStatus.IMPLEMENTED,
                'Anna Kowalska', LocalDate.parse('2026-09-14'), 'Notes', 'h', 4G, BetterWhen.LOWER, passed)) >>
                reviewTime().withEvidence(passed).withVersion(4L)
        1 * actionLog.record(record('UPDATE_AGILE_METRIC').done(details))
        answer.version() == 4L
        answer.evidence()*.url() == passed*.url()

        where:
        evidence                                                      || passed                                        | details
        [new EvidenceRequest('Board', 'https://grafana.bbh.com/d/1')] || [new MetricEvidence('Board', 'https://grafana.bbh.com/d/1')] | 'Saved the metric Code Review Time in Agile COE: implemented, 1 evidence link'
        null                                                          || []                                            | 'Saved the metric Code Review Time in Agile COE: implemented, 0 evidence links'
        [new EvidenceRequest(null, 'https://a.bbh.com'), new EvidenceRequest('B', 'https://b.bbh.com')] || [new MetricEvidence(null, 'https://a.bbh.com'), new MetricEvidence('B', 'https://b.bbh.com')] | 'Saved the metric Code Review Time in Agile COE: implemented, 2 evidence links'
    }

    def "an empty entry of the evidence is passed on so that it is named as missing"() {
        when:
        controller.change(1L, 'M01', new MetricUseRequest(MetricStatus.PLANNED, null, null, null, null, null, null,
                [null], 0L))

        then:
        1 * metrics.subject(1L, 'M01') >> REVIEW_TIME
        1 * metrics.change(ADMINISTRATOR, 1L, 'M01', 0L, { MetricUse.Change changed -> changed.evidence() == [null] }) >>
                { throw new InvalidRequestException([]) }
        1 * actionLog.record({ ActionRecord action -> action.actionType() == 'UPDATE_AGILE_METRIC' && !action.success() })
        thrown(InvalidRequestException)
    }

    def "a refused change is recorded as failed"() {
        when:
        controller.change(1L, 'M01', new MetricUseRequest(MetricStatus.PLANNED, null, null, null, null, null, null,
                [], 2L))

        then:
        1 * metrics.subject(1L, 'M01') >> REVIEW_TIME
        1 * metrics.change(*_) >> { throw failure }
        1 * actionLog.record(record('UPDATE_AGILE_METRIC').failed(failure.message))
        thrown(failure.class)

        where:
        failure << [new IllegalStateException(STALE_VERSION),
                    new AccessDeniedException('You need the permission Manage metrics for Ledger.')]
    }

    def "an unknown product or metric is not found and nothing is recorded"() {
        when:
        controller.change(1L, 'X99', new MetricUseRequest(null, null, null, null, null, null, null, null, null))

        then:
        1 * metrics.subject(1L, 'X99') >> { throw new NoSuchElementException('Metric X99 does not exist') }
        0 * metrics.change(*_)
        0 * actionLog._
        thrown(NoSuchElementException)
    }

    def "a measurement is passed on and recorded with the value and the unit"() {
        when:
        def answer = controller.measure(1L, 'M01', MEASURED, new MeasurementRequest(4.50G))

        then:
        1 * metrics.subject(1L, 'M01') >> REVIEW_TIME
        1 * metrics.measure(ADMINISTRATOR, 1L, 'M01', MEASURED, 4.50G) >> reviewTime().withVersion(4L)
        1 * actionLog.record(record('RECORD_AGILE_METRIC_VALUE')
                .done('Recorded 4.5 h for Code Review Time on 2026-12-14 in Agile COE'))
        answer.version() == 4L
        answer.measurements()*.value() == [6.25G, 4.5G]
    }

    def "a measurement without a body is passed on without a value so that the value is named as missing"() {
        when:
        controller.measure(1L, 'M01', MEASURED, body)

        then:
        1 * metrics.subject(1L, 'M01') >> REVIEW_TIME
        1 * metrics.measure(ADMINISTRATOR, 1L, 'M01', MEASURED, null) >> { throw new InvalidRequestException([]) }
        1 * actionLog.record({ ActionRecord action -> action.actionType() == 'RECORD_AGILE_METRIC_VALUE' && !action.success() })
        thrown(InvalidRequestException)

        where:
        body << [null, new MeasurementRequest(null)]
    }

    def "a measurement is removed and recorded"() {
        when:
        def answer = controller.removeMeasurement(1L, 'M01', MEASURED)

        then:
        1 * metrics.subject(1L, 'M01') >> REVIEW_TIME
        1 * metrics.removeMeasurement(ADMINISTRATOR, 1L, 'M01', MEASURED) >>
                reviewTime().withoutMeasurement(MEASURED).withVersion(4L)
        1 * actionLog.record(record('REMOVE_AGILE_METRIC_VALUE')
                .done('Removed the value of Code Review Time on 2026-12-14 in Agile COE'))
        answer.measurements()*.date() == [MEASURED.minusDays(7)]
    }

    def "the number of evidence links is counted in words"() {
        expect:
        AgileMetricsController.links(count) == text

        where:
        count || text
        0     || '0 evidence links'
        1     || '1 evidence link'
        12    || '12 evidence links'
    }

    private ActionRecord record(String type) {
        ActionRecord.of(type, 'AGILE_METRIC', 'Ledger', 3L).withProductId(1L).withUser(user)
    }

    private static List<String> route(String method, Class annotation) {
        AgileMetricsController.methods.find { it.name == method }.getAnnotation(annotation).value() as List
    }

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
