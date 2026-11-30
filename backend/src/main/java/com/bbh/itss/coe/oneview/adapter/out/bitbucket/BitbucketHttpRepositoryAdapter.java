package com.bbh.itss.coe.oneview.adapter.out.bitbucket;

import com.bbh.itss.coe.oneview.application.discovery.port.out.BitbucketRepositoryPort;
import com.bbh.itss.coe.oneview.domain.automation.GenericLogin;
import com.bbh.itss.coe.oneview.domain.bitbucket.RepositoryAddress;
import com.bbh.itss.coe.oneview.domain.discovery.RepositorySources;
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.time.Duration.ofSeconds;

/**
 * Reads the sources of a repository over the REST API of Bitbucket, as the generic user. Every request is a GET that
 * changes nothing; the secret of the login travels only in the Authorization header and is never logged. What
 * Bitbucket does not answer is a failure with its reason: nothing is ever assumed about a repository.
 */
@Component
@Slf4j
public class BitbucketHttpRepositoryAdapter implements BitbucketRepositoryPort {

    static final String NOT_A_REPOSITORY = "must be the address of the repository in Bitbucket, as the browser"
            + " shows it (https://bitbucket/projects/KEY/repos/name) or as Git clones it over http"
            + " (https://bitbucket/scm/key/name.git)";
    /** The files whose contents tell the stack of a repository and how its pipeline starts. */
    static final List<String> SOURCE_FILES = List.of("Jenkinsfile", "pom.xml", "build.gradle",
            "build.gradle.kts", "settings.gradle", "settings.gradle.kts", "gradle/wrapper/gradle-wrapper.properties",
            "package.json", "frontend/package.json", "client/package.json", "ui/package.json", "web/package.json",
            "sonar-project.properties", "pubspec.yaml", "requirements.txt", "pyproject.toml");
    private static final int PAGE_SIZE = 1000;
    private static final int MAX_PAGES = 5;
    private static final int LOCAL_DEPTH = 4;

    private final RestClient client;
    private final boolean localSources;

    public BitbucketHttpRepositoryAdapter(RestClient.Builder builder,
                                          @Value("${oneview.sources.local-directories:false}") boolean localSources) {
        this.localSources = localSources;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(ofSeconds(4));
        requestFactory.setReadTimeout(ofSeconds(10));
        this.client = builder.requestFactory(requestFactory).build();
    }

    @Override
    public RepositorySources readSources(String repositoryUrl, String branch, GenericLogin login) {
        if (localSources && (repositoryUrl.startsWith("file://") || repositoryUrl.startsWith("/"))) {
            Path directory = Path.of(repositoryUrl.replaceFirst("^file://", ""));
            if (Files.isDirectory(directory)) {
                return new RepositorySources(branch, fromLocalDirectory(directory));
            }
        }
        RepositoryAddress repository = RepositoryAddress.parse(repositoryUrl)
                .orElseThrow(() -> InvalidRequestException.of("repositoryUrl", NOT_A_REPOSITORY));
        try {
            return repository.cloud() ? readFromCloud(repository, branch, login)
                    : readFromServer(repository, branch, login);
        } catch (RestClientResponseException e) {
            log.info("Bitbucket answered HTTP {} to the read of {} as {}", e.getStatusCode().value(), repositoryUrl,
                    login.user());
            throw new UncheckedIOException(refused(e.getStatusCode().value(), branch, login), new IOException(e));
        } catch (RestClientException e) {
            log.info("Bitbucket could not be reached to read {}: {}", repositoryUrl, e.getMessage());
            throw new UncheckedIOException("Bitbucket could not be reached to read " + repositoryUrl
                    + ". Enter the settings yourself, or try again later.", new IOException(e));
        }
    }

    private static String refused(int status, String branch, GenericLogin login) {
        String who = "the generic user " + login.user();
        return switch (status) {
            case 401, 403 -> "Bitbucket refused " + who + " (HTTP " + status + "): the user needs read access to the"
                    + " repository. Enter the settings yourself until it has.";
            case 404 -> "Bitbucket has no such repository" + (branch == null ? "" : ", or no branch " + branch
                    + " in it,") + " for " + who + " (HTTP 404). Check the address"
                    + (branch == null ? "." : " and the branch.");
            default -> "Bitbucket answered HTTP " + status + ". Enter the settings yourself, or try again later.";
        };
    }

    /** Lists every file of the branch, at most 5000, and reads the files that tell the stack and the pipeline. */
    private RepositorySources readFromServer(RepositoryAddress repository, String branch, GenericLogin login) {
        String api = repository.baseUrl() + "/rest/api/1.0/projects/{project}/repos/{slug}";
        String read = branch != null ? branch
                : text(get(login, Map.class, api + "/branches/default", repository.project(), repository.slug()),
                "displayId");
        Set<String> files = new HashSet<>();
        Integer start = 0;
        for (int page = 0; start != null && page < MAX_PAGES; page++) {
            Map<?, ?> listing = get(login, Map.class, api + "/files?at={branch}&start={start}&limit={limit}",
                    repository.project(), repository.slug(), read, start, PAGE_SIZE);
            if (listing == null) {
                break;
            }
            values(listing).forEach(file -> files.add(String.valueOf(file)));
            start = Boolean.TRUE.equals(listing.get("isLastPage")) ? null
                    : listing.get("nextPageStart") instanceof Number next ? (Integer) next.intValue() : null;
        }
        Map<String, String> contents = new HashMap<>();
        for (String file : SOURCE_FILES) {
            if (files.contains(file)) {
                put(contents, file, get(login, String.class, api + "/raw/" + file + "?at={branch}",
                        repository.project(), repository.slug(), read));
            }
        }
        return new RepositorySources(read, new MapRepoFileTree(files, folders(files), contents));
    }

    /** Lists the root of the branch and reads the files that tell the stack and the pipeline. */
    private RepositorySources readFromCloud(RepositoryAddress repository, String branch, GenericLogin login) {
        String api = "https://api.bitbucket.org/2.0/repositories/{workspace}/{slug}";
        String read = branch != null ? branch
                : get(login, Map.class, api, repository.project(), repository.slug())
                instanceof Map<?, ?> described && described.get("mainbranch") instanceof Map<?, ?> main
                ? text(main, "name") : null;
        if (read == null) {
            throw new UncheckedIOException("Bitbucket did not name the default branch of the repository. Give the"
                    + " branch to read.", new IOException("no mainbranch"));
        }
        Set<String> files = new HashSet<>();
        Set<String> folders = new HashSet<>();
        Map<?, ?> listing = get(login, Map.class, api + "/src/{branch}/?pagelen=100", repository.project(),
                repository.slug(), read);
        for (Object value : listing == null ? List.of() : values(listing)) {
            if (value instanceof Map<?, ?> entry && entry.get("path") != null) {
                ("commit_directory".equals(entry.get("type")) ? folders : files).add(String.valueOf(entry.get("path")));
            }
        }
        Map<String, String> contents = new HashMap<>();
        for (String file : SOURCE_FILES) {
            if (files.contains(file)) {
                put(contents, file, get(login, String.class, api + "/src/{branch}/" + file, repository.project(),
                        repository.slug(), read));
            }
        }
        return new RepositorySources(read, new MapRepoFileTree(files, folders, contents));
    }

    private <T> T get(GenericLogin login, Class<T> type, String uri, Object... variables) {
        return client.get().uri(uri, variables)
                .headers(headers -> headers.setBasicAuth(login.user(), login.secret(), UTF_8)).retrieve().body(type);
    }

    private static List<?> values(Map<?, ?> page) {
        return page.get("values") instanceof List<?> values ? values : List.of();
    }

    private static String text(Map<?, ?> json, String name) {
        return json == null || json.get(name) == null ? null : String.valueOf(json.get(name));
    }

    private static void put(Map<String, String> contents, String file, String content) {
        if (content != null) {
            contents.put(file, content);
        }
    }

    private static Set<String> folders(Set<String> files) {
        Set<String> folders = new HashSet<>();
        for (String file : files) {
            for (int slash = file.indexOf('/'); slash > 0; slash = file.indexOf('/', slash + 1)) {
                folders.add(file.substring(0, slash));
            }
        }
        return folders;
    }

    /** A directory of the machine OneView runs on, read like a repository; only for demonstrations and tests. */
    private static MapRepoFileTree fromLocalDirectory(Path directory) {
        Set<String> files = new HashSet<>();
        Set<String> folders = new HashSet<>();
        Map<String, String> contents = new HashMap<>();
        try (Stream<Path> paths = Files.walk(directory, LOCAL_DEPTH)) {
            for (Path path : (Iterable<Path>) paths::iterator) {
                String relative = directory.relativize(path).toString().replace('\\', '/');
                if (relative.isEmpty() || relative.startsWith(".git")) {
                    continue;
                }
                if (Files.isDirectory(path)) {
                    folders.add(relative);
                } else if (Files.isRegularFile(path)) {
                    files.add(relative);
                    if (SOURCE_FILES.contains(relative)) {
                        contents.put(relative, Files.readString(path));
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("The directory " + directory + " could not be read: " + e.getMessage(), e);
        }
        return new MapRepoFileTree(files, folders, contents);
    }
}
