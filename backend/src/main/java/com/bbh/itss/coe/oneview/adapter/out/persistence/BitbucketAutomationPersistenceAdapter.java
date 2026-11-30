package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.application.bitbucket.port.out.BitbucketAutomationRepositoryPort;
import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

import static com.bbh.itss.coe.oneview.adapter.out.persistence.SingletonEntity.ID;

@Component
@RequiredArgsConstructor
class BitbucketAutomationPersistenceAdapter implements BitbucketAutomationRepositoryPort {

    private final BitbucketAutomationJpaRepository repository;

    @Override
    public Optional<BitbucketAutomation> load() {
        return repository.findById(ID).map(BitbucketAutomationEntity::toDomain);
    }

    @Override
    public BitbucketAutomation save(BitbucketAutomation automation) {
        BitbucketAutomationEntity entity = repository.findById(ID).orElseGet(BitbucketAutomationEntity::new);
        if (!entity.isNew()) {
            entity.requireVersion(automation.version());
        }
        entity.apply(automation.account());
        return repository.saveAndFlush(entity).toDomain();
    }
}
