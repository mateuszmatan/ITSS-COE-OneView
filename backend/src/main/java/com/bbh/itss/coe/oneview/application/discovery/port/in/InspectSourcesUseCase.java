package com.bbh.itss.coe.oneview.application.discovery.port.in;

import com.bbh.itss.coe.oneview.domain.discovery.DiscoveredStack;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsfileFacts;

public interface InspectSourcesUseCase {

    /**
     * Reads the sources of the repository as the generic user of Bitbucket and detects what they show; without a
     * branch, its default branch. Changes nothing.
     */
    SourceInspection inspectSources(String repositoryUrl, String branch);

    /** What the sources show: the stack, the branch that was read and the Jenkinsfile, when the branch has one. */
    record SourceInspection(DiscoveredStack stack, String branch, String jenkinsfilePath,
                            JenkinsfileFacts jenkinsfile) {
    }
}
