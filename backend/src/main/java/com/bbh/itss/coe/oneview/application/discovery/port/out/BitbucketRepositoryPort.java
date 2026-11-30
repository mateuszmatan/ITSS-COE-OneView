package com.bbh.itss.coe.oneview.application.discovery.port.out;

import com.bbh.itss.coe.oneview.domain.automation.GenericLogin;
import com.bbh.itss.coe.oneview.domain.discovery.RepositorySources;

public interface BitbucketRepositoryPort {

    /**
     * Lists the files of the branch, or of the default branch of the repository without one, and reads the contents
     * of those that tell its stack and its pipeline, as the login. Changes nothing. Fails with the reason when the
     * repository cannot be read, and never guesses.
     */
    RepositorySources readSources(String repositoryUrl, String branch, GenericLogin login);
}
