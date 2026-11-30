package com.bbh.itss.coe.oneview.adapter.in.web;

import com.bbh.itss.coe.oneview.application.actionlog.port.in.ActionRecord;
import com.bbh.itss.coe.oneview.application.discovery.port.in.InspectSourcesUseCase;
import com.bbh.itss.coe.oneview.application.discovery.port.in.InspectSourcesUseCase.SourceInspection;
import com.bbh.itss.coe.oneview.application.jenkins.port.in.CreateJenkinsJobUseCase;
import com.bbh.itss.coe.oneview.application.jenkins.port.in.CreateJenkinsJobUseCase.CreateJenkinsJobCommand;
import com.bbh.itss.coe.oneview.application.jenkins.port.in.CreateJenkinsJobUseCase.CreatedJenkinsJob;
import com.bbh.itss.coe.oneview.application.pipeline.port.in.PipelineView;
import com.bbh.itss.coe.oneview.application.pipeline.port.in.PipelinesUseCase;
import com.bbh.itss.coe.oneview.domain.jenkins.JobKind;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.URL;
import static com.bbh.itss.coe.oneview.adapter.in.web.InputFormats.URL_MESSAGE;
import static org.springframework.http.HttpStatus.CREATED;

/**
 * What Self-service does outside OneView when it sets up a pipeline: it reads the sources of a repository in
 * Bitbucket and creates the Jenkins job of a pipeline, each as the generic user an administrator set up for it and
 * refused without one. Reading the sources is a POST only because it carries an address in its body: it changes
 * nothing, in OneView or in Bitbucket.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PipelineSetupController {

    private final InspectSourcesUseCase sources;
    private final CreateJenkinsJobUseCase jenkinsJobs;
    private final PipelinesUseCase pipelines;
    private final ActionRecorder actions;

    @PostMapping("/pipeline-setup/sources")
    public SourceInspection inspectSources(@Valid @RequestBody SourcesRequest request) {
        return sources.inspectSources(request.repositoryUrl(), request.branch());
    }

    @PostMapping("/pipelines/{id}/jenkins-job")
    @ResponseStatus(CREATED)
    public CreatedJenkinsJob createJenkinsJob(@PathVariable long id, @Valid @RequestBody CreateJobRequest request) {
        PipelineView view = pipelines.get(id);
        ActionRecord action = ActionRecord.of("CREATE_JENKINS_JOB", "PIPELINE", null, null)
                .withResourceName(view.service().name() + " · " + view.pipeline().type().label())
                .withDepartmentId(view.product().departmentId()).withProductId(view.product().id());
        return actions.record(action, () -> jenkinsJobs.createJenkinsJob(id, request.toCommand()),
                (recorded, created) -> recorded.done("Created the Jenkins job " + created.jobUrl()));
    }

    public record SourcesRequest(@NotBlank @Size(max = 1000) String repositoryUrl, @Size(max = 500) String branch) {
    }

    public record CreateJobRequest(
            @NotBlank @Size(max = 500) @Pattern(regexp = URL, message = URL_MESSAGE) String jenkinsUrl,
            @Size(max = 500) String folder,
            @NotBlank @Size(max = 200) String name,
            @NotNull JobKind kind,
            @NotBlank @Size(max = 1000) String repositoryUrl,
            @Size(max = 500) String branch,
            @Size(max = 500) String scriptPath,
            @Size(max = 200) String credentialsId) {

        CreateJenkinsJobCommand toCommand() {
            return new CreateJenkinsJobCommand(jenkinsUrl, folder, name, kind, repositoryUrl, branch, scriptPath,
                    credentialsId);
        }
    }
}
