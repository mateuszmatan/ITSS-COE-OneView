package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.CONFIGURE
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.MANAGE_METRICS
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.MANAGE_PARTICIPANTS
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REQUEST_ASSESSMENT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REQUEST_REPORT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.REVIEW_ASSESSMENT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.SEND_REMINDERS
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.START_ASSESSMENT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_DEPARTMENT_DASHBOARD
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_EXECUTIVE_DASHBOARD
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_PRODUCT
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_REPORTS
import static com.bbh.itss.coe.oneview.domain.agile.AgilePermission.VIEW_RESULTS
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.ADMIN
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.AGILE_COACH
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.DEPARTMENT_HEAD
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.EXECUTIVE
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.SYSTEM_OWNER
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_MEMBER
import static com.bbh.itss.coe.oneview.domain.agile.AgileRole.TEAM_OWNER

class PermissionMatrixSpec extends Specification {

    def "by default #role may: #permissions"() {
        expect:
        PermissionMatrix.DEFAULT.permissions(role) == permissions as Set
        AgilePermission.values().every {
            PermissionMatrix.allowedByDefault(role, it) == (it in permissions)
        }

        where:
        role            || permissions
        ADMIN           || AgilePermission.values().toList()
        EXECUTIVE       || [VIEW_EXECUTIVE_DASHBOARD, VIEW_DEPARTMENT_DASHBOARD, VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS, REQUEST_ASSESSMENT]
        DEPARTMENT_HEAD || [VIEW_DEPARTMENT_DASHBOARD, VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS, REQUEST_ASSESSMENT]
        SYSTEM_OWNER    || [VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS, REQUEST_ASSESSMENT, START_ASSESSMENT, MANAGE_PARTICIPANTS, SEND_REMINDERS, REQUEST_REPORT, MANAGE_METRICS]
        TEAM_OWNER      || [VIEW_PRODUCT, VIEW_RESULTS, SEND_REMINDERS, MANAGE_METRICS]
        TEAM_MEMBER     || [VIEW_PRODUCT]
        AGILE_COACH     || [VIEW_EXECUTIVE_DASHBOARD, VIEW_DEPARTMENT_DASHBOARD, VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS, REQUEST_ASSESSMENT, SEND_REMINDERS, REVIEW_ASSESSMENT, MANAGE_METRICS]
    }

    def "by default only the administrator configures"() {
        expect:
        AgileRole.values().findAll { PermissionMatrix.DEFAULT.allows(it, CONFIGURE) } == [ADMIN]
    }

    def "the default matrix has a cell for every role and permission and differs nowhere from itself"() {
        when:
        def cells = PermissionMatrix.DEFAULT.cells()

        then:
        cells.size() == 7 * 13
        cells*.role().unique() == AgileRole.values().toList()
        cells.take(13)*.permission() == AgilePermission.values().toList()
        cells.every { it.allowed() == it.byDefault() }
        cells.find { it.role() == TEAM_MEMBER && it.permission() == VIEW_PRODUCT } ==
                new PermissionCell(TEAM_MEMBER, VIEW_PRODUCT, true, true)
        cells.find { it.role() == TEAM_MEMBER && it.permission() == VIEW_RESULTS } ==
                new PermissionCell(TEAM_MEMBER, VIEW_RESULTS, false, false)
        PermissionMatrix.DEFAULT.overrides() == []
    }

    def "stored entries override the default, in both directions"() {
        when:
        def matrix = PermissionMatrix.of([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true),
                                          new PermissionEntry(EXECUTIVE, REQUEST_ASSESSMENT, false)])

        then:
        matrix.allows(TEAM_MEMBER, VIEW_RESULTS)
        matrix.allows(TEAM_MEMBER, VIEW_PRODUCT)
        !matrix.allows(EXECUTIVE, REQUEST_ASSESSMENT)
        matrix.allows(EXECUTIVE, VIEW_REPORTS)
        matrix.permissions(TEAM_MEMBER) == [VIEW_PRODUCT, VIEW_RESULTS] as Set
        matrix.overrides() == [new PermissionEntry(EXECUTIVE, REQUEST_ASSESSMENT, false),
                               new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true)]
        matrix.cells().find { it.role() == TEAM_MEMBER && it.permission() == VIEW_RESULTS } ==
                new PermissionCell(TEAM_MEMBER, VIEW_RESULTS, true, false)
        matrix.cells().find { it.role() == EXECUTIVE && it.permission() == REQUEST_ASSESSMENT } ==
                new PermissionCell(EXECUTIVE, REQUEST_ASSESSMENT, false, true)
        matrix != PermissionMatrix.DEFAULT
    }

    def "the administrator keeps every permission whatever is stored"() {
        when:
        def matrix = PermissionMatrix.of([new PermissionEntry(ADMIN, CONFIGURE, false),
                                          new PermissionEntry(ADMIN, VIEW_PRODUCT, false)])

        then:
        matrix.permissions(ADMIN) == AgilePermission.values() as Set
        matrix == PermissionMatrix.DEFAULT
        matrix.hashCode() == PermissionMatrix.DEFAULT.hashCode()
    }

    def "an entry that only repeats the default is no override"() {
        expect:
        PermissionMatrix.of([new PermissionEntry(TEAM_MEMBER, VIEW_PRODUCT, true),
                             new PermissionEntry(TEAM_MEMBER, CONFIGURE, false)]) == PermissionMatrix.DEFAULT
    }

    def "a change replaces the cells it names and keeps the others"() {
        given:
        def stored = PermissionMatrix.of([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true),
                                          new PermissionEntry(AGILE_COACH, CONFIGURE, true)])

        when:
        def changed = stored.change([new PermissionEntry(TEAM_OWNER, VIEW_REPORTS, true),
                                     new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, false),
                                     new PermissionEntry(SYSTEM_OWNER, REQUEST_REPORT, true)])

        then:
        changed.overrides() == [new PermissionEntry(TEAM_OWNER, VIEW_REPORTS, true),
                                new PermissionEntry(AGILE_COACH, CONFIGURE, true)]
        changed.allows(AGILE_COACH, CONFIGURE)
        !changed.allows(TEAM_MEMBER, VIEW_RESULTS)
        changed.allows(SYSTEM_OWNER, REQUEST_REPORT)

        and: 'the matrix it came from is untouched'
        stored.allows(TEAM_MEMBER, VIEW_RESULTS)
        !stored.allows(TEAM_OWNER, VIEW_REPORTS)
    }

    def "a change without entries changes nothing"() {
        expect:
        PermissionMatrix.DEFAULT.change(entries) == PermissionMatrix.DEFAULT

        where:
        entries << [null, []]
    }

    def "a change of the whole matrix to its defaults removes every override"() {
        given:
        def stored = PermissionMatrix.of([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true)])
        def everything = PermissionMatrix.DEFAULT.cells().findAll { it.role() != ADMIN }
                .collect { new PermissionEntry(it.role(), it.permission(), it.byDefault()) }

        expect:
        stored.change(everything) == PermissionMatrix.DEFAULT
    }

    def "an entry #problem is refused against its place in the list"() {
        when:
        PermissionMatrix.DEFAULT.change([new PermissionEntry(DEPARTMENT_HEAD, VIEW_REPORTS, false), entry])

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == [new FieldProblem(field, message)]

        where:
        problem                  | entry                                                    || field                  | message
        'that is missing'        | null                                                     || 'entries[1].role'      | 'choose the role'
        'without role'           | new PermissionEntry(null, VIEW_PRODUCT, true)            || 'entries[1].role'      | 'choose the role'
        'without permission'     | new PermissionEntry(TEAM_OWNER, null, true)              || 'entries[1].permission' | 'choose the permission'
        'without a yes or no'    | new PermissionEntry(TEAM_OWNER, VIEW_REPORTS, null)      || 'entries[1].allowed'   | 'say whether the role has the permission'
        'for the administrator'  | new PermissionEntry(ADMIN, CONFIGURE, false)             || 'entries[1].role'      | 'the permissions of Administrator are fixed'
        'given twice'            | new PermissionEntry(DEPARTMENT_HEAD, VIEW_REPORTS, true) || 'entries[1].permission' | 'is listed more than once for this role'
    }

    def "a refused change leaves the matrix as it was"() {
        given:
        def stored = PermissionMatrix.of([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true)])

        when:
        stored.change([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, false), new PermissionEntry(ADMIN, CONFIGURE, false)])

        then:
        thrown(InvalidRequestException)
        stored.allows(TEAM_MEMBER, VIEW_RESULTS)
    }

    def "the permissions of a role cannot be changed from outside"() {
        when:
        PermissionMatrix.DEFAULT.permissions(TEAM_MEMBER).add(CONFIGURE)

        then:
        thrown(UnsupportedOperationException)
        !PermissionMatrix.DEFAULT.allows(TEAM_MEMBER, CONFIGURE)
    }
}
