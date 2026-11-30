package com.bbh.itss.coe.oneview.application.bitbucket.port.in;

import com.bbh.itss.coe.oneview.application.automation.ConnectionCheck;
import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation;

public interface BitbucketAutomationUseCase {

    BitbucketAutomation current();

    BitbucketAutomation update(Long expectedVersion, GenericUserAccount account);

    /**
     * Fetches the secret of the generic user from OIS and reads the repository with it, changing nothing. A failure
     * is the result, with its reason, not an exception.
     */
    ConnectionCheck check(String repositoryUrl);
}
