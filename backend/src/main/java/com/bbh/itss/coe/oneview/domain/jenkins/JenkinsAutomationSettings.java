package com.bbh.itss.coe.oneview.domain.jenkins;

import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.Builder;
import lombok.With;

import static com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobSpec.DEFAULT_POLL_SCHEDULE;
import static com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobSpec.SCHEDULE_PATTERN;
import static com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobSpec.SCHEDULE_RULE;
import static java.util.Objects.requireNonNullElse;
import static org.apache.commons.lang3.StringUtils.defaultIfBlank;
import static org.apache.commons.lang3.StringUtils.trimToNull;

/**
 * How OneView creates Jenkins jobs by itself: as a generic user whose secret it fetches from OIS for every request,
 * with the schedule on which a job it creates looks for changes and the Git repository of the DevSecOps library for
 * a Multibranch Pipeline job. Without the account of the generic user, OneView creates nothing in Jenkins and its
 * users create their Jenkins jobs themselves.
 */
@Builder(toBuilder = true)
public record JenkinsAutomationSettings(@With GenericUserAccount account, String pollSchedule,
                                        String libraryRepositoryUrl, String libraryVersion,
                                        String libraryCredentialsId) {

    public static final JenkinsAutomationSettings NONE = builder().build();
    public static final String DEFAULT_LIBRARY_VERSION = "main";
    /** Where an administrator sets the automation up, as the pages of OneView name it. */
    public static final String ADMIN_PAGE = "Jenkins automation";

    public JenkinsAutomationSettings {
        account = requireNonNullElse(account, GenericUserAccount.NONE);
        pollSchedule = defaultIfBlank(pollSchedule, DEFAULT_POLL_SCHEDULE).trim();
        libraryRepositoryUrl = trimToNull(libraryRepositoryUrl);
        libraryVersion = defaultIfBlank(libraryVersion, DEFAULT_LIBRARY_VERSION).trim();
        libraryCredentialsId = trimToNull(libraryCredentialsId);
    }

    public void validate(ValidationProblems problems) {
        account.validate(problems);
        problems.fits("libraryRepositoryUrl", libraryRepositoryUrl, 1000).fits("libraryVersion", libraryVersion, 200)
                .fits("libraryCredentialsId", libraryCredentialsId, 200);
        if (!pollSchedule.matches(SCHEDULE_PATTERN)) {
            problems.add("pollSchedule", SCHEDULE_RULE);
        }
    }

    /** The library a Multibranch Pipeline job carries itself, when its repository is set. */
    public FolderLibrary library(String name) {
        return libraryRepositoryUrl == null ? null
                : new FolderLibrary(name, libraryRepositoryUrl, libraryVersion, libraryCredentialsId);
    }
}
