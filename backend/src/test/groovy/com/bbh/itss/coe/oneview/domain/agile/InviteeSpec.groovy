package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems
import spock.lang.Specification

import java.time.Instant
import java.time.LocalDate

class InviteeSpec extends Specification {

    def problems = new ValidationProblems()

    def "a person given as #given is invited as #email with the name #name"() {
        when:
        def invitees = Invitee.parse(problems, 'participants', [new Person(given, givenName)])

        then:
        problems.list() == []
        invitees == [new Invitee(email, name)]

        where:
        given                                      | givenName      || email                    | name
        'anna.kowalska@bbh.com'                    | null           || 'anna.kowalska@bbh.com'  | null
        '  Anna.Kowalska@BBH.com  '                | null           || 'anna.kowalska@bbh.com'  | null
        'Anna Kowalska <Anna.Kowalska@bbh.com>'    | null           || 'anna.kowalska@bbh.com'  | 'Anna Kowalska'
        '"Anna Kowalska" <anna.kowalska@bbh.com>'  | null           || 'anna.kowalska@bbh.com'  | 'Anna Kowalska'
        'jan.nowak@bbh.com'                        | ' Jan Nowak '  || 'jan.nowak@bbh.com'      | 'Jan Nowak'
        "o'brien+agile@bbh.co.uk"                  | null           || "o'brien+agile@bbh.co.uk" | null
    }

    def "a list pasted into one field is split at new lines, semicolons and commas"() {
        when:
        def invitees = Invitee.parse(problems, 'participants', [
                new Person('anna.kowalska@bbh.com; Jan Nowak <jan.nowak@bbh.com>,\n\n eva.svoboda@bbh.com ;', 'Ignored'),
                new Person('piet.jansen@bbh.com', 'Piet Jansen')])

        then:
        problems.list() == []
        invitees == [new Invitee('anna.kowalska@bbh.com', null), new Invitee('jan.nowak@bbh.com', 'Jan Nowak'),
                     new Invitee('eva.svoboda@bbh.com', null), new Invitee('piet.jansen@bbh.com', 'Piet Jansen')]
    }

    def "missing and wrong addresses are named at the person they belong to"() {
        when:
        def invitees = Invitee.parse(problems, 'participants', [new Person('anna.kowalska@bbh.com', null), null,
                new Person('  ', 'Jan'), new Person('jan.nowak; eva.svoboda@bbh', null),
                new Person('piet@bbh.com', 'x' * 201)])

        then:
        problems.list() == [
                new FieldProblem('participants[1].email', Invitee.MISSING),
                new FieldProblem('participants[2].email', Invitee.MISSING),
                new FieldProblem('participants[3].email', 'jan.nowak is not an e-mail address such as name@bbh.com'),
                new FieldProblem('participants[3].email', 'eva.svoboda@bbh is not an e-mail address such as name@bbh.com'),
                new FieldProblem('participants[4].name', 'is too long: it may take at most 200 bytes')]
        invitees*.email() == ['anna.kowalska@bbh.com', 'piet@bbh.com']
    }

    def "an address longer than an e-mail address may be is refused"() {
        given:
        def address = 'a' * 320 + '@bbh.com'

        when:
        Invitee.parse(problems, 'participants', [new Person(address, null)])

        then:
        problems.list() == [new FieldProblem('participants[0].email', address + Invitee.NOT_AN_ADDRESS)]
    }

    def "no list of people is no invitee"() {
        expect:
        Invitee.parse(problems, 'participants', null) == []
        Invitee.parse(problems, 'participants', []) == []
        problems.list() == []
    }

    def "people already invited and people given twice are skipped and listed once"() {
        given:
        def invited = [participant('anna.kowalska@bbh.com'), participant('jan.nowak@bbh.com')]
        def invitees = [new Invitee('eva.svoboda@bbh.com', 'Eva'), new Invitee('Anna.Kowalska@bbh.com', null),
                        new Invitee('eva.svoboda@bbh.com', 'Eva Svoboda'), new Invitee('piet.jansen@bbh.com', null),
                        new Invitee('anna.kowalska@bbh.com', null)]

        when:
        def invitations = Invitations.of(invited, invitees)

        then:
        invitations.added() == [new Invitee('eva.svoboda@bbh.com', 'Eva'), new Invitee('piet.jansen@bbh.com', null)]
        invitations.alreadyInvited() == ['anna.kowalska@bbh.com', 'eva.svoboda@bbh.com']
    }

    def "an invited person gets the token, no answer yet and no reminder"() {
        given:
        def now = Instant.parse('2026-12-16T10:00:00Z')

        when:
        def participant = Participant.invite(4L, new Invitee('anna.kowalska@bbh.com', 'Anna'), 'token', now)

        then:
        participant == new Participant(null, 4L, 'anna.kowalska@bbh.com', 'Anna', 'token', now, null, 0, null)
        !participant.completed()
        participant.invites(' Anna.Kowalska@BBH.com ')
        !participant.invites('jan.nowak@bbh.com')
        !participant.invites(null)
    }

    def "a participant keeps the e-mail address in lower case"() {
        expect:
        participant(' Anna.Kowalska@BBH.com ').email() == 'anna.kowalska@bbh.com'
    }

    def "a reminder counts and keeps the time it was sent"() {
        given:
        def first = Instant.parse('2026-12-17T08:00:00Z')
        def second = Instant.parse('2026-12-20T08:00:00Z')

        when:
        def reminded = participant('anna.kowalska@bbh.com').reminded(first).reminded(second)

        then:
        reminded.reminders() == 2
        reminded.remindedAt() == second
        reminded.token() == 'token-anna.kowalska@bbh.com'
    }

    def "a person who answered has completed the questionnaire"() {
        expect:
        new Participant(1L, 4L, 'anna.kowalska@bbh.com', null, 'token', Instant.parse('2026-12-16T10:00:00Z'),
                LocalDate.parse('2026-12-16'), 0, null).completed()
    }

    static Participant participant(String email) {
        new Participant(1L, 4L, email, null, 'token-' + email, Instant.parse('2026-12-16T10:00:00Z'), null, 0, null)
    }
}
