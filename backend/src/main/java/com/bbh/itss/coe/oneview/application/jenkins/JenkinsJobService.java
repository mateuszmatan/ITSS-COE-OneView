package com.bbh.itss.coe.oneview.application.jenkins;

import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.automation.port.out.GenericUserSecretPort;
import com.bbh.itss.coe.oneview.application.jenkins.port.in.CreateJenkinsJobUseCase;
import com.bbh.itss.coe.oneview.application.jenkins.port.out.JenkinsAutomationRepositoryPort;
import com.bbh.itss.coe.oneview.application.jenkins.port.out.JenkinsPort;
import com.bbh.itss.coe.oneview.application.pipeline.port.out.PipelineRepositoryPort;
import com.bbh.itss.coe.oneview.application.settings.port.out.GlobalSettingsRepositoryPort;
import com.bbh.itss.coe.oneview.domain.automation.GenericLogin;
import com.bbh.itss.coe.oneview.domain.bitbucket.RepositoryAddress;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsAutomation;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsAutomationSettings;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobAddress;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobSpec;
import com.bbh.itss.coe.oneview.domain.jenkins.JobKind;
import com.bbh.itss.coe.oneview.domain.pipeline.Pipeline;
import com.bbh.itss.coe.oneview.domain.settings.GlobalSettings;
import com.bbh.itss.coe.oneview.domain.settings.PlatformSettings;
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.bbh.itss.coe.oneview.application.automation.GenericUser.signIn;
import static com.bbh.itss.coe.oneview.domain.jenkins.JenkinsAutomationSettings.ADMIN_PAGE;
import static com.bbh.itss.coe.oneview.domain.shared.Failures.notFound;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.stripEnd;

@UseCase
@RequiredArgsConstructor
public class JenkinsJobService implements CreateJenkinsJobUseCase {

    static final String PURPOSE = "create Jenkins jobs";
    static final String NO_KEY = "The pipeline has no active key. Issue a new key on the page of the pipeline first:"
            + " the Jenkinsfile of the job needs it.";
    static final String DEFAULT_LIBRARY = "DevSecOpsJenkinsLibrary";

    private final JenkinsAutomationRepositoryPort automation;
    private final GenericUserSecretPort secrets;
    private final JenkinsPort jenkins;
    private final PipelineRepositoryPort pipelines;
    private final GlobalSettingsRepositoryPort globalSettings;

    @Override
    public CreatedJenkinsJob createJenkinsJob(long pipelineId, CreateJenkinsJobCommand command) {
        JenkinsAutomationSettings settings = automation.load().map(JenkinsAutomation::settings)
                .orElse(JenkinsAutomationSettings.NONE);
        Pipeline pipeline = pipelines.loadForUpdate(pipelineId).orElseThrow(() -> notFound("Pipeline", pipelineId));
        if (pipeline.activeKey().isEmpty()) {
            throw new IllegalStateException(NO_KEY);
        }
        Optional<PlatformSettings> platform = globalSettings.load().map(GlobalSettings::platform);
        String library = platform.map(PlatformSettings::jenkinsLibrary).orElse(DEFAULT_LIBRARY);
        JenkinsJobSpec job = job(command, settings, library);
        JenkinsJobAddress folder = JenkinsJobAddress.ofFolder("jenkinsUrl", command.jenkinsUrl(), command.folder());
        JenkinsJobAddress address = folder.child(job.name());

        GenericLogin login = signIn(settings.account(), secrets, PURPOSE, ADMIN_PAGE);
        if (jenkins.exists(address, login)) {
            throw new IllegalStateException("Jenkins already has " + address.url() + ". OneView never changes an"
                    + " existing job: choose another name or folder.");
        }
        jenkins.createJob(folder, job, login);

        String noted = sameJenkins(platform.map(PlatformSettings::jenkinsUrl).orElse(null), address.jenkinsUrl())
                ? address.path() : address.url();
        List<Long> built = new ArrayList<>();
        for (Pipeline sharing : sharingJobWith(pipeline)) {
            sharing.reconfigure(sharing.version(), sharing.type(),
                    sharing.settings().toBuilder().jenkinsJob(noted).build());
            pipelines.save(sharing);
            built.add(sharing.id());
        }
        return new CreatedJenkinsJob(built, address.url(), address.path(), job.kind(), trigger(job),
                job.scriptPath(), job.library() != null);
    }

    /**
     * The pipeline with the pipelines of its product and type that were set up to share its Jenkins job, each read
     * for this change. A pipeline without a job shares it with no other.
     */
    private List<Pipeline> sharingJobWith(Pipeline pipeline) {
        String job = pipeline.settings().jobPath();
        List<Pipeline> sharing = new ArrayList<>(List.of(pipeline));
        if (job != null) {
            pipelines.findByProductId(pipeline.service().productId()).stream()
                    .filter(other -> !other.id().equals(pipeline.id()) && other.type() == pipeline.type()
                            && job.equalsIgnoreCase(other.settings().jobPath()))
                    .forEach(other -> pipelines.loadForUpdate(other.id()).ifPresent(sharing::add));
        }
        return sharing;
    }

    private static JenkinsJobSpec job(CreateJenkinsJobCommand command, JenkinsAutomationSettings settings,
                                      String library) {
        JenkinsJobSpec job = JenkinsJobSpec.builder().kind(command.kind()).name(command.name())
                .description("Pipeline of the DevSecOps library, created by ITSS COE OneView")
                .repositoryUrl(isBlank(command.repositoryUrl()) ? null
                        : RepositoryAddress.cloneUrlOf(command.repositoryUrl()))
                .credentialsId(command.credentialsId()).branch(command.branch()).scriptPath(command.scriptPath())
                .pollSchedule(settings.pollSchedule())
                .library(command.kind() == JobKind.MULTIBRANCH ? settings.library(library) : null).build();
        ValidationProblems problems = new ValidationProblems();
        job.validate(problems);
        problems.throwIfAny();
        return job;
    }

    private static boolean sameJenkins(String platformUrl, String jenkinsUrl) {
        return platformUrl != null && stripEnd(platformUrl.trim(), "/").equalsIgnoreCase(jenkinsUrl);
    }

    private static String trigger(JenkinsJobSpec job) {
        return job.kind() == JobKind.MULTIBRANCH
                ? "Jenkins scans the branches of the repository every " + job.scanIntervalMinutes()
                + " minutes and builds every branch that changed and has a " + job.scriptPath() + "."
                : "Jenkins polls branch " + job.branch() + " of the repository on the schedule " + job.pollSchedule()
                + " and builds when it changed.";
    }
}
