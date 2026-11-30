package com.bbh.itss.coe.oneview.domain.bitbucket;

import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.time.Instant;

import static com.bbh.itss.coe.oneview.domain.shared.Versions.requireReadAt;
import static java.util.Objects.requireNonNull;

/**
 * How OneView reads Bitbucket by itself: as a generic user with read access to the repositories, whose secret it
 * fetches from OIS for every request. Stored with the version it was read at. Without it, OneView reads no
 * repository and Self-service does not offer to fill in a service from its sources.
 */
public record BitbucketAutomation(GenericUserAccount account, long version, Instant updatedAt) {

    public static final BitbucketAutomation NOT_SET = new BitbucketAutomation(GenericUserAccount.NONE, 0, null);
    /** Where an administrator sets the account up, as the pages of OneView name it. */
    public static final String ADMIN_PAGE = "Bitbucket automation";

    public BitbucketAutomation {
        requireNonNull(account, "account");
    }

    public BitbucketAutomation change(Long expectedVersion, GenericUserAccount changed) {
        requireReadAt(expectedVersion, version);
        ValidationProblems problems = new ValidationProblems();
        changed.validate(problems);
        problems.throwIfAny();
        return new BitbucketAutomation(changed.changedFrom(account), version, updatedAt);
    }
}
