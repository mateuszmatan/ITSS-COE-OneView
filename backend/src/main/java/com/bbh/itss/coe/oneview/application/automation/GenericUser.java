package com.bbh.itss.coe.oneview.application.automation;

import com.bbh.itss.coe.oneview.application.automation.port.out.GenericUserSecretPort;
import com.bbh.itss.coe.oneview.domain.automation.GenericLogin;
import com.bbh.itss.coe.oneview.domain.automation.GenericUserAccount;
import lombok.NoArgsConstructor;

import static lombok.AccessLevel.PRIVATE;

/** Signs a generic user in: its secret comes from OIS for this one request and is kept nowhere. */
@NoArgsConstructor(access = PRIVATE)
public final class GenericUser {

    public static final String NOT_SET_UP = "OneView cannot %s by itself yet: an administrator has to set %s under"
            + " Admin, %s.";

    /**
     * The login of the generic user of the account. Refuses when the account is not set up, naming what OneView
     * cannot do without it and the Admin page that sets it up.
     */
    public static GenericLogin signIn(GenericUserAccount account, GenericUserSecretPort secrets, String purpose,
                                      String adminPage) {
        if (!account.ready()) {
            throw new IllegalStateException(
                    NOT_SET_UP.formatted(purpose, String.join(", ", account.missing()), adminPage));
        }
        return new GenericLogin(account.genericUser(), secrets.fetch(account.oisHost(), account.oisApiKey()));
    }
}
