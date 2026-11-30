package com.bbh.itss.coe.oneview.domain.jenkins;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.time.Instant;

import static com.bbh.itss.coe.oneview.domain.shared.Versions.requireReadAt;
import static java.util.Objects.requireNonNull;

/** The stored settings of the Jenkins automation with the version they were read at. */
public record JenkinsAutomation(JenkinsAutomationSettings settings, long version, Instant updatedAt) {

    public static final JenkinsAutomation NOT_SET = new JenkinsAutomation(JenkinsAutomationSettings.NONE, 0, null);

    public JenkinsAutomation {
        requireNonNull(settings, "settings");
    }

    public JenkinsAutomation change(Long expectedVersion, JenkinsAutomationSettings changed) {
        requireReadAt(expectedVersion, version);
        ValidationProblems problems = new ValidationProblems();
        changed.validate(problems);
        problems.throwIfAny();
        return new JenkinsAutomation(changed.withAccount(changed.account().changedFrom(settings.account())), version,
                updatedAt);
    }
}
