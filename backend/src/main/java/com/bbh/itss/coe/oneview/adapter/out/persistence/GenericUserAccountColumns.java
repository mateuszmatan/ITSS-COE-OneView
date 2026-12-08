package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import jakarta.persistence.Embeddable;
import lombok.NoArgsConstructor;

import static lombok.AccessLevel.PACKAGE;

@Embeddable
@NoArgsConstructor(access = PACKAGE)
class GenericUserAccountColumns {

    private String genericUser;
    private String oisHost;
    private String oisApiKey;

    GenericUserAccountColumns(GenericUserAccount account) {
        genericUser = account.genericUser();
        oisHost = account.oisHost();
        oisApiKey = account.oisApiKey();
    }

    GenericUserAccount toDomain() {
        return new GenericUserAccount(genericUser, oisHost, oisApiKey);
    }

    static GenericUserAccount toDomain(GenericUserAccountColumns columns) {
        return columns == null ? GenericUserAccount.NONE : columns.toDomain();
    }
}
