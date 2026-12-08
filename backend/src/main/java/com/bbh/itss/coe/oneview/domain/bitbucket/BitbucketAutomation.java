package com.bbh.itss.coe.oneview.domain.bitbucket;

import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.time.Instant;

import static com.bbh.itss.coe.oneview.domain.shared.Versions.requireReadAt;
import static java.util.Objects.requireNonNull;

public record BitbucketAutomation(GenericUserAccount account, long version, Instant updatedAt) {

    public static final BitbucketAutomation NOT_SET = new BitbucketAutomation(GenericUserAccount.NONE, 0, null);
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
