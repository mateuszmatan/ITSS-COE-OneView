# Code reference of ITSS COE OneView

The code of OneView carries no comments. This file says what its classes, methods, functions, types and scripts are for, in the order of the source folders; an entry names the declaration it describes, and a declaration without an entry needs no more than its name. The last two parts, QM Metrics and Agile COE, describe the rules of those areas that span several files. The architecture and the build are in `README.md`, and what the portal does for its users is in `docs/documentation.md`. Whoever changes what a declaration does changes its entry here in the same commit.

## Backend

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/ActionRecorder.java`

Runs a change the user asked for and records it, failed or done, in the Action History.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/AgileController.java`

Agile COE: the settings, the pillars of the departments and the teams of the products. The settings and the departments need Configure Agile COE; the list of teams and one team are open to every viewer, because the context bar and the admin pages need their names, but status, coach and coach e-mail are answered only where the viewer may view the product or configure.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/ApiExceptionHandler.java`

- `reason()`: The reason the API gives for a failed change, also recorded in the Action History: never the portal's internals.
- `busy()`: A `PessimisticLockingFailureException` (a lock wait the database gave up, also a deadlock) is 409 "Someone else is changing the same record right now. Try again in a moment.", so the 409 path of the frontend reloads the page. The two `findForUpdate()` queries of Agile COE carry no lock timeout: on Oracle a waiting action waits until the other one commits.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/BitbucketAutomationController.java`

The generic user with which OneView reads Bitbucket by itself. The OIS API key is never sent back.

- `check()`: Fetches the secret from OIS and reads the repository with it; changes nothing.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/BitbucketPrController.java`

Where the pipeline library reports a decoration of a pull request after it has commented on the pull request or opened it. The path keeps its name of the time OneView posted the comments itself; it now records the decoration and posts nothing.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/ConfigFileParser.java`

Parses an imported config file: JSON when it starts with a brace, YAML otherwise. The YAML loader builds plain maps, lists and scalars only, keeps versions such as 1.10 and dates as text, and refuses large, deeply nested, alias-heavy or self-referencing documents. An error names the line, the column and a fixed description of the problem, never the parser's text, which may quote the source and so a secret.

- `refuseCycles()`: Refuses a map or list that holds itself, which an alias inside its own anchor builds.
- `PlainScalars`: The YAML 1.1 scalar types without floats and timestamps.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/ConfigImportRequest.java`

A config file to read into new service forms, and the name for a file that holds one unnamed project.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/ConfigImportResponse.java`

The services a config file describes, its pipeline section, and notes on what the file holds beyond them.

- `ImportedService`: One project of the file as a new service, with notes on the values the service does not take over.
- `ImportedPipeline`: The pipeline type and Jenkins agents of a rendered pipeline config.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/ConfigInput.java`

A map of an imported config file, read by dotted keys. A blank value, or one equal to the value the portal writes anyway (the inherited one), counts as not set. A fallback, the defaults of a test stage, fills in the keys an entry lacks. Whatever no reader takes becomes a note, so nothing in the file is left out without a word.

- `child()`: The map at the key, read on its own.
- `entries()`: The maps listed at the key, each read on its own: a text entry stands for the map {textKey: text}.
- `holdsMap()`: Whether the key holds a map, an empty one too, as a block the library reads in place of another.
- `unread()`: Whether the key holds a value that nobody read and the portal would not write anyway.
- `noteUnread()`: Notes every value nobody read and the portal would not write anyway: secrets as such, the rest as given.
- `valueAt()`: The value at a dotted key; a number picks an entry of a list.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/InputFormats.java`

- `TOOL_PATH`: The path of a .NET build tool on an agent, empty or absolute: from `/`, a drive, a network share or a variable of the agent (%ProgramFiles%, $HOME, ${HOME}), without quotes and control characters. The library decides on the agent whether it is the folder of the tool or its file.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/JenkinsAutomationController.java`

The settings with which OneView creates Jenkins jobs as a generic user. The OIS API key is never sent back.

- `check()`: Fetches the secret from OIS and signs in to Jenkins with it; changes nothing.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/PipelineSetupController.java`

What Self-service does outside OneView when it sets up a pipeline: it reads the sources of a repository in Bitbucket and creates the Jenkins job of a pipeline, each as the generic user an administrator set up for it and refused without one. Reading the sources is a POST only because it carries an address in its body: it changes nothing, in OneView or in Bitbucket.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/PullRequestDecorationController.java`

The decorations of pull requests that the pipeline library reported for a pipeline, the newest first.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/PullRequestDecorationResponse.java`

A recorded decoration of a pull request with its findings. It has no pipeline key: OneView does not store it.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/QualityController.java`

QM Metrics: the quality targets of BBH, the set-up of every application, the LOB of the business services and the Grafana panels. `/defaults` and `/grafana` share one `version` (see the part QM Metrics below).

- `DefaultsRequest`: The targets as the defaults read them, and the version they were read at.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/RequestLog.java`

One log line per API call, with its route rather than its path so pipeline keys never reach the log. Changes log at INFO, reads at DEBUG. Every line of the call carries its correlation id, taken from X-Correlation-Id.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/ServiceConfigImportController.java`

- `importConfig()`: Reads a config file into new service forms. It stores nothing, so the action history does not record it.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/ServiceConfigReader.java`

Reads a devsecops_config.yaml or config.yaml, a rendered product or pipeline config, or their JSON form into new service forms: the inverse of the services' writeTo, as a table from config keys to request fields. A value the portal writes into every project from the Library defaults, or one equal to the Library default the project inherits (tests.maxParallel, GoldenFix, the Node.js installation and npm settings) or to the library's own default of a Node.js build setting, comes back unset, so the service keeps inheriting it. A value the portal cannot hold becomes a note, not an error, so a partial import still fills the form.

- `TOOL_NAMES`: The other names the library accepts for a build tool (BuildUtils.normalizeToolName).
- `LIQUIBASE_SONAR_PROPERTIES`: The keys of tools.sonar.liquibase that the library adds to the SonarQube flags of a Gradle or Maven analysis.
- `DOTNET_TOOLS`: The .NET build tools whose path the import reads, by the start of their key (`<name>Path`).
- `BLOCK_TOOLS`: The tools of the command blocks, such as build.gradle, that the import reads or leaves out with a note.
- `COMMAND_KEYS`: The command keys of a Liquibase or .NET block in the order the library reads them; the first one set wins.
- `inherited()`: The values the portal writes into the project anyway, among them the package named after the project.
- `readDatabase()`: Reads a Liquibase service with database changes: its database block, the project keys it shares with every service, and a note for each deployment key. The Maven home of build.maven fills that of the package, as in the library.
- `noteLiquibaseDelivery()`: Notes delivery.liquibase with its own reason: no stage of the library reads it, whatever the build tool.
- `readScannerVersion()`: Reads the SonarScanner version, which picks the Jenkins tool of every sonar-scanner CLI run; a .NET service is analysed with the SonarScanner for .NET, so its version is left out with a note.
- `readUnitTestStop()`: Reads tests.unitTests.failPipelineOnTestFailure, which the library reads for Gradle, Android and Maven only (BuildService); for another build tool it is left out with a note.
- `readDelivery()`: Reads the switch of the Nexus delivery: delivery.nexusDeliveryEnabled, else the deploy.\<target>.rd key of older configs, and delivery.enabled, which switches the delivery off as well when it is false (NexusDeliveryService). delivery.useProjectVersion is read for a Maven or Gradle service on virtual machines, the only ones the library names after their project version; on OpenShift the image is named after the build number.
- `readCommands()`: Reads the command blocks of the service's build tool; a block of another tool is left out with a note, unless what it holds was read already, and so is a block that is not a map. Of the keys that hold the commands of a Liquibase or .NET block, the one the library reads first is imported and a later one is noted. A .NET service, C# / .NET or MSBuild, reads the block the library takes and writes it as the dotnet block, which the library reads for buildTool msbuild as well. The Liquibase block of a Gradle, Android, Maven or .NET service is the Liquibase step that the library runs after the build, after the unit tests and, for Gradle, Android and Maven, after the compile of the AppScan scan; under tools.sonar it adds to the SonarQube flags of a Gradle, Android or Maven service.
- `commandBlock()`: The block whose commands the library runs for the build tool, such as build.gradle. For a .NET service it is the one DotnetProjectResolver.toolCfg takes: the msbuild block for buildTool msbuild when it is a map, else the dotnet block when it is one, else the msbuild block; for buildTool dotnet the dotnet block comes first.
- `liquibaseStepField()`: The request field of the Liquibase step that the library runs in the block for the service's build tool: after the build and after the unit tests of a Gradle, Android, Maven or .NET service, and after the AppScan compile of a Gradle, Android or Maven service; none for any other block or tool.
- `readLiquibaseStep()`: Reads a Liquibase step of a Gradle, Android, Maven or .NET service, such as build.liquibase, as LiquibaseBuildRunner runs it: its commands, else its tasks, and its flags, folder, variables, label and output switch. A step that is not a map, or one without commands, tasks and flags, is skipped by the library and left out with a note. An asoc.liquibase map of a Gradle, Android or Maven service without commands, tasks and flags, also one whose values are all empty, keeps the AppScan compile from running build.liquibase, which the portal cannot do, so while build.liquibase runs and the compile is on, its note says that the compile runs build.liquibase after the import.
- `stopsBuildStep()`: Whether asoc.liquibase keeps the AppScan compile from running build.liquibase: the library takes asoc.liquibase, else build.liquibase (AppScanService.generateIrx), so a map with keys wins even when its values are all empty, and the compile then runs no Liquibase step, while the imported service, which has no such block, would run build.liquibase there. The build block and asoc.doCompile are read before the asoc block.
- `readLiquibaseSonarFlags()`: Adds tools.sonar.liquibase to the SonarQube flags of a Gradle, Android or Maven service, as the library does for its SonarQube tasks or goals (SonarService.effectiveSonarCfg): the sources, inclusions and exclusions as -Dsonar.\* flags, then the flags of the block, each unless a flag of the same name is set already. Without SonarQube tasks or goals the sonar-scanner CLI runs and reads none of it, and the other keys of the block are not read either.
- `readScripted()`: Reads what the library runs for npm, pip and iOS: the command lines of the build (build.pip.commands or build.ios.commands, else build.commands; an npm service builds with build.node) and of the unit tests (tests.unitTests.commands, else tests.unitTests.tasks) with their folder, and the SonarScanner arguments of tools.sonar.\<tool> (tools.sonar.node for npm as well). Several command lines become one, joined with &&.
- `readFirst()`: Reads the first of the keys that is set; a later one that is set too is left out with a note.
- `readLiquibaseSonar()`: Reads Liquibase SonarQube sources, inclusions and exclusions as -Dsonar.\* flags on the SonarQube command.
- `readDelivery()`: Reads the delivery switch, delivery.nexusDeliveryEnabled or, without it, that of the service's deploy target, and the Nexus delivery of the service's build tool. The portal keeps one group, artifact and repository for the upload and the download, so a differing second value is left out with a note.
- `readRelease()`: The release of stage 12, delivery.release: a value equal to that of the Library defaults comes back unset. A Maven upload logs in with the server ID, a Gradle upload with the credentials, so the other one is left out with a note.
- `readNugetDelivery()`: The NuGet feeds of a .NET service: delivery.nuget or, without it, delivery.dotnet, with the other names the library reads (repositoryUrl for source, apiKeyCredentialsId for credentialsId).
- `readMavenDelivery()`: The upload of delivery.push.maven or, without it, delivery.maven, and the download of delivery.pull.maven.
- `readGradleDelivery()`: The upload of delivery.push.gradle and the download of delivery.pull.gradle, with their flags.
- `readCoordinates()`: Reads the group, artifact, repository URL and insecure switch from the first block that has each; the same value in a later block is read along, a different one is left out with a note.
- `gradleTask()`: The tasks of a Gradle step of the Nexus delivery: only its one task, which the portal does not keep.
- `testJobs()`: The jobs of every test stage, with the stage's defaults under each and its URLs as jobs of their own.
- `nexusIqApplications()`: The Nexus IQ application: a name with its settings beside it, or, in the form of legacy services, a map of applications whose first entry is taken. Each entry repeats the server, which is inherited from the section.
- `projectOf()`: The settings of the one project a file without a projects map describes: none when it has no project key.
- `choice()`: A value spelled as the config writes it, in any case, read as the request's spelling.
- `Rule`: A config key, the request field it fills and how its value converts.
- `Block`: A command block, such as build.gradle, and the request field of its command.
- `NotImported`: A value the import leaves out; its message is the note.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/in/web/ServiceDto.java`

- `SCANNER_VERSION`: The pattern of a SonarScanner version, such as 5.0.1.3006, which names a Jenkins tool installation.
- `ServiceDto()`: Keeps the SonarScanner version of a Flutter service in its old place as well, flutter.sonarScannerVersion, where the clients of earlier versions of the API read it and send it back: a request fills sonar.sonarScannerVersion from it unless that holds a version of its own, which wins, and a response holds the version of sonar there too. The old field of any other service is ignored, since the portal wrote it into the config only for Flutter, and left empty.
- `withScannerVersion()`: These settings with the given SonarScanner version; settings of their own when there are none.
- `sonarScannerVersion`: The SonarScanner version in the place where the API held it before it moved to sonar.sonarScannerVersion, for the clients of earlier versions: a request may send it here, and a response of a Flutter service holds the version of sonar here too. It is checked under sonar.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/out/bitbucket/BitbucketHttpRepositoryAdapter.java`

Reads the sources of a repository over the REST API of Bitbucket, as the generic user. Every request is a GET that changes nothing; the secret of the login travels only in the Authorization header and is never logged. What Bitbucket does not answer is a failure with its reason: nothing is ever assumed about a repository.

- `SOURCE_FILES`: The files whose contents tell the stack of a repository and how its pipeline starts.
- `readFromServer()`: Lists every file of the branch, at most 5000, and reads the files that tell the stack and the pipeline.
- `readFromCloud()`: Lists the root of the branch and reads the files that tell the stack and the pipeline.
- `fromLocalDirectory()`: A directory of the machine OneView runs on, read like a repository; only for demonstrations and tests.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/out/bitbucket/MapRepoFileTree.java`

The files and folders of a repository by their paths, with the contents of the files that were read.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/out/jenkins/JenkinsConfigXml.java`

The config.xml of the Jenkins jobs and folders OneView creates.

- `FOLDER`: An empty folder, for the folders of a new job that Jenkins does not have yet.
- `write()`: Writes the config.xml of the job to create.
- `escape()`: Escapes text for XML 1.1 and drops the control characters XML cannot carry.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/out/jenkins/JenkinsHttpAdapter.java`

Jenkins over its REST API, as the generic user. Everything but `createJob` is a GET that changes nothing. The secret of the login travels only in the Authorization header of each request and is never logged.

- `crumb()`: The CSRF crumb of Jenkins with the session it belongs to; none when Jenkins issues no crumbs.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/out/ois/OisA2aSecretAdapter.java`

Fetches the secret of a generic user from OIS the way the DevSecOps library fetches its proxy password: over the application-to-application (A2A) interface, signing in with the client certificate of OneView and naming the account with its API key. The certificate is the SSL bundle named by `oneview.ois.ssl-bundle`; the secret is returned to the caller and neither stored nor logged.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/out/persistence/GenericUserAccountColumns.java`

The columns of the account of a generic user. The OIS API key is stored; the secret of the user never is.

- `toDomain()`: The account of an embeddable Hibernate left null because all its columns are.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/out/persistence/ProductOwnedEntity.java`

A row that belongs to one product and has the product's ID as its key, such as its profile in an area.

### `backend/src/main/java/com/bbh/itss/coe/oneview/adapter/out/persistence/PullRequestDecorationEntity.java`

A decoration of a pull request with its findings, which the database deletes with it.

- `FindingEmbeddable`: A finding of the decoration. A finding without any text reads back as an empty embeddable, which is null.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/actionlog/port/in/ActionLogUseCase.java`

- `list()`: The newest first.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/actionlog/port/in/ActionRecord.java`

A change a user made, as the Action History shows it. The department (business service) and the product (application) are the ones the changed resource belongs to, when it belongs to one.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/actionlog/port/out/ActionLogRepositoryPort.java`

- `findAll()`: The newest first.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/agile/package-info.java`

Area Agile COE: the use cases of the agile maturity assessments, with their ports in `port.in` and `port.out`.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/agile/port/in/AgileApplicationView.java`

A product (an application of the catalog) with its team in Agile COE, its department and pillar, and the status it shows.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/agile/port/in/AgileAssessmentUseCase.java`

Agile COE: the assessments of a product, from the request through the invitations and reminders to the results.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/automation/ConnectionCheck.java`

Whether OneView reached a system as its generic user, in words an administrator can act on.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/automation/GenericUser.java`

Signs a generic user in: its secret comes from OIS for this one request and is kept nowhere.

- `signIn()`: The login of the generic user of the account. Refuses when the account is not set up, naming what OneView cannot do without it and the Admin page that sets it up.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/automation/port/out/GenericUserSecretPort.java`

The secret of a generic user, fetched from OIS with the certificate of OneView; it is never stored.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/bitbucket/PullRequestDecorationService.java`

Records the decorations of pull requests that the pipeline library reports after it has commented on a pull request or opened one, for the pipeline it finds as the pipeline report does. It does not call Bitbucket.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/bitbucket/port/in/BitbucketAutomationUseCase.java`

- `check()`: Fetches the secret of the generic user from OIS and reads the repository with it, changing nothing. A failure is the result, with its reason, not an exception.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/bitbucket/port/in/PullRequestDecorationsUseCase.java`

The decorations of pull requests that the pipeline library reports: OneView records them for the pipeline that ran them and shows them. The library posts the comments itself; OneView never posts to Bitbucket.

- `RECENT`: The number of decorations `recent` lists when it is not given one.
- `MOST_RECENT`: The most decorations `recent` lists.
- `record()`: Records the decoration for its pipeline, or without one when OneView finds none. A request without the repository or the pull request records nothing and is answered as skipped.
- `recent()`: The newest decorations of a pipeline first, at most `MOST_RECENT`; fails for an unknown pipeline.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/bitbucket/port/out/PullRequestDecorationPort.java`

- `findRecentByPipelineId()`: The newest decorations recorded for the pipeline first, each with its findings in the order they were sent.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/catalog/ProductCatalogService.java`

- `requireAllowedDatabases()`: Refuses a database URL that the Library defaults do not allow; the domain refuses a URL of another form.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/catalog/port/in/ProductCommand.java`

A product to store. The pipeline type and the agent labels apply to the pipelines this call creates; without labels they keep the service template's.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/catalog/port/out/ProductSummary.java`

- `BY_DEPARTMENT_AND_NAME`: By the name of the business service, the products of none last, then by name, in any letter case.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/discovery/port/in/InspectSourcesUseCase.java`

- `inspectSources()`: Reads the sources of the repository as the generic user of Bitbucket and detects what they show; without a branch, its default branch. Changes nothing.
- `SourceInspection`: What the sources show: the stack, the branch that was read and the Jenkinsfile, when the branch has one.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/discovery/port/out/BitbucketRepositoryPort.java`

- `readSources()`: Lists the files of the branch, or of the default branch of the repository without one, and reads the contents of those that tell its stack and its pipeline, as the login. Changes nothing. Fails with the reason when the repository cannot be read, and never guesses.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/jenkins/JenkinsJobService.java`

- `sharingJobWith()`: The pipeline with the pipelines of its product and type that were set up to share its Jenkins job, each read for this change. A pipeline without a job shares it with no other.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/jenkins/port/in/CreateJenkinsJobUseCase.java`

- `createJenkinsJob()`: Creates the Jenkins job of the pipeline as the generic user and notes the job on the pipeline, and on the pipelines of its product that share the job with it. Never changes a job that exists.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/jenkins/port/in/JenkinsAutomationUseCase.java`

- `check()`: Fetches the secret of the generic user from OIS and signs in to the Jenkins with it, changing nothing. A failure is the result, with its reason, not an exception.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/jenkins/port/out/JenkinsPort.java`

Jenkins as OneView uses it, as the generic user. The only change OneView ever makes is to create a new job, with the folders it is in when they are missing. It never changes or removes what exists.

- `whoAmI()`: The name Jenkins knows the login by: proof that the address, the user and the secret work together.
- `createJob()`: Creates the job in the folder, and the folders that are missing; directly in Jenkins without names.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/monitoring/port/in/MonitorPipelinesUseCase.java`

- `everyPipeline()`: The pipelines of every business service, as `department` lists the ones of one.
- `activity()`: The activity of one business service, or of one application (product), when given; else of BBH.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/pipeline/PipelineService.java`

- `sharedJobs()`: The Jenkins job that two or more active pipelines of the type already share for a repository and its agents. The new pipelines of such a repository join that job; those of any other repository share the job of the first of them, and a single pipeline that runs already keeps its job to itself.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/pipeline/port/in/PipelinesUseCase.java`

- `createMissing()`: Creates the pipelines of this type that the services lack, with the given agent labels or, without any, with the service template's.
- `requireRunnablePipelines()`: Refuses a product whose service keeps a pipeline that would fail: a Nexus IQ GoldenFix pipeline without a Nexus IQ application to scan, or a Full pipeline deploying to virtual machines without an UrbanCode Deploy application for DV.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/qa/package-info.java`

Area QM Metrics: the use cases of the quality assurance metrics, with their ports in `port.in` and `port.out`.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/qa/port/in/QualityApplicationView.java`

An application (a product of the catalog) with its profile in QM Metrics and the targets it has.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/qa/port/in/QualityManagementUseCase.java`

QM Metrics: the quality targets of BBH and how every application takes part.

- `applications()`: Every application of the catalog, by business service and name, whether it takes part or not.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/report/port/out/PipelineLookupPort.java`

Finds the pipeline that a Jenkins run reports for. The pipeline report and the report of a pull request decoration find it the same way.

- `findPipelineIdByJobName()`: The pipeline that runs the job, when exactly one pipeline runs it.
- `findPipelineOfRun()`: The pipeline of a run: the one whose active key the run sent, else the one pipeline that runs its job, else none. A blank key or job is not looked up.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/samm/SammMaturityService.java`

- `overview()`: The overview of one application (product) or one business service when it is given, as the other DevSecOps pages take them: the application wins over the business service, and an unknown one is not found. It holds the scores of their applications, and of the business service itself. An application shows no business service score, which would otherwise stand for the whole business service.

### `backend/src/main/java/com/bbh/itss/coe/oneview/application/samm/port/in/GetSammMaturityUseCase.java`

- `overview()`: The overview of one business service, or of one application (product), when given; else of BBH.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/agile/AgileFramework.java`

The agile way of working a team follows.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/agile/AgileProfile.java`

How a product (an application of the catalog) takes part in Agile COE: whether it does, the team that builds it, the way of working of that team, its agile coach and the coach e-mail. The version is `null` while the profile has never been saved.

- `none()`: The profile of a product that has never been set up for Agile COE.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/agile/package-info.java`

Area Agile COE: the agile maturity assessments of products (questionnaire, participation, results, reports, notifications, roles and permissions, metrics). The domain of the area lives here; its use cases and ports in `application.agile`, its REST controllers in `adapter.in.web`, its persistence in `adapter.out.persistence`, the delivery of its notifications in `adapter.out.notification` and its documents in `adapter.out.document`. The rules that span several classes are in the part Agile COE at the end of this file.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/automation/GenericLogin.java`

A generic user OneView acts as in Jenkins or Bitbucket, with the secret fetched from OIS for this request.

- `toString()`: Never prints the secret, so that it cannot reach a log.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/automation/GenericUserAccount.java`

A generic user OneView acts as in another system, and how it gets the secret of that user: from OIS, with the OIS API key issued for the account, for every request. The secret itself is never part of the account and is stored nowhere. Without the generic user, the OIS host and the OIS API key, OneView does nothing by itself in that system.

- `missing()`: The settings that are still needed before OneView can act as the generic user.
- `changedFrom()`: The account as changed by an administrator. The OIS API key is never shown, so a change without one keeps the stored key while there is a generic user; clearing the generic user removes the key.
- `toString()`: Never prints the OIS API key, so that it cannot reach a log.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/bitbucket/BitbucketAutomation.java`

How OneView reads Bitbucket by itself: as a generic user with read access to the repositories, whose secret it fetches from OIS for every request. Stored with the version it was read at. Without it, OneView reads no repository and Self-service does not offer to fill in a service from its sources.

- `ADMIN_PAGE`: Where an administrator sets the account up, as the pages of OneView name it.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/bitbucket/DecorationKind.java`

The pull request a decoration was posted on.

- `BRANCH`: The pull request of the branch the pipeline analysed.
- `STATIC`: The static security pull request of a service, with the findings of Nexus IQ, AppScan SAST and SonarQube.
- `DAST`: The DAST pull request of a service.
- `of()`: The kind of that name, in any case, or null for any other name, so that a kind OneView does not know is kept.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/bitbucket/PrDecorationRequest.java`

The decoration of a pull request as the pipeline library reports it after it has commented on the pull request or opened it. Every field after `summary` is optional, so the request of an older client stays valid. `credentialsId` is accepted and ignored: OneView does not post to Bitbucket. `kind` is text, so that a kind OneView does not know is recorded as no kind instead of being refused.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/bitbucket/PullRequestDecoration.java`

A decoration of a pull request that OneView recorded: the comments the pipeline library posted on the pull request and the findings it posted them for. `pipelineId` is the pipeline that ran it, or null when OneView finds none. It never holds the pipeline key of the run.

- `MAX_FINDINGS`: The findings OneView keeps of one decoration, the first ones sent; `findingsTotal` still counts all.
- `JOB_BYTES`: The sizes of the columns in bytes, as Oracle counts them: a longer text is cut to its column, never refused.
- `recorded()`: The decoration a request reports, as OneView records it: texts trimmed and cut to the sizes of their columns, the first `MAX_FINDINGS` findings, a pull request address only when it is an http or https address that fits its column, no user name or password in an address, and counts that are never negative.
- `withoutUserInfo()`: The address without a user name or password before its host, as the pipeline library sends it.
- `webAddress()`: The address of the pull request, or null when it is no http or https address or does not fit its column.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/bitbucket/RepositoryAddress.java`

A Bitbucket repository as its address names it: the page of the repository or its http clone address on Bitbucket Server, or a repository on Bitbucket Cloud. The base address is that of the Bitbucket Server, null for Bitbucket Cloud.

- `cloneUrl()`: The http address Git clones the repository from.
- `cloneUrlOf()`: The address Git clones from for any repository address: as given when it is not a Bitbucket address.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/AppScanSettings.java`

The AppScan on Cloud scans of a service: the static analysis with its compile, and the Liquibase step that the library runs after the compile of a Gradle, Android or Maven service (asoc.liquibase, else build.liquibase), and the dynamic analysis. The wait for the result of the static scan (asoc.pollTimeoutMin, asoc.pollIntervalSec) and the scan client archives (saClientUtil) left empty come from the Library defaults: the library reads sast.pollTimeoutMin and sast.pollIntervalSec of its defaults, and SA_LINUX_URL and SA_WIN_URL, in their place. The scan name may hold ${GIT_BRANCH}, which the library replaces by the branch of the run.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/BuildSettings.java`

The build of a service: its tool and folders, the command of the build, and the Liquibase step that the library runs after the build of a Gradle, Android, Maven or .NET service (build.liquibase).

- `NO_LIQUIBASE_STEP`: Why a build tool other than Gradle, Android, Maven or .NET has no Liquibase step.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/BuildTool.java`

- `database()`: Whether the build tool can change a database: Liquibase with a changelog, or SQL and PL/SQL files without one.
- `scripted()`: Whether the library runs whole command lines for the build and the unit tests of the tool, and the SonarScanner for its analysis: npm (Angular, Node.js), pip (Python) and iOS.
- `dotnet()`: Whether the library builds the service as a .NET service: C# / .NET, whose mode (dotnet, MSBuild, both, Cake or NUKE) it detects on the agent, and MSBuild, which it always builds with NuGet.exe and MSBuild.exe.
- `liquibaseStep()`: Whether the library runs a Liquibase step of the service after its build and after its unit tests (build.liquibase, tests.unitTests.liquibase): after a Gradle, Android or Maven build and after a .NET build, C# / .NET or MSBuild (BuildService.buildArtifact and unitTests).
- `liquibaseCompileStep()`: Whether the AppScan compile runs a Liquibase step after the compile (asoc.liquibase, else build.liquibase): only after the Gradle or Maven compile on a Linux or macOS agent (AppScanService.generateIrx), which compiles an Android service with Gradle, as its build. The .NET compile runs none, and npm, pip, iOS and Flutter have no compile step.
- `commandsOf()`: The tool whose command blocks the service writes: an Android service builds with the Gradle wrapper, SQL and PL/SQL files with Liquibase, and an MSBuild service writes the .NET blocks (build.dotnet and the others), which the library reads for buildTool msbuild when the service has no msbuild block.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/ContextFilter.java`

Whether a Liquibase context filter deploys the changesets marked context:test, by the algorithm the DevSecOps library specifies: a filter that cannot be parsed counts as selecting them.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/DatabaseFormats.java`

The value formats of the database changes and of their Library defaults, copied from the DevSecOps library, with the library's sentences without the key and the value, because the portal shows them under the field.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/DatabaseSettings.java`

The database changes of a Liquibase service: the changelog, the checks, the package in Nexus and the utPLSQL tests. They apply once the changelog file is set. A value equal to the library's default is kept as null, so it is not written.

- `unlessDefault()`: Null for a value equal to the library's default, so that it is neither stored nor written.
- `isSet()`: Whether a database setting or a database is set.
- `delivers()`: Whether the pipelines deliver the package to Nexus, which is the library's default.
- `validate()`: The rules that are not a single format, among them the JDK and the source folder of the build that Liquibase and utPLSQL need, and the folder of the SonarQube analysis (tools.sonar.liquibase.dir); the problems of the databases go to databaseTargets[...].
- `validateSonarFolder()`: The folder sonar-scanner runs in: SonarQube analyses only the files under it, so it must hold the package folder and, while the utPLSQL tests run, the folder of the test packages, as the library checks them (V3, V46). One problem names every folder it leaves out. While the source folder or the search folder is not a folder of the repository, only that folder is refused: the search root it would give is no folder to compare with.
- `isFolder()`: Whether the path is "." or a relative path inside the repository without "..", as the library checks it (V3).
- `searchRoot()`: The folder Liquibase searches, the search folder inside the source folder; null for the repository root.
- `packageFolder()`: The first folder of the changelog path, which the package holds; null for a changelog without a folder.
- `join()`: The folders joined as the library joins them, relative to the repository root; null for the root itself.
- `holds()`: Whether the folder, null for the repository root, is the path or a folder above it.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/DatabaseTargetSettings.java`

A database the pipelines deploy the changes of a Liquibase service to; the user stays in Jenkins.

- `withoutDefaults()`: The same database without the values the library uses anyway: test for the test database and 30 minutes.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/DeploymentSettings.java`

- `deliversToNexus()`: Whether the snapshot stage delivers this service to Nexus from the given deploy target.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/DotnetTools.java`

Where the agents hold the .NET build tools: the folder of each tool or its file, for one service or, in the Library defaults, for every service. An empty path means the library finds the tool on the agent.

- `OF_THE_SERVICE`, `OF_THE_LIBRARY`: The blocks the paths are written to: build.dotnet of a service, tools.dotnet of the Library defaults.
- `writeTo()`: Writes every path that is set as `<tool>Path` under the block; the library reads the path of the service first, then the one of the Library defaults, then looks on the agent.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/FlutterSettings.java`

The Flutter settings of a service. The SonarScanner version of a Flutter service is that of its SonarQube settings, as for every other service; the Flutter settings write it among the other SonarQube keys of Flutter.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/NexusDeliverySettings.java`

The Nexus delivery of a service on virtual machines beyond its upload command: the files of the upload (delivery.push; Maven goals upload the package of an npm or pip service), the Maven coordinates and repository of a Gradle upload, the download of the extended pipeline (delivery.pull), the release of the files that passed the gate (delivery.release, stage 12) and the NuGet feeds of a .NET service (delivery.nuget). Each artifact is a line of a glob, for the download a file name, optionally followed by its classifier. A release value left empty, and the release switch left unset, come from the Library defaults.

- `mavenUpload()`: Whether Maven goals upload the files of the service: those of a Maven service, and the package of an npm or pip service, which the library publishes with Maven.
- `releases()`: Whether stage 12 releases the files of the service with delivery.release: a .NET service pushes to NuGet.
- `namesVersion()`: Whether the library can name the snapshot of the run after the project version (delivery.useProjectVersion): it reads the version of pom.xml or of the Gradle build files, and stops the run for any other build tool.
- `pulls()`: Whether the extended pipeline downloads the snapshot: the files to download are listed.
- `writeTo()`: Renders the delivery of a service on virtual machines. The upload command is delivery.push.maven with the artifacts of a Maven service, delivery.maven without them, and delivery.push.maven for the package of an npm or pip service that lists it; a Gradle service passes its flags and environment variables to the upload and the download. The release names the Maven server ID of a Maven upload and the credentials of a Gradle upload. The NuGet feeds of a .NET service are written by `writeNugetTo`, as they apply on every deploy target.
- `writeNugetTo()`: The NuGet feeds of a .NET service, on virtual machines and on OpenShift alike: stage 6 pushes the package to the source on virtual machines, and stage 12 pushes it to the release feed or, on OpenShift and with the Nexus delivery off, where stage 6 pushed none, to the source.
- `validate()`: The rules of the delivery of a service that publishes to Nexus from virtual machines. The upload command is checked under its own path, as the Gradle upload takes only its flags and environment variables.
- `validateRelease()`: The release repository is an address the library passes to Maven and Gradle, and the release never goes to the snapshot repository of the upload: the repository of a Gradle upload, the -Durl flag of a Maven upload.
- `validateNuget()`: The NuGet sources of a .NET service and its package pattern, which NuGet gets in quotes. A source is what `dotnet nuget push --source` takes: a feed address, a folder or the name of a source in NuGet.Config.
- `checkEntries()`: Checks each line: a path (a file name when downloading) with an optional classifier. A downloaded file needs an extension, and two downloads may not share a file name.
- `entries()`: The artifacts as the library reads them: a path and, when the line names one, a classifier.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/NexusIqSettings.java`

- `writeTo()`: Services stored before the one-application rule keep their map of applications until an admin removes one.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/NodeBuildSettings.java`

The optional Node.js build the library runs as stage 0, before the Gradle or Maven build. Nothing is written unless it is enabled; the Nexus IQ scan of its lock file is on by default, so only its switching off is kept. For a service with the build tool npm these settings are its build: the library runs them in the Build artifact stage, so they are written also when the stage 0 switch is off.

- `writeTo()`: The optional Node.js build of stage 0, as a service of any build tool other than npm writes it.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/OpenShiftTarget.java`

- `validateQcDeploy()`: Once a QC target is set, the QC deployment needs its project, its templates and the image to pull.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/OracleUrl.java`

The hosts and the service of an Oracle thin JDBC URL in one of the forms the DevSecOps library deploys to: EZConnect (Plus), SID or a descriptor, never with a user or a password.

- `allowedBy()`: Whether every host matches an entry, "host" or "host/SERVICE" with "\*" for any run of characters.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/ProductDetails.java`

What describes a product. The Apollo ID is the unique ID of the application in Apollo; it is optional, and no two products may carry the same one.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/ServiceSettings.java`

- `changesDatabase()`: Whether Liquibase deploys the changes of the service to its databases: a Liquibase service with a changelog, or a service of SQL and PL/SQL files, whose changelog the library writes.
- `deployTarget()`: The target the service deploys to; none for a service whose changes Liquibase deploys.
- `validate()`: The rules of the service; one whose changes Liquibase deploys has no deployment of its own to check.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/SonarSettings.java`

The SonarQube analysis of a service. The SonarScanner version (tools.sonar.sonarScannerVersion) picks the Jenkins tool installation of the sonar-scanner CLI, sonar-scanner-cli-5.0.1.3006 for version 5.0.1.3006, for every run of the CLI (SonarService.runScanner); a .NET service is analysed with the SonarScanner for .NET instead, which does not read it.

- `SCANNER_VERSION`: The characters of a SonarScanner version, such as 5.0.1.3006, which names a Jenkins tool installation.
- `writeTo()`: Writes the quality gate of the service (tools.sonar.qualityGate) only when it is set; left unset, the library takes the wait and its longest time from its defaults (PolicyEngine).
- `if()`: The Flutter settings write the version of a Flutter service among its other SonarQube keys, where it was.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/TestSettings.java`

- `writeTo()`: Writes the stages and their jobs. A service with database changes writes no required: false, which the form does not show for it, since the library then treats a stage without jobs as not required.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/ToolCommand.java`

- `RUN_BY_THE_LIBRARY`: The blocks a service of SQL and PL/SQL files without a changelog never writes: the library runs Liquibase with the changelog it generates, and a build or unit test command would make the service a plain Liquibase service.
- `writeScripted()`: The keys the library reads for npm, pip and iOS: the build and the unit tests are one command line each, which may chain commands with &&, and the SonarScanner takes arguments only. The build of an npm service is its Node.js build (build.node), so it writes no build command here.
- `validateScripted()`: Adds a problem for every part of the command that the library does not read for npm, pip and iOS, so that nothing a user enters is dropped silently.
- `validateLiquibaseStep()`: Adds a problem for a Liquibase step of a Gradle, Android, Maven or .NET service (build.liquibase, tests.unitTests.liquibase or asoc.liquibase) that the library would not run as given: a step of a build tool that runs none, which the given reason explains, a step without commands and flags, which LiquibaseBuildRunner skips, and a Maven home, which the liquibase command does not read.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/catalog/UnitTestSettings.java`

The unit tests of a service: their command and reports, the Cypress tests, and the Liquibase step that the library runs after the unit tests of a Gradle, Android, Maven or .NET service (tests.unitTests.liquibase).

- `writeTo()`: Writes tests.unitTests.failPipelineOnTestFailure for a Gradle, Android or Maven service only, the build tools for which the library stops the pipeline on failing unit tests.
- `validate()`: The rules of the unit tests. A Gradle, Android or Maven service whose unit tests are configured, a Liquibase step or the stop on failing unit tests among them, needs its own test tasks or goals: the library runs the unit tests whenever tests.unitTests is set, and a run without tasks or goals fails, which turns the Unit tests stage orange (BuildRunner.run). The stop on failing unit tests must be off for any other build tool.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/discovery/RepoStackDetector.java`

- `detect()`: Detects the stack of a repository. The build tool is found in the order of the library (RepoStackAutoResolver): pubspec.yaml, the iOS files, pom.xml, the Gradle files (Android with an AndroidManifest.xml), the .NET files, a Liquibase changelog, the Python files, package.json or angular.json at the root, and at last a repository of only SQL and PL/SQL files; the first that matches wins.
- `iosMarker()`: The file or folder that shows an iOS project at the repository root, as the library looks for it.
- `hasChangelog()`: Whether the repository has one of the files the library takes for a Liquibase changelog.
- `sqlFiles()`: The SQL and PL/SQL files of the repository, as the library lists them: none of a folder whose name starts with a dot.
- `sqlFolder()`: The one top folder that holds every file, which becomes the search folder; null when there is none.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/discovery/RepositorySources.java`

The sources OneView read from a repository, with the branch they were read from.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/jenkins/FolderLibrary.java`

A shared library that a Multibranch Pipeline job loads from Git by itself, under the name its Jenkinsfile uses.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/jenkins/JenkinsAutomation.java`

The stored settings of the Jenkins automation with the version they were read at.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/jenkins/JenkinsAutomationSettings.java`

How OneView creates Jenkins jobs by itself: as a generic user whose secret it fetches from OIS for every request, with the schedule on which a job it creates looks for changes and the Git repository of the DevSecOps library for a Multibranch Pipeline job. Without the account of the generic user, OneView creates nothing in Jenkins and its users create their Jenkins jobs themselves.

- `ADMIN_PAGE`: Where an administrator sets the automation up, as the pages of OneView name it.
- `library()`: The library a Multibranch Pipeline job carries itself, when its repository is set.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/jenkins/JenkinsJobAddress.java`

Where a Jenkins job or folder is: the address of its Jenkins, the names of its folders and its own name. A Jenkins itself, without a job, has no names.

- `ofFolder()`: Reads the address of a Jenkins, and the folder below it when the address or the path names one.
- `url()`: The address of the job or folder, ending with a slash; of Jenkins itself without names.
- `path()`: The names joined with slashes, as Jenkins shows the full name of a job.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/jenkins/JenkinsJobSpec.java`

The Jenkins job OneView creates for a pipeline: it takes its Jenkinsfile from the repository of the service and builds when the sources change. A Pipeline job polls the repository on its schedule; a Multibranch Pipeline job scans its branches at its interval and can carry the shared library itself.

- `scanIntervalMinutes()`: The interval of the branch scan of a Multibranch Pipeline job in minutes, from the minutes of the schedule.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/jenkins/JenkinsfileFacts.java`

What the Jenkinsfile of a repository says about its pipeline, as far as its text shows it: the shared libraries it loads, the entry point of the DevSecOps library it calls, whether it carries a pipeline key and the Jenkins agents it names. The key itself is never kept.

- `read()`: Reads a Jenkinsfile; null for a missing or empty one.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/jenkins/JobKind.java`

The kinds of Jenkins job OneView creates.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/pipeline/PipelineSettings.java`

- `optionalSteps`: The steps of the pipeline type that a Jenkinsfile built with devSecOpsStepApi may leave out; the release gate of such a pipeline waits for every other step of the type. `forType()` keeps those of the type, in its order; a pipeline without them leaves out none.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/pipeline/PipelineType.java`

- `gateSteps()`: The steps of devSecOpsStepApi whose stages the release gate of a pipeline of this type needs in the build, the same lists as `_requireSteps` of the step API on the `main` branch of the library: the static steps for Security, the extended steps for Extended, both for Full, `sast` for SAST scanning and `dependenciesScan` for Nexus IQ GoldenFix.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/qa/QualityDefaults.java`

The quality targets of BBH, which every application of QM Metrics has unless it sets its own. The version is `null` while the targets have never been saved.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/qa/QualityProfile.java`

How an application (a product of the catalog) takes part in QM Metrics: whether it does, its QA lead, where its quality data is (SonarQube project, defect project, Grafana dashboard) and the targets it sets for itself. The version is `null` while the profile has never been saved.

- `DASHBOARD_URL`: The addresses the form of the portal takes: no blank of any kind, double quote, backslash, $ or backtick.
- `none()`: The profile of an application that has never been set up for QM Metrics.
- `effectiveTargets()`: The targets of this application, with the ones of BBH where it sets none.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/qa/QualityTargets.java`

The quality targets of QM Metrics: the least code coverage and test pass rate in percent, and the most open critical defects. On an application a target left out (`null`) is the target of BBH.

- `BBH`: The targets of BBH while no administrator has changed them.
- `over()`: Each target of this one, and the one of `fallback` where this one has none.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/qa/package-info.java`

Area QM Metrics: the quality figures of the applications (test cases and executions, pass rate, automation coverage, defects, manual hours saved), their quality status against the targets and the Grafana panels of an application. The domain of the area lives here; its use cases and ports in `application.qa`, its REST controllers in `adapter.in.web`, its persistence in `adapter.out.persistence` and its sample figures in `adapter.out.sample`. The rules that span several classes are in the part QM Metrics at the end of this file.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/settings/DatabaseDefaults.java`

The tools, the allowed databases and the Nexus repositories of every Liquibase service with database changes, rendered under defaults only when set.

- `missingForDelivery()`: The first package setting a pipeline that delivers needs and that neither the service nor these defaults set: the group ID and the snapshot repository, and for a release also the release repository.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/settings/GlobalSettings.java`

- `change()`: The InfluxDB token is never shown, so a change without one keeps the stored token, but only for the same InfluxDB: a new or cleared URL needs its own token, so the stored one is never sent anywhere else.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/settings/PlatformSettings.java`

The tools and servers every pipeline uses, and how the pipelines look their credentials up in OIS before they read the Jenkins credentials. The lookup is on, with the certificate of the library and the search by account name, unless stored otherwise, which are the defaults of the library.

- `OIS_CERTIFICATE`: The A2A certificate of the library, used when none is named.
- `OIS_CREDENTIALS_MAX_BYTES`: What the column of the credentials in OIS holds.
- `validate()`: Refuses the credentials in OIS when a line cannot be read, a credentials ID has two lines or the lines take more than the column holds. Only the first such line is reported, with what is wrong with it.
- `oisConfig()`: `platform.ois` of the settings sent to Jenkins. Only what differs from the defaults of the library is written, so settings that never touched the lookup write nothing and render as before.
- `oisCredentialLines()`: The lines of the credentials in OIS without the blank ones, each with single spaces between its words; this is also the form in which they are stored.
- `oisCredentialProblem()`: What is wrong with a line, or null: a line is a credentials ID followed by off, or by one to three of apiKey=, account= and username=, each at most once.
- `oisCredential()`: A line as the library reads it: the A2A key alone as a string, off as false, and otherwise a map with apiKey, account and username in that order.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/settings/ScanSettings.java`

The line coverage, the waiting times of the scans and the two switches of the stages at the same time. Both switches are off unless stored as on, because the library runs its stages one after another by default.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/settings/ServiceDefaults.java`

- `BBH_GRADLE_PLUGINS`: The Gradle plugin repository of the BBH Nexus, the one of the library defaults.
- `BBH_MAVEN_PLUGINS`: The Maven plugin repository of the BBH Nexus, the one of the library defaults.
- `writeReleaseTo()`: The release of the safe artifact (stage 12) as the library reads it under delivery.release. Only what differs from the library defaults is written: the switch when it is off, and the repository, its server ID and its credentials when they are set. Without a repository the library releases nothing and the snapshot of stage 6 stays the delivered artifact.
- `writeNodeTo()`: The Node.js build values a service leaves to the Library defaults, as the library reads them.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/shared/Text.java`

- `relativePath()`: A path relative to the repository root without its "." and empty folders, so "./web/" is "web" and "." is null, the root itself. A path that starts at "/" is kept as it is for validation to refuse.

### `backend/src/main/java/com/bbh/itss/coe/oneview/domain/shared/Versions.java`

- `requireReadAt()`: A change must say the version it was read at, and that must still be the current one.

## Backend tests

### `backend/src/regressionTest/groovy/com/bbh/itss/coe/oneview/regression/AreaRegressionSpec.groovy`

The areas QM Metrics and Agile COE are kept per application (a product of the catalog) and every change to them is in the action history under its business service and application.

### `backend/src/regressionTest/groovy/com/bbh/itss/coe/oneview/regression/PipelineReportRegressionSpec.groovy`

The report upload of the DSOEnhanced library: one `POST /api/dso/reports` per pipeline key of a run, each with the same job, build and report.

### `backend/src/regressionTest/groovy/com/bbh/itss/coe/oneview/regression/PipelineSetupRegressionSpec.groovy`

What Self-service does outside OneView, end to end with stand-ins for Bitbucket and Jenkins: the generic users an administrator sets up, the read of the sources and the Jenkins job OneView creates. OIS is replaced by a port that gives a fixed secret for the one API key it knows: the certificate OneView signs in to OIS with belongs to its deployment.

- `stubRepository()`: The repository PAY/payments-api: a Gradle service for OpenShift whose default branch is release.

### `backend/src/regressionTest/groovy/com/bbh/itss/coe/oneview/regression/PullRequestDecorationRegressionSpec.groovy`

The report of a pull request decoration of the DSOEnhanced library: after it has commented on a pull request or opened one, the library sends `POST /api/dso/bitbucket/pull-requests/decorate` with what it posted, and the pipeline page reads it with `GET /api/pipelines/{id`/pull-request-decorations}.

- `decoration()`: A decoration as the library sends it: what it posted on the pull request, and the run it posted it from.

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/adapter/in/web/ServiceConfigReaderSpec.groovy`

- `MSBUILD_VM`: A .NET Framework service that the library builds with NuGet.exe and MSBuild.exe, with commands of its own.
- `KEPT`: What a Liquibase service imports alike with database changes and without; its Node.js build is switched off.
- `LIQUIBASE_STEP`: A Liquibase step with every key the library reads for it, and tasks, which its commands win over.
- `LEGACY_SWITCH`: A Liquibase service with every database setting that is not the library's default.
- `BILLING_DB`: A Liquibase project with the keys of main's Liquibase support, a Node.js build, scans and a VM deployment.
- `at()`: The value at a dotted key, as nested maps: at('build.dotnet', [commands: ['x']]) is [build: [dotnet: [commands: ['x']]]].
- `commandAt()`: The command of the service that the import fills from the command block under a path, such as build.
- `stepAt()`: The Liquibase step of the service that the import fills from a block, such as build.liquibase.

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/adapter/out/jenkins/JenkinsConfigXmlSpec.groovy`

- `at()`: The text at an XPath of the configuration, read by an XML parser as Jenkins reads it.

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/adapter/out/ois/OisA2aSecretAdapterSpec.groovy`

- `adapter()`: The adapter with the transport of the test: plain HTTP to the stand-in instead of HTTPS with the certificate.

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/adapter/out/persistence/AreaPersistenceAdapterSpec.groovy`

The tables of the areas QM Metrics (QA_) and Agile COE (AGL_).

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/adapter/out/persistence/BusinessServiceCopyMigrationSpec.groovy`

- `COPY`: what the build of c9c2f47 added to 011 and 028

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/adapter/out/persistence/LiquibaseStepMigrationSpec.groovy`

- `STEP_COLUMNS`: The columns of the Liquibase steps after the build, after the unit tests and after the AppScan compile.

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/adapter/out/persistence/NexusIqPipelineMigrationSpec.groovy`

- `store()`: Stores a pipeline with its active key, as a pipeline the portal created before the rollback.
- `upgradeToCurrentSchema()`: The entities map the current schema, which only the master changelog reaches past 026.

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/application/bitbucket/PullRequestDecorationServiceSpec.groovy`

- `KnownPipelines`: Finds the pipeline by the keys and jobs it knows, and remembers what it was asked.

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/application/pipeline/PipelineServiceSpec.groovy`

- `twice()`: Two pipelines that run already in the job Teams/payhub, the second one changed by the arguments.
- `withDefaults()`: The service under a stub of the Library defaults with these values of Liquibase database changes.

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/domain/catalog/ConfigSectionsSpec.groovy`

- `STEP`: A Liquibase step of a Gradle, Android, Maven or .NET service, and the block the library reads for it.

### `backend/src/test/groovy/com/bbh/itss/coe/oneview/domain/catalog/ServiceSettingsSpec.groovy`

- `DEPLOYMENT`: The deployment keys that a Liquibase service with database changes leaves out.
- `BILLING_DB_VM`: What main (a725366) renders for billingDb(VM), keys in order.
- `billingDb()`: The Liquibase service billing-db with every setting main renders for it, deployed to a VM or to OpenShift.

### `backend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/adapter/out/persistence/MigrationSpecification.groovy`

- `updateBefore()`: Runs the changesets that are not run yet up to the first one whose ID starts with the given one, without it.
- `insert()`: Inserts a row with its timestamps, for the schema of a changeset that the entities no longer map.

### `backend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/support/ApiJson.groovy`

- `databaseService()`: The service orders-db of the library's layout (a), with the repositories left to the Library defaults.
- `databaseDefaults()`: The Library defaults of Liquibase database changes, as the regression tests save them.

### `backend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/support/FakeHttpServer.groovy`

A stand-in for a system OneView calls over HTTP, such as Jenkins, Bitbucket or OIS. A test says what it answers, and reads back the requests it received. What no answer was given for is answered with 404.

- `getHost()`: The host and port, as an address without a scheme names them.
- `on()`: Answers the requests of the method whose path, with its query, matches the pattern. The answer is a map of status, body, contentType and headers, or a closure that makes one from the request; the answer given last wins.

### `backend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/support/Fixtures.groovy`

- `databaseSettings()`: The Liquibase service orders-db of the library's layout (a), with database changes, no Liquibase commands of its own and the repositories left to the defaults.
- `databaseDefaults()`: The Library defaults of Liquibase database changes, as the regression tests save them.
- `liquibaseStep()`: A Liquibase step with every part the library reads, such as the one of a Maven build: commands, flags, folder, variables, label and returned output, and no Maven home, which the liquibase command does not read.

### `backend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/support/LibraryConfig.groovy`

A rendered config as the DSOEnhanced library reads it.

- `projectsAsRun()`: The settings each project runs with: the defaults section deep-merged with the project's own values over it.

### `backend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/support/OneViewSpecification.groovy`

- `saveDatabaseDefaults()`: Saves the Library defaults of Liquibase database changes; an empty map clears them.

## Frontend

### `frontend/src/app/agile/agile-models.ts`

- `AgileModel`: The levels, the categories with their questions, the respondent roles, the agreements, the pillars, the ways of working, the statuses, the roles and the permissions with their labels.
- `AgileApplication`: A product (an application of the catalog) and how its team takes part in Agile COE. `version` is null while the team was never set up.

### `frontend/src/app/core/api.ts`

- `listForDepartment()`: The pipelines of one business service, or of every one without it.
- `pullRequestDecorations()`: The decorations of pull requests the pipeline library reported for the pipeline, the newest first.
- `activity()`: The DORA activity of every pipeline, or of those of one business service or application.
- `overview()`: The maturity of BBH, or of one business service or application.
- `PipelineSetupApi`: What Self-service does outside OneView: it reads the sources of a repository in Bitbucket, which changes nothing, and creates the Jenkins job of a pipeline.
- `ready()`: Whether OneView can read Bitbucket by itself; null when that cannot be told.
- `ready()`: Whether OneView can create Jenkins jobs by itself; null when that cannot be told.

### `frontend/src/app/core/current-user.ts`

- `CurrentUser`: The signed-in user; undefined while loading or when the portal cannot tell.

### `frontend/src/app/core/models.ts`

- `scripted`: Build tools for which the library runs whole command lines for the build and the unit tests, and the SonarScanner for the analysis: npm (Angular, Node.js), pip (Python) and iOS.
- `dotnetTool`: Build tools the library builds as a .NET service, with the same .NET blocks (build.dotnet and the others): C# / .NET, whose mode it detects, and MSBuild, which it always builds with NuGet.exe and MSBuild.exe.
- `autoCommands`: Build tools whose commands the library picks itself when the service gives none.
- `mavenUpload`: Build tools whose files Maven goals upload to Nexus: Maven, and the package of an npm or pip service.
- `releases`: Build tools whose files stage 12 releases with delivery.release; a .NET service pushes to NuGet instead.
- `needsJdk`: Build tools that need a JDK on the agent.
- `CommandPath`: The four places of a service that hold a command of its build tool, by the start of their keys.
- `commandParts()`: The parts of a command the library reads for the build tool, or null when it reads them all. For npm, pip and iOS the build and the unit tests are one command line, the SonarScanner takes flags only and the AppScan scan needs no compile command; the build of an npm service is its Node.js build.
- `databaseTool`: Build tools that can change a database: Liquibase with a changelog, or SQL and PL/SQL files without one.
- `liquibaseStep`: Build tools after whose build and unit tests the library runs a Liquibase step of the service (build.liquibase, tests.unitTests.liquibase): Gradle, Android and Maven, and C# / .NET and MSBuild.
- `liquibaseCompileStep`: Build tools after whose AppScan compile the library runs a Liquibase step (asoc.liquibase, else build.liquibase): the Gradle and Maven compile on a Linux or macOS agent, which compiles an Android service with Gradle, as its build. The .NET compile runs none, and npm, pip, iOS and Flutter have no compile step.
- `scannerVersion`: Build tools whose SonarScanner version (tools.sonar.sonarScannerVersion) the library reads: every tool but C# / .NET and MSBuild, which the library analyses with the SonarScanner for .NET.
- `ResolvedParameter`: A setting the auto-discovery or the library filled in, with the value and why.
- `deployTarget`: Where the sources show the service runs; null when they do not tell.
- `NexusDeliverySettings`: The Nexus delivery of a service beyond its upload command: the files of the upload (delivery.push; Maven goals upload the package of an npm or pip service), the Maven coordinates and repository of a Gradle upload, the download of the Extended pipeline (delivery.pull), the release of stage 12 (delivery.release) and the NuGet feeds of a .NET service (delivery.nuget). Each artifact is a line of a glob, for the download a file name, optionally followed by its classifier. A release value left empty, and the release switch left unset (null), come from the Library defaults.
- `changesDatabase()`: Whether Liquibase deploys the changes of a service to its databases: a Liquibase service with a changelog, or a service of SQL and PL/SQL files, whose changelog the library writes.
- `apolloId`: The unique ID of the application in Apollo; no two products carry the same one.
- `AutoResolvedSetting`: A setting the library auto-resolved for one service of a run.
- `DecorationKind`: The pull request a decoration was posted on: of the analysed branch, the static security one or the DAST one.
- `DecorationFinding`: A finding the pipeline library posted on a pull request.
- `PullRequestDecoration`: A decoration of a pull request that the pipeline library reported after it commented on the pull request or opened it: what it posted and the findings of the decoration. `findings` holds the first ones sent, `findingsTotal` counts them all. A kind the portal does not know reads as `null`. It never holds a pipeline key.
- `departmentId`: The business service the action was on, when it was on one; older entries have only its name.
- `productId`: The application (product) the action was on, when it was on one.
- `JenkinsfileFacts`: What a Jenkinsfile says about its pipeline, as far as its text shows it.
- `SourceInspection`: What OneView detected in the sources of a repository, without changing anything.
- `branch`: The branch that was read: the one asked for, else the default branch of the repository.
- `pipelineIds`: The pipelines the job builds: the one it was created for and those that share the job with it.
- `GenericUserAccount`: The generic user OneView acts as in another system. The OIS API key is never sent back.
- `GenericUserAccountRequest`: What is sent to save a generic user: no OIS API key keeps the stored one.
- `BitbucketAutomation`: The generic user with which OneView reads the repositories in Bitbucket.
- `JenkinsAutomation`: The generic user with which OneView creates Jenkins jobs, and what every such job gets.

### `frontend/src/app/core/sections.ts`

- `SECTIONS`: The sections of the DevSecOps area.
- `TOOLS`: The pages of every area, below the areas in the side menu.

### `frontend/src/app/documentation.spec.ts`

- `GUIDE`: The user guide, read from the frontend folder the unit tests run in.
- `undocumented`: The codes the guide does not name as inline code, such as `build.node.enabled`.
- `everyField()`: A service that shows every field of its build tool and deployment target, and of its database changes.
- `serviceCodes()`: The codes of every section of the service form, Advanced settings and both regions included.

### `frontend/src/app/history/action-history.ts`

- `actionInScope()`: Whether an action was on the chosen application, or on an application or the chosen business service itself. Entries from before the history kept the business service by its ID are matched by its name.
- `all`: The actions on what is chosen: an application, a business service or the whole of BBH.
- `ACTION_OPTIONS`, `RESOURCE_OPTIONS`: The labels of every action type and resource type that a controller records, plus the former `RECORD_AGILE_ASSESSMENT`, `DELETE_AGILE_ASSESSMENT` and `INITIALIZE_PORTAL` (changeset 028) that stay in the history. `action-history.spec.ts` reads `backend/src/main/java` and fails when the backend records a type without a label: the first argument of `ActionRecord.of`, `record` or `productRecord` gives the action, the second, as a literal or a `static final String` constant of the same file, the resource.

### `frontend/src/app/landing/landing-page.ts`

- `AreaFigure`: One figure on the card of an area: a value and what it counts.
- `devSecOpsFigures()`: The pipelines of the products shown, and how their latest runs ended.
- `qualityFigures()`: The card of QM Metrics: how many applications take part, their automation coverage and open defects, and those not set up; one application shows its quality status, or that it does not take part.
- `agileFigures()`: The card of Agile COE: how many products take part, their average maturity and the assessments completed, in progress and overdue; one product shows the state of its assessment and its maturity.
- `figures`: The figures of every area for what is chosen above: BBH, a business service or an application.

### `frontend/src/app/monitoring/metrics-banner.ts`

- `influxProblem`: A missing or silent InfluxDB already explains every failed reading, so it is said once.

### `frontend/src/app/monitoring/monitoring-overview.ts`

- `scoped`: The products of the chosen business service or application, or every product.
- `gateSteps()`: The steps of the release gate of a pipeline built with devSecOpsStepApi that a pipeline of the type has, the same lists as `PipelineType.gateSteps()` of the backend.
- `optionalSteps`: The steps of its type that a Jenkinsfile built with devSecOpsStepApi may leave out; missing in a pipeline read from an older portal, which leaves out none.

### `frontend/src/app/pipelines/pipeline-page.ts`

- `together`: The pipelines that share one Jenkinsfile with this one, because they run in one job for one repository.
- `renewalHelp`: Which Jenkinsfile the new key of an invalidated pipeline goes into.

### `frontend/src/app/pipelines/pull-request-decorations.ts`

- `decorationKindLabel()`: The pull request a decoration was posted on; a kind the portal does not know is just a pull request.
- `pullRequestLabel()`: The pull request by its title, or by its number when the library sent no title.
- `mergeBranches()`: The branch the pull request merges, and the branch it merges into.
- `commentsAdded()`: The comments the library posted under a line of a changed file and on the pull request itself.
- `findingsPerTool()`: How many findings the decoration was posted for, per tool; the portal keeps the first ones of a long list.
- `findingPlace()`: The file and line of a finding, as the comment under that line names them.
- `buildLabel()`: The build of the run, or a dash when Jenkins gave it no number.

### `frontend/src/app/products/config-import.spec.ts`

- `upload`: The File of jsdom cannot read its content.

### `frontend/src/app/products/config-import.ts`

- `importedServiceForm()`: The new service form an import fills, named as typed or, when nothing is typed, as in the file.
- `prefillAgents()`: Fills the Jenkins agents with the labels of the imported pipeline while the user has not changed them.
- `ServiceChoices`: What the picker of a file with several services offers: its services, and whether all of them may be imported at once.
- `skippedNotes`: The note that names the chosen files an import did not read.
- `many`: Whether a file with several services may be imported whole. The picker then offers "All N services" before the single ones, and `imported` fires once for each chosen service, in the order of the file.
- `choose()`: The services to import: the only one of a file, or the answer of the picker; nothing when the picker is closed without a choice.

### `frontend/src/app/products/golden-fix-fields.ts`

- `shown()`: A value as a hint shows it: lists, also one per line, joined by commas and flags as yes or no.
- `explain()`: On a service, the hint also tells whether the field still holds the Library default.

### `frontend/src/app/products/jenkinsfile.ts`

- `GOLDEN_FIX_TYPES`: The pipeline types whose Nexus IQ stage runs GoldenFix.
- `jenkinsfile()`: The Jenkinsfile of the pipelines: with their keys or, without a key, with their services and the Jenkins agents of the first one.
- `byRepository()`: Groups the items, in their order, whose active pipelines of one type share a Bitbucket repository, their Jenkins agents and their Jenkins job: one Jenkinsfile with all their keys runs them in that job, on the agents of the first key. Every other item is a group of its own. Not keyed, for a Jenkinsfile without a key, the pipelines join whatever the state of their key.
- `jobKey()`: What the pipelines of one shared Jenkinsfile have in common, or '' when a pipeline can share none.
- `repositoryKey()`: A repository URL as it names one repository, whatever its case, .git ending or trailing slash.
- `buildBefore()`: The Gradle or Maven service of the same repository that a Liquibase service comes after, or null: its database changes must come first.
- `agents()`: The Jenkins agents of a pipeline, in a stable order.
- `repositoryGroup()`: The pipelines that share one Jenkinsfile with the given one, in their order; only itself when none does.
- `sharingWith()`: The other active pipelines that share one Jenkinsfile with the given one, its key active or not.
- `sharedRunsNote()`: Where Pipeline Monitoring shows the runs of a Jenkins job that several services share.
- `sharedJobReason()`: Why the services of one Jenkinsfile share one Jenkins job, or '' for pipelines without GoldenFix.

### `frontend/src/app/products/library-defaults.ts`

- `applyLibraryDefaults()`: Fills the empty controls of a new service with the Library defaults and remembers them.
- `isUntouchedDefault()`: Whether the control still holds the Library default it was prefilled with, which is sent as null.
- `withoutUntouchedDefaults()`: The form value with every prefilled default the user left unchanged taken out again.

### `frontend/src/app/products/missing-fields.ts`

- `MissingField`: A field of a service that needs input, named by its label or, without one, by its section.
- `MissingFields`: The fields that need input, each a link that opens its section and puts the cursor in it.

### `frontend/src/app/products/openshift-target-fields.ts`

- `openShiftFields`: Every field of the target of a region.

### `frontend/src/app/products/pipeline-dialog.ts`

- `ofType()`: The chosen steps that the pipeline type has, in its order: the dialog drops the others before it saves.
- `PipelineDialog`: The settings of a stored pipeline: its Jenkins agents, its Jenkins jobs, its description and the steps a pipeline built with devSecOpsStepApi may leave out. It adds no pipeline, which Self-service does, so the type is shown and cannot be changed.

### `frontend/src/app/products/product-detail.ts`

- `sharedRepositories`: The pipelines of one type that services sharing a repository run in one Jenkins job.
- `deploys()`: Whether the service deploys to a target: Liquibase deploys the changes of a service with database changes.
- `jenkinsfileGroup()`: The pipelines that share one Jenkinsfile with this one because their services share a repository.
- `keylessGroup()`: The pipelines that share one Jenkinsfile without a key with this one, their keys active or not.

### `frontend/src/app/products/product-editor.ts`

- `autofill`: Whether OneView reads Bitbucket by itself, so that a service can be filled from its sources.
- `orderNote()`: The note of a Liquibase service that comes after the Gradle or Maven service of its repository.
- `withPipelines()`: Adds the rules of the pipeline types a stored service has.
- `ProductEditor`: Adds a product with its details alone, and edits a product and the services it has: their settings, their order and their removal. A new service and a pipeline are added in Self-service, which the editor links with the product chosen.

### `frontend/src/app/products/product-form-model.spec.ts`

- `withSteps()`: A Maven service with a Liquibase step after its build, its unit tests and its AppScan compile.

### `frontend/src/app/products/product-form-model.ts`

- `relativePath()`: A path relative to the repository root as the portal keeps it, without its '.' and empty folders, so './web/' is 'web' and '.' is null, the root itself. A path that starts at '/' is kept as it is for validation to refuse.
- `relativeFolder`: A folder of the repository, judged as the portal keeps it, so the form refuses what the server refuses.
- `LIQUIBASE_STEP_SKIPPED`: Why a Liquibase step with values but neither commands nor flags is refused: the library would skip it.
- `DELIVERY_ARTIFACT`: A glob of the workspace, or a file name to download, optionally followed by its classifier.
- `deliveryUrl`: A Nexus address that the library passes to Maven or Gradle in quotes.
- `nugetSource`: What dotnet nuget push --source takes, in quotes: a feed address, a folder or a source of NuGet.Config.
- `RELEASE_KEYS`: The controls of the release of stage 12 (delivery.release) and of the NuGet feeds of a .NET service.
- `snapshotRepository()`: The snapshot repository of the upload: that of a Gradle upload, the -Durl flag of a Maven upload.
- `NO_NEXUS_DELIVERY`: The Nexus delivery of a service that does not deliver to Nexus from virtual machines.
- `toFlagsOnly()`: The flags and environment variables of a command, the only parts a Gradle step of the Nexus delivery takes.
- `toNexusDelivery()`: The Nexus delivery of the service as the request sends it: the upload, the download and the release on virtual machines, for the build tools that have them, and the NuGet feeds of a .NET service on every deploy target.
- `withDatabaseRules()`: Adds the rules the pipelines of the types set for a Liquibase service with database changes: what delivering its package to Nexus needs, unless the Library defaults give it, and, once they are known, the databases they allow. The rules apply only while the controls are enabled, that is once the changelog file is set and with the delivery ticked.
- `notHeldBySonarFolder()`: Why the SonarQube directory of a service with database changes is refused: it leaves out the package folder, the folder of the test packages or both, each named from the repository root; null for a folder it holds.
- `packageRepositories`: The Nexus repositories of a database package, of a service or of the Library defaults.
- `createDatabaseForm()`: The database changes of a Liquibase service, used once its changelog file is set; an untouched box keeps the library default.
- `createDatabaseTargetForm()`: A database the pipelines deploy the changes to; its user and password stay in Jenkins.
- `addProblem()`: Adds a rule to the target that fails with the message problem() gives, checked again whenever a source changes.
- `addRule()`: Adds a rule to the target that fails while broken() holds, checked again whenever a source changes.
- `joinFolders`: The folders joined as the library joins them, relative to the repository root; null for the root itself.
- `packageFolder()`: The first folder of the changelog path, which the package holds; null for a changelog without a folder.
- `holds`: Whether the folder, null for the repository root, is the path or a folder above it.
- `requireDatabaseRules()`: The rules of the database changes that read more than one field.
- `isFolder`: Whether the value is "." or a relative path inside the repository without "..".
- `dropForeignCommands()`: Empties the unit test command when the build tool changes between a tool of tasks or goals and one of whole command lines (npm, pip, iOS): Gradle tasks are no command line, and a command line is no list of tasks. The library then runs its default for the new tool.
- `followName()`: Lets a new service follow its name and its product code through the service template: it fills an empty repository URL, Bitbucket credentials ID, application name or Nexus IQ application with its scan pattern, and replaces every value that still holds what the previous name gave, such as the image repositories of a copy of the service named copiedFrom. An imported service counts as named already and offered its Nexus IQ application, so it keeps what its file gives until its name is changed. Without credentials, the name never fills or replaces the Bitbucket credentials ID. Without fillsRepository, it leaves an empty repository URL empty and only replaces one that still holds what the previous name gave, so a service without a repository does not come to need a Bitbucket credentials ID.
- `rename()`: Renames the values the name gives and fills those of the filled paths that are empty; a Nexus IQ application is offered once, so one the user removed stays away.
- `liquibaseSteps()`: The Liquibase steps of the service: after its build (build.liquibase), after its unit tests (tests.unitTests.liquibase) and after the compile of its AppScan scan (asoc.liquibase).
- `requireLiquibaseStep()`: Refuses a Liquibase step that holds a value but neither commands nor flags: the library runs a step only when it has one of them (LiquibaseBuildRunner.hasLiquibaseStep), so the rest would be dropped without a word.
- `syncApplicability()`: Enables the controls that apply to the build tool and the deployment target. Enabling a control enables its disabled group again, so each group is set before the children that have rules of their own.
- `syncDatabase()`: Enables the changelog file of a Liquibase service, and the rest of its database block and its databases only once the changelog file is set.
- `formChangesDatabase()`: Whether the form is a Liquibase service with database changes: its changelog file is set.
- `commandsByPath()`: The commands of the build tool with the start of their keys, which tells the parts the library reads.
- `toToolCommandOf()`: The command as the request sends it: for npm, pip and iOS only the parts the library reads.
- `liquibaseStepOf()`: A Liquibase step as the request sends it: empty for a build tool after which the library runs none, and without a Maven home, which the liquibase command does not read.
- `notWith()`: Refuses a value next to one in the other control; with a switch, only while that switch is on. A Library default the user left as prefilled is no value of the service: it is sent as null.
- `apolloIdControl`: The control of the Apollo ID of a product: optional, at most 100 characters, without spaces.
- `copiedService()`: The settings of a service without what identifies it: its name, projects, scan name and deployment name.
- `liveValues()`: The values of the enabled controls that pass their rules, as the request sends them: a hidden value is not sent.
- `toNodeBuild()`: The Node.js build as the form value holds it, without what fails its rules while hidden.
- `keyedTargets()`: The targets that hold a value, by their keys.

### `frontend/src/app/products/product-list.ts`

- `groups`: The business services with their products, only the chosen business service or application if any.

### `frontend/src/app/products/service-fields.spec.ts`

- `autofill`: Whether the generic user of Bitbucket is set up, as the page that shows the fields tells them.
- `reads`: What was asked of Bitbucket: the repository and the branch of every read.
- `renderReading()`: Renders the stored service with a Bitbucket whose sources answer every read with the answer.
- `renderScanning()`: Renders the stored service with a repository whose sources show the stack.
- `scanRepository()`: Reads the sources with the button of the Bitbucket section.
- `toolCommands`: The tasks of the build command and of the unit test command.
- `dotnetScan`: What a repository scan finds for .NET code: C# / .NET, which it cannot tell from MSBuild.
- `liquibase`: A Liquibase service as main has it: no changelog file, so no database changes.
- `everyField`: A database service that shows every field: utPLSQL, the reset and all three databases.
- `deployedDatabaseService`: A database service on a VM with an UrbanCode Deploy application, an SSH target and its own commands.

### `frontend/src/app/products/service-fields.ts`

- `KNOWN_TOOLS`: The build tools of the portal: a repository scan may also find one it has none for, such as PIP, or none.
- `MSBUILD_HELP`: What the build tool MSBuild renders and how it differs from C# / .NET.
- `DATABASE_NOTES`: The notes of the sections that read differently for a Liquibase service with database changes.
- `autofill`: Whether OneView can read the sources of the repository to fill the form: true once the generic user of Bitbucket is set up under Admin, false without one, null while that is not known.
- `sourcesInspected`: What OneView read from the sources, after it filled the form from them.
- `changesDatabase()`: Whether Liquibase deploys the changes of the service to its databases: its changelog file is set.
- `uploads()`: Whether the service uploads a snapshot to Nexus from virtual machines, which stage 12 then releases: Maven, Gradle, npm and pip.
- `uploadTool()`: The build tool of the upload command: Maven goals upload the package of an npm or pip service too.
- `dotnet()`: Whether the library builds the service as a .NET service: C# / .NET or MSBuild, with the same .NET blocks.
- `scripted()`: Whether the library runs whole command lines for the build tool: npm, pip and iOS.
- `npm()`: Whether the build of the service is its Node.js build: the build tool npm.
- `liquibaseStep()`: Whether the library runs a Liquibase step after the build and after the unit tests of the service: Gradle, Android, Maven, C# / .NET and MSBuild.
- `liquibaseCompileStep()`: Whether the library runs a Liquibase step after the AppScan compile of the service: Gradle, Android and Maven.
- `sonarOptionsSummary()`: Names the SonarScanner version wherever the panel holds it, and no command options for Flutter, which has none.
- `databaseFields()`: The changelog file, and the rest of the database block once it is set. A service of SQL and PL/SQL files has no changelog file: the library writes it, so the block is shown at once.
- `repositoryFields()`: The repositories of the package, each a main field while the Library defaults have no value for it.
- `uploadPath()`: The upload command of the service: delivery.push.maven with the files to upload, else, for a Maven service, delivery.maven. The package of an npm or pip service is uploaded with delivery.push.maven only.
- `releaseFields()`: The release of stage 12: the switch, the repository and the login of the upload, over the Library defaults.
- `nugetFields()`: The NuGet feeds of a .NET service, delivery.nuget, on virtual machines and on OpenShift.
- `goldenFixField`: The switch of GoldenFix as a field, for its label where the form names its fields.
- `readSources()`: Reads the sources of the repository as the generic user of Bitbucket and fills the form from what they show. The target branch is read when one is set, else the default branch of the repository.
- `goldenFixDefault`: The library default of goldenFix.enabled, null while the Library defaults are not known.
- `runsGoldenFix`: Whether GoldenFix runs for the service: its own setting, else the library default, which is on.
- `runGoldenFix()`: Ticks or unticks GoldenFix for the service. A choice that equals the library default is not stored: the service then follows the default, so that no setting only repeats it.
- `applyDiscoveredStack()`: Fills the form from the scanned repository. A service with database changes keeps its build tool, its commands and its hidden deployment settings, since the scan takes the build tool from the repository root. A service that builds with MSBuild keeps it when the scan finds C# / .NET, which the scan cannot tell from it. Returns the note for the success message when such a service keeps Liquibase although the scan found another build tool, or an MSBuild service keeps MSBuild although the scan found C# / .NET, otherwise null.
- `shows()`: Whether the pipeline being set up shows the section. The sources fill only the sections on show: a value set behind a hidden section could ask for fields nobody can see.

### `frontend/src/app/products/test-jobs-fields.ts`

- `required()`: Whether the stage runs its jobs; a service with database changes writes no required: false.

### `frontend/src/app/products/tool-command-fields.ts`

- `scriptedFields()`: The fields of a command of npm, pip or iOS: one command line for the build and the unit tests, and the flags of the SonarScanner. The parts the library does not read for these tools are left out.
- `StepPath`: The three places of a Liquibase step of a Gradle, Android, Maven or .NET service, by the start of their keys.
- `STEP_NAMES`: The name the library gives a Liquibase step without a label of its own, followed by its commands.
- `liquibaseStepFields()`: The fields of the Liquibase step that the library runs after the build, after the unit tests or after the AppScan compile of a Gradle, Android, Maven or .NET service: the liquibase command with its flags and commands, under build.liquibase, tests.unitTests.liquibase or asoc.liquibase. The step runs no Maven, so it has no Maven home, and its labels name Liquibase, so that they differ from those of the command of the build tool next to them.
- `commandFields()`: The fields of a Gradle or Maven command whose devsecops_config.yaml keys start with path.
- `dotnetRun`: The library runs the unit tests of every C# / .NET service, also of one that writes no value under tests.unitTests: it sets the runner of the build mode itself.
- `dotnetFlagsHelp`: The library adds the flags of a .NET step to its automatic commands only, never to given .NET commands.
- `step`: Whether the group is the Liquibase step after the command of the path, rather than that command.

### `frontend/src/app/qa/qa-admin.ts`

- `QaAdmin`: Admin, QM Metrics, Applications and targets: the targets of BBH and how every application takes part.
- `reloaded`: The list shows what someone else saved even when the window is then closed unsaved.
- `show()`: Shows an application in the list as the portal has it now.
- `columns`: Every column wraps its text in a fixed width instead of taking the width of its content, so that the ten columns fit the page in a window of 1440 pixels; a column sized to its content gets the content plus the padding of the cell and 20 pixels of autosize padding. The departments of `agile/agile-executive.ts`, the products of `agile/agile-department.ts` and the teams of `agile/agile-admin-teams.ts` are sized the same way; the teams show the coach e-mail under the agile coach for the same reason. The column *Business service* wraps its header as well, since its fixed width is narrower than the header.


### `frontend/src/app/qa/qa-chart.ts`

- `QaChartView`: One chart of QM Metrics with its data as a table for screen readers. The table sits in a `div` of the class `visually-hidden`, not on the table itself: a table keeps its own height under that class, so a long hidden table made the page scroll on below its footer. The charts of Agile COE (`agile-chart.ts`, `metrics-chart.ts`) and the radar of `shared/radar-chart.ts` hide their tables the same way.

### `frontend/src/app/qa/qa-charts.ts`

- `BAR_VALUE_TICK_PIXELS`: The room, in pixels, between two values on the value axis of a bar chart, so that the labels of the narrow axis under the bars are shown whole instead of cut with an ellipsis.

### `frontend/src/app/qa/qa-models.ts`

- `QualityTargets`: The quality targets of QM Metrics; on an application a target left out is the one of BBH.
- `QualityDefaults`: `version` is null while the BBH targets were never saved; it is the same version as that of the Grafana panels.
- `QualityApplication`: An application (a product of the catalog) and how it takes part in QM Metrics: `targets` are those it sets for itself, `effectiveTargets` its own and the BBH ones where it sets none, and `version` is null while it was never set up.
### `frontend/src/app/qa/quality-application-dialog.ts`

- `bbhTargets`: The targets of BBH, which apply where the application sets none.
- `reloaded`: Told what someone else saved, once the window has loaded it after a conflict.
- `version`: The version a save must find: the one read on opening, or after someone else's change.
- `reload()`: Shows what someone else saved meanwhile, so the change is made again on top of it.
- `valuesOf()`: The values of the form for an application as the portal has it.
- `enabled`: A new application is set up to take part; saving it unticked keeps it out.
- `styles`: The body is 720 pixels wide, so that the three targets, with the long label "Open critical defects (at most)", stand side by side on one line.

### `frontend/src/app/qa/quality-texts.ts`

- `MAX_CRITICAL_DEFECTS`: The most open critical defects a target may allow, as the portal accepts it.
- `input`: The label of the field that sets the target.
- `help`: What the target asks for.
- `text`: The target in words, for example "at least 80%".
- `targetText()`: One target in words, or that it is not set.
- `ownTargetsSummary()`: The targets an application sets for itself, in words, or that it follows BBH.
- `participation()`: Whether an application takes part in QM Metrics, in words.

### `frontend/src/app/samm/samm-overview.spec.ts`

- `openAt()`: Opens the page at the address given, as a link to it does.

### `frontend/src/app/samm/samm-overview.ts`

- `scopeName`: The application, business service or BBH whose maturity is shown, by name.
- `averageNote`: What the scores of the business functions are the mean of, in the words of the scope.
- `linkedPipelineId`: The pipeline whose scorecard a link such as /samm?pipelineId=12 opens, until it is opened once.
- Before `this.linkedPipelineId = null;`: Opened once: closing it, or choosing another business service, does not open it again.
- Before `this.api.application(id).subscribe({`: The pipeline is outside the business service or application chosen: its scorecard is read alone.
- `showDepartment()`: Shows the applications of one business service, which every page then follows.

### `frontend/src/app/self-service/jenkins-job-creator.spec.ts`

- `jobs`: Every job with its name and path, then how far its creation is.

### `frontend/src/app/self-service/jenkins-job-creator.ts`

- `JobState`: How far the creation of one job is: its job once created, the reason once it failed.
- `JenkinsJobCreator`: The Jenkins jobs of the pipelines Self-service just saved: OneView creates them as its generic user, or the user asks the Jenkins administrator for them. OneView creates new jobs only and offers it only once an administrator set up the Jenkins automation.
- `pipeline`: The type of the pipelines that were saved.
- `shared`: Whether services share a Jenkins job.
- `ready`: Whether an administrator set up the Jenkins automation; null while that is not known.
- `jenkinsUrl`: The Jenkins of the Library defaults, which the address starts with.
- `credentialsId`: The Bitbucket credential of the service template, which the credential starts with.
- `pending`: The jobs OneView can create and has not created.
- `create()`: Creates the jobs that are not created yet, one after another, and keeps the answer for each.

### `frontend/src/app/self-service/self-service-model.ts`

- `nodeDirectory`: The folder of the Node.js build that runs first, '' for the repository root; null without one.
- `changesDatabase`: Whether Liquibase deploys the changes of the service to its databases: its changelog file is set.
- `sharedJobs()`: The stored services whose active pipelines of the type already share one Jenkins job, keyed by their repository and agents. The new pipelines of that repository and agents join the job; when two such jobs exist, the first one counts, as on the server.
- `runsIn`: A repository with the Jenkins agents of a pipeline, in a stable order.
- `reviewEntries()`: What saving does to each service. The pipelines that one save starts for a repository share one Jenkinsfile and one Jenkins job, the job that two or more pipelines of the type already share for that repository and the agents of the save, if there is one. Any other service that has the pipeline already keeps the ones it has. The server gives the new pipelines a Jenkins job only from the service template, so without templateJob each of them gets a Jenkinsfile of its own.
- `JenkinsJob`: One Jenkinsfile and one Jenkins job, shared by the services whose pipelines share a repository.
- `JobPlace`: Where a Jenkins job is: its folders, when it has any, and its own name.
- `jobPlace()`: The place of a job named by its path, such as DevSecOps/CERT/gui-full.
- `JobToCreate`: A Jenkins job of the Next steps as OneView can create it, or the reason it cannot.
- `pipelineId`: The pipeline the job is created for; the pipelines that share the job follow it.
- `blocker`: Why OneView cannot create the job, null when it can.
- `deploys()`: Whether a pipeline of the type deploys the service, so that Self-service asks whether it runs on virtual machines or on OpenShift: Security, Extended and Full.
- `runsTests()`: Whether a pipeline of the type runs the tests after a deployment and deploys to the test regions: Extended and Full. The Next steps then say how to connect the tests and the deployment.

### `frontend/src/app/self-service/self-service.spec.ts`

- `saved()`: Adds the SAST pipeline to the product in the portal and goes to the Next steps.

### `frontend/src/app/self-service/self-service.ts`

- `databaseOnly`: The Liquibase services with database changes, for which the library runs no Nexus IQ GoldenFix pipeline.
- `autofill`: Whether OneView reads Bitbucket by itself, so that a service can be filled from its sources.
- `jenkinsAutomated`: Whether OneView creates Jenkins jobs by itself, which the Next steps then offer.
- `effect()`: A name typed before the products in the portal arrived is checked against them once they do.
- `settingsOf()`: The settings of a service: as changed in this request, or as stored.
- `product`: The product to start with, the `product` parameter of the address (`/self-service?product=<id>`), which the product page and the admin editor link.
- `preselect()`: Chooses the product of the address once, when the products and the business services have arrived: its business service, "A product in the portal" and the product itself.
- `importService()`: Opens the dialog of a service read from a file. The services of one import wait in a queue, so each gets a dialog of its own after the one before it is saved or cancelled.
- `testsAndDeploys`: Whether the chosen pipeline runs tests and deploys to the test regions (`runsTests()`).

### `frontend/src/app/self-service/service-dialog.ts`

- `autofill`: Whether OneView can read the sources of a repository to fill the service; null when not known.
- `use()`: Sets up a form; a copy's values that the source took from its name follow the name typed here instead. The name never fills the Bitbucket credentials ID: a new service starts with the one of the service template, and a copy or an import keeps the one it brings, even an empty one.
- `useAgentsOf()`: The Jenkins agents the Jenkinsfile of the repository names start the agents of the pipelines.
- `imported`: In the data of the dialog, a service read from a file on the Services step: the dialog opens with it, as after an import inside the dialog.

### `frontend/src/app/settings/automation-card.ts`

- `StoredAutomation`: The settings of an automation as OneView stores them.
- `name`: The name of the automation as its Admin page shows it, for example "Jenkins automation".
- `purpose`: What OneView does by itself with the automation, for example "create Jenkins jobs".
- `shown()`: What the form shows for the stored settings.
- `request()`: What is saved: the form at the version the page read.
- `saved()`: Called after a save, for what the new settings make stale.
- `AutomationEditor`: Loads the settings of an automation into its form and saves them. A save that meets a newer version saves nothing and says so. Create it in an injection context.
- `value()`: The stored settings, once they are read.
- `AutomationCard`: The card of an automation on its Admin page: its name and state, what is still needed, the form with its fields and, below the form, the check of the connection. Its styles reach the fields the page puts into it, so they are not encapsulated.

### `frontend/src/app/settings/bitbucket-automation-page.ts`

- `BitbucketAutomationPage`: Admin, Bitbucket automation: the generic user with which OneView reads the sources of a repository, so that Self-service can fill the settings of a service from them.

### `frontend/src/app/settings/connection-check.ts`

- `ConnectionCheckField`: Tries a stored generic user against an address and shows the answer of OneView. The check changes nothing anywhere; it uses what is stored, so it waits for unsaved changes to be saved.
- `label`: What the address is the address of, as the label of its field, for example "Jenkins address".
- `suggested`: The address the field starts with, until the user types one.
- `ready`: Whether a generic user is stored and no change of it waits to be saved.
- `run`: Runs the check against the address.
- `clear()`: Forgets the last answer, which a change of the stored settings makes stale.

### `frontend/src/app/settings/generic-user-fields.ts`

- `genericUserControls()`: The controls of a generic user, for the form of the page that sets it up.
- `genericUserValue()`: What the controls show for a stored generic user: the OIS API key is never sent back, so it is empty.
- `genericUserRequest()`: The generic user as it is saved: an empty OIS API key is sent as none, so that the stored one stays.
- `GenericUserFields`: The fields of a generic user and of the OIS secret it signs in with. The secret itself is never entered or stored: OneView fetches it from OIS for every request.
- `oisApiKeySet`: Whether an OIS API key is stored, which the page never receives.
- `userHelp`: What the generic user is and which rights it needs in the system it signs in to.

### `frontend/src/app/settings/jenkins-automation-page.ts`

- `JenkinsAutomationPage`: Admin, Jenkins automation: the generic user with which OneView creates the Jenkins job of a pipeline, and what every job it creates gets.

### `frontend/src/app/settings/settings-form-model.ts`

- `OIS_CREDENTIAL_LINE`: A line of the credentials in OIS: a credentials ID followed by off, or by one to three of apiKey=, account= and username=. The backend also refuses a part given twice and a credentials ID with two lines.
- `createDatabaseDefaultsForm()`: The tools, allowed databases and package repositories of every Liquibase service with database changes.

### `frontend/src/app/shared/build-options.ts`

- `TOOL_HINTS`: How to tell the build tool of a service from its code.
- `DEFAULT_BUILD_TOOLS`: The build tools a new service may start with: a database service needs its own changelog or databases.

### `frontend/src/app/shared/choice-tiles.ts`

- `disabled`: A choice that is shown but cannot be made, with its note saying why.

### `frontend/src/app/shared/config-file.ts`

- `CONFIG_FILE_NAMES`: The settings file names of the DevSecOps library, in the order it looks for them in a repository.
- `CONFIG_FILE`: The name the portal gives the settings file a team commits for a Jenkinsfile without a key.
- `configFileOf()`: The file an import reads: the only one chosen or, among several, the first one named exactly as the library looks for it, with the other chosen files. Nothing when no file is chosen, or when none of several has either name.

### `frontend/src/app/shared/database-rules.spec.ts`

- `CASES`: The cases the backend specs check too, read from the frontend folder the unit tests run in.

### `frontend/src/app/shared/database-rules.ts`

- `PATH`: The value formats and rules of the database changes of a Liquibase service and of their Library defaults, as the DevSecOps library and the portal backend check them (DatabaseFormats, OracleUrl and ContextFilter).
- `matching`: Refuses a value that is set and does not match, with the message of the format.
- `parameterProblem()`: The first problem of changelog parameter lines, name=value each, or null.
- `urlProblem()`: Why a JDBC URL is refused: it holds a user or a password, or it is no Oracle thin URL the library deploys to.
- `parseOracleUrl()`: The hosts and the service of an Oracle thin URL in lower case, or null for a URL that is refused.
- `allowedBy()`: Whether every host matches an entry, "host" or "host/SERVICE" with "\*" for any run of characters.
- `selectsTest()`: Whether a Liquibase run with this context filter deploys the changesets marked context:test, by the algorithm the DevSecOps library specifies: a filter that cannot be parsed counts as selecting them.
- `split()`: Splits as Java does: a text without the separator stays whole, otherwise the empty parts at the end go.
- `deliveryNeeds()`: What a pipeline of the type needs while the package is delivered to Nexus.

### `frontend/src/app/shared/dotnet-tool-fields.ts`

- `TOOLS`: The ten .NET build tools with a path field: the label, the key the library reads, the file a path names on a Windows agent, an example folder and what the library runs the tool for.
- `DOTNET_TOOL_PATH_ERROR`: The message of a path that is not absolute or holds quotes, as the backend words it (InputFormats.TOOL_PATH).
- `dotnetToolFields()`: The path fields of the .NET build tools, for a service (build.dotnet, with the Library default as hint) or for the Library defaults (tools.dotnet).

### `frontend/src/app/shared/service-template.ts`

- `imageRepository()`: The image repository of a service: the template's registry, the OpenShift project and the service name.

### `frontend/src/app/testing/automations.ts`

- `answerAutomations()`: Answers what a page asks about the automations when it opens: Bitbucket is set up, so the sources can be read, and Jenkins is not, so jobs are asked of the administrator, unless told otherwise. A page that does not ask about one of them is not answered for it.

### `frontend/src/app/testing/fixtures.ts`

- `databaseService()`: The orders-db service of layout (a): a Liquibase service with database changes.
- `databaseDefaults()`: The Library defaults of Liquibase database changes, as the regression tests save them.

## Browser tests

### `frontend/src/common/admin/admin-page.ts`

- `AdminPart`: A part of the admin area: the pages that belong together under one name.
- `path`: Where the part opens: its first page.
- `adminParts()`: The parts of an admin area in the order their first page appears: the tabs of one group form a part, a tab without a group is a part of its own. An area whose tabs name no group has no parts.
- `shows()`: Whether the address is the page of the tab or a page below it.
- `AdminPage`: The frame of an admin area. An area with parts shows two levels: the parts first, then the pages of the part that is open, so a part and its pages never stand side by side in one row. A part with a single page shows no second level, and an area without parts shows its pages only.
- `pages`: The pages on show: those of the open part, or every page of an area without parts.

### `frontend/src/common/context/context-bar.ts`

- `ContextBar`: The business service and the application a person looks at, above every page that follows them. It reads what there is to choose from each time it is shown.

### `frontend/src/common/context/oneview-context.ts`

- `CONTEXT_DEPARTMENT_KEY`: The business service chosen in this browser; Self-service also preselects it for a new product.
- `CONTEXT_APPLICATION_KEY`: The application chosen in this browser.
- `ContextScope`: What OneView shows: the whole of BBH, one business service or one application of it.
- `ContextApplication`: An application is a product of the catalog.
- `scopeParams()`: The query parameters that narrow an answer of the API to a scope.
- `inScope()`: Whether something of a business service and an application is in a scope.
- `NamedApplication`: An application as a page of an area reads it, with its business service.
- `scopeNameIn()`: The name of what a scope shows, read from the applications a page has already read: an application, a business service or BBH. The fallback names a choice none of them belongs to.
- `OneViewContext`: The business service and the application a person looks at. Every page of OneView that sums up applications follows it, and this browser remembers it. Nothing chosen is the whole of BBH; a business service alone sums up all of its applications.
- `applicationsInScope`: The applications of the chosen business service, or every application.
- `scopeName`: What is shown, by name: an application, a business service or BBH.
- `choose()`: Chooses a business service, and one of its applications or all of them; nothing is the whole of BBH.
- `chooseApplication()`: Chooses one application, with its business service, or all applications of the business service.
- `includes()`: Whether something of a business service and an application is in what is chosen.
- `refresh()`: Reads the business services and applications to choose from. A choice that no longer exists is dropped, and an application that moved takes its new business service with it.
- `ensureLoaded()`: Reads what there is to choose from unless it is read or being read, for the names a page shows.

### `frontend/src/common/core/sections.ts`

- `group`: The part of the admin area the tab belongs to; the tabs of one part are shown together under it.

### `frontend/src/common/shared/form-controls.ts`

- `failureText()`: What went wrong in one line, with the problems no field of the form shows.

### `frontend/src/common/shell/app-shell.ts`

- `WITH_CONTEXT`: The route data that shows the business service and application bar above a page.
- `tools`: The pages of every area, such as the action history and the administration, below the areas.

### `frontend/src/common/ui/dialog.spec.ts`

- `LaidOutChecker`: jsdom lays nothing out, so the focus trap would find no visible element to focus.

### `frontend/src/common/ui/form-field.ts`

- `OvInput`: A form control. The first one takes the initial focus of a dialog, ahead of the help icons before it.

### `frontend/src/common/ui/grid.ts`

- `wrapHeader`: The header may take more than one line, so the column is as wide as its cells and not as its header.
- `fit()`: Sizes columns to their content and fills spare width; wider content scrolls horizontally. A column whose header may wrap is sized to its cells, so its header takes a second line instead of widening the table.
- `equals`: A template may show anything of its row, so its cell is drawn again whenever the row changes.

### `frontend/src/common/ui/help.ts`

- `fieldLabel()`: The label of the form field or check box around the icon, without its config key chips.
- `OvHelp`: An info icon whose help opens on hover or on keyboard focus, never on a click or a focus set by code, such as a dialog's first focus. Help opened by the keyboard stays until the focus leaves. The icon is named after the field it belongs to: the label input, or else the label of the surrounding form field or check box.

### `frontend/src/regressionTest/groovy/com/bbh/itss/coe/oneview/frontend/regression/AdminTabsSpec.groovy`

- `isOpen()`: The part is the open one and, when it has more than one page, so is the page.

### `frontend/src/regressionTest/groovy/com/bbh/itss/coe/oneview/frontend/regression/EditorSpecification.groovy`

- `DATABASE_DEFAULTS`: The Library defaults (Liquibase database changes) that the service forms read: the allowed databases and the repositories.
- `databaseBlock()`: The block of the test, RD or QC database under Database changes.

### `frontend/src/regressionTest/groovy/com/bbh/itss/coe/oneview/frontend/regression/ProductCatalogueSpec.groovy`

- Before `api.requests('GET', '/api/products')*.params() == [[:], [:]]`: once for the list and once for the business service and application bar above it

### `frontend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/frontend/support/DsoSpecification.groovy`

- `MENU`: The sections of the DevSecOps area, in the menu at the top while one of them is open.
- `AREAS`: The areas of OneView, in the side menu.
- `TOOLS`: The pages of every area, below the areas in the side menu.
- `contextBar()`: The business service and application chosen above the pages that follow them.

### `frontend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/frontend/support/GuiSpecification.groovy`

- `part()`: A part of an admin area, in the first row of its navigation.
- `tab()`: A page of the part of an admin area that is open, in the second row of its navigation.

### `frontend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/frontend/support/OneViewStubApi.groovy`

- `installAutomations()`: What OneView does by itself: the generic users of the Admin page, the read of the sources and the Jenkins jobs it creates.
- `installAutomation()`: A generic user of the Admin page, saved as the portal saves it: the OIS API key is kept and never sent back.
- `installQuality()`: QM Metrics: the BBH targets and the applications, saved as the portal saves them.
- `installQuality()` lists on Level 1 every business service with its LOB, also one without counted applications (zeros and No data), plus "No business service" when needed, as `QualityDashboardService` does; the summary counts only visible applications and answers 404 for an unknown business service, and a hidden application answers 404 "<name> is not shown in QM Metrics".
- `installAgile()`: Agile COE as the backend answers it, by `agile`, an `AgileStub`.
- `agile`: The stateful Agile COE stub of the GUI tests.
- `pullRequestDecorations()`: The decorations of pull requests the pipeline library reported for a pipeline, the newest first and as many as asked for, as the portal answers them: none for a pipeline without a fixture, 404 for a pipeline that does not exist.
- `sammOverview()`: The OWASP SAMM maturity of the applications in the business service or the application asked for.

### `frontend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/frontend/support/AgileStub.groovy`

- `AgileStub`: Agile COE of the GUI tests, with state: assessments per product, participants with personal tokens, reports, notifications, metrics, settings, pillars, role assignments and the permission matrix. The header `X-OneView-View-As` selects the viewer, and access, refusals (with the 403 texts of the backend), the levels, the summary, the D1 lock of results until the report request and the lifecycle follow the backend. Its fixtures (`agile-*.json` in the test fixture resources) were taken from the answers of the real application with the sample data and renamed (CertScanner holds the Sample ADX assessment); they are stub data of the browser tests, not sample data of the application, and carry `sample: false`. To refresh them, capture the answers of a running backend again and compare key structure and types. The stub does not model department wordings, the questionnaires of a person (`mine` is always empty) or the period filter (the period is echoed).
- `startedAssessment(productId, invited, responded)`: Starts an assessment of the product with the people invited and the first `responded` of them completed, for example 3 of 10 (below the threshold) or 7 of 10 (ready for review).
- `linkOf(email)`: The personal questionnaire link of an invited person.
- `current(productId)`, `assessment(id)`: The current assessment of a product, and one assessment, as the stub holds them.

### `frontend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/frontend/support/RecordedRequest.groovy`

- `headers`: The headers of the request, names in lower case, so a spec can check `x-oneview-view-as`.

### `frontend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/frontend/support/StubResponse.groovy`

- `file(contentType, fileName, text)`: A download, with `disposition` set to the `Content-Disposition` the backend sends (plain and UTF-8 file name); `GuiServer` sends it.

### `frontend/src/testFixtures/groovy/com/bbh/itss/coe/oneview/frontend/support/StubApi.groovy`

- `handle(method, path, query, body, headers)`: The headers are passed on to the recorded request; they default to none.

- Before `departments = new ...`: Plain maps: the lazily parsed ones are not safe when two requests read them at once.

## Build, continuous integration and scripts

### `ci/build.sh`

Runs the build of ITSS COE OneView for the CI build: ./gradlew build builds the jar and runs the backend and front-end unit tests, the regression, smoke and performance suites and the checks of the documentation and of ci/. Then ci/changed-files.sh fails the build when the run changed a committed file. ONEVIEW_CI_BROWSER names the Chromium or Chrome of the agent for the browser suites (frontend.browser), ONEVIEW_CI_PERFORMANCE_FACTOR widens the time limits of the performance suite (performance.factor, 2 by default); a wrong value gets a [WARN] line and is not passed on. Usage: bash ci/build.sh

### `ci/changed-files.sh`

Fails when the build changed a file that git tracks, and writes the changes to build/ci/changed-files.diff: a page, a lock file or a fixture that the build writes again must be committed on the branch, so the CI refuses it. Usage: bash ci/changed-files.sh [repository folder]   (default: this repository)

### `ci/prepare.sh`

Prepares the agent of a CI build of ITSS COE OneView: finds a JDK 21 and the Node.js and npm versions of "engines" in frontend/package.json, checks the commands the build calls, creates build/ci/venv with the newest Python 3.11 or later of the agent and the markdown version of tools/requirements-docs.txt (through PIP_INDEX_URL when it is set) for the check of the shared user guides, and writes build/ci/env.sh, which sets JAVA_HOME and puts the JDK, Node.js and that Python first on the PATH. A JDK 21 is a folder with bin/java and bin/javac of version 21. ONEVIEW_CI_JAVA_HOME and ONEVIEW_CI_NODE_HOME are tried first; a folder that does not hold the right version gets a [WARN] line and the next place is tried: JAVA_HOME, then java on the PATH, and node and npm on the PATH. A missing JDK, Node.js or npm fails this step, not the build; without a Python 3.11 or later the pages of the shared user guides are only not rendered again. Usage: bash ci/prepare.sh

### `ci/shared-files.sh`

Compares the files OneView shares with the two branches of DSOEnhanced, checked out by the CI build, and writes build/ci/junit/shared-files.xml. Usage: bash ci/shared-files.sh \<folder> [\<folder>...]

### `ci/test/ci-scenarios.sh`

Runs the scripts of the CI build of OneView against fakes, each in a copy of the files it reads: ci/prepare.sh with fake JDKs, fake Node.js and npm versions and fake Pythons, ci/build.sh with a fake Gradle wrapper, ci/changed-files.sh in a git repository, and ci/shared-files.sh against two fake branches of the library. The fake Pythons hide every Python name that ci/prepare.sh tries, so the Python of the machine is not used; PIP_NO_INDEX is set as well, so nothing is downloaded. Needs bash, git and node. Usage: bash ci/test/ci-scenarios.sh

### `examples/api/create-database-product.sh`

The Library defaults must allow the databases of both products (dev-db.bbh.com, rd-db.bbh.com and qc-db.bbh.com) and name the Nexus repositories of the database packages (Admin, Library defaults, Liquibase database changes), or OneView refuses the JDBC URLs and the Full pipelines.

A product OneView refuses (409 when its code is taken, 400 with the fields) does not stop the other one.

### `examples/api/pipeline-key.sh`

Exit status: 0 the key is printed, 1 the pipeline has no active key, 2 the service has no pipeline of the type, 3 no product has the code, 4 OneView did not answer or refused the request, 64 wrong arguments.

### `frontend/build.gradle`

- Before `inputs.file(rootProject.file('docs/documentation.md')).withP ...`: documentation.spec.ts checks that the user guide names every devsecops_config.yaml key chip of the forms
- Before `if (providers.systemProperty('frontend.browser').present) {`: an installed browser needs no download; Playwright downloads its Chromium through njproxy

### `gradle/ci.gradle`

- `checkCi`: The check of the CI build of OneView (ci/): ci/Jenkinsfile must compile as Groovy and, on Linux and macOS, ci/test/ci-scenarios.sh runs the scripts of ci/ against fakes, with its output in build/ci-check/ci-scenarios.log and at most 10 minutes. The CI build runs on Linux agents, so a Windows workstation only compiles the Jenkinsfile.

### `gradle/documentation.gradle`

- `DocumentationPage`: The subset of Markdown the guide uses: one title, numbered chapters, headings, paragraphs, nested lists, tables, fenced code, alerts (`> [!NOTE]`), inline code, bold, italic, links and images. Headings get standard URL anchors, so a link such as `#6-build-the-frontend` works on both. A link to a heading or a file that does not exist, and Markdown the page cannot show, fail the render with the line that holds it.
- `ALERTS`: Alert, its callout class and its label. The callout without a class is the amber warning.
- `CODE`: The colours of a code block, by language: the class of a token and the expression that finds it.
- `render()`: The page of the Markdown file, or a GradleException that names every problem of the file.
- `collectAnchors()`: The anchor and the chapter of every heading, made as a URL-friendly slug, so that links can be checked before use. Two headings with the same anchor fail the render: a link to the first could silently land on the wrong heading after an edit.
- `blocks()`: The HTML of the lines from `from` to `to`, the end excluded.
- `blocks()`: The HTML of `src`, whose lines are the lines `at` of the file.
- `callout()`: A quote as a callout: an alert such as `> [!WARNING]` chooses its colour and label.
- `table()`: A Markdown table; returns the index of the line after it.
- `list()`: A list and the lists inside it; returns the index of the line after it.
- `inline()`: Inline code, links, images, bold and italic, with everything else escaped.
- `replace()`: The text with each match of the pattern replaced, literally, by what the closure makes of it.
- `link()`: The target of a link, already escaped; a heading or a file it names must exist, and a link whose text is "chapter N" or "step S of chapter N" must lead to a heading of chapter N.
- `plain()`: The text of a heading without its Markdown, as used for the anchor and the page title.
- `colour()`: The code with its comments, strings, keys, keywords and values in the colours of the library's page.
- `RenderDocumentation`: Writes the page of the guide.
- `CheckDocumentation`: Fails when the page of the guide is missing, out of date or not in LF line endings.

### `tools/check-shared-files.sh`

Checks that the files the three sources share are the same: DSOEnhanced on the branch DSOEnhancedWithoutPortal, DSOEnhanced on main and ITSS COE OneView. The same file is in the three sources. It compares this repository with each folder given, and never changes a file. In the three sources: TODO.md, docs/MANAGEMENT_OVERVIEW.md, the four docs/USER_GUIDE_\* files, docs/INTEGRATION_GUIDE.md with its page and the eight diagrams of docs/diagrams, tools/integration-diagrams.py, tools/render-user-guides.sh, tools/render_doc.py, tools/requirements-docs.txt and this file. Between the two library branches: ci/ and the scripts of the tests that ci/ runs. Between main and OneView: the three database configurations of the OneView tests. With python3 and the markdown version of tools/requirements-docs.txt it also renders the user guides of this repository again and compares them with their pages. Usage: tools/check-shared-files.sh [--junit FILE] \<folder> [\<folder>...]

### `tools/integration-diagrams.py`

Writes the eight diagrams of the integration guide as SVG files into the folder given: the overview, one for each of the five pipelines and one for a pipeline of a team's own design with the portal and without it. The same file is in the three sources, and docs/diagrams holds what it writes. Usage: python3 tools/integration-diagrams.py <output folder>

- `KINDS`, `LEGEND`: The colours of a box by its kind (a required call, a call that runs when configured or allowed, a stage of the team, the release gate, a place of the artifact, who starts the pipeline, a result) and the legend under every diagram.
- `MONITOR` to `JOB`: The boxes the diagrams share: the kind, the title of the stage, the step that runs it (`devSecOpsSteps` or `devSecOpsStepApi`) and the tag under it, such as "required by the gate".
- `STATIC`, `DYNAMIC`: The two groups whose stages run one after another or at the same time, with the setting that decides it.
- `wrap()`, `wrap_call()`: Break a text, or the name of a call, into lines that fit a box, by the mean width of a character.
- `Diagram`: One diagram as a list of SVG parts: `flow()` lays rows of boxes out and joins them with arrows, `places()` and `results()` add the rows of where the artifact is and of what the pipeline leaves behind, `code()` prints a Jenkinsfile, and `render()` returns the file.
- `security()`, `sast()`, `nexusiq()`, `extended()`, `full()`, `own()`, `overview()`: One diagram each; `own(True)` is a pipeline of a team's own design with the portal, `own(False)` without it.
- `DIAGRAMS`: The file name of every diagram and the function that builds it.

### `tools/render-user-guides.sh`

Renders the two user guides and the integration guide of docs/ from their Markdown source to HTML. The Markdown files are the single source; the same three files and their pages are kept identical in both branches of the library and in ITSS COE OneView. Needs python3 with the "markdown" module (pip install markdown). Usage: tools/render-user-guides.sh [output folder]   (default: docs)

### `tools/render_doc.py`

BBH DevSecOps Documentation Renderer: Markdown to Enterprise HTML Converts user-friendly markdown documentation into a self-contained, high-quality, professional HTML documentation page with BBH styling.

- Before `toc_items = []`: Extract headings for Table of Contents
- Before `body_html = markdown.markdown(processed_md, ...`: Convert markdown to HTML body

## QM Metrics

The rules of QM Metrics (`/qa`, `/api/qa`) that no single declaration shows. What the pages do for their users is in chapter 20 of the guide.

### One version for the BBH targets and the Grafana settings

`GET /api/qa/defaults` and `GET /api/qa/grafana` answer the same `version`, because both live in the one row of `QA_SETTINGS` (check `CK_QA_SETTINGS_ONE_ROW`): the BBH targets since changeset 047, the default dashboard (`DASHBOARD_URL`) and its variable (`DASHBOARD_VARIABLE`) since changeset 060. `QualityPersistenceAdapter.saveDefaults()` and `saveGrafana()` both check the version of that row with `requireVersion()` and raise it on save. A client that saved one of the two reads the other again before it saves that one, otherwise the save is refused with 409; the conflict text of Admin, QM Metrics says that the two are stored together. The panels themselves are rows of `QA_PANEL`, one per chart, written in the same transaction as the row of `QA_SETTINGS`. `QualityGrafana.change()` keeps the mapping of every chart that a `PUT /api/qa/grafana` does not name, removes the one whose `panelId` is `null`, and refuses a chart named twice; `QualityGrafana` always holds all 14 charts of `QualityChart`, unmapped ones with `panelId` null.

### The address of a Grafana panel

`QualityGrafana.panelsOf()` takes, for every chart, the first dashboard address of: the dashboard of the panel (`QA_PANEL.DASHBOARD_URL`), the dashboard of the application (`QA_APPLICATION.DASHBOARD_URL`), the default dashboard of `QA_SETTINGS`. `QualityPanelAddress` then builds two addresses from it:

- `embed()`: the address of the frame. The path segment `/d/` becomes `/d-solo/`, so Grafana renders one panel; the query keeps the parameters of the stored address and adds or replaces `panelId`, `var-<variable>=<Apollo ID>`, `from=now-<range>`, `to=now` and `theme=light`; a fragment (`#...`) is dropped. An address without `/d/` after its host, or a chart without a panel id, gives `null`, and the page shows the placeholder of the chart.
- `dashboard()`: the address behind "Open in Grafana": the stored address with the same variable and period, so the dashboard opens on the application and period of the frame.

The variable is `QA_SETTINGS.DASHBOARD_VARIABLE`, `apollo_id` when empty (`QualityGrafana.DEFAULT_VARIABLE`); it may hold letters, digits and `_` only. The name of the variable and the Apollo ID are percent-encoded byte by byte (UTF-8), with only letters, digits and `-._~:` left as they are, so no value can add a parameter. An application without an Apollo ID gets no `var-` parameter. Every stored address passes `DashboardAddress`: `http://` or `https://`, at most 1000 characters, no blank, double quote, backslash, `$` or backtick.

### The sample figures

The only `QualityMetricsPort` is `SampleQualityMetricsAdapter` in `adapter/out/sample`, which answers the source `QualitySource.SAMPLE`; every answer of `/api/qa/dashboard...` and `/api/qa/summary` carries `source`, and the GUI shows the sample-data banner for it. The figures are computed, not stored and not random: `SampleApplication.of(productId)` picks the size, coverage, failure rate and defect backlog of an application from its product ID with a fixed mixing function (one of five shapes: steady, catching up, mature, blocked, unstable), and `history()` derives 365 days of `SampleDay` from those values and the date, with fewer runs at weekends and more manual tests in the release days of a two-week sprint. The same application therefore shows the same figures on every reload and in every test on the same day, and the figures move only with the date (`Clock` of the application). A real source of the figures replaces this adapter behind the same port (`TODO.md`, O.1); the domain, the use cases and the GUI do not change for it.

The quality status (`QualityStatus.of()`) is No data without executions; At risk when the critical defects exceed the target or the pass rate is more than 10 points below its target (`AT_RISK_MARGIN`); Needs attention when the pass rate or the automation coverage is below its target; On target otherwise. A business service and BBH show the worst status of their applications, ignoring No data. A hidden application (`VISIBLE` 0) is in no total and its Level 3 answers 404; an application that does not take part is answered with `enabled: false` and no figures.

## Agile COE

The rules of Agile COE (`/agile`, `/api/agile`) that no single declaration shows. What the pages do for their users is in chapter 21 of the guide.

### Stored stage and shown status

`AGL_MATURITY_ASSESSMENT.STAGE` stores only what a person did: `AssessmentStage` REQUESTED, IN_PROGRESS, REPORT_REQUESTED, UNDER_REVIEW, COMPLETED or CANCELLED, moved only along `AssessmentStage.next()`. The status a product shows, `AssessmentStatus`, is derived on every read by `MaturityAssessment.status(today, participation)` and never stored: Not started for no assessment or a cancelled one; Overdue for a requested or started assessment whose `DUE_ON` has passed, or a completed one whose `VALID_UNTIL` has passed; Ready for review for an assessment in progress that reached the threshold and the minimum of responses; otherwise the label of the stage. Only the current assessment of a product (its newest one that is not cancelled) is shown as Overdue; an older completed assessment stays Completed in the history. No job changes a stage when a date passes, so the status is right on any day without a scheduler.

`request()` and `start()` take a pessimistic write lock on the `AGL_APPLICATION` row of the product before they look for an open assessment, so two requests at the same time cannot open two assessments of one product.

### Results only after the questionnaire closes, and at least three responses

Results, scores, the analysis and the three drafts exist only when the stage closes the questionnaire (`AssessmentStage.closesQuestionnaire()`: REPORT_REQUESTED, UNDER_REVIEW, COMPLETED). While an assessment is IN_PROGRESS nobody sees results, whatever the participation: live results next to the list of who completed would let a reader work out the answers of one person from the change between two looks. `overallScore`, `satisfaction` and the labels of an assessment are `null` for a viewer without View results on the product.

A report can be requested only when the participation reaches the threshold of the assessment (`Participation.reached()`, the threshold copied into `THRESHOLD_PERCENT` at the start) and at least `MINIMUM_RESPONSES` = 3 people responded; Ready for review follows the same rule. Below the threshold the refusal is "At least <n>% participation is required to request a report."; with the threshold reached and fewer than three responses it is "At least 3 responses are required to request a report, so that no single person's answers can be read." The API answers `minimumResponses` next to `thresholdPercent`, so the GUI never holds the number. It is not a setting, and it is pending confirmation by the Agile COE. The preview of the report request (`GET /api/agile/assessments/{id}/report-request/preview`) carries no analysis and no scores: recipients, subject, note, participation and the names of the three documents.

When a taken-back invitation makes the threshold reached, `THRESHOLD_REACHED_AT` is set and the notification to the owner is recorded, as for a response.

### The snapshot

The report request closes the questionnaire and stores the snapshot (`AssessmentSnapshot`): `RESPONSE_COUNT`, `OVERALL_SCORE` and `SATISFACTION_SCORE` of `AGL_MATURITY_ASSESSMENT`, and the average and "I don't know" share of every category in `AGL_ASSESSMENT_CATEGORY`. The score columns are `NUMBER(9,6)`: the snapshot holds the values unrounded, the labels are derived from them, and rounding to two decimals happens only in the JSON answers and the documents. Results of an assessment with a snapshot list the categories of the snapshot, also one deactivated since, and score the questions that were scored when it was taken; the dashboards and the comparison with the previous assessment read the snapshot. The response submit (`AgileQuestionnaireService`) and the report request take a pessimistic write lock on the assessment row, so a response is either in the snapshot or refused with "This assessment no longer takes responses.". "Send the request again" sends the same package and does not take the snapshot again. The sample data of changeset 063 holds snapshots equal to what `MaturityScore` computes from its responses.

### Anonymity by construction, and its limit

The data model holds no link from an answer to a person:

- `AGL_RESPONSE` has a random ID (`RandomKeys.responseId()`, from `SecureRandom`), not a sequence, and no column for a participant, an e-mail or a time; `AGL_RESPONSE_ANSWER` and `AGL_RESPONSE_COMMENT` hang on the response only.
- `AGL_PARTICIPANT` keeps that and on which day a person completed (`COMPLETED_ON`, a `DATE`), never which response is theirs. The token of the personal link is 32 random bytes, 43 characters in Base64 URL form (`RandomKeys.token()`).
- A submit writes no Action history entry and no log line that names the person; `RequestLog` logs the route pattern, never the token.
- Comments and support texts are answered by the API and written into the documents only for a viewer with Review assessment on the product (`AssessmentReport.texts`); a workbook downloaded by anyone else has no sheet "All comments" and no answer texts in "Areas pointed by team". The package of the report request goes to the coaches and holds them. `MaturityScore` trims comments, drops empty ones and sorts them by category position, then by text with case ignored; support texts and the texts of each support topic are sorted the same way, so no order follows the respondents. The contact field of a response is stored and never answered or written anywhere.
- The text of a notification stored in `AGL_NOTIFICATION` and shown in the tab Notifications carries "[personal link, sent only to the participant]" instead of the link; only the message handed to the delivery port carries it. Copy link of a pending participant is answered only to who may manage participants.

The response and the completion of the participant are written in one transaction, so that no answer is lost and no second submit is possible. The guarantee is therefore about the data model and the API: a database administrator who can read commit times or the redo logs of Oracle can match a response to the participant completed in the same transaction. That is outside what OneView protects, and was accepted on purpose.

### Roles, scopes and permissions

`AgileAccess.of()` builds what a viewer may do from the rows of `AGL_ROLE_ASSIGNMENT` held by their e-mail address (stored and compared in lower case), plus Team member of every product they are invited to (`AGL_PARTICIPANT`), and the matrix (`PermissionMatrix`: the default of OneView, overridden cell by cell by `AGL_ROLE_PERMISSION`).

- A role holds everywhere, for one pillar, one department or one product (`RoleAssignment.covers()`); at most one of the three is set. A pillar covers the departments that `AGL_DEPARTMENT` puts in it; a role for a product does not cover its department.
- The permissions on a product are the union of the matrix rows of every role that covers it. Administrator everywhere has every permission; Configure Agile COE counts only from a role that holds everywhere (`configure()`).
- Level 1 needs View executive dashboard and counts only the departments covered by such a role; a department needs View department dashboard or View executive dashboard for it. `GET /api/agile/summary` counts only products the viewer may view, takes `averageMaturity` (and its label) only from those on which the viewer holds View results (`AgileTotals.withMaturityOf`), so that a team member never reads the score of a single product through it, and answers 403 for a `productId` or `departmentId` outside their scope. `GET /api/agile/applications` stays open, but status, coach and coach e-mail are `null` where the viewer has neither View product nor Configure Agile COE.
- A refusal is `AccessDeniedException`, answered with 403. Its text never names a product or department the viewer may not see: "You do not have access to this product." with the missing permission by its label.

The matrix and the permission labels are provisional, pending confirmation by the Agile COE.

### View as

OneView has no sign-in, so every request is the default administrator (`CurrentUserProvider`). `AgileViewer.current()` reads the header `X-OneView-View-As` only when the actual user is an administrator, and then answers with a `Viewer` of that e-mail address without administrator rights: every use case computes access, levels, actions and 403 answers as that person would get them. For anyone else the header is ignored. `AgileViewer.actual()` stays the administrator, and the Action history records every action under the actual user, also while viewing as someone. The GUI keeps the choice per browser tab (`sessionStorage`, `oneview.agile.viewAs`) in `AgileViewer` of `frontend/src/app/agile/agile-viewer.ts`, and `agileViewAsInterceptor` adds the header to the requests under `/api/agile` only; `GET /api/agile/access` answers the people of View as (`people`) only to the administrator.

### Notifications: recorded in the transaction, delivered after the commit

An action records its notifications (`AssessmentNotifier.record()`) as `RECORDED` rows of `AGL_NOTIFICATION` inside its own transaction. Delivery through `NotificationDeliveryPort` (`NotificationDeliveryAdapter`, one HTTP POST of JSON to the flow, `CONNECT_TIMEOUT` 5 seconds to connect and `READ_TIMEOUT` 10 seconds to answer) happens after that transaction has committed, outside it, and the outcome, `SENT` or `FAILED` with its reason, is stored in a transaction of its own. A failed or slow flow therefore never rolls an action back and never holds a database connection, and a notification of an action that failed is never sent. The answer of the action and the Action history say what happened: "recorded, not sent", "sent" or "failed", never "sent" for a notification that was only recorded. Without `ONEVIEW_AGILE_DELIVERY_URL` the state stays `RECORDED` with "Recorded, not sent: no delivery address is configured for Agile COE.". A `FAILED` reason is one of the fixed sentences of `NotificationDeliveryAdapter` (HTTP status, timeout, refused connection, unknown host, failed TLS) and never quotes the address or the answer of the flow. Nothing is sent again by itself, and no job sends reminders: a person sends them.

### Why OneView does not start with a malformed delivery address

`AgileDeliveryProperties` (`oneview.agile.delivery-url`, `ONEVIEW_AGILE_DELIVERY_URL`) refuses at start-up a value that is not an `http://` or `https://` address with a host. A mistyped address would otherwise show only later as `FAILED` notifications, after people had acted on the assumption that their invitations went out. The message names the setting and never the value, because the address of a Power Automate flow carries its signature (`sig=...`) as a query parameter and is a secret: it is never stored, never answered by the API and never logged. In OpenShift it comes from the optional Secret `oneview-agile` (`envFrom` with `optional: true` in `deploy/openshift/oneview/base/deployment.yaml`), not from the ConfigMap `oneview-config`; `ApplicationProfilesSpec` checks that the ConfigMap does not carry it.

### Where the rules of the review fixes live

Backend (packages under `backend/src/main/java/com/bbh/itss/coe/oneview/`):

- `domain/agile/MaturityAssessment`: `resultsVisible()` (true only when the stage closes the questionnaire), `RESULTS_HIDDEN` (the 409 text of results and drafts asked for earlier), `MINIMUM_RESPONSES`, `MINIMUM_REQUIRED`, `reportable(participation)` (threshold and minimum; Ready for review, the report request and `THRESHOLD_REACHED_AT` use it) and `status(today, participation, current)` (Overdue only for the current assessment).
- `domain/agile/NotificationMessage.storedText` and `AssessmentMessages.PERSONAL_LINK`: the text stored in `AGL_NOTIFICATION` next to the text handed to the delivery; only invitations and reminders differ.
- `domain/agile/OutgoingNotification` (a recorded notification with its message and attachments, delivered after the commit), `DeliveryOutcome` (the counts, `allSent`, the first failure and the summary of the history texts), `DeliveryReceipt.PENDING`; `application/agile/port/in/Notified<T>` (an answer with its outgoing notifications); `AgileDeliveryService.deliver()` (`@WithoutTransaction`, stores each result with `NotificationRepositoryPort.markDelivered()`; delivers one notification after the other while less than `BUDGET`, 10 seconds, has passed since it began and records the rest as `DeliveryReceipt.deferred()`, `RECORDED` with `DEFERRED`, counted by `DeliveryOutcome.deferred()` and summed up as `NOT_TRIED`; `NotificationDeliveryAdapterSpec` checks that `BUDGET` plus one delivery stays below the 30 seconds of the OpenShift route); `adapter/in/web/DeliveryResponse` (the `delivery` object and `told()`, the suffix of the history texts) and `Delivered<T>`.
- `AssessmentRepositoryPort.lockProduct()` and `lockAssessment()`, implemented with `findForUpdate()` of `AgileApplicationJpaRepository` and `AgileMaturityAssessmentJpaRepository` (`PESSIMISTIC_WRITE`); `AssessmentRecords.locked()` loads an assessment under the lock; submit, the report request, `invite()`, `removeParticipant()` and `remind()` load it so, always the assessment row first, so none of them changes an assessment whose report is being requested and two of them never lock in opposite order. `lockProduct()` needs the `AGL_APPLICATION` row of the product, which every product with an Agile profile has.
- `AssessmentRecords.reachesThreshold()`: sets `THRESHOLD_REACHED_AT` once, on a response or on a taken-back invitation; `AssessmentRecords.score()` scores an assessment with a snapshot from the categories of the snapshot (`Questionnaire.takenWith()`) and the questions answered (`MaturityScore.asked()`). `AgileReportService.requestReport()` builds the drafts of the first request and of "Send the request again" with `score()`, like `document()`, so the package and every download agree; `liveScore()` only takes the snapshot. A question that was answered and then made inactive before the snapshot is listed with its answers although the snapshot left it out of its category average: the snapshot stores no list of the questions it scored.
- `AgileAccess.opensDepartments(role)` and `AgileAccessView.dashboards`: the roles whose permissions open department dashboards, answered as `departmentDashboard` by `GET /api/agile/access`.
- `AgileNotification.MAX_RECIPIENTS`: `ReportRequest.of()` refuses copies whose stored form, joined with "; ", is longer than 2000 bytes (field `copyTo`).
- `domain/agile/MaturityCount` (products per maturity level 0 to 4, `maturityDistribution` of Level 1), `SampleProducts` (a product is sample data when its code starts with `SAMPLE-`, case ignored; `sample` of the dashboards, the summary and `product.sample`), `ProductStanding.open()` (`products[].open` of Level 2); `ProductStanding.of()` derives the status with `current` true only for the newest assessment that was not cancelled, so a past period shows a superseded one as it ended.
- `MaturityScale.percent(share)` (a share as a percent with one decimal, used by `Participation.rate()` and the controllers), `MaturityScale.QUESTION_LIMITS` and `CATEGORY_LIMITS` (also the formulas of `ProcessedDataWorkbook.levelFormula()`; `level()` compares the value rounded half up to the six stored decimals, so a mean of `double` values just below a limit, such as (0.01 + 3.59) / 2, gets the level of the limit), `MaturityAnalysis.UNCERTAIN_QUESTION`, `UNCERTAIN_PERCENT` and `uncertain(share)` (`uncertain` and `uncertainPercent` of the results).
- `AgileModelController.LevelResponse` and `AgreementResponse` are shared with `AgileQuestionnaireController`; `AgileAssessmentController.record()` and `productRecord()` with `AgileReportController` and `AgileMetricsController`.
- `AgileAssessmentService.participants()` answers `link` only while `takesResponses()` (stage In progress).
- `UK_AGL_ROLE_ASSIGNMENT` (changeset 061) on `EMAIL`, `ROLE_NAME`, `PILLAR`, `DEPARTMENT_ID`, `PRODUCT_ID`: Oracle enforces a composite unique index whenever one column is not null and treats nulls in the same columns as equal, and `EMAIL` and `ROLE_NAME` are never null, so a duplicate assignment at any scope is refused; H2 in Oracle mode behaves the same. The application check gives the friendly text; on a race the second insert gets the generic 409 of a violated constraint. E-mail addresses of participants and role assignments are stored in lower case, so a row written by hand in upper case is not found.

Frontend (under `frontend/src/`):

- `app/agile/agile-product-rules.ts`: `reportable()`, `stillNeeded()` (the threshold and the minimum together; `responsesNeeded` of the API counts only the threshold), `refusal()`, `minimumSentence()`, `RESULTS_LOCKED`, `DRAFTS_LOCKED`, `NOT_AVAILABLE` (a score `null` for the viewer), `copyReason(dashboard, assessment, participant, model)`.
- `app/agile/agile-confirm-dialog.ts`: `staleAction`, `isStale`, `RELOADED` and the data flag `reloadsOnConflict`. Only the product actions set the flag: a 409 then closes the dialog, the page shows the reason with `RELOADED` and loads again. Admin dialogs keep the 409 in their banner.
- `app/agile/agile-report-request-dialog.ts`: `copyAddresses` (Cc split on spaces, `;` and commas, every part an e-mail address), `COPY_TO_MAX` (2000), `DRAFTS_ON_REQUEST`.
- `app/agile/agile-charts.ts` `maturityDistribution()`, `app/agile/agile-totals.ts` `maturityKpis(totals, level)` (the labels of Level 1 and Level 2).
- `app/agile/metrics-rules.ts` `embeddable(address, type)`: Power BI only from `powerbi.com`, Grafana only from a host of `bbh.com` with a label that starts with `grafana`, Office files only from `sharepoint.com`; otherwise `embedUrl` is `null` and only the link is shown. The frame of `metrics-evidence.ts` is sandboxed (`allow-scripts allow-same-origin allow-forms allow-popups`). A Grafana of BBH under another host name must be added here.
- `app/agile/agile-no-access.ts`: offers a department only for a role with `departmentDashboard`, otherwise the products of that department from the context bar.
- `common/shared/grouping-dialog.ts`: `GroupingDialog<T>` (`ov-grouping-dialog`) with `GroupingDialogData`, `GroupingTexts` and `GroupingValue`, the one dialog for the LOB of a business service and the pillar of a department; `departmentDialog()` (`app/agile/agile-department-dialog.ts`) and `businessServiceDialog()` (`app/qa/quality-business-service-dialog.ts`) build its data with the words of their area.
- `common/shared/formatting.ts` `figure()` and `percentText()`, `common/core/errors.ts` `notFound()`: the single definitions; `agile-figures.ts` and `qa-figures.ts` re-export them.
- Removed: `maturityLabel`, `MATURITY_LABELS`, `MATURITY_LIMITS` (labels come only from the backend), `UNKNOWN_HIGH`, `OPEN_STATUSES`, `MaturityAnalysis` of the frontend models, and the components `AgileDepartmentDialog` and `QualityBusinessServiceDialog`.

### Office documents only in adapter/out/document

The three drafts (`ProcessedDataWorkbook`, `SummaryBrief`, `DraftReportDeck`, styled by `OfficeStyle`) are written with Apache POI (`poi-ooxml` in `gradle/libs.versions.toml`) behind `AssessmentDocumentPort` in `adapter/out/document`. `ArchitectureSpec` lets no other package depend on `org.apache.poi..` or `org.openxmlformats..`, so the use cases only hand over an `AssessmentReport` and a `DocumentKind` and receive bytes, and POI can be upgraded or replaced in one package. The documents hold aggregated data only; comments and support texts go into them only for a viewer with Review assessment.

### Tests: Spring context cache and the sample data

- `backend/src/test/resources/spring.properties` sets `spring.test.context.cache.maxSize=6`. With the entities of Agile COE mapped, the many `@DataJpaTest` contexts that Spring keeps by default no longer fit the 512 MB heap of the test JVM next to the classes `ArchitectureSpec` imports, and `:backend:test` ended in `OutOfMemoryError`. At most six cached contexts keep the live heap below about 360 MB; a spec whose context was dropped starts it again, a little slower. Raising `maxHeapSize` in `backend/build.gradle` is the other way.
- The sample data of changeset 063 carries the Liquibase context `@sample-data` (the `@` makes it mandatory): it runs only when the runtime contexts name `sample-data`. The profile `local` of `application.yml` sets `spring.liquibase.contexts` to `${ONEVIEW_LIQUIBASE_CONTEXTS:sample-data}`; the Oracle profiles set nothing, and `dbms:h2` keeps it off Oracle anyway. Every test suite that starts Spring opts out with `spring.liquibase.contexts=none` in `backend/src/testFixtures/resources/config/application-local.properties`, which is not in the boot jar, and a Liquibase update without contexts (as `liquibase.update('')` of the migration specs) skips it, so no test sees sample rows unless it asks: `SampleDataMigrationSpec` runs the changesets with the context, and `SampleDataRegressionSpec` sets `spring.liquibase.contexts=sample-data`. `ApplicationProfilesSpec` checks the default, the switch-off and that the Oracle profiles never load it.

### Local H2: the pool keeps its connections

- The profile `local` of `backend/src/main/resources/application.yml` sets `spring.datasource.hikari.max-lifetime: 0`, so Hikari never retires a connection. H2 2.4.240, the version Spring Boot manages for this project, keeps the session that created a check constraint of the form `X IN (two or more constants)` (also `X = a OR X = b`, which H2 rewrites to `IN`) inside the constraint: `org.h2.expression.condition.ConditionInConstantSet` holds a `TreeSet` whose comparator is that session. Once that session is closed, every insert or update of the table fails with 23514 "Check constraint invalid" (cause 90098 "The database has been closed") on every connection, until the database is opened again; constraints read from the catalog at open belong to the system session. `BETWEEN`, `=`, comparisons and `IN` with one constant are not affected. The Liquibase changesets run on a connection of the pool, so with the default `maxLifetime` of 30 minutes the saves of a fresh local database failed about half an hour after its first start, with 409 "The change violates a database constraint" from `ApiExceptionHandler`. Oracle is not affected and its profiles keep the default.
- `ApplicationProfilesSpec` checks the setting for the profile `local`, also with the test configuration of `testFixtures` (every Spring context of the test suites runs that profile, and a context that lives longer than 30 minutes in a long run would meet the defect), and that the Oracle profiles do not set it; `LocalDatabasePoolSpec` checks the `HikariDataSource` that Spring builds.
- The setting can go once the H2 that Spring Boot manages is 2.5.252 or later, which no longer keeps the session in the constraint. Do not upgrade H2 outside the version management of Spring Boot for it.

### Layout of the Agile COE dashboards

- Level 1 (`agile-executive.html`) and Level 2 (`agile-department.html`) put their charts in `div.charts.paired` (`agile-dashboard.scss`): two equal columns, cards as high as their content (`align-items: start`), `.wide` for a card over both columns, one column below 1100 px. Level 1: the card *Agile maturity overview* is `.wide` and holds the radar and *Maturity distribution across products* in `div.overview` (two `div.overview-part`, stacked below 1100 px); *Assessment completion trends*, the last of `charts()`, is `.wide`. Level 2: `div.stack` holds *Maturity by product* and *Assessment progress* in the left column, the radar is in the right one. The page of a product (`agile-product-overview.ts`) keeps the plain `.charts` grid.
- The tab *Maturity results* (`agile-product-results.ts`) puts the radar and the table *Categories* in `div.grid.by-category`, two fifths and three fifths of the row, one column below 1100 px; the cells of that table wrap and have 6 px of side padding, so the table fits its card without scrolling from 800 px up. `AgileSpec` (browser regression) checks that the table neither scrolls nor cuts a cell at 1440, 1120 and 800 px.

