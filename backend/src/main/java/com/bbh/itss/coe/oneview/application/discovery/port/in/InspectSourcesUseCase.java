package com.bbh.itss.coe.oneview.application.discovery.port.in;

import com.bbh.itss.coe.oneview.domain.discovery.DiscoveredStack;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsfileFacts;

public interface InspectSourcesUseCase {

    SourceInspection inspectSources(String repositoryUrl, String branch);

    record SourceInspection(DiscoveredStack stack, String branch, String jenkinsfilePath,
                            JenkinsfileFacts jenkinsfile) {
    }
}
