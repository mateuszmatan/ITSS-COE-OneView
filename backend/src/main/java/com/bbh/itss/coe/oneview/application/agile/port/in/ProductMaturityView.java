package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgilePermission;
import com.bbh.itss.coe.oneview.domain.agile.ProductStanding;

import java.util.Set;

public record ProductMaturityView(long productId, String name, String code, String apolloId, String teamName,
                                  ProductStanding standing, Set<AgilePermission> permissions) {
}
