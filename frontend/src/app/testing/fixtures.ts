import {
  AgileAccess,
  AgileApplication,
  AgileCategory,
  AgileDepartment,
  AgileDepartmentDashboard,
  AgileDepartmentRow,
  AgileExecutiveDashboard,
  AgileModel,
  AgilePermission,
  AgileProductDashboard,
  AgileProductRow,
  AgileQuestion,
  AgileRole,
  AgileRoles,
  AgileSettings,
  AgileSummary,
  AgileTotals,
  AssessmentStatus,
  AssessmentView,
  CategoryAverage,
  MaturityResults,
  MetricUse,
  MetricsCatalogue,
  MyQuestionnaire,
  NotificationView,
  Participant,
  QuestionVariant,
  Questionnaire,
  QuestionnaireResponse,
  ReportRequestPreview,
  ReportView,
  RoleAssignment,
  StatusCount,
} from '../agile/agile-models';
import { QuestionnaireDraft } from '../agile/questionnaire-rules';
import {
  DatabaseDefaults,
  DatabaseSettings,
  DatabaseTargetSettings,
  DecorationFinding,
  Department,
  DoraSummary,
  GlobalSettings,
  CreatedJenkinsJob,
  BitbucketAutomation,
  JenkinsAutomation,
  SourceInspection,
  MonitoringOverview,
  MonitoringStatus,
  Pipeline,
  PipelineHealth,
  PipelineKey,
  NodeBuildSettings,
  PipelineMonitoring,
  PipelineRun,
  PortfolioActivity,
  ProductHealth,
  ProductMonitoring,
  Product,
  ProductSummary,
  PullRequestDecoration,
  Service,
  ServicePipelines,
  ServiceTemplate,
  ToolCommand,
} from '../core/models';
import {
  QualityApplication,
  QualityApplicationDashboard,
  QualityApplicationRow,
  QualityBusinessService,
  QualityBusinessServiceDashboard,
  QualityBusinessServiceRow,
  QualityChart,
  QualityChartCategory,
  QualityDashboard,
  QualityDefaults,
  QualityGrafanaPanel,
  QualityGrafanaSettings,
  QualityPanel,
  QualitySummary,
  QualityTotals,
  QualityTrendPoint,
} from '../qa/qa-models';

export function command(overrides: Partial<ToolCommand> = {}): ToolCommand {
  return {
    tasks: [],
    flags: [],
    directory: null,
    mavenHome: null,
    environment: [],
    label: null,
    returnStdout: false,
    ...overrides,
  };
}

export function nodeBuild(overrides: Partial<NodeBuildSettings> = {}): NodeBuildSettings {
  return {
    enabled: false,
    directory: null,
    commands: [],
    installationName: null,
    nodePath: null,
    environment: [],
    registry: null,
    npmrcCredentialsId: null,
    timeoutMinutes: null,
    nexusIqScan: null,
    ...overrides,
  };
}

export function service(overrides: Partial<Service> = {}): Service {
  return {
    id: 10,
    name: 'gui',
    description: 'Angular front end',
    build: {
      tool: 'GRADLE',
      sourceDir: '.',
      javaPath: '/usr/lib/jvm/java-17-openjdk',
      autoSetup: false,
      buildPath: 'build/libs/*.jar',
      command: command({ tasks: ['clean', 'build'], flags: ['--refresh-dependencies'] }),
      liquibase: command(),
    },
    nodeBuild: nodeBuild(),
    unitTests: {
      command: command({ tasks: ['test', 'jacocoTestReport'] }),
      resultPattern: 'build/test-results/test/*.xml',
      rootDir: null,
      reportOutDir: null,
      allowEmptyResults: false,
      coverageReportPath: null,
      cypressEnabled: false,
      cypressCommand: null,
      cypressReportsDir: null,
      liquibase: command(),
      failPipelineOnTestFailure: false,
    },
    tests: {
      maxParallel: null,
      smokeMaxParallel: 10,
      regressionMaxParallel: null,
      performanceMaxParallel: null,
      smokeRequired: true,
      regressionRequired: true,
      performanceRequired: true,
      smokePollIntervalSec: null,
      regressionPollIntervalSec: null,
      performancePollIntervalSec: null,
    },
    testJobs: [
      {
        stage: 'SMOKE',
        name: 'smoke',
        type: 'LOCAL',
        job: 'CERT/gui-smoke',
        timeoutMinutes: 30,
        parameters: null,
        remoteJenkins: null,
        remoteJenkinsUrl: null,
        credentialsId: null,
        pollIntervalSec: null,
        tokenCredentialsId: null,
        abortTriggeredJob: false,
        overrideTrustAllCertificates: false,
        preventRemoteBuildQueue: false,
        trustAllCertificates: false,
        useCrumbCache: false,
        useJobInfoCache: false,
      },
    ],
    deployment: {
      target: 'VM',
      appName: null,
      artifactName: null,
      baseArtifactName: null,
      nexusDeliveryDisabled: false,
    },
    delivery: command(),
    nexusDelivery: {
      artifacts: [],
      group: null,
      artifact: null,
      repositoryUrl: null,
      allowInsecureProtocol: false,
      pull: command(),
      pullArtifacts: [],
      pullOutputDirectory: null,
      releaseEnabled: null,
      releaseRepositoryUrl: null,
      releaseRepositoryId: null,
      releaseCredentialsId: null,
      nugetSource: null,
      nugetCredentialsId: null,
      nugetReleaseSource: null,
      nugetReleaseCredentialsId: null,
      nugetPackagePattern: null,
      useProjectVersion: false,
    },
    urbanCode: {
      siteName: null,
      deployProcess: null,
      skipWait: false,
      deployWithSnapshot: true,
      updateSnapshotComponents: false,
      includeOnlyDeployVersions: true,
      deployOnlyChanged: false,
      deployDescription: null,
      requestProperties: null,
    },
    urbanCodeApplications: [
      {
        applicationName: 'CERT-GUI',
        order: 1,
        environments: ['DV', 'RD'],
        snapshotName: null,
        siteName: null,
        deployProcess: null,
        skipWait: null,
        deployWithSnapshot: null,
        updateSnapshotComponents: null,
        includeOnlyDeployVersions: null,
        deployOnlyChanged: null,
        deployDescription: null,
        description: null,
        requestProperties: null,
        components: [
          {
            componentName: 'CERT-GUI-app',
            baseDir: 'build/libs',
            fileIncludePatterns: '*.jar',
            fileExcludePatterns: null,
            versionPrefix: null,
            version: null,
            incrementalVersion: true,
            extensions: null,
            charset: null,
            pushDescription: null,
            versionProperties: null,
            versionDescription: null,
          },
        ],
      },
    ],
    sshTargets: {
      QC: {
        host: null,
        user: null,
        deployDir: '/opt/cert/gui',
        deployScript: null,
        versionFile: null,
      },
    },
    openShiftTargets: {},
    appScan: {
      applicationId: '109f44ac-cc06-4ca0-884e-d944904f7019',
      scanName: null,
      includedDirs: [],
      excludedDirs: [],
      compile: true,
      sourceCodeOnly: false,
      useConfigFile: false,
      insecureTls: false,
      clientPath: null,
      compileCommand: command(),
      liquibaseCompileCommand: command(),
      dastEnabled: false,
      dastTargetUrl: null,
      dastPresenceId: null,
      pollTimeoutMinutes: null,
      pollIntervalSeconds: null,
      clientLinuxUrl: null,
      clientWindowsUrl: null,
    },
    sonar: {
      projectName: 'CertScanner GUI',
      projectKey: 'cert-gui',
      installationName: null,
      credentialsId: null,
      authTokenCredentialsId: null,
      badgeToken: null,
      badgeCredentialsId: null,
      addBadges: false,
      fullBadges: false,
      command: command({ tasks: ['sonarqube'] }),
      serverUrl: null,
      sonarScannerVersion: null,
      waitForQualityGate: null,
      qualityGateTimeoutMinutes: null,
    },
    nexusIq: { serverUrl: null, credentialsId: null },
    nexusIqApplications: [
      {
        application: 'cert-gui',
        scanPatterns: ['**/build/libs/*.jar'],
        stage: 'build',
        failOnNetworkError: false,
      },
    ],
    scm: {
      repositoryUrl: 'https://bitbucket.bbh.com/projects/CERT/repos/gui',
      credentialsId: 'bitbucket-http-credentials',
      authType: 'BASIC',
      type: null,
      targetBranch: null,
      cloneUrl: null,
      reviewers: [],
      apiUrl: null,
      workspace: null,
      projectKey: null,
      repoSlug: null,
    },
    goldenFix: {
      enabled: null,
      minThreatLevel: null,
      ecosystems: [],
      goldenVersionTypes: [],
      excludeDirs: [],
      verifyMaxAttempts: null,
      verifyTimeoutMinutes: null,
      verifyMavenCommand: null,
      verifyGradleCommand: null,
      verifyNpmCommand: null,
      verifyPipCommand: null,
      verifyPubCommand: null,
      verifyNugetCommand: null,
      commitAuthorName: null,
      commitAuthorEmail: null,
      timeZone: null,
    },
    versionCatalogs: [],
    versionCatalogRepo: null,
    metrics: {
      enabled: true,
      influxProject: 'CERT-gui',
      influxEnv: 'test',
      influxUrl: null,
      influxCredentialsId: null,
    },
    flutter: {
      platform: null,
      modules: [],
      testModules: [],
      testSubmodules: [],
      testSubplugins: [],
      signingPasswordCredentialsId: null,
      prodLicenseCredentialsId: null,
      testLicenseCredentialsId: null,
      deliveryGroup: null,
      deliveryArtifact: null,
      deliveryPlugin: null,
      sonarSources: null,
      sonarTests: null,
      sonarFlutterPlugin: false,
      dartAnalyzeCommand: null,
    },
    ...overrides,
  };
}

export function anotherService(overrides: Partial<Service> = {}): Service {
  const stored = service();
  return service({
    id: 11,
    name: 'api',
    sonar: { ...stored.sonar, projectKey: 'cert-api' },
    metrics: { ...stored.metrics, influxProject: null },
    ...overrides,
  });
}

export function databaseSettings(overrides: Partial<DatabaseSettings> = {}): DatabaseSettings {
  return {
    changelogFile: 'db/changelog-master.xml',
    searchPath: null,
    oracleVersion: null,
    defaultSchema: null,
    liquibaseSchema: null,
    contexts: null,
    labels: null,
    parameters: [],
    requireRollback: null,
    tag: null,
    lockWaitMinutes: null,
    compileCheck: null,
    recompile: null,
    ignoreObjects: [],
    ignoreFiles: [],
    groupId: null,
    artifactId: null,
    nexusDelivery: null,
    mvnPath: null,
    snapshotRepositoryId: null,
    snapshotRepositoryUrl: null,
    releaseRepositoryId: null,
    releaseRepositoryUrl: null,
    testReset: null,
    utplsql: null,
    utplsqlPaths: null,
    utplsqlOwner: null,
    utplsqlSourcePath: null,
    utplsqlTestPath: null,
    utplsqlTimeoutMinutes: null,
    ...overrides,
  };
}

export function databaseTarget(
  overrides: Partial<DatabaseTargetSettings> = {},
): DatabaseTargetSettings {
  return {
    url: null,
    credentialsId: null,
    contexts: null,
    labels: null,
    defaultSchema: null,
    liquibaseSchema: null,
    parameters: [],
    timeoutMinutes: null,
    ...overrides,
  };
}

export function databaseService(overrides: Partial<Service> = {}): Service {
  const stored = service();
  const appId = '6f0c2a9e-4b1d-4e57-9a43-0d8e2f6b7c10';
  return service({
    id: 12,
    name: 'orders-db',
    description: null,
    build: { ...stored.build, tool: 'LIQUIBASE', buildPath: null, command: command() },
    unitTests: { ...stored.unitTests, command: command(), resultPattern: null },
    testJobs: [],
    urbanCodeApplications: [],
    sshTargets: {},
    appScan: {
      ...stored.appScan,
      applicationId: appId,
      compile: false,
    },
    sonar: { ...stored.sonar, projectName: null, projectKey: 'bbh-orders-db', command: command() },
    nexusIqApplications: [],
    scm: { ...stored.scm, repositoryUrl: 'https://bitbucket.bbh.com/projects/ORD/repos/orders' },
    metrics: { ...stored.metrics, influxProject: null },
    flutter: null,
    database: databaseSettings({
      parameters: ['app_role=orders_app_role'],
      groupId: 'com.bbh.orders',
      utplsql: true,
      utplsqlSourcePath: 'db/code',
      utplsqlTestPath: 'db/test',
    }),
    databaseTargets: {
      TEST: databaseTarget({
        url: 'jdbc:oracle:thin:@//dev-db.bbh.com:1521/ORDERS_CI',
        credentialsId: 'orders-db-test',
      }),
      RD: databaseTarget({
        url: 'jdbc:oracle:thin:@//rd-db.bbh.com:1521/ORDERS_RD',
        credentialsId: 'orders-db-rd',
      }),
      QC: databaseTarget({
        url: 'jdbc:oracle:thin:@tcps://qc-db.bbh.com:2484/ORDERS_QC?ssl_server_dn_match=true',
        credentialsId: 'orders-db-qc',
        parameters: ['app_role=orders_qc_role'],
      }),
    },
    ...overrides,
  });
}

export function product(overrides: Partial<Product> = {}): Product {
  return {
    id: 1,
    version: 3,
    code: 'CERT',
    name: 'CertScanner',
    description: 'TLS certificate scanner',
    ownerTeam: 'Technology Architecture',
    contactEmail: 'arch@bbh.com',
    apolloId: null,
    departmentId: 3,
    updatedAt: '2026-10-04T08:00:00Z',
    services: [service()],
    ...overrides,
  };
}

export function productSummary(overrides: Partial<ProductSummary> = {}): ProductSummary {
  return {
    id: 1,
    code: 'CERT',
    name: 'CertScanner',
    description: 'TLS certificate scanner',
    ownerTeam: 'Technology Architecture',
    departmentId: 3,
    departmentName: 'Corporate Technology',
    serviceCount: 2,
    pipelineCount: 3,
    activePipelineCount: 2,
    updatedAt: new Date().toISOString(),
    ...overrides,
  };
}

export function department(overrides: Partial<Department> = {}): Department {
  return {
    id: 3,
    name: 'Corporate Technology',
    version: 0,
    productCount: 1,
    serviceCount: 2,
    pipelineCount: 3,
    activePipelineCount: 2,
    ...overrides,
  };
}

export function pipeline(overrides: Partial<Pipeline> = {}): Pipeline {
  return {
    id: 100,
    productId: 1,
    productCode: 'CERT',
    productName: 'CertScanner',
    serviceId: 10,
    serviceName: 'gui',
    type: 'FULL',
    entryPoint: 'devSecOpsPipeline',
    agentLabels: ['linux-agent'],
    extendedPipelineJob: null,
    securityPipelineJob: null,
    jenkinsJob: 'DevSecOps/CERT/gui-full',
    jenkinsJobUrl: 'https://jenkins.bbh.com/job/DevSecOps/job/CERT/job/gui-full/',
    description: null,
    enabled: true,
    activeKey: {
      id: 1000,
      value: '6f1c2d3e-0000-4abc-9def-123456789abc',
      hint: '6f1c2d3e…9abc',
      status: 'ACTIVE',
      issuedAt: '2026-10-04T08:00:00Z',
      revokedAt: null,
      revokeReason: null,
      lastUsedAt: null,
    },
    influxProjectTag: 'CERT-gui',
    influxEnv: 'test',
    updatedAt: '2026-10-04T08:00:00Z',
    keys: null,
    version: 3,
    optionalSteps: [],
    ...overrides,
  };
}

export function serviceTemplate(overrides: Partial<ServiceTemplate> = {}): ServiceTemplate {
  return {
    version: 0,
    updatedAt: '2026-10-08T12:00:00Z',
    agentLabels: ['linux-agent'],
    jenkinsJob: 'DevSecOps/{CODE}/{service}-{type}',
    gradleTasks: 'clean build',
    gradleArtifact: 'build/libs/*.jar',
    gradleScanPattern: '**/build/libs/*.jar',
    mavenTasks: 'clean verify',
    mavenArtifact: 'target/*.jar',
    mavenScanPattern: '**/target/*.jar',
    flutterScanPattern: '**/pubspec.lock',
    deliveryTasks: 'deploy:deploy-file',
    nexusIqApplication: '{code}-{service}',
    repositoryUrl: 'https://bitbucket.bbh.com/projects/{CODE}/repos/{code}-{service}',
    bitbucketCredentialsId: 'bitbucket-http-credentials',
    openShiftProject: '{code}-{service}',
    imageRegistry: 'docker-qc.tools.bbh.com',
    healthCheckUrl: '/actuator/health',
    ...overrides,
  };
}

export function revokedKey(overrides: Partial<PipelineKey> = {}): PipelineKey {
  return {
    id: 999,
    value: null,
    hint: '1a2b3c4d…eeff',
    status: 'REVOKED',
    issuedAt: '2026-09-01T08:00:00Z',
    revokedAt: '2026-10-01T09:30:00Z',
    revokeReason: 'Leaked in a build log',
    lastUsedAt: '2026-09-30T10:00:00Z',
    ...overrides,
  };
}

export function servicePipelines(overrides: Partial<ServicePipelines> = {}): ServicePipelines {
  return {
    serviceId: 10,
    serviceName: 'gui',
    description: 'Angular front end',
    buildTool: 'GRADLE',
    deployTarget: 'VM',
    pipelines: [pipeline()],
    ...overrides,
  };
}

export function globalSettings(overrides: Partial<GlobalSettings> = {}): GlobalSettings {
  const zero = { maxCritical: 0, maxHigh: 0, maxMedium: 0 };
  return {
    version: 4,
    updatedAt: '2026-10-04T08:00:00Z',
    platform: {
      jenkinsUrl: 'https://jenkins.bbh.com',
      jenkinsLibrary: 'DevSecOpsJenkinsLibrary',
      asocUrl: 'https://bbh.cloud.appscan.com',
      appScanClientLinuxUrl: 'https://tools.bbh.com/nexus/SAClientUtil_Linux.zip',
      appScanClientWindowsUrl: 'https://tools.bbh.com/nexus/SAClientUtil_Win.zip',
      proxyHost: 'tstproxy.bbh.com',
      proxyPort: 9090,
      proxyUser: 'PROXY_ASOCJenk',
      oisHost: 'qcoisapi.bbh.com',
      sonarServerUrl: 'https://tools.bbh.com/sonar',
      sonarInstallationName: 'SonarQube',
      nexusIqServerUrl: 'https://tools.bbh.com/IQ',
      nexusIqCredentialsId: 'nexusiqP',
      nexusSnapshotRepositoryUrl: 'http://tools.bbh.com/nexus/content/repositories/snapshots/',
      nexusSnapshotRepositoryId: 'bbh-snapshots',
      influxWriteUrl: 'http://qcwsecopsmon1.testbbh.com:8086/api/v2/write',
      influxCredentialsId: 'influxdb-token',
      iosBuildAgent: 'mac002.bbh.com',
      influxUrl: null,
      influxOrg: null,
      influxBucket: null,
      influxToken: null,
      grafanaName: null,
      grafanaDashboardUrl: null,
      grafanaSecurityDashboardUrl: null,
      grafana2Name: null,
      grafana2DashboardUrl: null,
      grafana2SecurityDashboardUrl: null,
      oisLookupEnabled: true,
      oisCertificate: 'PROXY_ASOCJenk',
      oisLookupByAccountName: true,
      oisCaBundle: null,
      oisInsecure: false,
      oisCredentials: null,
    },
    deployment: {
      urbanCodeSiteName: 'deploy.bbh.com',
      urbanCodeDeployProcess: 'tomcat-app-process',
      rdHost: 'rdltaapps1.testbbh.com',
      qcHost: 'qcltaapps1.testbbh.com',
      sshUser: 'taadmin',
      deployScript: 'scripts/deployment/zero-downtime-deployment.sh',
      versionFile: 'scripts/deployment/version.properties',
    },
    limits: {
      SAST: { ...zero },
      SCA: { ...zero },
      NEXUS_IQ: { maxCritical: 0, maxHigh: 2, maxMedium: 10 },
      DAST: { ...zero },
    },
    scans: {
      coverageMinLine: 60,
      sastPrepareTimeoutMinutes: 120,
      sastPollTimeoutMinutes: 50,
      sastPollIntervalSeconds: 30,
      dastPollTimeoutMinutes: 60,
      dastPollIntervalSeconds: 60,
      dastReportTimeoutMinutes: 30,
      dastReportIntervalSeconds: 30,
      sonarWaitForQualityGate: true,
      sonarQualityGateTimeoutMinutes: 5,
      parallelStaticAnalysis: false,
      parallelDynamicAnalysis: false,
    },
    releaseGate: {
      scanners: ['SAST', 'SCA', 'NEXUS_IQ', 'DAST'],
      requireCoverage: true,
      stateFile: 'release-gate.json',
    },
    serviceDefaults: {
      buildTool: 'MAVEN',
      deployTarget: 'OPENSHIFT',
      sourceDir: 'app',
      testsMaxParallel: 20,
      nodeInstallationName: 'NodeJS-20',
      npmRegistry: null,
      npmrcCredentialsId: null,
      pluginRepositoriesEnabled: true,
      gradlePluginRepository: 'https://tools.bbh.com/nexus/repository/gradle-plugins/',
      mavenPluginRepository: 'https://tools.bbh.com/nexus/repository/maven-public/',
      releaseEnabled: true,
      releaseRepositoryUrl: null,
      releaseRepositoryId: null,
      releaseCredentialsId: null,
    },
    goldenFix: {
      enabled: true,
      minThreatLevel: 2,
      ecosystems: ['maven', 'npm', 'pypi', 'nuget'],
      goldenVersionTypes: [
        'recommended-non-breaking-with-dependencies',
        'recommended-non-breaking',
      ],
      excludeDirs: [],
      verifyMaxAttempts: 3,
      verifyTimeoutMinutes: 20,
      verifyMavenCommand: null,
      verifyGradleCommand: null,
      verifyNpmCommand: null,
      verifyPipCommand: null,
      verifyPubCommand: null,
      verifyNugetCommand: null,
      commitAuthorName: 'DevSecOps GoldenFix',
      commitAuthorEmail: 'devsecops-goldenfix@noreply.local',
      timeZone: null,
    },
    ...overrides,
  };
}

export function databaseDefaults(overrides: Partial<DatabaseDefaults> = {}): DatabaseDefaults {
  return {
    liquibaseHome: '/opt/liquibase/4.33.0',
    liquibaseUrl: null,
    liquibaseSha256: null,
    liquibaseJavaVersion: null,
    oracleJdbcPath: '/opt/oracle/ojdbc11.jar',
    oracleJdbcUrl: null,
    oracleJdbcSha256: null,
    utplsqlHome: null,
    utplsqlUrl:
      'https://tools.bbh.com/nexus/repository/raw-tools/utplsql/utPLSQL-cli/3.2.2/utPLSQL-cli.zip',
    utplsqlSha256: '15a3addd921b7f2e415537b47c18a4a9d3e0b70ff0e403943fd4c03b0ba02006',
    allowedTargets: ['dev-db.bbh.com', 'rd-db.bbh.com', 'qc-db.bbh.com'],
    snapshotRepositoryId: 'bbh-db-snapshots',
    snapshotRepositoryUrl: 'https://tools.bbh.com/nexus/repository/db-snapshots',
    releaseRepositoryId: 'bbh-db-releases',
    releaseRepositoryUrl: 'https://tools.bbh.com/nexus/repository/db-releases',
    ...overrides,
  };
}

export function pipelineRun(overrides: Partial<PipelineRun> = {}): PipelineRun {
  return {
    time: '2026-10-04T07:30:00Z',
    result: 'SUCCESS',
    branch: 'develop',
    build: 42,
    durationSeconds: 900,
    commit: 'a28ef0054e42c0ffee',
    job: 'DevSecOps/CERT/gui-full/develop',
    buildUrl: 'https://jenkins.bbh.com/job/DevSecOps/job/CERT/job/gui-full/job/develop/42/',
    stagesTotal: 12,
    passed: 10,
    notRequired: 0,
    warned: 1,
    failed: 1,
    blocked: 0,
    skipped: 0,
    ...overrides,
  };
}

export function decorationFinding(overrides: Partial<DecorationFinding> = {}): DecorationFinding {
  return {
    tool: 'AppScan SAST',
    severity: 'HIGH',
    file: 'src/main/java/com/bbh/cert/Login.java',
    line: 42,
    title: 'SQL Injection',
    description: 'User input reaches a database query.',
    remediation: 'Use a prepared statement.',
    ...overrides,
  };
}

export function pullRequestDecoration(
  overrides: Partial<PullRequestDecoration> = {},
): PullRequestDecoration {
  return {
    id: 31,
    pipelineId: 100,
    recordedAt: '2026-11-26T09:30:00Z',
    job: 'DevSecOps/CERT/gui-full',
    build: 42,
    branch: 'feature/login',
    commit: 'b815d55',
    service: 'gui',
    kind: 'BRANCH',
    repositoryUrl: 'https://bitbucket.bbh.com/projects/CERT/repos/gui',
    pullRequestId: '12',
    pullRequestUrl: 'https://bitbucket.bbh.com/projects/CERT/repos/gui/pull-requests/12',
    title: 'Add the login page',
    sourceBranch: 'feature/login',
    targetBranch: 'main',
    created: false,
    lineComments: 3,
    generalComments: 2,
    limited: false,
    maxComments: 25,
    findingsTotal: 3,
    summary: '## Security findings of gui',
    findings: [
      decorationFinding(),
      decorationFinding({ line: 77, title: 'Cross-site scripting' }),
      decorationFinding({
        tool: 'Nexus IQ',
        severity: null,
        file: 'build.gradle',
        line: null,
        title: 'org.apache.logging.log4j:log4j-core 2.14.1',
        remediation: 'Upgrade to 2.17.1',
      }),
    ],
    ...overrides,
  };
}

export function doraSummary(overrides: Partial<DoraSummary> = {}): DoraSummary {
  return {
    rangeDays: 30,
    runs: 40,
    deployments: 12,
    deploymentsPerWeek: 2.8,
    deploymentFrequencyLevel: 'HIGH',
    leadTimeMedianSeconds: 5400,
    leadTimeLevel: 'ELITE',
    changeFailureRatePercent: 12.5,
    changeFailureRateLevel: 'HIGH',
    meanTimeToRestoreSeconds: 7200,
    timeToRestoreLevel: 'HIGH',
    restores: 3,
    failingSince: null,
    averageDurationSeconds: 900,
    daily: [
      { date: '2026-10-03', runs: 3, failures: 1, deployments: 1 },
      { date: '2026-10-04', runs: 2, failures: 0, deployments: 2 },
    ],
    ...overrides,
  };
}

export function monitoringPipeline(overrides: Partial<Pipeline> = {}): Pipeline {
  const stored = pipeline();
  return pipeline({
    activeKey: { ...stored.activeKey!, value: null },
    keys: [],
    ...overrides,
  });
}

export function pipelineMonitoring(
  overrides: Partial<PipelineMonitoring> = {},
): PipelineMonitoring {
  return {
    pipeline: monitoringPipeline(),
    status: 'SUCCESS',
    lastRun: pipelineRun(),
    dora: doraSummary(),
    recentRuns: [pipelineRun(), pipelineRun({ build: 41, buildUrl: null, result: 'FAILURE' })],
    grafana: [
      {
        name: 'Grafana',
        dashboardUrl: 'https://grafana.bbh.com/d/adzfc54123/pipeline?var-project=CERT-gui',
      },
    ],
    metricsError: null,
    ...overrides,
  };
}

export function pipelineHealth(overrides: Partial<PipelineHealth> = {}): PipelineHealth {
  return {
    pipeline: monitoringPipeline(),
    status: 'SUCCESS',
    lastRun: pipelineRun(),
    ...overrides,
  };
}

export function productMonitoring(overrides: Partial<ProductMonitoring> = {}): ProductMonitoring {
  return {
    productId: 1,
    code: 'CERT',
    name: 'CertScanner',
    description: 'TLS certificate scanner',
    ownerTeam: 'Technology Architecture',
    overall: 'SUCCESS',
    pipelines: [pipelineHealth()],
    metricsError: null,
    ...overrides,
  };
}

export function productHealth(overrides: Partial<ProductHealth> = {}): ProductHealth {
  return {
    productId: 1,
    code: 'CERT',
    name: 'CertScanner',
    ownerTeam: 'Technology Architecture',
    departmentId: 3,
    serviceCount: 2,
    pipelineCount: 3,
    overall: 'SUCCESS',
    statusCounts: { SUCCESS: 2, FAILURE: 1 },
    lastRunAt: '2026-10-04T07:30:00Z',
    ...overrides,
  };
}

export function monitoringOverview(
  overrides: Partial<MonitoringOverview> = {},
): MonitoringOverview {
  return { products: [productHealth()], metricsError: null, ...overrides };
}

export function portfolioActivity(overrides: Partial<PortfolioActivity> = {}): PortfolioActivity {
  return { pipelines: 3, dora: doraSummary(), metricsError: null, ...overrides };
}

export function monitoringStatus(overrides: Partial<MonitoringStatus> = {}): MonitoringStatus {
  return {
    influxConfigured: true,
    influxReachable: true,
    influxError: null,
    ...overrides,
  };
}

export function qualityDefaults(overrides: Partial<QualityDefaults> = {}): QualityDefaults {
  return {
    targets: { coveragePercent: 80, passRatePercent: 95, maxCriticalDefects: 0 },
    version: null,
    updatedAt: null,
    ...overrides,
  };
}

export function qualityApplication(
  overrides: Partial<QualityApplication> = {},
): QualityApplication {
  return {
    productId: 1,
    code: 'CERT',
    name: 'CertScanner',
    apolloId: 'APL-1001',
    departmentId: 3,
    departmentName: 'Corporate Technology',
    lineOfBusiness: 'Technology',
    enabled: true,
    visible: true,
    setUp: true,
    qaLead: 'Ann Lee',
    sonarProjectKey: 'com.bbh:cert-scanner',
    defectProjectKey: 'CERT',
    dashboardUrl: 'https://grafana.bbh.com/d/cert-quality',
    targets: { coveragePercent: 85, passRatePercent: null, maxCriticalDefects: null },
    effectiveTargets: { coveragePercent: 85, passRatePercent: 95, maxCriticalDefects: 0 },
    version: 2,
    updatedAt: '2026-11-20T09:00:00Z',
    ...overrides,
  };
}

export function notInQuality(overrides: Partial<QualityApplication> = {}): QualityApplication {
  return qualityApplication({
    productId: 2,
    code: 'PAY',
    name: 'PayHub',
    apolloId: null,
    departmentId: 5,
    departmentName: 'Fund Services',
    lineOfBusiness: null,
    enabled: false,
    setUp: false,
    qaLead: null,
    sonarProjectKey: null,
    defectProjectKey: null,
    dashboardUrl: null,
    targets: { coveragePercent: null, passRatePercent: null, maxCriticalDefects: null },
    effectiveTargets: { coveragePercent: 80, passRatePercent: 95, maxCriticalDefects: 0 },
    version: null,
    updatedAt: null,
    ...overrides,
  });
}

export function jenkinsAutomation(overrides: Partial<JenkinsAutomation> = {}): JenkinsAutomation {
  return {
    version: 2,
    updatedAt: '2026-11-28T09:00:00Z',
    genericUser: 'svc-oneview',
    oisHost: 'ois-qc.bbh.com',
    oisApiKeySet: true,
    pollSchedule: 'H/5 * * * *',
    libraryRepositoryUrl: null,
    libraryVersion: 'main',
    libraryCredentialsId: null,
    ready: true,
    missing: [],
    ...overrides,
  };
}

export function noJenkinsAutomation(): JenkinsAutomation {
  return jenkinsAutomation({
    version: 0,
    updatedAt: null,
    genericUser: null,
    oisHost: null,
    oisApiKeySet: false,
    ready: false,
    missing: ['the generic user', 'the OIS host', 'the OIS API key'],
  });
}

export function bitbucketAutomation(
  overrides: Partial<BitbucketAutomation> = {},
): BitbucketAutomation {
  return {
    version: 1,
    updatedAt: '2026-11-30T09:00:00Z',
    genericUser: 'svc-oneview-bitbucket',
    oisHost: 'ois-qc.bbh.com',
    oisApiKeySet: true,
    ready: true,
    missing: [],
    ...overrides,
  };
}

export function noBitbucketAutomation(): BitbucketAutomation {
  return bitbucketAutomation({
    version: 0,
    updatedAt: null,
    genericUser: null,
    oisHost: null,
    oisApiKeySet: false,
    ready: false,
    missing: ['the generic user', 'the OIS host', 'the OIS API key'],
  });
}

export function sourceInspection(overrides: Partial<SourceInspection> = {}): SourceInspection {
  return {
    stack: {
      buildTool: 'MAVEN',
      primaryLanguage: 'JAVA',
      framework: null,
      deployTarget: 'OPENSHIFT',
      javaVersion: '21',
      gradleVersion: null,
      nodeBuildEnabled: false,
      nodeVersion: null,
      testRunner: null,
      unitTestTasks: 'test',
      buildTasks: 'clean verify',
      liquibaseDetected: false,
      dockerDetected: true,
      detectedMarkers: ['pom.xml'],
      summaryMessage: 'Discovered stack: MAVEN (JAVA)',
      resolvedParameters: [
        { field: 'buildTool', value: 'MAVEN', reason: 'pom.xml found' },
        { field: 'build.javaVersion', value: '21', reason: 'read from the build files' },
        { field: 'deployTarget', value: 'OPENSHIFT', reason: 'openshift folder found' },
      ],
    },
    branch: 'develop',
    jenkinsfilePath: 'Jenkinsfile',
    jenkinsfile: {
      libraries: ['DevSecOpsJenkinsLibrary'],
      entryPoint: 'devSecOpsPipeline',
      hasPipelineKey: false,
      agentLabels: ['maven-jdk21'],
    },
    ...overrides,
  };
}

export function createdJenkinsJob(overrides: Partial<CreatedJenkinsJob> = {}): CreatedJenkinsJob {
  return {
    pipelineIds: [100],
    jobUrl: 'https://jenkins.bbh.com/job/DevSecOps/job/PAY/job/payments-api-security/',
    jobPath: 'DevSecOps/PAY/payments-api-security',
    kind: 'PIPELINE',
    trigger:
      'Jenkins polls branch release of the repository on the schedule H/5 * * * * and builds when it changed.',
    jenkinsfilePath: 'ci/Jenkinsfile',
    libraryAttached: false,
    ...overrides,
  };
}

export function qualityTotals(overrides: Partial<QualityTotals> = {}): QualityTotals {
  return {
    applications: 2,
    testCases: 1840,
    testExecutions: 12480,
    automatedExecutions: 9360,
    manualExecutions: 3120,
    passed: 11980,
    failed: 500,
    passRate: 96,
    automationCoverage: 72.5,
    openDefects: 37,
    criticalDefects: 2,
    manualHoursSaved: 1560,
    status: 'NEEDS_ATTENTION',
    ...overrides,
  };
}

export function noQualityData(overrides: Partial<QualityTotals> = {}): QualityTotals {
  return qualityTotals({
    applications: 1,
    testCases: 0,
    testExecutions: 0,
    automatedExecutions: 0,
    manualExecutions: 0,
    passed: 0,
    failed: 0,
    passRate: null,
    automationCoverage: null,
    openDefects: 0,
    criticalDefects: 0,
    manualHoursSaved: 0,
    status: 'NO_DATA',
    ...overrides,
  });
}

export function qualityTrendPoint(overrides: Partial<QualityTrendPoint> = {}): QualityTrendPoint {
  return {
    date: '2026-12-01',
    automatedExecutions: 300,
    manualExecutions: 100,
    passed: 384,
    failed: 16,
    openDefects: 37,
    newDefects: 5,
    resolvedDefects: 7,
    automationCoverage: 72.5,
    ...overrides,
  };
}

export function qualityTrend(): QualityTrendPoint[] {
  return [
    qualityTrendPoint({
      date: '2026-11-17',
      automatedExecutions: 280,
      manualExecutions: 120,
      passed: 380,
      failed: 20,
      openDefects: 41,
      newDefects: 6,
      resolvedDefects: 3,
      automationCoverage: 70,
    }),
    qualityTrendPoint({
      date: '2026-11-24',
      automatedExecutions: 300,
      manualExecutions: 110,
      passed: 396,
      failed: 14,
      openDefects: 39,
      newDefects: 4,
      resolvedDefects: 6,
      automationCoverage: 71.5,
    }),
    qualityTrendPoint(),
  ];
}

export function qualityBusinessServiceRow(
  overrides: Partial<QualityBusinessServiceRow> = {},
): QualityBusinessServiceRow {
  return {
    departmentId: 3,
    name: 'Corporate Technology',
    lineOfBusiness: 'Technology',
    totals: qualityTotals(),
    ...overrides,
  };
}

export function qualityDashboard(overrides: Partial<QualityDashboard> = {}): QualityDashboard {
  return {
    range: '30d',
    source: 'SAMPLE',
    linesOfBusiness: ['Investor Services', 'Technology'],
    totals: qualityTotals({
      applications: 4,
      testCases: 2460,
      testExecutions: 16580,
      automatedExecutions: 11820,
      manualExecutions: 4760,
      passed: 15465,
      failed: 1115,
      passRate: 93.3,
      automationCoverage: 68.1,
      openDefects: 58,
      criticalDefects: 5,
      manualHoursSaved: 1970,
      status: 'AT_RISK',
    }),
    trend: qualityTrend(),
    businessServices: [
      qualityBusinessServiceRow(),
      qualityBusinessServiceRow({
        departmentId: 5,
        name: 'Fund Services',
        lineOfBusiness: 'Investor Services',
        totals: qualityTotals({
          applications: 1,
          testCases: 620,
          testExecutions: 4100,
          automatedExecutions: 2460,
          manualExecutions: 1640,
          passed: 3485,
          failed: 615,
          passRate: 85,
          automationCoverage: 55,
          openDefects: 21,
          criticalDefects: 3,
          manualHoursSaved: 410,
          status: 'AT_RISK',
        }),
      }),
      qualityBusinessServiceRow({
        departmentId: null,
        name: 'No business service',
        lineOfBusiness: null,
        totals: noQualityData(),
      }),
    ],
    ...overrides,
  };
}

export function qualityApplicationRow(
  overrides: Partial<QualityApplicationRow> = {},
): QualityApplicationRow {
  return {
    productId: 1,
    name: 'CertScanner',
    code: 'CERT',
    apolloId: 'APL-1001',
    totals: qualityTotals({
      applications: 1,
      testCases: 1200,
      testExecutions: 8200,
      automatedExecutions: 6560,
      manualExecutions: 1640,
      passed: 8036,
      failed: 164,
      passRate: 98,
      automationCoverage: 80,
      openDefects: 12,
      criticalDefects: 0,
      manualHoursSaved: 1093,
      status: 'ON_TARGET',
    }),
    ...overrides,
  };
}

export function qualityBusinessServiceDashboard(
  overrides: Partial<QualityBusinessServiceDashboard> = {},
): QualityBusinessServiceDashboard {
  return {
    range: '30d',
    source: 'SAMPLE',
    businessService: {
      departmentId: 3,
      name: 'Corporate Technology',
      lineOfBusiness: 'Technology',
    },
    totals: qualityTotals(),
    trend: qualityTrend(),
    applications: [
      qualityApplicationRow(),
      qualityApplicationRow({
        productId: 3,
        name: 'Ledger',
        code: 'LEDG',
        apolloId: null,
        totals: qualityTotals({
          applications: 1,
          testCases: 640,
          testExecutions: 4280,
          automatedExecutions: 2800,
          manualExecutions: 1480,
          passed: 3944,
          failed: 336,
          passRate: 92.1,
          automationCoverage: 58.4,
          openDefects: 25,
          criticalDefects: 2,
          manualHoursSaved: 467,
          status: 'NEEDS_ATTENTION',
        }),
      }),
    ],
    ...overrides,
  };
}

const QUALITY_CHARTS: readonly [QualityChart, QualityChartCategory, string][] = [
  ['TEST_EXECUTION_TRENDS', 'TEST_EXECUTION', 'Test execution trends'],
  ['PASSED_VS_FAILED', 'TEST_EXECUTION', 'Passed vs failed tests'],
  ['EXECUTION_HISTORY', 'TEST_EXECUTION', 'Test execution history'],
  ['AUTOMATED_EXECUTIONS', 'AUTOMATED_TESTING', 'Automated test executions'],
  ['AUTOMATION_COVERAGE', 'AUTOMATED_TESTING', 'Automation coverage'],
  ['AUTOMATION_TRENDS', 'AUTOMATED_TESTING', 'Automation trends'],
  ['MANUAL_EXECUTIONS', 'MANUAL_TESTING', 'Manual test executions'],
  ['MANUAL_TEST_CASES', 'MANUAL_TESTING', 'Manual test cases'],
  ['MANUAL_TESTING_TRENDS', 'MANUAL_TESTING', 'Manual testing trends'],
  ['MANUAL_HOURS_SAVED', 'MANUAL_TESTING', 'Manual hours saved'],
  ['OPEN_DEFECTS', 'QUALITY_ISSUES', 'Open defects'],
  ['DEFECT_SEVERITY', 'QUALITY_ISSUES', 'Defect severity distribution'],
  ['DEFECT_TRENDS', 'QUALITY_ISSUES', 'Defect trends'],
  ['CODE_QUALITY', 'QUALITY_ISSUES', 'Code quality'],
];

export function qualityPanels(
  configured: Partial<Record<QualityChart, Partial<QualityPanel>>> = {},
): QualityPanel[] {
  return QUALITY_CHARTS.map(([chart, category, title]) => ({
    chart,
    category,
    title,
    embedUrl: null,
    dashboardUrl: null,
    ...configured[chart],
  }));
}

export function qualityApplicationDashboard(
  overrides: Partial<QualityApplicationDashboard> = {},
): QualityApplicationDashboard {
  return {
    range: '30d',
    source: 'SAMPLE',
    application: {
      productId: 1,
      name: 'CertScanner',
      code: 'CERT',
      apolloId: 'APL-1001',
      departmentId: 3,
      departmentName: 'Corporate Technology',
      lineOfBusiness: 'Technology',
      qaLead: 'Ann Lee',
      enabled: true,
    },
    totals: qualityApplicationRow().totals,
    trend: qualityTrend(),
    defectsBySeverity: [
      { severity: 'CRITICAL', count: 0 },
      { severity: 'HIGH', count: 2 },
      { severity: 'MEDIUM', count: 6 },
      { severity: 'LOW', count: 4 },
    ],
    targets: { coverageTarget: 80, passRateTarget: 95, maxCriticalDefects: 0 },
    panels: qualityPanels(),
    ...overrides,
  };
}

export function qualitySummary(overrides: Partial<QualitySummary> = {}): QualitySummary {
  return {
    source: 'SAMPLE',
    applications: 3,
    notSetUp: 1,
    automationCoverage: 68.1,
    openDefects: 58,
    status: 'AT_RISK',
    ...overrides,
  };
}

export function qualityBusinessService(
  overrides: Partial<QualityBusinessService> = {},
): QualityBusinessService {
  return {
    departmentId: 3,
    name: 'Corporate Technology',
    lineOfBusiness: 'Technology',
    applicationCount: 1,
    version: 1,
    ...overrides,
  };
}

export function qualityBusinessServices(): QualityBusinessService[] {
  return [
    qualityBusinessService(),
    qualityBusinessService({
      departmentId: 4,
      name: 'Custody',
      lineOfBusiness: null,
      applicationCount: 0,
      version: null,
    }),
    qualityBusinessService({
      departmentId: 5,
      name: 'Fund Services',
      lineOfBusiness: 'Investor Services',
      applicationCount: 2,
      version: 0,
    }),
  ];
}

export function qualityGrafanaPanels(
  configured: Partial<Record<QualityChart, Partial<QualityGrafanaPanel>>> = {},
): QualityGrafanaPanel[] {
  return QUALITY_CHARTS.map(([chart, category, title]) => ({
    chart,
    category,
    title,
    panelId: null,
    dashboardUrl: null,
    ...configured[chart],
  }));
}

export function qualityGrafanaSettings(
  overrides: Partial<QualityGrafanaSettings> = {},
): QualityGrafanaSettings {
  return {
    dashboardUrl: 'https://grafana.bbh.com/d/qm-quality/quality',
    variable: null,
    panels: qualityGrafanaPanels({
      TEST_EXECUTION_TRENDS: { panelId: 2 },
      OPEN_DEFECTS: { panelId: 14, dashboardUrl: 'https://grafana.bbh.com/d/qm-defects/defects' },
    }),
    version: 3,
    ...overrides,
  };
}

const AGILE_STATUS_LABELS: [AssessmentStatus, string][] = [
  ['NOT_STARTED', 'Not started'],
  ['REQUESTED', 'Requested'],
  ['IN_PROGRESS', 'In progress'],
  ['READY_FOR_REVIEW', 'Ready for review'],
  ['REPORT_REQUESTED', 'Report requested'],
  ['UNDER_REVIEW', 'Under review'],
  ['COMPLETED', 'Completed'],
  ['OVERDUE', 'Overdue'],
];

const AGILE_CATEGORIES: [number, string, string, number | null, number | null][] = [
  [1, 'VD', 'Value Delivery', 2.6, 2.4],
  [2, 'AR', 'Adaptability & Responsiveness to Change', 2.1, 2.3],
  [3, 'TE', 'Team Empowerment', 3.05, 2.8],
  [4, 'OL', 'Organizational & Leadership Support', 1.75, 2],
  [5, 'TX', 'Technical Excellence', 2.4, 2.2],
  [6, 'CI', 'Continuous Improvements', 2.9, 2.5],
];

export function agileAccess(overrides: Partial<AgileAccess> = {}): AgileAccess {
  return {
    user: { email: 'admin@bbh.com', displayName: 'OneView Administrator' },
    viewingAs: null,
    administrator: true,
    roles: [],
    executive: true,
    configure: true,
    people: ['ann.lee@bbh.com', 'joe.coach@bbh.com', 'sam.owner@bbh.com'],
    ...overrides,
  };
}

export function departmentHeadAccess(overrides: Partial<AgileAccess> = {}): AgileAccess {
  return agileAccess({
    user: { email: 'ann.lee@bbh.com', displayName: 'ann.lee@bbh.com' },
    viewingAs: 'ann.lee@bbh.com',
    administrator: false,
    roles: [
      {
        role: 'DEPARTMENT_HEAD',
        pillar: null,
        departmentId: 3,
        departmentName: 'Corporate Technology',
        productId: null,
        productName: null,
        departmentDashboard: true,
      },
    ],
    executive: false,
    configure: false,
    ...overrides,
  });
}

export function agileQuestion(overrides: Partial<AgileQuestion> = {}): AgileQuestion {
  return {
    id: 101,
    categoryId: 1,
    code: 'Q10',
    title: 'How often does the team deliver working software?',
    shortTitle: 'Delivery cadence',
    help: 'Think of the last three months.',
    levels: [
      'No regular delivery',
      'Delivery a few times a year',
      'Delivery every quarter',
      'Delivery every month',
      'Delivery every sprint or more often',
    ],
    recommendation: 'Shorten the release cycle step by step.',
    teamControlled: true,
    position: 1,
    active: true,
    variants: 0,
    version: 1,
    ...overrides,
  };
}

export function agileCategory(overrides: Partial<AgileCategory> = {}): AgileCategory {
  return {
    id: 1,
    code: 'VD',
    name: 'Value Delivery',
    description: 'How the team delivers value to its users.',
    position: 1,
    active: true,
    version: 1,
    questions: [agileQuestion()],
    ...overrides,
  };
}

export function agileModel(overrides: Partial<AgileModel> = {}): AgileModel {
  return {
    levels: [
      { level: 0, name: 'NON-EXISTENT', label: 'Non-existent', description: 'Not started.' },
      { level: 1, name: 'JUST STARTED', label: 'Just started', description: 'First practices.' },
      { level: 2, name: 'DEFINED', label: 'Defined', description: 'A process is in place.' },
      { level: 3, name: 'MATURING', label: 'Maturing', description: 'The process is measured.' },
      { level: 4, name: 'SEASONED', label: 'Seasoned', description: 'The team improves itself.' },
    ],
    categories: AGILE_CATEGORIES.map(([id, code, name], index) =>
      agileCategory({
        id,
        code,
        name,
        position: index + 1,
        questions: [agileQuestion({ id: 100 + id, categoryId: id, code: `Q${id}0` })],
      }),
    ),
    respondentRoles: ['Business Analyst', 'Developer', 'Product Owner', 'Tester'],
    agreements: [
      { key: 'TEAM_RESULTS', text: "I'd like to see the results of assessment for my team" },
      {
        key: 'ORGANIZATION_RESULTS',
        text: "I'd like to see the results of assessment for the whole organization",
      },
      {
        key: 'SHARE_DETAILS',
        text: "I'd like to share more details about my team's way of working",
      },
    ],
    pillars: [
      'IT Shared Services',
      'Custody & Markets & AI Lab',
      'Fund Services & ETF',
      'Capital Partners Technology',
      'Corporate Technology',
      'Other',
    ],
    frameworks: [
      { key: 'SCRUM', label: 'Scrum' },
      { key: 'KANBAN', label: 'Kanban' },
      { key: 'SAFE', label: 'SAFe' },
      { key: 'OTHER', label: 'Other' },
    ],
    statuses: AGILE_STATUS_LABELS.map(([key, label]) => ({ key, label })),
    roles: [
      { key: 'ADMIN', label: 'Administrator' },
      { key: 'EXECUTIVE', label: 'Executive / Pillar manager' },
      { key: 'DEPARTMENT_HEAD', label: 'Department head' },
      { key: 'SYSTEM_OWNER', label: 'System owner' },
      { key: 'TEAM_OWNER', label: 'Team owner' },
      { key: 'TEAM_MEMBER', label: 'Team member' },
      { key: 'AGILE_COACH', label: 'Agile coach' },
    ],
    permissions: [
      {
        key: 'REQUEST_ASSESSMENT',
        label: 'Request assessment',
        description: 'Ask for an assessment of a product.',
      },
      {
        key: 'CONFIGURE',
        label: 'Configure Agile COE',
        description: 'Change the set-up of Agile COE in OneView Admin.',
      },
    ],
    ...overrides,
  };
}

export function agileTotals(overrides: Partial<AgileTotals> = {}): AgileTotals {
  return {
    products: 12,
    requested: 1,
    inProgress: 4,
    completed: 5,
    overdue: 1,
    notStarted: 1,
    averageMaturity: 2.47,
    maturityLabel: 'Defined',
    participationRate: 64.5,
    ...overrides,
  };
}

export function statusCounts(
  counts: Partial<Record<AssessmentStatus, number>> = {
    NOT_STARTED: 1,
    REQUESTED: 1,
    IN_PROGRESS: 2,
    READY_FOR_REVIEW: 1,
    UNDER_REVIEW: 1,
    COMPLETED: 5,
    OVERDUE: 1,
  },
): StatusCount[] {
  return AGILE_STATUS_LABELS.map(([status]) => ({ status, products: counts[status] ?? 0 }));
}

export function categoryAverages(compared = false): CategoryAverage[] {
  return AGILE_CATEGORIES.map(([categoryId, code, name, average, comparison]) => ({
    categoryId,
    code,
    name,
    average,
    comparison: compared ? comparison : null,
  }));
}

export function agileDepartmentRow(
  overrides: Partial<AgileDepartmentRow> = {},
): AgileDepartmentRow {
  return {
    departmentId: 3,
    name: 'Corporate Technology',
    pillar: 'Corporate Technology',
    totals: agileTotals({
      products: 7,
      requested: 1,
      inProgress: 2,
      completed: 3,
      overdue: 0,
      notStarted: 1,
      averageMaturity: 2.61,
      maturityLabel: 'Defined',
      participationRate: 71.4,
    }),
    ...overrides,
  };
}

export function agileExecutiveDashboard(
  overrides: Partial<AgileExecutiveDashboard> = {},
): AgileExecutiveDashboard {
  return {
    period: 'LATEST',
    periods: [
      { key: 'LATEST', label: 'Latest assessment' },
      { key: '2026-H2', label: '2026 H2' },
      { key: '2026-H1', label: '2026 H1' },
    ],
    pillars: ['Corporate Technology', 'Fund Services & ETF'],
    totals: agileTotals(),
    statusDistribution: statusCounts(),
    categories: categoryAverages(),
    maturityByDepartment: [
      { departmentId: 3, name: 'Corporate Technology', average: 2.61 },
      { departmentId: 5, name: 'Fund Services', average: 2.2 },
      { departmentId: null, name: 'No department', average: null },
    ],
    completionTrend: [
      { month: '2026-09', requested: 2, completed: 0 },
      { month: '2026-10', requested: 3, completed: 2 },
      { month: '2026-11', requested: 1, completed: 3 },
    ],
    maturityDistribution: [
      { level: 0, label: 'Non-existent', products: 0 },
      { level: 1, label: 'Just started', products: 1 },
      { level: 2, label: 'Defined', products: 3 },
      { level: 3, label: 'Maturing', products: 1 },
      { level: 4, label: 'Seasoned', products: 0 },
    ],
    sample: false,
    departments: [
      agileDepartmentRow(),
      agileDepartmentRow({
        departmentId: 5,
        name: 'Fund Services',
        pillar: 'Fund Services & ETF',
        totals: agileTotals({
          products: 4,
          requested: 0,
          inProgress: 2,
          completed: 2,
          overdue: 1,
          notStarted: 0,
          averageMaturity: 2.2,
          participationRate: 55,
        }),
      }),
      agileDepartmentRow({
        departmentId: null,
        name: 'No department',
        pillar: null,
        totals: agileTotals({
          products: 1,
          requested: 0,
          inProgress: 0,
          completed: 0,
          overdue: 0,
          notStarted: 1,
          averageMaturity: null,
          maturityLabel: null,
          participationRate: null,
        }),
      }),
    ],
    ...overrides,
  };
}

export function agileProductRow(overrides: Partial<AgileProductRow> = {}): AgileProductRow {
  return {
    productId: 1,
    name: 'CertScanner',
    code: 'CERT',
    apolloId: 'APM0012345',
    teamName: 'Cert Squad',
    status: 'COMPLETED',
    assessmentId: 31,
    invited: 10,
    responded: 8,
    participationRate: 80,
    maturity: 2.61,
    maturityLabel: 'Defined',
    preliminary: false,
    lastAssessmentOn: '2026-11-20',
    nextAssessmentDueOn: '2027-05-20',
    permissions: ['VIEW_PRODUCT', 'VIEW_RESULTS', 'REQUEST_ASSESSMENT'],
    open: false,
    ...overrides,
  };
}

export function agileDepartmentDashboard(
  overrides: Partial<AgileDepartmentDashboard> = {},
): AgileDepartmentDashboard {
  return {
    department: { departmentId: 3, name: 'Corporate Technology', pillar: 'Corporate Technology' },
    period: 'LATEST',
    periods: [
      { key: 'LATEST', label: 'Latest assessment' },
      { key: '2026-H2', label: '2026 H2' },
    ],
    totals: agileTotals({
      products: 3,
      requested: 0,
      inProgress: 1,
      completed: 1,
      overdue: 0,
      notStarted: 1,
      averageMaturity: 2.4,
      participationRate: 66.7,
    }),
    statusDistribution: statusCounts({ NOT_STARTED: 1, IN_PROGRESS: 1, COMPLETED: 1 }),
    categories: categoryAverages(true),
    sample: false,
    products: [
      agileProductRow(),
      agileProductRow({
        productId: 6,
        name: 'Ledger',
        code: 'LEDG',
        apolloId: null,
        teamName: 'Ledger Team',
        status: 'IN_PROGRESS',
        open: true,
        assessmentId: 40,
        invited: 6,
        responded: 3,
        participationRate: 50,
        maturity: 2.19,
        maturityLabel: 'Defined',
        preliminary: true,
        lastAssessmentOn: null,
        nextAssessmentDueOn: null,
      }),
      agileProductRow({
        productId: 7,
        name: 'Vault',
        code: 'VAULT',
        apolloId: 'APM0077777',
        teamName: null,
        status: 'NOT_STARTED',
        assessmentId: null,
        invited: 0,
        responded: 0,
        participationRate: null,
        maturity: null,
        maturityLabel: null,
        preliminary: false,
        lastAssessmentOn: null,
        nextAssessmentDueOn: null,
        permissions: ['VIEW_PRODUCT'],
      }),
    ],
    permissions: ['VIEW_DEPARTMENT_DASHBOARD', 'REQUEST_ASSESSMENT'],
    ...overrides,
  };
}

export function agileSummary(overrides: Partial<AgileSummary> = {}): AgileSummary {
  return {
    products: 12,
    notTakingPart: 2,
    inProgress: 4,
    completed: 5,
    overdue: 1,
    averageMaturity: 2.47,
    maturityLabel: 'Defined',
    sample: false,
    ...overrides,
  };
}

export function assessmentView(overrides: Partial<AssessmentView> = {}): AssessmentView {
  return {
    id: 40,
    productId: 1,
    stage: 'IN_PROGRESS',
    status: 'IN_PROGRESS',
    requestedAt: '2026-11-02T09:00:00Z',
    requestedBy: 'ann.lee@bbh.com',
    requestNote: 'Before the next planning.',
    startedAt: '2026-11-04T10:30:00Z',
    startedBy: 'sam.owner@bbh.com',
    ownerEmail: 'sam.owner@bbh.com',
    dueOn: '2026-11-18',
    invitationText: 'Please fill in the questionnaire.',
    thresholdPercent: 70,
    minimumResponses: 3,
    invited: 10,
    responded: 5,
    participationRate: 50,
    thresholdReached: false,
    responsesNeeded: 2,
    thresholdReachedAt: null,
    reportRequestedAt: null,
    reportRequestedBy: null,
    reportRecipient: null,
    reportNote: null,
    reviewStartedAt: null,
    reviewer: null,
    completedAt: null,
    validUntil: null,
    cancelledAt: null,
    resultsVisible: false,
    preliminary: true,
    overallScore: null,
    overallLabel: null,
    satisfaction: null,
    reports: 0,
    version: 2,
    ...overrides,
  };
}

export function completedAssessment(overrides: Partial<AssessmentView> = {}): AssessmentView {
  return assessmentView({
    id: 31,
    stage: 'COMPLETED',
    status: 'COMPLETED',
    requestedAt: '2026-05-04T09:00:00Z',
    startedAt: '2026-05-06T09:00:00Z',
    dueOn: '2026-05-20',
    responded: 8,
    participationRate: 80,
    thresholdReached: true,
    responsesNeeded: 0,
    thresholdReachedAt: '2026-05-12T14:00:00Z',
    reportRequestedAt: '2026-05-14T08:00:00Z',
    reportRequestedBy: 'sam.owner@bbh.com',
    reportRecipient: 'agilecoreteam@bbh.com',
    reviewStartedAt: '2026-05-15T08:00:00Z',
    reviewer: 'joe.coach@bbh.com',
    completedAt: '2026-05-20T16:00:00Z',
    validUntil: '2026-11-20',
    resultsVisible: true,
    preliminary: false,
    overallScore: 2.61,
    overallLabel: 'Defined',
    satisfaction: 3.4,
    reports: 1,
    version: 6,
    ...overrides,
  });
}

export function agileProductDashboard(
  overrides: Partial<AgileProductDashboard> = {},
): AgileProductDashboard {
  return {
    product: {
      productId: 1,
      name: 'CertScanner',
      code: 'CERT',
      apolloId: 'APM0012345',
      departmentId: 3,
      departmentName: 'Corporate Technology',
      pillar: 'Corporate Technology',
      enabled: true,
      teamName: 'Cert Squad',
      framework: 'SCRUM',
      coach: 'Joe Coach',
      coachEmail: 'joe.coach@bbh.com',
      sample: false,
    },
    status: 'IN_PROGRESS',
    current: assessmentView(),
    history: [assessmentView(), completedAssessment()],
    nextAssessmentDueOn: '2026-11-20',
    settings: {
      participationThreshold: 70,
      minimumResponses: 3,
      validityMonths: 6,
      validityConfirmed: false,
      reminderAfterDays: 7,
      responseDays: 14,
      coachEmail: 'agilecoreteam@bbh.com',
      invitationText: 'Please fill in the questionnaire.',
    },
    myQuestionnaire: null,
    permissions: ['VIEW_PRODUCT', 'VIEW_RESULTS', 'REQUEST_ASSESSMENT'],
    ...overrides,
  };
}

export function participant(overrides: Partial<Participant> = {}): Participant {
  return {
    id: 501,
    email: 'dev.one@bbh.com',
    name: 'Dev One',
    invitedAt: '2026-11-04T10:30:00Z',
    completedOn: null,
    reminders: 0,
    remindedAt: null,
    link: null,
    ...overrides,
  };
}

export function maturityResults(overrides: Partial<MaturityResults> = {}): MaturityResults {
  return {
    assessmentId: 40,
    preliminary: true,
    responses: 5,
    invited: 10,
    overall: 2.21,
    overallLabel: 'Defined',
    satisfaction: 3.4,
    satisfactionDistribution: [0, 1, 1, 2, 1],
    categories: AGILE_CATEGORIES.map(([categoryId, code, name, average]) => ({
      categoryId,
      code,
      name,
      average,
      label: 'Defined',
      unknownShare: 10,
      uncertain: false,
      previousAverage: null,
      questions: [
        {
          questionId: 100 + categoryId,
          code: `Q${categoryId}0`,
          title: 'How often does the team deliver working software?',
          shortTitle: 'Delivery cadence',
          average,
          label: 'Defined',
          unknownShare: 10,
          uncertain: false,
          counts: [0, 1, 2, 1, 1],
        },
      ],
    })),
    distribution: [
      { level: 0, label: 'Non-existent', questions: 0 },
      { level: 1, label: 'Just started', questions: 1 },
      { level: 2, label: 'Defined', questions: 4 },
      { level: 3, label: 'Maturing', questions: 1 },
      { level: 4, label: 'Seasoned', questions: 0 },
    ],
    unknown: { answers: 3, total: 30, share: 10 },
    previous: null,
    supportTopics: [{ name: 'Testing', count: 2, share: 40 }],
    comments: [{ category: 'Value Delivery', text: 'Releases take too long.' }],
    supportTexts: ['More time for test automation.'],
    uncertainPercent: 25,
    ...overrides,
  };
}

export function reportRequestPreview(
  overrides: Partial<ReportRequestPreview> = {},
): ReportRequestPreview {
  return {
    recipient: 'joe.coach@bbh.com',
    copyTo: 'sam.owner@bbh.com',
    subject: 'Agile maturity assessment of Cert Squad: request for report',
    invited: 10,
    responded: 7,
    participationRate: 70,
    documents: [
      { kind: 'XLSX', fileName: 'Cert Squad - assessment data.xlsx' },
      { kind: 'DOCX', fileName: 'Cert Squad - summary brief draft.docx' },
      { kind: 'PPTX', fileName: 'Cert Squad - report draft.pptx' },
    ],
    ...overrides,
  };
}

export function reportView(overrides: Partial<ReportView> = {}): ReportView {
  return {
    id: 71,
    assessmentId: 31,
    fileName: 'Cert Squad - final report.pdf',
    contentType: 'application/pdf',
    size: 482133,
    note: null,
    uploadedBy: 'joe.coach@bbh.com',
    uploadedAt: '2026-05-20T16:00:00Z',
    ...overrides,
  };
}

export function notificationView(overrides: Partial<NotificationView> = {}): NotificationView {
  return {
    id: 901,
    assessmentId: 40,
    kind: 'INVITATION',
    recipient: 'dev.one@bbh.com',
    copyTo: null,
    subject: 'Agile maturity assessment of Cert Squad',
    body: 'Please fill in the questionnaire.',
    attachments: [],
    delivery: 'RECORDED',
    deliveryDetail: 'Recorded, not sent: no delivery address is configured for Agile COE.',
    createdAt: '2026-11-04T10:30:00Z',
    createdBy: 'sam.owner@bbh.com',
    ...overrides,
  };
}

export function questionnaire(overrides: Partial<Questionnaire> = {}): Questionnaire {
  const model = agileModel();
  return {
    token: 'tok-5f2c9a7e41d84b0c93e6a1b2c3d4e5f6',
    state: 'OPEN',
    product: {
      name: 'CertScanner',
      teamName: 'Cert Squad',
      departmentName: 'Corporate Technology',
      pillar: 'Corporate Technology',
    },
    dueOn: '2026-11-18',
    respondentRoles: model.respondentRoles,
    agreements: model.agreements,
    levels: model.levels,
    categories: model.categories.map((category) => ({
      categoryId: category.id,
      code: category.code,
      name: category.name,
      description: category.description,
      questions: category.questions.map((question) => ({
        questionId: question.id,
        code: question.code,
        title: question.title,
        help: question.help,
        levels: question.levels,
      })),
    })),
    ...overrides,
  };
}

export function myQuestionnaire(overrides: Partial<MyQuestionnaire> = {}): MyQuestionnaire {
  return {
    token: 'tok-5f2c9a7e41d84b0c93e6a1b2c3d4e5f6',
    productId: 1,
    productName: 'CertScanner',
    teamName: 'Cert Squad',
    departmentName: 'Corporate Technology',
    dueOn: '2026-11-18',
    ...overrides,
  };
}

export function questionnaireResponse(
  overrides: Partial<QuestionnaireResponse> = {},
): QuestionnaireResponse {
  return {
    roles: ['Developer'],
    organization: null,
    agreements: { TEAM_RESULTS: 'YES', ORGANIZATION_RESULTS: 'NOT_SURE', SHARE_DETAILS: 'NO' },
    contact: null,
    satisfaction: 4,
    supportNeeds: 'More time for test automation.',
    answers: [
      { questionId: 101, level: 3 },
      { questionId: 102, level: null },
    ],
    comments: [{ categoryId: 1, text: 'Releases take too long.' }],
    ...overrides,
  };
}

export function agileSettings(overrides: Partial<AgileSettings> = {}): AgileSettings {
  return {
    participationThreshold: 70,
    minimumResponses: 3,
    validityMonths: 6,
    validityConfirmed: false,
    reminderAfterDays: 7,
    responseDays: 14,
    coachEmail: 'agilecoreteam@bbh.com',
    portalUrl: 'https://oneview.bbh.com',
    invitationText: 'Please fill in the questionnaire.',
    delivery: { mode: 'RECORD_ONLY' },
    version: 1,
    ...overrides,
  };
}

export function agileDepartment(overrides: Partial<AgileDepartment> = {}): AgileDepartment {
  return {
    departmentId: 3,
    name: 'Corporate Technology',
    pillar: 'Corporate Technology',
    productCount: 1,
    version: 1,
    ...overrides,
  };
}

export function agileDepartments(): AgileDepartment[] {
  return [
    agileDepartment(),
    agileDepartment({
      departmentId: 4,
      name: 'Custody',
      pillar: null,
      productCount: 0,
      version: null,
    }),
    agileDepartment({
      departmentId: 5,
      name: 'Fund Services',
      pillar: 'Fund Services & ETF',
      productCount: 2,
      version: 0,
    }),
  ];
}

export function agileApplication(overrides: Partial<AgileApplication> = {}): AgileApplication {
  return {
    productId: 1,
    code: 'CERT',
    name: 'CertScanner',
    apolloId: 'APM0012345',
    departmentId: 3,
    departmentName: 'Corporate Technology',
    pillar: 'Corporate Technology',
    enabled: true,
    setUp: true,
    teamName: 'Cert Squad',
    framework: 'SCRUM',
    coach: 'Joe Coach',
    coachEmail: 'joe.coach@bbh.com',
    status: 'IN_PROGRESS',
    version: 1,
    updatedAt: '2026-11-01T09:00:00Z',
    ...overrides,
  };
}

export function notInAgile(overrides: Partial<AgileApplication> = {}): AgileApplication {
  return agileApplication({
    productId: 2,
    code: 'PAY',
    name: 'PayHub',
    apolloId: null,
    departmentId: 5,
    departmentName: 'Fund Services',
    pillar: null,
    enabled: false,
    setUp: false,
    teamName: null,
    framework: null,
    coach: null,
    coachEmail: null,
    status: 'NOT_STARTED',
    version: null,
    updatedAt: null,
    ...overrides,
  });
}

export function questionVariant(overrides: Partial<QuestionVariant> = {}): QuestionVariant {
  return {
    questionId: 101,
    departmentId: 3,
    departmentName: 'Corporate Technology',
    title: 'How often does the team release to production?',
    help: null,
    levels: [null, null, null, null, 'A release every sprint or more often'],
    version: 1,
    ...overrides,
  };
}

export function roleAssignment(overrides: Partial<RoleAssignment> = {}): RoleAssignment {
  return {
    id: 61,
    email: 'ann.lee@bbh.com',
    role: 'DEPARTMENT_HEAD',
    pillar: null,
    departmentId: 3,
    departmentName: 'Corporate Technology',
    productId: null,
    productName: null,
    version: 0,
    ...overrides,
  };
}

export function agileRoles(overrides: Partial<AgileRoles> = {}): AgileRoles {
  return {
    assignments: [
      roleAssignment(),
      roleAssignment({
        id: 62,
        email: 'joe.coach@bbh.com',
        role: 'AGILE_COACH',
        departmentId: null,
        departmentName: null,
      }),
    ],
    matrix: [
      { role: 'DEPARTMENT_HEAD', permission: 'REQUEST_ASSESSMENT', allowed: true, byDefault: true },
      { role: 'TEAM_MEMBER', permission: 'REQUEST_ASSESSMENT', allowed: false, byDefault: false },
      { role: 'TEAM_OWNER', permission: 'VIEW_REPORTS', allowed: true, byDefault: false },
    ],
    ...overrides,
  };
}

export function metricsCatalogue(overrides: Partial<MetricsCatalogue> = {}): MetricsCatalogue {
  return {
    source: 'Agile metrics catalogue of the Agile COE',
    perspectives: [{ key: 'FLOW', name: 'Flow', question: 'How fast does work flow?' }],
    categories: [{ key: 'DELIVERY', name: 'Delivery', categoryCode: 'VD' }],
    efficacy: [{ key: 'HIGH', name: 'High' }],
    families: [
      {
        key: 'FLOW_METRICS',
        name: 'Flow metrics',
        sections: [{ title: 'What they are', html: '<p>Measures of flow.</p>' }],
      },
    ],
    metrics: [
      {
        code: 'M01',
        title: 'Lead time',
        metricName: 'Lead time for changes',
        alternativeNames: null,
        family: 'FLOW_METRICS',
        perspectives: ['FLOW'],
        perspectiveProposed: false,
        efficacy: 'HIGH',
        categories: ['DELIVERY'],
        levels: '2-4',
        description: {
          why: 'Shows how long a change takes.',
          level: 'Team',
          category: 'Delivery',
          use: 'Review it every sprint.',
          measure: 'Days from commit to production.',
          source: 'Jira and Jenkins',
          interpretation: 'Lower is better.',
          risks: 'Can be gamed with small changes.',
          antiPatterns: 'Comparing teams.',
          other: '',
          examples: 'Five days on average.',
        },
        appendix: null,
      },
    ],
    ...overrides,
  };
}

export function metricUse(overrides: Partial<MetricUse> = {}): MetricUse {
  return {
    metricCode: 'M01',
    status: 'IMPLEMENTED',
    owner: 'sam.owner@bbh.com',
    implementedSince: '2026-06-01',
    notes: null,
    unit: 'days',
    target: 5,
    betterWhen: 'LOWER',
    evidence: [{ label: 'Dashboard', url: 'https://grafana.bbh.com/d/lead-time' }],
    measurements: [
      { date: '2026-10-01', value: 7.5 },
      { date: '2026-11-01', value: 6 },
    ],
    version: 2,
    updatedAt: '2026-11-01T09:00:00Z',
    ...overrides,
  };
}

const QUESTIONNAIRE_LEVELS = [
  'No regular delivery',
  'Delivery a few times a year',
  'Delivery every quarter',
  'Delivery every month',
  'Delivery every sprint or more often',
];

export function twoCategoryQuestionnaire(overrides: Partial<Questionnaire> = {}): Questionnaire {
  return questionnaire({
    categories: [
      {
        categoryId: 1,
        code: 'VD',
        name: 'Value Delivery',
        description: 'How the team delivers value to its users.',
        questions: [
          {
            questionId: 11,
            code: 'Q10',
            title: 'How often does the team deliver working software?',
            help: null,
            levels: QUESTIONNAIRE_LEVELS,
          },
          {
            questionId: 12,
            code: 'Q11',
            title: 'How does the team learn what its users need?',
            help: 'Think of the last three months.',
            levels: QUESTIONNAIRE_LEVELS,
          },
        ],
      },
      {
        categoryId: 2,
        code: 'TE',
        name: 'Team Empowerment',
        description: null,
        questions: [
          {
            questionId: 21,
            code: 'Q20',
            title: 'Who decides how the team works?',
            help: null,
            levels: QUESTIONNAIRE_LEVELS,
          },
        ],
      },
    ],
    ...overrides,
  });
}

export function questionnaireDraft(
  overrides: Partial<QuestionnaireDraft> = {},
): QuestionnaireDraft {
  return {
    page: 0,
    roles: ['Developer'],
    organization: '',
    agreements: { TEAM_RESULTS: 'YES', ORGANIZATION_RESULTS: 'NOT_SURE', SHARE_DETAILS: 'NO' },
    contact: '',
    satisfaction: 4,
    supportNeeds: 'More time for test automation.',
    answers: {},
    comments: {},
    ...overrides,
  };
}

type CatalogueEntry = MetricsCatalogue['metrics'][number];

export function catalogueMetric(overrides: Partial<CatalogueEntry> = {}): CatalogueEntry {
  return {
    code: 'M07',
    title: 'Lead Time',
    metricName: 'Lead Time for Changes',
    alternativeNames: 'Cycle time from commit',
    family: 'flow',
    perspectives: ['flow', 'pred'],
    perspectiveProposed: false,
    efficacy: null,
    categories: ['vd', 'tex'],
    levels: 'Team Product',
    description: {
      why: '<p>Shows how long a change takes to reach the users.</p>',
      level: '<p>team</p><p>product</p>',
      category: '<ul><li>Value delivery</li><li>Technical excellence</li></ul>',
      use: '<p>Review it every sprint.</p>',
      measure: '<p>Days from the first commit to production.</p>',
      source: '<p>Possibility to automate: <span class="mark yes" title="possible">Yes</span></p>',
      interpretation: '<p>Lower is better.</p>',
      risks:
        '<ul><li>Small changes can hide long waits.</li><li class="nested">Look at the spread.</li></ul>',
      antiPatterns: '<p>Comparing teams.</p>',
      other: '<p>&nbsp;</p>',
      examples:
        '<p><a href="https://tools.bbh.com/confluence/spaces/DW/pages/1/Lead+Time" target="_blank" rel="noopener">Lead time</a></p><p><img class="figure" alt="Lead time chart" src="data:image/png;base64,iVBORw0KGgo="></p>',
    },
    appendix: null,
    ...overrides,
  };
}

export function fourMetricCatalogue(overrides: Partial<MetricsCatalogue> = {}): MetricsCatalogue {
  return {
    source: 'Agile Community Working Groups - Metrics Catalogue v3',
    perspectives: [
      { key: 'flow', name: 'Flow & Speed', question: 'How smoothly and quickly does work move?' },
      { key: 'pred', name: 'Predictability', question: 'Do we deliver what we plan?' },
      { key: 'qual', name: 'Quality & Stability', question: 'Is what we ship solid?' },
      {
        key: 'team',
        name: 'Team Efficacy',
        question: 'Does the team have focus, autonomy and stability?',
      },
    ],
    categories: [
      { key: 'vd', name: 'Value delivery', categoryCode: 'VD' },
      { key: 'tem', name: 'Team empowerment', categoryCode: 'TE' },
      { key: 'tex', name: 'Technical excellence', categoryCode: 'TX' },
    ],
    efficacy: [
      { key: 'focus', name: 'Focus' },
      { key: 'engage', name: 'Engagement & collaboration' },
    ],
    families: [
      {
        key: 'flow',
        name: 'Flow metrics',
        sections: [{ title: 'Why it matters', html: '<p>Flow metrics show how work moves.</p>' }],
      },
    ],
    metrics: [
      catalogueMetric({
        code: 'M01',
        title: 'Code Review Time',
        metricName: 'Code Review Time',
        alternativeNames: null,
        family: null,
        perspectives: ['qual', 'team'],
        efficacy: 'engage',
        categories: ['tem'],
        levels: 'team product',
      }),
      catalogueMetric(),
      catalogueMetric({
        code: 'M09',
        title: 'Work in Progress',
        metricName: 'WIP',
        alternativeNames: 'WIP limit',
        perspectives: ['flow', 'team'],
        efficacy: 'focus',
        categories: ['tex'],
        levels: 'Team',
        appendix: { title: 'Additional metrics for WIP', html: '<p>Age of the work items.</p>' },
      }),
      catalogueMetric({
        code: 'M20',
        title: 'Team Stability',
        metricName: 'Team Stability',
        alternativeNames: null,
        family: null,
        perspectives: ['team'],
        perspectiveProposed: true,
        efficacy: 'focus',
        categories: ['tem'],
        levels: null,
      }),
    ],
    ...overrides,
  };
}

const DEFAULT_PERMISSIONS: Record<AgilePermission, AgileRole[]> = {
  VIEW_EXECUTIVE_DASHBOARD: ['EXECUTIVE', 'AGILE_COACH'],
  VIEW_DEPARTMENT_DASHBOARD: ['EXECUTIVE', 'DEPARTMENT_HEAD', 'AGILE_COACH'],
  VIEW_PRODUCT: [
    'EXECUTIVE',
    'DEPARTMENT_HEAD',
    'SYSTEM_OWNER',
    'TEAM_OWNER',
    'TEAM_MEMBER',
    'AGILE_COACH',
  ],
  VIEW_RESULTS: ['EXECUTIVE', 'DEPARTMENT_HEAD', 'SYSTEM_OWNER', 'TEAM_OWNER', 'AGILE_COACH'],
  VIEW_REPORTS: ['EXECUTIVE', 'DEPARTMENT_HEAD', 'SYSTEM_OWNER', 'AGILE_COACH'],
  REQUEST_ASSESSMENT: ['EXECUTIVE', 'DEPARTMENT_HEAD', 'SYSTEM_OWNER', 'AGILE_COACH'],
  START_ASSESSMENT: ['SYSTEM_OWNER'],
  MANAGE_PARTICIPANTS: ['SYSTEM_OWNER'],
  SEND_REMINDERS: ['SYSTEM_OWNER', 'TEAM_OWNER', 'AGILE_COACH'],
  REQUEST_REPORT: ['SYSTEM_OWNER'],
  REVIEW_ASSESSMENT: ['AGILE_COACH'],
  MANAGE_METRICS: ['SYSTEM_OWNER', 'TEAM_OWNER', 'AGILE_COACH'],
  CONFIGURE: [],
};

export function permissionMatrix(
  changed: { role: AgileRole; permission: AgilePermission; allowed: boolean }[] = [],
): AgileRoles['matrix'] {
  const roles: AgileRole[] = [
    'ADMIN',
    'EXECUTIVE',
    'DEPARTMENT_HEAD',
    'SYSTEM_OWNER',
    'TEAM_OWNER',
    'TEAM_MEMBER',
    'AGILE_COACH',
  ];
  return roles.flatMap((role) =>
    (Object.keys(DEFAULT_PERMISSIONS) as AgilePermission[]).map((permission) => {
      const byDefault = role === 'ADMIN' || DEFAULT_PERMISSIONS[permission].includes(role);
      const change = changed.find(
        (entry) => entry.role === role && entry.permission === permission,
      );
      return { role, permission, allowed: change?.allowed ?? byDefault, byDefault };
    }),
  );
}
