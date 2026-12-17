package com.bbh.itss.coe.oneview.domain.agile;

import java.util.List;

public record AnonymousResponse(long id, long assessmentId, List<String> roles, String organization,
                                Agreement teamResults, Agreement organizationResults, Agreement shareDetails,
                                String contact, int satisfaction, String supportNeeds, List<ResponseAnswer> answers,
                                List<ResponseComment> comments) {

    public AnonymousResponse {
        roles = List.copyOf(roles);
        answers = List.copyOf(answers);
        comments = List.copyOf(comments);
    }

    public ScoredResponse scored() {
        return new ScoredResponse(satisfaction, supportNeeds, answers, comments);
    }
}
