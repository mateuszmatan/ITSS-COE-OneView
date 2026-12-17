package com.bbh.itss.coe.oneview.application.agile.port.in;

import java.util.List;

public record AgileModelView(List<AgileCategoryView> categories, List<String> pillars) {

    public AgileModelView {
        categories = List.copyOf(categories);
        pillars = List.copyOf(pillars);
    }
}
