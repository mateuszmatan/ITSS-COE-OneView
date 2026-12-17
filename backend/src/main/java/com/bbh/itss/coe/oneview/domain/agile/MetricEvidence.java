package com.bbh.itss.coe.oneview.domain.agile;

import java.util.regex.Pattern;

import static java.util.Locale.ROOT;
import static org.apache.commons.lang3.StringUtils.trimToEmpty;
import static org.apache.commons.lang3.StringUtils.trimToNull;

public record MetricEvidence(String label, String url) {

    private static final Pattern EXCEL = Pattern.compile(":x:|\\.xlsx|excel");
    private static final Pattern POWER_POINT = Pattern.compile(":p:|\\.pptx");
    private static final Pattern WORD = Pattern.compile(":w:|\\.docx");

    public MetricEvidence {
        label = trimToNull(label);
        url = trimToEmpty(url);
    }

    public String type() {
        String address = url.toLowerCase(ROOT);
        if (address.contains("powerbi.com")) {
            return "Power BI";
        }
        if (address.contains("grafana") || address.contains("/d-solo/")) {
            return "Grafana";
        }
        if (address.contains("sonar")) {
            return "SonarQube";
        }
        if (address.contains("jenkins")) {
            return "Jenkins";
        }
        if (address.contains("confluence") || address.contains("/wiki/")) {
            return "Confluence";
        }
        if (address.contains("jira") || address.contains("/browse/") || address.contains("rapidview")) {
            return "Jira";
        }
        if (address.contains("forms.office.com") || address.contains("forms.microsoft.com")) {
            return "Forms";
        }
        if (address.contains("sharepoint.com") || address.contains("onedrive")) {
            return office(address);
        }
        return "Link";
    }

    public String named() {
        return label == null ? type() : label;
    }

    public String described() {
        return label == null ? url : label + ": " + url;
    }

    private static String office(String address) {
        if (EXCEL.matcher(address).find()) {
            return "Excel";
        }
        if (POWER_POINT.matcher(address).find()) {
            return "PowerPoint";
        }
        return WORD.matcher(address).find() ? "Word" : "SharePoint";
    }
}
