package com.bbh.itss.coe.oneview.domain.catalog

import com.bbh.itss.coe.oneview.domain.shared.ConfigTree
import spock.lang.Specification

import static com.bbh.itss.coe.oneview.domain.catalog.DotnetTools.NONE
import static com.bbh.itss.coe.oneview.domain.catalog.DotnetTools.OF_THE_LIBRARY
import static com.bbh.itss.coe.oneview.domain.catalog.DotnetTools.OF_THE_SERVICE

class DotnetToolsSpec extends Specification {

    static final DotnetTools FULL = new DotnetTools('C:\\Program Files\\dotnet', 'C:\\BuildTools\\MSBuild\\Current\\Bin',
            'C:\\tools\\nuget', 'C:\\BuildTools\\TestPlatform', 'C:\\VS\\MSTest.exe', 'C:\\tools\\nunit',
            'C:\\tools\\xunit', 'C:\\tools\\opencover', 'C:\\tools\\dotcover', 'C:\\tools\\sonar-scanner-msbuild')

    def "the paths of the .NET tools are trimmed and a blank one is no path"() {
        expect:
        new DotnetTools(' /usr/lib64/dotnet ', ' ', '', null, null, null, null, null, null, ' /opt/sonar ') ==
                DotnetTools.builder().dotnet('/usr/lib64/dotnet').sonarScanner('/opt/sonar').build()
        new DotnetTools(*([' '] * 10)) == NONE
    }

    def "every path is written with the key the library reads, under #block"() {
        given:
        def config = new ConfigTree()

        when:
        FULL.writeTo(config, block)

        then:
        at(config.toMap(), block) == [dotnetPath      : 'C:\\Program Files\\dotnet',
                                      msbuildPath     : 'C:\\BuildTools\\MSBuild\\Current\\Bin',
                                      nugetPath       : 'C:\\tools\\nuget',
                                      vstestPath      : 'C:\\BuildTools\\TestPlatform',
                                      mstestPath      : 'C:\\VS\\MSTest.exe',
                                      nunitPath       : 'C:\\tools\\nunit',
                                      xunitPath       : 'C:\\tools\\xunit',
                                      opencoverPath   : 'C:\\tools\\opencover',
                                      dotcoverPath    : 'C:\\tools\\dotcover',
                                      sonarScannerPath: 'C:\\tools\\sonar-scanner-msbuild']

        where:
        block << [OF_THE_SERVICE, OF_THE_LIBRARY]
    }

    def "tools without a path write nothing, and one path writes only its key"() {
        given:
        def none = new ConfigTree()
        def one = new ConfigTree()

        when:
        NONE.writeTo(none, OF_THE_SERVICE)
        DotnetTools.builder().msbuild('D:\\MSBuild').build().writeTo(one, OF_THE_LIBRARY)

        then:
        none.toMap() == [:]
        one.toMap() == [tools: [dotnet: [msbuildPath: 'D:\\MSBuild']]]
    }

    private static Map at(Map config, String block) {
        block.tokenize('.').inject(config) { Map node, String key -> node[key] as Map }
    }
}
