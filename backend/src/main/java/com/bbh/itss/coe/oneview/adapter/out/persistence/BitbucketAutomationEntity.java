package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import com.bbh.itss.coe.oneview.domain.bitbucket.BitbucketAutomation;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

import static lombok.AccessLevel.PACKAGE;

@Entity
@Table(name = "DSO_BITBUCKET_AUTOMATION")
@NoArgsConstructor(access = PACKAGE)
public class BitbucketAutomationEntity extends SingletonEntity {

    @Embedded
    private GenericUserAccountColumns account;

    BitbucketAutomation toDomain() {
        return new BitbucketAutomation(GenericUserAccountColumns.toDomain(account), version(), updatedAt());
    }

    void apply(GenericUserAccount changed) {
        account = new GenericUserAccountColumns(changed);
    }
}
