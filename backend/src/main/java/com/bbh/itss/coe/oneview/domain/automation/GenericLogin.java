package com.bbh.itss.coe.oneview.domain.automation;

import static java.util.Objects.requireNonNull;

public record GenericLogin(String user, String secret) {

    public GenericLogin {
        requireNonNull(user, "a login needs its user");
        requireNonNull(secret, "a login needs its secret");
    }

    @Override
    public String toString() {
        return "GenericLogin[user=" + user + "]";
    }
}
