package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;

public record SupportTopic(String name, List<String> keywords) {

    public SupportTopic {
        keywords = List.copyOf(keywords);
    }
}
