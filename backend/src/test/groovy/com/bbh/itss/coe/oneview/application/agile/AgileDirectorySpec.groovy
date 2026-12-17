package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary
import com.bbh.itss.coe.oneview.domain.agile.AgileDepartment
import com.bbh.itss.coe.oneview.domain.agile.DepartmentScope
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.ProductScope
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.catalog.Department
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REQUEST_REPORT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_DEPARTMENT_DASHBOARD
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.EXECUTIVE
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER

class AgileDirectorySpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final String PILLAR = 'IT Shared Services'
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final Department CUSTODY = new Department(3L, 'Custody', 0)
    static final Department LAB = new Department(5L, 'AI Lab', 4)
    static final ProductSummary LEDGER = product(1L, 'Ledger', 3L)
    static final ProductSummary FUNDS = product(2L, 'Fund Admin', 5L)
    static final ProductSummary ARCHIVE = product(4L, 'Archive', null)

    AgileRepositoryPort repository = Stub() {
        loadDepartment(3L) >> Optional.of(new AgileDepartment(3L, PILLAR, 2L))
        loadDepartment(5L) >> Optional.empty()
    }
    AgileAccessRepositoryPort roles = Stub() {
        loadMatrix() >> PermissionMatrix.DEFAULT
    }
    AssessmentLookupPort assessments = Stub()
    ProductRepositoryPort products = Stub() {
        summaries() >> [LEDGER, FUNDS, ARCHIVE]
    }
    DepartmentRepositoryPort departments = Stub() {
        load(3L) >> Optional.of(CUSTODY)
        load(5L) >> Optional.of(LAB)
        load(_) >> Optional.empty()
    }
    def directory = new AgileDirectory(repository, roles, assessments, products, departments)

    def "a product is in the scope of its department and of the pillar the department was given"() {
        expect:
        directory.scope(product) == scope

        where:
        product || scope
        LEDGER  || new ProductScope(1L, 'Ledger', 3L, PILLAR)
        FUNDS   || new ProductScope(2L, 'Fund Admin', 5L, null)
        ARCHIVE || new ProductScope(4L, 'Archive', null, null)
    }

    def "a department is in the scope of the pillar it was given"() {
        expect:
        directory.scope(directory.department(3L)) == new DepartmentScope(3L, 'Custody', PILLAR)
        directory.scope(directory.department(5L)) == new DepartmentScope(5L, 'AI Lab', null)
    }

    def "an unknown #what is not found"() {
        when:
        find(directory)

        then:
        def e = thrown(NoSuchElementException)
        e.message == message

        where:
        what         | find                   || message
        'department' | { it.department(99L) } || 'Department 99 does not exist'
        'product'    | { it.product(99L) }    || 'Product 99 does not exist'
    }

    def "the access of a person answers for the products and departments their roles cover"() {
        given:
        roles.findAssignmentsOf(ANNA) >> [new RoleAssignment(10L, ANNA, EXECUTIVE, PILLAR, null, null, 0L),
                                          new RoleAssignment(11L, ANNA, SYSTEM_OWNER, null, null, 2L, 0L)]
        assessments.participatedProducts(ANNA) >> ([4L] as Set)

        when:
        def access = directory.access(VIEWED)

        then:
        access.allows(VIEW_DEPARTMENT_DASHBOARD, directory.scope(CUSTODY))
        !access.allows(VIEW_DEPARTMENT_DASHBOARD, directory.scope(LAB))
        access.allows(REQUEST_REPORT, directory.scope(FUNDS))
        !access.allows(REQUEST_REPORT, directory.scope(LEDGER))
        access.permissions(directory.scope(ARCHIVE)) == [VIEW_PRODUCT] as Set
        access.roles()*.id() == [10L, 11L, null]
    }

    private static ProductSummary product(long id, String name, Long departmentId) {
        ProductSummary.builder().id(id).code(name.toUpperCase()).name(name).departmentId(departmentId).build()
    }
}
