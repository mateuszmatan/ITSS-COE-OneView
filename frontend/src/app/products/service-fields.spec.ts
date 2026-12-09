import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AbstractControl, FormArray, FormGroup } from '@angular/forms';
import { provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';
import { PipelineSetupApi } from '../core/api';
import {
  BuildTool,
  DeployTarget,
  DiscoveredStack,
  GlobalSettings,
  Service,
  SourceInspection,
} from '../core/models';
import { wholeNumber } from '@common/shared/form-controls';
import {
  buttonOf,
  checkboxOf,
  choose,
  fieldOf,
  helpOf,
  inputOf,
  optionsOf,
  selectOf,
  text,
  unexplained,
} from '@common/testing/dom';
import {
  command,
  databaseDefaults,
  databaseService,
  databaseSettings,
  databaseTarget,
  globalSettings,
  nodeBuild,
  service,
} from '../testing/fixtures';
import {
  BADGE_TWICE,
  LIQUIBASE_STEP_SKIPPED,
  NODE_TWICE,
  ONE_APPLICATION,
  ServiceForm,
  createNexusIqApplicationForm,
  createServiceForm,
  formChangesDatabase,
  toServiceRequest,
} from './product-form-model';
import { applyLibraryDefaults } from './library-defaults';
import { ServiceFields } from './service-fields';

describe('ServiceFields', () => {
  let fixture: ComponentFixture<ServiceFields>;
  let form: ServiceForm;

  async function render(
    stored: Partial<Service> | undefined = service(),
    defaults: GlobalSettings | null = globalSettings(),
  ) {
    TestBed.configureTestingModule({ imports: [ServiceFields], providers: [provideRouter([])] });
    form = createServiceForm(stored);
    fixture = TestBed.createComponent(ServiceFields);
    fixture.componentRef.setInput('form', form);
    fixture.componentRef.setInput('productCode', 'CERT');
    fixture.componentRef.setInput('defaults', defaults);
    fixture.componentRef.setInput('autofill', autofill);
    await fixture.whenStable();
  }

  let autofill: boolean | null;
  let reads: [string, string | null][];

  beforeEach(() => {
    autofill = null;
    reads = [];
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const pane = () => page().querySelector<HTMLElement>('.pane')!;
  const hints = () => [...pane().querySelectorAll('ov-hint')].map((hint) => text(hint));

  async function open(label: string) {
    const item = [...page().querySelectorAll<HTMLButtonElement>('.rail-item')].find(
      (button) => button.querySelector('span')?.textContent?.trim() === label,
    );
    item!.click();
    await fixture.whenStable();
  }

  async function renderReading(answer: Observable<SourceInspection>, stored: Partial<Service>) {
    autofill = true;
    TestBed.configureTestingModule({
      providers: [
        {
          provide: PipelineSetupApi,
          useValue: {
            inspectSources: (repositoryUrl: string, branch: string | null) => {
              reads.push([repositoryUrl, branch]);
              return answer;
            },
          },
        },
      ],
    });
    await render(stored);
  }

  async function renderScanning(
    stack: Partial<DiscoveredStack>,
    stored: Partial<Service>,
    branch = 'main',
  ) {
    await renderReading(
      of({ stack: stack as DiscoveredStack, branch, jenkinsfilePath: null, jenkinsfile: null }),
      stored,
    );
  }

  async function scanRepository() {
    await open('Bitbucket');
    buttonOf(pane(), 'Read sources and autofill').click();
    await fixture.whenStable();
  }

  const toolCommands = () => [
    form.controls.build.controls.command.controls.tasks.value,
    form.controls.unitTests.controls.command.controls.tasks.value,
  ];

  const railLabels = () =>
    [...page().querySelectorAll('.rail-item span:not(.problem-mark)')].map(
      (label) => label.textContent?.trim() ?? '',
    );

  const SELECTS = new Set(['tool', 'target', 'stage', 'type', 'authType', 'platform']);

  function breakEveryField(control: AbstractControl, key = ''): void {
    if (control instanceof FormGroup || control instanceof FormArray) {
      Object.entries(control.controls).forEach(([name, child]) => breakEveryField(child, name));
    } else if (control.enabled && !SELECTS.has(key)) {
      if (typeof control.value === 'string') {
        control.setValue('x'.repeat(5001));
      } else if (control.hasValidator(wholeNumber)) {
        control.setValue(1.5);
      }
    }
  }

  function everything(tool: BuildTool, target: DeployTarget): Service {
    const stored = service();
    return service({
      build: { ...stored.build, tool },
      nodeBuild: nodeBuild({ enabled: true }),
      deployment: { ...stored.deployment, target },
      appScan: { ...stored.appScan, compile: true, dastEnabled: true },
      goldenFix: { ...stored.goldenFix, minThreatLevel: 7 },
      testJobs: [
        ...stored.testJobs,
        {
          ...stored.testJobs[0],
          stage: 'REGRESSION',
          name: 'remote',
          type: 'REMOTE',
          job: 'CERT/regression',
          parameters: 'ENV=rd',
          remoteJenkins: 'qa',
          pollIntervalSec: 20,
          tokenCredentialsId: 'qa-trigger-token',
          useCrumbCache: true,
        },
      ],
    });
  }

  const combinations: [BuildTool, DeployTarget][] = [
    ['GRADLE', 'VM'],
    ['MAVEN', 'VM'],
    ['MAVEN', 'OPENSHIFT'],
    ['FLUTTER', 'VM'],
    ['FLUTTER', 'OPENSHIFT'],
    ['LIQUIBASE', 'VM'],
  ];

  describe('every section', () => {
    it.each(combinations)(
      'opens each section of a %s service on %s',
      async (tool, target) => {
        await render(everything(tool, target));

        for (const label of railLabels()) {
          await open(label);
          expect(pane().querySelector('h3')?.textContent).toBe(label);
        }
        expect(railLabels()).toContain(target === 'VM' ? 'SSH targets' : 'OpenShift targets');
        expect(railLabels().includes('Flutter')).toBe(tool === 'FLUTTER');
      },
      20_000,
    );

    it.each(combinations)(
      'explains every problem of a %s service on %s',
      async (tool, target) => {
        await render(everything(tool, target));
        breakEveryField(form);
        form.markAllAsTouched();
        fixture.componentRef.setInput('submitted', true);
        await fixture.whenStable();

        const marked = [...page().querySelectorAll('.rail-item.problem span:first-of-type')];
        expect(marked.length).toBeGreaterThan(5);
        for (const label of railLabels()) {
          await open(label);
          const errors = [...pane().querySelectorAll('ov-error')].map((e) => e.textContent?.trim());
          expect(errors.every((error) => !!error)).toBe(true);
        }
      },
      45_000,
    );

    it.each(combinations)(
      'explains the fields of every section of a %s service on %s with a help text',
      async (tool, target) => {
        await render(everything(tool, target));

        for (const label of railLabels()) {
          await open(label);
          expect(unexplained(pane()), label).toEqual([]);
        }
      },
      45_000,
    );

    it('works without the Library defaults and reveals the first section with a problem', async () => {
      await render(service(), null);
      for (const label of railLabels()) {
        await open(label);
      }
      expect(fixture.componentInstance.revealFirstProblem()).toBe(false);

      form.controls.sonar.controls.command.controls.tasks.setValue('');
      expect(fixture.componentInstance.revealFirstProblem()).toBe(true);
      await fixture.whenStable();
      expect(page().querySelector('.rail-item.active span')?.textContent).toBe('SonarQube');
    }, 45_000);
  });

  describe('fields that need input', () => {
    it('names them by their labels in the order of the sections, and a rule of a list by its section', async () => {
      const app = service().nexusIqApplications[0];
      await render(service({ nexusIqApplications: [app, { ...app, application: 'cert-gui-2' }] }));
      form.patchValue({
        name: '',
        nodeBuild: { enabled: true, installationName: 'NodeJS-20', nodePath: '/opt/node-20' },
        appScan: { applicationId: '' },
      });

      expect(
        fixture.componentInstance.missing().map(({ section, label }) => `${section}: ${label}`),
      ).toEqual([
        'general: Service name',
        'build: Node.js installation',
        'build: Node.js home on the agent',
        'appScan: AppScan application ID',
        'nexusIq: Nexus IQ',
      ]);
    });

    it('opens the section of one, shows its error and puts the cursor in it, under Advanced settings too', async () => {
      await render();
      form.controls.build.controls.command.controls.label.setValue('x'.repeat(201));
      const [missing] = fixture.componentInstance.missing();

      expect(missing.label).toBe('Step label');

      fixture.componentInstance.reveal(missing);
      await fixture.whenStable();

      expect(pane().querySelector('h3')?.textContent).toBe('Build');
      expect(text(fieldOf(pane(), 'Step label')?.querySelector('ov-error'))).not.toBe('');
      expect(document.activeElement).toBe(inputOf(pane(), 'Step label'));
    });
  });

  describe('Build', () => {
    const field = (label: string) => fieldOf(pane(), label)!;

    it('starts with the build tool and how to tell it from the code, and ends with Node.js', async () => {
      await render(service({ build: { ...service().build, autoSetup: true, javaPath: null } }));
      await open('Build');
      const shown = () =>
        [...pane().querySelectorAll('ov-form-field ov-label, ov-checkbox label, h4')]
          .filter((label) => !label.closest('ov-advanced-settings'))
          .map((label) => text(label).replace(/ \(\S+\)$/, ''));

      expect(shown()).toEqual([
        'Build tool',
        'Gradle tasks',
        'Artifact path',
        'Set up the build tool automatically',
        'Node.js build (stage 0)',
        'Build the frontend with Node.js first',
      ]);
      expect(hints()[0]).toBe(
        'The code has a build.gradle or settings.gradle file and no AndroidManifest.xml · buildTool',
      );

      form.controls.build.controls.tool.setValue('MAVEN');
      await fixture.whenStable();

      expect(hints()[0]).toBe('The code has a pom.xml file · buildTool');
    });

    it.each([
      [
        'NPM',
        ['Build tool', 'Artifact path', 'Node.js build', 'Folder with package.json', 'Commands'],
      ],
      ['PIP', ['Build tool', 'Build command', 'Artifact path', 'Node.js build (stage 0)']],
      ['IOS', ['Build tool', 'Build command', 'Artifact path', 'Node.js build (stage 0)']],
      [
        'ANDROID',
        ['Build tool', 'Gradle tasks', 'Artifact path', 'Set up the build tool automatically'],
      ],
    ] as const)(
      'shows for the build tool %s the fields the library reads for it',
      async (tool, labels) => {
        await render(
          service({ build: { ...service().build, tool, autoSetup: true, javaPath: null } }),
        );
        await open('Build');
        const shown = [...pane().querySelectorAll('ov-form-field ov-label, ov-checkbox label, h4')]
          .filter((label) => !label.closest('ov-advanced-settings'))
          .map((label) => text(label).replace(/ \(\S+\)$/, ''));

        expect(shown.slice(0, labels.length)).toEqual([...labels]);
        expect(shown).not.toContain('JDK path');

        await open('SonarQube');
        const sonar = [...pane().querySelectorAll('ov-form-field ov-label')].map(text);
        expect(sonar.includes('SonarScanner flags')).toBe(tool !== 'ANDROID');
        expect(sonar.includes('Gradle tasks')).toBe(tool === 'ANDROID');
      },
    );

    const dotnetScan: Partial<DiscoveredStack> = {
      buildTool: 'DOTNET',
      deployTarget: 'VM',
      nodeBuildEnabled: false,
      summaryMessage: 'Discovered stack: DOTNET (CSHARP), Target: VM',
      resolvedParameters: [
        { field: 'buildTool', value: 'DOTNET', reason: 'Orders.sln found (C# / .NET)' },
      ],
    };
    const autoResolved = () =>
      [...pane().querySelectorAll('table.auto-resolved tbody tr')].map((row) =>
        [...row.querySelectorAll('td')].map(text),
      );

    it('shows for MSBuild the .NET commands, its hint and what it renders, and keeps it when a scan finds C# / .NET', async () => {
      await renderScanning(
        dotnetScan,
        service({
          build: {
            ...service().build,
            tool: 'MSBUILD',
            autoSetup: true,
            javaPath: null,
            command: command({ tasks: ['msbuild', 'Orders.sln', '/t:Build'] }),
          },
        }),
      );
      await open('Build');
      const shown = [...pane().querySelectorAll('ov-form-field ov-label, ov-checkbox label, h4')]
        .filter((label) => !label.closest('ov-advanced-settings'))
        .map(text);

      expect(shown.slice(0, 3)).toEqual(['Build tool', '.NET commands', 'Artifact path']);
      expect(shown).not.toContain('JDK path');
      expect(hints()[0]).toBe(
        'Classic .NET Framework 4.x code (packages.config, projects without an Sdk attribute) built with NuGet.exe and MSBuild.exe on a Windows agent · buildTool',
      );
      expect(helpOf(field('Build tool'))).toContain('Written as buildTool: msbuild.');
      expect(helpOf(field('.NET commands'))).toContain(
        'restores with NuGet.exe and builds with MSBuild.exe /t:Build',
      );
      expect(helpOf(field('Flags'))).toContain(
        'Options added to the automatic MSBuild.exe command',
      );
      expect(helpOf(field('Flags'))).toContain('not used when .NET commands are given');
      expect(helpOf(field('Step label'))).toContain('Names the given .NET commands in Jenkins');
      expect(helpOf(checkboxOf(pane(), 'Return the output').closest('ov-checkbox')!)).toContain(
        'Not used for .NET: the library prints the output of every .NET step to the build log.',
      );

      await scanRepository();

      expect(form.controls.build.controls.tool.value).toBe('MSBUILD');
      expect(form.controls.build.controls.command.controls.tasks.value).toBe(
        'msbuild Orders.sln /t:Build',
      );
      expect(text(pane())).toContain(
        'Discovered stack: DOTNET (CSHARP), Target: VM The service keeps the build tool C# / .NET Framework (MSBuild): the scan found C# / .NET code',
      );
      expect(autoResolved()).toEqual([['buildTool', 'DOTNET', 'Orders.sln found (C# / .NET)']]);

      await open('Unit tests and coverage');

      expect(helpOf(field('.NET commands'))).toContain(
        'runs the test assemblies with vstest.console.exe',
      );
      expect(helpOf(field('.NET commands'))).toContain(
        'also for one that sets no value under tests.unitTests',
      );

      await open('SonarQube');

      expect(helpOf(field('.NET commands'))).toContain('MSBuild.exe /t:Rebuild');
      expect(inputOf(pane(), 'Flags').placeholder).toBe('/d:sonar.exclusions=**/Migrations/**');
      expect(helpOf(field('Flags'))).toContain(
        'Added to the begin step of the SonarScanner for .NET',
      );
    });

    it('keeps a C# / .NET service on C# / .NET without a note when the scan finds C# / .NET', async () => {
      await renderScanning(
        dotnetScan,
        service({ build: { ...service().build, tool: 'DOTNET', autoSetup: true, javaPath: null } }),
      );
      await scanRepository();

      expect(form.controls.build.controls.tool.value).toBe('DOTNET');
      expect(text(pane())).toContain('Discovered stack: DOTNET (CSHARP), Target: VM');
      expect(text(pane())).not.toContain('The service keeps the build tool');
      expect(autoResolved()).toEqual([['buildTool', 'DOTNET', 'Orders.sln found (C# / .NET)']]);

      await open('Unit tests and coverage');

      expect(helpOf(field('.NET commands'))).toContain(
        'also for one that sets no value under tests.unitTests',
      );
    });

    it('tells a service in a subfolder of its repository where to give that folder', async () => {
      await render();
      await open('Build');

      expect(text(pane().querySelector('.pane-header p'))).toContain(
        'A service in a subfolder of its repository names that folder under Advanced settings.',
      );
      ['Source folder', 'Directory'].forEach((label) =>
        expect(text(field(label).querySelector('ov-hint')).toLowerCase(), label).toContain(
          'for a service in a subfolder: that folder',
        ),
      );
    });

    it('asks for the JDK path without automatic setup and always for a Flutter build', async () => {
      await render(service({ build: { ...service().build, autoSetup: true, javaPath: null } }));
      await open('Build');
      expect(fieldOf(pane(), 'JDK path')).toBeNull();

      checkboxOf(pane(), 'Set up the build tool automatically').click();
      await fixture.whenStable();
      expect(field('JDK path').textContent).toContain(
        'JAVA_HOME of the Gradle or Maven build and the later stages',
      );

      form.controls.build.controls.tool.setValue('FLUTTER');
      await fixture.whenStable();
      expect(field('JDK path').textContent).toContain('Must be set for Flutter builds');

      form.controls.build.controls.javaPath.markAsTouched();
      await fixture.whenStable();
      expect(field('JDK path').textContent).toContain('Required');
      expect(checkboxOf(pane(), 'Set up the build tool automatically').disabled).toBe(true);
      expect(pane().querySelector('.note')?.textContent).toContain('needs the JDK path');

      form.controls.build.controls.autoSetup.setValue(true);
      await fixture.whenStable();
      expect(field('JDK path').textContent).toContain('Required');
    });

    it('names the artifact the Nexus delivery uploads for Maven on virtual machines', async () => {
      await render();
      await open('Build');
      expect(field('Artifact path').textContent).toContain('What the build produces');

      form.controls.build.controls.tool.setValue('MAVEN');
      await fixture.whenStable();

      expect(field('Artifact path').textContent).toContain(
        'The artifact the Nexus snapshot delivery uploads',
      );

      form.controls.deployment.controls.nexusDeliveryDisabled.setValue(true);
      await fixture.whenStable();

      expect(field('Artifact path').textContent).toContain('What the build produces');
    });

    it('offers the Node.js build of stage 0 for Gradle and Maven and shows its fields once it is on', async () => {
      await render();
      await open('Build');
      const box = () => checkboxOf(pane(), 'Build the frontend with Node.js first');

      expect([...pane().querySelectorAll('h4')].map(text)).toEqual([
        'Node.js build (stage 0)',
        'Liquibase step after the build build.liquibase',
      ]);
      expect(text(box().closest('ov-checkbox'))).toContain('build.node.enabled');
      expect(fieldOf(pane(), 'Folder with package.json')).toBeNull();

      box().click();
      await fixture.whenStable();

      expect(form.controls.nodeBuild.controls.enabled.value).toBe(true);
      expect(hints()).toEqual(
        expect.arrayContaining([
          'Left empty: the repository root · build.node.dir',
          'One per line, run in order; left empty: npm ci, then npm run build · build.node.commands',
          'Library default: NodeJS-20 · build.node.installationName',
          'Left empty: 30 · build.node.timeoutMin',
        ]),
      );
      expect(inputOf(pane(), 'Commands').placeholder).toBe('npm ci\nnpm run build');
      expect(checkboxOf(pane(), 'Scan the npm dependencies with Nexus IQ').checked).toBe(true);
      expect(text(pane().querySelector('ov-advanced-settings .panel-description'))).toBe(
        'Source folder, build command, Liquibase step and Node.js options',
      );
      expect(field('Node.js home on the agent').closest('ov-advanced-settings')).not.toBeNull();
      form.controls.nodeBuild.controls.nodePath.setValue('/opt/node-20');
      await fixture.whenStable();
      expect(text(field('Node.js installation').querySelector('ov-hint'))).toBe(
        'Not used: the Node.js home on the agent is set · build.node.installationName',
      );
      expect(form.controls.nodeBuild.valid).toBe(true);
      expect(helpOf(field('.npmrc credentials ID'))).toContain(
        'A registry line of an .npmrc in the repository still wins over it.',
      );
      expect(helpOf(field('Source folder'))).toContain(
        'the Gradle, Maven and Node.js builds have their own folder fields',
      );

      form.controls.build.controls.tool.setValue('FLUTTER');
      await fixture.whenStable();

      expect(box()).toBeUndefined();
      expect(form.controls.nodeBuild.controls.enabled.value).toBe(false);
    });

    it.each([
      [null, ['In SAST scanning', 'In the Extended pipeline'], []],
      ['SAST', ['In SAST scanning'], ['In the Extended pipeline']],
      ['EXTENDED', ['In the Extended pipeline'], ['In SAST scanning']],
      ['FULL', [], ['In SAST scanning', 'In the Extended pipeline']],
    ] as const)(
      'tells where the %s pipeline runs the Node.js build',
      async (pipeline, told, untold) => {
        await render();
        fixture.componentRef.setInput('pipeline', pipeline);
        await open('Build');
        const help = helpOf(
          checkboxOf(pane(), 'Build the frontend with Node.js first').closest('ov-checkbox')!,
        );

        expect(help).toContain('extra stage 0, before the Gradle or Maven build');
        told.forEach((sentence) => expect(help).toContain(sentence));
        untold.forEach((sentence) => expect(help).not.toContain(sentence));
      },
    );

    it('leaves the npm scan out of the SAST pipeline, which runs no Nexus IQ, and keeps its value', async () => {
      await render(service({ nodeBuild: nodeBuild({ enabled: true }) }));
      fixture.componentRef.setInput('pipeline', 'SAST');
      await open('Build');
      const scan = () => checkboxOf(pane(), 'Scan the npm dependencies with Nexus IQ');

      expect(scan()).toBeUndefined();
      expect(form.controls.nodeBuild.controls.nexusIqScan.value).toBe(true);
      expect(
        helpOf(checkboxOf(pane(), 'Build the frontend with Node.js first').closest('ov-checkbox')!),
      ).toContain(
        'In SAST scanning it runs only while Compile before preparing the IRX is on, and not on Windows agents.',
      );

      fixture.componentRef.setInput('pipeline', 'NEXUS_IQ');
      await fixture.whenStable();

      expect(scan().checked).toBe(true);
    });

    it('marks Build for an invalid Node.js field and opens it first', async () => {
      await render(
        service({
          nodeBuild: nodeBuild({
            enabled: true,
            installationName: 'NodeJS-20',
            nodePath: '/opt/node-20',
          }),
        }),
      );
      fixture.componentRef.setInput('submitted', true);
      await fixture.whenStable();

      expect(
        [...page().querySelectorAll('.rail-item.problem span:first-of-type')].map(text),
      ).toEqual(['Build']);
      expect(fixture.componentInstance.revealFirstProblem()).toBe(true);
      await fixture.whenStable();

      expect(text(page().querySelector('.rail-item.active span'))).toBe('Build');
      expect(form.controls.nodeBuild.controls.nodePath.errors).toEqual({ rule: NODE_TWICE });
      expect(pane().querySelector('ov-advanced-settings .has-errors')).not.toBeNull();
    });

    it.each([
      [
        'a Python project',
        'PIP',
        {
          buildTool: 'PIP',
          buildTasks: 'pip install -r requirements.txt',
          unitTestTasks: 'pytest --junitxml=junit.xml',
          nodeBuildEnabled: false,
        },
        ['pip install -r requirements.txt', ''],
      ],
      [
        'an Angular project',
        'NPM',
        { buildTool: 'NPM', buildTasks: null, unitTestTasks: 'npm test', nodeBuildEnabled: true },
        ['clean build', ''],
      ],
      [
        'an iOS project',
        'IOS',
        { buildTool: 'IOS', buildTasks: null, unitTestTasks: null, nodeBuildEnabled: false },
        ['clean build', ''],
      ],
      [
        'an Android project',
        'ANDROID',
        {
          buildTool: 'ANDROID',
          buildTasks: 'clean build',
          unitTestTasks: 'test',
          nodeBuildEnabled: false,
        },
        ['clean build', 'test'],
      ],
    ])(
      'takes the build tool of %s from the repository scan, and leaves the test command of a command line tool to the library',
      async (_, tool, stack, commands) => {
        await renderScanning({ ...stack, deployTarget: 'VM' }, service());
        await scanRepository();

        expect(form.controls.build.controls.tool.value).toBe(tool);
        expect(toolCommands()).toEqual(commands);
        expect(form.controls.nodeBuild.controls.enabled.value).toBe(false);
      },
    );

    it.each([
      [
        'an npm project only',
        {
          buildTool: null,
          buildTasks: 'npm run build',
          unitTestTasks: 'npm test',
          deployTarget: 'OPENSHIFT',
          nodeBuildEnabled: true,
          summaryMessage:
            'Discovered stack: NODEJS (TYPESCRIPT), Node.js Stage 0, Target: OPENSHIFT',
        },
      ],
    ])(
      'keeps the build tool and its commands when the repository scan finds %s',
      async (_, stack) => {
        await renderScanning(stack, service());
        await scanRepository();

        expect(form.controls.build.controls.tool.value).toBe('GRADLE');
        expect(toolCommands()).toEqual(['clean build', 'test jacocoTestReport']);
        expect(form.controls.deployment.controls.target.value).toBe(stack.deployTarget);
        expect(form.controls.nodeBuild.controls.enabled.value).toBe(stack.nodeBuildEnabled);
        expect(text(pane())).toContain(stack.summaryMessage);
      },
    );
  });

  describe('Database changes', () => {
    const DATABASE_SECTIONS = [
      'General',
      'Bitbucket',
      'Build',
      'Database changes',
      'Unit tests and coverage',
      'Test jobs',
      'AppScan SAST and DAST',
      'SonarQube',
      'Nexus IQ',
      'GoldenFix',
      'Monitoring',
    ];
    const liquibase = () => databaseService({ database: null, databaseTargets: {} });
    const everyField = () =>
      databaseService({
        database: databaseSettings({ testReset: true, utplsql: true, groupId: 'com.bbh.orders' }),
      });
    const withDefaults = (overrides = {}) =>
      globalSettings({ database: databaseDefaults(overrides) });
    const labels = (root: ParentNode, advanced = false) =>
      [...root.querySelectorAll('ov-form-field ov-label, ov-checkbox label, h4')]
        .filter((label) => !!label.closest('ov-advanced-settings') === advanced)
        .map((label) => text(label).replace(/ \(\S+\)$/, ''));
    const helpFor = (label: string) =>
      helpOf(fieldOf(pane(), label) ?? checkboxOf(pane(), label).closest('ov-checkbox')!);

    it('opens each section of a database service and explains each field and problem', async () => {
      await render(everyField(), withDefaults());

      expect(railLabels()).toEqual(DATABASE_SECTIONS);
      for (const label of railLabels()) {
        await open(label);
        pane()
          .querySelectorAll<HTMLButtonElement>('ov-advanced-settings .accordion-button.collapsed')
          .forEach((toggle) => toggle.click());
        await fixture.whenStable();
        expect(pane().querySelector('h3')?.textContent).toBe(label);
        expect(unexplained(pane()), label).toEqual([]);
      }

      breakEveryField(form);
      form.markAllAsTouched();
      fixture.componentRef.setInput('submitted', true);
      await fixture.whenStable();
      await open('Database changes');
      const errors = [...pane().querySelectorAll('ov-error')].map((e) => text(e));
      expect(errors.length).toBeGreaterThan(5);
      expect(errors.every((error) => !!error)).toBe(true);
    }, 45_000);

    it('gives the sections of a Liquibase service with database changes the notes of their mode', async () => {
      const note = async (label: string) => {
        await open(label);
        return text(pane().querySelector('.pane-header p'));
      };
      const build =
        'How Jenkins builds the service, with an optional Node.js build first, and where the build leaves its result (the artifact). A service in a subfolder of its repository names that folder under Advanced settings.';
      const testJobs =
        'The Jenkins jobs that run the smoke, regression and performance tests after a deployment. The pipeline starts them and waits for their results.';
      await render(liquibase());

      expect(await note('Build')).toBe(build);
      expect(labels(pane())).toContain('Build the frontend with Node.js first');
      expect(await note('Test jobs')).toBe(testJobs);
      expect(await note('Database changes')).toContain(
        'Once its changelog file is set, the pipelines check the changes, package them in a zip',
      );

      expect(await note('Unit tests and coverage')).toContain(
        'Without a test command the step is skipped.',
      );

      form.controls.database.controls.changelogFile.setValue('db/changelog-master.xml');
      expect(await note('Build')).toContain(
        'A service with database changes runs no Node.js build: build a frontend in its Gradle or Maven service.',
      );
      expect(labels(pane())).not.toContain('Build the frontend with Node.js first');
      expect(await note('Unit tests and coverage')).toContain(
        'The unit tests of a service with database changes are its utPLSQL tests',
      );
      expect(await note('Test jobs')).toContain(
        'For a service with database changes a test stage without jobs is not required, so it never turns the run orange.',
      );
      expect(await note('Database changes')).toContain(
        'A service with database changes runs on Linux or macOS agents only.',
      );
    }, 15_000);

    it('keeps the Liquibase commands of a service with database changes when the repository is scanned', async () => {
      const stack = {
        buildTool: 'LIQUIBASE',
        buildTasks: 'validate',
        unitTestTasks: 'updateSQL validate',
        deployTarget: 'VM',
        nodeBuildEnabled: false,
        summaryMessage: 'Liquibase detected.',
      };

      await renderScanning(stack, databaseService());
      const before = toolCommands();
      await scanRepository();
      expect(toolCommands()).toEqual(before);
      expect(text(pane())).toContain('Liquibase detected.');
      expect(text(pane())).not.toContain('the scan found the build tool');

      TestBed.resetTestingModule();
      await renderScanning(stack, liquibase());
      await scanRepository();
      expect(toolCommands()).toEqual(['validate', 'updateSQL validate']);
    });

    const deployedDatabaseService = () => {
      const stored = databaseService();
      return databaseService({
        build: { ...stored.build, command: command({ tasks: ['validate'] }) },
        unitTests: { ...stored.unitTests, command: command({ tasks: ['updateSQL'] }) },
        deployment: { ...stored.deployment, target: 'VM' },
        urbanCodeApplications: service().urbanCodeApplications,
        sshTargets: service().sshTargets,
      });
    };
    const rootBuilds = [
      [
        'Maven',
        {
          buildTool: 'MAVEN',
          buildTasks: 'clean verify',
          unitTestTasks: 'test jacoco:report',
          deployTarget: 'OPENSHIFT',
          nodeBuildEnabled: true,
          liquibaseDetected: true,
          sonarProjectKey: 'com.bbh:orders',
          summaryMessage: 'Discovered stack: MAVEN (JAVA), Node.js Stage 0, Target: OPENSHIFT',
        },
      ],
      [
        'Gradle',
        {
          buildTool: 'GRADLE',
          buildTasks: 'clean build',
          unitTestTasks: 'test jacocoTestReport',
          deployTarget: 'OPENSHIFT',
          nodeBuildEnabled: true,
          liquibaseDetected: true,
          sonarProjectKey: 'com.bbh:orders',
          summaryMessage: 'Discovered stack: GRADLE (JAVA), Node.js Stage 0, Target: OPENSHIFT',
        },
      ],
    ] as const;

    it.each(rootBuilds)(
      'keeps the build tool, commands, deployment and databases of a service with database changes in a repository with a %s build at its root',
      async (found, stack) => {
        await renderScanning(stack, deployedDatabaseService());
        await scanRepository();

        expect(form.controls.build.controls.tool.value).toBe('LIQUIBASE');
        expect(formChangesDatabase(form)).toBe(true);
        expect(toolCommands()).toEqual(['validate', 'updateSQL']);
        expect(form.controls.nodeBuild.controls.enabled.value).toBe(false);
        expect(form.controls.deployment.controls.target.value).toBe('VM');
        expect(form.controls.sonar.controls.projectKey.value).toBe('bbh-orders-db');
        expect(text(pane())).toContain(
          `${stack.summaryMessage} The service keeps the build tool Liquibase with database changes; ` +
            `the scan found the build tool ${found} at the repository root.`,
        );

        const request = toServiceRequest(form);
        expect(request.build.tool).toBe('LIQUIBASE');
        expect(request.build.command.tasks).toEqual(['validate']);
        expect(request.unitTests.command.tasks).toEqual(['updateSQL']);
        expect(request.deployment.target).toBe('VM');
        expect(request.urbanCodeApplications.map((app) => app.applicationName)).toEqual([
          'CERT-GUI',
        ]);
        expect(Object.keys(request.sshTargets)).toEqual(['QC']);
        expect(request.database?.changelogFile).toBe('db/changelog-master.xml');
        expect(Object.keys(request.databaseTargets ?? {})).toEqual(['TEST', 'RD', 'QC']);
      },
    );

    it.each(rootBuilds)(
      'switches a Liquibase service without database changes to the %s build the repository scan finds',
      async (found, stack) => {
        await renderScanning(stack, liquibase());
        await scanRepository();

        expect(form.controls.build.controls.tool.value).toBe(stack.buildTool);
        expect(formChangesDatabase(form)).toBe(false);
        expect(toolCommands()).toEqual([stack.buildTasks, stack.unitTestTasks]);
        expect(form.controls.nodeBuild.controls.enabled.value).toBe(true);
        expect(form.controls.deployment.controls.target.value).toBe('OPENSHIFT');
        expect(text(pane())).toContain(stack.summaryMessage);
        expect(text(pane())).not.toContain(`the scan found the build tool ${found}`);
      },
    );

    it.each([
      ['without', liquibase],
      ['with', databaseService],
    ])(
      "keeps main's Liquibase commands of the build, the unit tests, SonarQube and the AppScan compile %s database changes",
      async (_, stored) => {
        const settings = stored();
        await render({ ...settings, appScan: { ...settings.appScan, compile: true } });
        const commands = async (label: string) => {
          await open(label);
          return pane().querySelectorAll('ov-tool-command-fields').length;
        };

        expect(await commands('Build')).toBe(2);
        expect(await commands('Unit tests and coverage')).toBeGreaterThan(0);
        expect(await commands('SonarQube')).toBe(2);
        expect(await commands('AppScan SAST and DAST')).toBe(1);
        expect(labels(pane())).toContain('Dynamic scan');
      },
      15_000,
    );

    it('shows only the changelog file of a Liquibase service without database changes', async () => {
      await render(liquibase());
      await open('Database changes');

      expect(labels(pane()).concat(labels(pane(), true))).toEqual(['Changelog file']);
      expect(railLabels()).toContain('Deployment');
    });

    it('shows the changelog, the three databases and the package, with the options under Advanced settings', async () => {
      await render(everyField(), withDefaults());
      await open('Database changes');

      expect(labels(pane())).toEqual([
        'Changelog file',
        'Search folder',
        'Changelog parameters',
        'Test database, for the utPLSQL tests database.test',
        'JDBC URL',
        'Credentials ID',
        'Empty the test schema before each deployment',
        'Unit tests with utPLSQL',
        'Run the utPLSQL tests',
        'Test suites',
        'Owner of the tests',
        'Folder of the packages',
        'Folder of the test packages',
        'utPLSQL timeout',
        'RD, the lower test region database.rd',
        'JDBC URL',
        'Credentials ID',
        'QC, the higher test region database.qc',
        'JDBC URL',
        'Credentials ID',
        'Package and Nexus delivery',
        'Deliver the package to Nexus',
        'Group ID',
        'Artifact ID',
      ]);
      expect(labels(pane(), true)).toEqual([
        'Maven home',
        'Snapshot repository ID',
        'Snapshot repository URL',
        'Release repository ID',
        'Release repository URL',
        'Oracle version',
        'Contexts',
        'Labels',
        'Lock wait',
        'Default schema',
        'Liquibase schema',
        'Require a rollback for every change',
        'Tag each deployment',
        'Check for invalid objects after a deployment',
        'Recompile invalid objects first',
        'Objects the check ignores',
        'Files the static checks ignore',
        ...['database.test', 'database.rd', 'database.qc'].flatMap((code, index) => [
          `${['Test database, for the utPLSQL tests', 'RD, the lower test region', 'QC, the higher test region'][index]} ${code}`,
          'Contexts',
          'Labels',
          'Default schema',
          'Liquibase schema',
          'Changelog parameters',
          'Timeout',
        ]),
      ]);
      expect(text(fieldOf(pane(), 'JDBC URL')?.querySelector('ov-hint'))).toBe(
        'A database of its own, never the RD or QC database · url',
      );
    });

    it('shows the utPLSQL fields only while the tests are ticked', async () => {
      await render(databaseService({ database: databaseSettings() }));
      await open('Database changes');
      expect(fieldOf(pane(), 'Test suites')).toBeNull();

      checkboxOf(pane(), 'Run the utPLSQL tests').click();
      await fixture.whenStable();

      expect(form.controls.database.controls.utplsql.value).toBe(true);
      expect(fieldOf(pane(), 'Test suites')).not.toBeNull();
      expect(fieldOf(pane(), 'Folder of the packages')).not.toBeNull();
    });

    it('asks for the group ID only while the package is delivered and keeps the artifact ID', async () => {
      await render(databaseService({ name: 'orders-db' }), withDefaults());
      await open('Database changes');
      const artifact = inputOf(pane(), 'Artifact ID');
      expect(artifact.placeholder).toBe('orders-db');
      expect(text(fieldOf(pane(), 'Artifact ID')?.querySelector('ov-hint'))).toBe(
        'Library default: the service name · database.package.artifactId',
      );

      checkboxOf(pane(), 'Deliver the package to Nexus').click();
      await fixture.whenStable();

      expect(fieldOf(pane(), 'Group ID')).toBeNull();
      expect(fieldOf(pane(), 'Maven home')).toBeNull();
      expect(fieldOf(pane(), 'Artifact ID')).not.toBeNull();
      expect(form.controls.database.controls.artifactId.enabled).toBe(true);
    });

    it('shows a repository without a Library default as a main field, and one with a default under Advanced', async () => {
      await render(
        databaseService(),
        withDefaults({ releaseRepositoryId: null, releaseRepositoryUrl: null }),
      );
      await open('Database changes');

      expect(labels(pane()).slice(-4)).toEqual([
        'Group ID',
        'Artifact ID',
        'Release repository ID',
        'Release repository URL',
      ]);
      const snapshot = fieldOf(pane(), 'Snapshot repository URL')!;
      expect(snapshot.closest('ov-advanced-settings')).not.toBeNull();
      expect(text(snapshot.querySelector('ov-hint'))).toBe(
        'Library default: https://tools.bbh.com/nexus/repository/db-snapshots · database.package.snapshotRepository.url',
      );
      expect(helpFor('Release repository URL')).toBe(
        'The Nexus repository that receives the zip the release gate allowed. Empty: the Library default.',
      );
    });

    it('says that only objects a deployment made invalid fail it (library 9.3, the compile verdict)', async () => {
      await render(databaseService());
      await open('Database changes');

      expect(helpFor('Check for invalid objects after a deployment')).toBe(
        'After each deployment to RD or QC, lists the invalid PL/SQL objects of the schema. An object that the deployment made invalid fails the deployment stage; objects that were invalid before it are only listed.',
      );
    });

    it('says that the rollback check does not run while it is unticked (library 8.4, C4 future-rollback-sql)', async () => {
      await render(databaseService());
      await open('Database changes');

      expect(helpFor('Require a rollback for every change')).toBe(
        'Ticked, the Build artifact stage checks that every change can be rolled back, and a change without a working rollback turns the stage orange. Unticked, this check does not run.',
      );
    });

    it('says that a rollback to the tag is a DBA task that leaves PL/SQL code at its new version (library 10.8, the tag)', async () => {
      await render(databaseService());
      await open('Database changes');

      expect(helpFor('Tag each deployment')).toBe(
        'After a deployment that applied changes, tags the RD or QC database with the artifact ID and the version. A DBA can roll the database back to a tag by hand: that undoes the changes after the tag, newest first, and stops at the first change without a rollback. Give every change a rollback, an empty one for PL/SQL code, which then keeps its new version, and require a rollback for every change to have this checked.',
      );
    });

    it('says that empty test suites run every suite of the owner of the tests (library 8.7, utPLSQL)', async () => {
      await render(databaseService());
      await open('Database changes');

      expect(helpFor('Test suites')).toBe(
        'The suites or packages to run, separated by commas, such as orders_tests. Empty: every suite of the owner of the tests.',
      );
      expect(helpFor('Owner of the tests')).toBe(
        'The schema that owns the packages and their tests. Empty: the default schema of the test database, else the schema of the database user.',
      );
    });

    it.each([
      ['without', liquibase],
      ['with', databaseService],
    ])(
      'says what empty Liquibase build commands run with the auto-resolve of the library, %s database changes',
      async (_, stored) => {
        await render(stored());
        await open('Build');

        expect(helpFor('Liquibase commands')).toBe(
          'The commands passed to liquibase, for example updateSQL, validate, or status. When left empty, the library runs updateSQL, with --changelog-file= and the changelog it finds at the repository root (else src/main/resources/changelog.xml) when Flags is empty too; for a service with database changes it runs validate when Flags is set, else nothing. A new service is prefilled with updateSQL.',
        );
      },
    );

    it.each([
      ['without', liquibase],
      ['with', databaseService],
    ])(
      'says where sonar-scanner runs and what the folder holds with database changes, %s database changes (library V46)',
      async (_, stored) => {
        await render(stored());
        await open('SonarQube');

        expect(helpFor('Directory')).toBe(
          'The folder of the workspace in which sonar-scanner runs; SonarQube analyses only the files under it. For a service with database changes it must be "." or a folder that holds the package folder and, while the utPLSQL tests run, the folder of the test packages. Left empty: the workspace root.',
        );
      },
    );
  });

  describe('Unit tests and coverage', () => {
    it('takes one coverage report per line, left empty to let the pipeline find them, for every build tool', async () => {
      await render();
      await open('Unit tests and coverage');
      const field = () => fieldOf(pane(), 'Coverage reports')!;

      expect(text(pane().querySelector('.pane-header p'))).toContain(
        'BBH policy requires 60% line coverage, the average of the coverage reports of the service.',
      );
      expect(field().querySelector('textarea')).not.toBeNull();
      expect(text(field().querySelector('ov-hint'))).toBe(
        'Usually left empty; one per line, *, ? and ** allowed · coverage.reportPath',
      );
      expect(helpOf(field())).toContain(
        'finds every JaCoCo XML and LCOV report of the service by itself',
      );
      expect(helpOf(field())).toContain(
        'On Windows agents it does not look for LCOV reports: it reads the usual JaCoCo report of ' +
          'the build tool, and when that is missing every jacoco.xml of the workspace, or ' +
          'total_lcov.info for Flutter, so name every report here for those agents. A JaCoCo ' +
          'report needs python3 on the agent.',
      );
      expect(helpOf(field())).not.toContain('without python3');
      expect(helpOf(field())).toContain(
        'only the reports named here count, so name the report of the frontend too',
      );

      const input = inputOf(pane(), 'Coverage reports');
      input.value = 'build/reports/jacoco/test/jacocoTestReport.xml\nweb/coverage/lcov.info';
      input.dispatchEvent(new Event('input'));
      expect(form.controls.unitTests.controls.coverageReportPath.value).toBe(
        'build/reports/jacoco/test/jacocoTestReport.xml\nweb/coverage/lcov.info',
      );

      form.controls.build.controls.tool.setValue('FLUTTER');
      await fixture.whenStable();
      expect(helpOf(field())).toContain('and for Flutter the lcov.info of each package');
    });

    it('configures Cypress unit testing and reports directory', async () => {
      await render();
      await open('Unit tests and coverage');

      const enableCheckbox = checkboxOf(pane(), 'Enable Cypress unit tests');
      expect(enableCheckbox.checked).toBe(false);

      enableCheckbox.click();
      await fixture.whenStable();
      expect(form.controls.unitTests.controls.cypressEnabled.value).toBe(true);

      const commandInput = inputOf(pane(), 'Cypress command');
      commandInput.value = 'npm run test:cypress';
      commandInput.dispatchEvent(new Event('input'));
      expect(form.controls.unitTests.controls.cypressCommand.value).toBe('npm run test:cypress');

      const reportsInput = inputOf(pane(), 'Cypress reports folder');
      reportsInput.value = 'cypress/coverage-reports';
      reportsInput.dispatchEvent(new Event('input'));
      expect(form.controls.unitTests.controls.cypressReportsDir.value).toBe(
        'cypress/coverage-reports',
      );
    });

    it.each<[BuildTool, boolean]>([
      ['GRADLE', true],
      ['MAVEN', true],
      ['ANDROID', true],
      ['NPM', false],
      ['FLUTTER', false],
      ['DOTNET', false],
    ])('offers a %s service the stop on failing unit tests: %s', async (tool, offered) => {
      await render(service({ build: { ...service().build, tool } }));
      await open('Unit tests and coverage');
      const box = checkboxOf(pane(), 'Stop the pipeline when the unit tests fail');

      if (!offered) {
        expect(box).toBeUndefined();
        return;
      }
      expect(text(box.closest('ov-checkbox'))).toContain(
        'tests.unitTests.failPipelineOnTestFailure',
      );
      expect(helpOf(box.closest('ov-checkbox')!)).toContain('the stage turns orange');

      box.click();
      await fixture.whenStable();

      expect(form.controls.unitTests.controls.failPipelineOnTestFailure.value).toBe(true);
      expect(toServiceRequest(form).unitTests.failPipelineOnTestFailure).toBe(true);
    });
  });

  describe('Deployment', () => {
    it('switches the deployment target and its sections with the toggles', async () => {
      await render();
      await open('Deployment');
      const target = (label: string) => buttonOf(pane(), label);

      expect(pane().querySelector('ov-toggle-group')?.getAttribute('aria-label')).toBe(
        'Deployment target',
      );
      expect(target('Virtual machine').getAttribute('aria-checked')).toBe('true');
      expect(pane().querySelector('.pane-header p')?.textContent).toContain(
        'UrbanCode Deploy and SSH targets',
      );

      target('OpenShift').click();
      await fixture.whenStable();

      expect(form.controls.deployment.controls.target.value).toBe('OPENSHIFT');
      expect(target('OpenShift').getAttribute('aria-checked')).toBe('true');
      expect(railLabels()).toContain('OpenShift targets');
      expect(railLabels()).not.toContain('SSH targets');
    });

    it('hides the fields only the Nexus delivery uses while it is disabled and shows them again', async () => {
      await render(service({ build: { ...service().build, tool: 'MAVEN' } }));
      await open('Deployment');
      const labels = () =>
        [...pane().querySelectorAll('ov-form-field ov-label')].map((label) => text(label));
      const box = () => checkboxOf(pane(), 'Disable Nexus Delivery');

      expect(text(box().closest('ov-checkbox'))).toContain('delivery.nexusDeliveryEnabled');
      expect(labels()).toContain('Artifact name');
      expect(fieldOf(pane(), 'Built file name')?.closest('ov-advanced-settings')).not.toBeNull();
      expect(pane().querySelector('.block h4')?.textContent).toBe('Delivery');

      box().click();
      await fixture.whenStable();

      expect(form.controls.deployment.controls.nexusDeliveryDisabled.value).toBe(true);
      expect(labels()).not.toContain('Artifact name');
      expect(labels()).not.toContain('Built file name');
      expect(pane().querySelector('.block')).toBeNull();

      form.controls.deployment.controls.target.setValue('OPENSHIFT');
      await fixture.whenStable();

      expect(text(box().closest('ov-checkbox'))).toContain('delivery.nexusDeliveryEnabled');
      await open('OpenShift targets');

      expect(text(pane())).not.toContain('Image build');
      expect(fieldOf(pane(), 'Image pushed to')).toBeNull();
      expect(fieldOf(pane(), 'Image pulled from')).not.toBeNull();
      expect(text(pane())).toContain(
        'the RD deployment uses this build tag and is skipped without one',
      );
    });
  });

  describe('Nexus delivery', () => {
    const headings = () =>
      [...pane().querySelectorAll('.block h4')].map((heading) => text(heading));

    it('shows the upload and the download of a Gradle service with their keys and no Gradle tasks', async () => {
      await render(service());
      await open('Deployment');

      expect(headings()).toEqual([
        'Delivery',
        'Release of the safe artifact',
        'Download in the Extended pipeline',
      ]);
      [
        'delivery.push.gradle.artifacts',
        'delivery.push.gradle.group',
        'delivery.push.gradle.repositoryUrl',
        'delivery.push.gradle.allowInsecureProtocol',
        'delivery.push.gradle.flags',
        'delivery.release.enabled',
        'delivery.release.repositoryUrl',
        'delivery.release.credentialsId',
        'delivery.pull.gradle.artifacts',
        'delivery.pull.gradle.flags',
        'delivery.pull.outputDirectory',
      ].forEach((key) => expect(text(pane())).toContain(key));
      expect(text(pane())).not.toContain('delivery.release.repositoryId');
      expect(fieldOf(pane(), 'Gradle tasks')).toBeNull();
    });

    it.each<BuildTool>(['GRADLE', 'MAVEN'])(
      'lets a %s service name the snapshot after its project version, in the Delivery block',
      async (tool) => {
        await render(service({ build: { ...service().build, tool } }));
        await open('Deployment');
        const box = checkboxOf(pane(), 'Name the snapshot after the project version');

        expect(box.closest('.block')?.querySelector('h4')?.textContent).toBe('Delivery');
        expect(text(box.closest('ov-checkbox'))).toContain('delivery.useProjectVersion');
        expect(helpOf(box.closest('ov-checkbox')!)).toContain(
          tool === 'GRADLE' ? 'build.gradle, build.gradle.kts or gradle.properties' : 'pom.xml',
        );

        box.click();
        await fixture.whenStable();

        expect(toServiceRequest(form).nexusDelivery?.useProjectVersion).toBe(true);
      },
    );

    it.each<BuildTool>(['NPM', 'PIP'])(
      'does not offer a %s service a snapshot named after its project version',
      async (tool) => {
        await render(service({ build: { ...service().build, tool, javaPath: null } }));
        await open('Deployment');

        expect(checkboxOf(pane(), 'Name the snapshot after the project version')).toBeUndefined();
      },
    );

    it('shows the release of a Maven service with its server ID and the Library defaults it inherits', async () => {
      const settings = globalSettings();
      settings.serviceDefaults = {
        ...settings.serviceDefaults,
        releaseEnabled: false,
        releaseRepositoryUrl: 'https://tools.bbh.com/nexus/repository/releases/',
      };
      await render(service({ build: { ...service().build, tool: 'MAVEN' } }), settings);
      await open('Deployment');
      const url = fieldOf(pane(), 'Release repository URL')!;

      expect(text(pane())).toContain('delivery.release.repositoryId');
      expect(text(pane())).not.toContain('delivery.release.credentialsId');
      expect(hints()).toContain('Library default: off · delivery.release.enabled');
      expect(url.querySelector('input')!.placeholder).toBe(
        'https://tools.bbh.com/nexus/repository/releases/',
      );
      expect(hints()).toContain(
        'Left empty: the -DrepositoryId of the upload · delivery.release.repositoryId',
      );
    });

    it.each(['NPM', 'PIP'] as const)(
      'uploads the package of a %s service with Maven goals and downloads nothing',
      async (tool) => {
        await render(service({ build: { ...service().build, tool } }));
        await open('Deployment');

        expect(headings()).toEqual(['Delivery', 'Release of the safe artifact']);
        [
          'delivery.push.maven.goals',
          'delivery.push.maven.mvnPath',
          'delivery.push.maven.artifacts',
        ].forEach((key) => expect(text(pane())).toContain(key));
        expect(fieldOf(pane(), 'Maven goals')).not.toBeNull();
        expect(fieldOf(pane(), 'Build command')).toBeNull();
        expect(text(pane())).not.toContain('delivery.pull');
      },
    );

    it.each([
      ['DOTNET', 'VM'],
      ['DOTNET', 'OPENSHIFT'],
      ['MSBUILD', 'VM'],
      ['MSBUILD', 'OPENSHIFT'],
    ] as const)(
      'shows the NuGet feeds of a .NET service (%s) on %s, also with the Nexus delivery off',
      async (tool, target) => {
        await render(
          service({
            build: { ...service().build, tool },
            deployment: { ...service().deployment, target },
          }),
        );
        await open('Deployment');

        expect(headings()).toEqual(['NuGet packages']);
        [
          'delivery.nuget.source',
          'delivery.nuget.credentialsId',
          'delivery.nuget.releaseSource',
          'delivery.nuget.releaseCredentialsId',
          'delivery.nuget.packagePattern',
        ].forEach((key) => expect(text(pane())).toContain(key));
        expect(text(pane())).not.toContain('delivery.release');

        form.controls.deployment.controls.nexusDeliveryDisabled.setValue(true);
        await fixture.whenStable();

        expect(headings()).toEqual(['NuGet packages']);
      },
    );

    it('moves the Maven upload goals to delivery.push.maven once the files to upload are listed', async () => {
      await render(service({ build: { ...service().build, tool: 'MAVEN' } }));
      await open('Deployment');

      expect(text(pane())).toContain('delivery.maven.goals');
      expect(text(pane())).toContain('delivery.pull.group');

      form.controls.nexusDelivery.controls.artifacts.setValue('target/*.jar');
      await fixture.whenStable();

      expect(text(pane())).toContain('delivery.push.maven.goals');
      expect(text(pane())).not.toContain('delivery.maven.goals');
      expect(text(pane())).toContain('delivery.pull.maven.goals');
    });

    it('is not shown on OpenShift', async () => {
      await render(service({ deployment: { ...service().deployment, target: 'OPENSHIFT' } }));
      await open('Deployment');

      expect(headings()).toEqual([]);
    });
  });

  describe('Flutter', () => {
    it('marks the delivery coordinates required on virtual machines only', async () => {
      await render(service({ build: { ...service().build, tool: 'FLUTTER' } }));
      await open('Flutter');
      expect(hints()).toContain('Required on virtual machines · delivery.group');
      expect(hints()).toContain('One per line, at least one · tools.flutter.flutterModules');

      form.controls.deployment.controls.target.setValue('OPENSHIFT');
      await fixture.whenStable();

      expect(hints()).toContain('delivery.group');

      form.controls.deployment.controls.nexusDeliveryDisabled.setValue(true);
      await fixture.whenStable();

      expect(hints()).not.toContain('delivery.group');
    });
  });

  describe('Nexus IQ', () => {
    const items = () => [...pane().querySelectorAll<HTMLElement>('.list-item')];

    it('holds one application, offered again once it is removed, and names the global server', async () => {
      await render();
      await open('Nexus IQ');
      expect(hints()).toContain(
        'Library default: https://tools.bbh.com/IQ · tools.nexusIq.serverUrl',
      );
      expect(hints()).toContain('Library default: nexusiqP · tools.nexusIq.credentialsId');
      expect(items().map((item) => item.querySelector('strong')?.textContent)).toEqual([
        'cert-gui',
      ]);
      expect(buttonOf(pane(), 'Add application')).toBeUndefined();

      pane().querySelector<HTMLButtonElement>('button[aria-label="Remove cert-gui"]')!.click();
      await fixture.whenStable();

      expect(text(pane().querySelector('.list-empty'))).toBe(
        'No application: the Nexus IQ stage passes with no findings. A Nexus IQ GoldenFix pipeline requires an application.',
      );

      buttonOf(pane(), 'Add application').click();
      await fixture.whenStable();

      expect(items().length).toBe(1);
      expect(form.controls.nexusIqApplications.at(0).controls.stage.value).toBe('build');
      expect(form.dirty).toBe(true);
    });

    it('shows both applications of a legacy service until one is removed', async () => {
      await render();
      form.controls.nexusIqApplications.push(
        createNexusIqApplicationForm({ application: 'cert-api', scanPatterns: ['*.jar'] }),
      );
      await open('Nexus IQ');

      expect(items().length).toBe(2);
      expect(text(pane().querySelector('.list-error'))).toBe(ONE_APPLICATION);

      fixture.componentRef.setInput('submitted', true);
      await fixture.whenStable();

      expect(page().querySelector('.rail-item.active.problem')).not.toBeNull();

      pane().querySelector<HTMLButtonElement>('button[aria-label="Remove cert-api"]')!.click();
      await fixture.whenStable();

      expect(pane().querySelector('.list-error')).toBeNull();
      expect(form.controls.nexusIqApplications.valid).toBe(true);
    });
  });

  describe('servers and credentials of the service', () => {
    it('name the Library default, and whether the value still equals it', async () => {
      await render();
      await open('SonarQube');
      expect(hints()).toContain(
        'Library default: https://tools.bbh.com/sonar · tools.sonar.serverUrl',
      );

      form.controls.sonar.controls.installationName.setValue('SonarQube');
      await fixture.whenStable();

      expect(hints()).toContain('Library default · tools.sonar.installationName');
      await open('Monitoring');
      expect(hints()).toContain('Library default: influxdb-token · influx.credentialsId');
      await open('SSH targets');
      expect(hints()).toContain('Library default: taadmin · user');
    }, 20_000);

    it('hints at nothing without the Library defaults', async () => {
      await render(service(), null);
      await open('SonarQube');

      expect(hints()).toContain('tools.sonar.serverUrl');
    });
  });

  describe('AppScan', () => {
    it('asks only for the application of the service, no API key, and keeps the scan name and folders under Advanced settings', async () => {
      await render();
      await open('AppScan SAST and DAST');
      const main = [...pane().querySelectorAll(':scope > .form-fields > ov-fields ov-label')].map(
        (label) => text(label),
      );

      expect(main).toEqual(['AppScan application ID']);
      expect(fieldOf(pane(), 'AppScan API key ID')).toBeNull();
      expect(fieldOf(pane(), 'API key secret credentials ID')).toBeNull();
      expect(text(fieldOf(pane(), 'SAST scan name'))).toContain('sast.scanName');
      ['SAST scan name', 'Included folders', 'Excluded folders'].forEach((label) =>
        expect(fieldOf(pane(), label)?.closest('ov-advanced-settings'), label).not.toBeNull(),
      );
      expect(text(pane().querySelector('ov-advanced-settings .panel-description'))).toBe(
        'Scan name, scanned folders, AppScan client, the wait for the result and the options of the static scan',
      );
    });

    it('keeps the wait for the SAST result and the scan clients under Advanced settings, with the Library defaults as placeholders', async () => {
      await render();
      await open('AppScan SAST and DAST');
      const fields = {
        'Longest wait for the SAST result (minutes)': 'asoc.pollTimeoutMin',
        'Check for the SAST result every (seconds)': 'asoc.pollIntervalSec',
        'Scan client download for Linux': 'saClientUtil.Linux',
        'Scan client download for Windows': 'saClientUtil.Windows',
      };

      Object.entries(fields).forEach(([label, key]) => {
        const field = fieldOf(pane(), label);
        expect(field?.closest('ov-advanced-settings'), label).not.toBeNull();
        expect(text(field), label).toContain(key);
        expect(helpOf(field!), label).not.toBe('');
      });
      expect(text(fieldOf(pane(), 'Longest wait for the SAST result (minutes)'))).toContain(
        'Library default: 50',
      );
      expect(text(fieldOf(pane(), 'Check for the SAST result every (seconds)'))).toContain(
        'Library default: 30',
      );
      expect(inputOf(pane(), 'Scan client download for Linux').placeholder).toBe(
        'https://tools.bbh.com/nexus/SAClientUtil_Linux.zip',
      );
      expect(helpOf(fieldOf(pane(), 'Scan client download for Windows')!)).toContain(
        'in a run of several services the first service decides',
      );

      const timeout = inputOf(pane(), 'Longest wait for the SAST result (minutes)');
      timeout.value = '90';
      timeout.dispatchEvent(new Event('input'));
      const linux = inputOf(pane(), 'Scan client download for Linux');
      linux.value = 'https://downloads.bbh.com/appscan/linux.zip';
      linux.dispatchEvent(new Event('input'));
      await fixture.whenStable();

      expect(toServiceRequest(form).appScan).toMatchObject({
        pollTimeoutMinutes: 90,
        clientLinuxUrl: 'https://downloads.bbh.com/appscan/linux.zip',
      });
    });

    it('takes ${GIT_BRANCH} in the SAST scan name and says what it becomes', async () => {
      await render();
      await open('AppScan SAST and DAST');
      const name = inputOf(pane(), 'SAST scan name');
      name.value = 'cert-gui-${GIT_BRANCH}';
      name.dispatchEvent(new Event('input'));
      name.dispatchEvent(new Event('blur'));
      await fixture.whenStable();

      expect(fieldOf(pane(), 'SAST scan name')?.querySelector('ov-error')).toBeNull();
      expect(helpOf(fieldOf(pane(), 'SAST scan name')!)).toContain(
        'replaced by the branch of the run without origin/',
      );

      name.value = 'cert-${BUILD_NUMBER}';
      name.dispatchEvent(new Event('input'));
      await fixture.whenStable();
      expect(text(fieldOf(pane(), 'SAST scan name')?.querySelector('ov-error'))).toBe(
        "Letters, digits, '.', '_', '-' and ${GIT_BRANCH} only",
      );
    });

    it('says under the compile command that another command keeps the static scans one after another', async () => {
      await render();
      await open('AppScan SAST and DAST');
      const notes = () => [...pane().querySelectorAll('ov-advanced-settings .note')].map(text);
      const note =
        'Left empty, the SAST compile runs the build command of the service. Another command makes the full and security pipelines run Nexus IQ, SAST and SonarQube one after another, because it may not rebuild the files Nexus IQ scans.';

      expect(notes()).toContain(note);

      checkboxOf(pane(), 'Compile before preparing the IRX').click();
      await fixture.whenStable();

      expect(form.controls.appScan.controls.compile.value).toBe(false);
      expect(notes()).not.toContain(note);
    });

    it('says what the compile runs for each build tool and agent, and no longer to untick it for any of them (TODO 2.11)', async () => {
      await render();
      await open('AppScan SAST and DAST');
      const help = helpOf(
        checkboxOf(pane(), 'Compile before preparing the IRX').closest('ov-checkbox')!,
      );

      expect(help).toContain(
        'On a Linux or macOS agent Gradle compiles a Gradle or Android service and Maven a Maven service, followed by the Liquibase step after the compile or, while that is empty, the one after the build;',
      );
      expect(help).toContain('A Windows agent compiles only a C# / .NET or MSBuild service.');
      expect(help).toContain(
        'An npm, pip, iOS or Flutter service has no compile step: its IRX is prepared from the sources.',
      );
      expect(help).not.toContain('Linux agents only');
      expect(help).not.toContain('Untick');
    });
  });

  describe('.NET build tools', () => {
    const HEADING = '.NET build tools build.dotnet';
    const LABELS = [
      '.NET SDK',
      'MSBuild',
      'NuGet',
      'VSTest',
      'MSTest',
      'NUnit console',
      'xUnit console',
      'OpenCover',
      'dotCover',
      'SonarScanner for .NET Framework',
    ];
    const NO_TOOLS = {
      dotnet: null,
      msbuild: null,
      nuget: null,
      vstest: null,
      mstest: null,
      nunit: null,
      xunit: null,
      opencover: null,
      dotcover: null,
      sonarScanner: null,
    };
    const headings = () => [...pane().querySelectorAll('ov-advanced-settings h4')].map(text);
    const hintOf = (label: string) => text(fieldOf(pane(), label)?.querySelector('ov-hint'));

    it.each<BuildTool>(['DOTNET', 'MSBUILD'])(
      'offers a %s service the path of every tool under Advanced settings of Build, with its key and the Library default',
      async (tool) => {
        await render(
          service({ build: { ...service().build, tool } }),
          globalSettings({
            dotnetTools: { ...NO_TOOLS, msbuild: 'C:\\BuildTools\\MSBuild\\Current\\Bin' },
          }),
        );
        await open('Build');

        expect(headings()).toContain(HEADING);
        expect(text(pane().querySelector('ov-advanced-settings .panel-description'))).toBe(
          'Source folder, build command options, Liquibase step and .NET build tools',
        );
        for (const label of LABELS) {
          expect(fieldOf(pane(), label)?.closest('ov-advanced-settings'), label).not.toBeNull();
          expect(helpOf(fieldOf(pane(), label)!), label).toContain(
            'on the agent, or the file itself.',
          );
        }
        expect(hintOf('.NET SDK')).toBe('Left empty: found on the agent · build.dotnet.dotnetPath');
        expect(hintOf('SonarScanner for .NET Framework')).toBe(
          'Left empty: found on the agent · build.dotnet.sonarScannerPath',
        );
        expect(hintOf('MSBuild')).toBe(
          'Library default: C:\\BuildTools\\MSBuild\\Current\\Bin · build.dotnet.msbuildPath',
        );
        expect(inputOf(pane(), 'MSBuild').placeholder).toBe(
          'C:\\BuildTools\\MSBuild\\Current\\Bin',
        );
        expect(inputOf(pane(), '.NET SDK').placeholder).toBe('C:\\Program Files\\dotnet');
      },
    );

    it('explains a path that is no folder and names the field among those that need input', async () => {
      await render(service({ build: { ...service().build, tool: 'MSBUILD' } }));
      await open('Build');

      form.controls.dotnetTools.controls.msbuild.setValue('MSBuild.exe');
      form.markAllAsTouched();
      fixture.componentRef.setInput('submitted', true);
      await fixture.whenStable();

      expect(text(fieldOf(pane(), 'MSBuild')?.querySelector('ov-error'))).toBe(
        'The absolute folder of the tool or its file, such as C:\\Program Files\\dotnet, %ProgramFiles%\\dotnet or /usr/lib64/dotnet, without quotes',
      );
      expect(
        fixture.componentInstance.missing().map(({ section, label }) => `${section}: ${label}`),
      ).toContain('build: MSBuild');
    });

    it('shows a Gradle service no .NET build tools', async () => {
      await render();
      await open('Build');

      expect(headings()).not.toContain(HEADING);
      expect(fieldOf(pane(), 'MSBuild')).toBeNull();
      expect(form.controls.dotnetTools.disabled).toBe(true);
    });
  });

  describe('Liquibase steps', () => {
    const headings = () => [...pane().querySelectorAll('ov-advanced-settings h4')].map(text);
    const steps = () => headings().filter((heading) => heading.startsWith('Liquibase step'));
    const notes = () => [...pane().querySelectorAll('ov-advanced-settings .note')].map(text);
    const labelled = (label: string) =>
      [...pane().querySelectorAll('ov-form-field ov-label')].filter((item) => text(item) === label);

    async function renderTool(tool: BuildTool, compile = true) {
      const stored = service();
      await render(
        service({
          build: { ...stored.build, tool },
          appScan: { ...stored.appScan, compile },
        }),
      );
    }

    it('shows the step after the build of a Maven service under Advanced settings, with its keys and no Maven home', async () => {
      await renderTool('MAVEN');
      await open('Build');

      expect(steps()).toEqual(['Liquibase step after the build build.liquibase']);
      expect(text(pane().querySelector('ov-advanced-settings .panel-description'))).toBe(
        'Source folder, build command options and Liquibase step',
      );
      const commands = fieldOf(pane(), 'Liquibase commands')!;
      expect(commands.closest('ov-advanced-settings')).not.toBeNull();
      expect(text(commands)).toContain('build.liquibase.commands');
      expect(helpOf(commands)).toContain('A failure of the step fails the build.');
      expect(text(fieldOf(pane(), 'Liquibase flags'))).toContain('build.liquibase.flags');
      expect(text(fieldOf(pane(), 'Liquibase directory'))).toContain('build.liquibase.dir');
      expect(helpOf(fieldOf(pane(), 'Liquibase step label')!)).toContain(
        'Left empty, the step is named Liquibase: and its commands',
      );
      expect(
        text(checkboxOf(pane(), 'Return the Liquibase output').closest('ov-checkbox')),
      ).toContain('build.liquibase.returnStdout');
      expect(labelled('Maven home')).toHaveLength(1);
      expect(notes()).toContain(
        'The Build artifact stage runs liquibase with these flags and commands once the build has passed, for example to validate the changelog of a module. A failure of the step fails the build. Left empty, no step runs.',
      );
    });

    it('explains the step after the unit tests, which needs the test tasks of a Gradle service and keeps a .NET service from skipping its unit tests', async () => {
      await renderTool('GRADLE');
      await open('Unit tests and coverage');

      expect(steps()).toEqual(['Liquibase step after the unit tests tests.unitTests.liquibase']);
      expect(text(pane().querySelector('ov-advanced-settings .panel-description'))).toBe(
        'Folders, empty results, test command options and Liquibase step',
      );
      expect(notes().join(' ')).toContain('so it needs the test tasks or goals above');
      expect(helpOf(fieldOf(pane(), 'Liquibase commands')!)).toContain(
        'the Unit tests stage turns orange and the build unstable',
      );
      expect(text(fieldOf(pane(), 'Liquibase step label'))).toContain(
        'tests.unitTests.liquibase.label',
      );

      form.controls.build.controls.tool.setValue('DOTNET');
      await fixture.whenStable();

      expect(steps()).toEqual(['Liquibase step after the unit tests tests.unitTests.liquibase']);
      expect(notes().join(' ')).toContain(
        'The .NET unit tests run before it: the .NET commands above, or the automatic tests while they are empty.',
      );
    });

    it.each<[BuildTool, string[]]>([
      ['GRADLE', ['Liquibase step after the compile asoc.liquibase']],
      ['MAVEN', ['Liquibase step after the compile asoc.liquibase']],
      ['ANDROID', ['Liquibase step after the compile asoc.liquibase']],
      ['DOTNET', []],
      ['MSBUILD', []],
    ])('shows a %s service the step after the AppScan compile %j', async (tool, shown) => {
      await renderTool(tool);
      await open('AppScan SAST and DAST');

      expect(steps()).toEqual(shown);
      if (shown.length) {
        expect(notes()).toContain(
          'On a Linux or macOS agent the SAST compile runs liquibase with these flags and commands after it compiles the service: with Gradle for a Gradle or Android service, with Maven for a Maven service. Left empty, it runs the Liquibase step of the build, if the service has one; a Windows agent runs no step.',
        );
        expect(text(fieldOf(pane(), 'Liquibase commands'))).toContain('asoc.liquibase.commands');
      }
    });

    it('hides the step after the AppScan compile while the scan does not compile', async () => {
      await renderTool('MAVEN', false);
      await open('AppScan SAST and DAST');

      expect(steps()).toEqual([]);
    });

    it.each<BuildTool>(['FLUTTER', 'LIQUIBASE', 'SQL', 'NPM', 'PIP', 'IOS'])(
      'shows a %s service no Liquibase step, as the library runs none for it',
      async (tool) => {
        await renderTool(tool);
        for (const section of ['Build', 'Unit tests and coverage', 'AppScan SAST and DAST']) {
          if (railLabels().includes(section)) {
            await open(section);
            expect(steps(), section).toEqual([]);
          }
        }
      },
    );

    it('names a step that sets only a label by its commands, which it needs, and opens it under Advanced settings', async () => {
      await renderTool('GRADLE');
      form.controls.build.controls.liquibase.controls.label.setValue('Changelog check');
      const [missing] = fixture.componentInstance.missing();

      expect(`${missing.section}: ${missing.label}`).toBe('build: Liquibase commands');

      fixture.componentInstance.reveal(missing);
      await fixture.whenStable();

      expect(text(fieldOf(pane(), 'Liquibase commands')?.querySelector('ov-error'))).toBe(
        LIQUIBASE_STEP_SKIPPED,
      );
      expect(pane().querySelector('ov-advanced-settings .has-errors')).not.toBeNull();
    });
  });

  describe('SonarQube', () => {
    it('shows the project first, keeps the tokens and badges under Advanced settings and refuses both badge values', async () => {
      await render();
      await open('SonarQube');
      const main = [...pane().querySelectorAll(':scope > .form-fields > ov-fields ov-label')].map(
        (label) => text(label),
      );

      expect(main).toEqual(['Project name', 'Project key', 'Jenkins installation']);
      ['Token credentials ID', 'Badge token', 'Badge token credentials ID'].forEach((label) =>
        expect(fieldOf(pane(), label)?.closest('ov-advanced-settings'), label).not.toBeNull(),
      );
      expect(text(fieldOf(pane(), 'Project key'))).toContain(
        'Left empty, the scan still runs without dashboard link, issue counts and badges',
      );
      expect(
        text(checkboxOf(pane(), 'Badges in the Jenkins build description').closest('ov-checkbox')),
      ).toContain('tools.sonar.addBadges');

      form.controls.sonar.controls.badgeCredentialsId.setValue('sonar-badge');
      const token = inputOf(pane(), 'Badge token');
      token.value = 'sqb_1';
      token.dispatchEvent(new Event('input'));
      token.dispatchEvent(new Event('blur'));
      await fixture.whenStable();

      expect(text(fieldOf(pane(), 'Badge token')?.querySelector('ov-error'))).toBe(BADGE_TWICE);
      expect(pane().querySelector('ov-advanced-settings .has-errors')).not.toBeNull();
    });

    it.each<BuildTool>(['GRADLE', 'MAVEN', 'FLUTTER', 'LIQUIBASE', 'NPM', 'IOS'])(
      'takes the SonarScanner version of a %s service under Advanced settings',
      async (tool) => {
        await render(service({ build: { ...service().build, tool } }));
        await open('SonarQube');
        const version = fieldOf(pane(), 'SonarScanner version')!;

        expect(version.closest('ov-advanced-settings')).not.toBeNull();
        expect(text(pane().querySelector('ov-advanced-settings .panel-description'))).toBe(
          tool === 'FLUTTER'
            ? 'Tokens, scanner credentials, server, SonarScanner version, badges and quality gate'
            : 'Tokens, scanner credentials, server, SonarScanner version, badges, quality gate and analysis command options',
        );
        expect(text(version)).toContain('tools.sonar.sonarScannerVersion');
        expect(helpOf(version)).toContain('sonar-scanner-cli-5.0.1.3006');
        expect(helpOf(version)).toContain(
          'for Gradle, Android and Maven while no SonarQube tasks or goals are given',
        );

        inputOf(pane(), 'SonarScanner version').value = '5.0 beta';
        inputOf(pane(), 'SonarScanner version').dispatchEvent(new Event('input'));
        inputOf(pane(), 'SonarScanner version').dispatchEvent(new Event('blur'));
        await fixture.whenStable();

        expect(text(fieldOf(pane(), 'SonarScanner version')?.querySelector('ov-error'))).toBe(
          'Must be a version such as 5.0.1.3006',
        );
      },
    );

    it.each<BuildTool>(['DOTNET', 'MSBUILD'])(
      'offers a %s service no SonarScanner version, which the SonarScanner for .NET does not read',
      async (tool) => {
        await render(service({ build: { ...service().build, tool } }));
        await open('SonarQube');

        expect(fieldOf(pane(), 'SonarScanner version')).toBeNull();
        expect(text(pane().querySelector('ov-advanced-settings .panel-description'))).toBe(
          'Tokens, scanner credentials, server, badges, quality gate and analysis command options',
        );
        expect(form.controls.sonar.controls.sonarScannerVersion.disabled).toBe(true);
      },
    );

    it('waits for the quality gate as the Library defaults say unless the service chooses, and for as long', async () => {
      await render();
      await open('SonarQube');
      const wait = selectOf(pane(), 'Wait for the quality gate');

      expect(
        fieldOf(pane(), 'Wait for the quality gate')?.closest('ov-advanced-settings'),
      ).not.toBeNull();
      expect(optionsOf(wait)).toEqual(['Library default', 'Wait', 'Do not wait']);
      expect(text(fieldOf(pane(), 'Wait for the quality gate'))).toContain(
        'tools.sonar.qualityGate.waitForQualityGate',
      );
      expect(text(fieldOf(pane(), 'Wait for the quality gate'))).toContain('Library default: wait');
      expect(text(fieldOf(pane(), 'Longest wait for the quality gate (minutes)'))).toContain(
        'Library default: 5',
      );

      choose(wait, 'Do not wait');
      await fixture.whenStable();

      expect(form.controls.sonar.controls.waitForQualityGate.value).toBe(false);
      expect(toServiceRequest(form).sonar.waitForQualityGate).toBe(false);
    });

    it('keeps the SonarScanner version of a Flutter service out of the Flutter section', async () => {
      const stored = service();
      await render(
        service({
          build: { ...stored.build, tool: 'FLUTTER' },
          sonar: { ...stored.sonar, sonarScannerVersion: '5.0.1.3006' },
        }),
      );
      await open('Flutter');

      expect(fieldOf(pane(), 'SonarScanner version')).toBeNull();

      await open('SonarQube');

      expect(inputOf(pane(), 'SonarScanner version').value).toBe('5.0.1.3006');
    });
  });

  describe('GoldenFix', () => {
    const policyNote = () => text(pane().querySelector('.note:not([data-testid])'));

    it('describes the inherited policy or shows the fields the service overrides', async () => {
      await render();
      await open('GoldenFix');

      expect(policyNote()).toContain(
        'maven, npm, pypi, nuget, threat level 2 and above, direct dependencies only, patch versions only, each fix verified by a build.',
      );
      expect(buttonOf(pane(), 'Inherit the Library defaults').getAttribute('aria-checked')).toBe(
        'true',
      );
      buttonOf(pane(), 'Override for this service').click();
      await fixture.whenStable();

      expect(form.controls.goldenFix.controls.inherit.value).toBe(false);
      expect(pane().querySelector('ov-golden-fix-fields')).not.toBeNull();
    });

    it('names the Library default in the hints of prefilled fields', async () => {
      await render();
      applyLibraryDefaults(form, globalSettings());
      await open('GoldenFix');
      buttonOf(pane(), 'Override for this service').click();
      await fixture.whenStable();
      const hintOf = (label: string) => text(fieldOf(pane(), label)?.querySelector('ov-hint'));

      expect(selectOf(pane(), 'Dependencies')).toBeFalsy();
      expect(selectOf(pane(), 'Verification')).toBeFalsy();
      expect(hintOf('Minimum threat level')).toContain('from 0 to 10 · Library default · ');
      expect(hintOf('Golden version types')).toContain('one per line · Library default · ');
      expect(hintOf('Excluded folders')).toContain('left empty: the Library default');

      form.controls.goldenFix.controls.minThreatLevel.setValue(7);
      await fixture.whenStable();

      expect(hintOf('Minimum threat level')).toContain('· Library default: 2 · ');
    });

    it('tells in which folders the verification commands run', async () => {
      await render();
      await open('GoldenFix');
      buttonOf(pane(), 'Override for this service').click();
      await fixture.whenStable();
      const help = (label: string) => helpOf(fieldOf(pane(), label)!);

      expect(help('Gradle command')).toContain(
        'for a version catalog, settings file or platform, in the folder of each build that uses it',
      );
      expect(help('Maven command')).toContain(
        'in the folder of the multi-module pom that builds them together, otherwise in the folder of the root pom.xml or of that pom',
      );
      expect(help('Maven command')).toContain(
        'When a shared pom with a name other than pom.xml is built in its own folder, the library adds -f and its file name at the end of the command. ' +
          'It does so for a command set here too, so write it as one mvn call, for example mvn -B -q -DskipTests verify. ' +
          'Exit code 0 passes the check. When no command is set, the library runs mvn -B -q test, which compiles the code and runs its unit tests.',
      );
      expect(help('npm command')).toContain(
        'A command set here runs as it is, without the refresh of package-lock.json',
      );
      expect(help('Timeout (minutes)')).toContain(
        'one for each folder a changed manifest or catalog is built in',
      );
    });

    it('lists the shared version catalogs of the service under Inherit and Override', async () => {
      await render(service({ versionCatalogs: ['gradle/libs.versions.toml'] }));
      await open('GoldenFix');

      expect(inputOf(pane(), 'Shared version catalogs').value).toBe('gradle/libs.versions.toml');
      expect(hints()).toContain(
        'Optional; one path per line, relative to the repository root · goldenFix.versionCatalogs',
      );
      expect(inputOf(pane(), 'Shared version catalogs').placeholder).toBe('platform/bom.xml');
      expect(helpOf(fieldOf(pane(), 'Shared version catalogs')!)).toContain(
        'without such an aggregator, the poms that use it are not built',
      );

      buttonOf(pane(), 'Override for this service').click();
      await fixture.whenStable();

      expect(inputOf(pane(), 'Shared version catalogs').value).toBe('gradle/libs.versions.toml');
      expect(form.controls.goldenFix.controls.inherit.value).toBe(false);
    });

    it('works without the Library defaults', async () => {
      await render(service(), null);
      await open('GoldenFix');

      expect(policyNote()).toBe(
        'The service follows the GoldenFix defaults on the Library defaults page.',
      );
    });
  });

  describe('Read sources / Autofill', () => {
    const autofillBox = () => pane().querySelector<HTMLElement>('[data-testid=autofill]')!;
    const readButton = () => buttonOf(pane(), 'Read sources and autofill');

    it('comes right after General, so that the sources can fill the other sections first', async () => {
      await render();

      expect(railLabels().slice(0, 3)).toEqual(['General', 'Bitbucket', 'Build']);
    });

    it.each([
      [false, true],
      [null, false],
    ])(
      'is switched off while the generic user of Bitbucket is %s, and says where an administrator sets it up: %s',
      async (state, explained) => {
        autofill = state;
        await render();
        await open('Bitbucket');

        expect(readButton().disabled).toBe(true);
        expect(text(autofillBox()).includes('Switched off')).toBe(explained);
        if (explained) {
          expect(text(autofillBox())).toContain(
            'OneView has no generic user for Bitbucket yet. An administrator sets it under Admin, Bitbucket automation.',
          );
          expect(autofillBox().querySelector('.banner a')?.getAttribute('href')).toBe(
            '/admin/bitbucket',
          );
        }
      },
    );

    it('reads the target branch of the repository, fills the form and shows what the sources say', async () => {
      await renderScanning(
        {
          buildTool: 'MAVEN',
          deployTarget: 'OPENSHIFT',
          nodeBuildEnabled: false,
          buildTasks: 'clean verify',
          unitTestTasks: 'test',
          summaryMessage: 'Discovered stack: MAVEN (JAVA), Target: OPENSHIFT',
          resolvedParameters: [{ field: 'buildTool', value: 'MAVEN', reason: 'pom.xml found' }],
        },
        service({ scm: { ...service().scm, targetBranch: 'develop' } }),
        'develop',
      );
      const inspected = vi.fn();
      fixture.componentInstance.sourcesInspected.subscribe(inspected);
      await scanRepository();

      expect(reads).toEqual([[service().scm.repositoryUrl, 'develop']]);
      expect(form.controls.build.controls.tool.value).toBe('MAVEN');
      expect(form.controls.deployment.controls.target.value).toBe('OPENSHIFT');
      expect(toolCommands()).toEqual(['clean verify', 'test']);
      expect(text(autofillBox().querySelector('.banner.success'))).toBe(
        'Read branch develop. Discovered stack: MAVEN (JAVA), Target: OPENSHIFT',
      );
      expect(
        [...pane().querySelectorAll('table.auto-resolved tbody tr')].map((row) =>
          [...row.querySelectorAll('td')].map(text),
        ),
      ).toEqual([['buildTool', 'MAVEN', 'pom.xml found']]);
      expect(inspected).toHaveBeenCalledWith(expect.objectContaining({ branch: 'develop' }));
    });

    it('keeps where the service runs when the sources do not show it', async () => {
      const stored = service();
      await renderScanning(
        {
          buildTool: 'MAVEN',
          deployTarget: null,
          summaryMessage: 'Discovered stack: MAVEN (JAVA)',
        },
        service({ deployment: { ...stored.deployment, target: 'OPENSHIFT' } }),
      );
      await scanRepository();

      expect(form.controls.build.controls.tool.value).toBe('MAVEN');
      expect(form.controls.deployment.controls.target.value).toBe('OPENSHIFT');
    });

    it('fills only the sections the pipeline shows: a SAST pipeline keeps its target, test command and SonarQube key', async () => {
      const stored = service();
      await renderScanning(
        {
          buildTool: 'MAVEN',
          deployTarget: 'OPENSHIFT',
          buildTasks: 'clean verify',
          unitTestTasks: 'test',
          sonarProjectKey: 'com.bbh:gui',
          summaryMessage: 'Discovered stack: MAVEN',
        },
        service({ sonar: { ...stored.sonar, projectKey: null } }),
      );
      const testsBefore = form.controls.unitTests.controls.command.controls.tasks.value;
      fixture.componentRef.setInput('pipeline', 'SAST');
      await fixture.whenStable();
      await scanRepository();

      expect(form.controls.build.controls.tool.value).toBe('MAVEN');
      expect(form.controls.build.controls.command.controls.tasks.value).toBe('clean verify');
      expect(form.controls.deployment.controls.target.value).toBe('VM');
      expect(form.controls.unitTests.controls.command.controls.tasks.value).toBe(testsBefore);
      expect(form.controls.sonar.controls.projectKey.value).toBeFalsy();
    });

    it('reads the default branch when the service names no target branch', async () => {
      await renderScanning(
        { summaryMessage: 'No build file found' },
        service({ scm: { ...service().scm, targetBranch: null } }),
      );
      await scanRepository();

      expect(reads).toEqual([[service().scm.repositoryUrl, null]]);
    });

    it('asks for the repository first and reads nothing without one', async () => {
      await renderScanning({}, service({ scm: { ...service().scm, repositoryUrl: null } }));
      await scanRepository();

      expect(reads).toEqual([]);
      expect(text(autofillBox().querySelector('.banner.danger'))).toBe(
        'Enter the repository URL first.',
      );
    });

    it('says why the sources could not be read and leaves the form as it was', async () => {
      await renderReading(
        throwError(
          () =>
            new HttpErrorResponse({
              status: 503,
              error: { detail: 'Bitbucket refused the generic user svc-oneview (HTTP 403).' },
            }),
        ),
        service(),
      );
      const before = JSON.stringify(form.getRawValue());
      await scanRepository();

      expect(text(autofillBox().querySelector('.banner.danger'))).toBe(
        'Bitbucket refused the generic user svc-oneview (HTTP 403).',
      );
      expect(JSON.stringify(form.getRawValue())).toBe(before);
      expect(readButton().disabled).toBe(false);
    });
  });

  describe('Run GoldenFix', () => {
    const box = () => checkboxOf(pane(), 'Run GoldenFix');
    const note = () => text(pane().querySelector('[data-testid=golden-fix-note]'));
    const stored = () => form.controls.goldenFix.controls.enabled.value;

    async function renderGoldenFix(enabled: boolean | null, libraryDefault: boolean | null) {
      const settings = globalSettings();
      await render(
        service({ goldenFix: { ...service().goldenFix, enabled } }),
        libraryDefault === null
          ? null
          : { ...settings, goldenFix: { ...settings.goldenFix, enabled: libraryDefault } },
      );
      await open('GoldenFix');
    }

    async function toggle() {
      box().click();
      await fixture.whenStable();
    }

    it.each([
      [
        null,
        true,
        true,
        'The service follows the Library default, which is on, also when that default changes.',
      ],
      [
        null,
        false,
        false,
        'The service follows the Library default, which is off, also when that default changes.',
      ],
      [
        false,
        true,
        false,
        'Set for this service; it differs from the Library default, which is on.',
      ],
      [
        true,
        false,
        true,
        'Set for this service; it differs from the Library default, which is off.',
      ],
      [
        null,
        null,
        true,
        'The service follows the Library default, also when that default changes.',
      ],
    ])(
      'is a checkbox that shows %s with the Library default %s as ticked: %s',
      async (enabled, libraryDefault, ticked, said) => {
        await renderGoldenFix(enabled, libraryDefault);

        expect(box().type).toBe('checkbox');
        expect(box().checked).toBe(ticked);
        expect(note()).toBe(said);
        expect(pane().querySelector('select')).toBeNull();
        expect(unexplained(pane())).toEqual([]);
      },
    );

    it('stores a choice that differs from the Library default and none that repeats it', async () => {
      await renderGoldenFix(null, true);

      await toggle();
      expect(stored()).toBe(false);
      expect(box().checked).toBe(false);
      expect(form.controls.goldenFix.dirty).toBe(true);

      await toggle();
      expect(stored()).toBeNull();
      expect(box().checked).toBe(true);
      expect(toServiceRequest(form).goldenFix.enabled).toBeNull();
    });

    it('stores what is ticked while the Library default is not known', async () => {
      await renderGoldenFix(null, null);

      await toggle();
      expect(stored()).toBe(false);
      await toggle();
      expect(stored()).toBe(true);
    });
  });
});
