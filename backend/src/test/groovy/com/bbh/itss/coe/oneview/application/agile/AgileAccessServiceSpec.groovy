package com.bbh.itss.coe.oneview.application.agile

import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAccessView
import com.bbh.itss.coe.oneview.application.agile.port.in.RoleAssignmentCommand
import com.bbh.itss.coe.oneview.application.agile.port.in.RoleAssignmentView
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductSummary
import com.bbh.itss.coe.oneview.domain.agile.EmailAddress
import com.bbh.itss.coe.oneview.domain.agile.PermissionCell
import com.bbh.itss.coe.oneview.domain.agile.PermissionEntry
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.catalog.Department
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.CONFIGURE
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_DEPARTMENT_DASHBOARD
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_EXECUTIVE_DASHBOARD
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.ADMIN
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.DEPARTMENT_HEAD
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.EXECUTIVE
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_MEMBER
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_OWNER
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileAccessServiceSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final String JAN = 'jan@bbh.com'
    static final String PILLAR = 'IT Shared Services'
    static final String NO_CONFIGURE = 'You need the permission Configure Agile COE.'
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final ProductSummary LEDGER = product(1L, 'LEDGER', 'Ledger', 3L, 'Custody')
    static final ProductSummary FUNDS = product(2L, 'FUND', 'Fund Admin', 5L, 'AI Lab')
    static final RoleAssignment COACH = new RoleAssignment(10L, ANNA, AGILE_COACH, null, null, null, 0L)
    static final RoleAssignment HEAD = new RoleAssignment(11L, ANNA, DEPARTMENT_HEAD, null, 3L, null, 2L)
    static final RoleAssignment OWNER = new RoleAssignment(12L, JAN, SYSTEM_OWNER, null, null, 1L, 0L)
    static final RoleAssignment OF_PILLAR = new RoleAssignment(13L, JAN, EXECUTIVE, PILLAR, null, null, 1L)

    AgileRepositoryPort repository = Stub()
    AgileAccessRepositoryPort roles = Mock()
    AssessmentLookupPort assessments = Stub()
    ProductRepositoryPort products = Stub() {
        summaries() >> [FUNDS, LEDGER]
    }
    DepartmentRepositoryPort departments = Stub() {
        findAll() >> [new Department(3L, 'Custody', 0), new Department(5L, 'AI Lab', 4)]
    }
    def service = new AgileAccessService(repository, roles, assessments, products, departments)

    def setup() {
        roles.loadMatrix() >> PermissionMatrix.DEFAULT
        roles.findAssignmentsOf(ADMINISTRATOR.email()) >> []
    }

    def "the administrator of OneView may do everything and holds no role of Agile COE"() {
        expect:
        service.access(ADMINISTRATOR) == new AgileAccessView(ADMINISTRATOR, true, [], true, true)
    }

    def "a viewed person is shown with the roles they hold, each with the name of its department or product"() {
        given:
        roles.findAssignmentsOf(ANNA) >> [COACH, HEAD]
        assessments.participatedProducts(ANNA) >> ([2L] as Set)

        expect:
        service.access(VIEWED) == new AgileAccessView(VIEWED, false,
                [new RoleAssignmentView(COACH, null, null), new RoleAssignmentView(HEAD, 'Custody', null),
                 new RoleAssignmentView(RoleAssignment.teamMember(ANNA, 2L), null, 'Fund Admin')], true, false,
                [AGILE_COACH, DEPARTMENT_HEAD] as Set)
    }

    def "only the roles whose permissions open a department dashboard are named as such: #dashboards"() {
        when:
        def view = service.access(VIEWED)

        then:
        roles.findAssignmentsOf(ANNA) >> [new RoleAssignment(15L, ANNA, SYSTEM_OWNER, null, 3L, null, 0L), HEAD]
        roles.loadMatrix() >> matrix
        view.dashboards() == dashboards as Set

        where:
        matrix                                                                                 || dashboards
        PermissionMatrix.DEFAULT                                                               || [DEPARTMENT_HEAD]
        PermissionMatrix.of([new PermissionEntry(SYSTEM_OWNER, VIEW_DEPARTMENT_DASHBOARD, true)]) || [DEPARTMENT_HEAD, SYSTEM_OWNER]
        PermissionMatrix.of([new PermissionEntry(DEPARTMENT_HEAD, VIEW_DEPARTMENT_DASHBOARD, false)]) || []
    }

    def "a viewed person without a role and without an invitation sees nothing"() {
        given:
        roles.findAssignmentsOf(ANNA) >> []

        expect:
        service.access(VIEWED) == new AgileAccessView(VIEWED, false, [], false, false)
    }

    def "what the roles of a viewed person are worth follows the stored permissions"() {
        when:
        def view = service.access(VIEWED)

        then:
        roles.findAssignmentsOf(ANNA) >> [COACH]
        roles.loadMatrix() >> PermissionMatrix.of([new PermissionEntry(AGILE_COACH, CONFIGURE, true),
                                                   new PermissionEntry(AGILE_COACH, VIEW_EXECUTIVE_DASHBOARD, false)])
        view.configure()
        !view.executive()
        !view.administrator()
    }

    def "a viewed person who is Administrator everywhere is an administrator"() {
        given:
        def administrator = new RoleAssignment(14L, ANNA, ADMIN, null, null, null, 0L)
        roles.findAssignmentsOf(ANNA) >> [administrator]

        expect:
        service.access(VIEWED) == new AgileAccessView(VIEWED, true, [new RoleAssignmentView(administrator, null, null)],
                true, true, [ADMIN] as Set)
    }

    def "the people to view Agile COE as are the e-mails with a role, each once and sorted, for the real administrator only"() {
        given:
        roles.findAssignments() >> [OWNER, COACH, HEAD, OF_PILLAR]

        expect:
        service.people(ADMINISTRATOR) == [ANNA, JAN]
        service.people(VIEWED) == []
    }

    def "the roles are listed by e-mail and role with the names of their scope, next to every permission of every role"() {
        when:
        def view = service.roles(ADMINISTRATOR)

        then:
        roles.findAssignments() >> [OWNER, COACH, OF_PILLAR, HEAD]
        roles.loadMatrix() >> PermissionMatrix.of([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true)])
        view.assignments() == [new RoleAssignmentView(HEAD, 'Custody', null), new RoleAssignmentView(COACH, null, null),
                               new RoleAssignmentView(OF_PILLAR, null, null), new RoleAssignmentView(OWNER, null, 'Ledger')]
        view.matrix().size() == 7 * 13
        view.matrix().find { it.role() == TEAM_MEMBER && it.permission() == VIEW_RESULTS } ==
                new PermissionCell(TEAM_MEMBER, VIEW_RESULTS, true, false)
        view.matrix().findAll { it.allowed() != it.byDefault() }.size() == 1
    }

    def "a role is described by its label and where it applies"() {
        expect:
        new RoleAssignmentView(assignment, departmentName, productName).description() == description

        where:
        assignment | departmentName | productName || description
        COACH      | null           | null        || 'Agile coach everywhere'
        HEAD       | 'Custody'      | null        || 'Department head of the department Custody'
        OWNER      | null           | 'Ledger'    || 'System owner of the product Ledger'
        OF_PILLAR  | null           | null        || 'Executive / Pillar manager of the pillar IT Shared Services'
    }

    def "#action is refused to a person who may not configure, and nothing is read or stored"() {
        when:
        call(service)

        then:
        roles.findAssignmentsOf(ANNA) >> [COACH]
        def e = thrown(AccessDeniedException)
        e.message == NO_CONFIGURE
        0 * roles.findAssignments()
        0 * roles.loadAssignment(_)
        0 * roles.saveAssignment(_)
        0 * roles.deleteAssignment(_)
        0 * roles.saveMatrix(_)

        where:
        action                    | call
        'reading the roles'       | { it.roles(VIEWED) }
        'reading an assignment'   | { it.assignment(VIEWED, 10L) }
        'a new assignment'        | { it.assign(VIEWED, new RoleAssignmentCommand(JAN, TEAM_OWNER, null, null, 1L)) }
        'a changed assignment'    | { it.changeAssignment(VIEWED, 10L, 0L, new RoleAssignmentCommand(ANNA, ADMIN, null, null, null)) }
        'removing an assignment'  | { it.removeAssignment(VIEWED, 10L) }
        'changing the permissions' | { it.changeMatrix(VIEWED, [new PermissionEntry(AGILE_COACH, CONFIGURE, true)]) }
    }

    def "a person whose role for everywhere may configure manages the roles like an administrator"() {
        when:
        def view = service.assignment(VIEWED, 12L)

        then:
        roles.findAssignmentsOf(ANNA) >> [COACH]
        roles.loadMatrix() >> PermissionMatrix.of([new PermissionEntry(AGILE_COACH, CONFIGURE, true)])
        1 * roles.loadAssignment(12L) >> Optional.of(OWNER)
        view == new RoleAssignmentView(OWNER, null, 'Ledger')
    }

    def "a new assignment is stored with the e-mail in lower case and answered with the name of its scope"() {
        given:
        def created = new RoleAssignment(null, JAN, DEPARTMENT_HEAD, null, 5L, null, null)
        def stored = new RoleAssignment(20L, JAN, DEPARTMENT_HEAD, null, 5L, null, 0L)

        when:
        def view = service.assign(ADMINISTRATOR, new RoleAssignmentCommand(' Jan@BBH.com ', DEPARTMENT_HEAD, null, 5L, null))

        then:
        1 * roles.findAssignmentsOf(JAN) >> [OWNER, OF_PILLAR]
        1 * roles.saveAssignment(created) >> stored
        view == new RoleAssignmentView(stored, 'AI Lab', null)
    }

    def "an assignment #problem is refused against #field and not stored"() {
        when:
        service.assign(ADMINISTRATOR, command)

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == [new FieldProblem(field, message)]
        0 * roles.saveAssignment(_)

        where:
        problem                     | command                                                          || field          | message
        'for an unknown department' | new RoleAssignmentCommand(JAN, DEPARTMENT_HEAD, null, 99L, null) || 'departmentId' | 'choose an existing department'
        'for an unknown product'    | new RoleAssignmentCommand(JAN, SYSTEM_OWNER, null, null, 99L)    || 'productId'    | 'choose an existing product'
        'without a real e-mail'     | new RoleAssignmentCommand('Jan', SYSTEM_OWNER, null, null, 1L)   || 'email'        | EmailAddress.MESSAGE
        'with two scopes'           | new RoleAssignmentCommand(JAN, EXECUTIVE, PILLAR, 3L, null)      || 'scope'        | RoleAssignment.ONE_SCOPE
    }

    def "the same role for the same person and scope is not stored twice: #description"() {
        when:
        service.assign(ADMINISTRATOR, command)

        then:
        roles.findAssignmentsOf(_) >> { String address -> [COACH, HEAD, OWNER, OF_PILLAR].findAll { it.email() == address } }
        def e = thrown(IllegalStateException)
        e.message == "$email already is ${description}.".toString()
        0 * roles.saveAssignment(_)

        where:
        command                                                           || email | description
        new RoleAssignmentCommand('ANNA.KOWALSKA@bbh.com', AGILE_COACH, ' ', null, null) || ANNA | 'Agile coach everywhere'
        new RoleAssignmentCommand(ANNA, DEPARTMENT_HEAD, null, 3L, null)  || ANNA  | 'Department head of the department Custody'
        new RoleAssignmentCommand(JAN, SYSTEM_OWNER, null, null, 1L)      || JAN   | 'System owner of the product Ledger'
        new RoleAssignmentCommand(JAN, EXECUTIVE, PILLAR, null, null)     || JAN   | 'Executive / Pillar manager of the pillar IT Shared Services'
    }

    def "an assignment is changed at the version it was read at and may stay as it is"() {
        given:
        def changed = new RoleAssignment(11L, ANNA, DEPARTMENT_HEAD, null, 5L, null, 2L)

        when:
        def view = service.changeAssignment(ADMINISTRATOR, 11L, 2L,
                new RoleAssignmentCommand(ANNA, DEPARTMENT_HEAD, null, 5L, null))

        then:
        1 * roles.loadAssignment(11L) >> Optional.of(HEAD)
        1 * roles.findAssignmentsOf(ANNA) >> [COACH, HEAD]
        1 * roles.saveAssignment(changed) >> new RoleAssignment(11L, ANNA, DEPARTMENT_HEAD, null, 5L, null, 3L)
        view == new RoleAssignmentView(new RoleAssignment(11L, ANNA, DEPARTMENT_HEAD, null, 5L, null, 3L), 'AI Lab', null)

        when:
        def same = service.changeAssignment(ADMINISTRATOR, 11L, 2L,
                new RoleAssignmentCommand(ANNA, DEPARTMENT_HEAD, null, 3L, null))

        then:
        1 * roles.loadAssignment(11L) >> Optional.of(HEAD)
        1 * roles.findAssignmentsOf(ANNA) >> [COACH, HEAD]
        1 * roles.saveAssignment(HEAD) >> HEAD
        same == new RoleAssignmentView(HEAD, 'Custody', null)
    }

    def "a change of an assignment #problem is not stored"() {
        when:
        service.changeAssignment(ADMINISTRATOR, id, version, command)

        then:
        roles.loadAssignment(11L) >> Optional.of(HEAD)
        roles.loadAssignment(99L) >> Optional.empty()
        roles.findAssignmentsOf(ANNA) >> [COACH, HEAD]
        def e = thrown(failure)
        e.message == message
        0 * roles.saveAssignment(_)

        where:
        problem                         | id  | version | command                                                    || failure                 | message
        'read at an older version'      | 11L | 1L      | new RoleAssignmentCommand(ANNA, EXECUTIVE, null, null, null) || IllegalStateException   | STALE_VERSION
        'that makes it a second coach'  | 11L | 2L      | new RoleAssignmentCommand(ANNA, AGILE_COACH, null, null, null) || IllegalStateException | "$ANNA already is Agile coach everywhere.".toString()
        'that does not exist'           | 99L | 0L      | new RoleAssignmentCommand(ANNA, EXECUTIVE, null, null, null) || NoSuchElementException  | 'Role assignment 99 does not exist'
        'without a role'                | 11L | 2L      | new RoleAssignmentCommand(ANNA, null, null, null, null)    || InvalidRequestException | 'choose the role'
    }

    def "an assignment is removed once, an unknown one is not found"() {
        when:
        service.removeAssignment(ADMINISTRATOR, 10L)

        then:
        1 * roles.loadAssignment(10L) >> Optional.of(COACH)
        1 * roles.deleteAssignment(10L)

        when:
        service.removeAssignment(ADMINISTRATOR, 10L)

        then:
        1 * roles.loadAssignment(10L) >> Optional.empty()
        def e = thrown(NoSuchElementException)
        e.message == 'Role assignment 10 does not exist'
        0 * roles.deleteAssignment(_)
    }

    def "the permissions named are changed, the others kept, and the whole matrix answered"() {
        given:
        def stored = PermissionMatrix.of([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true)])
        def expected = PermissionMatrix.of([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true),
                                            new PermissionEntry(DEPARTMENT_HEAD, VIEW_DEPARTMENT_DASHBOARD, false)])

        when:
        def view = service.changeMatrix(ADMINISTRATOR, [new PermissionEntry(DEPARTMENT_HEAD, VIEW_DEPARTMENT_DASHBOARD, false)])

        then:
        roles.loadMatrix() >>> [PermissionMatrix.DEFAULT, stored]
        roles.findAssignments() >> [COACH]
        1 * roles.saveMatrix(expected) >> expected
        view.assignments() == [new RoleAssignmentView(COACH, null, null)]
        view.matrix() == expected.cells()
        view.matrix().findAll { it.allowed() != it.byDefault() }*.role() == [DEPARTMENT_HEAD, TEAM_MEMBER]
    }

    def "the permissions of the administrator cannot be changed"() {
        when:
        service.changeMatrix(ADMINISTRATOR, [new PermissionEntry(ADMIN, CONFIGURE, false)])

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == [new FieldProblem('entries[0].role', 'the permissions of Administrator are fixed')]
        0 * roles.saveMatrix(_)
    }

    private static ProductSummary product(long id, String code, String name, Long departmentId, String departmentName) {
        ProductSummary.builder().id(id).code(code).name(name).departmentId(departmentId).departmentName(departmentName)
                .build()
    }
}
