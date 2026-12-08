package com.bbh.itss.coe.oneview.domain.pipeline;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.stream.Stream;

@RequiredArgsConstructor
public enum PipelineType {
    FULL("Full", "devSecOpsPipeline", "full", ""),
    SECURITY("Security", "devSecOpsSecurityPipeline", "security", "security"),
    EXTENDED("Extended", "devSecOpsExtendedPipeline", "extended", "extended"),
    SAST("SAST scanning", "devSecOpsSASTScanningPipeline", "sast", "sast"),
    NEXUS_IQ("Nexus IQ GoldenFix", "devSecOpsNexusIqGoldenFixPipeline", "nexusiq", "nexusiq");

    public static final List<String> STATIC_STEPS = List.of("unitTests", "dependenciesScan", "sast", "sonarQube");
    public static final List<String> EXTENDED_STEPS =
            List.of("lowerRegionDeployment", "regressionTests", "smokeTests", "performanceTests", "dast");
    public static final List<String> GATE_STEPS = Stream.concat(STATIC_STEPS.stream(), EXTENDED_STEPS.stream()).toList();

    @Getter
    private final String label;
    @Getter
    private final String entryPoint;
    @Getter
    private final String variant;
    private final String projectTagSuffix;

    public String influxProjectTag(String influxProject) {
        return influxProject + projectTagSuffix;
    }

    public List<String> gateSteps() {
        return switch (this) {
            case FULL -> GATE_STEPS;
            case SECURITY -> STATIC_STEPS;
            case EXTENDED -> EXTENDED_STEPS;
            case SAST -> List.of("sast");
            case NEXUS_IQ -> List.of("dependenciesScan");
        };
    }
}
