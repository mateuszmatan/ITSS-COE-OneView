package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;

import static org.apache.commons.collections4.ListUtils.emptyIfNull;

public record ScoredResponse(Integer satisfaction, String supportNeeds, List<ResponseAnswer> answers,
                             List<ResponseComment> comments) {

    public ScoredResponse {
        answers = List.copyOf(emptyIfNull(answers));
        comments = List.copyOf(emptyIfNull(comments));
    }
}
