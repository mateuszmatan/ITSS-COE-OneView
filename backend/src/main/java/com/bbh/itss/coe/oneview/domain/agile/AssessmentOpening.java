package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.time.LocalDate;

import static org.apache.commons.lang3.StringUtils.trimToNull;

public record AssessmentOpening(LocalDate dueOn, String ownerEmail, String invitationText) {

    public static final String DUE_IN_THE_PAST = "must be today or later";

    public AssessmentOpening {
        ownerEmail = EmailAddress.normalised(ownerEmail);
        invitationText = trimToNull(invitationText);
    }

    public ValidationProblems check(ValidationProblems problems, LocalDate today) {
        if (dueOn != null && dueOn.isBefore(today)) {
            problems.add("dueOn", DUE_IN_THE_PAST);
        }
        EmailAddress.check(problems, "ownerEmail", ownerEmail);
        return problems.fits("invitationText", invitationText, MaturityAssessment.MAX_INVITATION_TEXT);
    }
}
