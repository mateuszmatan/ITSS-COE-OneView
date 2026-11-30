package com.bbh.itss.coe.oneview.domain.automation;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.ArrayList;
import java.util.List;

import static org.apache.commons.lang3.StringUtils.trimToNull;

/**
 * A generic user OneView acts as in another system, and how it gets the secret of that user: from OIS, with the OIS
 * API key issued for the account, for every request. The secret itself is never part of the account and is stored
 * nowhere. Without the generic user, the OIS host and the OIS API key, OneView does nothing by itself in that system.
 */
public record GenericUserAccount(String genericUser, String oisHost, String oisApiKey) {

    public static final GenericUserAccount NONE = new GenericUserAccount(null, null, null);
    public static final int GENERIC_USER_MAX = 200;
    public static final int OIS_HOST_MAX = 255;
    public static final int OIS_API_KEY_MAX = 500;
    public static final String OIS_HOST_PATTERN = "^[A-Za-z0-9.-]+(:[0-9]{1,5})?$";
    public static final String OIS_HOST_RULE = "must be a host name, with :port when OIS does not listen on 443";

    public GenericUserAccount {
        genericUser = trimToNull(genericUser);
        oisHost = trimToNull(oisHost);
        oisApiKey = genericUser == null ? null : trimToNull(oisApiKey);
    }

    public boolean ready() {
        return missing().isEmpty();
    }

    /** The settings that are still needed before OneView can act as the generic user. */
    public List<String> missing() {
        List<String> missing = new ArrayList<>();
        if (genericUser == null) {
            missing.add("the generic user");
        }
        if (oisHost == null) {
            missing.add("the OIS host");
        }
        if (oisApiKey == null) {
            missing.add("the OIS API key");
        }
        return missing;
    }

    public void validate(ValidationProblems problems) {
        problems.fits("genericUser", genericUser, GENERIC_USER_MAX).fits("oisHost", oisHost, OIS_HOST_MAX)
                .fits("oisApiKey", oisApiKey, OIS_API_KEY_MAX);
        if (oisHost != null && !oisHost.matches(OIS_HOST_PATTERN)) {
            problems.add("oisHost", OIS_HOST_RULE);
        }
    }

    /**
     * The account as changed by an administrator. The OIS API key is never shown, so a change without one keeps the
     * stored key while there is a generic user; clearing the generic user removes the key.
     */
    public GenericUserAccount changedFrom(GenericUserAccount stored) {
        boolean keepsKey = oisApiKey == null && genericUser != null;
        return keepsKey ? new GenericUserAccount(genericUser, oisHost, stored.oisApiKey) : this;
    }

    /** Never prints the OIS API key, so that it cannot reach a log. */
    @Override
    public String toString() {
        return "GenericUserAccount[genericUser=" + genericUser + ", oisHost=" + oisHost + "]";
    }
}
