package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

class SupportNeedsSpec extends Specification {

    static final String NONE = 'No/Not sure'

    def "the answer '#answer' asks for no support"() {
        expect:
        SupportNeeds.none(answer)
        SupportNeeds.topics(answer) == [NONE]

        where:
        answer << [null, '', '   ', '-', 'No', 'no', ' NO ', 'ok', 'No.', 'no, thanks', 'Not sure', 'not sure yet',
                   'No sure', 'None', 'none at all', 'N/A', 'n/a', 'Nothing', 'nothing really',
                   "I don't see any need for support.", 'I dont see any', '\tno\n', ' no ', '﻿-']
    }

    def "the answer '#answer' asks for support"() {
        expect:
        !SupportNeeds.none(answer)

        where:
        answer << ['Refinements', 'Notes for stories', 'nobody explains the vision', 'northern team integration',
                   'nonexistent roadmap', '- more testing', 'I do not see the roadmap', 'yes']
    }

    def "the answer '#answer' is about #topics"() {
        expect:
        SupportNeeds.topics(answer) == topics

        where:
        answer                                                             || topics
        'Refinements'                                                      || ['Requirements gathering and refinement']
        'Missing requirements in stories. Better understanding business logic from BA side' || ['Requirements gathering and refinement', 'Knowledge sharing (product)']
        'Testing Business requirements gathering'                          || ['Requirements gathering and refinement', 'Testing']
        'manual testing'                                                   || ['Testing']
        'more QA people'                                                   || ['Testing']
        'more QA'                                                          || ['Testing']
        'QA'                                                               || [NONE]
        'our QAs'                                                          || ['Other']
        'Team Building for Employees and Consultants'                      || ['Team building/integration']
        'i would like to learn more about agile way of working'           || ['Agile knowledge']
        'long term planning, business'                                     || ['Product ownership & planning']
        'Management, prioritization, product ownership'                    || ['Product ownership & planning']
        'a stable env'                                                     || ['Data quality / environment']
        'events'                                                           || ['Other']
        'seven VDI machines'                                               || ['Data quality / environment']
        'Better coffee'                                                    || ['Other']
        'Agile testing of data'                                            || ['Testing', 'Agile knowledge', 'Data quality / environment']
    }

    def "an answer is trimmed as a browser trims it: spaces, tabs, line ends, no-break spaces and the byte order mark"() {
        expect:
        SupportNeeds.trimmed(answer) == trimmed

        where:
        answer                                  || trimmed
        null                                    || ''
        ''                                      || ''
        ' \t\n\r '                              || ''
        '  Refinements \n'                      || 'Refinements'
        '  long term planning　'  || 'long term planning'
        '﻿Testing  '             || 'Testing'
        'a  b'                                  || 'a  b'
        '\u0001x\u0001'                         || '\u0001x\u0001'
    }

    def "the keywords are looked for in the answer as it was given, in lower case"() {
        expect:
        SupportNeeds.topics('  More QA  ') == ['Testing']
        SupportNeeds.topics('ENVIRONMENT') == ['Data quality / environment']
        SupportNeeds.topics('Env variables') == ['Data quality / environment']
        SupportNeeds.topics('envy of others') == ['Data quality / environment']
        SupportNeeds.topics('seven others') == ['Other']
    }
}
