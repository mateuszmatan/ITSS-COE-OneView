package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.agile.Participant;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "AGL_PARTICIPANT")
@NoArgsConstructor(access = PROTECTED)
public class AgileParticipantEntity {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    private Long assessmentId;
    private String email;
    private String displayName;
    private String token;
    private Instant invitedAt;
    private LocalDate completedOn;
    private int reminders;
    private Instant remindedAt;

    static AgileParticipantEntity create() {
        return new AgileParticipantEntity();
    }

    Participant toDomain() {
        return new Participant(id, assessmentId, email, displayName, token, invitedAt, completedOn, reminders,
                remindedAt);
    }

    void apply(Participant participant) {
        assessmentId = participant.assessmentId();
        email = participant.email();
        displayName = participant.name();
        token = participant.token();
        invitedAt = participant.invitedAt();
        completedOn = participant.completedOn();
        reminders = participant.reminders();
        remindedAt = participant.remindedAt();
    }
}
