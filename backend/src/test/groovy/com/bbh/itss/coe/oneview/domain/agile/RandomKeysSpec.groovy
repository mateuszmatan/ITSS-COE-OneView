package com.bbh.itss.coe.oneview.domain.agile

import spock.lang.Specification

import java.security.SecureRandom
import java.util.random.RandomGenerator

class RandomKeysSpec extends Specification {

    def "a token is 32 random bytes written as 43 url-safe characters"() {
        given:
        def random = new SecureRandom()

        when:
        def tokens = (1..200).collect { RandomKeys.token(random) }

        then:
        tokens.every { it ==~ RandomKeys.TOKEN_PATTERN }
        tokens.every { Base64.urlDecoder.decode(it).length == RandomKeys.TOKEN_BYTES }
        tokens.unique(false).size() == 200
    }

    def "a token takes every byte the generator gives"() {
        given:
        RandomGenerator random = Mock()

        when:
        def token = RandomKeys.token(random)

        then:
        1 * random.nextBytes({ byte[] bytes -> bytes.length == 32 }) >> { byte[] bytes -> Arrays.fill(bytes, (byte) -1) }
        token == '_' * 42 + '8'
    }

    def "a response id is a positive random number"() {
        given:
        RandomGenerator random = Mock()

        when:
        def id = RandomKeys.responseId(random)

        then:
        1 * random.nextLong(1L, Long.MAX_VALUE) >> 4_611_686_018_427_387_904L
        id == 4_611_686_018_427_387_904L
    }

    def "response ids of a real generator are spread over the positive numbers"() {
        given:
        def random = new SecureRandom()

        when:
        def ids = (1..200).collect { RandomKeys.responseId(random) }

        then:
        ids.every { it > 0 }
        ids.unique(false).size() == 200
    }
}
