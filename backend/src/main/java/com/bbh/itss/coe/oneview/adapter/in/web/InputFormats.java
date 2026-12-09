package com.bbh.itss.coe.oneview.adapter.in.web;

import lombok.NoArgsConstructor;

import static lombok.AccessLevel.PRIVATE;

@NoArgsConstructor(access = PRIVATE)
final class InputFormats {

    static final String URL = "^(https?://[^\\s$`\"\\\\]+)?$";
    static final String URL_MESSAGE = "must be an http or https URL without spaces, double quotes, backslashes, $"
            + " or backticks";
    static final String HOST = "^[A-Za-z0-9.-]*$";
    static final String HOST_MESSAGE = "must be a host name";
    static final String OIS_CERTIFICATE = "^[A-Za-z0-9._-]*$";
    static final String OIS_CERTIFICATE_MESSAGE = "must be the base name of the certificate files: letters, digits,"
            + " dots, underscores and hyphens";
    static final String OIS_CA_BUNDLE = "^[^'\\r\\n]*$";
    static final String OIS_CA_BUNDLE_MESSAGE = "must be the path of a file, without a single quote or a line break";
    static final String SHELL_SAFE = "^[A-Za-z0-9._/*+@:=,~-]*$";
    static final String SHELL_SAFE_MESSAGE = "may contain letters, digits and . _ / * + @ : = , ~ - only:"
            + " the library puts it unquoted into a shell command";
    static final String SHELL_SAFE_URL = "^(https?://[A-Za-z0-9._/+@:=,~%-]+)?$";
    static final String SHELL_SAFE_URL_MESSAGE = "must be an http or https URL with letters, digits and"
            + " . _ / + @ : = , ~ % - only: the library puts it unquoted into a shell command";
    static final String PLUGIN_REPOSITORY = SHELL_SAFE_URL;
    static final String PLUGIN_REPOSITORY_MESSAGE = "must be an http or https URL with letters, digits and"
            + " . _ / + @ : = , ~ % - only: the library writes it into a Gradle init script and a Maven settings file";
    static final String DELIVERY_URL = "^(https?://[^\\s'\"`$\\\\]+)?$";
    static final String DELIVERY_URL_MESSAGE = "must be an http or https URL without spaces, quotes, backslashes, $"
            + " or backticks";
    static final String POWERSHELL_PATH = "^[A-Za-z0-9._/\\\\-]*$";
    static final String POWERSHELL_PATH_MESSAGE = "may contain letters, digits and . _ / \\ - only:"
            + " the library runs it unquoted in PowerShell";
    static final String IMAGE_TAG = "^[A-Za-z0-9._:/@+-]*$";
    static final String IMAGE_TAG_MESSAGE = "may contain letters, digits and . _ : / @ + - only, like the tags the"
            + " library copies from the security pipeline";
    static final String FOLDER = "^[^,']{1,300}$";
    static final String FOLDER_MESSAGE = "one folder per entry, without commas or quotes";
    static final String JOB_PATH = "^((?!.*\\.\\.)[A-Za-z0-9._ /-]+)?$";
    static final String JOB_PATH_MESSAGE = "must be a Jenkins job path such as DevSecOps/CertScanner-extended,"
            + " with letters, digits, spaces and . _ / - but no '..'";
    static final String GIT_URL = "^(https?://\\S+|ssh://\\S+|git@\\S+)?$";
    static final String MODULE = "^[A-Za-z0-9._/-]{1,100}$";
    static final String MODULE_MESSAGE = "must be a module folder name";
    static final String RELATIVE_FOLDER = "^(?![/\\\\])(?![A-Za-z]:)(?!.*\\.\\.)[^'\"\\p{Cntrl}]*$";
    static final String RELATIVE_FOLDER_MESSAGE = "must be a folder relative to the repository root, without '..'"
            + " or quotes";
    static final String ABSOLUTE_FOLDER = "^((/|[A-Za-z]:[/\\\\]|\\\\\\\\)[^'\"\\p{Cntrl}]*)?$";
    static final String ABSOLUTE_FOLDER_MESSAGE = "must be an absolute folder such as /opt/node-20 or"
            + " C:\\Program Files\\nodejs, without quotes";
    static final String TOOL_PATH = "^((/|[A-Za-z]:[/\\\\]|\\\\\\\\|%[A-Za-z_][A-Za-z0-9_()]*%|\\$\\{?[A-Za-z_][A-Za-z0-9_]*}?)"
            + "[^'\"\\p{Cntrl}]*)?$";
    static final String TOOL_PATH_MESSAGE = "must be the absolute folder of the tool or its file, such as"
            + " C:\\Program Files\\dotnet, %ProgramFiles%\\dotnet or /usr/lib64/dotnet, without quotes";
    static final String REPOSITORY_PATH = "^(?!/)(?!(.*/)?\\.\\.(/|$))[A-Za-z0-9._/*+@:=,~-]*$";
    static final String REPOSITORY_PATH_MESSAGE = "must be a path relative to the repository root such as"
            + " gradle/libs.versions.toml, with letters, digits and . _ / * + @ : = , ~ - only and no '..' folder";
    static final String REPOSITORY_FILE = "^(?!.*/$).*$";
    static final String REPOSITORY_FILE_MESSAGE = "must name the file, such as platform/pom.xml, not its folder";
    static final String COMMAND = "^[^\\p{Cntrl}]*$";
    static final String COMMAND_MESSAGE = "one command per entry, without line breaks or other control characters";
    static final String ENVIRONMENT = "^[A-Za-z_][A-Za-z0-9_+]*=.*$";
    static final String ENVIRONMENT_MESSAGE = "write each variable as NAME=value";
    static final String NO_QUOTES = "^[^'\"\\p{Cntrl}]*$";
    static final String NO_QUOTES_MESSAGE = "must not contain quotes";
    static final String NO_WHITESPACE = "^\\S*$";
    static final String NO_WHITESPACE_MESSAGE = "must not contain whitespace";
    static final String AGENT_LABEL = "^[^,\\p{Cntrl}]{1,100}$";
    static final String AGENT_LABEL_MESSAGE = "must be a Jenkins label or label expression such as linux && docker,"
            + " without commas";
    static final String GATE_STEP = "^(unitTests|dependenciesScan|sast|sonarQube|lowerRegionDeployment|regressionTests"
            + "|smokeTests|performanceTests|dast)$";
    static final String GATE_STEP_MESSAGE = "must be a step the release gate asks for: unitTests, dependenciesScan,"
            + " sast, sonarQube, lowerRegionDeployment, regressionTests, smokeTests, performanceTests or dast";
}
