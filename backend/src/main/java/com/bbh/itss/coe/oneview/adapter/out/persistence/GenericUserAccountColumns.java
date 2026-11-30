package com.bbh.itss.coe.oneview.adapter.out.persistence;

import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import jakarta.persistence.Embeddable;
import lombok.NoArgsConstructor;

import static lombok.AccessLevel.PACKAGE;

/** The columns of the account of a generic user. The OIS API key is stored; the secret of the user never is. */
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

    /** The account of an embeddable Hibernate left null because all its columns are. */
    static GenericUserAccount toDomain(GenericUserAccountColumns columns) {
        return columns == null ? GenericUserAccount.NONE : columns.toDomain();
    }
}
