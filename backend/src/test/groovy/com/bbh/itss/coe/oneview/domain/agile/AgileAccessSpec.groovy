package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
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

class AgileAccessSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final String PILLAR = 'IT Shared Services'
    static final String OTHER_PILLAR = 'Fund Services & ETF'
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final ProductScope LEDGER = new ProductScope(1L, 'Ledger', 3L, PILLAR)
    static final ProductScope SETTLEMENT = new ProductScope(7L, 'Settlement', 3L, PILLAR)
    static final ProductScope PORTAL = new ProductScope(9L, 'Portal', 4L, PILLAR)
    static final ProductScope FUNDS = new ProductScope(2L, 'Fund Admin', 5L, OTHER_PILLAR)
    static final ProductScope PAYMENTS = new ProductScope(6L, 'Payments', 8L, null)
    static final ProductScope ARCHIVE = new ProductScope(4L, 'Archive', null, null)
    static final DepartmentScope CUSTODY = new DepartmentScope(3L, 'Custody', PILLAR)
    static final DepartmentScope PLATFORMS = new DepartmentScope(4L, 'Platforms', PILLAR)
    static final DepartmentScope FUND_SERVICES = new DepartmentScope(5L, 'Fund Services', OTHER_PILLAR)
    static final DepartmentScope TREASURY = new DepartmentScope(8L, 'Treasury', null)
    static final List<ProductScope> PRODUCTS = [LEDGER, SETTLEMENT, PORTAL, FUNDS, PAYMENTS, ARCHIVE]
    static final List<DepartmentScope> DEPARTMENTS = [CUSTODY, PLATFORMS, FUND_SERVICES, TREASURY]
    static final Set<AgilePermission> EVERYTHING = AgilePermission.values() as Set
    static final Set<AgilePermission> OF_EXECUTIVE = [VIEW_EXECUTIVE_DASHBOARD, VIEW_DEPARTMENT_DASHBOARD,
                                                      VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS,
                                                      REQUEST_ASSESSMENT] as Set
    static final Set<AgilePermission> OF_DEPARTMENT_HEAD = [VIEW_DEPARTMENT_DASHBOARD, VIEW_PRODUCT, VIEW_RESULTS,
                                                            VIEW_REPORTS, REQUEST_ASSESSMENT] as Set
    static final Set<AgilePermission> OF_SYSTEM_OWNER = [VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS,
                                                         REQUEST_ASSESSMENT, START_ASSESSMENT, MANAGE_PARTICIPANTS,
                                                         SEND_REMINDERS, REQUEST_REPORT, MANAGE_METRICS] as Set
    static final Set<AgilePermission> OF_TEAM_OWNER = [VIEW_PRODUCT, VIEW_RESULTS, SEND_REMINDERS,
                                                       MANAGE_METRICS] as Set
    static final Set<AgilePermission> OF_AGILE_COACH = [VIEW_EXECUTIVE_DASHBOARD, VIEW_DEPARTMENT_DASHBOARD,
                                                        VIEW_PRODUCT, VIEW_RESULTS, VIEW_REPORTS, REQUEST_ASSESSMENT,
                                                        SEND_REMINDERS, REVIEW_ASSESSMENT, MANAGE_METRICS] as Set

    def "the administrator of OneView may do everything everywhere without holding a role"() {
        given:
        def access = AgileAccess.of(ADMINISTRATOR, [], [], PermissionMatrix.DEFAULT)

        expect:
        access.viewer() == ADMINISTRATOR
        access.administrator()
        access.roles() == []
        access.executive()
        access.configure()
        access.seesProductsWithoutDepartment()
        PRODUCTS.every { access.permissions(it) == EVERYTHING }
        DEPARTMENTS.every { access.permissions(it) == EVERYTHING && access.opens(it) && access.sees(it) }
    }

    def "the administrator stays one whatever the matrix says and whatever roles are stored for others"() {
        given:
        def matrix = PermissionMatrix.DEFAULT.change([new PermissionEntry(EXECUTIVE, VIEW_PRODUCT, false)])
        def access = AgileAccess.of(ADMINISTRATOR, [role(EXECUTIVE)], [], matrix)

        expect:
        access.roles() == []
        access.permissions(ARCHIVE) == EVERYTHING
        access.configure()
    }

    def "a person viewed without any role sees nothing and may do nothing"() {
        given:
        def access = AgileAccess.of(VIEWED, [], [], PermissionMatrix.DEFAULT)

        expect:
        access.viewer() == VIEWED
        !access.administrator()
        access.roles() == []
        !access.executive()
        !access.configure()
        !access.seesProductsWithoutDepartment()
        PRODUCTS.every { access.permissions(it).empty }
        DEPARTMENTS.every { access.permissions(it).empty && !access.opens(it) && !access.sees(it) }
    }

    def "only the roles of the viewed person count, whatever the case of the e-mail"() {
        given:
        def own = new RoleAssignment(1L, 'Anna.Kowalska@BBH.com', DEPARTMENT_HEAD, null, 3L, null, 0L)
        def foreign = new RoleAssignment(2L, 'jan@bbh.com', AGILE_COACH, null, null, null, 0L)
        def access = AgileAccess.of(new Viewer(' ANNA.KOWALSKA@bbh.com ', 'Anna', false), [foreign, own], [],
                PermissionMatrix.DEFAULT)

        expect:
        access.roles() == [own]
        access.permissions(LEDGER) == OF_DEPARTMENT_HEAD
        access.permissions(ARCHIVE).empty
        !access.executive()
    }

    def "a role for everywhere covers every product and every department"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(AGILE_COACH)], [], PermissionMatrix.DEFAULT)

        expect:
        PRODUCTS.every { access.permissions(it) == OF_AGILE_COACH }
        DEPARTMENTS.every { access.permissions(it) == OF_AGILE_COACH && access.opens(it) && access.sees(it) }
        access.executive()
        access.seesProductsWithoutDepartment()
        !access.configure()
        !access.administrator()
    }

    def "a role for a pillar covers the departments of that pillar and their products"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(EXECUTIVE, PILLAR, null, null)], [], PermissionMatrix.DEFAULT)

        expect:
        [LEDGER, SETTLEMENT, PORTAL].every { access.permissions(it) == OF_EXECUTIVE }
        [FUNDS, PAYMENTS, ARCHIVE].every { access.permissions(it).empty }
        [CUSTODY, PLATFORMS].every { access.permissions(it) == OF_EXECUTIVE && access.opens(it) && access.sees(it) }
        [FUND_SERVICES, TREASURY].every { access.permissions(it).empty && !access.opens(it) && !access.sees(it) }
        access.executive()
        !access.seesProductsWithoutDepartment()
        !access.configure()
    }

    def "a role for a department covers that department and its products"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(DEPARTMENT_HEAD, null, 3L, null)], [], PermissionMatrix.DEFAULT)

        expect:
        [LEDGER, SETTLEMENT].every { access.permissions(it) == OF_DEPARTMENT_HEAD }
        [PORTAL, FUNDS, PAYMENTS, ARCHIVE].every { access.permissions(it).empty }
        access.permissions(CUSTODY) == OF_DEPARTMENT_HEAD
        access.opens(CUSTODY)
        [PLATFORMS, FUND_SERVICES, TREASURY].every { access.permissions(it).empty && !access.opens(it) }
        !access.executive()
        DEPARTMENTS.every { !access.sees(it) }
        !access.seesProductsWithoutDepartment()
    }

    def "a role for a product covers that product and no department"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(SYSTEM_OWNER, null, null, 1L)], [], PermissionMatrix.DEFAULT)

        expect:
        access.permissions(LEDGER) == OF_SYSTEM_OWNER
        [SETTLEMENT, PORTAL, FUNDS, PAYMENTS, ARCHIVE].every { access.permissions(it).empty }
        DEPARTMENTS.every { access.permissions(it).empty && !access.opens(it) && !access.sees(it) }
        !access.executive()
    }

    def "a role for a product without department covers it"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(TEAM_OWNER, null, null, 4L)], [], PermissionMatrix.DEFAULT)

        expect:
        access.permissions(ARCHIVE) == OF_TEAM_OWNER
        access.permissions(LEDGER).empty
    }

    def "the permissions of several roles covering the same product add up, each within its own scope"() {
        given:
        def access = AgileAccess.of(VIEWED,
                [role(DEPARTMENT_HEAD, null, 3L, null), role(TEAM_OWNER, null, null, 1L),
                 role(SYSTEM_OWNER, null, null, 2L)], [], PermissionMatrix.DEFAULT)

        expect:
        access.permissions(LEDGER) == OF_DEPARTMENT_HEAD + OF_TEAM_OWNER
        access.permissions(SETTLEMENT) == OF_DEPARTMENT_HEAD
        access.permissions(FUNDS) == OF_SYSTEM_OWNER
        access.permissions(PORTAL).empty
        access.allows(SEND_REMINDERS, LEDGER)
        !access.allows(SEND_REMINDERS, SETTLEMENT)
        access.allows(VIEW_DEPARTMENT_DASHBOARD, CUSTODY)
        !access.allows(VIEW_DEPARTMENT_DASHBOARD, FUND_SERVICES)
    }

    def "a person invited to an assessment is a team member of that product without a stored role"() {
        given:
        def access = AgileAccess.of(VIEWED, [], [7L, 1L], PermissionMatrix.DEFAULT)

        expect:
        access.roles() == [RoleAssignment.teamMember(ANNA, 1L), RoleAssignment.teamMember(ANNA, 7L)]
        access.roles()*.role() == [TEAM_MEMBER, TEAM_MEMBER]
        access.roles()*.id() == [null, null]
        access.permissions(LEDGER) == [VIEW_PRODUCT] as Set
        access.permissions(SETTLEMENT) == [VIEW_PRODUCT] as Set
        access.permissions(PORTAL).empty
        access.permissions(CUSTODY).empty
        !access.executive()
        !access.configure()
    }

    def "a stored team member role is not listed a second time for the same product"() {
        given:
        def stored = new RoleAssignment(5L, ANNA, TEAM_MEMBER, null, null, 1L, 0L)
        def access = AgileAccess.of(VIEWED, [stored, role(TEAM_OWNER, null, null, 7L)], [1L, 7L],
                PermissionMatrix.DEFAULT)

        expect:
        access.roles() == [stored, role(TEAM_OWNER, null, null, 7L), RoleAssignment.teamMember(ANNA, 7L)]
        access.permissions(SETTLEMENT) == OF_TEAM_OWNER
    }

    def "a permission taken from a role in the matrix is gone for everybody holding the role"() {
        given:
        def matrix = PermissionMatrix.DEFAULT.change([new PermissionEntry(SYSTEM_OWNER, REQUEST_REPORT, false),
                                                      new PermissionEntry(SYSTEM_OWNER, VIEW_REPORTS, false)])
        def access = AgileAccess.of(VIEWED, [role(SYSTEM_OWNER, null, null, 1L)], [], matrix)

        expect:
        access.permissions(LEDGER) == OF_SYSTEM_OWNER - [REQUEST_REPORT, VIEW_REPORTS]
        !access.allows(REQUEST_REPORT, LEDGER)
    }

    def "a permission given to a role in the matrix is there within the scope of the role"() {
        given:
        def matrix = PermissionMatrix.DEFAULT.change([new PermissionEntry(TEAM_MEMBER, VIEW_RESULTS, true),
                                                      new PermissionEntry(TEAM_OWNER, REQUEST_REPORT, true)])
        def access = AgileAccess.of(VIEWED, [role(TEAM_OWNER, null, null, 1L)], [7L], matrix)

        expect:
        access.permissions(LEDGER) == OF_TEAM_OWNER + [REQUEST_REPORT]
        access.permissions(SETTLEMENT) == [VIEW_PRODUCT, VIEW_RESULTS] as Set
        access.permissions(PORTAL).empty
    }

    def "the executive dashboard follows the matrix: #granted"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(holds, null, 3L, null)], [], PermissionMatrix.DEFAULT.change(changes))

        expect:
        access.executive() == executive
        access.sees(CUSTODY) == executive
        !access.sees(PLATFORMS)
        access.opens(CUSTODY) == opens
        !access.opens(PLATFORMS)
        !access.seesProductsWithoutDepartment()

        where:
        granted                                     | holds           | changes                                                                    || executive | opens
        'a department head has no Level 1'          | DEPARTMENT_HEAD | []                                                                         || false     | true
        'a department head given Level 1 has it'    | DEPARTMENT_HEAD | [new PermissionEntry(DEPARTMENT_HEAD, VIEW_EXECUTIVE_DASHBOARD, true)]     || true      | true
        'an executive of one department has it'     | EXECUTIVE       | []                                                                         || true      | true
        'an executive it was taken from has none'   | EXECUTIVE       | [new PermissionEntry(EXECUTIVE, VIEW_EXECUTIVE_DASHBOARD, false)]          || false     | true
        'with the executive dashboard only'         | EXECUTIVE       | [new PermissionEntry(EXECUTIVE, VIEW_DEPARTMENT_DASHBOARD, false)]         || true      | true
        'with neither dashboard'                    | DEPARTMENT_HEAD | [new PermissionEntry(DEPARTMENT_HEAD, VIEW_DEPARTMENT_DASHBOARD, false)]   || false     | false
    }

    def "products without department are seen at Level 1 only through a role for everywhere"() {
        expect:
        AgileAccess.of(VIEWED, [role(EXECUTIVE)], [], PermissionMatrix.DEFAULT).seesProductsWithoutDepartment()
        !AgileAccess.of(VIEWED, [role(EXECUTIVE, PILLAR, null, null)], [], PermissionMatrix.DEFAULT)
                .seesProductsWithoutDepartment()
        !AgileAccess.of(VIEWED, [role(DEPARTMENT_HEAD)], [], PermissionMatrix.DEFAULT)
                .seesProductsWithoutDepartment()
    }

    def "a person holding Administrator for everywhere is an administrator"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(ADMIN)], [], PermissionMatrix.DEFAULT)

        expect:
        access.administrator()
        access.configure()
        access.executive()
        access.seesProductsWithoutDepartment()
        PRODUCTS.every { access.permissions(it) == EVERYTHING }
        DEPARTMENTS.every { access.permissions(it) == EVERYTHING && access.sees(it) }
    }

    def "Administrator for #scope has every permission there except configuring, and is no administrator"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(ADMIN, pillar, departmentId, productId)], [],
                PermissionMatrix.DEFAULT)

        expect:
        !access.administrator()
        !access.configure()
        access.permissions(LEDGER) == EVERYTHING - [CONFIGURE]
        access.permissions(FUNDS).empty
        access.executive()
        access.sees(CUSTODY) == seesDepartment
        !access.sees(FUND_SERVICES)

        where:
        scope          | pillar | departmentId | productId || seesDepartment
        'a pillar'     | PILLAR | null         | null      || true
        'a department' | null   | 3L           | null      || true
        'a product'    | null   | null         | 1L        || false
    }

    def "configuring needs the permission from a role for everywhere"() {
        given:
        def matrix = PermissionMatrix.DEFAULT.change([new PermissionEntry(AGILE_COACH, CONFIGURE, true)])

        expect:
        AgileAccess.of(VIEWED, [role(AGILE_COACH)], [], matrix).configure()
        AgileAccess.of(VIEWED, [role(AGILE_COACH)], [], matrix).permissions(LEDGER) == OF_AGILE_COACH + [CONFIGURE]
        AgileAccess.of(VIEWED, [role(AGILE_COACH)], [], matrix).permissions(TREASURY) == OF_AGILE_COACH + [CONFIGURE]
        !AgileAccess.of(VIEWED, [role(AGILE_COACH)], [], matrix).administrator()
        !AgileAccess.of(VIEWED, [role(AGILE_COACH)], [], PermissionMatrix.DEFAULT).configure()
        !AgileAccess.of(VIEWED, [role(scoped, pillar, departmentId, productId)], [], matrix).configure()
        AgileAccess.of(VIEWED, [role(scoped, pillar, departmentId, productId)], [], matrix)
                .permissions(LEDGER) == OF_AGILE_COACH

        where:
        scoped      | pillar | departmentId | productId
        AGILE_COACH | PILLAR | null         | null
        AGILE_COACH | null   | 3L           | null
        AGILE_COACH | null   | null         | 1L
    }

    def "configuring through one role for everywhere shows in the permissions of the other roles too"() {
        given:
        def matrix = PermissionMatrix.DEFAULT.change([new PermissionEntry(TEAM_OWNER, CONFIGURE, true)])
        def access = AgileAccess.of(VIEWED, [role(TEAM_OWNER), role(DEPARTMENT_HEAD, null, 3L, null)], [], matrix)

        expect:
        access.configure()
        access.permissions(LEDGER) == OF_DEPARTMENT_HEAD + OF_TEAM_OWNER + [CONFIGURE]
        access.permissions(FUNDS) == OF_TEAM_OWNER + [CONFIGURE]
    }

    def "a missing permission on a product the viewer may view is refused with its label and the name of the product"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(TEAM_OWNER, null, null, 1L)], [], PermissionMatrix.DEFAULT)

        when:
        access.require(SEND_REMINDERS, LEDGER)
        access.requireAny(LEDGER, REQUEST_REPORT, VIEW_RESULTS)

        then:
        noExceptionThrown()

        when:
        access.require(REQUEST_REPORT, LEDGER)

        then:
        def e = thrown(AccessDeniedException)
        e.message == 'You need the permission Request report for Ledger.'

        when:
        access.require(VIEW_PRODUCT, FUNDS)

        then:
        def other = thrown(AccessDeniedException)
        other.message == 'You do not have access to this product. You need the permission View product.'
    }

    def "a refusal on a product the viewer may not view never names the product"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(TEAM_OWNER, null, null, 1L)], [], PermissionMatrix.DEFAULT)

        when:
        access.requireAny(FUNDS, REQUEST_REPORT, VIEW_RESULTS)

        then:
        def e = thrown(AccessDeniedException)
        e.message == 'You do not have access to this product. You need the permission Request report or View results.'
        !e.message.contains(FUNDS.name())
    }

    def "when one of several permissions is enough the refusal names #named"() {
        given:
        def access = AgileAccess.of(VIEWED, [], [1L], PermissionMatrix.DEFAULT)

        when:
        access.requireAny(LEDGER, *permissions)

        then:
        def e = thrown(AccessDeniedException)
        e.message == message

        where:
        named         | permissions                                           || message
        'the two'     | [REQUEST_REPORT, REVIEW_ASSESSMENT]                   || 'You need the permission Request report or Review assessment for Ledger.'
        'all of them' | [START_ASSESSMENT, MANAGE_PARTICIPANTS, SEND_REMINDERS] || 'You need the permission Start assessment, Manage participants or Send reminders for Ledger.'
    }

    def "a department dashboard opens with the department or the executive permission covering it"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(DEPARTMENT_HEAD, null, 3L, null)], [], PermissionMatrix.DEFAULT)

        when:
        access.requireOpen(CUSTODY)

        then:
        noExceptionThrown()

        when:
        access.requireOpen(FUND_SERVICES)

        then:
        def e = thrown(AccessDeniedException)
        e.message == 'You do not have access to this department. You need the permission View department dashboard.'
    }

    def "Level 1 and configuring are refused by the name of their permission"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(DEPARTMENT_HEAD, null, 3L, null)], [], PermissionMatrix.DEFAULT)

        when:
        access.requireExecutive()

        then:
        def executive = thrown(AccessDeniedException)
        executive.message == 'You need the permission View executive dashboard.'

        when:
        access.requireConfigure()

        then:
        def configure = thrown(AccessDeniedException)
        configure.message == 'You need the permission Configure Agile COE.'
    }

    def "nothing is refused to an administrator"() {
        given:
        def access = AgileAccess.of(ADMINISTRATOR, [], [], PermissionMatrix.DEFAULT)

        when:
        access.require(REVIEW_ASSESSMENT, ARCHIVE)
        access.requireAny(FUNDS, REQUEST_REPORT)
        access.requireOpen(TREASURY)
        access.requireExecutive()
        access.requireConfigure()

        then:
        noExceptionThrown()
    }

    def "the permissions handed out cannot be changed by the caller"() {
        given:
        def access = AgileAccess.of(VIEWED, [role(TEAM_OWNER)], [], PermissionMatrix.DEFAULT)

        when:
        access.permissions(LEDGER).add(CONFIGURE)

        then:
        thrown(UnsupportedOperationException)
        !access.allows(CONFIGURE, LEDGER)
    }

    private static RoleAssignment role(AgileRole role, String pillar = null, Long departmentId = null,
                                       Long productId = null) {
        new RoleAssignment(null, ANNA, role, pillar, departmentId, productId, null)
    }
}
