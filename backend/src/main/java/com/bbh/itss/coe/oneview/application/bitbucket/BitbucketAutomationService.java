package com.bbh.itss.coe.oneview.application.bitbucket;

import com.bbh.itss.coe.oneview.application.ReadOnly;
import com.bbh.itss.coe.oneview.application.UseCase;
import com.bbh.itss.coe.oneview.application.WithoutTransaction;
import com.bbh.itss.coe.oneview.application.automation.ConnectionCheck;
import com.bbh.itss.coe.oneview.application.automation.port.out.GenericUserSecretPort;
import com.bbh.itss.coe.oneview.application.bitbucket.port.in.BitbucketAutomationUseCase;
import com.bbh.itss.coe.oneview.application.bitbucket.port.out.BitbucketAutomationRepositoryPort;
import com.bbh.itss.coe.oneview.application.discovery.port.out.BitbucketRepositoryPort;
import com.bbh.itss.coe.oneview.domain.automation.GenericLogin;
import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation;
import com.bbh.itss.coe.oneview.domain.discovery.RepositorySources;
import lombok.RequiredArgsConstructor;

import static com.bbh.itss.coe.oneview.application.automation.GenericUser.signIn;
import static com.bbh.itss.coe.oneview.application.discovery.InspectSourcesService.PURPOSE;
import static com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation.ADMIN_PAGE;

@UseCase
@RequiredArgsConstructor
public class BitbucketAutomationService implements BitbucketAutomationUseCase {

    private final BitbucketAutomationRepositoryPort repository;
    private final GenericUserSecretPort secrets;
    private final BitbucketRepositoryPort bitbucket;

    @Override
    @ReadOnly
    public BitbucketAutomation current() {
        return repository.load().orElse(BitbucketAutomation.NOT_SET);
    }

    @Override
    public BitbucketAutomation update(Long expectedVersion, GenericUserAccount account) {
        return repository.save(current().change(expectedVersion, account));
    }

    @Override
    @WithoutTransaction
    public ConnectionCheck check(String repositoryUrl) {
        try {
            GenericLogin login = signIn(current().account(), secrets, PURPOSE, ADMIN_PAGE);
            RepositorySources sources = bitbucket.readSources(repositoryUrl.trim(), null, login);
            return new ConnectionCheck(true, "OIS gave the secret and Bitbucket let the generic user " + login.user()
                    + " read branch " + sources.branch() + " of the repository.");
        } catch (RuntimeException e) {
            return new ConnectionCheck(false, e.getMessage());
        }
    }
}
