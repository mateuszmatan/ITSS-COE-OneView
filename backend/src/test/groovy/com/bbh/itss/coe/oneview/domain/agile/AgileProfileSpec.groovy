package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import java.time.Instant

import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.KANBAN
import static com.bbh.itss.coe.oneview.domain.agile.AgileFramework.SCRUM
import static com.bbh.itss.coe.oneview.domain.shared.Failures.STALE_VERSION

class AgileProfileSpec extends Specification {

    static final Instant SAVED = Instant.parse('2026-11-20T10:00:00Z')

    def "a product never set up takes no part, and a profile keeps its names and the coach's e-mail trimmed"() {
        given:
        def profile = new AgileProfile(7L, true, ' Ledger Squad ', SCRUM, '  ', ' ewa.coach@bbh.com ', null, null)

        expect:
        AgileProfile.none(7L) == new AgileProfile(7L, false, null, null, null, null, null, null)
        !AgileProfile.none(7L).setUp()
        profile.teamName() == 'Ledger Squad'
        profile.coach() == null
        profile.coachEmail() == 'ewa.coach@bbh.com'
    }

    def "a profile is set up once it was saved, whether the product takes part or not"() {
        expect:
        new AgileProfile(7L, enabled, null, null, null, null, version, SAVED).setUp() == setUp

        where:
        enabled | version || setUp
        true    | null    || false
        false   | 0L      || true
        true    | 4L      || true
    }

    def "a change keeps the product, the version and the save time and takes everything else"() {
        given:
        def stored = new AgileProfile(7L, false, 'Ledger', SCRUM, null, null, 1L, SAVED)

        expect:
        stored.change(1L, new AgileProfile(99L, true, 'Ledger Squad', KANBAN, 'Ewa', 'ewa.coach@bbh.com', 99L,
                Instant.EPOCH)) ==
                new AgileProfile(7L, true, 'Ledger Squad', KANBAN, 'Ewa', 'ewa.coach@bbh.com', 1L, SAVED)
        AgileProfile.none(7L).change(null, new AgileProfile(7L, true, null, null, null, null, null, null)) ==
                new AgileProfile(7L, true, null, null, null, null, null, null)
    }

    def "names longer than 200 bytes are refused against their field"() {
        when:
        AgileProfile.none(7L).change(null, new AgileProfile(7L, true, 'T' * 201, SCRUM, 'Ł' * 101, null, null, null))

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == [new FieldProblem('teamName', 'is too long: it may take at most 200 bytes'),
                         new FieldProblem('coach', 'is too long: it may take at most 200 bytes')]
    }

    def "the coach's e-mail #email is refused"() {
        when:
        AgileProfile.none(7L).change(null, new AgileProfile(7L, true, null, null, 'Ewa', email, null, null))

        then:
        def e = thrown(InvalidRequestException)
        e.problems()*.field().unique() == ['coachEmail']
        e.problems()*.message() == messages

        where:
        email                        || messages
        'ewa.coach'                  || [EmailAddress.MESSAGE]
        'Ewa Coach <ewa@bbh.com>'    || [EmailAddress.MESSAGE]
        'e' * 313 + '@bbh.com'       || ['is too long: it may take at most 320 bytes']
    }

    def "a profile read at #based is not changed"() {
        when:
        new AgileProfile(7L, true, null, null, null, null, stored, SAVED).change(expected, AgileProfile.none(7L))

        then:
        def e = thrown(IllegalStateException)
        e.message == STALE_VERSION

        where:
        based                          | stored | expected
        'an older version'             | 3L     | 2L
        'no version once it is saved'  | 3L     | null
        'a version before it is saved' | null   | 0L
    }
}
