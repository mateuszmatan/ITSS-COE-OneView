package com.bbh.itss.coe.oneview.application.discovery;

import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.WithoutTransaction;
import com.bbh.itss.coe.oneview.application.automation.port.out.GenericUserSecretPort;
import com.bbh.itss.coe.oneview.application.bitbucket.port.out.BitbucketAutomationRepositoryPort;
import com.bbh.itss.coe.oneview.application.discovery.port.in.InspectSourcesUseCase;
import com.bbh.itss.coe.oneview.application.discovery.port.out.BitbucketRepositoryPort;
import com.bbh.itss.coe.oneview.domain.automation.GenericLogin;
import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation;
import com.bbh.itss.coe.oneview.domain.discovery.RepoFileTree;
import com.bbh.itss.coe.oneview.domain.discovery.RepoStackDetector;
import com.bbh.itss.coe.oneview.domain.discovery.RepositorySources;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsfileFacts;
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException;
import lombok.RequiredArgsConstructor;

import static com.bbh.itss.coe.oneview.application.automation.GenericUser.signIn;
import static com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation.ADMIN_PAGE;
import static com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobSpec.DEFAULT_SCRIPT_PATH;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@UseCase
@RequiredArgsConstructor
public class InspectSourcesService implements InspectSourcesUseCase {

    public static final String PURPOSE = "read Bitbucket repositories";

    private final BitbucketAutomationRepositoryPort automation;
    private final GenericUserSecretPort secrets;
    private final BitbucketRepositoryPort bitbucket;

    @Override
    @WithoutTransaction
    public SourceInspection inspectSources(String repositoryUrl, String branch) {
        if (isBlank(repositoryUrl)) {
            throw InvalidRequestException.of("repositoryUrl", "give the address of the Bitbucket repository");
        }
        GenericLogin login = signIn(automation.load().orElse(BitbucketAutomation.NOT_SET).account(), secrets,
                PURPOSE, ADMIN_PAGE);
        RepositorySources sources = bitbucket.readSources(repositoryUrl.trim(), trimToNull(branch), login);
        RepoFileTree files = sources.files();
        return new SourceInspection(RepoStackDetector.detect(files), sources.branch(),
                files.fileExists(DEFAULT_SCRIPT_PATH) ? DEFAULT_SCRIPT_PATH : null,
                JenkinsfileFacts.read(files.readFile(DEFAULT_SCRIPT_PATH).orElse(null)));
    }
}
