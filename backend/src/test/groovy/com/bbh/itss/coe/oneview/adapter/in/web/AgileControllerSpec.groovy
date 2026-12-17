package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.in.web.AgileController.PillarRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileController.ProfileRequest
import com.bbh.itss.coe.oneview.adapter.in.web.AgileController.SettingsRequest
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionLogUseCase
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileApplicationView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileConfigurationUseCase
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileDepartmentView
import com.bbh.itss.coe.oneview.application.agile.port.in.AgileSettingsView
import com.bbh.itss.coe.oneview.domain.agile.AgileProfile
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings
import com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus
import com.bbh.itss.coe.oneview.domain.agile.Viewer
import com.bbh.itss.coe.oneview.domain.shared.AccessDeniedException
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import groovy.json.JsonSlurper
import org.springframework.mock.web.MockHttpServletRequest
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import java.time.Instant

import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.SAFE
import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.SCRUM
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.IN_PROGRESS
import static com.bbh.itss.coe.oneview.domain.agile.AssessmentStatus.NOT_STARTED
import static com.bbh.itss.coe.oneview.domain.agile.DeliveryMode.RECORD_ONLY
import static com.bbh.itss.coe.oneview.domain.agile.DeliveryMode.WEBHOOK
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileControllerSpec extends Specification {

    static final String ANNA = 'anna.kowalska@bbh.com'
    static final String NO_CONFIGURE = 'You need the permission Configure Agile COE.'
    static final Instant SAVED = Instant.parse('2026-12-15T10:00:00Z')
    static final Viewer ADMINISTRATOR = new Viewer('mateusz.matan@bbh.com', 'Mateusz Matan', true)
    static final Viewer VIEWED = new Viewer(ANNA, ANNA, false)
    static final AgileSettings STORED = new AgileSettings(80, 9, 3, 30, 'coaches@bbh.com', 'https://oneview.bbh.com',
            'Welcome.', 4L)
    static final ActionRecord SETTINGS = ActionRecord.of('UPDATE_AGILE_SETTINGS', 'AGILE_SETTINGS',
            'Agile COE settings', null)
    static final ActionRecord DEPARTMENT = ActionRecord.of('UPDATE_AGILE_DEPARTMENT', 'AGILE_DEPARTMENT', 'Custody', 3L)
    static final ActionRecord APPLICATION = ActionRecord.of('UPDATE_AGILE_APPLICATION', 'AGILE_APPLICATION', 'Ledger', 3L)
            .withProductId(1L)

    AgileConfigurationUseCase agile = Mock()
    ActionLogUseCase actionLog = Mock()
    UserProfile user = UserProfile.defaultAdmin()
    CurrentUserProvider users = Stub() {
        getCurrentUser() >> user
    }
    def request = new MockHttpServletRequest()
    def controller = new AgileController(agile, new AgileViewer(users, request), new ActionRecorder(actionLog, users))

    def "the settings never saved answer with what BBH starts with, a frequency that is not confirmed and no version"() {
        given:
        agile.settings(ADMINISTRATOR) >> new AgileSettingsView(AgileSettings.INITIAL, RECORD_ONLY)

        expect:
        json(controller.settings()) == [
                participationThreshold: 70, minimumResponses: 3, validityMonths: 6, validityConfirmed: false, reminderAfterDays: 7,
                responseDays          : 14, coachEmail: 'agilecoreteam@bbh.com', portalUrl: null,
                invitationText        : AgileSettings.DEFAULT_INVITATION_TEXT, delivery: [mode: 'RECORD_ONLY'],
                version               : null]
    }

    def "the stored settings answer for the viewed person with the way notifications are delivered"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)
        agile.settings(VIEWED) >> new AgileSettingsView(STORED, WEBHOOK)

        expect:
        json(controller.settings()) == [
                participationThreshold: 80, minimumResponses: 3, validityMonths: 9, validityConfirmed: false, reminderAfterDays: 3,
                responseDays          : 30, coachEmail: 'coaches@bbh.com', portalUrl: 'https://oneview.bbh.com',
                invitationText        : 'Welcome.', delivery: [mode: 'WEBHOOK'], version: 4]
    }

    def "a change of the settings is passed on as sent and recorded with what applies now"() {
        given:
        def change = new AgileSettings.Change(80, 9, 3, 30, 'coaches@bbh.com', 'https://oneview.bbh.com', 'Welcome.')

        when:
        def response = controller.changeSettings(new SettingsRequest(80, 9, 3, 30, 'coaches@bbh.com',
                'https://oneview.bbh.com', 'Welcome.', 3L))

        then:
        1 * agile.changeSettings(ADMINISTRATOR, 3L, change) >> new AgileSettingsView(STORED, RECORD_ONLY)
        1 * actionLog.record(SETTINGS.withUser(user).done('Saved the settings of Agile COE: a report can be requested ' +
                'from 80% participation, an assessment is valid for 9 months, a reminder is due after 3 days, ' +
                '30 days to respond'))
        response.version() == 4L
        response.delivery().mode() == RECORD_ONLY
    }

    def "a change of the settings refused because #reason is recorded as failed"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.changeSettings(new SettingsRequest(80, 9, 3, 30, null, null, null, 3L))

        then:
        1 * agile.changeSettings(VIEWED, 3L, _) >> { throw failure }
        1 * actionLog.record(SETTINGS.withUser(user).failed(failure.message))
        thrown(failure.class)

        where:
        reason                           | failure
        'the person may not configure'   | new AccessDeniedException(NO_CONFIGURE)
        'somebody else saved them first' | new IllegalStateException(STALE_VERSION)
    }

    def "the departments answer with their pillar, the number of products and the version of the pillar"() {
        given:
        agile.departments(ADMINISTRATOR) >> [new AgileDepartmentView(5L, 'AI Lab', null, 0, null),
                                             new AgileDepartmentView(3L, 'Custody', 'IT Shared Services', 2, 1L)]

        expect:
        json(controller.departments()) == [
                [departmentId: 5, name: 'AI Lab', pillar: null, productCount: 0, version: null],
                [departmentId: 3, name: 'Custody', pillar: 'IT Shared Services', productCount: 2, version: 1]]
    }

    def "the pillar #given of a department is saved and recorded as: #details"() {
        when:
        def response = controller.changeDepartment(3L, new PillarRequest(given, 1L))

        then:
        1 * agile.department(ADMINISTRATOR, 3L) >> new AgileDepartmentView(3L, 'Custody', 'Other', 2, 1L)
        1 * agile.changeDepartment(ADMINISTRATOR, 3L, 1L, given) >> new AgileDepartmentView(3L, 'Custody', saved, 2, 2L)
        1 * actionLog.record(DEPARTMENT.withUser(user).done(details))
        json(response) == [departmentId: 3, name: 'Custody', pillar: saved, productCount: 2, version: 2]

        where:
        given                  || saved                | details
        ' IT Shared Services ' || 'IT Shared Services' | 'Belongs to the pillar IT Shared Services in Agile COE'
        null                   || null                 | 'Belongs to no pillar in Agile COE'
    }

    def "a stale change of the pillar is recorded as failed"() {
        when:
        controller.changeDepartment(3L, new PillarRequest('Other', 0L))

        then:
        1 * agile.department(ADMINISTRATOR, 3L) >> new AgileDepartmentView(3L, 'Custody', null, 2, 1L)
        1 * agile.changeDepartment(ADMINISTRATOR, 3L, 0L, 'Other') >> { throw new IllegalStateException(STALE_VERSION) }
        1 * actionLog.record(DEPARTMENT.withUser(user).failed(STALE_VERSION))
        thrown(IllegalStateException)
    }

    def "the pillar of #problem is not changed and nothing is recorded"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.changeDepartment(99L, new PillarRequest('Other', null))

        then:
        1 * agile.department(VIEWED, 99L) >> { throw failure }
        0 * agile.changeDepartment(*_)
        0 * actionLog._
        thrown(failure.class)

        where:
        problem                                       | failure
        'an unknown department'                       | new NoSuchElementException('Department 99 does not exist')
        'a department a person may not configure for' | new AccessDeniedException(NO_CONFIGURE)
    }

    def "the teams answer in the shape of the page, set up or not, for the person who reads, a hidden status as null"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)
        agile.applications(VIEWED) >> [view(profile(true, 'Ledger Squad', 4L, SAVED), IN_PROGRESS),
                                       new AgileApplicationView(4L, 'ARCH', 'Archive', null, null, null, null,
                                               AgileProfile.none(4L), null)]

        expect:
        json(controller.applications()) == [
                [productId : 1, code: 'LEDGER', name: 'Ledger', apolloId: 'APM-0001', departmentId: 3,
                 departmentName: 'Custody', pillar: 'IT Shared Services', enabled: true, setUp: true,
                 teamName  : 'Ledger Squad', framework: 'SCRUM', coach: 'Ada Lovelace', coachEmail: 'ada@bbh.com',
                 status    : 'IN_PROGRESS', version: 4, updatedAt: '2026-12-15T10:00:00Z'],
                [productId : 4, code: 'ARCH', name: 'Archive', apolloId: null, departmentId: null,
                 departmentName: null, pillar: null, enabled: false, setUp: false, teamName: null, framework: null,
                 coach     : null, coachEmail: null, status: null, version: null, updatedAt: null]]
    }

    def "one team answers like its row of the list"() {
        given:
        agile.application(ADMINISTRATOR, 1L) >> view(profile(true, 'Ledger Squad', 4L, SAVED), NOT_STARTED)

        when:
        def answer = json(controller.application(1L))

        then:
        answer.keySet() == ['productId', 'code', 'name', 'apolloId', 'departmentId', 'departmentName', 'pillar',
                            'enabled', 'setUp', 'teamName', 'framework', 'coach', 'coachEmail', 'status', 'version',
                            'updatedAt'] as Set
        answer.status == 'NOT_STARTED'
        answer.setUp
    }

    def "a team that is #given is saved for the product of the path and recorded as: #details"() {
        given:
        def requested = new AgileProfile(1L, enabled, teamName, SAFE, 'Grace Hopper', 'grace@bbh.com', 4L, null)

        when:
        def response = controller.changeProfile(1L, new ProfileRequest(enabled, teamName, SAFE, 'Grace Hopper',
                'grace@bbh.com', 4L))

        then:
        1 * agile.application(ADMINISTRATOR, 1L) >> view(profile(false, null, 4L, SAVED), NOT_STARTED)
        1 * agile.changeProfile(ADMINISTRATOR, 1L, 4L, requested) >> view(profile(enabled, teamName, 5L, SAVED), NOT_STARTED)
        1 * actionLog.record(APPLICATION.withUser(user).done(details))
        response.enabled() == enabled
        response.teamName() == teamName
        response.version() == 5L

        where:
        given                         | enabled | teamName       || details
        'taking part with a team'     | true    | 'Ledger Squad' || 'Takes part in Agile COE with the team Ledger Squad'
        'taking part without a team'  | true    | null           || 'Takes part in Agile COE'
        'not taking part'             | false   | 'Ledger Squad' || 'Does not take part in Agile COE'
    }

    def "a change of a team refused to a person who may not configure is recorded as failed"() {
        given:
        request.addHeader('X-OneView-View-As', ANNA)

        when:
        controller.changeProfile(1L, new ProfileRequest(true, null, null, null, null, null))

        then:
        1 * agile.application(VIEWED, 1L) >> view(AgileProfile.none(1L), NOT_STARTED)
        1 * agile.changeProfile(VIEWED, 1L, null, _) >> { throw new AccessDeniedException(NO_CONFIGURE) }
        1 * actionLog.record(APPLICATION.withUser(user).failed(NO_CONFIGURE))
        thrown(AccessDeniedException)
    }

    def "an unknown team is not found and nothing is recorded"() {
        when:
        controller.changeProfile(99L, new ProfileRequest(true, null, null, null, null, null))

        then:
        1 * agile.application(ADMINISTRATOR, 99L) >> { throw new NoSuchElementException('Product 99 does not exist') }
        0 * agile.changeProfile(*_)
        0 * actionLog._
        thrown(NoSuchElementException)
    }

    def "the requests are read from the JSON the page sends"() {
        given:
        def mapper = JsonMapper.builder().build()

        expect:
        mapper.readValue('''{"participationThreshold": 80, "validityMonths": 9, "reminderAfterDays": 3,
            "responseDays": 30, "coachEmail": "coaches@bbh.com", "portalUrl": null, "invitationText": "Welcome.",
            "validityConfirmed": false, "delivery": {"mode": "RECORD_ONLY"}, "version": 3}''', SettingsRequest) ==
                new SettingsRequest(80, 9, 3, 30, 'coaches@bbh.com', null, 'Welcome.', 3L)
        mapper.readValue('{"pillar": "Other", "version": null}', PillarRequest) == new PillarRequest('Other', null)
        mapper.readValue('''{"enabled": true, "teamName": "Ledger Squad", "framework": "SCRUM", "coach": null,
            "coachEmail": "ada@bbh.com", "version": 4}''', ProfileRequest) ==
                new ProfileRequest(true, 'Ledger Squad', SCRUM, null, 'ada@bbh.com', 4L)
    }

    private static AgileProfile profile(boolean enabled, String teamName, Long version, Instant updatedAt) {
        new AgileProfile(1L, enabled, teamName, SCRUM, 'Ada Lovelace', 'ada@bbh.com', version, updatedAt)
    }

    private static AgileApplicationView view(AgileProfile profile, AssessmentStatus status) {
        new AgileApplicationView(1L, 'LEDGER', 'Ledger', 'APM-0001', 3L, 'Custody', 'IT Shared Services', profile, status)
    }

    private static Object json(Object response) {
        new JsonSlurper().parseText(JsonMapper.builder().build().writeValueAsString(response))
    }
}
