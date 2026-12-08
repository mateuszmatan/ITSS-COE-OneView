package com.bbh.itss.coe.oneview.domain.catalog;

import com.bbh.itss.coe.oneview.domain.shared.ConfigTree;
import com.bbh.itss.coe.oneview.domain.shared.ValidationProblems;
import lombok.Builder;

import java.util.List;

import static com.bbh.itss.coe.oneview.domain.catalog.BuildTool.FLUTTER;
import static com.bbh.itss.coe.oneview.domain.catalog.BuildTool.NPM;
import static com.bbh.itss.coe.oneview.domain.catalog.ToolCommand.environmentMap;
import static com.bbh.itss.coe.oneview.domain.shared.StoredList.LINES_2000;
import static com.bbh.itss.coe.oneview.domain.shared.StoredList.LINES_4000;
import static com.bbh.itss.coe.oneview.domain.shared.Text.relativePath;
import static com.bbh.itss.coe.oneview.domain.shared.Text.trimmed;
import static java.lang.Boolean.FALSE;
import static org.apache.commons.lang3.BooleanUtils.isTrue;
import static org.apache.commons.lang3.StringUtils.trimToNull;

@Builder
public record NodeBuildSettings(Boolean enabled, String directory, List<String> commands, String installationName,
                                String nodePath, List<String> environment, String registry, String npmrcCredentialsId,
                                Integer timeoutMinutes, Boolean nexusIqScan) {

    public static final NodeBuildSettings NONE = builder().build();

    public NodeBuildSettings {
        enabled = isTrue(enabled);
        directory = relativePath(directory);
        commands = trimmed(commands);
        installationName = trimToNull(installationName);
        nodePath = trimToNull(nodePath);
        environment = trimmed(environment);
        registry = trimToNull(registry);
        npmrcCredentialsId = trimToNull(npmrcCredentialsId);
        nexusIqScan = FALSE.equals(nexusIqScan) ? FALSE : null;
    }

    public void writeTo(ConfigTree config) {
        writeTo(config, null);
    }

    public void writeTo(ConfigTree config, BuildTool tool) {
        if (!enabled && tool != NPM) {
            return;
        }
        config.flag("build.node.enabled", enabled)
                .set("build.node.dir", directory)
                .set("build.node.commands", commands)
                .set("build.node.installationName", installationName)
                .set("build.node.nodePath", nodePath)
                .set("build.node.env", environmentMap(environment))
                .set("build.node.registry", registry)
                .set("build.node.npmrcCredentialsId", npmrcCredentialsId)
                .set("build.node.timeoutMin", timeoutMinutes)
                .set("build.node.nexusIqScan", nexusIqScan);
    }

    public void validate(ValidationProblems problems, BuildTool tool) {
        LINES_4000.check(problems, "commands", commands);
        LINES_2000.check(problems, "environment", environment);
        if (!enabled && tool != NPM) {
            return;
        }
        if (tool == FLUTTER && enabled) {
            problems.add("enabled",
                    "must be off for Flutter: a Flutter build has no Gradle or Maven stage for the Node.js build to run before");
        }
        if (installationName != null && nodePath != null) {
            problems.add("nodePath", "give the Node.js installation or its home on the agent, not both");
        }
        if (directory != null
                && (directory.matches("([/\\\\]|[A-Za-z]:).*") || List.of(directory.split("[/\\\\]")).contains(".."))) {
            problems.add("directory", "must be a folder relative to the repository root, without '..'");
        }
    }
}
