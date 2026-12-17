package com.bbh.itss.coe.oneview.adapter.in.web

import com.bbh.itss.coe.oneview.adapter.in.web.ProductApolloIdController.ApolloIdRequest
import com.bbh.itss.coe.oneview.adapter.in.web.ProductApolloIdController.ApolloIdResponse
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionLogUseCase
import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord
import com.bbh.itss.coe.oneview.application.catalog.port.in.AssignApolloIdUseCase
import com.bbh.itss.coe.oneview.application.catalog.port.in.ProductsUseCase
import com.bbh.itss.coe.oneview.domain.user.UserProfile
import spock.lang.Specification
import tools.jackson.databind.json.JsonMapper

import static com.bbh.itss.coe.oneview.support.Fixtures.product

class ProductApolloIdControllerSpec extends Specification {

    static final ActionRecord ACTION = ActionRecord.of('UPDATE_APOLLO_ID', 'PRODUCT', 'CertScanner', 3L)
            .withProductId(5L)

    ProductsUseCase products = Mock()
    AssignApolloIdUseCase apolloIds = Mock()
    ActionLogUseCase actionLog = Mock()
    UserProfile user = UserProfile.defaultAdmin()
    def controller = new ProductApolloIdController(products, apolloIds,
            new ActionRecorder(actionLog, Stub(CurrentUserProvider) { getCurrentUser() >> user }))

    def "the Apollo ID is saved, answered with the product id and recorded in the action history"() {
        when:
        def response = controller.assign(5L, new ApolloIdRequest('APM-0042'))

        then:
        1 * products.get(5L) >> product(id: 5, name: 'CertScanner', departmentId: 3L)
        1 * apolloIds.assignApolloId(5L, 'APM-0042') >> product(id: 5, apolloId: 'APM-0042')
        1 * actionLog.record(ACTION.withUser(user).done('Set the Apollo ID to APM-0042'))
        response == new ApolloIdResponse(5L, 'APM-0042')
        JsonMapper.builder().build().writeValueAsString(response) == '{"productId":5,"apolloId":"APM-0042"}'
    }

    def "removing the Apollo ID is recorded as such"() {
        when:
        def response = controller.assign(5L, new ApolloIdRequest(null))

        then:
        1 * products.get(5L) >> product(id: 5, name: 'CertScanner', departmentId: 3L, apolloId: 'APM-0042')
        1 * apolloIds.assignApolloId(5L, null) >> product(id: 5)
        1 * actionLog.record(ACTION.withUser(user).done('Removed the Apollo ID'))
        response == new ApolloIdResponse(5L, null)
    }

    def "a refused Apollo ID is recorded as failed with the reason"() {
        when:
        controller.assign(5L, new ApolloIdRequest('APM-0042'))

        then:
        1 * products.get(5L) >> product(id: 5, name: 'CertScanner', departmentId: 3L)
        1 * apolloIds.assignApolloId(5L, 'APM-0042') >> {
            throw new IllegalStateException('Apollo ID APM-0042 is already used by Payments Hub')
        }
        1 * actionLog.record(ACTION.withUser(user).failed('Apollo ID APM-0042 is already used by Payments Hub'))
        thrown(IllegalStateException)
    }

    def "an unknown product is not found and nothing is recorded"() {
        when:
        controller.assign(99L, new ApolloIdRequest('APM-0042'))

        then:
        1 * products.get(99L) >> { throw new NoSuchElementException('Product 99 does not exist') }
        0 * apolloIds._
        0 * actionLog._
        thrown(NoSuchElementException)
    }
}
