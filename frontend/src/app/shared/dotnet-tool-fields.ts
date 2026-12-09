import { Field, defaulted, mono } from '@common/shared/fields';
import { DotnetTool, DotnetTools } from '../core/models';

interface ToolField {
  key: DotnetTool;
  label: string;
  setting: string;
  file: string;
  example: string;
  use: string;
}

const VISUAL_STUDIO = 'C:\\Program Files\\Microsoft Visual Studio\\2022\\BuildTools';

const TOOLS: ToolField[] = [
  {
    key: 'dotnet',
    label: '.NET SDK',
    setting: 'dotnetPath',
    file: 'dotnet',
    example: 'C:\\Program Files\\dotnet',
    use: 'It runs the restore, the build and the unit tests of an SDK-style service, the SonarScanner for .NET and dotnet nuget push. A folder is also set as DOTNET_ROOT and put first on PATH.',
  },
  {
    key: 'msbuild',
    label: 'MSBuild',
    setting: 'msbuildPath',
    file: 'MSBuild.exe',
    example: `${VISUAL_STUDIO}\\MSBuild\\Current\\Bin`,
    use: 'It builds a .NET Framework solution, and restores its packages on an agent without nuget.exe.',
  },
  {
    key: 'nuget',
    label: 'NuGet',
    setting: 'nugetPath',
    file: 'nuget.exe',
    example: 'C:\\tools\\nuget',
    use: 'It restores the packages of a .NET Framework solution and pushes its packages to Nexus.',
  },
  {
    key: 'vstest',
    label: 'VSTest',
    setting: 'vstestPath',
    file: 'vstest.console.exe',
    example: `${VISUAL_STUDIO}\\Common7\\IDE\\CommonExtensions\\Microsoft\\TestWindow`,
    use: 'It runs the unit tests of a .NET Framework solution.',
  },
  {
    key: 'mstest',
    label: 'MSTest',
    setting: 'mstestPath',
    file: 'MSTest.exe',
    example: `${VISUAL_STUDIO}\\Common7\\IDE`,
    use: 'It runs the unit tests of a service whose test runner is mstest.',
  },
  {
    key: 'nunit',
    label: 'NUnit console',
    setting: 'nunitPath',
    file: 'nunit3-console.exe',
    example: 'C:\\tools\\NUnit.Console\\bin',
    use: 'It runs the unit tests of a service whose test runner is nunit.',
  },
  {
    key: 'xunit',
    label: 'xUnit console',
    setting: 'xunitPath',
    file: 'xunit.console.exe',
    example: 'C:\\tools\\xunit.runner.console\\tools\\net472',
    use: 'It runs the unit tests of a service whose test runner is xunit.',
  },
  {
    key: 'opencover',
    label: 'OpenCover',
    setting: 'opencoverPath',
    file: 'OpenCover.Console.exe',
    example: 'C:\\tools\\opencover',
    use: 'It measures the coverage of the unit tests of a .NET Framework solution on a Windows agent.',
  },
  {
    key: 'dotcover',
    label: 'dotCover',
    setting: 'dotcoverPath',
    file: 'dotCover.exe',
    example: 'C:\\tools\\dotCover',
    use: 'It measures the coverage of the unit tests of a service whose coverage tool is dotcover.',
  },
  {
    key: 'sonarScanner',
    label: 'SonarScanner for .NET Framework',
    setting: 'sonarScannerPath',
    file: 'SonarScanner.MSBuild.exe',
    example: 'C:\\tools\\sonar-scanner-msbuild',
    use: 'It wraps the build of a .NET Framework solution for the SonarQube analysis. An SDK-style service uses dotnet sonarscanner instead.',
  },
];

export const DOTNET_TOOL_PATH_ERROR =
  'The absolute folder of the tool or its file, such as C:\\Program Files\\dotnet, %ProgramFiles%\\dotnet or /usr/lib64/dotnet, without quotes';

const ON_THE_AGENT = 'left empty: found on the agent';

export function dotnetToolFields(
  block: 'build.dotnet' | 'tools.dotnet',
  defaults?: Partial<DotnetTools> | null,
  values?: Partial<Record<DotnetTool, string | null>>,
): Field[] {
  const ofTheService = block === 'build.dotnet';
  return TOOLS.map(({ key, label, setting, file, example, use }) => {
    const inherited = ofTheService
      ? defaulted(defaults?.[key], values?.[key], ON_THE_AGENT)
      : { placeholder: '', hint: ON_THE_AGENT };
    const order = ofTheService
      ? 'It wins over the Library default. A path that is not on the agent is logged and the Library default is tried, then the tool the agent has.'
      : 'Every .NET service without a path of its own uses it. A path that is not on the agent is logged and the tool the agent has is used.';
    return mono(key, label, `${block}.${setting}`, 6, {
      ...inherited,
      placeholder: inherited.placeholder || example,
      help: `The folder that holds ${file} on the agent, or the file itself. ${use} ${order}`,
      error: DOTNET_TOOL_PATH_ERROR,
    });
  });
}
