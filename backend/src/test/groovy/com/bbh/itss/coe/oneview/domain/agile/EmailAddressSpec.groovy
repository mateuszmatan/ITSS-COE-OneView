package com.bbh.itss.coe.oneview.domain.agile

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems
import spock.lang.Specification

class EmailAddressSpec extends Specification {

    def "#address #verb an e-mail address"() {
        expect:
        EmailAddress.valid(address) == valid

        where:
        address                    || valid
        'anna.kowalska@bbh.com'    || true
        "o'neil+agile@mail.bbh.com" || true
        'ANNA@BBH.COM'             || true
        'anna@bbh'                 || false
        'anna.kowalska'            || false
        'anna @bbh.com'            || false
        'Anna <anna@bbh.com>'      || false
        'anna@bbh.com;jan@bbh.com' || false
        'a' * 313 + '@bbh.com'     || false
        ''                         || false
        null                       || false

        verb = valid ? 'is' : 'is not'
    }

    def "an address is normalised to lower case without the space around it, a blank one to none"() {
        expect:
        EmailAddress.normalised(given) == normalised

        where:
        given                || normalised
        ' Anna@BBH.com '     || 'anna@bbh.com'
        'anna@bbh.com'       || 'anna@bbh.com'
        '   '                || null
        null                 || null
    }

    def "two addresses are the same whatever their case, and no address is nobody's"() {
        expect:
        EmailAddress.same('anna@bbh.com', 'Anna@BBH.com')
        !EmailAddress.same('anna@bbh.com', 'jan@bbh.com')
        !EmailAddress.same('anna@bbh.com', null)
        !EmailAddress.same(null, null)
    }

    def "a field is checked against the rule and the 320 bytes of its column, and may stay empty"() {
        given:
        def problems = new ValidationProblems()

        when:
        EmailAddress.check(problems, 'empty', null)
        EmailAddress.check(problems, 'good', 'anna@bbh.com')
        EmailAddress.check(problems, 'wrong', 'anna')
        EmailAddress.check(problems, 'long', 'a' * 313 + '@bbh.com')

        then:
        problems.list() == [new FieldProblem('wrong', 'must be an e-mail address such as name@bbh.com'),
                            new FieldProblem('long', 'is too long: it may take at most 320 bytes')]
    }
}
