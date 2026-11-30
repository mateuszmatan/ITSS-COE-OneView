package com.bbh.itss.coe.oneview.application.bitbucket.port.out;

import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation;

import java.util.Optional;

public interface BitbucketAutomationRepositoryPort {

    Optional<BitbucketAutomation> load();

    BitbucketAutomation save(BitbucketAutomation automation);
}
