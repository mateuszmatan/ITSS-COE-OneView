package com.bbh.itss.coe.oneview.domain.jenkins;

import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.bbh.itss.coe.oneview.domain.shared.UriEncoding.decode;
import static com.bbh.itss.coe.oneview.domain.shared.UriEncoding.pathSegment;
import static java.util.stream.Collectors.joining;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.stripEnd;

public record JenkinsJobAddress(String jenkinsUrl, List<String> names) {

    public static final String NOT_A_JENKINS = "must be the http or https address of Jenkins, such as"
            + " https://jenkins.bbh.com";

    public JenkinsJobAddress {
        names = List.copyOf(names);
    }

    public static JenkinsJobAddress ofFolder(String field, String jenkinsUrl, String folderPath) {
        JenkinsJobAddress jenkins = parse(field, jenkinsUrl);
        List<String> names = new ArrayList<>(jenkins.names);
        if (!isBlank(folderPath)) {
            Arrays.stream(folderPath.split("/")).map(String::trim).filter(name -> !name.isEmpty()).forEach(names::add);
        }
        return new JenkinsJobAddress(jenkins.jenkinsUrl, names);
    }

    private static JenkinsJobAddress parse(String field, String url) {
        String trimmed = url == null ? "" : url.trim().replaceFirst("[?#].*$", "");
        if (!trimmed.matches("^https?://[^/\\s]+(/\\S*)?$")) {
            throw InvalidRequestException.of(field, NOT_A_JENKINS);
        }
        int jobs = trimmed.indexOf("/job/");
        String base = stripEnd(jobs < 0 ? trimmed : trimmed.substring(0, jobs), "/");
        List<String> names = new ArrayList<>();
        if (jobs >= 0) {
            String[] parts = trimmed.substring(jobs + 1).split("/");
            for (int index = 0; index + 1 < parts.length && parts[index].equals("job"); index += 2) {
                names.add(decode(parts[index + 1]));
            }
        }
        return new JenkinsJobAddress(base, names);
    }

    public JenkinsJobAddress child(String name) {
        List<String> all = new ArrayList<>(names);
        all.add(name);
        return new JenkinsJobAddress(jenkinsUrl, all);
    }

    public String url() {
        return jenkinsUrl + "/" + names.stream().map(name -> "job/" + pathSegment(name) + "/").collect(joining());
    }

    public String path() {
        return String.join("/", names);
    }
}
