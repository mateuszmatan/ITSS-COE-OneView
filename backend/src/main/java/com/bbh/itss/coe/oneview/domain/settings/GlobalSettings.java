package com.bbh.itss.coe.oneview.domain.settings;

import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;

import java.time.Instant;
import java.util.Objects;

import static com.bbh.itss.coe.oneview.domain.shared.Versions.requireReadAt;
import static java.util.Objects.requireNonNull;

public record GlobalSettings(GlobalSettingsValues values, long version, Instant updatedAt) {

    public GlobalSettings {
        requireNonNull(values, "values");
    }

    public static GlobalSettings bbhDefaults() {
        return new GlobalSettings(GlobalSettingsValues.bbhDefaults(), 0, null);
    }

    public GlobalSettings change(Long expectedVersion, GlobalSettingsValues changed) {
        requireReadAt(expectedVersion, version);
        ValidationProblems problems = new ValidationProblems();
        changed.validate(problems);
        problems.throwIfAny();
        PlatformSettings platform = changed.platform();
        boolean keepsToken = platform.influxToken() == null
                && Objects.equals(platform.influxUrl(), platform().influxUrl());
        return new GlobalSettings(keepsToken
                ? changed.withPlatform(platform.withInfluxToken(platform().influxToken())) : changed, version, updatedAt);
    }

    public PlatformSettings platform() {
        return values.platform();
    }

    public String jenkinsUrl() {
        return values.platform().jenkinsUrl();
    }
}
