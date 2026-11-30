package com.bbh.itss.coe.oneview.adapter.out.jenkins;

import com.bbh.itss.coe.oneview.domain.jenkins.FolderLibrary;
import com.bbh.itss.coe.oneview.domain.jenkins.JenkinsJobSpec;
import com.bbh.itss.coe.oneview.domain.jenkins.JobKind;
import lombok.NoArgsConstructor;

import static lombok.AccessLevel.PRIVATE;

/** The config.xml of the Jenkins jobs and folders OneView creates. */
@NoArgsConstructor(access = PRIVATE)
final class JenkinsConfigXml {

    /** An empty folder, for the folders of a new job that Jenkins does not have yet. */
    static final String FOLDER = "<?xml version='1.1' encoding='UTF-8'?>\n"
            + "<com.cloudbees.hudson.plugins.folder.Folder>\n<description>Created by ITSS COE OneView</description>\n"
            + "</com.cloudbees.hudson.plugins.folder.Folder>\n";
    private static final String MULTIBRANCH = "org.jenkinsci.plugins.workflow.multibranch.WorkflowMultiBranchProject";
    private static final String OWNER = "<owner class=\"" + MULTIBRANCH + "\" reference=\"../..\"/>";

    /** Writes the config.xml of the job to create. */
    static String write(JenkinsJobSpec job) {
        return job.kind() == JobKind.MULTIBRANCH ? multibranch(job) : pipeline(job);
    }

    private static String pipeline(JenkinsJobSpec job) {
        return new StringBuilder("<?xml version='1.1' encoding='UTF-8'?>\n<flow-definition>\n")
                .append(element("description", job.description()))
                .append("<keepDependencies>false</keepDependencies>\n<properties>\n")
                .append("<org.jenkinsci.plugins.workflow.job.properties.PipelineTriggersJobProperty>\n<triggers>\n")
                .append("<hudson.triggers.SCMTrigger>\n").append(element("spec", job.pollSchedule()))
                .append("<ignorePostCommitHooks>false</ignorePostCommitHooks>\n</hudson.triggers.SCMTrigger>\n")
                .append("</triggers>\n</org.jenkinsci.plugins.workflow.job.properties.PipelineTriggersJobProperty>\n")
                .append("</properties>\n")
                .append("<definition class=\"org.jenkinsci.plugins.workflow.cps.CpsScmFlowDefinition\">\n")
                .append("<scm class=\"hudson.plugins.git.GitSCM\">\n<configVersion>2</configVersion>\n")
                .append("<userRemoteConfigs>\n<hudson.plugins.git.UserRemoteConfig>\n")
                .append(element("url", job.repositoryUrl())).append(optional("credentialsId", job.credentialsId()))
                .append("</hudson.plugins.git.UserRemoteConfig>\n</userRemoteConfigs>\n")
                .append("<branches>\n<hudson.plugins.git.BranchSpec>\n").append(element("name", "*/" + job.branch()))
                .append("</hudson.plugins.git.BranchSpec>\n</branches>\n")
                .append("<doGenerateSubmoduleConfigurations>false</doGenerateSubmoduleConfigurations>\n")
                .append("<submoduleCfg class=\"empty-list\"/>\n<extensions/>\n</scm>\n")
                .append(element("scriptPath", job.scriptPath())).append("<lightweight>true</lightweight>\n")
                .append("</definition>\n<triggers/>\n<disabled>false</disabled>\n</flow-definition>\n").toString();
    }

    private static String multibranch(JenkinsJobSpec job) {
        return "<?xml version='1.1' encoding='UTF-8'?>\n<" + MULTIBRANCH + ">\n<actions/>\n"
                + element("description", job.description())
                + "<properties>\n" + library(job.library()) + "</properties>\n"
                + "<folderViews class=\"jenkins.branch.MultiBranchProjectViewHolder\">\n" + OWNER + "\n</folderViews>\n"
                + "<healthMetrics/>\n"
                + "<icon class=\"jenkins.branch.MetadataActionFolderIcon\">\n" + OWNER + "\n</icon>\n"
                + "<orphanedItemStrategy"
                + " class=\"com.cloudbees.hudson.plugins.folder.computed.DefaultOrphanedItemStrategy\">\n"
                + "<pruneDeadBranches>true</pruneDeadBranches>\n<daysToKeep>-1</daysToKeep>\n"
                + "<numToKeep>-1</numToKeep>\n</orphanedItemStrategy>\n"
                + "<triggers>\n<com.cloudbees.hudson.plugins.folder.computed.PeriodicFolderTrigger>\n"
                + "<spec>* * * * *</spec>\n"
                + element("interval", String.valueOf(job.scanIntervalMinutes() * 60_000L))
                + "</com.cloudbees.hudson.plugins.folder.computed.PeriodicFolderTrigger>\n</triggers>\n"
                + "<disabled>false</disabled>\n"
                + "<sources class=\"jenkins.branch.MultiBranchProject$BranchSourceList\">\n<data>\n"
                + "<jenkins.branch.BranchSource>\n<source class=\"jenkins.plugins.git.GitSCMSource\">\n"
                + "<id>oneview</id>\n" + element("remote", job.repositoryUrl())
                + optional("credentialsId", job.credentialsId())
                + "<traits>\n<jenkins.plugins.git.traits.BranchDiscoveryTrait/>\n</traits>\n</source>\n"
                + "<strategy class=\"jenkins.branch.DefaultBranchPropertyStrategy\">\n"
                + "<properties class=\"empty-list\"/>\n</strategy>\n</jenkins.branch.BranchSource>\n</data>\n"
                + OWNER + "\n</sources>\n"
                + "<factory class=\"org.jenkinsci.plugins.workflow.multibranch.WorkflowBranchProjectFactory\">\n"
                + OWNER + "\n" + element("scriptPath", job.scriptPath()) + "</factory>\n</" + MULTIBRANCH + ">\n";
    }

    private static String library(FolderLibrary library) {
        if (library == null) {
            return "";
        }
        return "<org.jenkinsci.plugins.workflow.libs.FolderLibraries>\n<libraries>\n"
                + "<org.jenkinsci.plugins.workflow.libs.LibraryConfiguration>\n" + element("name", library.name())
                + "<retriever class=\"org.jenkinsci.plugins.workflow.libs.SCMSourceRetriever\">\n"
                + "<scm class=\"jenkins.plugins.git.GitSCMSource\">\n<id>oneview-library</id>\n"
                + element("remote", library.repositoryUrl()) + optional("credentialsId", library.credentialsId())
                + "<traits>\n<jenkins.plugins.git.traits.BranchDiscoveryTrait/>\n</traits>\n</scm>\n</retriever>\n"
                + element("defaultVersion", library.version())
                + "<implicit>false</implicit>\n<allowVersionOverride>true</allowVersionOverride>\n"
                + "<includeInChangesets>false</includeInChangesets>\n"
                + "</org.jenkinsci.plugins.workflow.libs.LibraryConfiguration>\n</libraries>\n"
                + "</org.jenkinsci.plugins.workflow.libs.FolderLibraries>\n";
    }

    private static String optional(String name, String value) {
        return value == null ? "" : element(name, value);
    }

    private static String element(String name, String value) {
        return "<" + name + ">" + escape(value) + "</" + name + ">\n";
    }

    /** Escapes text for XML 1.1 and drops the control characters XML cannot carry. */
    static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder escaped = new StringBuilder();
        value.codePoints().forEach(point -> {
            switch (point) {
                case '&' -> escaped.append("&amp;");
                case '<' -> escaped.append("&lt;");
                case '>' -> escaped.append("&gt;");
                case '"' -> escaped.append("&quot;");
                case '\'' -> escaped.append("&apos;");
                default -> {
                    if (point >= 0x20 || point == '\n' || point == '\t') {
                        escaped.appendCodePoint(point);
                    }
                }
            }
        });
        return escaped.toString();
    }
}
