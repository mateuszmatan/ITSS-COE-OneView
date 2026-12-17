package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.ADMIN
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.DEPARTMENT_HEAD
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.EXECUTIVE
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_MEMBER
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class RoleAssignmentSpec extends Specification {

    static final String PILLAR = 'IT Shared Services'
    static final ProductScope LEDGER = new ProductScope(1L, 'Ledger', 3L, PILLAR)
    static final ProductScope FUNDS = new ProductScope(2L, 'Fund Admin', 5L, 'Fund Services & ETF')
    static final ProductScope ARCHIVE = new ProductScope(4L, 'Archive', null, null)
    static final ProductScope PAYMENTS = new ProductScope(6L, 'Payments', 8L, null)
    static final DepartmentScope CUSTODY = new DepartmentScope(3L, 'Custody', PILLAR)
    static final DepartmentScope FUND_SERVICES = new DepartmentScope(5L, 'Fund Services', 'Fund Services & ETF')
    static final DepartmentScope TREASURY = new DepartmentScope(8L, 'Treasury', null)

    def "a new assignment keeps the e-mail in lower case and the pillar trimmed"() {
        expect:
        RoleAssignment.create(' Anna.Kowalska@BBH.com ', EXECUTIVE, " $PILLAR ", null, null) ==
                new RoleAssignment(null, 'anna.kowalska@bbh.com', EXECUTIVE, PILLAR, null, null, null)
        RoleAssignment.create('anna@bbh.com', AGILE_COACH, '  ', null, null).everywhere()
    }

    def "an assignment is for everywhere, a pillar, a department or a product"() {
        expect:
        RoleAssignment.create('anna@bbh.com', AGILE_COACH, null, null, null).everywhere()
        !RoleAssignment.create('anna@bbh.com', EXECUTIVE, PILLAR, null, null).everywhere()
        !RoleAssignment.create('anna@bbh.com', DEPARTMENT_HEAD, null, 3L, null).everywhere()
        !RoleAssignment.create('anna@bbh.com', SYSTEM_OWNER, null, null, 1L).everywhere()
    }

    def "an assignment #problem is refused"() {
        when:
        RoleAssignment.create(email, role, pillar, departmentId, productId)

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == problems

        where:
        problem                    | email          | role      | pillar    | departmentId | productId || problems
        'without e-mail'           | '  '           | EXECUTIVE | null      | null         | null      || [new FieldProblem('email', 'enter the e-mail address of the person')]
        'with a name as e-mail'    | 'Anna'         | EXECUTIVE | null      | null         | null      || [new FieldProblem('email', EmailAddress.MESSAGE)]
        'without role'             | 'anna@bbh.com' | null      | null      | null         | null      || [new FieldProblem('role', 'choose the role')]
        'with a pillar too long'   | 'anna@bbh.com' | EXECUTIVE | 'P' * 201 | null         | null      || [new FieldProblem('pillar', 'is too long: it may take at most 200 bytes')]
        'for a pillar and a department' | 'anna@bbh.com' | EXECUTIVE | PILLAR | 3L          | null      || [new FieldProblem('scope', RoleAssignment.ONE_SCOPE)]
        'for a department and a product' | 'anna@bbh.com' | EXECUTIVE | null  | 3L          | 1L        || [new FieldProblem('scope', RoleAssignment.ONE_SCOPE)]
        'for all three'            | 'anna@bbh.com' | EXECUTIVE | PILLAR    | 3L           | 1L        || [new FieldProblem('scope', RoleAssignment.ONE_SCOPE)]
        'without anything'         | null           | null      | null      | null         | null      || [new FieldProblem('email', 'enter the e-mail address of the person'), new FieldProblem('role', 'choose the role')]
    }

    def "a change keeps the id and the version it was read at and takes everything else"() {
        given:
        def stored = new RoleAssignment(12L, 'anna@bbh.com', EXECUTIVE, PILLAR, null, null, 2L)

        expect:
        stored.change(2L, ' Jan@bbh.com ', DEPARTMENT_HEAD, null, 3L, null) ==
                new RoleAssignment(12L, 'jan@bbh.com', DEPARTMENT_HEAD, null, 3L, null, 2L)
    }

    def "a change is validated like a new assignment"() {
        when:
        new RoleAssignment(12L, 'anna@bbh.com', EXECUTIVE, PILLAR, null, null, 2L)
                .change(2L, 'anna', null, PILLAR, 3L, null)

        then:
        def e = thrown(InvalidRequestException)
        e.problems()*.field() == ['email', 'role', 'scope']
    }

    def "an assignment read at #based is not changed"() {
        when:
        new RoleAssignment(12L, 'anna@bbh.com', EXECUTIVE, null, null, null, 3L)
                .change(expected, 'anna@bbh.com', AGILE_COACH, null, null, null)

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION

        where:
        based              | expected
        'an older version' | 2L
        'no version'       | null
    }

    def "an assignment is held by its e-mail whatever the case"() {
        given:
        def assignment = RoleAssignment.create('anna@bbh.com', EXECUTIVE, null, null, null)

        expect:
        assignment.heldBy('anna@bbh.com')
        assignment.heldBy(' Anna@BBH.com ')
        !assignment.heldBy('jan@bbh.com')
        !assignment.heldBy(null)
    }

    def "an assignment #scope covers the product #product.name(): #covered"() {
        expect:
        new RoleAssignment(1L, 'anna@bbh.com', EXECUTIVE, pillar, departmentId, productId, 0L).covers(product) == covered

        where:
        scope                      | pillar  | departmentId | productId | product  || covered
        'for everywhere'           | null    | null         | null      | LEDGER   || true
        'for everywhere'           | null    | null         | null      | ARCHIVE  || true
        'for the product'          | null    | null         | 1L        | LEDGER   || true
        'for another product'      | null    | null         | 1L        | FUNDS    || false
        'for its department'       | null    | 3L           | null      | LEDGER   || true
        'for another department'   | null    | 3L           | null      | FUNDS    || false
        'for a department'         | null    | 3L           | null      | ARCHIVE  || false
        'for its pillar'           | PILLAR  | null         | null      | LEDGER   || true
        'for another pillar'       | PILLAR  | null         | null      | FUNDS    || false
        'for a pillar'             | PILLAR  | null         | null      | PAYMENTS || false
        'for a pillar'             | PILLAR  | null         | null      | ARCHIVE  || false
        'for the pillar in other case' | 'it shared services' | null | null | LEDGER || false
    }

    def "an assignment #scope covers the department #department.name(): #covered"() {
        expect:
        new RoleAssignment(1L, 'anna@bbh.com', EXECUTIVE, pillar, departmentId, productId, 0L).covers(department) == covered

        where:
        scope                      | pillar | departmentId | productId | department    || covered
        'for everywhere'           | null   | null         | null      | CUSTODY       || true
        'for everywhere'           | null   | null         | null      | TREASURY      || true
        'for the department'       | null   | 3L           | null      | CUSTODY       || true
        'for another department'   | null   | 3L           | null      | FUND_SERVICES || false
        'for its pillar'           | PILLAR | null         | null      | CUSTODY       || true
        'for another pillar'       | PILLAR | null         | null      | FUND_SERVICES || false
        'for a pillar'             | PILLAR | null         | null      | TREASURY      || false
        'for one of its products'  | null   | null         | 1L        | CUSTODY       || false
    }

    def "only an administrator role for everywhere makes an administrator"() {
        expect:
        new RoleAssignment(1L, 'anna@bbh.com', role, pillar, departmentId, productId, 0L).administrator() == administrator

        where:
        role        | pillar | departmentId | productId || administrator
        ADMIN       | null   | null         | null      || true
        ADMIN       | PILLAR | null         | null      || false
        ADMIN       | null   | 3L           | null      || false
        ADMIN       | null   | null         | 1L        || false
        AGILE_COACH | null   | null         | null      || false
    }

    def "two assignments are the same when person, role and scope are, whatever their ids"() {
        given:
        def stored = new RoleAssignment(12L, 'anna@bbh.com', DEPARTMENT_HEAD, null, 3L, null, 2L)

        expect:
        stored.sameAs(RoleAssignment.create('Anna@bbh.com', DEPARTMENT_HEAD, null, 3L, null))
        !stored.sameAs(RoleAssignment.create('anna@bbh.com', DEPARTMENT_HEAD, null, 5L, null))
        !stored.sameAs(RoleAssignment.create('anna@bbh.com', DEPARTMENT_HEAD, null, null, null))
        !stored.sameAs(RoleAssignment.create('anna@bbh.com', EXECUTIVE, null, 3L, null))
        !stored.sameAs(RoleAssignment.create('jan@bbh.com', DEPARTMENT_HEAD, null, 3L, null))
    }

    def "a participant is a team member of the product and nothing else"() {
        expect:
        RoleAssignment.teamMember('anna@bbh.com', 1L) ==
                new RoleAssignment(null, 'anna@bbh.com', TEAM_MEMBER, null, null, 1L, null)
    }

    def "assignments are listed by e-mail, then by role in the order of the roles, then as they were made"() {
        given:
        def coach = new RoleAssignment(1L, 'zofia@bbh.com', AGILE_COACH, null, null, null, 0L)
        def head = new RoleAssignment(2L, 'anna@bbh.com', DEPARTMENT_HEAD, null, 3L, null, 0L)
        def otherHead = new RoleAssignment(4L, 'anna@bbh.com', DEPARTMENT_HEAD, null, 5L, null, 0L)
        def executive = new RoleAssignment(3L, 'anna@bbh.com', EXECUTIVE, null, null, null, 0L)

        expect:
        [coach, otherHead, head, executive].toSorted(RoleAssignment.BY_EMAIL_AND_ROLE) ==
                [executive, head, otherHead, coach]
    }
}
