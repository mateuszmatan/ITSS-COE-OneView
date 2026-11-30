package com.bbh.itss.coe.oneview.adapter.out.bitbucket;

import com.bbh.itss.coe.oneview.domain.discovery.RepoFileTree;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The files and folders of a repository by their paths, with the contents of the files that were read. */
public record MapRepoFileTree(Set<String> files, Set<String> folders, Map<String, String> contents)
        implements RepoFileTree {

    public MapRepoFileTree {
        files = Set.copyOf(files);
        folders = Set.copyOf(folders);
        contents = Map.copyOf(contents);
    }

    @Override
    public boolean fileExists(String path) {
        return files.contains(path);
    }

    @Override
    public boolean directoryExists(String path) {
        return folders.contains(path);
    }

    @Override
    public List<String> listFiles(String directoryPath) {
        String prefix = directoryPath.isEmpty() || directoryPath.endsWith("/") ? directoryPath : directoryPath + "/";
        return files.stream().filter(file -> file.startsWith(prefix)).toList();
    }

    @Override
    public Optional<String> readFile(String path) {
        return Optional.ofNullable(contents.get(path));
    }
}
