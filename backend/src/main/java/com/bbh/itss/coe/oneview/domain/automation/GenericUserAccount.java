package com.bbh.itss.coe.oneview.domain.automation;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.util.ArrayList;
import java.util.List;

import static org.apache.commons.lang3.StringUtils.trimToNull;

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

    public GenericUserAccount changedFrom(GenericUserAccount stored) {
        boolean keepsKey = oisApiKey == null && genericUser != null;
        return keepsKey ? new GenericUserAccount(genericUser, oisHost, stored.oisApiKey) : this;
    }

    @Override
    public String toString() {
        return "GenericUserAccount[genericUser=" + genericUser + ", oisHost=" + oisHost + "]";
    }
}
