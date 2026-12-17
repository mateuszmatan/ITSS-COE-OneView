package com.bbh.itss.coe.oneview.domain.agile;

import java.time.Instant;
import java.time.LocalDate;

public record Participant(Long id, long assessmentId, String email, String name, String token, Instant invitedAt,
                          LocalDate completedOn, int reminders, Instant remindedAt) {

    public static final String ALREADY_SUBMITTED = "This questionnaire was already submitted.";
    public static final String HAS_RESPONDED = "A person who has responded stays a participant of the assessment.";

    public Participant {
        email = EmailAddress.normalised(email);
    }

    public static Participant invite(long assessmentId, Invitee invitee, String token, Instant now) {
        return new Participant(null, assessmentId, invitee.email(), invitee.name(), token, now, null, 0, null);
    }

    public boolean completed() {
        return completedOn != null;
    }

    public boolean invites(String address) {
        return EmailAddress.same(email, address == null ? null : address.trim());
    }

    public Participant reminded(Instant now) {
        return new Participant(id, assessmentId, email, name, token, invitedAt, completedOn, reminders + 1, now);
    }
}
