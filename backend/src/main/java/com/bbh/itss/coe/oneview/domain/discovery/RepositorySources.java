package com.bbh.itss.coe.oneview.domain.discovery;

import static java.util.Objects.requireNonNull;

public record RepositorySources(String branch, RepoFileTree files) {

    public RepositorySources {
        requireNonNull(files, "files");
    }
}
