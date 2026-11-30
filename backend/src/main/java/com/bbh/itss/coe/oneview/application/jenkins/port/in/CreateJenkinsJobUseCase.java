package com.bbh.itss.coe.oneview.application.jenkins.port.in;

import com.bbh.itss.coe.oneview.domain.jenkins.JobKind;

import java.util.List;

public interface CreateJenkinsJobUseCase {

    /**
     * Creates the Jenkins job of the pipeline as the generic user and notes the job on the pipeline, and on the
     * pipelines of its product that share the job with it. Never changes a job that exists.
     */
    CreatedJenkinsJob createJenkinsJob(long pipelineId, CreateJenkinsJobCommand command);

    record CreateJenkinsJobCommand(String jenkinsUrl, String folder, String name, JobKind kind, String repositoryUrl,
                                   String branch, String scriptPath, String credentialsId) {
    }

    record CreatedJenkinsJob(List<Long> pipelineIds, String jobUrl, String jobPath, JobKind kind, String trigger,
                             String jenkinsfilePath, boolean libraryAttached) {

        public CreatedJenkinsJob {
            pipelineIds = List.copyOf(pipelineIds);
        }
    }
}
