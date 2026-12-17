package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileSettingsSpec extends Specification {

    static final AgileSettings STORED = new AgileSettings(80, 12, 5, 21, 'coaches@bbh.com',
            'https://oneview.bbh.com', 'Please take part.', 3L)

    def "until an administrator saves them the settings are the provisional defaults"() {
        expect:
        with(AgileSettings.INITIAL) {
            participationThreshold() == 70
            validityMonths() == 6
            reminderAfterDays() == 7
            responseDays() == 14
            coachEmail() == 'agilecoreteam@bbh.com'
            portalUrl() == null
            invitationText() == AgileSettings.DEFAULT_INVITATION_TEXT
            version() == null
        }
    }

    def "the frequency of assessments is not confirmed yet"() {
        expect:
        !AgileSettings.INITIAL.validityConfirmed()
        !STORED.validityConfirmed()
    }

    def "the default invitation is the one of the assessment form, in plain characters"() {
        expect:
        AgileSettings.DEFAULT_INVITATION_TEXT.startsWith('Hi,\n\nAgile Core Team invites you to participate in the ' +
                'Agile maturity self-assessment of our team.')
        AgileSettings.DEFAULT_INVITATION_TEXT.contains("for further improvement - a great opportunity")
        AgileSettings.DEFAULT_INVITATION_TEXT.contains("The survey is anonymous. Estimated time: 60 minutes. " +
                "Please choose 'I don't know' only if you really can't choose any other option.")
        AgileSettings.DEFAULT_INVITATION_TEXT.endsWith('\n\nThank you!')
        AgileSettings.DEFAULT_INVITATION_TEXT.every { it == '\n' || (' ' <= it && it <= '~') }
    }

    def "a change takes every value, trimmed, and keeps the version it was read at"() {
        when:
        def changed = STORED.change(3L, change(participationThreshold: 75, validityMonths: 6, reminderAfterDays: 3,
                responseDays: 10, coachEmail: ' agile.coaches@bbh.com ', portalUrl: ' https://oneview.bbh.com/portal ',
                invitationText: '  Hello team,\nplease respond.  '))

        then:
        changed == new AgileSettings(75, 6, 3, 10, 'agile.coaches@bbh.com', 'https://oneview.bbh.com/portal',
                'Hello team,\nplease respond.', 3L)
        AgileSettings.INITIAL.change(null, change()).version() == null
    }

    def "the limits themselves are accepted"() {
        expect:
        with(STORED.change(3L, change(participationThreshold: 1, validityMonths: 1, reminderAfterDays: 1, responseDays: 1))) {
            [participationThreshold(), validityMonths(), reminderAfterDays(), responseDays()] == [1, 1, 1, 1]
        }
        with(STORED.change(3L, change(participationThreshold: 100, validityMonths: 60, reminderAfterDays: 90,
                responseDays: 180))) {
            [participationThreshold(), validityMonths(), reminderAfterDays(), responseDays()] == [100, 60, 90, 180]
        }
    }

    def "the coach's e-mail and the address of the portal may be removed, an empty invitation is the default one again"() {
        when:
        def changed = STORED.change(3L, change(coachEmail: ' ', portalUrl: null, invitationText: '  '))

        then:
        changed.coachEmail() == null
        changed.portalUrl() == null
        changed.invitationText() == AgileSettings.DEFAULT_INVITATION_TEXT
    }

    def "#field of #value is refused: #message"() {
        when:
        STORED.change(3L, change([(field): value]))

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == [new FieldProblem(field, message)]

        where:
        field                    | value                      || message
        'participationThreshold' | 0                          || 'must be between 1 and 100'
        'participationThreshold' | 101                        || 'must be between 1 and 100'
        'participationThreshold' | null                       || 'must be between 1 and 100'
        'validityMonths'         | 0                          || 'must be between 1 and 60'
        'validityMonths'         | 61                         || 'must be between 1 and 60'
        'reminderAfterDays'      | 91                         || 'must be between 1 and 90'
        'reminderAfterDays'      | null                       || 'must be between 1 and 90'
        'responseDays'           | -1                         || 'must be between 1 and 180'
        'responseDays'           | 181                        || 'must be between 1 and 180'
        'coachEmail'             | 'the coaches'              || EmailAddress.MESSAGE
        'portalUrl'              | 'oneview.bbh.com'          || AgileSettings.PORTAL_URL_MESSAGE
        'portalUrl'              | 'ftp://oneview.bbh.com'    || AgileSettings.PORTAL_URL_MESSAGE
        'portalUrl'              | 'https://one view.bbh.com' || AgileSettings.PORTAL_URL_MESSAGE
        'invitationText'         | 'x' * 4001                 || 'is too long: it may take at most 4000 bytes'
    }

    def "every problem of a change is reported at once, in the order of the form"() {
        when:
        STORED.change(3L, change(participationThreshold: 0, validityMonths: 99, reminderAfterDays: 0, responseDays: 0,
                coachEmail: 'x', portalUrl: 'https://' + 'p' * 1000))

        then:
        def e = thrown(InvalidRequestException)
        e.problems()*.field() == ['participationThreshold', 'validityMonths', 'reminderAfterDays', 'responseDays',
                                  'coachEmail', 'portalUrl']
    }

    def "settings read at #based are not changed"() {
        when:
        new AgileSettings(70, 6, 7, 14, null, null, null, stored).change(expected, change())

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION

        where:
        based                           | stored | expected
        'an older version'              | 3L     | 2L
        'no version once they are saved' | 3L     | null
        'a version before they are saved' | null  | 0L
    }

    def "the personal link of a questionnaire starts at the portal, whatever slashes its address ends with"() {
        expect:
        new AgileSettings(70, 6, 7, 14, null, portalUrl, null, null).questionnaireLink('t0k3n') == link

        where:
        portalUrl                       || link
        null                            || '/agile/questionnaire/t0k3n'
        'https://oneview.bbh.com'       || 'https://oneview.bbh.com/agile/questionnaire/t0k3n'
        'https://oneview.bbh.com/'      || 'https://oneview.bbh.com/agile/questionnaire/t0k3n'
        'https://bbh.com/oneview//'     || 'https://bbh.com/oneview/agile/questionnaire/t0k3n'
    }

    private static AgileSettings.Change change(Map values = [:]) {
        def all = [participationThreshold: 70, validityMonths: 6, reminderAfterDays: 7, responseDays: 14,
                   coachEmail            : 'coaches@bbh.com', portalUrl: 'https://oneview.bbh.com',
                   invitationText        : 'Please take part.'] + values
        new AgileSettings.Change(all.participationThreshold as Integer, all.validityMonths as Integer,
                all.reminderAfterDays as Integer, all.responseDays as Integer, all.coachEmail as String,
                all.portalUrl as String, all.invitationText as String)
    }
}
