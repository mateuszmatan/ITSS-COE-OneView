package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.OutgoingNotification;

import java.util.List;

public record InvitationView(int added, List<String> alreadyInvited, List<ParticipantView> participants,
                             List<OutgoingNotification> outgoing) {

    public InvitationView {
        alreadyInvited = List.copyOf(alreadyInvited);
        participants = List.copyOf(participants);
        outgoing = List.copyOf(outgoing);
    }
}
