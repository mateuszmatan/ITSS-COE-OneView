package com.bbh.itss.coe.oneview.domain.discovery;

import static java.util.Objects.requireNonNull;

/** The sources OneView read from a repository, with the branch they were read from. */
public record RepositorySources(String branch, RepoFileTree files) {

    public RepositorySources {
        requireNonNull(files, "files");
    }
}
