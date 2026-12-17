package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import java.time.Instant
import java.time.LocalDate

import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.ASSESSMENT_REQUEST
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.INVITATION
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.REMINDER
import static com.bbh.itss.coe.oneview.domain.agile.NotificationKind.THRESHOLD_REACHED

class AssessmentMessagesSpec extends Specification {

    static final String LINK = 'https://oneview.bbh.com/agile/questionnaire/abc'
    static final LocalDate DUE = LocalDate.parse('2027-01-05')

    def "the team of a message is the team name and else the product name"() {
        expect:
        AssessmentMessages.team('Falcons', 'Fund Accounting') == 'Falcons'
        AssessmentMessages.team(null, 'Fund Accounting') == 'Fund Accounting'
    }

    def "days are written as in the assessment form"() {
        expect:
        AssessmentMessages.day(DUE) == '05 Jan 2027'
        AssessmentMessages.day(LocalDate.parse('2026-12-31')) == '31 Dec 2026'
    }

    def "an invitation carries the message, the personal link and the due day"() {
        when:
        def message = AssessmentMessages.invitation('Falcons', 'Hi,\n\nPlease take part.', LINK, DUE,
                'anna.kowalska@bbh.com')

        then:
        message == new NotificationMessage(INVITATION, ['anna.kowalska@bbh.com'], [],
                'Invitation: Agile maturity self-assessment - Falcons',
                'Hi,\n\nPlease take part.\n\nYour personal survey link:\n' + LINK +
                        '\n\nPlease complete the survey by 05 Jan 2027.',
                'Hi,\n\nPlease take part.\n\nYour personal survey link:\n' +
                        '[personal link, sent only to the participant]\n\nPlease complete the survey by 05 Jan 2027.')
    }

    def "the stored text of an invitation and of a reminder never holds the personal link, the delivered text does"() {
        given:
        def invitation = AssessmentMessages.invitation('Falcons', 'Please take part.', LINK, DUE, 'a@bbh.com')
        def reminder = AssessmentMessages.reminder('Falcons', DUE, LINK, 'a@bbh.com')

        expect:
        [invitation, reminder].every { it.text().contains(LINK) && !it.storedText().contains(LINK) }
        [invitation, reminder].every { it.storedText().contains(AssessmentMessages.PERSONAL_LINK) }
        AssessmentMessages.PERSONAL_LINK == '[personal link, sent only to the participant]'
        AgileNotification.of(7L, 4L, invitation, [], DeliveryReceipt.pending(), Instant.EPOCH, null).body() ==
                invitation.storedText()
    }

    def "any other message is stored as it is delivered"() {
        given:
        def message = new NotificationMessage(REMINDER, ['a@bbh.com'], [], 'Reminder', 'Please respond.')

        expect:
        message.storedText() == 'Please respond.'
    }

    def "an invitation without a due day does not mention one"() {
        expect:
        AssessmentMessages.invitation('Falcons', 'Please take part.', LINK, null, 'anna.kowalska@bbh.com').text() ==
                'Please take part.\n\nYour personal survey link:\n' + LINK
    }

    def "a reminder names the team, the due day and the personal link"() {
        expect:
        AssessmentMessages.reminder('Falcons', DUE, LINK, 'anna.kowalska@bbh.com') ==
                new NotificationMessage(REMINDER, ['anna.kowalska@bbh.com'], [],
                        'Reminder: Agile maturity self-assessment - Falcons',
                        "Hi,\n\nThis is a friendly reminder to complete the Agile maturity self-assessment for team " +
                                "Falcons by 05 Jan 2027. It's anonymous and your input really matters.\n\n" +
                                'Your personal survey link:\n' + LINK,
                        "Hi,\n\nThis is a friendly reminder to complete the Agile maturity self-assessment for team " +
                                "Falcons by 05 Jan 2027. It's anonymous and your input really matters.\n\n" +
                                'Your personal survey link:\n[personal link, sent only to the participant]')
        AssessmentMessages.reminder('Falcons', null, LINK, 'anna.kowalska@bbh.com').text().contains(
                'for team Falcons. It\'s anonymous')
    }

    def "the owner hears when the threshold is reached"() {
        expect:
        AssessmentMessages.thresholdReached('Falcons', new Participation(9, 7), 70, 'owner@bbh.com') ==
                new NotificationMessage(THRESHOLD_REACHED, ['owner@bbh.com'], [],
                        'Falcons: 78% of invited people completed the Agile maturity survey',
                        'Good news! 7 of 9 invited people (78%) completed the survey - the required 70% threshold ' +
                                'has been reached.\n\nOpen the product in Agile COE and choose "Request report" to ' +
                                'send the results to the agile coaches.')
    }

    def "a request names who asked, the team and the note"() {
        when:
        def message = AssessmentMessages.request('Falcons', 'Fund Accounting', 'Anna Kowalska', 'Before the PI',
                ['owner@bbh.com', 'lead@bbh.com'])

        then:
        message == new NotificationMessage(ASSESSMENT_REQUEST, ['owner@bbh.com', 'lead@bbh.com'], [],
                'Assessment request: Agile maturity self-assessment - Falcons',
                'Hi,\n\nAnna Kowalska requested an Agile maturity self-assessment of Fund Accounting (team Falcons).' +
                        '\n\nNote: Before the PI\n\nOpen the product in Agile COE and choose "Start assessment" to ' +
                        'invite the team.')
    }

    def "a request for a product without a team name and without a note stays short"() {
        expect:
        AssessmentMessages.request('Fund Accounting', 'Fund Accounting', 'anna@bbh.com', null, ['owner@bbh.com'])
                .text() == 'Hi,\n\nanna@bbh.com requested an Agile maturity self-assessment of Fund Accounting.\n\n' +
                'Open the product in Agile COE and choose "Start assessment" to invite the team.'
    }

    def "the texts use plain characters only"() {
        given:
        def messages = [
                AssessmentMessages.invitation('Falcons', 'Hi', LINK, DUE, 'a@bbh.com'),
                AssessmentMessages.reminder('Falcons', DUE, LINK, 'a@bbh.com'),
                AssessmentMessages.thresholdReached('Falcons', new Participation(3, 3), 70, 'a@bbh.com'),
                AssessmentMessages.request('Falcons', 'Fund Accounting', 'a@bbh.com', 'Note', ['a@bbh.com'])]

        expect:
        messages.every { (it.subject() + it.text()).chars().allMatch { c -> c < 128 } }
    }

    def "a stored notification keeps the message, the receipt and who caused it"() {
        given:
        def now = Instant.parse('2026-12-16T10:00:00Z')
        def message = new NotificationMessage(REMINDER, ['anna@bbh.com', 'jan@bbh.com'], ['coach@bbh.com'],
                'Reminder', 'Please respond.')

        when:
        def stored = AgileNotification.of(7L, 4L, message, [DocumentKind.XLSX], DeliveryReceipt.recorded(), now,
                ' Owner@BBH.com ')

        then:
        stored == new AgileNotification(null, 7L, 4L, REMINDER, 'anna@bbh.com; jan@bbh.com', 'coach@bbh.com',
                'Reminder', 'Please respond.', [DocumentKind.XLSX], Delivery.RECORDED,
                'Recorded, not sent: no delivery address is configured for Agile COE.', now, 'owner@bbh.com')
    }

    def "a notification nobody caused has no author and no copies"() {
        when:
        def stored = AgileNotification.of(7L, 4L, AssessmentMessages.thresholdReached('Falcons',
                new Participation(3, 3), 70, 'owner@bbh.com'), null, DeliveryReceipt.sent(), Instant.EPOCH, null)

        then:
        stored.createdBy() == null
        stored.copyTo() == null
        stored.attachments() == []
        stored.delivery() == Delivery.SENT
        stored.deliveryDetail() == null
    }

    def "long recipient lists, subjects and delivery details are cut to their columns"() {
        given:
        def many = (1..200).collect { "person.number.$it@bbh.com".toString() }
        def message = new NotificationMessage(INVITATION, many, many, 's' * 600, 'Body')

        when:
        def stored = AgileNotification.of(7L, 4L, message, [], DeliveryReceipt.failed('f' * 1200), Instant.EPOCH,
                null)

        then:
        stored.recipient().length() in 1990..2000
        stored.recipient().startsWith('person.number.1@bbh.com; person.number.2@bbh.com; ')
        stored.recipient().endsWith('...')
        stored.copyTo() == stored.recipient()
        stored.subject().length() == 500
        stored.deliveryDetail().length() == 1000
        stored.body() == 'Body'
    }
}
