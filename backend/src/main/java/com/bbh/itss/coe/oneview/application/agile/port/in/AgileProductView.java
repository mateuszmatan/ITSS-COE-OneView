package com.bbh.itss.coe.oneview.application.agile.port.in;

import com.bbh.itss.coe.oneview.domain.agile.AgilePermission;
import com.bbh.itss.coe.oneview.domain.agile.AgileSettings;
import com.bbh.itss.coe.oneview.domain.agile.Participant;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record AgileProductView(AgileApplicationView product, AssessmentView current, List<AssessmentView> history,
                               LocalDate nextAssessmentDueOn, AgileSettings settings, Participant myInvitation,
                               Set<AgilePermission> permissions) {

    public AgileProductView {
        history = List.copyOf(history);
    }
}
