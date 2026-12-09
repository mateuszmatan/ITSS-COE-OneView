package com.bbh.itss.coe.oneview.domain.catalog;

import com.bbh.itss.coe.oneview.domain.shared.ConfigTree;
import lombok.Builder;

import static org.apache.commons.lang3.StringUtils.trimToNull;

@Builder
public record DotnetTools(String dotnet, String msbuild, String nuget, String vstest, String mstest, String nunit,
                          String xunit, String opencover, String dotcover, String sonarScanner) {

    public static final DotnetTools NONE = builder().build();
    public static final String OF_THE_SERVICE = "build.dotnet.";
    public static final String OF_THE_LIBRARY = "tools.dotnet.";

    public DotnetTools {
        dotnet = trimToNull(dotnet);
        msbuild = trimToNull(msbuild);
        nuget = trimToNull(nuget);
        vstest = trimToNull(vstest);
        mstest = trimToNull(mstest);
        nunit = trimToNull(nunit);
        xunit = trimToNull(xunit);
        opencover = trimToNull(opencover);
        dotcover = trimToNull(dotcover);
        sonarScanner = trimToNull(sonarScanner);
    }

    public void writeTo(ConfigTree config, String block) {
        config.set(block + "dotnetPath", dotnet)
                .set(block + "msbuildPath", msbuild)
                .set(block + "nugetPath", nuget)
                .set(block + "vstestPath", vstest)
                .set(block + "mstestPath", mstest)
                .set(block + "nunitPath", nunit)
                .set(block + "xunitPath", xunit)
                .set(block + "opencoverPath", opencover)
                .set(block + "dotcoverPath", dotcover)
                .set(block + "sonarScannerPath", sonarScanner);
    }
}
