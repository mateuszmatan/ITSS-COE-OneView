package com.bbh.itss.coe.oneview.domain.settings;

import com.bbh.itss.coe.oneview.domain.shared.ConfigTree;
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.Builder;
import lombok.With;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@Builder(toBuilder = true)
public record PlatformSettings(@With String jenkinsUrl, String jenkinsLibrary, String asocUrl,
                               String appScanClientLinuxUrl, String appScanClientWindowsUrl, String proxyHost,
                               Integer proxyPort, String proxyUser, String oisHost, String sonarServerUrl,
                               String sonarInstallationName, String nexusIqServerUrl, String nexusIqCredentialsId,
                               String nexusSnapshotRepositoryUrl, String nexusSnapshotRepositoryId,
                               String influxWriteUrl, String influxCredentialsId, String iosBuildAgent,
                               String influxUrl, String influxOrg, String influxBucket, @With String influxToken,
                               String grafanaName, String grafanaDashboardUrl, String grafanaSecurityDashboardUrl,
                               String grafana2Name, String grafana2DashboardUrl, String grafana2SecurityDashboardUrl,
                               Boolean oisLookupEnabled, String oisCertificate, Boolean oisLookupByAccountName,
                               String oisCaBundle, Boolean oisInsecure, String oisCredentials) {

    public static final String OIS_CERTIFICATE = "PROXY_ASOCJenk";
    public static final String OIS_CREDENTIAL_OFF = "off";
    public static final List<String> OIS_CREDENTIAL_KEYS = List.of("apiKey", "account", "username");
    public static final int OIS_CREDENTIALS_MAX_BYTES = 4000;

    public PlatformSettings {
        jenkinsUrl = trimToNull(jenkinsUrl);
        jenkinsLibrary = trimToNull(jenkinsLibrary);
        asocUrl = trimToNull(asocUrl);
        appScanClientLinuxUrl = trimToNull(appScanClientLinuxUrl);
        appScanClientWindowsUrl = trimToNull(appScanClientWindowsUrl);
        proxyHost = trimToNull(proxyHost);
        proxyUser = trimToNull(proxyUser);
        oisHost = trimToNull(oisHost);
        sonarServerUrl = trimToNull(sonarServerUrl);
        sonarInstallationName = trimToNull(sonarInstallationName);
        nexusIqServerUrl = trimToNull(nexusIqServerUrl);
        nexusIqCredentialsId = trimToNull(nexusIqCredentialsId);
        nexusSnapshotRepositoryUrl = trimToNull(nexusSnapshotRepositoryUrl);
        nexusSnapshotRepositoryId = trimToNull(nexusSnapshotRepositoryId);
        influxWriteUrl = trimToNull(influxWriteUrl);
        influxCredentialsId = trimToNull(influxCredentialsId);
        iosBuildAgent = trimToNull(iosBuildAgent);
        influxUrl = trimToNull(influxUrl);
        influxOrg = trimToNull(influxOrg);
        influxBucket = trimToNull(influxBucket);
        influxToken = trimToNull(influxToken);
        grafanaName = trimToNull(grafanaName);
        grafanaDashboardUrl = trimToNull(grafanaDashboardUrl);
        grafanaSecurityDashboardUrl = trimToNull(grafanaSecurityDashboardUrl);
        grafana2Name = trimToNull(grafana2Name);
        grafana2DashboardUrl = trimToNull(grafana2DashboardUrl);
        grafana2SecurityDashboardUrl = trimToNull(grafana2SecurityDashboardUrl);
        oisLookupEnabled = !FALSE.equals(oisLookupEnabled);
        oisCertificate = getIfNull(trimToNull(oisCertificate), OIS_CERTIFICATE);
        oisLookupByAccountName = !FALSE.equals(oisLookupByAccountName);
        oisCaBundle = trimToNull(oisCaBundle);
        oisInsecure = TRUE.equals(oisInsecure);
        oisCredentials = trimToNull(String.join("\n", oisCredentialLines(oisCredentials)));
    }

    public Map<String, Object> toConfig() {
        Map<String, Object> environment = new ConfigTree().set("APPSCAN_SERVER_URL", asocUrl)
                .set("APPSCAN_HOST", host(asocUrl)).set("SA_LINUX_URL", appScanClientLinuxUrl)
                .set("SA_WIN_URL", appScanClientWindowsUrl).set("PROXY_HOST", proxyHost)
                .set("PROXY_PORT", Objects.toString(proxyPort, null)).set("PROXY_USER", proxyUser)
                .toMap();
        return new ConfigTree()
                .set("jenkinsUrl", jenkinsUrl)
                .set("jenkinsLibrary", jenkinsLibrary)
                .set("environment", environment)
                .set("oisHost", oisHost)
                .set("ois", oisConfig())
                .set("nexusSnapshotRepositoryUrl", nexusSnapshotRepositoryUrl)
                .set("nexusSnapshotRepositoryId", nexusSnapshotRepositoryId)
                .set("iosBuildAgent", iosBuildAgent)
                .toMap();
    }

    public void writeProjectDefaults(ConfigTree config) {
        config.set("asoc.url", asocUrl)
                .set("influx.url", influxWriteUrl)
                .set("influx.credentialsId", influxCredentialsId)
                .set("tools.sonar.serverUrl", sonarServerUrl)
                .set("tools.sonar.installationName", sonarInstallationName)
                .set("tools.nexusIq.serverUrl", nexusIqServerUrl)
                .set("tools.nexusIq.credentialsId", nexusIqCredentialsId);
    }

    public void validate(ValidationProblems problems) {
        TreeSet<String> seen = new TreeSet<>();
        for (String line : oisCredentialLines(oisCredentials)) {
            String[] words = line.split("\\s+");
            String problem = oisCredentialProblem(words);
            if (problem == null && !seen.add(words[0])) {
                problem = "is listed twice";
            }
            if (problem != null) {
                problems.add("oisCredentials", "line '" + line + "' " + problem
                        + ": write <credentials ID> apiKey=<A2A key> account=<name> username=<user> with any of the"
                        + " three, or <credentials ID> off");
                return;
            }
        }
        if (oisCredentials != null && oisCredentials.getBytes(UTF_8).length > OIS_CREDENTIALS_MAX_BYTES) {
            problems.add("oisCredentials", "is too long: all lines together may take at most "
                    + OIS_CREDENTIALS_MAX_BYTES + " bytes");
        }
    }

    private Map<String, Object> oisConfig() {
        Map<String, Object> credentials = new LinkedHashMap<>();
        for (String line : oisCredentialLines(oisCredentials)) {
            String[] words = line.split("\\s+");
            if (oisCredentialProblem(words) == null) {
                credentials.put(words[0], oisCredential(words));
            }
        }
        return new ConfigTree()
                .set("enabled", oisLookupEnabled ? null : false)
                .set("certificate", OIS_CERTIFICATE.equals(oisCertificate) ? null : oisCertificate)
                .set("lookupByAccountName", oisLookupByAccountName ? null : false)
                .set("caBundle", oisCaBundle)
                .set("insecure", oisInsecure ? true : null)
                .set("credentials", credentials)
                .toMap();
    }

    private static List<String> oisCredentialLines(String text) {
        List<String> lines = new ArrayList<>();
        for (String line : getIfNull(text, "").split("\\R")) {
            String words = String.join(" ", line.trim().split("\\s+"));
            if (!words.isEmpty()) {
                lines.add(words);
            }
        }
        return lines;
    }

    private static String oisCredentialProblem(String[] words) {
        if (words.length < 2) {
            return "names no A2A key, account or user and is not switched off";
        }
        if (words.length == 2 && OIS_CREDENTIAL_OFF.equals(words[1])) {
            return null;
        }
        TreeSet<String> seen = new TreeSet<>();
        for (int i = 1; i < words.length; i++) {
            int equals = words[i].indexOf('=');
            String key = equals < 0 ? words[i] : words[i].substring(0, equals);
            if (equals < 0 || equals == words[i].length() - 1 || !OIS_CREDENTIAL_KEYS.contains(key)) {
                return "holds '" + words[i] + "', which is not apiKey=, account= or username= with a value";
            }
            if (!seen.add(key)) {
                return "sets " + key + " twice";
            }
        }
        return null;
    }

    private static Object oisCredential(String[] words) {
        if (OIS_CREDENTIAL_OFF.equals(words[1])) {
            return false;
        }
        Map<String, Object> given = new LinkedHashMap<>();
        for (int i = 1; i < words.length; i++) {
            int equals = words[i].indexOf('=');
            given.put(words[i].substring(0, equals), words[i].substring(equals + 1));
        }
        if (given.size() == 1 && given.containsKey("apiKey")) {
            return given.get("apiKey");
        }
        Map<String, Object> ordered = new LinkedHashMap<>();
        for (String key : OIS_CREDENTIAL_KEYS) {
            if (given.containsKey(key)) {
                ordered.put(key, given.get(key));
            }
        }
        return ordered;
    }

    private static String host(String url) {
        try {
            return url == null ? null : URI.create(url).getHost();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
