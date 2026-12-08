package com.bbh.itss.coe.oneview.domain.catalog;

import com.bbh.itss.coe.oneview.domain.shared.ConfigTree;
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.Builder;

import java.util.List;

import static com.bbh.itss.coe.oneview.domain.catalog.BuildTool.LIQUIBASE;
import static com.bbh.itss.coe.oneview.domain.catalog.BuildTool.MAVEN;
import static com.bbh.itss.coe.oneview.domain.catalog.ToolCommand.NONE;
import static com.bbh.itss.coe.oneview.domain.shared.StoredList.LINES_2000;
import static com.bbh.itss.coe.oneview.domain.shared.Text.clean;
import static java.util.Locale.ROOT;
import static org.apache.commons.lang3.BooleanUtils.isNotFalse;
import static org.apache.commons.lang3.BooleanUtils.isTrue;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;
import static org.apache.commons.lang3.StringUtils.lowerCase;
import static org.apache.commons.lang3.StringUtils.trim;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@Builder
public record AppScanSettings(String applicationId, List<String> includedDirs, List<String> excludedDirs,
                              Boolean compile, Boolean sourceCodeOnly, Boolean useConfigFile, Boolean insecureTls,
                              String clientPath, ToolCommand compileCommand, Boolean dastEnabled, String dastTargetUrl,
                              String dastPresenceId, String scanName, ToolCommand liquibaseCompileCommand,
                              Integer pollTimeoutMinutes, Integer pollIntervalSeconds, String clientLinuxUrl,
                              String clientWindowsUrl) {

    public AppScanSettings {
        applicationId = lowerCase(trim(applicationId), ROOT);
        includedDirs = clean(includedDirs);
        excludedDirs = clean(excludedDirs);
        compile = isNotFalse(compile);
        sourceCodeOnly = isTrue(sourceCodeOnly);
        useConfigFile = isTrue(useConfigFile);
        insecureTls = isTrue(insecureTls);
        clientPath = trimToNull(clientPath);
        compileCommand = getIfNull(compileCommand, NONE);
        dastEnabled = isTrue(dastEnabled);
        dastTargetUrl = trimToNull(dastTargetUrl);
        dastPresenceId = trimToNull(dastPresenceId);
        scanName = trimToNull(scanName);
        liquibaseCompileCommand = getIfNull(liquibaseCompileCommand, NONE);
        clientLinuxUrl = trimToNull(clientLinuxUrl);
        clientWindowsUrl = trimToNull(clientWindowsUrl);
    }

    public AppScanSettings(String applicationId, List<String> includedDirs, List<String> excludedDirs,
                           Boolean compile, Boolean sourceCodeOnly, Boolean useConfigFile, Boolean insecureTls,
                           String clientPath, ToolCommand compileCommand, Boolean dastEnabled, String dastTargetUrl,
                           String dastPresenceId, String scanName) {
        this(applicationId, includedDirs, excludedDirs, compile, sourceCodeOnly, useConfigFile, insecureTls, clientPath,
                compileCommand, dastEnabled, dastTargetUrl, dastPresenceId, scanName, NONE);
    }

    public AppScanSettings(String applicationId, List<String> includedDirs, List<String> excludedDirs,
                           Boolean compile, Boolean sourceCodeOnly, Boolean useConfigFile, Boolean insecureTls,
                           String clientPath, ToolCommand compileCommand, Boolean dastEnabled, String dastTargetUrl,
                           String dastPresenceId, String scanName, ToolCommand liquibaseCompileCommand) {
        this(applicationId, includedDirs, excludedDirs, compile, sourceCodeOnly, useConfigFile, insecureTls, clientPath,
                compileCommand, dastEnabled, dastTargetUrl, dastPresenceId, scanName, liquibaseCompileCommand, null,
                null, null, null);
    }

    public static AppScanSettings of(String applicationId) {
        return builder().applicationId(applicationId).build();
    }

    public void writeTo(ConfigTree config, BuildTool tool) {
        config.set("appId", applicationId)
                .set("includedDirs", String.join(",", includedDirs))
                .set("excludedDirs", String.join(",", excludedDirs))
                .set("appscanPath", clientPath)
                .set("asoc.doCompile", compile ? null : false)
                .flag("asoc.sourceCodeOnly", sourceCodeOnly)
                .flag("asoc.useAppScanConfig", useConfigFile)
                .flag("asoc.insecureTls", insecureTls)
                .set("asoc.pollTimeoutMin", pollTimeoutMinutes)
                .set("asoc.pollIntervalSec", pollIntervalSeconds);
        compileCommand.writeTo(config, "asoc", tool);
        if (BuildTool.liquibaseCompileStep(tool)) {
            liquibaseCompileCommand.writeTo(config, "asoc", LIQUIBASE);
        }
        config.set("sast.scanName", scanName)
                .set("dast.enabled", dastEnabled)
                .set("dast.targetUrl", dastTargetUrl)
                .set("dast.presenceId", dastPresenceId)
                .set("saClientUtil.Linux", clientLinuxUrl)
                .set("saClientUtil.Windows", clientWindowsUrl);
    }

    public void validate(ValidationProblems problems, BuildTool tool) {
        problems.require("applicationId", trimToNull(applicationId), "is required");
        if (dastEnabled && dastTargetUrl == null) {
            problems.add("dastTargetUrl", "is required when DAST is enabled");
        }
        if (compile && BuildTool.needsTasks(tool) && !compileCommand.isEmpty() && compileCommand.tasks().isEmpty()) {
            problems.add("compileCommand.tasks", tool == MAVEN
                    ? "add the Maven goals that compile the code for the scan, or clear the command to use the build goals"
                    : "add the Gradle tasks that compile the code for the scan, or clear the command to use the build tasks");
        }
        LINES_2000.check(problems, "includedDirs", includedDirs);
        LINES_2000.check(problems, "excludedDirs", excludedDirs);
        compileCommand.validate(problems.at("compileCommand"));
        compileCommand.validateScripted(problems.at("compileCommand"), "asoc", tool);
        liquibaseCompileCommand.validateLiquibaseStep(problems.at("liquibaseCompileCommand"), tool,
                BuildTool.liquibaseCompileStep(tool),
                "the library runs a Liquibase step of the scan only after a Gradle, Android or Maven compile");
    }
}
