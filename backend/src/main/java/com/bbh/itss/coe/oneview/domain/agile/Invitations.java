package com.bbh.itss.coe.oneview.domain.agile;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public record Invitations(List<Invitee> added, List<String> alreadyInvited) {

    public Invitations {
        added = List.copyOf(added);
        alreadyInvited = List.copyOf(alreadyInvited);
    }

    public static Invitations of(Collection<Participant> participants, List<Invitee> invitees) {
        Set<String> invited = new HashSet<>(participants.stream().map(Participant::email).toList());
        List<Invitee> added = new ArrayList<>();
        Set<String> skipped = new LinkedHashSet<>();
        invitees.forEach(invitee -> {
            if (invited.add(invitee.email())) {
                added.add(invitee);
            } else {
                skipped.add(invitee.email());
            }
        });
        return new Invitations(added, List.copyOf(skipped));
    }
}
