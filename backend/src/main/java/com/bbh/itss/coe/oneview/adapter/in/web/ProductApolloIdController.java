package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord;
import com.bbh.itss.coe.oneview.application.catalog.port.in.AssignApolloIdUseCase;
import com.bbh.itss.coe.oneview.application.catalog.port.in.ProductsUseCase;
import com.bbh.itss.coe.oneview.domain.catalog.Product;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductApolloIdController {

    private final ProductsUseCase products;
    private final AssignApolloIdUseCase apolloIds;
    private final ActionRecorder actions;

    @PutMapping("/{productId}/apollo-id")
    public ApolloIdResponse assign(@PathVariable long productId, @RequestBody ApolloIdRequest request) {
        Product current = products.get(productId);
        return actions.record(ActionRecord.of("UPDATE_APOLLO_ID", "PRODUCT", current.name(), current.departmentId())
                        .withProductId(productId),
                () -> ApolloIdResponse.of(apolloIds.assignApolloId(productId, request.apolloId())),
                (action, saved) -> action.done(saved.apolloId() == null ? "Removed the Apollo ID"
                        : "Set the Apollo ID to " + saved.apolloId()));
    }

    public record ApolloIdRequest(String apolloId) {
    }

    public record ApolloIdResponse(long productId, String apolloId) {

        static ApolloIdResponse of(Product product) {
            return new ApolloIdResponse(product.id(), product.apolloId());
        }
    }
}
