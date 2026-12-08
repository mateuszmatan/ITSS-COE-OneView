package com.bbh.itss.coe.oneview.domain.catalog;

public enum BuildTool {
    GRADLE, MAVEN, FLUTTER, LIQUIBASE, DOTNET, SQL, NPM, PIP, ANDROID, IOS, MSBUILD;

    public static boolean needsTasks(BuildTool tool) {
        return tool == GRADLE || tool == MAVEN || tool == ANDROID;
    }

    public static boolean needsJdk(BuildTool tool) {
        return tool != LIQUIBASE && !dotnet(tool) && tool != SQL && !scripted(tool);
    }

    public static boolean database(BuildTool tool) {
        return tool == LIQUIBASE || tool == SQL;
    }

    public static boolean scripted(BuildTool tool) {
        return tool == NPM || tool == PIP || tool == IOS;
    }

    public static boolean dotnet(BuildTool tool) {
        return tool == DOTNET || tool == MSBUILD;
    }

    public static boolean liquibaseStep(BuildTool tool) {
        return tool == GRADLE || tool == MAVEN || tool == ANDROID || dotnet(tool);
    }

    public static boolean liquibaseCompileStep(BuildTool tool) {
        return tool == GRADLE || tool == MAVEN || tool == ANDROID;
    }

    public static BuildTool commandsOf(BuildTool tool) {
        return tool == ANDROID ? GRADLE : tool == SQL ? LIQUIBASE : tool == MSBUILD ? DOTNET : tool;
    }
}
