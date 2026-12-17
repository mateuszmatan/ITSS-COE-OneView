package com.bbh.itss.coe.oneview.application.catalog;

import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.catalog.port.in.AssignApolloIdUseCase;
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort;
import com.bbh.itss.coe.oneview.domain.catalog.Product;
import lombok.RequiredArgsConstructor;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;

@UseCase
@RequiredArgsConstructor
public class ApolloIdService implements AssignApolloIdUseCase {

    private final ProductRepositoryPort products;

    @Override
    public Product assignApolloId(long productId, String apolloId) {
        Product product = products.load(productId).orElseThrow(() -> notFound("Product", productId));
        product.assignApolloId(apolloId, products);
        return products.save(product);
    }
}
