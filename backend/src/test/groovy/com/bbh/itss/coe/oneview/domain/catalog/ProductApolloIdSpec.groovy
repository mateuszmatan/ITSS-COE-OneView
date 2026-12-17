package com.bbh.itss.coe.oneview.domain.catalog

import com.bbh.itss.coe.oneview.domain.catalog.ProductDirectory.ProductIdentity
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException.FieldProblem
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.support.CatalogFixtures.details
import static com.bbh.itss.coe.oneview.support.Fixtures.directory
import static com.bbh.itss.coe.oneview.support.Fixtures.product

class ProductApolloIdSpec extends Specification {

    def "the Apollo ID of a product is set, changed and removed without touching anything else"() {
        given:
        def product = product(id: 5, version: 3, services: [[name: 'gui', id: 10]])

        when:
        product.assignApolloId(' APM-0042 ', directory())

        then:
        product.apolloId() == 'APM-0042'
        product.details() == details(apolloId: 'APM-0042')
        product.version() == 3
        product.services()*.name() == ['gui']

        when:
        product.assignApolloId(given, directory())

        then:
        product.apolloId() == null
        product.details() == details()

        where:
        given << [null, '  ']
    }

    def "a product without business service takes an Apollo ID as well"() {
        given:
        def product = product(id: 5, departmentId: null)

        when:
        product.assignApolloId('APM-0042', directory())

        then:
        product.apolloId() == 'APM-0042'
        product.departmentId() == null
    }

    def "an Apollo ID that is #problem is refused against its field and the product keeps the one it has"() {
        given:
        def product = product(id: 5, apolloId: 'APM-1')

        when:
        product.assignApolloId(apolloId, directory())

        then:
        def e = thrown(InvalidRequestException)
        e.problems() == problems
        product.apolloId() == 'APM-1'

        where:
        problem               | apolloId    || problems
        'written with spaces' | 'APM 0042'  || [new FieldProblem('apolloId', ProductDetails.APOLLO_ID_RULE)]
        'starting with a dot' | '.APM'      || [new FieldProblem('apolloId', ProductDetails.APOLLO_ID_RULE)]
        'too long'            | 'A' * 101   || [new FieldProblem('apolloId', 'is too long: it may take at most 100 bytes')]
    }

    def "an Apollo ID belongs to one product only, whatever its case, and a product may keep its own"() {
        given:
        def taken = directory(byApolloId: ['apm-0042': new ProductIdentity(8L, 'Payments Hub'),
                                           'APM-0005': new ProductIdentity(5L, 'CertScanner')])
        def product = product(id: 5, apolloId: 'APM-0005')

        when:
        product.assignApolloId('apm-0042', taken)

        then:
        def e = thrown(IllegalStateException)
        e.message == 'Apollo ID apm-0042 is already used by Payments Hub'
        product.apolloId() == 'APM-0005'

        when:
        product.assignApolloId('APM-0005', taken)

        then:
        product.apolloId() == 'APM-0005'
    }
}
