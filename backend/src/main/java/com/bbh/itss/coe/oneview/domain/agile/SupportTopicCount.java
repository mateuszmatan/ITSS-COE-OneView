package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;

public record SupportTopicCount(String name, int count, double share, List<String> texts) {

    public SupportTopicCount {
        texts = List.copyOf(texts);
    }
}
