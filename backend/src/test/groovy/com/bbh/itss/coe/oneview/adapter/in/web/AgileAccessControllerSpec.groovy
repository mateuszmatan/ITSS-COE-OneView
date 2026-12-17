package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.in.web.AgileAccessController.AssignmentRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileAccessController.MatrixRequest
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionLogUseCase
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAccessUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileAccessView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileRolesView
import com.bbh.itss.coe.oneview.application.agile.port.in.RoleAssignmentCommand
import com.bbh.itss.coe.oneview.application.agile.port.in.RoleAssignmentView
import com.bbh.itss.coe.oneview.domain.agile.PermissionEntry
import com.bbh.itss.coe.oneview.domain.agile.PermissionMatrix
import com.bbh.itss.coe.oneview.domain.agile.RoleAssignment
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import groovy.json.JsonSlurper
import org.springframework.mock.web.MockHttpServletRequest
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.CONFIGURE
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.DEPARTMENT_HEAD
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.EXECUTIVE
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_MEMBER
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileAccessControllerSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final String JAN = 'jan@bbh.com'
    static final String PILLAR = 'IT Shared Services'
    static final String NO_CONFIGURE = 'You need the permission Configure Agile COE.'
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final RoleAssignmentView COACH = new RoleAssignmentView(
            new RoleAssignment(10L, ANNA, AGILE_COACH, null, null, null, 0L), null, null)
    static final RoleAssignmentView HEAD = new RoleAssignmentView(
            new RoleAssignment(11L, ANNA, DEPARTMENT_HEAD, null, 3L, null, 2L), 'Custody', null)
    static final RoleAssignmentView OWNER = new RoleAssignmentView(
            new RoleAssignment(12L, JAN, SYSTEM_OWNER, null, null, 1L, 0L), null, 'Ledger')
    static final RoleAssignmentView OF_PILLAR = new RoleAssignmentView(
            new RoleAssignment(13L, JAN, EXECUTIVE, PILLAR, null, null, 1L), null, null)
    static final RoleAssignmentView MEMBER = new RoleAssignmentView(RoleAssignment.teamMember(ANNA, 2L), null,
            'Fund Admin')
    static final ActionRecord PERMISSIONS = ActionRecord.of('UPDATE_AGILE_PERMISSIONS', 'AGILE_PERMISSIONS',
            'Agile COE permissions', null)

    AgileAccessUseCase access = Mock()
    ActionLogUseCase actionLog = Mock()
    UserProfile user = UserProfile.defaultAdmin()
    CurrentUserProvider users = Stub() {
        getCurrentUser() >> user
    }
    def request = new MockHttpServletRequest()
    def controller = new AgileAccessController(access, new AgileViewer(users, request),
            new ActionRecorder(actionLog, users))

    def "without the header the administrator answers as themselves, with the people they may view Agile COE as"() {
        given:
        access.access(ADMINISTRATOR) >> new AgileAccessView(ADMINISTRATOR, true, [], true, true)
        access.people(ADMINISTRATOR) >> [ANNA, JAN]

        expect:
        json(controller.access()) == [
                user : [email: 'mateusz.matan@bbh.com', displayName: 'Mateusz Matan'], viewingAs: null,
                administrator: true, roles: [], executive: true, configure: true, people: [ANNA, JAN]]
    }

    def "with the header the access is the one of the viewed person, the people still those of the real administrator"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)
        access.access(VIEWED) >> new AgileAccessView(VIEWED, false, [COACH, HEAD, MEMBER], true, false,
                [AGILE_COACH, DEPARTMENT_HEAD] as Set)
        access.people(ADMINISTRATOR) >> [ANNA, JAN]

        expect:
        json(controller.access()) == [
                user : [email: ANNA, displayName: ANNA], viewingAs: ANNA, administrator: false,
                roles: [[role       : 'AGILE_COACH', pillar: null, departmentId: null, departmentName: null,
                         productId  : null, productName: null, departmentDashboard: true],
                        [role       : 'DEPARTMENT_HEAD', pillar: null, departmentId: 3, departmentName: 'Custody',
                         productId  : null, productName: null, departmentDashboard: true],
                        [role       : 'TEAM_MEMBER', pillar: null, departmentId: null, departmentName: null,
                         productId  : 2, productName: 'Fund Admin', departmentDashboard: false]],
                executive: true, configure: false, people: [ANNA, JAN]]
    }

    def "the roles answer with every assignment and every permission of every role"() {
        given:
        def matrix = PermissionMatrix.of([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true)])
        access.roles(ADMINISTRATOR) >> new AgileRolesView([HEAD, OF_PILLAR, OWNER], matrix.cells())

        when:
        def answer = json(controller.roles())

        then:
        answer.assignments == [
                [id       : 11, email: ANNA, role: 'DEPARTMENT_HEAD', pillar: null, departmentId: 3,
                 departmentName: 'Custody', productId: null, productName: null, version: 2],
                [id       : 13, email: JAN, role: 'EXECUTIVE', pillar: PILLAR, departmentId: null, departmentName: null,
                 productId: null, productName: null, version: 1],
                [id       : 12, email: JAN, role: 'SYSTEM_OWNER', pillar: null, departmentId: null, departmentName: null,
                 productId: 1, productName: 'Ledger', version: 0]]
        answer.matrix.size() == 7 * 13
        answer.matrix.find { it.role == 'ADMIN' && it.permission == 'CONFIGURE' } ==
                [role: 'ADMIN', permission: 'CONFIGURE', allowed: true, byDefault: true]
        answer.matrix.find { it.role == 'TEAM_MEMBER' && it.permission == 'VIEW_RESULTS' } ==
                [role: 'TEAM_MEMBER', permission: 'VIEW_RESULTS', allowed: true, byDefault: false]
    }

    def "a new assignment is recorded under the e-mail it was stored with: #details"() {
        when:
        def response = controller.assign(new AssignmentRequest(given, role, pillar, departmentId, productId, null))

        then:
        1 * access.assign(ADMINISTRATOR, new RoleAssignmentCommand(given, role, pillar, departmentId, productId)) >> saved
        1 * actionLog.record(ActionRecord.of('CREATE_AGILE_ROLE', 'AGILE_ROLE', saved.assignment().email(), departmentId)
                .withProductId(productId).withUser(user).done(details))
        response.id() == saved.assignment().id()
        response.email() == saved.assignment().email()
        response.departmentName() == saved.departmentName()
        response.productName() == saved.productName()

        where:
        given       | role            | pillar | departmentId | productId | saved     || details
        ' Anna.Kowalska@BBH.com ' | AGILE_COACH | null | null   | null      | COACH     || 'Is Agile coach everywhere in Agile COE'
        ANNA        | DEPARTMENT_HEAD | null   | 3L           | null      | HEAD      || 'Is Department head of the department Custody in Agile COE'
        JAN         | SYSTEM_OWNER    | null   | null         | 1L        | OWNER     || 'Is System owner of the product Ledger in Agile COE'
        JAN         | EXECUTIVE       | PILLAR | null         | null      | OF_PILLAR || 'Is Executive / Pillar manager of the pillar IT Shared Services in Agile COE'
    }

    def "an assignment refused because #reason is recorded as failed under the e-mail that was sent"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.assign(new AssignmentRequest('Jan', SYSTEM_OWNER, null, null, 1L, null))

        then:
        1 * access.assign(VIEWED, _) >> { throw failure }
        1 * actionLog.record(ActionRecord.of('CREATE_AGILE_ROLE', 'AGILE_ROLE', 'Jan', null).withProductId(1L)
                .withUser(user).failed(failure.message))
        thrown(failure.class)

        where:
        reason                         | failure
        'the person may not configure' | new AccessDeniedException(NO_CONFIGURE)
        'the e-mail is none'           | InvalidRequestException.of('email', 'must be an e-mail address such as name@bbh.com')
        'the person already has it'    | new IllegalStateException('jan@bbh.com already is System owner of the product Ledger.')
    }

    def "a changed assignment is recorded with what it was and what it is, under its new scope"() {
        given:
        def saved = new RoleAssignmentView(new RoleAssignment(11L, ANNA, SYSTEM_OWNER, null, null, 1L, 3L), null, 'Ledger')

        when:
        def response = controller.changeAssignment(11L, new AssignmentRequest(ANNA, SYSTEM_OWNER, null, null, 1L, 2L))

        then:
        1 * access.assignment(ADMINISTRATOR, 11L) >> HEAD
        1 * access.changeAssignment(ADMINISTRATOR, 11L, 2L, new RoleAssignmentCommand(ANNA, SYSTEM_OWNER, null, null, 1L)) >>
                saved
        1 * actionLog.record(ActionRecord.of('UPDATE_AGILE_ROLE', 'AGILE_ROLE', ANNA, null).withProductId(1L)
                .withUser(user).done('Was Department head of the department Custody, ' +
                'is System owner of the product Ledger in Agile COE'))
        json(response) == [id       : 11, email: ANNA, role: 'SYSTEM_OWNER', pillar: null, departmentId: null,
                           departmentName: null, productId: 1, productName: 'Ledger', version: 3]
    }

    def "a stale change of an assignment is recorded as failed under what it still is"() {
        when:
        controller.changeAssignment(11L, new AssignmentRequest(ANNA, SYSTEM_OWNER, null, null, 1L, 1L))

        then:
        1 * access.assignment(ADMINISTRATOR, 11L) >> HEAD
        1 * access.changeAssignment(ADMINISTRATOR, 11L, 1L, _) >> { throw new IllegalStateException(STALE_VERSION) }
        1 * actionLog.record(ActionRecord.of('UPDATE_AGILE_ROLE', 'AGILE_ROLE', ANNA, 3L).withUser(user)
                .failed(STALE_VERSION))
        thrown(IllegalStateException)
    }

    def "a removed assignment is recorded with what it was"() {
        when:
        controller.removeAssignment(12L)

        then:
        1 * access.assignment(ADMINISTRATOR, 12L) >> OWNER
        1 * access.removeAssignment(ADMINISTRATOR, 12L)
        1 * actionLog.record(ActionRecord.of('DELETE_AGILE_ROLE', 'AGILE_ROLE', JAN, null).withProductId(1L)
                .withUser(user).done('Is no longer System owner of the product Ledger in Agile COE'))
    }

    def "#action of #problem changes nothing and records nothing"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        call(controller)

        then:
        1 * access.assignment(VIEWED, 99L) >> { throw failure }
        0 * access.changeAssignment(*_)
        0 * access.removeAssignment(*_)
        0 * actionLog._
        thrown(failure.class)

        where:
        action       | problem                                | failure
        'the change' | 'an unknown assignment'                | new NoSuchElementException('Role assignment 99 does not exist')
        'the removal' | 'an unknown assignment'               | new NoSuchElementException('Role assignment 99 does not exist')
        'the change' | 'an assignment by a person who may not configure' | new AccessDeniedException(NO_CONFIGURE)
        'the removal' | 'an assignment by a person who may not configure' | new AccessDeniedException(NO_CONFIGURE)

        call = action == 'the change'
                ? { it.changeAssignment(99L, new AssignmentRequest(ANNA, AGILE_COACH, null, null, null, 0L)) }
                : { it.removeAssignment(99L) }
    }

    def "a change of the permissions is recorded with the number of answers that differ from the default"() {
        given:
        def entries = [new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true), new PermissionEntry(AGILE_COACH, CONFIGURE, true)]

        when:
        def response = controller.changeMatrix(new MatrixRequest(entries))

        then:
        1 * access.changeMatrix(ADMINISTRATOR, entries) >> new AgileRolesView([COACH], PermissionMatrix.of(entries).cells())
        1 * actionLog.record(PERMISSIONS.withUser(user)
                .done('Saved the permissions of the roles of Agile COE: 2 differ from the default'))
        response.assignments()*.id() == [10L]
        response.matrix().findAll { it.allowed() != it.byDefault() }*.role() == [TEAM_MEMBER, AGILE_COACH]
    }

    def "a change of the permissions refused to a person who may not configure is recorded as failed"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.changeMatrix(new MatrixRequest([new PermissionEntry(AGILE_COACH, CONFIGURE, true)]))

        then:
        1 * access.changeMatrix(VIEWED, _) >> { throw new AccessDeniedException(NO_CONFIGURE) }
        1 * actionLog.record(PERMISSIONS.withUser(user).failed(NO_CONFIGURE))
        thrown(AccessDeniedException)
    }

    def "the requests are read from the JSON the page sends"() {
        given:
        def mapper = JsonMapper.builder().build()

        expect:
        mapper.readValue('''{"email": "jan@bbh.com", "role": "EXECUTIVE", "pillar": "IT Shared Services",
            "departmentId": null, "productId": null}''', AssignmentRequest) ==
                new AssignmentRequest(JAN, EXECUTIVE, PILLAR, null, null, null)
        mapper.readValue('''{"email": "jan@bbh.com", "role": "SYSTEM_OWNER", "pillar": null, "departmentId": null,
            "productId": 1, "version": 2}''', AssignmentRequest) ==
                new AssignmentRequest(JAN, SYSTEM_OWNER, null, null, 1L, 2L)
        mapper.readValue('''{"entries": [{"role": "TEAM_MEMBER", "permission": "VIEW_RESULTS", "allowed": true},
            {"role": "AGILE_COACH", "permission": "CONFIGURE", "allowed": false}]}''', MatrixRequest) ==
                new MatrixRequest([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true),
                                   new PermissionEntry(AGILE_COACH, CONFIGURE, false)])
    }

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
