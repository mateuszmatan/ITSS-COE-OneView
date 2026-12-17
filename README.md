# BBH ITSS COE OneView

ITSS COE OneView is the portal of the ITSS Center of Excellence at BBH. It joins three areas in one place:

| Area | Shows and manages | State |
|------|-------------------|-------|
| **DevSecOps** | the products, pipelines and pipeline keys of the Jenkins shared library DSOEnhanced, the configuration every build reads, Pipeline Monitoring with the charts of Grafana and InfluxDB, and the OWASP SAMM maturity | in use |
| **QM Metrics** | the quality of every application on three levels (all BBH, a business service, one application): test cases and executions, pass rate, automation coverage, defects and manual hours saved against the quality targets, and the Grafana panels of one application | the figures are sample data until the Grafana panels of BBH are configured, see `TODO.md` |
| **Agile COE** | the agile maturity assessments of the products: request, start, invitations, an anonymous questionnaire, results after the questionnaire closes, three generated drafts, the final report, notifications, the metrics of a team, and dashboards by pillar, department and product | in use without sign-in (roles are previewed with "View as"); frequency, minimum responses and permissions pending confirmation by the Agile COE, see `TODO.md` |

Above its pages a bar chooses the business service and, if wanted, one application (a product of the catalog): the
pages then show that application alone, a summary of every application of the business service, or the whole of BBH.

It is one Spring Boot service (Java 21, Spring Boot 4) with the Angular GUI inside, packaged as one jar and one
container image. It runs on an embedded H2 database on a laptop and on Oracle in the test and production environments.
Until 2026-11-22 it had the working name DevSecOps Management Portal.

This README is for developers. The people who use the portal read the
[user and administrator guide](docs/documentation.md), also published as the page `docs/documentation.html`.

| Folder | Holds |
|--------|-------|
| `backend/` | the service: REST API, domain, use cases, persistence (Liquibase), InfluxDB and Grafana adapters, the sample figures of QM Metrics, the delivery of notifications and the Office documents of Agile COE, Dockerfile |
| `frontend/` | the Angular GUI with the BBH Design System v6 (`@v6/v6-themes`, `@v6/v6-table`, `@v6/v6-icons`) |
| `deploy/openshift/` | Kustomize manifests with `rd`, `qc` and `prod` overlays, and [how to run the image](deploy/openshift/README.md) |
| `examples/` | Jenkinsfiles, REST calls and a rendered configuration, see [examples/README.md](examples/README.md) |
| `docs/` | the user and administrator guide in Markdown and the HTML page the build renders from it; `CODE_REFERENCE.md`, which says what the classes, methods, functions, types and scripts of the code are for; the two user guides `USER_GUIDE_PORTAL` and `USER_GUIDE_WITHOUT_PORTAL` and the integration guide `INTEGRATION_GUIDE` with its diagrams in `diagrams/`, which are the same files in the portal and in both branches of the library (`tools/render-user-guides.sh` renders their pages, `tools/integration-diagrams.py` draws the diagrams) |
| `ci/` | the CI build of OneView, see [Continuous integration](#continuous-integration-ci) |
| `tools/` | the scripts the three sources share: the rendering of the user guides and of the integration guide, `integration-diagrams.py`, which writes the diagrams of the integration guide, and `check-shared-files.sh`, which compares the shared files with both branches of the library |

## Build and tests

The build runs inside the BBH network only: Gradle 8.14, plugins and libraries come from the BBH Nexus and npm packages
from the BBH npm registry, both reached directly (set in `settings.gradle`, `gradle.properties` and the Gradle wrapper).
It needs Java 21, and Node.js 20.19 or a later 20.x with npm 10.8 or a later 10.x, on the `PATH`; on Windows `gradle.properties` points `npm.executable` and
`npx.executable` at `C:\Program Files\nodejs`. Use `gradlew.bat` instead of `./gradlew` on Windows.

| Command | Does | Takes about |
|---------|------|-------------|
| `./gradlew :backend:bootJar` | the jar with the GUI inside: `backend/build/libs/oneview-<version>.jar` | 1 min the first time, seconds after |
| `./gradlew assemble` | the jar without running any test | as above |
| `./gradlew :backend:test` | backend unit tests, fails below 60% line coverage | 45 s |
| `./gradlew :frontend:test` | Angular unit tests (Vitest), fails below 60% of lines | 45 s |
| `./gradlew regressionTest` | the API end to end on H2, and the GUI journeys in Chromium against a stub API | 1 min 20 s |
| `./gradlew smokeTest performanceTest` | start-up, health and every page; p95 latencies of the key calls | 55 s |
| `./gradlew documentation` | renders `docs/documentation.md` to `docs/documentation.html` | seconds |
| `./gradlew build` | the jar and every suite above, `checkDocumentation`, `checkCi` and `checkNoComments` | 3 min 50 s from clean |

Tests are Groovy and Spock; the Angular unit tests stay in Vitest. Smoke and performance tests cover the key functions
only, regression the most important journeys. The GUI suites run in Chromium, which Playwright downloads once through
`njproxy`; `-Dfrontend.browser=<path to chrome.exe>` runs them in an installed Chrome or Edge instead, with no
download. `-Dfrontend.screenshots=true` saves a screenshot of every GUI test under `frontend/build/reports/frontend`.
`-PskipGui` builds the service without its GUI for API work, and `-Dperformance.factor=3` relaxes the performance limits
further on a slow machine (the default is 2). `./gradlew smokeTest -Dsmoke.baseUrl=https://...` runs the backend and GUI
smoke tests against a deployed portal.

The guide is rendered by plain Groovy in `gradle/documentation.gradle`, with no plugin and no download, so it works
offline on Windows too. `checkDocumentation`, part of `check`, fails when `docs/documentation.html` is not the page
the Markdown renders to, or when a link names a heading or a file that does not exist: run `./gradlew documentation`
and commit both files. The Vitest spec `frontend/src/app/documentation.spec.ts` fails when a field shows a
`devsecops_config.yaml` key chip that the guide does not name, so a new field needs a line in chapter 22 of the guide.

The code carries no comments: what a reader needs is in this README, in the guide and in
[`docs/CODE_REFERENCE.md`](docs/CODE_REFERENCE.md), which has an entry for every class, method, function, type and
script whose name does not say enough. Whoever changes what a declaration does changes its entry there in the same
commit. `checkNoComments`, part of `check`, fails for a comment in a Java, Groovy, Gradle, Jenkinsfile or TypeScript
file and for a comment line in a shell or Python script, and names the file and the line; it is plain Groovy in
`gradle/comments.gradle`, so it works offline on Windows too. It does not read the configuration files, the test
data and the changelogs of the database under `backend/src/main/resources/db`, whose `--` lines are the
instructions of Liquibase and part of the checksum of a released changeset.

The front end is formatted with Prettier, with the settings of `.prettierrc` and the version of
`frontend/package-lock.json`: `npx prettier --check .` in `frontend` lists the files that differ, and
`npx prettier --write <file>` formats one. `frontend/.prettierignore` leaves out the test data of the GUI suites, the
answers of the stub API and the requests they expect, which stay as they are, and the build output. The build does
not run this check.

### Continuous integration (`ci/`)

`ci/Jenkinsfile` is the CI build of OneView. A multibranch job of the BBH Jenkins (Bitbucket Server branch source,
Script Path `ci/Jenkinsfile`) runs it on every push and every pull request, and every night on `main`. Both branches
of the library have a CI build of their own, also `ci/Jenkinsfile`.

| Stage | What it does | When it fails |
|-------|--------------|---------------|
| Workspace | `git clean -ffdx` | never |
| Tools | `ci/prepare.sh`: finds a JDK 21 (a folder with `bin/java` and `bin/javac`) and the Node.js and npm versions of `engines` in `frontend/package.json`, creates `build/ci/venv` with the newest Python 3.11 or later of the agent and the `markdown` version of `tools/requirements-docs.txt`, and writes `build/ci/env.sh` | a missing JDK 21, Node.js or npm stops the build; without a Python 3.11 or later or that `markdown` version the pages of the shared user guides are not rendered again |
| Build and tests | `ci/build.sh`: `./gradlew --no-daemon --continue build`, with its log in `build/ci/build.log`, then `ci/changed-files.sh` | FAILURE when a test or check fails or the build changed a committed file |
| Shared files | checks out `DSOEnhancedWithoutPortal` and `main` of the library and runs `tools/check-shared-files.sh` | UNSTABLE by default (`CI_SHARED_FILES=warn`), FAILURE with `fail`, not run with `skip` |

The build publishes the JUnit files of the backend, the GUI suites and the shared files and archives the logs, the
diff of changed files, the reports and the front-end coverage. Its parameters only apply to a run started with *Build
with Parameters*; a value left empty is not passed on: `CI_AGENT` (empty: the global variable `ONEVIEW_CI_AGENT`, then
`linux-agent`), `CI_JAVA_HOME` and `CI_NODE_HOME` (tried before `JAVA_HOME` and the `PATH` of the agent),
`CI_BROWSER` (`-Dfrontend.browser`), `CI_PERFORMANCE_FACTOR` (`-Dperformance.factor`), `CI_PIP_INDEX_URL`,
`CI_SHARED_FILES` and `CI_LIBRARY_REPOSITORY` (empty: `dsoenhanced.git` next to this repository). For `CI_JAVA_HOME`,
`CI_NODE_HOME`, `CI_BROWSER` and `CI_PERFORMANCE_FACTOR`, a value that does not fit, such as a folder without a JDK 21,
gets a `[CI] [WARN]` line and the next place is tried; a `CI_JAVA_HOME` or `CI_NODE_HOME` equal to that of the agent,
or a `CI_PERFORMANCE_FACTOR` of 2, gets a `[CI] [INFO]` line. A `CI_AGENT` label that no agent has leaves the build
waiting for one, and a wrong `CI_LIBRARY_REPOSITORY` makes the Shared files stage UNSTABLE (FAILURE with `fail`).
`checkCi`, part of `check`, compiles `ci/Jenkinsfile` and, on Linux and macOS, runs the scripts of `ci/` against fakes
(`ci/test/ci-scenarios.sh`, with its output in `build/ci-check/ci-scenarios.log`). Not verified on the BBH systems:
the plugins (Bitbucket Branch Source, Pipeline, JUnit, Timestamper), the agent label and its tools, and whether
`scm.userRemoteConfigs` needs a script approval.

## Running locally

On a BBH laptop the portal runs as a plain Java application on an embedded H2 database in Oracle mode.

```bash
./gradlew :backend:bootRun          # GUI and API on http://localhost:8080
```

or `java -jar backend/build/libs/oneview-0.1.0-SNAPSHOT.jar` after `bootJar`. The database is the file
`~/bbh-itss-coe/oneview/oneview.mv.db` (`ONEVIEW_DATA_DIR` moves the folder); Liquibase creates it on the first
start with the five BBH Business Services and the BBH Library defaults, and keeps the data between starts. Logs go to
the console and to `logs/oneview.log` (10 MB per file, 30 days, 2 GB in all; `LOG_PATH` moves the folder).

The first start with the profile `local` also loads the sample data of QM Metrics and Agile COE (changeset 063,
Liquibase context `sample-data`): 12 applications named "Sample ..." with the codes and Apollo IDs `SAMPLE-...` over
the five business services, their QM set-up, the Agile COE teams, 14 roles of 13 sample people
`<name>.sample@example.com` to try "View as" with (for example `robin.sample@example.com`, administrator,
`taylor.sample@example.com`, executive, `alex.sample@example.com`, system owner of Fund Services, and
`riley.sample@example.com`, team member), 10 assessments in every stage with their anonymous responses, 3 placeholder
final reports that say they are sample data, notifications that are all "Recorded, not sent", and metrics of three
teams. Every row is labelled as sample data. It is loaded only on H2, never on Oracle (`rd`, `qc`, `prod`), only once,
and not at all when the database already holds one of its codes, names, Apollo IDs or people, or a LOB or pillar of
the five business services. `ONEVIEW_LIQUIBASE_CONTEXTS=none` at the first start leaves it out, and keep the setting
for every later start; switching it off later does not remove what was loaded: start with an empty `ONEVIEW_DATA_DIR`
instead. Chapter 23 of the guide, "Sample data on the local database", lists what it holds.

On H2 the profile `local` keeps the connections of its pool for the life of the application
(`spring.datasource.hikari.max-lifetime: 0`). The H2 version that Spring Boot manages here (2.4.240) ties every check
constraint of the form `X IN (...)` to the connection that created it; once the pool retires that connection, after
30 minutes by default, every save into such a table answers 409 "The change violates a database constraint" until
the next start. Do not set a `max-lifetime` for the profile `local`; troubleshooting in chapter 24 of the guide.

For GUI work, run the service with `-PskipGui` and `npm start` in `frontend/`: the Angular development server on
http://localhost:4200 rebuilds on every change and sends `/api` to port 8080.

| Variable | Default | Meaning |
|----------|---------|---------|
| `PORT` | `8080` | HTTP port |
| `ONEVIEW_DATA_DIR` | `~/bbh-itss-coe/oneview` | folder of the local H2 database |
| `SPRING_PROFILES_ACTIVE` | `local` | `rd`, `qc` or `prod` switch to Oracle (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_POOL_SIZE` of 5, 10 or 20 by default); `rd` logs at DEBUG |
| `INFLUX_URL`, `INFLUX_TOKEN`, `INFLUX_ORG`, `INFLUX_BUCKET` | empty, empty, `DevSecOps`, `DORA-metrics` | the InfluxDB the pipelines report their runs to |
| `GRAFANA_DASHBOARD_URL`, `GRAFANA_SECURITY_DASHBOARD_URL`, `GRAFANA_NAME` | empty, empty, `Grafana` | the DSOEnhanced dashboards linked from Pipeline Monitoring; `GRAFANA_2_*` for a second instance |
| `ONEVIEW_AGILE_DELIVERY_URL` | empty | the HTTP address of the Power Automate flow that delivers the notifications of Agile COE (`oneview.agile.delivery-url`); empty: notifications are recorded and not sent. A value that is not an `http://` or `https://` address with a host stops the start, with a message that names the setting and never its value. The address carries the signature of the flow and is a secret: in OpenShift it comes from the optional Secret `oneview-agile` (`deploy/openshift/README.md`), never from the ConfigMap |
| `ONEVIEW_LIQUIBASE_CONTEXTS` | `sample-data` | profile `local` only: the Liquibase contexts of the H2 database; `none` (or any value without `sample-data`) leaves out the sample data of changeset 063 |

The InfluxDB and Grafana settings can also be set in the GUI under Admin, Library defaults, Portal monitoring; values
saved there win over the variables. The InfluxDB token saved there is never shown again, and `INFLUX_TOKEN` is sent
only to `INFLUX_URL`, never to another InfluxDB saved in the GUI.

## Containers and OpenShift

`backend/Dockerfile` builds the image from the boot jar (Red Hat UBI 9 with Java 21, any non-root UID). The test
environments are Docker and OpenShift: in OpenShift every application of the team runs in one project, each in its own
pod, and the portal is the `oneview` Deployment. RD, QC and prod use Oracle; Liquibase updates the schema at
start-up. In the image the logs are written to the console and to `/application/logs`, which the pod keeps on an
`emptyDir` of 3 GB. [deploy/openshift/README.md](deploy/openshift/README.md) has the commands.

## How DSOEnhanced reads its configuration

A Jenkinsfile with a key holds only that key. Before the stages start, the library sends
`GET $ONEVIEW_URL/api/dso/config/<key>?format=json` from a Jenkins agent; `ONEVIEW_URL` is a global
environment variable of Jenkins, for example `https://oneview.apps.bbh.com`. Jenkins needs no database account and
no other setting. The agents that read OneView are those of the label in `ONEVIEW_AGENT` (`linux-agent` when it is
not set).

After its stages a run with a key posts its pipeline report to `$ONEVIEW_URL/api/dso/reports` with the key of its
Jenkinsfile, once for each key of `pipelineKeys`, so every pipeline of a shared job gets the report of the run. The
job needs no setting for it; the agent that ran the pipeline must reach OneView. A report that cannot be posted is
one `[ONEVIEW] Failed to upload pipeline report to OneView` line in the console of the build and never changes its
result. A `DSO_PIPELINE_KEY` or `PIPELINE_KEY` in the environment of a job wins over the keys of its Jenkinsfile: the
report is then posted once, with that key. A run without a key posts a report only when it is given such a key;
[chapter 14 of the guide](docs/documentation.md#execution-report-pipeline-reporthtml) has the details.

The variable was `DSO_PORTAL_URL` while the portal had its working name, and the label variable `DSO_PORTAL_AGENT`.
The library still reads the former names when the new one is not set or not usable (the report upload also reads
`PORTAL_URL`), and the console of the build says how to rename them, so a Jenkins installation that sets only the
former names builds as before. `ONEVIEW_URL` wins when both are set; it is written as
`https://<host>[:<port>][/<path>]`, without a user, password, query or spaces. A job pinned to a release of the
library from before the new names reads only the former ones: keep both variables set, with the same value, until
no job uses such a release.

A Jenkinsfile without a key makes the library read `devsecops_config.yaml`, else `config.yaml`, from the root of the
repository instead; the product page downloads that file and offers that Jenkinsfile.

| Answer | Meaning for the build |
|--------|-----------------------|
| 200 with the configuration | the portal renders it from its database at that moment and records the key's last use |
| 403 `Pipeline key invalidated` | the key was invalidated; the build stops before its stages |
| 404 `Unknown DevSecOps pipeline key` | the key was never issued; the build stops before its stages |

The configuration names Jenkins credentials IDs, never passwords. The library writes its run metrics to InfluxDB, and
the portal reads them back for Pipeline Monitoring. A Nexus IQ GoldenFix pipeline is accepted only for a service with a
Nexus IQ application, because the library refuses to scan without one, and a Full pipeline of a service on virtual
machines only with an UrbanCode Deploy application for DV (environments left empty or including DV), because the
library deploys the lower test region through UrbanCode Deploy environment DV.
`GET /api/pipelines/{id}/config` shows the same configuration in the GUI without recording a use.

No service holds an AppScan API key: the library signs in to AppScan on Cloud with the one API key of the functional
user, `asoc.keyId` and `asoc.token` of its own `resources/com/bbh/devsecops/defaults.yaml`, so a service sets only its
AppScan application ID, and an imported `asoc.keyId` or `asoc.token` gets a note that it is not imported. A
service scans one Nexus IQ application. A service whose build is not delivered to Nexus renders
`delivery.nexusDeliveryEnabled: false`, and the forms then ask for none of the delivery settings. A
service may run a Node.js build as stage 0, before its Gradle or Maven build: `build.node` is rendered only while it is
enabled, which Flutter refuses, and the Library defaults may give every service a Node.js installation, npm registry and
`.npmrc` credentials ID under `defaults.build.node`. The Library defaults also name the Gradle and Maven plugin
repositories of the BBH Nexus under `defaults.pluginRepositories`, which the library uses when a step misses a plugin.
A C# / .NET or MSBuild service may name the folder or the file of each .NET build tool of its agents (`dotnet`,
`MSBuild.exe`, `nuget.exe`, the test runners, the coverage tools and the SonarScanner for .NET), rendered as
`build.dotnet.<tool>Path`, and the Library defaults may name them for every service under `defaults.tools.dotnet`. The
library uses the path of the service, then the one of the Library defaults, then the tool it finds on the agent, so an
empty field is the normal case and a path is set only where the agents keep a tool in a folder of their own.
`goldenFix.versionCatalogs` lists the shared version catalogs GoldenFix raises once for every service of a repository;
it is the service's own list, outside the inherited GoldenFix policy. A product saved with `agentLabels` runs the pipelines that save creates on those Jenkins agents instead of the
service template's. A Liquibase service (`buildTool: liquibase`) renders its commands under `build.liquibase`,
`tests.unitTests.liquibase`, `tools.sonar.liquibase` and `asoc.liquibase`. With a `database.changelogFile` it also
changes a database: its `database` block is rendered after `build`, it renders no deployment (`deployTarget`,
`appName`, `artifactName`, `baseArtifactName`, `deploy`, `delivery`), and its Nexus IQ GoldenFix pipeline is refused.
The Library defaults give every such service its tools, its allowed databases and its Nexus repositories under
`defaults.tools.liquibase`, `defaults.tools.oracleJdbc`, `defaults.tools.utplsql` and `defaults.database`, rendered
only while they are set. Chapter 7 of the guide describes both kinds of Liquibase service. A service of SQL and
PL/SQL files without a changelog (`buildTool: sql`) always changes a database: it renders the same `database` block
without `changelogFile` and no `build.liquibase` or `tests.unitTests.liquibase` commands, because the library writes
the changelog `dso-changelog.xml` and runs Liquibase itself.
A C# / .NET service (`buildTool: dotnet`) and an MSBuild service (`buildTool: msbuild`) render their commands under
`build.dotnet`, `tests.unitTests.dotnet`, `tools.sonar.dotnet` and `asoc.dotnet`, which the library reads for
`msbuild` as well when no `.msbuild` block is given. The library builds an MSBuild service with NuGet.exe and
MSBuild.exe, and chooses for a C# / .NET service between the dotnet command line, MSBuild and both from its projects
and the agent.
A Gradle, Android, Maven, C# / .NET or MSBuild service may run a Liquibase step after its build and after its unit
tests, rendered as `build.liquibase` and `tests.unitTests.liquibase`, and a Gradle, Android or Maven service one after
the compile of its SAST scan, `asoc.liquibase`; each runs the `liquibase` command of the agent with its flags and
commands. On a Linux or macOS agent the SAST scan compiles an Android service with Gradle, as its build, and an npm,
pip, iOS or Flutter service not at all: its IRX is prepared from the sources.
Every service but a .NET one renders its SonarScanner version as `tools.sonar.sonarScannerVersion`, the Jenkins tool
`sonar-scanner-cli-<version>` of each analysis with the sonar-scanner CLI.
A service may set the wait for the result of its SAST scan (`asoc.pollTimeoutMin`, `asoc.pollIntervalSec`), the scan
client archives of its run (`saClientUtil.Linux`, `saClientUtil.Windows`), its quality gate
(`tools.sonar.qualityGate.waitForQualityGate`, `tools.sonar.qualityGate.timeoutMinutes`) and a SAST scan name with
`${GIT_BRANCH}`; left empty, the wait, the archives and the quality gate come from the Library defaults. A Gradle,
Android or Maven service may stop the pipeline on failing unit tests (`tests.unitTests.failPipelineOnTestFailure`),
and a Maven or Gradle service on virtual machines may name the snapshot of the run after its project version
(`delivery.useProjectVersion`).

## Importing a service from a config file

`POST /api/service-configs/import` reads a `devsecops_config.yaml` or `config.yaml`, a configuration the portal
rendered, or its JSON form, and returns one service form per project with notes on what it did not take over: settings
the portal has no field for, Library defaults and pipeline settings, and secrets such as `asoc.keySecret`,
`influx.token` or a test job's `token`, which are never echoed. A value equal to what the portal writes into every
service from the Library defaults, or to a Library default the service inherits (`tests.maxParallel`, the GoldenFix
policy, the Node.js installation and npm settings), comes back empty, so the service keeps inheriting it; so do the
library's own Node.js defaults (`npm ci` then `npm run build`, 30 minutes, the Nexus IQ scan of `package-lock.json`).
`build.node` without `enabled: true`, or in a Flutter project, comes back switched off with its values.
The Nexus delivery comes back switched off when any of `delivery.enabled`, `delivery.nexusDeliveryEnabled`,
`deploy.vm.rd.nexusDeliveryEnabled` and `deploy.openshift.rd.nexusDeliveryEnabled` is `false`, as the library reads them.
The file may hold at most 262,144 characters and 50 projects. A malformed file is refused with the line and column of
the problem, never with its text; so is a file that names no project setting (a `docker-compose.yml`, for example) or
holds an alias inside the value it refers to. A `liquibase` project imports its `database` block; database passwords,
users inside JDBC URLs and production targets are never imported. `buildTool` takes every name the library accepts:
`msbuild`, `vs`, `visualstudio` and `netfx` become MSBuild, the other .NET names, such as `csharp` or `cake`, become
C# / .NET. A .NET service reads the `.msbuild` or `.dotnet` block of `build`, `tests.unitTests`, `tools.sonar` and
`asoc` that the library takes, and a note says when an `.msbuild` block is rendered as the `.dotnet` block. Of the
`commands`, `tasks` and `goals` of such a block, and of the `commands` and `tasks` of a Liquibase block, the first one
set is imported, as the library runs it, and the others are noted. The Liquibase steps of a Gradle, Android, Maven or
.NET service are imported; a step without commands, tasks and flags, which the library skips, gets a note instead.
`tools.sonar.liquibase` of a Gradle, Android or Maven service becomes `-Dsonar.` flags of its SonarQube command while it
has SonarQube tasks or goals, the only analysis that reads it, and is noted otherwise. `delivery.liquibase` is noted
as not imported, because no stage of the library reads it. The call stores nothing, so the action history does not
record it.

In the portal the import is on the Services step of Self-service, next to **Add a service**, and in the dialog of a
service there. A file with several projects is imported whole (**All N services** in the picker) or one project at a
time, and every imported service opens in its own dialog to be checked before it is added. The admin editor of a
product has no import of its own.

## Bitbucket PR Decoration and OWASP SAMM

- `POST /api/dso/bitbucket/pull-requests/decorate`: records a pull request decoration that the library reports after it has commented on or opened a Bitbucket Server / Cloud pull request itself: the run (pipeline key, job, build, branch, commit), the service, the kind of pull request (`BRANCH`, `STATIC` or `DAST`), the pull request, the comments added under a line and on the pull request, and the first 500 findings. OneView finds the pipeline by the active key, otherwise by the job, stores no pipeline key and never calls Bitbucket for it; the rules of where a comment goes are those of the library. A request of an older client stays valid, `credentialsId` is accepted and ignored, and a request without `repositoryUrl` or `pullRequestId` is answered `SKIPPED` and records nothing.
- `GET /api/pipelines/{id}/pull-request-decorations?limit=<n>`: the newest decorations of a pipeline with their findings (20 by default, at most 100), shown on the pipeline page in **Pull request decorations**.
- `/api/samm/*`: evaluates OWASP SAMM v2.0 software assurance maturity across 5 business functions and 11 practices, generating department overviews, distribution tiers, and per-pipeline scorecards.

## Bitbucket and Jenkins automation

Self-service (`frontend/src/app/self-service`) is the one guided flow that sets up pipelines, and the only place of
the portal that adds a service or a pipeline: by hand, from another service of the product, or from a
`devsecops_config.yaml` or `config.yaml`. It offers the five pipelines SAST, OSA, Security, Extended and Full, and the
one chosen goes to every service of the product that has none of that type. Admin adds a product with its details
alone and edits what exists; `/self-service?product=<id>`, which the product page and the admin editor link as **Add
services and pipelines**, opens Self-service with the product chosen. `POST /api/services/{id}/pipelines` still adds
one pipeline to one service for a script. OneView does two
things in it by itself, each as a generic user that an administrator sets in Admin, DevSecOps: **Read sources /
Autofill** reads the sources of a service in Bitbucket, read only, and fills its settings from them (Admin, Bitbucket
automation); the Next steps create the Jenkins jobs with a trigger on every change of the sources (Admin, Jenkins
automation). Each is switched off, and says so, while its generic user is not set. Chapter 25 of the
[guide](docs/documentation.md#25-bitbucket-and-jenkins-automation) describes both for users and administrators.

![Architecture and data flow of the Bitbucket and Jenkins automation](docs/images/pipeline-setup-architecture.png)

The picture is rendered from `docs/images/pipeline-setup-architecture.html` (open it in a browser at 1840 pixels
and take a screenshot of the page to render it again).

| Call | What it does |
|------|--------------|
| `POST /api/pipeline-setup/sources` `{repositoryUrl, branch}` | as the generic user of Bitbucket, lists the files of the branch, or of the default branch when none is given (`/rest/api/1.0/projects/<key>/repos/<slug>/files`, at most 5000), and reads the build files and the Jenkinsfile (`/raw/<file>`); answers the detected stack, the branch read and what the Jenkinsfile says. Changes nothing; 409 while the Bitbucket automation is not set up. Nothing is guessed: a read that fails answers its reason |
| `POST /api/pipelines/{id}/jenkins-job` | creates the missing folders and the Pipeline or Multibranch Pipeline job (`createItem` with the CSRF crumb) as the generic user of Jenkins and notes its address on the pipeline and on the pipelines that share its job; 409 when the job exists or the Jenkins automation is not set up |
| `GET`, `PUT /api/bitbucket-automation` | the generic user of Admin, Bitbucket automation (table `DSO_BITBUCKET_AUTOMATION`, changeset 054); the OIS API key is write only |
| `POST /api/bitbucket-automation/check` `{repositoryUrl}` | fetches the secret from OIS and reads the repository; answers `{ok, message}` |
| `GET`, `PUT /api/jenkins-automation` | the settings of Admin, Jenkins automation (table `DSO_JENKINS_AUTOMATION`, changeset 053); the OIS API key is write only |
| `POST /api/jenkins-automation/check` `{jenkinsUrl}` | fetches the secret from OIS and signs in to Jenkins (`whoAmI`); answers `{ok, message}` |

The secret of a generic user is never stored: `OisA2aSecretAdapter` fetches it for every request from
`https://<OIS host>/service/a2a/<version>/Credentials?type=Password` with the header `Authorization: A2A <API key>`
and the client certificate of OneView. The certificate is the Spring SSL bundle `ois` of the deployment:

| Variable | Meaning |
|----------|---------|
| `SPRING_SSL_BUNDLE_PEM_OIS_KEYSTORE_CERTIFICATE`, `SPRING_SSL_BUNDLE_PEM_OIS_KEYSTORE_PRIVATE_KEY` | the certificate registered in OIS for OneView and its key, as `file:/path.pem` (a JKS or PKCS12 store works with `spring.ssl.bundle.jks.ois.*`) |
| `SPRING_SSL_BUNDLE_PEM_OIS_TRUSTSTORE_CERTIFICATE` | the CA of the OIS server certificate, when the JDK does not trust it already |
| `OIS_SSL_BUNDLE`, `OIS_API_VERSION` | another name of the bundle (`ois`) or version of the A2A interface (`v4`) |

The property `oneview.sources.local-directories` lets Read sources / Autofill read a folder of the machine OneView runs on instead of
a Bitbucket address. It is on only in the profile `local`.

Without the bundle everything else works, and the connection checks say that the certificate is missing.

`tools/automation-stubs.py` starts stand-ins for Bitbucket, Jenkins and OIS on a developer machine (Python 3, no
packages), to try both automations without the real systems:

```bash
python3 tools/automation-stubs.py --port 8099 \
    --ois-cert ois-server.pem --ois-key ois-server.key --ois-client-ca oneview.pem   # OIS on port 8100, mutual TLS
```

Its help lists the addresses. In Admin, Bitbucket automation and in Admin, Jenkins automation enter the generic
user `svc-oneview`, the OIS host `localhost:8100` and the OIS API key `stub-a2a-api-key`. The stand-ins
answer like the real systems only as far as OneView calls them; see [Known gaps](#known-gaps).

## Architecture

The service is hexagonal with MVC at its edge, and the ArchUnit rules of `ArchitectureSpec` keep the layers apart
(the domain and the use cases know no framework, controllers live only in `adapter/in/web`, JPA only in
`adapter/out/persistence`, inbound adapters never reach an outbound port or adapter). The root package is
`com.bbh.itss.coe.oneview`:

- `adapter/in/web`: the MVC edge, REST controllers and their request and response records; every change is recorded
  in the action history by `ActionRecorder`.
- `application/<feature>`: use cases (`@UseCase`, transactional) behind the ports in `port/in` and `port/out`.
- `domain/<feature>`: the business rules, with no framework.
- `adapter/out/{persistence,influx,grafana,bitbucket,jenkins,ois,key}`: JPA on H2 or Oracle, InfluxDB Flux queries,
  Grafana links, Bitbucket calls, the Jenkins REST API and its `config.xml`, the secret of the generic user from OIS,
  key generation.
- `adapter/out/sample`: the figures of QM Metrics (`QualityMetricsPort`), computed from the product ID and the day, so
  the same application shows the same figures on every reload; the answers carry the source `SAMPLE`, and the GUI
  shows a banner until a real source replaces this adapter.
- `adapter/out/notification`: the delivery of the notifications of Agile COE to the Power Automate flow of
  `ONEVIEW_AGILE_DELIVERY_URL` (`NotificationDeliveryPort`), after the transaction of the action has committed.
- `adapter/out/document`: the three drafts of Agile COE (XLSX, DOCX, PPTX) with Apache POI
  (`AssessmentDocumentPort`); `ArchitectureSpec` keeps POI out of every other package.

A feature is one package name in every layer, and every feature belongs to an area:

| Area | Features (`domain/<feature>`, `application/<feature>`) | GUI (`frontend/src/app`) |
|------|---------------------------------------------------------|--------------------------|
| DevSecOps | `catalog`, `pipeline`, `dsoconfig`, `settings`, `monitoring`, `samm`, `report`, `discovery`, `automation`, `bitbucket`, `jenkins` | `pipelines`, `self-service`, `monitoring`, `samm`, `products`, `departments`, `settings` |
| QM Metrics | `qa` | `qa` |
| Agile COE | `agile` | `agile` |
| shared by the areas | `actionlog`, `user`, `shared` | `history`, `core`, `shared`, and `frontend/src/common` |

The areas are listed in `frontend/src/app/core/sections.ts` (`AREAS`, with the landing page `LANDING` and the pages
of every area `TOOLS`: Action history and Admin). The side menu on the left links the Main Landing Page, every area
and, below them, the tools; the landing page (`/`, `frontend/src/app/landing`) has one card for each area with its
figures; the header shows the sections of the area of the current page when it has more than one. The tabs of Admin
(`ONEVIEW_ADMIN`) are grouped by the area they belong to. A new page of the GUI also needs its first path segment in
`oneview.gui.pages` of `application.yml`, so that the service answers a reload of it with the Angular page.

The business service and the application chosen in the bar above the pages are `OneViewContext`
(`frontend/src/common/context`), which the browser keeps in `localStorage` (`oneview.department`, which Self-service
has always read, and `oneview.application`). A route with the data `WITH_CONTEXT` shows the bar, and its page follows
the choice: the API takes `departmentId` for `/api/pipelines`, and `departmentId` and `productId` for
`/api/monitoring/activity` and `/api/samm/overview`; the other pages narrow the lists they read. Every action of the
history keeps the business service and the product it was on (`DEPARTMENT_ID`, `PRODUCT_ID` of `DSO_ACTION_LOG`).

The database is the same Liquibase changelog on both databases (`db/changelog`, `dbms:oracle,h2`): the profile
`local` runs H2 in Oracle mode in a file, the profiles `rd`, `qc` and `prod` run Oracle (`DB_URL`, `DB_USERNAME`,
`DB_PASSWORD`). The tables of the DevSecOps area keep the prefix `DSO_`, the API of the library keeps `/api/dso`, and
the changesets up to 045 keep their author `dso-portal`, so a database of the DevSecOps Management Portal is taken
over as it is; tables of the QM Metrics and Agile COE areas get the prefixes `QA_` and `AGL_`, and their addresses
stay `/qa` and `/agile` (`/api/qa`, `/api/agile`). The tables `AGL_ASSESSMENT` and `AGL_ASSESSMENT_LEVEL` of
changeset 047 are kept but no longer read since changeset 061, until their drop is confirmed (`TODO.md`).

The GUI calls the groups of products Business Services; the API, the code and the database keep their older name,
department (`/api/departments`, `DSO_DEPARTMENT`).

Logging is SLF4J with Logback (`logback-spring.xml`); each line carries the correlation id of its API call. Lombok
replaces constructors, builders and copies wherever it can. Every change made in the GUI is stored in `DSO_ACTION_LOG`
with who, what, when and the result, and shown under Action history.

## Upgrade notes

- Changeset 031 moves the AppScan key ID and secret credentials ID of each product to its services. A product without
  services loses both, and a rollback cannot restore them: record them before the upgrade and enter them on the
  product's first service afterwards.
- Changeset 032 adds the Node.js build and the shared version catalogs to `DSO_SERVICE` and the Node.js Library
  defaults to `DSO_GLOBAL_SETTINGS`. Every service starts with the Node.js build off and no catalogs, so the
  configurations stay as they were; a rollback drops the columns with whatever they hold.
- Changeset 033 adds `PARALLEL_STATIC_ANALYSIS` to `DSO_GLOBAL_SETTINGS` with 1 for the saved settings, so the box now
  named "Run unit tests, Nexus IQ, SAST and SonarQube at the same time" is ticked after the upgrade and the full and
  security pipelines with a key run the Static analysis stage with a library version that knows the key. Untick it to
  keep the stages one after another; a rollback drops the column. A Jenkinsfile without a key does not follow the box:
  the library's copy of the defaults leaves the key out. Since changeset 059 the box is unticked by default, as the
  library runs the stages one after another by default.
- Changesets 034, 035 and 036 add the external version catalog repository (`VC_` columns) and the Cypress unit tests
  (`UNIT_TEST_CYPRESS_` columns) to `DSO_SERVICE`, and the table `DSO_PIPELINE_REPORT` of the execution reports.
  Every service starts without a catalog repository and with the Cypress tests off; a rollback drops the columns and
  the table with whatever they hold.
- Changeset 037 adds the database changes of Liquibase services: the `DB_` columns of `DSO_SERVICE` and
  `DSO_GLOBAL_SETTINGS`, the table `DSO_SERVICE_DATABASE_TARGET` and the build tool `LIQUIBASE` in
  `CK_DSO_SERVICE_BUILD_TOOL` and `CK_DSO_GLOBAL_BUILD_TOOL`, which before 037 refused every Liquibase service, with
  or without database changes. Every service keeps its build tool and renders as before. The Library defaults of
  Liquibase database changes start empty, so set the allowed databases and the Nexus repositories of the database
  packages before the first service with database changes is saved; the Full, Security and Extended pipelines of a
  service that delivers its package need a group ID and those repositories. A rollback stops at the build tool checks
  while a service has the build tool `LIQUIBASE`: change or delete those services, then run the same rollback again.
- Changeset 044 adds the build tool `SQL` (SQL and PL/SQL files without a changelog) to `CK_DSO_SERVICE_BUILD_TOOL`.
  Every service keeps its build tool. A rollback stops at the build tool check while a service has the build tool
  `SQL`: change or delete those services, then run the same rollback again.
- Changeset 040 drops `APPSCAN_KEY_ID` and `APPSCAN_SECRET_CREDENTIALS_ID` from `DSO_SERVICE`: the library signs in to
  AppScan on Cloud with the one API key of the functional user from its own defaults. Set `asoc.keyId` and `asoc.token`
  in `resources/com/bbh/devsecops/defaults.yaml` of the library before the upgrade; a rollback brings the columns back
  empty.
- Changeset 042 adds `PARALLEL_DYNAMIC_ANALYSIS` to `DSO_GLOBAL_SETTINGS` with 1 for the saved settings, so "Run the
  regression, smoke and performance tests and DAST at the same time" is ticked after the upgrade and the full and
  extended pipelines run the Dynamic analysis stage, the default of the library. A settings request without the new
  field ticks it as well. Untick it to keep the tests and DAST one after another; a rollback drops the column. Since
  changeset 059 the box is unticked by default and a request without the field leaves it unticked.
- Changeset 043 adds `PLUGIN_REPOSITORIES_ENABLED`, `GRADLE_PLUGIN_REPOSITORY` and `MAVEN_PLUGIN_REPOSITORY` to
  `DSO_GLOBAL_SETTINGS`, with 1 and the Gradle and Maven plugin repositories of the BBH Nexus for the saved settings, so
  "Retry a Gradle or Maven step with these repositories when a plugin is missing" is ticked after the upgrade and the
  settings sent to Jenkins carry `defaults.pluginRepositories`, the values of the library defaults. A settings request
  without the new fields ticks the box and leaves the repositories to the library defaults; a rollback drops the columns.
- Changeset 047 adds the tables of QM Metrics (`QA_SETTINGS`, the BBH quality targets, and `QA_APPLICATION`)
  and of Agile COE (`AGL_APPLICATION`, `AGL_ASSESSMENT`, `AGL_ASSESSMENT_LEVEL`). They start empty:
  OneView works to the BBH targets of 80% code coverage, a 95% test pass rate and no open critical defects until they
  are saved, and no application takes part in either area. The rows of an application go with its product; a
  rollback drops the tables with whatever they hold. Since changeset 061 `AGL_ASSESSMENT` and
  `AGL_ASSESSMENT_LEVEL` are no longer read or written.
- Changeset 048 adds `DEPARTMENT_ID` and `PRODUCT_ID` to `DSO_ACTION_LOG`, so the Action history follows the business
  service and the application chosen. Earlier entries keep both empty and are matched by the name of their business
  service; a rollback drops the columns and their indexes.
- Changeset 050 adds the build tool `MSBUILD` (C# / .NET Framework (MSBuild), `buildTool: msbuild`) to
  `CK_DSO_SERVICE_BUILD_TOOL` and `CK_DSO_GLOBAL_BUILD_TOOL`. Every service and the Library defaults keep their build
  tool and render as before; a service imported from `buildTool: msbuild` before stays C# / .NET until MSBuild is
  chosen for it. A rollback stops at the build tool checks while a service or the Library defaults have the build tool
  `MSBUILD`: change those, then run the same rollback again.
- Changeset 051 adds the Liquibase steps to `DSO_SERVICE` (the `BUILD_LIQUIBASE_`, `UNIT_TEST_LIQUIBASE_` and
  `APPSCAN_COMPILE_LIQUIBASE_` columns, with the check `CK_DSO_SERVICE_LIQUIBASE_STEP`) and copies the SonarScanner
  version of every Flutter service, the only one the portal rendered, from `FLUTTER_SONAR_SCANNER_VERSION` to the new
  `SONAR_SCANNER_VERSION`, in four changesets of one statement each, so that a statement that fails leaves nothing
  half applied. Every service starts without a step and renders as before, and every Flutter service keeps its
  version. `FLUTTER_SONAR_SCANNER_VERSION` stays, no longer read or written, so that the pod of the previous release
  keeps serving during the rolling update; a later release drops it (TODO 3.9). A rollback drops the steps and copies
  the version of every Flutter service back; the versions of other services are dropped.
  The API takes the version as `sonar.sonarScannerVersion` and still accepts `flutter.sonarScannerVersion` of a
  Flutter service, which fills it while it is empty; a response of a Flutter service holds the version in both places,
  so a client of the earlier API keeps it when it saves the service. A request without the new fields saves a service
  without steps.
- Changeset 052 adds the tables `DSO_PR_DECORATION` and `DSO_PR_DECORATION_FINDING` of the pull request decorations
  the library reports, with the index `IX_DSO_PR_DECORATION_PIPELINE` for the newest decorations of a pipeline, in
  three changesets of one statement each. They start empty; a rollback drops them with whatever they hold.
  `POST /api/dso/bitbucket/pull-requests/decorate` no longer posts comments on Bitbucket: it records what the library
  posted. A client that relied on OneView to comment gets an answer of the same shape, with the status `RECORDED`
  instead of `SUCCESS`, and its pull request gets no comment from OneView; the library comments on the pull requests
  itself.
- Changeset 054 adds the table `DSO_BITBUCKET_AUTOMATION` of Admin, Bitbucket automation. It starts empty, and the
  generic user of the Jenkins automation is not copied into it: after the upgrade an administrator enters the generic
  user that reads Bitbucket there. Until then Read sources / Autofill is switched off and says so. The generic user of
  the Jenkins automation no longer reads Bitbucket. A rollback drops the table.
- Changeset 055 adds the optional column `APOLLO_ID` to `DSO_PRODUCT` with the unique constraint
  `UK_DSO_PRODUCT_APOLLO_ID`, in two changesets of one statement each. Every product starts without an Apollo ID, and
  a request without `apolloId` keeps saving a product as before. A rollback drops the constraint and the column.
- Changeset 056 adds to `DSO_SERVICE` the columns of the settings that came with the corrections made at BBH
  (`UNIT_TEST_FAIL_PIPELINE`, `NEXUS_DELIVERY_USE_PROJECT_VERSION`, `APPSCAN_POLL_TIMEOUT_MIN`,
  `APPSCAN_POLL_INTERVAL_SEC`, `APPSCAN_CLIENT_LINUX_URL`, `APPSCAN_CLIENT_WINDOWS_URL`, `SONAR_WAIT_FOR_QUALITY_GATE`,
  `SONAR_QUALITY_GATE_TIMEOUT_MIN`) and the check `CK_DSO_SERVICE_BBH_SETTINGS`, in two changesets of one statement
  each. Every service starts with both switches off and the other values empty, which follow the Library defaults, and
  renders as before; a request without the new fields saves a service as before. A rollback drops the check and the
  columns.
- Changeset 057 adds the optional column `OPTIONAL_STEPS` to `DSO_PIPELINE`: the steps of its type that a pipeline
  built with `devSecOpsStepApi` may leave out. Every pipeline starts without one, so the release gate of such a
  pipeline waits for every step of its type, and renders as before; a request without `optionalSteps` saves a pipeline
  that leaves out no step. A rollback drops the column.
- Changeset 058 adds ten optional columns `DOTNET_TOOL_...` to `DSO_SERVICE` and to `DSO_GLOBAL_SETTINGS`, in two
  changesets of one statement each: the paths of the .NET build tools of a service and of the Library defaults. They
  start empty, so every configuration renders as before and the library goes on finding the tools on the agent; a
  request without `dotnetTools` saves a service and the Library defaults as before. A rollback drops the columns.
- Changeset 059, in two changesets of one statement each, sets `PARALLEL_STATIC_ANALYSIS` and
  `PARALLEL_DYNAMIC_ANALYSIS` of the saved Library defaults to 0,
  because the pipelines run their stages one after another by default since 2026-12-09 and a tick stored before cannot
  be told from the default of that time; tick the two boxes of *Speed* again to keep every job in parallel. It also
  adds to `DSO_GLOBAL_SETTINGS` the columns of the block *Credentials from OIS* (`OIS_LOOKUP_ENABLED`,
  `OIS_CERTIFICATE`, `OIS_LOOKUP_BY_ACCOUNT_NAME`, `OIS_CA_BUNDLE`, `OIS_INSECURE`, `OIS_CREDENTIALS`). They start
  empty, which is read as the defaults of the library, so nothing is written to `platform.ois` until a value differs;
  a request without the new fields saves those defaults. A rollback drops the six columns and leaves both flags at 0.
- Changeset 060 adds what QM Metrics needs, in five changesets of one statement each: `VISIBLE` (1 by default) with
  its check `CK_QA_APPLICATION_VISIBLE` to `QA_APPLICATION`, `DASHBOARD_URL` and `DASHBOARD_VARIABLE` to
  `QA_SETTINGS`, the table `QA_DEPARTMENT` (the LOB of a business service) and the table `QA_PANEL` (the Grafana panel of
  each chart of Level 3). Every application set up before stays visible and keeps its targets; the new tables start
  empty, so every chart shows its placeholder until Admin, QM Metrics, Grafana panels is filled. The Grafana settings
  share the `version` of the BBH targets in `QA_SETTINGS`. A rollback drops the tables and the columns with what they
  hold.
- Changeset 061 creates the tables of Agile COE, one statement per changeset: `AGL_SETTINGS`, `AGL_DEPARTMENT`,
  `AGL_CATEGORY`, `AGL_QUESTION`, `AGL_QUESTION_VARIANT`, `AGL_MATURITY_ASSESSMENT`, `AGL_ASSESSMENT_CATEGORY`,
  `AGL_PARTICIPANT`, `AGL_RESPONSE`, `AGL_RESPONSE_ANSWER`, `AGL_RESPONSE_COMMENT`, `AGL_REPORT`, `AGL_NOTIFICATION`,
  `AGL_ROLE_ASSIGNMENT`, `AGL_ROLE_PERMISSION`, `AGL_METRIC`, `AGL_METRIC_EVIDENCE` and `AGL_METRIC_MEASUREMENT`, with
  their indexes, and adds `COACH_EMAIL` to `AGL_APPLICATION`. Every team set up before keeps its row and gets no coach
  e-mail. The assessments recorded before by agile coaches are not taken over: `AGL_ASSESSMENT` and
  `AGL_ASSESSMENT_LEVEL` stay with what they hold and are no longer read, and the endpoints that wrote them are gone.
  A rollback drops the new tables and the column with what they hold (assessments, responses, reports, notifications,
  roles and metrics) and leaves the two former tables as they are.
- Changeset 062 fills the starting questionnaire of Agile COE: the six categories `VD`, `AR`, `TE`, `OL`, `TX`, `CI`
  in `AGL_CATEGORY` and their 38 questions `Q10` to `Q52` in `AGL_QUESTION`, in one changeset per category. It changes
  no other row. They stay the provisional set until the Agile COE agrees the final one; an administrator changes them
  in Admin, Agile COE, Questionnaire. A rollback deletes the categories and questions, and stops while responses
  refer to them.
- Changeset 063 is the sample data of the local database (`dbms:h2 context:@sample-data`, 17 changesets with
  preconditions `onFail:MARK_RAN`): it never runs on Oracle, so RD, QC and production get nothing from it. On an H2
  database it loads only when the context `sample-data` is asked for (the default of the profile `local`) and none of
  its rows clash with rows already there; it changes no existing row. A rollback deletes exactly the sample rows,
  identified by the sample applications and the sample people, and nothing else.
- The separate flow *Create a pipeline step by step* (`/pipelines/new`) is gone; Self-service does what it did. The
  calls `POST /api/catalog/inspect-repo` and `POST /api/pipeline-setup/jenkins-job` (the read of an existing Jenkins
  job) are removed with it: `POST /api/pipeline-setup/sources` reads the sources, and
  `POST /api/pipelines/{id}/jenkins-job` no longer takes build parameters, retention or triggers of another job.

## Known gaps

The prioritised list of open work for the portal and the library is [TODO.md](TODO.md); the overview for senior
management is [docs/MANAGEMENT_OVERVIEW.md](docs/MANAGEMENT_OVERVIEW.md).

- The Bitbucket and Jenkins automation was tried against the stand-ins of `tools/automation-stubs.py` only, not against the BBH
  Bitbucket, Jenkins and OIS. To confirm on the BBH systems: that Jenkins accepts the `config.xml` OneView posts for
  a Pipeline and for a Multibranch Pipeline job with the plugin versions installed there, the version of the OIS A2A
  interface (`v4`, `OIS_API_VERSION`), and the permissions of the generic user. OneView does not commit the
  Jenkinsfile to the repository and does not set up a Bitbucket webhook: the team commits the Jenkinsfile, and the
  job looks for changes by polling. The OIS API key is stored in the database as it is.
- The portal has no sign-in yet, so every action is recorded as the default administrator. BBH single sign-on and
  roles come later; until then the portal must stay inside the test network.
- The figures of QM Metrics are sample data (`adapter/out/sample`, source `SAMPLE`, with a banner on the pages) until
  the Grafana panels of BBH are configured and a real source of the figures replaces the sample adapter.
- Agile COE knows roles and permissions but, without sign-in, an administrator only previews them with "View as"
  (header `X-OneView-View-As`); everybody acts as the default administrator until BBH single sign-on exists.
- Notifications of Agile COE are delivered only when `ONEVIEW_AGILE_DELIVERY_URL` names the Power Automate flow;
  without it they are recorded and not sent. Delivery follows the commit of the action; a notification that was not
  delivered (no address, a refusal of the flow, or a stop between saving and delivering) is not tried again by itself.
  Reminders are sent by hand: there is no reminder job, and nothing is sent when a deadline passes.
- The assessment frequency (validity of six months), the minimum of three responses before a report can be requested
  and the permission matrix of the roles are pending confirmation by the Agile COE.
- A new Liquibase service gets the build command `updateSQL` without flags, which fails unless flags or a
  `liquibase.properties` name the changelog and a URL, and a Nexus IQ application without a scan pattern, which the
  save refuses until a pattern is typed or the application is removed.
- The .NET settings that choose the mode, the solution, the configuration and platform, the test runner and the
  coverage tool (`build.dotnet.mode`, `useDotnetCli`, `solution`, `configuration`, `platform`, `msbuildTarget`,
  `useMsbuildRestore`, `tests.unitTests.dotnet.runner`, `coverageTool`, `tools.sonar.useGenericScanner` and others),
  which the library reads, have no field; an import notes them as not imported. A service that needs one of the build,
  unit test or AppScan settings writes its whole commands instead; the SonarQube .NET commands replace only the build
  between the begin and end steps of the SonarScanner for .NET, so `tools.sonar.useGenericScanner` has no workaround in
  the portal yet (TODO 3.8). The paths of the build tools have fields.
