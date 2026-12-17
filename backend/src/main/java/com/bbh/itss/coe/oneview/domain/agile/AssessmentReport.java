package com.bbh.itss.coe.oneview.domain.agile;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;

import static java.time.ZoneOffset.UTC;
import static java.util.stream.Collectors.joining;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;

public record AssessmentReport(String team, String product, MaturityAssessment assessment,
                               Participation participation, MaturityScore score, MaturityAnalysis analysis,
                               MetricsSummary metrics, LocalDate generatedOn, boolean texts) {

    public static final String DRAFT = "DRAFT - generated automatically, needs coach review";
    public static final String NO_METRICS = "no metrics linked yet";
    private static final Pattern UNSAFE = Pattern.compile("[\\\\/:*?\"<>|\\p{Cntrl}]");

    public AssessmentReport {
        metrics = getIfNull(metrics, MetricsSummary.NONE);
    }

    public String fileName(DocumentKind kind) {
        String safe = UNSAFE.matcher(team).replaceAll("-");
        return switch (kind) {
            case XLSX -> "Agile maturity self-assessment - " + safe + " team.xlsx";
            case DOCX -> safe + " summary brief - DRAFT.docx";
            case PPTX -> "Agile maturity report - " + safe + " - DRAFT.pptx";
        };
    }

    public Map<DocumentKind, String> fileNames() {
        Map<DocumentKind, String> names = new EnumMap<>(DocumentKind.class);
        for (DocumentKind kind : DocumentKind.values()) {
            names.put(kind, fileName(kind));
        }
        return names;
    }

    public String teamAndProduct() {
        return team.equals(product) ? team : team + " (" + product + ")";
    }

    public String responseRate() {
        return MaturityScale.share(participation.invited() == 0 ? null : participation.share());
    }

    public LocalDate startedOn() {
        return assessment.startedAt() == null ? null : LocalDate.ofInstant(assessment.startedAt(), UTC);
    }

    public String overallLabel() {
        return label(score.overallLabel());
    }

    public String subject() {
        return "Agile maturity report request - " + team + " (" + participation.responded() + "/"
                + participation.invited() + " responses, " + responseRate() + ")";
    }

    public String text(String requestedBy, String note) {
        return "Hello Agile Coaches,\n\nTeam " + teamAndProduct() + " requests the Agile maturity report.\n\n"
                + "Responses: " + participation.responded() + " of " + participation.invited() + " invited ("
                + responseRate() + ")\nOverall maturity: " + overallLabel() + " ("
                + MaturityScale.score(score.overall()) + "/4)\nWork satisfaction: "
                + MaturityScale.score(score.satisfaction()) + "/5\n\nCategory averages (0-4):\n"
                + score.categories().stream()
                .map(category -> " - " + category.category().name() + ": " + MaturityScale.score(category.average())
                        + " (" + label(category.label()) + "), I don't know "
                        + MaturityScale.share(category.unknownShare()))
                .collect(joining("\n"))
                + "\n\nStrengths: " + String.join("; ", analysis.strengthList())
                + "\nKey gaps: " + String.join("; ", analysis.gapList())
                + "\n\nMetrics implementation: "
                + (metrics.empty() ? NO_METRICS : "\n - " + String.join("\n - ", metrics.lines()))
                + (note == null ? "" : "\n\nNote from the team: " + note)
                + "\n\nAttached:\n - " + fileName(DocumentKind.XLSX) + " (initially processed data)\n - "
                + fileName(DocumentKind.DOCX) + " (draft summary brief)\n - " + fileName(DocumentKind.PPTX)
                + " (draft report)\n\nRequested by: " + requestedBy;
    }

    public static String label(String label) {
        return getIfNull(label, MaturityScale.NOT_AVAILABLE);
    }
}
