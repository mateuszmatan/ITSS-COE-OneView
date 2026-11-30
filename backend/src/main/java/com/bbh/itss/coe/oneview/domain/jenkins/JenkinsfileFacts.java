package com.bbh.itss.coe.oneview.domain.jenkins;

import com.bbh.itss.coe.oneview.domain.pipeline.PipelineType;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.regex.Pattern.DOTALL;
import static org.apache.commons.lang3.StringUtils.isBlank;

/**
 * What the Jenkinsfile of a repository says about its pipeline, as far as its text shows it: the shared libraries
 * it loads, the entry point of the DevSecOps library it calls, whether it carries a pipeline key and the Jenkins
 * agents it names. The key itself is never kept.
 */
public record JenkinsfileFacts(List<String> libraries, String entryPoint, boolean hasPipelineKey,
                               List<String> agentLabels) {

    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/|(?m)//[^\\n]*$", DOTALL);
    private static final Pattern QUOTED = Pattern.compile("['\"]([^'\"]+)['\"]");
    private static final Pattern LIBRARY_ANNOTATION = Pattern.compile("@Library\\(\\s*(\\[[^\\]]*]|['\"][^'\"]+['\"])");
    private static final Pattern LIBRARY_STEP =
            Pattern.compile("(?m)^\\s*library\\s*\\(?\\s*(?:identifier\\s*:\\s*)?['\"]([^'\"]+)['\"]");
    private static final Pattern KEY = Pattern.compile("\\bpipelineKeys?\\s*:");
    private static final Pattern AGENT_NAMES = Pattern.compile("\\bagentNames\\s*:\\s*\\[([^\\]]*)]");
    private static final Pattern AGENT_LABEL =
            Pattern.compile("\\b(?:label|node)\\s*\\(?\\s*['\"]([^'\"]+)['\"]");

    public JenkinsfileFacts {
        libraries = List.copyOf(libraries);
        agentLabels = List.copyOf(agentLabels);
    }

    /** Reads a Jenkinsfile; null for a missing or empty one. */
    public static JenkinsfileFacts read(String jenkinsfile) {
        if (isBlank(jenkinsfile)) {
            return null;
        }
        String text = COMMENT.matcher(jenkinsfile).replaceAll("");
        Set<String> libraries = new LinkedHashSet<>();
        Matcher annotation = LIBRARY_ANNOTATION.matcher(text);
        while (annotation.find()) {
            libraries.addAll(all(QUOTED, annotation.group(1)));
        }
        libraries.addAll(all(LIBRARY_STEP, text));
        String entryPoint = Arrays.stream(PipelineType.values()).map(PipelineType::entryPoint)
                .filter(candidate -> Pattern.compile("\\b" + candidate + "\\s*[({]").matcher(text).find())
                .findFirst().orElse(null);
        Matcher named = AGENT_NAMES.matcher(text);
        List<String> agents = named.find() ? all(QUOTED, named.group(1)) : List.of();
        return new JenkinsfileFacts(List.copyOf(libraries), entryPoint, KEY.matcher(text).find(),
                agents.isEmpty() ? all(AGENT_LABEL, text) : agents);
    }

    private static List<String> all(Pattern pattern, String text) {
        Set<String> found = new LinkedHashSet<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            found.add(matcher.group(1).trim());
        }
        return List.copyOf(found);
    }
}
