package com.bbh.itss.coe.oneview.domain.agile;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.time.Instant;
import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.shared.Failures.staleVersion;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record AgileProfile(long productId, boolean enabled, String teamName, AgileFramework framework, String coach,
                           String coachEmail, Long version, Instant updatedAt) {

    public static final int MAX_NAME = 200;

    public AgileProfile {
        teamName = trimToNull(teamName);
        coach = trimToNull(coach);
        coachEmail = trimToNull(coachEmail);
    }

    public static AgileProfile none(long productId) {
        return new AgileProfile(productId, false, null, null, null, null, null, null);
    }

    public AgileProfile change(Long expectedVersion, AgileProfile changed) {
        if (!Objects.equals(expectedVersion, version)) {
            throw staleVersion();
        }
        AgileProfile next = new AgileProfile(productId, changed.enabled(), changed.teamName(), changed.framework(),
                changed.coach(), changed.coachEmail(), version, updatedAt);
        ValidationProblems problems = new ValidationProblems()
                .fits("teamName", next.teamName(), MAX_NAME)
                .fits("coach", next.coach(), MAX_NAME);
        EmailAddress.check(problems, "coachEmail", next.coachEmail());
        problems.throwIfAny();
        return next;
    }

    public boolean setUp() {
        return version != null;
    }
}
