package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.in.MetricSubject
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment
import com.bbh.itss.coe.oneview.domain.agile.MetricEvidence
import com.bbh.itss.coe.oneview.domain.agile.MetricUse
import com.bbh.itss.coe.oneview.domain.agile.MetricsSample
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import spock.lang.Specification

import java.time.LocalDate

import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.ADMINISTRATOR
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.ASSIGNMENTS
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.COACH
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.FUNDS
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.HEAD
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.LEDGER
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.OWNER
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.STRANGER
import static com.bbh.itss.coe.oneview.application.agile.AgileAssessmentServiceSpec.TEAM_LEAD
import static com.bbh.itss.coe.oneview.domain.agile.MetricStatus.IMPLEMENTED
import static com.bbh.itss.coe.oneview.domain.agile.MetricStatus.NONE
import static com.bbh.itss.coe.oneview.domain.agile.MetricStatus.PLANNED
import static com.bbh.itss.coe.oneview.domain.agile.MetricsSample.MEASURED
import static com.bbh.itss.coe.oneview.domain.agile.MetricsSample.change
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileMetricsServiceSpec extends Specification {

    static final Viewer PARTICIPANT = AgileAssessmentServiceSpec.viewer('member@bbh.com')
    static final String MANAGE_LEDGER = 'You need the permission Manage metrics for Ledger.'
    static final String MANAGE_UNSEEN = 'You do not have access to this product. You need the permission Manage metrics.'

    def book = new MetricBook()
    AgileRepositoryPort repository = Stub() {
        loadDepartment(3L) >> Optional.of(new AgileDepartment(3L, 'IT Shared Services', 0L))
        loadDepartment(_) >> Optional.empty()
    }
    AgileAccessRepositoryPort roles = Stub() {
        findAssignmentsOf(_) >> { String email -> ASSIGNMENTS.findAll { it.email() == email } }
        loadMatrix() >> PermissionMatrix.DEFAULT
    }
    AssessmentLookupPort lookup = Stub() {
        participatedProducts(PARTICIPANT.email()) >> [1L]
        participatedProducts(_) >> []
    }
    ProductRepositoryPort products = Stub() {
        summaries() >> [LEDGER, FUNDS]
    }
    def service = new AgileMetricsService(book, book, repository, roles, lookup, products,
            Stub(DepartmentRepositoryPort))

    def "the catalogue is served as the resource holds it, without a permission"() {
        expect:
        service.catalogue() == MetricBook.CONTENT
    }

    def "the subject of a change names the product, its department and the metric of the catalogue"() {
        expect:
        service.subject(1L, 'M01') == new MetricSubject(1L, 'Ledger', 3L, 'M01', 'Code Review Time')
    }

    def "a change of an unknown product or a metric that is not in the catalogue is not found"() {
        when:
        call(service)

        then:
        def unknown = thrown(NoSuchElementException)
        unknown.message == message

        where:
        message                     | call
        'Product 9 does not exist'  | { AgileMetricsService it -> it.subject(9L, 'M01') }
        'Metric X99 does not exist' | { AgileMetricsService it -> it.subject(1L, 'X99') }
        'Product 9 does not exist'  | { AgileMetricsService it -> it.metrics(ADMINISTRATOR, 9L) }
        'Metric X99 does not exist' | { AgileMetricsService it -> it.change(STRANGER, 1L, 'X99', null, change()) }
        'Metric m01 does not exist' | { AgileMetricsService it -> it.measure(ADMINISTRATOR, 1L, 'm01', MEASURED, 1G) }
        'Product 9 does not exist'  | { AgileMetricsService it -> it.removeMeasurement(ADMINISTRATOR, 9L, 'M01', MEASURED) }
    }

    def "the metrics of a product are listed in the order of the catalogue"() {
        given:
        book.with(MetricsSample.cycleTime(), MetricsSample.reviewTime(), MetricsSample.leadTime(),
                MetricsSample.reviewTime(2L))

        expect:
        service.metrics(viewer, 1L)*.metricCode() == ['M01', 'M02', 'M03']

        where:
        viewer << [ADMINISTRATOR, OWNER, TEAM_LEAD, HEAD, COACH, PARTICIPANT]
    }

    def "the metrics of a product are shown only to people who may view the product"() {
        when:
        service.metrics(viewer, productId)

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == message

        where:
        viewer      | productId || message
        STRANGER    | 1L        || 'You do not have access to this product. You need the permission View product.'
        OWNER       | 2L        || 'You do not have access to this product. You need the permission View product.'
        PARTICIPANT | 2L        || 'You do not have access to this product. You need the permission View product.'
    }

    def "the first change of a metric creates its use, later changes need the version that was read"() {
        when:
        def first = service.change(OWNER, 1L, 'M02', null, change(status: PLANNED, owner: 'Jan Nowak',
                evidence: [new MetricEvidence('Flow board', 'https://jira.bbh.com/b/1')]))
        def second = service.change(COACH, 1L, 'M02', first.version(), change(status: IMPLEMENTED, unit: 'days',
                target: new BigDecimal('10'), evidence: []))

        then:
        first.status() == PLANNED
        first.owner() == 'Jan Nowak'
        first.version() == 0L
        first.evidence()*.label() == ['Flow board']
        second.status() == IMPLEMENTED
        second.unit() == 'days'
        second.evidence() == []
        second.version() == 1L
        book.findMetric(1L, 'M02').get() == second

        when:
        service.change(TEAM_LEAD, 1L, 'M02', first.version(), change())

        then:
        def stale = thrown(IllegalStateException)
        stale.message == STALE_VERSION
        book.saved.size() == 2
    }

    def "an invalid change is refused before anything is stored"() {
        when:
        service.change(OWNER, 1L, 'M01', null, change(status: null))

        then:
        thrown(InvalidRequestException)
        book.saved == []
    }

    def "only people who manage the metrics of the product change them"() {
        when:
        call(service, viewer)

        then:
        def denied = thrown(AccessDeniedException)
        denied.message == message
        book.saved == []

        where:
        viewer      | call                                                       || message
        HEAD        | { s, who -> s.change(who, 1L, 'M01', null, change()) }     || MANAGE_LEDGER
        PARTICIPANT | { s, who -> s.measure(who, 1L, 'M01', MEASURED, BigDecimal.TEN) } || MANAGE_LEDGER
        STRANGER    | { s, who -> s.removeMeasurement(who, 1L, 'M01', MEASURED) } || MANAGE_UNSEEN
        OWNER       | { s, who -> s.change(who, 2L, 'M01', null, change()) }     || MANAGE_UNSEEN
    }

    def "a measurement of a metric that is not used yet creates the use as not implemented"() {
        when:
        def measured = service.measure(TEAM_LEAD, 1L, 'M10', MEASURED, new BigDecimal('12.50'))

        then:
        measured.status() == NONE
        measured.version() == 0L
        measured.measurements().collect { [it.date(), it.value()] } == [[MEASURED, new BigDecimal('12.5')]]
    }

    def "measurements are added, replaced and removed on a stored metric"() {
        given:
        book.with(MetricsSample.reviewTime())

        when:
        def added = service.measure(COACH, 1L, 'M01', MEASURED.plusDays(7), new BigDecimal('3'))
        def replaced = service.measure(OWNER, 1L, 'M01', MEASURED, new BigDecimal('4'))
        def removed = service.removeMeasurement(OWNER, 1L, 'M01', MEASURED.minusDays(7))

        then:
        added.measurements()*.date() == [MEASURED.minusDays(7), MEASURED, MEASURED.plusDays(7)]
        replaced.measurements()*.value() == [new BigDecimal('6.25'), new BigDecimal('4'), new BigDecimal('3')]
        removed.measurements().collect { [it.date(), it.value()] } == [[MEASURED, new BigDecimal('4')],
                                                                       [MEASURED.plusDays(7), new BigDecimal('3')]]
        removed.version() == 6L
        removed.status() == IMPLEMENTED
    }

    def "removing a measurement that is not there stores nothing and answers the metric as it is"() {
        given:
        book.with(MetricsSample.reviewTime())

        expect:
        service.removeMeasurement(OWNER, 1L, 'M01', LocalDate.parse('2020-01-01')) == MetricsSample.reviewTime()
        service.removeMeasurement(OWNER, 1L, 'M03', MEASURED) == MetricUse.none(1L, 'M03')
        book.saved == []
    }

    def "an invalid value is refused"() {
        when:
        service.measure(OWNER, 1L, 'M01', MEASURED, null)

        then:
        def invalid = thrown(InvalidRequestException)
        invalid.problems()*.field() == ['value']
        book.saved == []
    }
}
