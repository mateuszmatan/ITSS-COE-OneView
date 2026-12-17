package com.bbh.itss.coe.oneview.application.catalog.port.in;

import com.bbh.itss.coe.oneview.domain.catalog.Product;

public interface AssignApolloIdUseCase {

    Product assignApolloId(long productId, String apolloId);
}
