package com.bbh.itss.coe.oneview.application.catalog

import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.domain.catalog.Product
import com.bbh.itss.coe.oneview.domain.catalog.ProductDirectory.ProductIdentity
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.support.Fixtures.product

class ApolloIdServiceSpec extends Specification {

    ProductRepositoryPort products = Mock()
    def service = new ApolloIdService(products)

    def "the Apollo ID is saved on the product and nothing else changes"() {
        given:
        def stored = product(id: 5, version: 3, services: [[name: 'gui', id: 10]])
        Product saved = null

        when:
        def result = service.assignApolloId(5L, ' APM-0042 ')

        then:
        1 * products.load(5L) >> Optional.of(stored)
        1 * products.findProductByApolloId('APM-0042') >> Optional.empty()
        1 * products.save(_) >> { Product product -> saved = product; product }
        0 * products._
        result.is(saved)
        saved.apolloId() == 'APM-0042'
        saved.id() == 5L
        saved.version() == 3
        saved.services()*.name() == ['gui']
    }

    def "an empty Apollo ID removes the mapping without asking who else has one"() {
        given:
        def stored = product(id: 5, apolloId: 'APM-0042')

        when:
        def result = service.assignApolloId(5L, given)

        then:
        1 * products.load(5L) >> Optional.of(stored)
        1 * products.save({ Product product -> product.apolloId() == null }) >> { Product product -> product }
        0 * products._
        result.apolloId() == null

        where:
        given << [null, '', '   ']
    }

    def "an Apollo ID of another product is refused and nothing is saved"() {
        when:
        service.assignApolloId(5L, 'APM-0042')

        then:
        1 * products.load(5L) >> Optional.of(product(id: 5))
        1 * products.findProductByApolloId('APM-0042') >> Optional.of(new ProductIdentity(8L, 'Payments Hub'))
        0 * products.save(_)
        def e = thrown(IllegalStateException)
        e.message == 'Apollo ID APM-0042 is already used by Payments Hub'
    }

    def "a product keeps the Apollo ID it already has"() {
        when:
        def result = service.assignApolloId(5L, 'APM-0042')

        then:
        1 * products.load(5L) >> Optional.of(product(id: 5, apolloId: 'APM-0042'))
        1 * products.findProductByApolloId('APM-0042') >> Optional.of(new ProductIdentity(5L, 'CertScanner'))
        1 * products.save(_) >> { Product product -> product }
        result.apolloId() == 'APM-0042'
    }

    def "an Apollo ID that breaks the pattern is refused before the database is asked"() {
        when:
        service.assignApolloId(5L, 'APM 0042')

        then:
        1 * products.load(5L) >> Optional.of(product(id: 5))
        0 * products._
        def e = thrown(InvalidRequestException)
        e.problems()*.field() == ['apolloId']
    }

    def "an unknown product is not found"() {
        when:
        service.assignApolloId(99L, 'APM-0042')

        then:
        1 * products.load(99L) >> Optional.empty()
        0 * products._
        def e = thrown(NoSuchElementException)
        e.message == 'Product 99 does not exist'
    }
}
