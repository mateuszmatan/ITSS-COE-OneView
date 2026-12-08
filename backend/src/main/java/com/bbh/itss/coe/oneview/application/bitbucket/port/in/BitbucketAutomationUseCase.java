package com.bbh.itss.coe.oneview.application.bitbucket.port.in;

import com.bbh.itss.coe.oneview.application.automation.ConnectionCheck;
import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation;

public interface BitbucketAutomationUseCase {

    BitbucketAutomation current();

    BitbucketAutomation update(Long expectedVersion, GenericUserAccount account);

    ConnectionCheck check(String repositoryUrl);
}
