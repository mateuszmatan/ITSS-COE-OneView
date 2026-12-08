package com.bbh.itss.coe.oneview.application.discovery.port.out;

import com.bbh.itss.coe.oneview.domain.automation.GenericLogin;
import com.bbh.itss.coe.oneview.domain.discovery.RepositorySources;

public interface BitbucketRepositoryPort {

    RepositorySources readSources(String repositoryUrl, String branch, GenericLogin login);
}
