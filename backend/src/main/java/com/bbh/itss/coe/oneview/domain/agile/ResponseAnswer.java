package com.bbh.itss.coe.oneview.domain.agile;

public record ResponseAnswer(long questionId, Integer level) {

    public static ResponseAnswer dontKnow(long questionId) {
        return new ResponseAnswer(questionId, null);
    }

    public boolean known() {
        return level != null;
    }
}
