# ITSS COE OneView - User and Administrator Guide

This guide explains BBH ITSS COE OneView to the people who use it. Product teams use it to set up the DevSecOps pipelines of their products, QA leads to follow the quality of their applications, and system owners, team members and agile coaches to run the agile maturity assessments of their products. The ITSS COE uses it to look after products, pipelines, keys, quality targets, Grafana panels, questionnaires and assessments, and the settings every pipeline shares. No DevSecOps knowledge is needed to follow the step-by-step chapters.

The guide is written in `docs/documentation.md`. The page `docs/documentation.html` is generated from it by the build (`gradle documentation`), and `gradle check` fails when the page is out of date. Developers find the build, the tests and the architecture in the [README](../README.md).

### Contents

- [1. What the portal does](#1-what-the-portal-does)
- [2. The pages of the portal](#2-the-pages-of-the-portal)
- [3. Products and services](#3-products-and-services)
- [4. Add a service in Self-service](#4-add-a-service-in-self-service)
- [5. Products and services in Admin](#5-products-and-services-in-admin)
- [6. Build the frontend with Node.js first (stage 0)](#6-build-the-frontend-with-nodejs-first-stage-0)
- [7. SQL and PL/SQL changes with Liquibase](#7-sql-and-plsql-changes-with-liquibase)
- [8. Shared version catalogs and the combined Jenkinsfile](#8-shared-version-catalogs-and-the-combined-jenkinsfile)
- [9. Pipeline types, pipeline keys, the Jenkinsfile and the Jenkins jobs](#9-pipeline-types-pipeline-keys-the-jenkinsfile-and-the-jenkins-jobs)
- [10. Import a devsecops_config.yaml and copy a service](#10-import-a-devsecops_configyaml-and-copy-a-service)
- [11. GoldenFix](#11-goldenfix)
- [12. The service template](#12-the-service-template)
- [13. Library defaults](#13-library-defaults)
- [14. Pipeline Monitoring and DORA](#14-pipeline-monitoring-and-dora)
- [15. OWASP SAMM Software Assurance Maturity Model](#15-owasp-samm-software-assurance-maturity-model)
- [16. Read sources and autofill](#16-read-sources-and-autofill)
- [17. Bitbucket Pull Request Decoration & Shift-Left Feedback](#17-bitbucket-pull-request-decoration--shift-left-feedback)
- [18. Business Services](#18-business-services)
- [19. Action history](#19-action-history)
- [20. QM Metrics](#20-qm-metrics)
- [21. Agile COE](#21-agile-coe)
- [22. Field reference: from the portal to devsecops_config.yaml](#22-field-reference-from-the-portal-to-devsecops_configyaml)
- [23. Database and environments](#23-database-and-environments)
- [24. Troubleshooting](#24-troubleshooting)
- [25. Bitbucket and Jenkins automation](#25-bitbucket-and-jenkins-automation)

## 1. What the portal does

The portal holds the DevSecOps settings of every BBH product. Jenkins runs the pipelines of the DevSecOps library DSOEnhanced. Each pipeline with a key asks the portal for its settings when it starts, so its settings never live in the repository of the service. A Jenkinsfile without a key makes the library read them from the repository instead, see [A Jenkinsfile without a key](#a-jenkinsfile-without-a-key).

The portal does five things:

1. It records the products, their services and the pipelines of each service.
2. It issues a secret pipeline key for each pipeline. The key is the only thing a Jenkinsfile with a key holds.
3. It renders the settings of a pipeline as a `devsecops_config.yaml` document when Jenkins asks for them with the key.
4. It shows how the pipelines are doing: the latest runs, the delivery performance (DORA) and the comments the library posted on pull requests and the pull requests it opened.
5. It records every change in the action history.

### Words used in this guide

| Word | Meaning |
|------|---------|
| Business Service | A group of products, for example Custody or Fund Services. The API and the database call it a department. |
| Product | An application that BBH builds and runs, for example Payments Hub. It has a short upper-case code, for example `PAYHUB`. |
| Application | A product of the catalog, as QM Metrics calls it; Agile COE calls it a product. The bar above the pages chooses one, or all applications of a Business Service; see [Business service and application](#business-service-and-application). |
| Department | A Business Service, as Agile COE calls it. |
| Apollo ID | The ID of an application in Apollo, the application inventory of BBH. It is stored once, with the product, and is the identifier that DevSecOps, QM Metrics and Agile COE share. |
| Service | One part of a product that is built and deployed on its own, for example its API or its web front end. |
| Pipeline | The automated build, test and security checks that Jenkins runs on the code of one service. A service has at most one pipeline of each type. |
| Pipeline key | The secret code that the Jenkins job of a pipeline uses to fetch its settings from the portal. |
| Jenkinsfile | The file in the repository of the service that tells Jenkins to run the pipeline. It holds the pipeline key or, without a key, the services and the Jenkins agents of the run; see [A Jenkinsfile without a key](#a-jenkinsfile-without-a-key). |
| devsecops_config.yaml | The settings document that the library reads. The portal renders it from its database each time a pipeline with a key starts. A Jenkinsfile without a key makes the library read it from the root of the repository instead, or `config.yaml`, its former name, when there is none. |
| Library defaults | The values on the Library defaults page (Admin, Library defaults). They apply to every service that leaves a field empty. A Jenkinsfile without a key reads the copy that the library release bundles instead, the library defaults in `resources/com/bbh/devsecops/defaults.yaml`. |
| Service template | The values a new service starts with, such as its build tasks and the name of its Nexus IQ application. |
| GoldenFix | The part of the library that opens pull requests that raise vulnerable dependencies to safe versions. |

### How a pipeline gets its settings

1. Jenkins starts the job. The Jenkinsfile calls the entry point of the pipeline type with the pipeline key.
2. The library sends `GET $ONEVIEW_URL/api/dso/config/<key>?format=json` from the Jenkins agent. `ONEVIEW_URL` is the address of OneView that the Jenkins administrators set once, see [Jenkins jobs](#jenkins-jobs).
3. The portal checks the key. It answers 200 with the settings, 403 `Pipeline key invalidated` or 404 `Unknown DevSecOps pipeline key`.
4. The library runs the stages with these settings. It writes the results of the run to InfluxDB.
5. After the stages the library posts the report of the run to `POST $ONEVIEW_URL/api/dso/reports` with the pipeline key, once for each key of the Jenkinsfile; see [Execution Report](#execution-report-pipeline-reporthtml).
6. The portal reads the results back for Pipeline Monitoring and shows the report on the page of the pipeline.

> [!NOTE]
> The settings name Jenkins credentials IDs, never passwords or tokens. Secrets stay in the Jenkins credentials store.

## 2. The pages of the portal

ITSS COE OneView joins three areas. The menu on the left of every page links them, with the Main Landing Page first and, below the areas, the two pages that serve every area: Action history and Admin. The Main Landing Page (the address of OneView itself, `/`) shows one card for each area with its figures, and a click on a card opens that area. An address OneView does not know leads to the Main Landing Page.

| Area | Page title and subtitle | What it holds |
|------|-------------------------|---------------|
| DevSecOps | DevSecOps Pipelines, Self-service, Pipeline Monitoring, OWASP SAMM | The pipelines of the products, their monitoring with the charts of Grafana and InfluxDB, and the OWASP SAMM maturity. Most chapters of this guide describe this area. |
| QM Metrics (`/qa`) | QM Metrics, "Quality Management Overview" | The quality of the applications in three levels: all business services, one business service, one application, with the test executions, the test automation, the manual testing, the defects and the manual hours saved, and the charts of Grafana for one application. The figures are sample data today. See [chapter 20](#20-qm-metrics). |
| Agile COE (`/agile`) | Agile COE, "Agile Maturity Overview" | The agile maturity assessments of the products in three levels: pillar and departments, one department, one product, with the whole life of an assessment from the request to the final report, the anonymous questionnaire and the agile metrics of a team. See [chapter 21](#21-agile-coe). |

### Business service and application

Every product of the catalog is an application. The bar above the pages that sum up applications chooses what they show:

| Choice | What the pages show |
|--------|---------------------|
| All business services | The whole of BBH: every application of every business service. |
| A business service, with All applications of it | A summary of all the applications of that business service. |
| One application | That application alone. Choosing an application also chooses its business service. |

The choice stays the same from page to page, and the browser remembers it for the next visit. Self-service preselects the business service chosen for a new product. A business service or an application that no longer exists is dropped from the choice, and an application that moved to another business service takes it along.

QM Metrics and Agile COE take their level from the bar: All business services opens the first level, a business service the second and one application the third. The bar keeps its own words; the pages of Agile COE call a business service a department and an application a product. Both areas show a breadcrumb above the title, for example "QM Metrics / Custody / Payments Hub"; a click on an earlier part of it moves the bar up to that level.

The bar is above the Main Landing Page, Pipelines, Pipeline Monitoring, OWASP SAMM, QM Metrics, Agile COE, the Action history and the Admin tabs Products, Applications and targets (QM Metrics) and Teams (Agile COE). The page of one pipeline or one product, Self-service, the questionnaire of Agile COE and the other Admin tabs show what they hold whatever is chosen.

| Page | With a business service chosen | With one application chosen |
|------|--------------------------------|-----------------------------|
| Main Landing Page | The figures of every card count the applications of the business service. | The cards show the application: its pipelines and their latest results, its quality status, automation coverage and open defects in QM Metrics (marked as sample data), and the status and maturity of its assessment in Agile COE (marked as sample data when the figures include a sample product). |
| Pipelines | The pipelines of its products. | The pipelines of the application. |
| Pipeline Monitoring | The latest results, the products and the delivery performance (DORA) of its pipelines. | The same, for the pipelines of the application. |
| OWASP SAMM | The maturity of its applications. The figures and the subtitle name the business service. | The maturity of the pipelines of the application, without a business service summary. |
| QM Metrics | Level 2: the dashboard of the business service with its applications. | Level 3: the dashboard of the application with its charts. |
| Agile COE | Level 2: the dashboard of the department with its products. | Level 3: the page of the product with its assessment. |
| Action history | The actions on the business service and on its products and applications. | The actions on the application. |
| Admin: Products, Applications and targets, Teams | Only its products and applications. | Only the application. |

### The menus

The menu at the top shows the sections of the area of the current page. The area DevSecOps has four sections, and a click on DevSecOps in the menu on the left opens Pipeline Monitoring. QM Metrics and Agile COE have one page each, whose levels the bar above chooses.

| Menu | What you do there |
|------|-------------------|
| Pipelines | See every pipeline of the business service or the application chosen above, or of the whole of BBH, with its key state, its Jenkins job and its last run. Open a pipeline to see its key, its settings, its Jenkinsfile, its latest runs and its pull request decorations. |
| Self-service | Set up the pipelines of a product, or change them, in five guided steps. See [chapter 4](#4-add-a-service-in-self-service). |
| Pipeline Monitoring | See whether the latest runs passed and how often and how safely changes reach production. See [chapter 14](#14-pipeline-monitoring-and-dora). |
| OWASP SAMM | Software Assurance Maturity Model (OWASP SAMM v2.0) posture across BBH applications and business services. Continuous maturity evaluation across 5 domains and 11 practices, scorecards, and improvement roadmaps. See [chapter 15](#15-owasp-samm-software-assurance-maturity-model). |

Below the areas, the menu on the left has the two pages of every area:

| Menu | What you do there |
|------|-------------------|
| Action history | See who changed what and when, with the result, in every area. See [chapter 19](#19-action-history). |
| Admin | The administration of OneView. Its first row names the four parts: Catalog, DevSecOps, QM Metrics and Agile COE. A click on a part opens its first page, and the row below lists the pages of the open part: Catalog has Business Services and Products; DevSecOps has Service template, Library defaults, Bitbucket automation and Jenkins automation; QM Metrics has Applications and targets, Business services and Grafana panels ([Administration of QM Metrics](#administration-of-qm-metrics)); Agile COE has Teams, Departments, Questionnaire, Roles and permissions and Settings ([Administration of Agile COE](#administration-of-agile-coe)). The addresses `/admin/qa` and `/admin/agile` open the first page of their part. |

### The help icons and the key chips

Every field has a help icon. Point at it or move the keyboard focus to it to read what the field does. The grey text under a field is its hint. A hint ends with a code chip such as `build.node.enabled`. The chip is the key the field writes in `devsecops_config.yaml`. [Chapter 22](#22-field-reference-from-the-portal-to-devsecops_configyaml) lists every chip.

A hint that says "Library default: X" shows the value the service takes from the Library defaults page. A hint that says "Library default" alone shows that the field still holds that value.

## 3. Products and services

### The product

A product is added in Self-service, together with its services and pipelines ([chapter 4](#4-add-a-service-in-self-service)). Admin, Products, "Add product" adds a product alone, for example an application of QM Metrics or a product of Agile COE that has no pipeline yet ([chapter 5](#5-products-and-services-in-admin)).

A product has these fields:

| Field | Meaning |
|-------|---------|
| Code | Two to 50 upper-case letters, digits, '-' or '_', starting with a letter, for example `PAYHUB`. The portal suggests it from the name. It is used in Jenkins job names and reports. It becomes `pipeline.product` in `devsecops_config.yaml`. |
| Name | The full name of the product. No other product may use it. |
| Business Service | The group the product belongs to. |
| Apollo ID | Optional: the unique ID of the application in Apollo, for example `APM0012345`. Up to 100 letters, digits, `.`, `_`, `:` or `-`, starting with a letter or a digit. No other product may use it, whatever the case of its letters. |
| Owner team | The team that looks after the product. |
| Description | What the product does and who uses it. |
| Contact e-mail | Where the DevSecOps team reaches the owners. A team mailbox is better than a personal address. |
| Jenkins agents | In Self-service only, in its Pipeline step: the agent labels of the pipelines that the save creates, separated by commas. The first one is the default. "Edit pipeline settings" changes them for one pipeline. |

The product page (Admin, Products, then a product) lists the services and their pipelines. Its More menu shows "Settings sent to Jenkins (devsecops_config.yaml)" for the whole product and "Delete product". Its Download button saves the file as devsecops_config.yaml, ready to commit for a Jenkinsfile without a key. "Edit product" opens the admin editor, which changes the product and the services it has. A new service, or another pipeline for its services, is added in Self-service: "Add services and pipelines", above the services and on a product without services, opens it with the product chosen.

### The service

A service has sections. The left-hand list of the service form shows them. A red mark next to a section means that a field in it needs your attention.

| Section | What it holds |
|---------|---------------|
| General | The service name and a description. |
| Build | The build tool, its tasks or its command line, the artifact, the JDK and the Node.js build: the optional stage 0, or the build itself of an npm service. |
| Database changes | Liquibase services only: the changelog file and, once it is set, the test, RD and QC databases and the package in Nexus; see [chapter 7](#7-sql-and-plsql-changes-with-liquibase). |
| Unit tests and coverage | The unit test command, the test reports and the coverage reports. |
| Test jobs | The smoke, regression and performance test jobs after a deployment. |
| Deployment | Virtual machines or OpenShift, the application and artifact names, and the Nexus delivery. |
| UrbanCode Deploy | Virtual machines only: the UrbanCode Deploy applications and components. |
| SSH targets | Virtual machines only: the hosts of the RD and QC test regions. |
| OpenShift targets | OpenShift only: the build and deployment projects of each region. |
| AppScan SAST and DAST | The AppScan application and the static and dynamic scans. |
| SonarQube | The SonarQube project and the analysis command. |
| Nexus IQ | The Nexus IQ application and its scan patterns. |
| Bitbucket | The repository where GoldenFix opens its pull requests. |
| GoldenFix | Whether GoldenFix runs, the shared version catalogs and the GoldenFix policy. |
| Monitoring | The InfluxDB tags of the results. |
| Flutter | Flutter only: the modules, the credentials and the Dart analysis. |

The pipeline type decides which sections the Self-service wizard shows:

| Pipeline | Sections |
|----------|----------|
| SAST | General, Build, AppScan SAST and DAST, Bitbucket (and Flutter for a Flutter service, Database changes for a Liquibase service) |
| OSA (Nexus IQ GoldenFix) | General, Build, AppScan SAST and DAST, Nexus IQ, Bitbucket, GoldenFix (and Flutter); not for a Liquibase service with database changes |
| Security | General, Build, Unit tests and coverage, Deployment, OpenShift targets, AppScan SAST and DAST, SonarQube, Nexus IQ, Bitbucket, GoldenFix, Monitoring (and Flutter for a Flutter service, Database changes for a Liquibase service) |
| Extended, Full | Every section that applies to the build tool and the deployment target |

A section that does not apply to the service is never shown: a Liquibase service with database changes has no Deployment and no OpenShift targets section.

The admin editor always shows every section that applies. Once the changelog file of a Liquibase service is set, its Deployment, UrbanCode Deploy, SSH targets and OpenShift targets sections disappear.

### Required fields

Fields marked * are required. Some fields are required only in a situation:

- The service name and the AppScan application ID are always required. A service has no AppScan API key: every pipeline signs in to AppScan on Cloud with the API key of the functional user, which the DevSecOps team keeps in the defaults of the library (`asoc.keyId` and `asoc.token` of `resources/com/bbh/devsecops/defaults.yaml`).
- The Gradle tasks or Maven goals of the build are required, except for Flutter and Liquibase.
- The JDK path is required for Flutter and while "Set up the build tool automatically" is off, except for a Liquibase service without database changes.
- The artifact path is required for a Maven service on virtual machines that delivers to Nexus.
- On OpenShift, the application name, the artifact name and the RD build fields are required. The QC region is optional; once one of its fields is set, the fields its deployment needs are required.
- A Full pipeline of a service on virtual machines needs an UrbanCode Deploy application for the environment DV.
- A Nexus IQ GoldenFix pipeline needs a Nexus IQ application and a Bitbucket repository.
- The Bitbucket credentials ID is required once a repository URL is set.
- A Flutter service needs its modules, its tested modules and its three credentials.
- A Liquibase service with database changes needs a credentials ID for each JDBC URL. While it delivers its package to Nexus, its Full, Security and Extended pipelines need the group ID and the Nexus repositories of [chapter 7](#what-the-pipelines-do-with-a-liquibase-service).

### Advanced settings

Fields that experts change are under "Advanced settings" at the end of a section. The panel is closed at first. Its summary line names what it holds. When a field inside it needs attention, the panel opens by itself.

### Saving

A service is saved with its product. A new service is saved in the Review step of Self-service. The admin editor saves the changes of the services a product has with "Save changes". Pipelines take the new settings the next time they run.

## 4. Add a service in Self-service

Self-service is the one place that adds services and pipelines, and the guided way to set up the pipelines of a product. It has five steps: Product, Pipeline, Services, Review and Next steps. On the way OneView can do two things for you, once an administrator has set them up ([chapter 25](#25-bitbucket-and-jenkins-automation)): fill the settings of a service from its repository (**Read sources / Autofill**, step 3) and create the Jenkins jobs (step 5). Without that set-up both are switched off and say so; you then enter the settings yourself and ask your Jenkins administrator for the jobs.

### Before you start

Have these at hand:

- The name of each service and its AppScan application ID. The DevSecOps team gives you the application ID and adds the application to the AppScan functional user.
- Whether each service is built with Gradle or Maven. A developer of the service knows.
- The folder of its `package.json` when Node.js builds its frontend first.
- For the OSA pipeline: the Nexus IQ application and the Bitbucket repository of each service.
- For the Security, Extended and Full pipelines: whether each service runs on virtual machines or on OpenShift.
- A `devsecops_config.yaml` or `config.yaml` of the repository, when the services are to be imported from it.
- For a Liquibase service with database changes: its changelog file, the JDBC URL of each database with the ID of its Jenkins credential, and the Maven group ID of its package. The DBA and the DevSecOps team provide them; see [chapter 7](#before-you-add-a-service-with-database-changes).

### Step 1: Product

1. Open Self-service in the menu.
2. Choose the Business Service.
3. Choose "A new product" and type the product name. The portal shows the product code it will use, for example "Its product code will be PAYHUB". Optionally type the Apollo ID of the application, the owner team and the contact e-mail. The Apollo ID of a product in the portal is shown here and changed in Admin, Products.
4. Or choose "A product in the portal" and pick the product. "Add services and pipelines" on a product page and in "Edit product" opens Self-service with that product chosen.
5. Click Next.

### Step 2: Pipeline

1. Choose the pipeline: SAST, OSA (Nexus IQ with GoldenFix), Security, Extended or Full. Not sure? Start with Security. You can add another pipeline later. The pipeline you choose goes to every service of the product that has none of that type; for a product in the portal each tile says how many services have it.
2. Extended is the deployment and the tests that a Security pipeline starts after its scans. Choose it in a second pass, for a product whose services have a Security pipeline, and then name the two Jenkins jobs in each other (step 5).
3. Leave "Jenkins agents" empty to use the agents of the service template.
4. Read the list "Have these at hand for the next step".
5. Click Next.

### Step 3: Services

Add a service by hand, or import the services of a file. In a repository with Java and database code, add the Liquibase service first.

To import, click "Import devsecops_config.yaml" next to "Add a service" and choose the `devsecops_config.yaml` or `config.yaml` of the repository. When the file describes several services, choose "All N services" or one of them. The dialog "Add a service" then opens for each service chosen, one after another, filled in from the file, with the notes of the import above the form: check it, complete what is missing and click "Add service", or Cancel to leave that service out. Nothing is stored before the Review step. [Chapter 10](#10-import-a-devsecops_configyaml-and-copy-a-service) says what an import reads.

To add a service by hand:

1. Click "Add a service". The dialog "Add a service" opens. Its tag shows the pipeline.
2. To start from another service of the product, choose it in "Copy values from". To start from a file, click "Import devsecops_config.yaml". Both are optional. See [chapter 10](#10-import-a-devsecops_configyaml-and-copy-a-service).
3. In General, type the service name, for example `backend-api`. The portal then fills in, from the service template: the Bitbucket repository URL, the Nexus IQ application with its scan pattern and, on OpenShift, the application name and the image repositories. It offers the Nexus IQ application once: one you remove does not come back when you change the name. A new service starts with the Bitbucket credentials ID of the service template; the name never fills it in.
4. Open Bitbucket, the section right after General. Check the repository URL and, optionally, the target branch, then click **Read sources and autofill** in the box "Read sources / Autofill". OneView reads the target branch of the repository, or its default branch when none is set, as the generic user of Bitbucket and fills in what the sources show: the build tool (Maven, Gradle, Android, Flutter, iOS, C# / .NET, Liquibase, SQL / PL/SQL files, pip or npm) and, for Maven, Gradle, Android and Liquibase, its build and unit test commands, and for pip its build command; the other build tools get only the build tool. For a service with another build tool than npm it ticks the Node.js build when it finds a `package.json`, sets OpenShift as the deployment target when it finds container or OpenShift files and the pipeline has a Deployment section (Security, Extended and Full), and fills in the SonarQube project key when it is empty. In Self-service it also sets the "Jenkins agents" of step 2 to the agents the Jenkinsfile of the repository names, unless you changed them yourself. A table under the button lists each setting it found, its value and why. It sets no Java or Node.js version and no test runner, and nothing that the sources do not show. A service with database changes keeps all of these except the SonarQube project key. While no generic user is set for Bitbucket the button is switched off and the box says where an administrator sets it. See [chapter 16](#16-read-sources-and-autofill).
5. In Build, choose or verify the build tool. The hint tells you how to recognise it: "The code has a build.gradle or settings.gradle file and no AndroidManifest.xml" means Gradle, "The code has a pom.xml file" means Maven, "The code has a pubspec.yaml file" means Flutter and "The code has changelog files (changelog.xml/yaml/sql) or liquibase.properties" means Liquibase (SQL / PL/SQL) and "The code has only SQL and PL/SQL files (.sql, .pks, .pkb, ...) and no Liquibase changelog; the library writes the changelog" means SQL / PL/SQL files (no changelog); for their commands and database changes see [chapter 7](#add-a-liquibase-service-in-the-wizard). For npm (Angular, Node.js), pip (Python), Android, iOS, C# / .NET and MSBuild see [npm, pip, Android, iOS and .NET services](#npm-pip-android-ios-and-net-services). The tasks and the artifact path come from the service template. Leave "Set up the build tool automatically" on.
6. If the repository holds a frontend that npm builds, for example an Angular application, tick "Build the frontend with Node.js first". Type the "Folder with package.json", for example `frontend`. Leave the other Node.js fields as they are. See [chapter 6](#6-build-the-frontend-with-nodejs-first-stage-0).
7. In AppScan SAST and DAST, type the AppScan application ID. There is no API key to type: the library signs in with the key of the functional user.
8. For the OSA pipeline, check the Nexus IQ application and the Bitbucket repository.
9. For the Full pipeline on virtual machines, add an UrbanCode Deploy application for DV. The Extended pipeline deploys with the same application.
10. For the Security, Extended and Full pipelines, choose Virtual machine or OpenShift in Deployment. On OpenShift, fill in the RD build fields of OpenShift targets.
11. In GoldenFix, tick or untick "Run GoldenFix (goldenFix.enabled)" only when the service must differ from the Library default; the note under the checkbox says which of the two applies. List a shared version catalog only when the services of the repository share one with an unusual name. Most services leave the field empty. See [chapter 8](#8-shared-version-catalogs-and-the-combined-jenkinsfile).
12. Look at the bottom of the dialog. While something is missing, it says "Complete these fields first:" followed by the names of the fields. Click a name: the dialog opens its section and puts the cursor in the field.
13. When nothing is missing, "Add service" is active. Click it.

Add every service of the product in the same way. Under each service the list shows its build tool, the folder of its Node.js build and its repository. Use Change to correct a service and Remove to take it out. Click Next.

### Step 4: Review

Check the product, the pipeline, the Jenkins agents and what happens to each service. Services of one repository that get the pipeline in this save say so: they get one Jenkinsfile and one Jenkins job. When two or more services of that repository already run the pipeline in one Jenkins job on the Jenkins agents of this save, the new pipelines join that job: the new services say that they join it, and the services of that job say that their Jenkinsfile gets the new keys. Both happen only while the service template names a Jenkins job: without one, the new pipelines get no Jenkins job and a Jenkinsfile each, and the review says neither. Any other service that has the pipeline already keeps its Jenkinsfile and Jenkins job. Check the repository URLs here, because a typo in one of them gives two Jenkinsfiles and two jobs. Nothing is saved until you click the save button of this step. A red box lists the pipelines and keys that a removal deletes.

### Step 5: Next steps

1. Copy the Jenkinsfile of each service into a file named `Jenkinsfile` in the top folder of the repository of the service. Merge it, or send it to a developer of the service.
2. Create a Jenkins job for each service. Choose who does it:
   - **OneView creates the Jenkins jobs**: check the Jenkins address (it starts with the Jenkins URL of the Library defaults), choose a Pipeline or a Multibranch Pipeline job, and give the branch, the Jenkinsfile path and the Jenkins credential for the repositories when they differ from `main`, `Jenkinsfile` and the Bitbucket credentials ID of the service template. Click **Create the Jenkins jobs**. OneView creates the jobs one after another, in the folders of their names, and shows each with its address and how it starts; a job that failed says why, and **Try the remaining jobs again** leaves the created ones alone. Merge the Jenkinsfile first: a job finds nothing to run without it. The choice is switched off, with the note "Not set up in Admin", until an administrator has set up the Jenkins automation ([chapter 25](#25-bitbucket-and-jenkins-automation)).
   - **I ask my Jenkins administrator**: the step lists the job names to ask for. Each job is a Pipeline job that reads the Jenkinsfile from the repository (Pipeline script from SCM).
3. For an Extended pipeline, name the two jobs in each other before the first run. On the product page, open "Edit pipeline settings" in the More menu of the Extended pipeline of each service and type the Jenkins job of its Security pipeline as "Security pipeline job": the Extended pipeline deploys and tests the build of that job. In the Security pipeline, type the job of the Extended pipeline as "Extended pipeline job", so that a Security run starts it.
4. Run each job once: open it, choose Build with Parameters, pick an agent and start it.
5. For a Full or an Extended pipeline, add the test jobs and the deployment details in Admin, or ask the DevSecOps team.
6. For an OSA pipeline, ask a developer to review and merge the golden pull requests.
7. Follow the results in Pipeline Monitoring.

When the pipelines of two or more services share one Bitbucket repository, their Jenkins agents and one Jenkins job, as the pipelines that one save starts for a repository do, the step shows one Jenkinsfile with all their keys, asks for one Jenkins job for each Jenkinsfile and says where Pipeline Monitoring shows the runs of that job. See [chapter 8](#8-shared-version-catalogs-and-the-combined-jenkinsfile).

## 5. Products and services in Admin

Admin, Products is for the DevSecOps team. It adds a product alone and changes what a product has. Services and pipelines are added in Self-service ([chapter 4](#4-add-a-service-in-self-service)), since 2026-12-15 the one place that adds them.

### A new product without services

Use it for a product that has no pipeline yet, for example an application of QM Metrics or a product of Agile COE. A product with pipelines is added in Self-service, which asks for the product, the pipeline and the services in one pass.

1. Open Admin, Products and click "Add product".
2. The dialog "Add product" asks for the product name and the Business Service. Click Continue.
3. The form opens with the suggested product code. Apollo ID, Owner team, Description and Contact e-mail are optional.
4. Click "Add product". The product page opens and says "This product has no services yet". "Add services and pipelines" opens Self-service with the product chosen.

### The services of a product

1. Open the product page and click "Edit product".
2. Open a service panel ("Edit settings") to change how the service is built, tested, deployed and scanned. The admin editor shows every field of a service, whatever pipelines it has. "Configure service" on the product page opens the same settings of one service in a dialog.
3. Use "Move up", "Move down" and "Remove service" on a service panel as needed. Removing a service deletes its pipelines and keys when you save.
4. Click "Save changes". The pipelines take the new settings the next time they run.

### A new service, or another pipeline

"Add services and pipelines", on the product page and in "Edit product", opens Self-service with the product chosen. There you add a service by hand, from another service of the product ("Copy values from") or from a `devsecops_config.yaml` or `config.yaml`, and choose the pipeline, which goes to every service of the product that has none of that type. A pipeline that one service is not to have is removed on the product page, with "Delete pipeline" in the More menu of the pipeline.

Until 2026-12-15 the product form also added services ("Add service", "Copy values from existing service", "Duplicate service" and "Import devsecops_config.yaml") and gave each a Full pipeline, a new product asked for its Jenkins agents, the product page had "Add pipeline" and showed the notice "Pipeline keys generated" after a save. They are gone; the Next steps of Self-service show each Jenkinsfile with its key. The API is unchanged: `POST /api/products` and `PUT /api/products/{id}` still take services, with `pipelineType` for the pipeline they get, and `POST /api/services/{id}/pipelines` still adds one pipeline to one service.

A Liquibase (SQL / PL/SQL) service, with or without database changes, is described in [chapter 7](#7-sql-and-plsql-changes-with-liquibase).

## 6. Build the frontend with Node.js first (stage 0)

Many services have a frontend, for example an Angular application, next to the Java code. The optional Node.js build runs the npm commands of that frontend in an extra stage before the Gradle, Maven, or Liquibase build. The Gradle or Maven build then packages the frontend into the jar.

### When to use it

- Use it when the Gradle, Maven, or Liquibase build needs the built frontend and does not run npm itself.
- Leave it off when the Gradle or Maven build already runs npm, for example through a Gradle Node plugin or the Maven frontend plugin.
- A Flutter service cannot use it: a Flutter build has no Gradle or Maven stage for the Node.js build to run before. Choosing Flutter switches the Node.js build off.
- A Liquibase service with database changes does not use it: the library runs no Node.js build for such a service. Entering a changelog file switches the Node.js build off. Build the frontend in the Gradle or Maven service of the repository ([chapter 7](#which-services-a-repository-needs)).

### The fields

The fields are in the Build section, under the heading "Node.js build (stage 0)". Only the first checkbox is needed. Every other field has a working default.

| Field | Default | Meaning |
|-------|---------|---------|
| Build the frontend with Node.js first | off | Switches the stage on for this service. |
| Folder with package.json | the repository root | The folder of the frontend, relative to the repository root. The commands run in it. A leading `./` and a trailing `/` are dropped, and `.` is the repository root. |
| Commands | `npm ci`, then `npm run build` | One shell command per line, run in order. A failing command fails the stage, and the later stages do not run. |
| Scan the npm dependencies with Nexus IQ | on | Adds the `package-lock.json` of the folder to the Nexus IQ scan, so that Nexus IQ reports the npm dependencies and GoldenFix can raise them. New findings can turn the Nexus IQ stage orange. Not shown in a SAST pipeline, which runs no Nexus IQ; the value is kept for the other pipelines. |
| Node.js installation | the Library default, else node and npm from the agent | A NodeJS installation under Manage Jenkins, Tools. It needs the NodeJS plugin of Jenkins. While a Node.js home on the agent is set, its hint says it is not used. |
| Node.js home on the agent (Advanced) | none | An absolute folder of Node.js on the agent, such as `/opt/node-20` or `C:\Program Files\nodejs`. It wins over the Node.js installation, the Library default included. Type the installation or the home, not both; the Library default installation left as prefilled does not count and is sent empty. |
| Node.js timeout (minutes) (Advanced) | 30 | How long the commands may take together. The Gradle, Android or Maven build of the service and its unit tests are each limited to it as well. |
| npm registry (Advanced) | the Library default | The registry npm installs from, exported as `npm_config_registry`. It is not used while an .npmrc credentials ID is set; otherwise it wins over the registry line of an .npmrc in the repository. |
| .npmrc credentials ID (Advanced) | the Library default | A Jenkins Secret file credential with an .npmrc, which npm reads as its user configuration, with its registry and login. A registry line of an .npmrc in the repository still wins over it. |
| Node.js environment variables (Advanced) | none | `NAME=value` lines for the Node.js commands, for the Gradle, Android or Maven build of the service and its unit tests, and for the GoldenFix verification of npm fixes, for example `NODE_OPTIONS=--max-old-space-size=4096`. |

The portal writes `build.node` to `devsecops_config.yaml` only while the checkbox is ticked. The library then reads the keys under `projects.<service>.build.node`. The Library defaults page can give every service a Node.js installation, an npm registry and an .npmrc credentials ID under `defaults.build.node`. The portal never writes `defaults.build.node.enabled`: every service switches the stage on for itself.

### What the pipelines do

- The stage is named "Node.js build". It runs right after "Monitor source changes" in the Full, Security, SAST scanning and Nexus IQ GoldenFix pipelines when at least one service of the run needs it. When no service needs it, the stage is left out and nothing is logged. The report numbers it 0, or 0.1, 0.2 and so on for several services, and Grafana shows it as Node.js.
- In SAST scanning a service needs the stage only while "Compile before preparing the IRX" is on and the agent is not Windows.
- In a run in which some service builds, each other service logs why it does not: `[NODE] <service>: build.node.enabled is not set - no Node.js build`, or in SAST scanning, for a service whose "Compile before preparing the IRX" is off, `[NODE] <service>: the SAST scan does not compile this service - no Node.js build`.
- The Extended pipeline has no Node.js build stage and builds nothing: its release delivery publishes the files that the Security pipeline uploaded, which already hold the frontend.
- Do not put the frontend unit tests, such as `ng test --code-coverage`, into the Commands. The commands run in every pipeline above, and a failing test would stop each of them at stage 0, the release included. Run the frontend tests from the unit test command of the Gradle or Maven build instead: they then run only in the Unit tests stage, a failure turns that stage orange, and the stage reads their LCOV report next to the JaCoCo report. On Windows agents, name both reports in Coverage reports (see Unit tests and coverage).
- The log names where Node.js comes from, for example `[NODE] gateway: Node.js from installation NodeJS-20 in console: npm ci && npm run build`.
- While the Node.js build of a Gradle, Android or Maven service is on, its build and its unit tests run in the same Node.js environment, so that a build that calls npm itself finds it. The library puts the Node.js installation or the Node.js home of the service on the path, sets the Node.js environment variables and the npm registry, prints `node -v` and `npm -v`, and limits the build, and the unit tests, to the Node.js timeout. An agent without Node.js therefore fails the build of such a service, and a build that takes longer than 30 minutes needs a higher Node.js timeout.
- After a Node.js build, the AppScan static scan leaves out `node_modules`. This applies on Linux agents while no included folder is set. The minified bundles of the built frontend are still scanned.

### Package the frontend into the jar

The library does not copy the frontend into the artifact. The build of the service must do it. Follow three rules:

1. Write the frontend output outside the `build` and `target` folders, for example to `frontend/dist`. The Gradle or Maven build usually starts with `clean`, which deletes those folders after the Node.js build.
2. Copy the output into the resources of the jar, as in the snippets below.
3. On OpenShift, the image build receives only the artifact, the Dockerfile and one added file. The frontend therefore reaches OpenShift only inside the jar.

Set the output folder in `frontend/angular.json`, for example `"outputPath": "dist/app"`. Angular then writes the files to `frontend/dist/app/browser`.

Gradle, Groovy DSL (`build.gradle`):

```groovy
tasks.named('processResources') {
    from('frontend/dist/app/browser') {
        into 'static'
    }
}
```

Gradle, Kotlin DSL (`build.gradle.kts`):

```kotlin
tasks.named<ProcessResources>("processResources") {
    from("frontend/dist/app/browser") {
        into("static")
    }
}
```

Maven (`pom.xml`): list the normal resources folder too, because the `resources` element replaces the default list.

```xml
<build>
  <resources>
    <resource>
      <directory>src/main/resources</directory>
    </resource>
    <resource>
      <directory>frontend/dist/app/browser</directory>
      <targetPath>static</targetPath>
    </resource>
  </resources>
</build>
```

Spring Boot serves the files under `static` at the root of the application. Both snippets accept a missing folder. This matters for GoldenFix: its verification build runs in a fresh copy of the repository without the Node.js output.

### npm, pip, Android, iOS and .NET services

A service that is only Angular or Node.js, only Python, an Android app, an iOS app or C#, F# or VB.NET code has a build tool of its own, so it needs no Gradle or Maven build around it:

| Build tool | Written as | Build | Unit tests | SonarQube |
|------------|-----------|-------|------------|-----------|
| npm (Angular, Node.js) | `buildTool: npm` | The Node.js build of the service (`build.node`): "Folder with package.json" and "Commands", `npm ci` and `npm run build` when no command is given. The switch "Build the frontend with Node.js first" is not shown, because the Node.js build is the build. | "Test command" (`tests.unitTests.commands`); left empty: `npm test` | SonarScanner with "SonarScanner flags" (`tools.sonar.npm.flags`) |
| pip (Python) | `buildTool: pip` | "Build command" (`build.pip.commands`), for example `pip install -r requirements.txt`; left empty, the stage builds nothing | "Test command"; left empty: `pytest --junitxml=junit.xml` | SonarScanner with `tools.sonar.pip.flags` |
| iOS (Xcode) | `buildTool: ios` | "Build command" (`build.ios.commands`), for example an `xcodebuild` line | "Test command" | SonarScanner with `tools.sonar.ios.flags` |
| Android (Gradle) | `buildTool: android` | "Gradle tasks", flags and JDK, as for Gradle (`build.gradle`) | "Gradle tasks" (`tests.unitTests.gradle`) | "Gradle tasks" of the analysis (`tools.sonar.gradle`), or the SonarScanner when none are given |
| C# / .NET (dotnet or MSBuild) | `buildTool: dotnet` | ".NET commands" (`build.dotnet.commands`); left empty, the library picks the mode from the projects and the agent: the dotnet CLI for SDK-style projects and on Linux agents, NuGet.exe and MSBuild.exe for .NET Framework 4.x projects on Windows agents, both for a solution with both, or Cake or NUKE | ".NET commands" (`tests.unitTests.dotnet.commands`); left empty, the test runner of that mode; it runs only when the service writes a key under `tests.unitTests`, such as "Test results", the Flags or Directory of the unit tests or the Liquibase step after the unit tests: without one the library skips the unit tests (`[TEST] Skipping the step because it is not configured`) | The SonarScanner for .NET of that mode (`dotnet sonarscanner` or `SonarScanner.MSBuild.exe`); the flags of `tools.sonar.dotnet.flags` go to its begin step and, while neither the SonarQube nor the build ".NET commands" are given, also to the MSBuild (or `dotnet build`) of the analysis, in place of `build.dotnet.flags`; to pass `/d:` properties to the begin step only, write the build of the analysis in the SonarQube ".NET commands" |
| C# / .NET Framework (MSBuild) | `buildTool: msbuild` | The same ".NET commands" (`build.dotnet.commands`); left empty, the library always builds in its MSBuild mode on a Windows agent: `nuget.exe restore` for a solution or `packages.config`, then `MSBuild.exe /t:Build /p:Configuration=Release` with the flags of `build.dotnet.flags` | ".NET commands"; left empty, `vstest.console.exe` with the `*Tests.dll` and `*Test.dll` assemblies under `bin`, or `dotnet test` for SDK-style projects without them; it runs only when the service writes a key under `tests.unitTests`, such as "Test results", the Flags or Directory of the unit tests or the Liquibase step after the unit tests: without one the library skips the unit tests (`[TEST] Skipping the step because it is not configured`) | `SonarScanner.MSBuild.exe` begin and end around an MSBuild build; the flags of `tools.sonar.dotnet.flags` go to its begin step and, while neither the SonarQube nor the build ".NET commands" are given, also to the MSBuild of the analysis (`/t:Rebuild`), in place of `build.dotnet.flags`; to pass `/d:` properties to the begin step only, write the build of the analysis in the SonarQube ".NET commands" |

- For npm, pip and iOS a command is one whole command line with its options. Chain several commands with `&&`. The unit test command may run in a "Directory" of its own (`tests.unitTests.dir`).
- These three build tools need no JDK path and no "Set up the build tool automatically", and the SAST scan has no compile command for them; the form shows only the fields the library reads for them, and a save with another part of a command is refused with the name of the field.
- On a Linux or macOS agent the SAST scan compiles an Android service with Gradle, as its build: the compile command (`asoc.gradle`), else the Gradle tasks of the build (`build.gradle`), and then the [Liquibase step after the compile](#a-liquibase-step-in-a-gradle-android-maven-or-net-service). An npm, pip, iOS or Flutter service has no compile step: while "Compile before preparing the IRX" is ticked, as it is by default, the console says `[SAST] <service>: build tool <tool> - the scan has no compile step, the IRX is prepared from the sources`, and the scan prepares the IRX from the sources. In SAST scanning on a Linux or macOS agent the box still decides the Node.js build of a pip or iOS service with "Build the frontend with Node.js first": it runs only while the box is ticked ([chapter 6](#what-the-pipelines-do)).
- When the build tool of a service changes between Gradle, Maven or Android and npm, pip or iOS, the form empties the unit test command, because tasks are no command line. The library then runs its default for the new build tool.
- C# / .NET and MSBuild need no JDK path and write the same keys: the .NET rows of [Command fields](#command-fields) under `build.dotnet`, `tests.unitTests.dotnet`, `tools.sonar.dotnet` and `asoc.dotnet`, and the NuGet feeds under `delivery.nuget` (see [NuGet packages](#nuget-packages)). The library reads the `dotnet` keys for `buildTool: msbuild` as well, as long as the service has no `build.msbuild` block, which the portal never writes. A change between the two build tools keeps the commands.
- ".NET build tools" (`build.dotnet`), in the Advanced settings of Build, say where the agent holds the tools of a C# / .NET or MSBuild service. Leave them empty unless a build stops because a tool is not found: see [.NET build tools of a service](#net-build-tools-of-a-service).
- Choose MSBuild for classic .NET Framework 4.x code, such as projects with a `packages.config` or without an `Sdk` attribute, that must build with NuGet.exe and MSBuild.exe on a Windows agent: the library then builds in its MSBuild mode also for SDK-style projects and on a Linux agent, where it needs the `nuget` and `msbuild` commands. Choose C# / .NET to let the library pick the dotnet CLI, MSBuild or both from the projects and the agent.
- An Android service can run a Liquibase step after its build, after its unit tests and after its SAST compile, as a Gradle or Maven service can, and a C# / .NET or MSBuild service after its build and after its unit tests; npm, pip and iOS services run none. See [A Liquibase step in a Gradle, Android, Maven or .NET service](#a-liquibase-step-in-a-gradle-android-maven-or-net-service).
- "Import config" reads `buildTool` under the names the library reads: `python`, `poetry` and `pipenv` as pip; `node`, `nodejs`, `yarn`, `pnpm`, `angular`, `react` and `vue` as npm; `xcode`, `swift` and `cocoapods` as iOS; `csharp`, `c#`, `.net`, `net`, `dotnet-cli`, `fsharp`, `vbnet`, `cake` and `nuke` as C# / .NET; `vs`, `visualstudio` and `netfx` as MSBuild; `mvn` as Maven; `gradlew` as Gradle; `dart` as Flutter. Several build commands of a pip or iOS project become one line joined with `&&`. Of two keys that hold the same setting, the one the library reads first is imported and the other is noted as not imported.
- A .NET project of the import reads the `msbuild` and `dotnet` blocks of `build`, `tests.unitTests`, `tools.sonar` and `asoc` as the library does: for `buildTool: msbuild` the `msbuild` block when it is a map, else the `dotnet` block; for `buildTool: dotnet` the other way round. An `msbuild` block it reads becomes the `dotnet` block, with a note under "Check"; the block it does not read is noted as not imported. Of the `commands`, `tasks` and `goals` of the block it reads, and of the `commands` and `tasks` of a Liquibase block, the first one set is imported, as the library runs it, and the others are noted; a command block of the build tool that is not a map is noted as not imported.
- An existing database needs the changesets `045-npm-pip-android-ios-build-tools` and `050-msbuild-build-tool`, which run at the start of the portal and widen the allowed build tools of services and of the Library defaults.
- A service imported from `buildTool: msbuild` before the build tool MSBuild came to the portal was saved as C# / .NET and stays so. Choose MSBuild for it in its form; an import of its file adds a new service and leaves the saved one as it is.

### Nexus IQ and GoldenFix for npm

- With "Scan the npm dependencies with Nexus IQ" on, the library adds `<folder>/package-lock.json` to the scan patterns of the Nexus IQ application of the service. It never creates a scan for a service without scan patterns.
- GoldenFix verifies an npm fix inside the Node.js environment of the service: the same Node.js, registry and .npmrc. With the default npm command, it first refreshes a `package-lock.json` next to the `package.json` with `npm install --package-lock-only --ignore-scripts` and commits the refreshed file in the pull request. An npm command set in the GoldenFix section of the service runs as it is, without that refresh.
- GoldenFix also raises npm `overrides` and yarn `resolutions` entries that pin a vulnerable version.

## 7. SQL and PL/SQL changes with Liquibase

Many products keep SQL and PL/SQL code in a repository: tables, views, packages, procedures, triggers and types. Liquibase records the changes of that code in a changelog and applies them to a database. A service of such code has the build tool "Liquibase (SQL / PL/SQL)", written as `buildTool: liquibase`. This chapter describes how to set it up in the portal and what the pipelines then do. The guide of the DevSecOps library DSOEnhanced describes the stages, messages and settings of the library in its chapter 14, "Integration Guide: SQL and PL/SQL with Liquibase", and the Liquibase commands in its chapter 19, "Supported Build Tools".

| Word | Meaning |
|------|---------|
| Liquibase | The tool that records which changes a database already has and applies the others. |
| Changelog | The file that lists the changes, in XML, YAML, JSON or formatted SQL. It may include other files, such as one SQL file for each package. |
| Changeset | One change of the changelog, with an author and an ID. Liquibase records every applied changeset in the table `DATABASECHANGELOG` of the database. |
| Context | A label of a changeset that a deployment can select or leave out. Test packages carry the context `test`. |
| utPLSQL | The unit test framework of PL/SQL. Its test packages run inside the database. |
| Test database | A schema that only the pipelines use, for the utPLSQL tests. RD and QC are the lower and the higher test region. |
| Package (zip) | The zip of the changelog and the files it includes, which the pipelines upload to Nexus. It is not a PL/SQL package. |

### SQL and PL/SQL files without a changelog

A repository that holds only SQL and PL/SQL files, and no Liquibase changelog, has the build tool "SQL / PL/SQL files (no changelog)", written as `buildTool: sql`. The library also reads `plsql`, `pl/sql` and `pl-sql`, which an import takes as the same build tool. Such a service always has database changes: the library writes the changelog `dso-changelog.xml` into the search folder at the start of every run and then does everything the column "With database changes" of the table below lists.

- The form shows the section Database changes at once, without the field "Changelog file". The Liquibase commands of Build and of Unit tests are switched off, because the library runs Liquibase itself; the SonarQube and AppScan commands stay.
- Set "Search folder" (`database.searchPath`) or the Source folder to the folder of the files. The library packages the whole search folder, so it must not be the root of the repository. When both are empty and all files lie under one top folder, the library sets that folder itself.
- The service needs the JDK path or "Set up the build tool automatically", as every service with database changes.
- In the generated changelog a file that starts with `--liquibase formatted sql` is included as it is, `CREATE OR REPLACE` code (types, packages, views, functions, procedures, triggers, synonyms) runs again whenever its file changes, every other file runs once in the natural order of its path (`2_x.sql` before `10_x.sql`), and the files of the utPLSQL test folder go to the test database only.
- A file named `dso-changelog.xml` of your own stops the build: rename it, or choose Liquibase (SQL / PL/SQL) with it as the Changelog file.
- A `devsecops_config.yaml` with `buildTool: sql` and a changelog of its own (`database.changelogFile`, `build.liquibase` or `tests.unitTests.liquibase`) is imported as Liquibase (SQL / PL/SQL), as the library runs it, with a note.
- *Read sources / Autofill* chooses this build tool for a repository with SQL or PL/SQL files and no build file, no `package.json` and no Liquibase changelog, fills the Search folder with the one top folder of the files and ticks "Set up the build tool automatically".

The guide of the library describes the generated changelog in its chapter 14, "The changelog of buildTool sql".

### Two ways to configure a Liquibase service

The field "Changelog file" of the section Database changes decides what the pipelines do with a Liquibase service:

| | Without database changes | With database changes |
|--|--------------------------|-----------------------|
| In the form | Build tool "Liquibase (SQL / PL/SQL)"; the Changelog file stays empty. | Build tool "Liquibase (SQL / PL/SQL)" and a Changelog file. |
| What the pipelines do | They run the Liquibase commands of the service in the Build artifact and Unit tests stages and before the AppScan scan, and analyse the SQL and PL/SQL with SonarQube. The service is deployed as its Deployment section says, as any service. No stage applies the changes to a database. | Besides the Liquibase commands, they check the changes offline, package them into a zip, install them in a test database and run the utPLSQL tests there, deliver the zip to Nexus and deploy it to the RD and QC databases with the credentials kept in Jenkins, and check afterwards that the deployment left no invalid objects. This replaces the deployment of the service. |
| Databases | Any database that Liquibase supports, such as Oracle, PostgreSQL or SQL Server. | Oracle only. |
| Sections of the form | Every section of a Gradle or Maven service, and Database changes with the Changelog file only. | No Deployment, UrbanCode Deploy, SSH targets or OpenShift targets section. Database changes shows the databases, utPLSQL and the package. |
| Pipelines | Full, Security, Extended, SAST and Nexus IQ GoldenFix. | Full, Security, Extended and SAST. The Nexus IQ GoldenFix pipeline is refused. |
| Jenkins agents | Any agent with Liquibase on its path. | Linux or macOS agents. |
| Choose it when | The changes are applied by other means, or the database is not Oracle, and the pipelines only check, scan and analyse the code. | The pipelines are to test the changes and bring them to the RD and QC databases. |

The pipelines never deploy to production and never roll a database back, in either way. A Liquibase service without database changes must never receive a database user or password in its flags or environment variables: those values are written to `devsecops_config.yaml` in plain text. Deployments to databases use the database changes, which keep the passwords in Jenkins.

A change from one way to the other needs no new service: type the changelog file to add the database changes, and empty it to remove them. The deployment values of the service stay stored while the changelog file is set, and come back when it is emptied.

### Which services a repository needs

One rule decides which build tool a folder gets:

- A folder of Liquibase changelogs is a Liquibase service of its own. This holds also when the folder is a module of a Gradle or Maven multi-module build.
- A Gradle or Maven build that runs Liquibase itself, with the `liquibase-maven-plugin` or the `org.liquibase.gradle` plugin, stays a Gradle or Maven service. Its Liquibase goals or tasks, such as `liquibase:validate` or `liquibase:updateSQL`, belong to its Maven goals or Gradle tasks. A service that runs the `liquibase` command line instead, after its build or its unit tests, sets a [Liquibase step](#a-liquibase-step-in-a-gradle-android-maven-or-net-service). The pipelines never deploy its changesets. To have them deployed by the pipelines, move the changelog folder into a Liquibase service with database changes.

The three usual repositories give these services:

| Repository | Services, in this order | Example product |
|------------|-------------------------|-----------------|
| (a) Only SQL and PL/SQL, with the changelog `db/changelog-master.xml` | `orders-db`: Liquibase (SQL / PL/SQL), Changelog file `db/changelog-master.xml`, Source folder `.` | `ORDERSDB` |
| (b) A Gradle multi-module build with the Liquibase module `orders-db` and a Node.js frontend in `frontend` | `orders-db`: Liquibase, Source folder `orders-db`, Search folder `src/main/resources`; then `orders-app`: Gradle, Source folder `.`, AppScan excludes `orders-db`, Node.js build of `frontend` | `ORDERSGRADLE` |
| (c) Independent folders: `orders-db` with a YAML changelog, a Maven API in `api` and a Node.js frontend in `web` | `orders-db`: Liquibase, Source folder `orders-db`; then `orders-api`: Maven, Directory `api`, AppScan excludes `orders-db`, Node.js build of `web` | `ORDERSMAVEN` |

The services of one repository can run in one Jenkins job, from one combined Jenkinsfile with the keys of all of them (see [chapter 8](#one-jenkins-job-for-each-repository)). A run then builds, tests and scans every service, and the report gives the coverage of each service and of the run. [A repository with Java, Node.js and a database](#a-repository-with-java-nodejs-and-a-database) shows layouts (b) and (c) in full.

Follow these rules in every repository:

- **Add the Liquibase service first.** The services of one repository run in their order, so the database changes reach RD before the application that needs them. The portal warns when a Liquibase service comes after a Gradle or Maven service of the same repository, and the library warns when a service with database changes comes after an application of the same run.
- **Give every folder to exactly one AppScan scope.** Set the Source folder of the Liquibase service to its folder, and add that folder to "Excluded folders" (`excludedDirs`) of the Java service. AppScan compares an excluded folder with every path as a part of it: `db` would also leave out `src/main/java/com/bbh/orders/db/`. Give the database folder a distinctive name with a hyphen, such as `orders-db`. A Java package name cannot contain a hyphen.
- **Keep Spring Boot away from a changelog that the pipelines deploy.** A Spring Boot application with `liquibase-core` on its classpath runs the changelog itself when it starts, with its own database user, and then competes with the pipelines in RD and QC. Set `spring.liquibase.enabled=false` in the application, or keep the changelog out of its jar.
- **Use Linux or macOS agents for database changes.** A service with database changes does not run on Windows agents. The portal does not check the operating system behind an agent label, so give every pipeline of the service the labels of Linux or macOS agents. The services of a combined Jenkinsfile share their agents.

### .NET build tools of a service

The build, the unit tests, the SonarQube analysis, the SAST compile and the NuGet delivery of a C# / .NET or MSBuild service run tools of the Jenkins agent. The library finds them itself: on `PATH`, in the usual folders of the .NET SDK and, on a Windows agent, in the Visual Studio installations and Build Tools. The fields ".NET build tools" are for an agent that keeps a tool somewhere else.

| Field | Key | The file it names on a Windows agent |
|-------|-----|--------------------------------------|
| .NET SDK | `build.dotnet.dotnetPath` | `dotnet.exe` |
| MSBuild | `build.dotnet.msbuildPath` | `MSBuild.exe` |
| NuGet | `build.dotnet.nugetPath` | `nuget.exe` |
| VSTest | `build.dotnet.vstestPath` | `vstest.console.exe` |
| MSTest | `build.dotnet.mstestPath` | `MSTest.exe` |
| NUnit console | `build.dotnet.nunitPath` | `nunit3-console.exe` |
| xUnit console | `build.dotnet.xunitPath` | `xunit.console.exe` |
| OpenCover | `build.dotnet.opencoverPath` | `OpenCover.Console.exe` |
| dotCover | `build.dotnet.dotcoverPath` | `dotCover.exe` |
| SonarScanner for .NET Framework | `build.dotnet.sonarScannerPath` | `SonarScanner.MSBuild.exe` |

- **Folder or file.** A path is the folder that holds the tool, such as `C:\Program Files\dotnet` or `/usr/lib64/dotnet`, or the file itself. It is absolute and may start with a variable of the agent, such as `%ProgramFiles%\dotnet` or `$HOME/.dotnet`. Quotes are not part of it.
- **The order.** The library uses the path of the service, then the path of the [Library defaults](#net-build-tool-defaults), then the tool it finds on the agent. A field left empty shows the Library default as its hint, or "left empty: found on the agent".
- **A path that is not on the agent does not stop the build.** The console names it, `[WARN] build.dotnet.msbuildPath '<path>' was not found on this agent. Falling back to ...`, and the next place is tried. The build fails only when the tool is in none of them.
- **A path that equals the default** is used, and the console says that it can be removed from the service: `[INFO] build.dotnet.msbuildPath '<path>' equals tools.dotnet of the library defaults and can be removed from the service.`
- **An agent without `nuget.exe`.** The MSBuild build restores the packages itself (`/restore /p:RestorePackagesConfig=true`), and the NuGet delivery pushes with `dotnet nuget push`. Set "NuGet" only when the solution needs `nuget.exe`.
- **Unit tests.** A C# / .NET or MSBuild service runs its unit tests also while every unit test field is empty: the library picks the runner of its build mode.
- **Import.** "Import config" reads the ten paths from `build.dotnet`, and where a file sets a path only for one stage, from `tests.unitTests.dotnet`, `tools.sonar.dotnet` and `tools.sonar.sonarScannerMsbuildPath`; the `msbuild` blocks are read as for the other .NET keys.

The integration guide of the library, `docs/INTEGRATION_GUIDE.md` in this repository, has the whole lookup and the lines of the console in its chapter on C# and .NET services.

### A Liquibase step in a Gradle, Android, Maven or .NET service

A Gradle, Android, Maven, C# / .NET or MSBuild service can run the `liquibase` command line of the agent as a step of its own, for example to validate the changelog that one of its modules keeps or to write the SQL of its changes with `updateSQL`. A step runs `liquibase <flags> <commands>` in its Directory, with its environment variables, as the commands of a Liquibase service do, so a relative `--changelog-file=` of its Flags starts in that Directory: `db/changelog.xml` with the Directory left empty, or `changelog.xml` with the Directory `db`. The form shows the steps under the Advanced settings of their sections, only for the build tools that run them; the API refuses a step for any other build tool.

| Step | Key | Section | Build tools | What the pipelines do |
|------|-----|---------|-------------|-----------------------|
| Liquibase step after the build | `build.liquibase` | Build | Gradle, Android, Maven, C# / .NET and MSBuild | The Build artifact stage runs it once the build has passed. A failure of the step fails the build. Without a label of its own, Jenkins shows it as `Liquibase: <commands>`. |
| Liquibase step after the unit tests | `tests.unitTests.liquibase` | Unit tests and coverage | Gradle, Android, Maven, C# / .NET and MSBuild | The Unit tests stage runs it after the unit tests, also when they failed. A failure of the step does not stop the run: the stage turns orange and the build unstable. The step is a unit test setting, so a Gradle, Android or Maven service with it needs its unit test tasks or goals, and a C# / .NET or MSBuild service with it runs its .NET unit tests: the .NET commands of the unit tests, or the automatic tests while those are empty. Jenkins shows it as `Liquibase test: <commands>`. |
| Liquibase step after the compile | `asoc.liquibase` | AppScan SAST and DAST, while "Compile before preparing the IRX" is ticked | Gradle, Android and Maven | On a Linux or macOS agent the SAST scan runs it after its Gradle or Maven compile, before it prepares the IRX; an Android service compiles with Gradle, as its build. Left empty, the scan runs the step after the build instead, if the service has one. No step runs on a Windows agent or after a .NET compile. Jenkins shows it as `Liquibase SAST: <commands>`. |

- A step needs its Liquibase commands or its Flags: without both the library skips it, so the form and the API refuse a step that has only a Directory, environment variables, a label or "Return the Liquibase output to the pipeline" ("Add Liquibase commands or flags: without them the library skips the step"). With Flags and no commands, the step runs `validate`.
- A step runs the `liquibase` launcher on the path of the agent, never Maven, so it has no Maven home. The fields of a step are the Liquibase rows of [Command fields](#command-fields), with the labels "Liquibase commands", "Liquibase directory", "Liquibase flags", "Liquibase environment variables", "Liquibase step label" and "Return the Liquibase output to the pipeline", so that they differ from the fields of the build tool next to them.
- No step is a deployment of the changesets. As in a Liquibase service without database changes, never give a step a database user or password in its flags or environment variables: they are written to `devsecops_config.yaml` in plain text. To have the changesets deployed by the pipelines, move the changelog folder into a Liquibase service with database changes.
- The SonarQube analysis of a Gradle, Android or Maven service has no Liquibase step. The library adds the sources, inclusions, exclusions and flags of a `tools.sonar.liquibase` block to the SonarQube tasks or goals of such a service, so the portal keeps them as `-Dsonar.` options in the Flags of the SonarQube command, which is where an import puts them ([chapter 10](#import-a-devsecops_configyaml)).

### A Liquibase service without database changes

A Liquibase service without a changelog file has the sections of a Gradle or Maven service. Its command fields write Liquibase keys, as listed under [Command fields](#command-fields), and run `liquibase <flags> <commands>` with the `liquibase` launcher on the path of the agent.

The portal never switches off the auto-resolve of the library ([Auto-Resolved Parameters Reference](#auto-resolved-parameters-reference)), so at the start of the run, in its first stage after the checkout, the library fills in what the Liquibase fields of Build and of Unit tests and coverage leave empty: empty build commands become `updateSQL`, empty unit test commands become `validate`, and empty Flags of either become `--changelog-file=` with the first of `changelog.xml`, `liquibase.properties`, `db/changelog.xml`, `src/main/resources/changelog.xml`, `src/main/resources/db/changelog/db.changelog-master.xml`, `db/changelog/db.changelog-master.xml` and `sql/changelog.xml` that the root of the repository holds, else `src/main/resources/changelog.xml`. Empty Flags get this option also when the commands are set. The path is given from the root of the repository, while the command runs in its Directory, and a `liquibase.properties` found first is passed as the changelog, which Liquibase cannot read: type the Flags yourself when the service has a Directory or keeps its changelog in a `liquibase.properties`.

| Section | Field | What the pipelines do with it |
|---------|-------|-------------------------------|
| Build | Liquibase commands (`build.liquibase.commands`) | The Build artifact stage runs them, such as `updateSQL`, `validate` or `status`. A new service starts with `updateSQL`. Left empty, the library runs `updateSQL`, with the `--changelog-file=` option above when the Flags are empty too. A failing command turns the stage red and stops the run. |
| Build | Flags (`build.liquibase.flags`), Directory (`build.liquibase.dir`), Advanced settings | The Liquibase options before the commands, one per line, such as `--changelog-file=db/changelog-master.xml` and `--url=offline:oracle`. Commands such as `updateSQL`, `validate` and `status` need the changelog and a URL. Liquibase reads what the flags leave out from a `liquibase.properties` in the Directory, and fails when there is none; empty Flags get the `--changelog-file=` option above, which wins over the changelog of that file. The URL `offline:oracle` lets `updateSQL` and `validate` run without a database. |
| Build | JDK path (`javaPath`), Set up the build tool automatically (`buildToolAutoSetup`) | Both are optional. With a JDK path, the library exports it as `JAVA_HOME` for Liquibase; without either, Liquibase runs with the Java of the agent. |
| Build | Node.js build (stage 0) | Runs before the Liquibase commands, as for a Gradle service ([chapter 6](#6-build-the-frontend-with-nodejs-first-stage-0)), for example for SQL linters or documentation generators. |
| Unit tests and coverage | Liquibase commands (`tests.unitTests.liquibase.commands`) and Flags | The Unit tests stage runs them, such as `validate` or `status`. Left empty, the library runs `validate`, with the `--changelog-file=` option above when the Flags are empty too, so the stage never skips the Liquibase step. A failing command turns the stage orange. The library records no unit test results for a Liquibase service, and it skips the minimum line coverage unless it finds a JaCoCo XML or LCOV report with measured lines. utPLSQL results and coverage need the database changes. |
| AppScan SAST and DAST | Compile before preparing the IRX (`asoc.doCompile`), Liquibase commands of the compile (`asoc.liquibase.commands`) | The static scan runs no Gradle or Maven compile for a Liquibase service. While the box is ticked, the compile command runs before the IRX is prepared, or the build command when the compile has none, which is `updateSQL` while the Build commands are empty; unticked, no command runs. The IRX holds the files of the Source folder, without its Excluded folders. |
| SonarQube | Liquibase commands (`tools.sonar.liquibase.commands`), Flags (`tools.sonar.liquibase.flags`), Directory (`tools.sonar.liquibase.dir`), SonarScanner version (`tools.sonar.sonarScannerVersion`, Advanced settings) | SonarQube runs last, with `sonar-scanner` on the SQL and PL/SQL files, never with Gradle or Maven: the Jenkins tool `sonar-scanner-cli-<version>` of the SonarScanner version, else the `sonar-scanner` on the path of the agent. The flags and every command other than `sonar` are scanner options, such as `-Dsonar.sources=db` and `-Dsonar.plsql.file.suffixes=.sql,.pks,.pkb`. Without `-Dsonar.sources=`, the scanner analyses its Directory, else the Directory of the build command, else the Source folder. When the root of the workspace holds no `sonar-project.properties`, the stage first writes one there with the defaults of the library ([Supported Stacks and Heuristics](#supported-stacks-and-heuristics)): `sonar.language=sql`, `sonar.sources=db`, an empty `sonar.tests`, the project key, the branch and the other defaults of that list, such as `sonar.java.binaries` and the modules that a `pom.xml` or `settings.gradle` at the root names. The scanner reads that file only while its Directory is empty, because it runs in its Directory, and the `-Dsonar.sources=` of the stage wins over the `sonar.sources` of the file; a `sonar-project.properties` kept at the root of the repository gets only `sonar.branch.name` added when it has none. Without a changelog file these options reach the shell as they are, so a value must not contain a blank. SonarQube reports PL/SQL issues only with a PL/SQL analyzer, such as the one of SonarQube Developer Edition. |
| Nexus IQ | Nexus IQ application and its scan patterns | Scans the files that match the scan patterns, such as JDBC drivers, Liquibase extensions or packaged zip and jar files. A new Liquibase service gets the Nexus IQ application of the service template without a scan pattern, and an application without one cannot be saved: type a pattern, or remove the application. |
| Deployment, UrbanCode Deploy, SSH targets, OpenShift targets | as for every service | The Full and Extended pipelines deploy what the service names there, for example an UrbanCode Deploy component. A Full pipeline on virtual machines needs an UrbanCode Deploy application for DV. |

### Before you add a service with database changes

Four parties prepare a service with database changes. A service without database changes needs none of this.

**The team of the product** provides:

- the path of the changelog file, relative to its search folder, such as `db/changelog-master.xml`;
- the JDBC URL of each database the pipelines deploy to: the test database, RD and QC;
- the Maven group ID of the package in Nexus, such as `com.bbh.orders`.

**The DBA** provides, for each database:

- A schema and a deploy user. The best deploy user is the owner of the schema, or a proxy user that connects as the owner. For a proxy user the DBA runs `ALTER USER ORDERS GRANT CONNECT THROUGH deployer`, and the Jenkins credential holds the user name `deployer[ORDERS]`. A deployment then works as the owner and needs no default schema.
- For a deploy user that is not the owner: the `CREATE ANY` privileges of each kind of object the changelog creates in the schema of the owner, such as `CREATE ANY TABLE`, `CREATE ANY INDEX`, `CREATE ANY SEQUENCE`, `CREATE ANY VIEW`, `CREATE ANY PROCEDURE`, `CREATE ANY TRIGGER` and `CREATE ANY TYPE`, and the `ALTER ANY` and `DROP ANY` privileges of the objects its changesets alter or drop. These privileges reach every schema of the database, which is why the owner or a proxy user is better. The check for invalid objects after each deployment also needs `ALTER ANY PROCEDURE`, `ALTER ANY TRIGGER` and `ALTER ANY TYPE`, and read access to the rows of the schema in `ALL_OBJECTS` and `ALL_ERRORS`. Set the Default schema and the Liquibase schema of the service to the owner.
- `CREATE TABLE` in the Liquibase schema, where Liquibase keeps its tables `DATABASECHANGELOG` and `DATABASECHANGELOGLOCK`.
- For the test database: one test schema for each pipeline, in a database with the utPLSQL framework installed. Two branches or jobs that share a test schema see each other's changes.
- For coverage of code that another schema owns: `CREATE ANY PROCEDURE` for the test user. Code compiled as `NATIVE` has no coverage.
- Network access from the Jenkins agents to the database ports, usually 1521, or 2484 for TCPS.

**The DevSecOps team** sets, in the Library defaults (see [Library defaults for database changes](#library-defaults-for-database-changes)):

- the allowed databases. Until the list allows the host of a database, no service can be saved with its JDBC URL;
- where the agents find Liquibase, the Oracle JDBC driver and utPLSQL-cli;
- the Nexus repositories of the database packages.

**The Jenkins administrator** adds, in the Jenkins folder of the product, one credential of the kind *Username with password* for each database, with the user and the password of its deploy user. The folder holds no production credentials.

### Add a Liquibase service in the wizard

1. In Step 1, choose the product. In Step 2, choose the pipeline. A service with database changes takes the Full, Security, Extended or SAST pipeline. The OSA pipeline (Nexus IQ GoldenFix) takes only Liquibase services without a changelog file: the library runs no Nexus IQ GoldenFix pipeline for database changes.
2. In Step 3, click "Add a service". In a repository with Java and database code, add the Liquibase service first.
3. In General, type the service name, such as `orders-db`. As for every service, the service template fills in the Bitbucket repository URL and the Nexus IQ application. Under Nexus IQ, type the scan pattern of the files Nexus IQ is to scan, or remove the application: an application without a scan pattern cannot be saved.
4. In Build, choose "Liquibase (SQL / PL/SQL)". Its hint reads "The code has changelog files (changelog.xml/yaml/sql) or liquibase.properties". The Liquibase commands get `updateSQL` from the service template. Leave "Set up the build tool automatically" on. Under Advanced settings, type the Source folder: the folder of the Liquibase code, such as `orders-db`, or `.` when the repository holds only the database code.
5. For a service without database changes, give the Liquibase commands their changelog and URL in Flags, under Advanced settings, as [A Liquibase service without database changes](#a-liquibase-service-without-database-changes) describes, leave the Changelog file of Database changes empty, and continue with step 10.
6. For a service with database changes, empty the Liquibase commands of Build: the pipelines check and package the changelog themselves, and a command that stays runs before them and needs its own flags (see [The fields of a service with database changes](#the-fields-of-a-service-with-database-changes)). Open Database changes and type the Changelog file, such as `db/changelog-master.xml`. The other fields of the section appear once it is set, and the Deployment section disappears. For a module of a Gradle or Maven build, also type the Search folder, such as `src/main/resources`.
7. Under "Test database, for the utPLSQL tests", "RD, the lower test region" and "QC, the higher test region", type the JDBC URL and the Credentials ID of each database the pipelines deploy to. Leave a database empty when the pipelines do not deploy to it.
8. To run the utPLSQL tests, tick "Run the utPLSQL tests" under the test database. Type the "Folder of the packages" and the "Folder of the test packages", such as `db/code` and `db/test`.
9. Under "Package and Nexus delivery", type the Group ID, such as `com.bbh.orders`. The Full and Security pipelines need it while "Deliver the package to Nexus" is ticked. While the Library defaults name no Nexus repositories for database packages, the repository fields appear here as well and need values; otherwise they are under Advanced settings.
10. In AppScan SAST and DAST, type the AppScan application ID, as for every service.
11. For the Security, Extended and Full pipelines of a service without database changes, choose the deployment as for every service ([step 3 of chapter 4](#step-3-services)).
12. For the Security and Full pipelines, type the SonarQube project key; left empty, the library uses `com.bbh:<service name>`. A service with database changes is analysed only on a SonarQube server that analyses PL/SQL; otherwise its SonarQube stage is not required.
13. When nothing is missing, click "Add service".

"Read sources / Autofill" under Bitbucket decides the build tool from the files of the repository: before the Changelog file is set, a read sets the build tool it finds there, such as Gradle or Maven in a multi-module build; once it is set, a read keeps the build tool, the commands and the deployment settings of the service and fills in only an empty SonarQube project key.

The wizard checks the database settings while you type. A JDBC URL that the Library defaults do not allow, a test database that is also the RD or QC database, and a QC context filter that selects the test changesets are refused under their field; [When a service with database changes stops](#when-a-service-with-database-changes-stops) lists every message.

Under each service with database changes the list of Step 3 shows "Built with Liquibase (SQL / PL/SQL), deploys its changes to its databases" and its repository; a Liquibase service without database changes shows its deployment target as any service. With the OSA pipeline, Step 3 says "The library runs no Nexus IQ GoldenFix pipeline for a Liquibase service with database changes. Remove these services from this pipeline:" followed by their names, and Next stays disabled.

The Review step warns when a new Liquibase service comes after a Gradle or Maven service of the same repository: "It comes after `<service>` of the same repository, but the services of one repository run in their order, so the database changes reach RD before the application that needs them. Ask the DevSecOps team to move it up in the admin editor." The wizard cannot change the order of saved services.

### A Liquibase service in the admin editor

A new Liquibase service is added in Self-service, as above. The admin editor changes it afterwards, and turns a service the product has into a Liquibase service:

1. Open the product page and click "Edit product", then open the panel of the service.
2. Fill in the service as in [Add a Liquibase service in the wizard](#add-a-liquibase-service-in-the-wizard). The admin editor shows the sections of a Gradle service and Database changes. Once the changelog file is set, it shows General, Build, Database changes, Unit tests and coverage, Test jobs, AppScan SAST and DAST, SonarQube, Nexus IQ, Bitbucket, GoldenFix and Monitoring: a service with database changes has no Deployment, UrbanCode Deploy, SSH targets, OpenShift targets or Flutter section.
3. A service with database changes that delivers its package to Nexus needs its group ID and the Nexus repositories for its Full, Security and Extended pipelines; a service without database changes on virtual machines needs an UrbanCode Deploy application for DV for its Full pipeline.
4. When the service comes after a Gradle or Maven service of the same repository, its panel says "Move this service up, before `<service>`: the services of one repository run in their order, so the database changes reach RD before the application that needs them." Click "Move up" until the note disappears.
5. Click "Save changes". The services of one repository that share a Jenkins job get one combined Jenkinsfile, with their keys in the order of the services.

A service whose changelog file is set keeps its deployment values, hidden and unchecked, so emptying the changelog file brings them back. The settings sent to Jenkins leave them out: a service with database changes writes no `deployTarget`, `appName`, `artifactName`, `baseArtifactName`, `deploy` or `delivery`, and the product page shows no "Deployed to" for it. A service with a Nexus IQ GoldenFix pipeline cannot get a changelog file: delete that pipeline first.

### The fields of a service with database changes

**Build.** A service with database changes keeps the Build section of every Liquibase service, with its Liquibase commands, flags, artifact path and Advanced settings. Those commands run in addition to the database changes: the build command in the Build artifact stage before the offline check, the unit test command in the Unit tests stage before the test deployment, and the AppScan compile command, else the build command, before the IRX. They use the `liquibase` launcher on the path of the agent, not the Liquibase of the Library defaults, and need the flags of [A Liquibase service without database changes](#a-liquibase-service-without-database-changes). The database changes need none of them, so empty the Liquibase commands that a new service gets from the service template, unless the service needs an extra Liquibase command. The auto-resolve of the library leaves a service with database changes alone: it fills in no Liquibase command or flag, no Node.js build and no deployment target, only an empty SonarQube project key with `com.bbh:<service name>`, and the SonarQube stage writes no default `sonar-project.properties` for it, so emptied commands stay empty: the build and the unit test step run only while their commands or their Flags are set, and `validate` when only the Flags are. The library runs no Node.js build for a service with database changes: build a frontend in its Gradle or Maven service.

| Field | Default | Meaning |
|-------|---------|---------|
| Build tool | the build tool of the Library defaults | Choose "Liquibase (SQL / PL/SQL)". |
| Source folder (Advanced) | `.`, the repository root | The folder of the Liquibase code, such as `orders-db`. The AppScan scan and the search folder start from it. Choose it once, before the first deployment: Liquibase records every change under a path that depends on this folder and on the search folder, so a later change makes Liquibase treat every change as new. |
| Set up the build tool automatically | on | Selects a JDK of the Java version of the Library defaults, 17 unless set there, installed on the agent. |
| JDK path | none | Shown while the automatic setup is off, and then required: the absolute path of a JDK 17 or newer on the agent. Liquibase and utPLSQL run with it. |

**Database changes.** The section starts with the changelog; the other fields appear once it is set:

| Field | Default | Meaning |
|-------|---------|---------|
| Changelog file | none | The main Liquibase changelog, relative to the search folder. It ends with `.xml`, `.yaml`, `.yml`, `.json` or `.sql`. Set, it gives the service its database changes; empty, the service builds with its Liquibase commands only. Its path is part of the identity of every change in the database, so it must not change after the first deployment. |
| Search folder | `.`, the source folder | Liquibase looks for the changelog and every file it includes in this folder, relative to the source folder, and reads nothing outside it. Like the changelog path, it must not change after the first deployment. |
| Changelog parameters | none | Values that the changelog uses as `${name}`, one `name=value` per line, such as `app_role=orders_app_role`. They are written into the package, so they must not hold a secret: a name that contains password, passwd, pwd, secret, token, credential, key or user, or that starts with liquibase_, dso_ or jenkins, is refused, as the library refuses such a `${name}` in the changelog. |

Each database has a block of its own: "Test database, for the utPLSQL tests" (`database.test`), "RD, the lower test region" (`database.rd`) and "QC, the higher test region" (`database.qc`).

| Field | Default | Meaning |
|-------|---------|---------|
| JDBC URL | none | The Oracle thin URL of the database, without a user or a password. Leave it empty when the pipelines do not deploy to this database. The forms and the allowed databases are described below the table. |
| Credentials ID | none | The ID of the *Username with password* credential of the deploy user, in the Jenkins folder of the product. Required with the JDBC URL. The portal never sees the password. |

The JDBC URL takes one of four forms:

- `jdbc:oracle:thin:@//rd-db.bbh.com:1521/ORDERS_RD`, a host, a port and a service name;
- `jdbc:oracle:thin:@tcps://qc-db.bbh.com:2484/ORDERS_QC?ssl_server_dn_match=true`, the same over TCPS;
- `jdbc:oracle:thin:@rd-db.bbh.com:1521:ORDERS`, a host, a port and a SID;
- `jdbc:oracle:thin:@(DESCRIPTION=...)`, a connect descriptor.

Several hosts may be separated by commas. TNS aliases, Oracle wallets and IPv6 addresses are not supported. Every host of the URL must be allowed by the Library defaults. The test database must be a database of its own, never the RD or QC database: it receives the test packages.

The test database block also holds:

| Field | Default | Meaning |
|-------|---------|---------|
| Empty the test schema before each deployment | off | Drops every object of the test schema before the changes are installed, so that the changes of other branches do not remain. Tick it only for a schema that holds nothing but the test objects of this service. Needs the JDBC URL of the test database. |
| Run the utPLSQL tests | off | After the changes are installed in the test database, runs the utPLSQL test packages there and reads their results and coverage. Needs the JDBC URL of the test database, with the utPLSQL framework installed. |
| Test suites | every suite of the owner of the tests | The suites or packages to run, separated by commas, such as `orders_tests`. |
| Owner of the tests | the default schema of the test database, else the schema of the database user | The schema that owns the packages and their tests. |
| Folder of the packages | none | Relative to the search folder, such as `db/code`. The folder must exist in the repository. The coverage report then names the source files. |
| Folder of the test packages | none | Relative to the search folder, such as `db/test`. The folder must exist in the repository. SonarQube then treats these files as tests. |
| utPLSQL timeout (minutes) | 30 | How long the tests may take together, from 1 to 240 minutes. |

"Package and Nexus delivery" holds:

| Field | Default | Meaning |
|-------|---------|---------|
| Deliver the package to Nexus | on | Ticked, the Full and Security pipelines upload the zip of the changes to the snapshot repository, the Full and Extended pipelines release it after the release gate, and the Extended pipeline deploys the zip that the last delivery uploaded. Unticked, nothing is uploaded, and each pipeline deploys the changes of its own checkout. |
| Group ID | none | The Maven group ID of the zip in Nexus, such as `com.bbh.orders`. Shown while the package is delivered. The Full, Security and Extended pipelines need it. |
| Artifact ID | the service name | Names the zip and the tag of each deployment, also when the package is not delivered to Nexus. |
| Snapshot repository ID and URL, Release repository ID and URL | the Library defaults | The Nexus repositories of the zip. A field is shown here while the Library defaults have no value for it, and under Advanced settings otherwise. The ID is the server ID in the Maven settings of the agents, which supplies the upload credentials. |

Advanced settings, with the summary "Maven home, contexts, labels, schemas, the checks after a deployment and the options of each database", holds:

| Field | Default | Meaning |
|-------|---------|---------|
| Maven home | `mvn` on the path of the agent | Shown while the package is delivered. The folder that holds `bin/mvn`, which uploads and fetches the zip. |
| Oracle version | 19.0 | The Oracle version that the offline check of the changelog assumes. Use the version of RD and QC, such as 19.0 or 23.0. |
| Contexts | `!test` | The Liquibase context filter of RD and QC. `!test` leaves out the changesets with the context `test`, which only the test database receives. QC must never receive them. |
| Labels | every label | A Liquibase label filter for every deployment. |
| Lock wait (minutes) | 5 | How long a deployment waits for another deployment to release the Liquibase lock of the database, from 0 to 60 minutes. |
| Default schema | the schema of the database user | The schema of the objects that the changes name without a schema. Every step that connects to a database uses it. |
| Liquibase schema | the default schema | The schema of the tables in which Liquibase records the deployed changes and its lock. Every step that connects to a database uses it. |
| Require a rollback for every change | off | Ticked, the Build artifact stage checks that every change can be rolled back, and a change without a working rollback turns the stage orange. |
| Tag each deployment | on | After a deployment that applied changes, tags the RD or QC database with the artifact ID and the version. A DBA can roll the database back to a tag by hand. The rollback undoes the changes after the tag, newest first, and stops with an error at the first change that has no rollback; the changes it undid before that stay undone. So give every change a rollback, an empty one for PL/SQL code, which then keeps its new version, and tick "Require a rollback for every change" to have this checked. |
| Check for invalid objects after a deployment | on | After each deployment, lists the invalid PL/SQL objects of the schema. An object that the deployment made invalid fails the stage; objects that were invalid before it are only listed. |
| Recompile invalid objects first | on | Before the check, recompiles the invalid objects of the schema with their own compiler settings, so that only the objects that stay invalid are listed. |
| Objects the check ignores | none | One object name per line, at most 50, such as an old view that is invalid on purpose. |
| Files the static checks ignore | none | One path per line, relative to the search folder, at most 50. The checks for passwords and unsafe commands still read these files. |

Under Advanced settings each database has its options too, under the same headings `database.test`, `database.rd` and `database.qc`:

| Field | Default | Meaning |
|-------|---------|---------|
| Contexts | `test` for the test database; the Contexts of the service for RD and QC | The context filter for this database. QC must not select `test`. |
| Labels | the Labels of the service | |
| Default schema | the value of the service | |
| Liquibase schema | the value of the service | |
| Changelog parameters | none | Values for this database only. A name set here replaces the value of the service for this database. |
| Timeout (minutes) | 30 | How long each step that connects to this database may take, from 1 to 240 minutes. |

**The other sections.**

- **Unit tests and coverage**: the Liquibase command of the unit tests is optional. The test results and the coverage of the service are those of utPLSQL: the "Test results", "Coverage reports" and Cypress fields are not read for a service with database changes.
- **Test jobs**: as for every service, without the "Required" box: a test stage without jobs is not required, so it never turns the run orange. A stage that was not required before the changelog file was set runs its jobs too.
- **AppScan SAST and DAST**: the static scan reads the source files without a compile step. AppScan does not scan files with the extensions `.prc`, `.fnc`, `.trg`, `.vw`, `.tps`, `.tpb`, `.typ` and `.bdy`; the console lists them, and SonarQube still analyses them. Leave "Run DAST against the deployed application" off: a database has no web application, and the DAST stage is not required while it is off.
- **SonarQube**: type the project key; left empty, the library uses `com.bbh:<service name>`. The SonarQube stage runs `sonar-scanner` when the server analyses PL/SQL, and is not required otherwise. The pipelines add the source folder of the package, the file suffixes, the test folder and the utPLSQL reports; the Flags of the SonarQube command win over them, such as `-Dsonar.sources=`. Leave the Directory of the SonarQube command (Advanced) empty, or set it to `.` or to a folder that holds the package folder and, while the utPLSQL tests run, the Folder of the test packages: `sonar-scanner` runs in that folder and SonarQube analyses only the files under it, so the portal refuses a folder that leaves out either. The pipelines ask SonarQube for its languages with the server token of the Jenkins installation, or with the Scanner credentials ID (`tools.sonar.credentialsId`) that replaces it. When the server needs a login for that and the installation has no token, set the Scanner credentials ID; the Token credentials ID is used only for the vulnerability counts.
- **Nexus IQ and GoldenFix**: Nexus IQ is not required, because SQL and PL/SQL have no dependency components, unless the Nexus IQ application of the service names scan patterns of its own. Without a Nexus IQ scan GoldenFix has nothing to raise. Remove the Nexus IQ application that the service template fills in, unless the repository holds files that Nexus IQ is to scan.
- **Bitbucket and Monitoring**: as for every service.

### What the pipelines do with a Liquibase service

**Without database changes**, a Liquibase service runs the stages of a Gradle service, with Liquibase in place of Gradle: the Node.js build and the Liquibase build command in Build artifact, the Liquibase unit test command in Unit tests, Nexus IQ with GoldenFix, the AppScan static scan after the compile command, SonarQube last, the Nexus delivery and deployment stages as its Deployment section sets them, the test jobs and DAST. The table of [A Liquibase service without database changes](#a-liquibase-service-without-database-changes) gives the details.

**With database changes** the stages do this:

| Stage | What happens for a service with database changes | Full | Security | Extended | SAST |
|-------|---------------------------------------------------|------|----------|----------|------|
| Monitor source changes | Checks the settings of the service and, in the Full and Security pipelines, that the changelog file and the utPLSQL folders exist. A wrong setting stops the run with one line for each problem, which names its key. A Windows agent stops the run too. | yes | yes | yes | yes |
| Build artifact | Runs the Liquibase build command first when the service has one. In the Full and Security pipelines it then checks the changelog offline, runs the static checks of the source files, writes the SQL that RD and QC would receive, builds the zip and checks the zip offline; with "Require a rollback for every change" it also checks the rollbacks. It archives the zip, the SQL and the findings. In the SAST pipeline nothing is packaged, and the stage is not required without a build command. | yes | yes | | yes |
| Unit tests | Runs the Liquibase unit test command first when the service has one. With a test database, installs the changes there with the context `test`, after emptying the schema when "Empty the test schema" is ticked; with utPLSQL, runs the tests and reads their results and coverage, which must reach the minimum line coverage. Without a test database or without utPLSQL, the coverage is not required. | yes | yes | | |
| Dependencies scan (Nexus IQ) | Not required, unless the Nexus IQ application of the service names scan patterns of its own. | yes | yes | | |
| SAST (AppScan) | Runs the AppScan compile command, else the build command, when the service has one and "Compile before preparing the IRX" is ticked, then scans the source files without a compile step. | yes | yes | | yes |
| SCA (SonarQube) | Runs last. Runs the SonarScanner when the SonarQube server analyses PL/SQL, with the project key of the service, else `com.bbh:<service name>`; otherwise not required. | yes | yes | | |
| Nexus delivery (Static analysis passed) | Uploads the zip to the snapshot repository. Not required while "Deliver the package to Nexus" is unticked. | yes | yes | | |
| Lower test region deployment | Deploys to RD in place of the deployment of the service: lists the pending changes, runs the update with the contexts of RD, checks for invalid objects, checks that nothing is left pending and tags the database. Not required without an RD JDBC URL. | yes | | yes | |
| Regression, Smoke, Performance tests | The test jobs of the service; not required without jobs. | yes | | yes | |
| DAST (AppScan) | Not required while "Run DAST against the deployed application" is off. | yes | | yes | |
| Nexus delivery - Safe Artifact | After the release gate allows it, uploads the same zip to the release repository. | yes | | yes | |
| Higher test environment deployment | Deploys to QC as to RD, only with the run parameter `DEPLOY_HIGHER_ENV` and after the release gate allows it. Not required without a QC JDBC URL. | yes | | yes | |

- **Security** runs up to the snapshot delivery and can then start its Extended pipeline, as for every service.
- **Extended** fetches the zip that its Security pipeline delivered last, deploys exactly that zip to RD and QC, and releases it. With "Deliver the package to Nexus" unticked, it packages the changes of its own checkout instead.
- **SAST** checks the settings and runs the static scan. Its agents need Liquibase only when the service has a Liquibase build or compile command.
- **Nexus IQ GoldenFix** is refused for a service with database changes: the API answers 409 Conflict, and the wizard asks you to remove the service from the pipeline.

In a run of several services, a stage is not required only when it is not required for every service of the run.

**The version and the package.** Each run that packages the changes gives them a version made of the build number and the UTC time of the build, such as `341-20261031-101500`. The zip is named `<artifact ID>-<version>.zip`, such as `orders-db-341-20261031-101500.zip`. The snapshot delivery uploads it as `com.bbh.orders:orders-db:341-20261031-101500-SNAPSHOT`, the release delivery as `com.bbh.orders:orders-db:341-20261031-101500`, and the tag of RD and QC is `orders-db-341-20261031-101500`. The zip holds the first folder of the changelog path, `db` for `db/changelog-master.xml`, or the whole search folder when the changelog has no folder. It holds no `liquibase*.properties` file. At its root it holds the manifest `dso-deploy.properties`, which names the changelog, the context filter, the label filter and the schemas of QC, and the names of the changelog parameters. The manifest holds no URL, user or password.

**What the delivery needs.** While "Deliver the package to Nexus" is ticked, each pipeline type needs:

| Pipeline | Group ID | Snapshot repository ID and URL | Release repository ID and URL |
|----------|----------|--------------------------------|-------------------------------|
| Full | required | required | required |
| Security | required | required | not needed |
| Extended | required | required, to fetch the delivered zip | required |
| SAST | not needed | not needed | not needed |

Each repository value is taken from the service, else from the Library defaults. The form names the first missing item under its field: "Add the group ID of the package, or untick Deliver the package to Nexus: the Full pipeline delivers it", or "Add the snapshot repository ID, set it in the Library defaults (Liquibase database changes), or untick Deliver the package to Nexus". A save through the API is refused with 409 Conflict and, for example, "Service orders-db delivers its database package to Nexus in the Full pipeline but has no group ID. Set it under Database changes, or untick Deliver the package to Nexus".

### Rules for the changelog of a service with database changes

The pipelines deploy what Liquibase Community deploys. The library guide explains each rule in its chapter 14, "Writing a changelog for PL/SQL".

1. Put one PL/SQL unit in each file, deployed by a `sqlFile` changeset with `splitStatements="false"` and `stripComments="false"`, and end the file with a `/` on a line of its own. A file with the package specification and body together also works with `endDelimiter="\n/"`.
2. Mark the changesets of code objects (packages, views, triggers, types) `runOnChange="true"` and write the code as `CREATE OR REPLACE`. A change of white space only does not run the changeset again. Oracle refuses to replace a type that a table uses (ORA-02303): leave the source of such a type as it is and change the type with `ALTER TYPE ... CASCADE` in a new changeset.
3. Write tables in formatted SQL, one DDL statement for each changeset, each with a `--rollback`. Oracle commits each DDL statement on its own, so a changeset with two of them that fails halfway is left half applied. Never edit an applied changeset: add a new one.
4. A formatted SQL changeset that holds a PL/SQL unit needs `splitStatements:false` and `stripComments:false` on its `--changeset` line. Formatted SQL removes comments by default, and the utPLSQL annotations are comments.
5. Views and plain SQL keep the default splitting.
6. Use no SQL*Plus commands, such as `SET`, `SHOW ERRORS`, `@file`, `PROMPT` or `EXIT`.
7. `includeAll` does not pick up `.pks`, `.pkb`, `.vw` or `.trg` files. Give every code file a `sqlFile` changeset.
8. Give the test packages `context="test"`. RD and QC use the filter `!test`, and QC must not deploy them.
9. Keep the identity of every change from the first deployment on: the changelog path relative to the search folder, a `logicalFilePath` and the format of the main changelog must not change afterwards.
10. Write a main changelog that includes other files in XML, YAML or JSON. Liquibase Community has no `include` in formatted SQL.
11. Give code changesets an empty `<rollback/>`, so that the check of "Require a rollback for every change" works. A rollback then leaves the new code in place.
12. Put no password and no agent commands in a changeset. Values that differ between databases are changelog parameters, written `${app_role}` in the changelog.
13. `runAlways` changesets, such as grants and synonyms, run on every deployment, so every deployment is tagged.

The Build artifact stage checks the source files for most of these rules. Each finding is one line of the console and of the archived file `static-checks.txt`, and the findings turn the stage orange; "Files the static checks ignore" names files to leave out. A password, an `executeCommand` or a `customChange` in a changeset, or a `${name}` whose name looks like a secret or a variable of the agent (as for the Changelog parameters), stops the run.

### The first deployment to an existing schema

The first deployment to a schema that already holds the objects of the changelog fails: `CREATE TABLE` of a table that exists ends with ORA-00955. Choose one of two ways before that deployment:

- **The DBA marks the changes as applied, once, for each database.** The DBA runs `changelog-sync` (or first `changelog-sync-sql`, to read what it records) with the delivered zip as the search path, and with the changelog and the contexts of the manifest `dso-deploy.properties` in the zip, as in [Production deployments from the package](#production-deployments-from-the-package).
- **The table changesets skip existing tables.** Give each table changeset a precondition that holds only while the table is missing. Liquibase then records the changeset as applied when the table exists. In a formatted SQL changeset, put `--preconditions onFail:MARK_RAN` and `--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM all_tables WHERE owner = 'ORDERS' AND table_name = 'ORDERS'` on the two lines after the `--changeset` line. In an XML changeset, use `<preConditions onFail="MARK_RAN"><not><tableExists tableName="ORDERS"/></not></preConditions>`. The check names the owner of the schema, since the deploy user may be another user.

The pipelines never run `changelog-sync`.

### A repository with Java, Node.js and a database

The product `ORDERSGRADLE` keeps a Gradle multi-module build in one repository. The module `orders-db` holds the changelog `orders-db/src/main/resources/db/changelog/db.changelog-master.xml`, and Node.js builds the frontend in `frontend`. The product has two services in this order:

1. `orders-db`: Liquibase (SQL / PL/SQL), Source folder `orders-db`, Search folder `src/main/resources`, Changelog file `db/changelog/db.changelog-master.xml`, no Liquibase commands.
2. `orders-app`: Gradle, Source folder `.`, Excluded folders `orders-db`, Node.js build of `frontend`.

The settings sent to Jenkins hold, shortened:

```yaml
projects:
  orders-db:
    buildTool: liquibase
    sourceDir: orders-db
    buildToolAutoSetup: true
    tools:
      sonar:
        projectKey: bbh-orders-db
      nexusIq:
        serverUrl: https://tools.bbh.com/IQ
        credentialsId: nexusiqP
    dast:
      enabled: false
    database:
      changelogFile: db/changelog/db.changelog-master.xml
      searchPath: src/main/resources
      package:
        groupId: com.bbh.orders
      test:
        url: jdbc:oracle:thin:@//dev-db.bbh.com:1521/ORDERS_CI
        credentialsId: orders-db-test
        utplsql:
          enabled: true
          sourcePath: db/changelog/code
          testPath: db/changelog/test
      rd:
        url: jdbc:oracle:thin:@//rd-db.bbh.com:1521/ORDERS_RD
        credentialsId: orders-db-rd
      qc:
        url: jdbc:oracle:thin:@//qc-db.bbh.com:1521/ORDERS_QC
        credentialsId: orders-db-qc
  orders-app:
    buildTool: gradle
    deployTarget: vm
    sourceDir: .
    excludedDirs: orders-db
    build:
      gradle:
        tasks:
        - clean
        - build
      node:
        enabled: true
        dir: frontend
```

The service `orders-db` has no `deployTarget`, `deploy` or `delivery` settings and no `build.liquibase` command, and `orders-app` keeps every setting of a Gradle service, its UrbanCode Deploy application included. Both services name the same Bitbucket repository, so they share one Jenkins job and one combined Jenkinsfile, with the key of `orders-db` first:

```groovy
@Library('DevSecOpsJenkinsLibrary') _

devSecOpsPipeline(pipelineKeys: [
    '<pipeline key of orders-db>',
    '<pipeline key of orders-app>',
])
```

A Full run then builds and tests both services, scans both, deploys the database changes to RD and then the application, and releases both after the release gate.

The product `ORDERSMAVEN` keeps independent folders: `orders-db` with the YAML changelog `orders-db/changelog-master.yaml`, a Maven API in `api` and its frontend in `web`. Its services are `orders-db` (Liquibase, Source folder `orders-db`, Changelog file `changelog-master.yaml`, no Liquibase commands) and `orders-api` (Maven, Source folder `.`, Excluded folders `orders-db`, Directory `api`, Node.js build of `web`), in this order. That changelog has no folder, so the zip holds the whole folder `orders-db`. The service `orders-api` writes `build.maven.dir: api`: Maven runs in the folder that holds the `pom.xml`. The AppScan scope of `orders-api` is the repository without `orders-db`, so `api` and `web` are scanned once by `orders-api`, and the Liquibase code once by `orders-db`.

The product `ORDERSDB` of layout (a) is one service, `orders-db`, with the Source folder `.`. The file [examples/config/orders-db-full.yaml](../examples/config/orders-db-full.yaml) holds its Full pipeline settings, the Library defaults of the database changes included.

### Database credentials stay in Jenkins

- The portal stores only the credentials IDs of the databases. It has no field for a user or a password.
- A JDBC URL with a user or a password, such as `jdbc:oracle:thin:scott/tiger@//rd-db.bbh.com:1521/ORDERS_RD` or one with `password=`, is refused when the product is saved.
- No message of the portal repeats a JDBC URL, a changelog parameter value or a credentials ID.
- Changelog parameters are written into the package, so a name that looks like a secret or a variable of the agent is refused.
- The import of a devsecops_config.yaml never takes a database password, a JDBC URL with a user or a password, or a production database; see [chapter 10](#10-import-a-devsecops_configyaml-and-copy-a-service).
- The pipelines pass the password to Liquibase and utPLSQL without writing it to the console, the report or the archived files.

### Library defaults for database changes

The section "Liquibase database changes" of the Library defaults page has five blocks. Every value applies to every service with database changes. A tool left empty is taken from the path of the agent. The tools serve the steps of the database changes only: the Liquibase commands of a service, with or without database changes, run the `liquibase` on the path of the agent.

| Block | Field | Meaning |
|-------|-------|---------|
| Liquibase | Liquibase folder on the agent | The folder that holds the `liquibase` launcher, such as `/opt/liquibase/4.33.0`. It wins over the download. |
| Liquibase | Java version | The JDK version that a service with database changes and automatic build tool setup gets, from 17 to 25. Empty: 17. |
| Liquibase | Liquibase download, Its SHA-256 | The Nexus address of a Liquibase `.tar.gz`, `.tgz` or `.zip`, and the 64 lower-case hexadecimal digits of its SHA-256. A file with another checksum is deleted and the run stops. |
| Oracle JDBC driver | Driver on the agent | The absolute path of an `ojdbc11` or `ojdbc17` jar. It wins over the download. Liquibase 5 and a trimmed Liquibase 4.33 need it. |
| Oracle JDBC driver | Driver download, Its SHA-256 | The Nexus address of the driver jar and its SHA-256. |
| utPLSQL | utPLSQL-cli folder on the agent | The folder that holds `bin/utplsql`. Only services that run utPLSQL tests need utPLSQL-cli 3.2.2. |
| utPLSQL | utPLSQL-cli download, Its SHA-256 | The Nexus address of `utPLSQL-cli.zip` and its SHA-256. |
| Allowed databases | Allowed databases | The databases the pipelines may deploy to, one per line. An empty list allows none. |
| Nexus repositories of the database packages | Snapshot repository ID and URL, Release repository ID and URL | Where the Full, Security and Extended pipelines upload and fetch the zips, for every service that names none of its own. |

**Which Liquibase.** Installing Liquibase 4.33.0 on the agents is recommended. Its core is under the Apache-2.0 licence, but its download also holds commercial components under the Liquibase Pro licence (`internal/lib/liquibase-commercial.jar` and the folder `internal/extensions`) and JDBC drivers under their own licences. A trimmed 4.33.0 removes the commercial components and the bundled drivers and keeps `LICENSE.txt` and the folder `licenses`; it then needs the Oracle JDBC driver of the Library defaults. Liquibase 5.0 is under the Functional Source License FSL-1.1-ALv2, which becomes Apache-2.0 two years after each release: internal use is allowed, offering Liquibase itself as a competing product is not. Use Liquibase 5.0 only after the BBH open-source office has accepted FSL-1.1-ALv2. It ships no JDBC driver, so it needs the Oracle JDBC driver too. utPLSQL-cli is under Apache-2.0, and the Oracle drivers under the Oracle Free Use Terms and Conditions.

| File | SHA-256 |
|------|---------|
| Liquibase 4.33.0, `.tar.gz` from GitHub | `689acfcdc97bad0d4c150d1efab9c851e251b398cb3d6326f75e8aafe40ed578` |
| Liquibase 5.0.4, `.tar.gz` from GitHub | `bb08638d70dddd6af8cca6e033148576f8214b5996831b1f8864eb3528f4cfce` |
| utPLSQL-cli 3.2.2, `utPLSQL-cli.zip` from GitHub | `15a3addd921b7f2e415537b47c18a4a9d3e0b70ff0e403943fd4c03b0ba02006` |
| ojdbc11 23.26.4.0.0, jar from Maven Central | `df977e9291499cd4ceee7d577462c285987dd2ad0216637c0865eb98956a9e6e` |

**How the downloads reach Nexus.** The Jenkins agents reach only the BBH network. The DevSecOps team therefore downloads the release assets of Liquibase and utPLSQL-cli from GitHub and the driver jar from Maven Central, and uploads them to a raw hosted Nexus repository, for example as `https://tools.bbh.com/nexus/repository/raw-tools/utplsql/utPLSQL-cli/3.2.2/utPLSQL-cli.zip`. It enters the Nexus address and the SHA-256 of the original file, which the copy in Nexus keeps. A trimmed 4.33.0 is a new file with its own SHA-256, computed with `sha256sum liquibase-4.33.0-trimmed.tar.gz`.

**The allowed databases.** Each line is a host or a host and a service, such as `rd-db*.bbh.com` or `qc-db.bbh.com/ORDERS_QC`. In a line, `*` stands for any run of letters, digits, dots and hyphens. The comparison ignores upper and lower case. A JDBC URL is allowed when every host of the URL matches a line, and that line names no service or names the service of the URL.

| Lines | JDBC URL | Allowed |
|-------|----------|---------|
| `rd-db*.bbh.com` | `jdbc:oracle:thin:@//RD-DB1.bbh.com:1521/ORDERS_RD` | yes |
| `qc-db.bbh.com/ORDERS_QC` | `jdbc:oracle:thin:@//qc-db.bbh.com:1521/ORDERS_RD` | no: another service |
| `rd-db1.bbh.com` | `jdbc:oracle:thin:@rd-db1.bbh.com:1521,rd-db2.bbh.com:1521/ORDERS` | no: `rd-db2` is not allowed |
| `*.rd.bbh.com` | `jdbc:oracle:thin:@(DESCRIPTION=(ADDRESS=(PROTOCOL=TCPS)(HOST=a.rd.bbh.com)(PORT=2484))(CONNECT_DATA=(SERVICE_NAME=ORDERS)))` | yes |
| none | any | no |

The portal checks every JDBC URL against the list when a product is saved, and the library checks it again at every run. The list is a guard against mistakes, not an access control: an IP address or a name that is not listed is refused, but a listed name that points to production is not detected. The real control is that the Jenkins folder of a product holds no production credentials. A line removed later is not checked against the saved services at that moment: the next run of such a service stops, and the next save of its product is refused.

### A service with database changes in a Jenkinsfile without a key

A Jenkinsfile without a key reads devsecops_config.yaml from the repository and takes the Library defaults from the copy kept in the library (see [A Jenkinsfile without a key](#a-jenkinsfile-without-a-key)). That copy holds the block of Liquibase database changes with empty values in this release. Until the DevSecOps team ships the allowed databases in a library release, a service with database changes and without a key therefore cannot deploy to any database. Such a service needs:

- no `database.test`, `database.rd` or `database.qc` block. Remove them from the downloaded file: a JDBC URL that the copy does not allow stops the run at its start. Without them, the deployment stages are not required;
- Liquibase, and utPLSQL-cli when tests run, on the path of the agent, or `tools.liquibase`, `tools.oracleJdbc` and `tools.utplsql` added by hand under the service in the file;
- the Nexus repositories under the service: type them in the service before you download the file, or untick "Deliver the package to Nexus".

The smallest `projects:` part for the Full or Security pipeline, before any database is allowed, is:

```yaml
projects:
  orders-db:
    appId:     "<AppScan application id>"
    buildTool: liquibase
    javaPath:  /usr/lib/jvm/java-17-openjdk        # or buildToolAutoSetup: true
    database:
      changelogFile: db/changelog-master.xml
      package:
        groupId: com.bbh.orders
        snapshotRepository: {id: bbh-db-snapshots, url: "https://tools.bbh.com/nexus/repository/db-snapshots"}
        releaseRepository:  {id: bbh-db-releases,  url: "https://tools.bbh.com/nexus/repository/db-releases"}
```

The SAST pipeline needs only `appId`, `buildTool`, `javaPath` or `buildToolAutoSetup` and `database.changelogFile`. Without Nexus, `database.package.nexusDelivery: false` replaces the group ID and the repositories.

### Production deployments from the package

The pipelines never deploy to production. A DBA deploys the released zip by hand, following the runbook in chapter 14 of the library guide, "Production (by hand, outside the library)":

1. From the release repository in Nexus, download the release zip of the version that QC received.
2. Take the manifest out of the zip into the same folder, and check what is pending:

```bash
unzip orders-db-341-20261031-101500.zip dso-deploy.properties
liquibase --defaults-file=dso-deploy.properties --search-path=orders-db-341-20261031-101500.zip --url=<URL> --username=<USER> --password=<PASSWORD> status --verbose
```

3. Run `update-sql` with the same options and attach its output to the change ticket.
4. After the approval, run `update`, then `tag` with the artifact ID and the version.

Set the production values of the changelog parameters that the manifest lists. The changelog path and the search folder must be exactly those of the manifest, or Liquibase treats every change as new.

### When a service with database changes stops

The portal refuses the settings that the pipelines would refuse. While you type, the form shows the problem under its field, in most cases with the text below starting with a capital letter. A save through the API answers with the field and the text.

| Message | Field | What to do |
|---------|-------|------------|
| "is required once a database setting or database is set" | Changelog file | Type the path of the changelog, or remove the other database settings. The form hides them while the changelog file is empty; an import or a request through the API may still carry them. |
| "has no folder and the search root is the repository root: put the changelog in a folder, or set the search folder or the source folder to the folder of the changelog" | Changelog file | The zip would hold the whole repository. A leading `./` does not count as a folder. Do one of the three. |
| "set the JDK path or enable automatic build tool setup: Liquibase and utPLSQL need Java 17 or newer" | JDK path | Tick "Set up the build tool automatically", or type the path of a JDK 17 or newer. |
| "must not contain a user or a password: keep them in the Jenkins credentials of the credentials ID" | JDBC URL | Remove the user and the password from the URL. |
| "must be an Oracle thin URL: jdbc:oracle:thin:@//host:1521/SERVICE, @host:1521:SID, @tcps://host:2484/SERVICE?ssl_server_dn_match=true or @(DESCRIPTION=...)" | JDBC URL | Use one of these forms. TNS aliases and wallets are not supported. |
| "is required with the JDBC URL: the ID of the Jenkins credentials of the database user" | Credentials ID | Type the ID of the *Username with password* credential. |
| "is set without a JDBC URL" | Credentials ID | Type the JDBC URL, or empty the credentials ID. |
| "is also the URL of the RD or QC database: the test database receives the test packages and must be a database of its own" | JDBC URL of the test database | Ask the DBA for a test schema of its own. |
| "deploys the test changesets: QC needs a context filter such as "!test"" | Contexts of the service or of QC | Leave both empty, or use a filter that leaves out `test`. |
| "needs the JDBC URL of the test database" | Run the utPLSQL tests, Empty the test schema before each deployment | Type the JDBC URL of the test database, or untick the box. |
| "must be "." or a relative path inside the repository, without ".."" | Source folder (Advanced), Search folder, Directory of the SonarQube command (Advanced) | Type `.` or a folder of the repository, such as `db` or `orders-db/src`: folder names of letters, digits, `.`, `_` and `-`, separated by `/`. Blanks and other characters are refused too, and so are `..`, a leading `/` and a `/` at the end. While the Source folder or the Search folder is refused, the portal does not compare the Directory with the package folder and the Folder of the test packages. |
| `does not hold the package folder <folder>: sonar-scanner runs in that folder, and SonarQube analyses only the files under it: ...`, `does not hold the folder of the test packages <folder>: ...`, `does not hold the package folder <folder> and the folder of the test packages <folder>: ...` | Directory of the SonarQube command (Advanced) | The message names each folder that the Directory leaves out, from the repository root: the first folder of the changelog path inside the search root, or the Folder of the test packages inside the search root while the utPLSQL tests run. The search root is the Search folder inside the Source folder. Set the Directory to a folder that holds both, such as `db` for `db/changelog-master.xml` and `db/test`, or empty it. |
| "is set, but the Library defaults allow no database yet: ..." | JDBC URL | Ask the DevSecOps team to fill in the allowed databases. |
| "names a database that the Library defaults do not allow: ..." | JDBC URL | Check the host and the service, or ask the DevSecOps team to allow the database. |
| "each line must be name=value, ..." | Changelog parameters | Start each name with a lower-case letter, and use only lower-case letters, digits, `_` and `.`. |
| "holds a name that looks like a secret or a variable of the agent, ..." | Changelog parameters | Rename the parameter, such as `app_role` for `app_user`, and use the new name in the changelog. Keep a secret in a Jenkins credential. |
| "holds a value that is not printable ASCII of at most 500 characters, ..." | Changelog parameters | Use plain ASCII without blanks at the start or the end and without `${`. |
| `Service <service> delivers its database package to Nexus in the <type> pipeline but has no <item>` | the save | Set the item under Database changes or in the Library defaults, or untick "Deliver the package to Nexus". |
| `Service <service> is a Liquibase service with database changes, for which the library runs no Nexus IQ GoldenFix pipeline` | the save | Choose another pipeline type, or delete the Nexus IQ GoldenFix pipeline before you set the changelog file. |

The library checks the settings again when a pipeline starts, together with what the portal cannot see: whether the changelog file and the utPLSQL folders exist in the checkout, and whether the allowed databases have changed. Its messages, and the messages of Liquibase and utPLSQL, are explained in chapter 14 of the library guide, under "Troubleshooting". [Chapter 24](#24-troubleshooting) of this guide describes the portal refusals in more detail.

## 8. Shared version catalogs and the combined Jenkinsfile

A multimodule repository often holds several services that share one list of dependency versions. That list is a version catalog. GoldenFix raises a version there once, for every service. It verifies a Gradle catalog in the builds that use it, and a Maven pom in the aggregator pom that builds it with the poms that use it.

### What GoldenFix finds by itself

You do not need to list these files:

- Gradle version catalogs: `gradle/libs.versions.toml` and any other `*.versions.toml` file.
- The catalogs that `settings.gradle` or `settings.gradle.kts` imports with `from(files(...))` in `versionCatalogs { }`, under any name, and the `version()` and `library()` entries written there.
- The files that `apply from:` names, such as `gradle/dependencies.gradle` with `ext.versions = [...]`.
- Gradle `java-platform` modules with their `constraints`.
- Maven parent poms (through `relativePath`) and BOM poms imported with `<scope>import</scope>` inside the repository, when they are named `pom.xml`.

### When to list a catalog

Use the field "Shared version catalogs" in the GoldenFix section of the service. Write one path per line, relative to the repository root. `*` matches within one folder and `**` matches across folders, for example `catalog/*.toml`. A leading `./` is dropped. Name a file, not its folder: a path that ends in `/` is refused, also in an imported file. List a file only when GoldenFix misses it, for example a parent or BOM pom with another file name, such as `platform/bom.xml`. A listed `.toml` file is read as a Gradle catalog, an `.xml` file as a Maven pom, and any other file as a Gradle build file. A listed TOML file that no `settings.gradle` imports is used by no build, so it is raised without verification. The field belongs to the service: it is kept whether the GoldenFix policy is inherited or overridden. It renders as `goldenFix.versionCatalogs`.

A listed path that matches nothing gives the run note `version catalog <path> not found in the repository`. A path that leaves the repository gives `version catalog <path> is outside the repository`.

### External version catalog repository

When version catalog files or BOMs are maintained in an external Bitbucket or Git repository shared across multiple projects, configure the repository in the GoldenFix section:

- `goldenFix.versionCatalogRepo.url`: The browser or clone address of the repository that holds the shared version catalog files or Gradle/Maven BOMs.
- `goldenFix.versionCatalogRepo.credentialsId`: The Jenkins credential used to sign in and push dependency updates to the external repository. Left empty, GoldenFix uses the credential configured in the Bitbucket (SCM) section.
- `goldenFix.versionCatalogRepo.branch`: The branch of the external catalog repository to check out, upgrade and open pull requests against. Left empty, the library reads the repository from `master`.
- `goldenFix.versionCatalogRepo.path`: The relative path to the catalog file or directory within the external repository (for example `catalogs/libs.versions.toml`).

GoldenFix checks out the external catalog repository into an isolated workspace directory, applies version upgrades to the specified catalog, verifies the changes, and submits pull requests directly to the external repository.

### What the pull request contains

- The version is raised in the catalog, once. A declaration of the same dependency elsewhere is raised to at least the catalog version. The pull request lists it as `declared outside the catalog <file> (<alias>)`, so that reviewers can move it into the catalog.
- The report, the pull request description and the commit message name the catalog file and the alias.
- A changed catalog is verified in each Gradle build that uses it. A catalog that no build uses is logged as `GoldenFix: no Gradle build found for <file> - not verified`.
- A changed parent or BOM pom is verified in the folder of the multi-module pom whose modules reach it and a pom that uses it. Without such an aggregator, GoldenFix builds the root `pom.xml`, or else the shared pom alone, so the poms that use it are not built.
- A dependency that a BOM or a platform manages gets the reason `managed by BOM g:a:v imported in <file>: raise the BOM or add an override to the catalog`.

### One Jenkins job for each repository

Services that share a repository and a catalog should run in one Jenkins job. One GoldenFix pull request then covers the whole repository. Two jobs of one repository that run in the same minute compute the same branch name, and the second job fails with `[GOLDENFIX] The branch <branch> already exists in <repository> - another GoldenFix job of this repository ran in the same minute; run one GoldenFix job for all services of a repository (pipelineKeys)`.

The library takes the Jenkins agents of a run from the first key, so only pipelines that run on the same agents share a job. The portal treats pipelines as one job when they have the same repository, pipeline type, Jenkins agents and Jenkins job:

- The pipelines that one save starts for the services of a repository get one Jenkins job, the job of the first of them. A new pipeline joins a job that two or more pipelines of its type, repository and agents run in already. Otherwise it gets the job of the service template, so the services of a product that run in jobs of their own keep doing so. Both need a Jenkins job in the service template: without one, a new pipeline gets no Jenkins job and a Jenkinsfile of its own.
- The product page shows a notice for each repository and pipeline type whose pipelines share one job. It names the services and offers "Show the Jenkinsfile". The Jenkinsfile item of each of these pipelines and the pipeline page show the same combined Jenkinsfile. A pipeline with a job of its own keeps its own Jenkinsfile.
- The Next steps of the Self-service wizard show one Jenkinsfile for the services whose pipelines share a job and ask for one Jenkins job for each Jenkinsfile.
- To combine services that run in jobs of their own, give their pipelines the same Jenkins job with "Edit pipeline settings" and put the combined Jenkinsfile into the repository. The More menu of a pipeline offers it as "Jenkinsfile for several services" when other services have a pipeline of the same type. When their Jenkins agents differ, the dialog warns that the job runs every service on the agents of the first key.

Pipeline Monitoring shows the runs of a shared job under the service of the first key: the library reports every run with the monitoring project tag of that service. To see the runs on the other services too, give them the same Project tag (Monitoring section) and the shared job as the Jenkins job of their pipelines. With a shared tag, the portal matches the runs to a pipeline by its Jenkins job, so each pipeline of the group then shows the runs of the shared job.

The report of a run does not depend on the tag: the library posts it to the portal once for each key of `pipelineKeys`, so the page of every pipeline of the shared job shows the report of the run. See [Execution Report](#execution-report-pipeline-reporthtml).

The combined Jenkinsfile passes every key in `pipelineKeys`. The first key belongs to the primary service:

```groovy
@Library('DevSecOpsJenkinsLibrary') _

devSecOpsNexusIqGoldenFixPipeline(pipelineKeys: [
    '<key of the first service>',
    '<key of the second service>',
])
```

In one run, the first service with fixes opens the pull request. Each further service adds its upgrades to the same pull request and a comment under the heading `### GoldenFix for <service>`. A service whose upgrades the pull request already carries ends with `Already raised to <component> <version> in the shared pull request <url>`. When the comment cannot be added, the run logs `[GOLDENFIX] The pull request comment could not be added: <reason>` and goes on.

### Limits

- Versions in `buildSrc` (for example `const val jackson = "2.15.2"` in `Versions.kt`) are not changed. The fix gets the reason `version <name> is defined in buildSrc/<file>: not updated automatically`.
- A catalog published as an artifact (`from("g:a:v")` in `settings.gradle`) is outside the repository. The fix gets the reason `managed by the version catalog artifact g:a:v outside this repository`.
- The `[plugins]` and bundle entries of a TOML catalog are not changed. A version range keeps a note and is not edited.
- The pub ecosystem is mapped from the Nexus IQ data by name or package ID. This has not been checked against a real Nexus IQ pub payload.

## 9. Pipeline types, pipeline keys, the Jenkinsfile and the Jenkins jobs

### Pipeline types

| Type | Name in Self-service | Entry point | `{type}` in job names | What it runs |
|------|----------------------|-------------|------------------------|--------------|
| Full | Full | `devSecOpsPipeline` | `full` | Build, unit tests, Nexus IQ, SAST, SonarQube, deployment to RD, smoke, regression and performance tests, DAST, deployment to QC and the release |
| Security | Security | `devSecOpsSecurityPipeline` | `security` | Build and security scans. It can start an Extended pipeline after its scans. |
| Extended | Extended | `devSecOpsExtendedPipeline` | `extended` | The deployment and tests started by a Security pipeline |
| SAST scanning | SAST | `devSecOpsSASTScanningPipeline` | `sast` | The AppScan static scan of the sources only |
| Nexus IQ GoldenFix | OSA | `devSecOpsNexusIqGoldenFixPipeline` | `nexusiq` | The Nexus IQ scan; GoldenFix opens a pull request with safe versions in the Bitbucket repository |

`pipeline.type` holds the value in the fourth column (`full` for the Full pipeline) and `pipeline.entryPoint` the entry point.

### Pipeline execution flow and stages

The Full and Security pipelines follow an optimized, decoupled execution order:

1. **Build artifact (Stage 1)**: As the initial active stage after pipeline initialization, the pipeline builds the deployable service artifacts without running unit tests (e.g. `clean assemble -x test` or `compile`). If a Node.js build is configured (`build.node.enabled: true`), npm commands run as step 0 at the start of this stage before compiling the main application.
2. **Verification stages**: Four checks run inside the stage *Static analysis*, one after another by default and at the same time on request ([Stages at the same time](#stages-at-the-same-time)):
   - **Nexus IQ**: Evaluates open-source dependencies against security and license policies.
   - **SonarQube**: Performs code analysis and verifies quality gate standards.
   - **Unit tests**: Executes automated unit tests and aggregates JaCoCo / LCOV code coverage reports.
   - **SAST**: Initiates and monitors static security analysis in HCL AppScan on Cloud asynchronously.
3. **Deployment and automated test stages** (Full pipeline): Following successful verification, the pipeline deploys the artifact to the lower test environment (RD), executes Smoke, Regression, and Performance test jobs, runs DAST against the deployed application, and proceeds to QC deployment and release delivery.

A Liquibase service with database changes takes the Full, Security, Extended and SAST pipelines; the Nexus IQ GoldenFix pipeline is refused for it, see [chapter 7](#what-the-pipelines-do-with-a-liquibase-service).

### Pipeline settings

A pipeline is added in Self-service and gets its settings from the service template. "Edit pipeline settings", in the More menu of a pipeline on the product page and as "Edit settings" on the pipeline page, opens the pipeline dialog:

| Field | Meaning |
|-------|---------|
| Pipeline type | Fixed once the pipeline exists. A service has at most one pipeline of each type. |
| Jenkins agents | Agent labels or label expressions, separated by commas. The first is the default. A run uses the one chosen in its AGENT_NAME parameter. Written as `pipeline.agentNames`. |
| Jenkins job | The path of the job, for example `DevSecOps/CERT/backend-api-full`, or its full address. The portal links the pipeline and its runs to it. It is not written to `devsecops_config.yaml`. |
| Extended pipeline job | Security only, optional: the Extended pipeline started after the scans. Written as `jenkins.pipeline.extendedPipeline`. |
| Security pipeline job | Extended only: the Security pipeline whose build this pipeline deploys and tests. Written as `pipeline.securityPipeline`. |
| Steps a pipeline of its own design may leave out | Optional, only for a Jenkinsfile built with `devSecOpsStepApi`. The release gate of such a pipeline refuses the release to Nexus and the deployment to the higher test region while a step of the pipeline type has not run in the build; the steps chosen here may be left out. The list offers the steps of the type: Unit tests (`unitTests`), Dependencies scan (`dependenciesScan`), SAST (`sast`) and SonarQube (`sonarQube`) for a Security pipeline; Deployment to the lower test region (`lowerRegionDeployment`), Regression tests (`regressionTests`), Smoke tests (`smokeTests`), Performance tests (`performanceTests`) and DAST (`dast`) for an Extended pipeline; all nine for a Full pipeline; SAST for a SAST scanning pipeline and the Dependencies scan for a Nexus IQ GoldenFix pipeline. Written as `pipeline.optionalSteps` when a step is chosen. The five pipelines of the library run every step and do not read it. |
| Description | A note for the people who look after the pipeline. It is not written to `devsecops_config.yaml`. |

The pipeline page lists the steps a pipeline may leave out under *Steps it may leave out*. A change is recorded in the action history as *Updated pipeline*. The API takes them as `optionalSteps` of the pipeline request: a step that is not of the pipeline type is dropped, a name the release gate does not know is refused with 400, and a request without the field leaves out no step.

### Pipeline keys

Each pipeline has one active key. The pipeline page and the product page show the key hidden. Use "Show key" and "Copy key".

| Action | Effect |
|--------|--------|
| Replace key | Issues a new key. The old key stops working at once. Put the new key in the Jenkinsfile. |
| Invalidate key | Stops the key and records your reason. The pipeline is refused its settings until a new key is issued. |
| Regenerate key | Issues a new key for a pipeline whose key was invalidated. |
| Key history | Lists the earlier keys with when they were issued and invalidated. |
| Delete pipeline | Deletes the pipeline and its key history. Its Jenkins job stops at its next start. |

> [!IMPORTANT]
> Treat a pipeline key like a password. Anyone who has it can read the settings of the pipeline. Replace the key when it may have leaked.

The portal records when Jenkins last used a key. "Settings sent to Jenkins (devsecops_config.yaml format)" shows the settings without counting as a use.

### The Jenkinsfile

The Jenkinsfile holds only the library name and the key:

```groovy
@Library('DevSecOpsJenkinsLibrary') _

devSecOpsPipeline(pipelineKey: '<pipeline key>')
```

The library name comes from the Library defaults (`platform.jenkinsLibrary`). Copy the Jenkinsfile from the pipeline page, from the product page or from the Next steps of the Self-service wizard. For a pipeline that shares the Jenkins job of its repository with other services, each of these shows the combined Jenkinsfile with the keys of all of them. When such a key is invalidated, the pipeline page asks you to replace the shared Jenkinsfile once the key is regenerated.

### A Jenkinsfile without a key

A Jenkinsfile without a key also works. The library then reads the settings from the repository: devsecops_config.yaml at its root or, when there is none, config.yaml, the name the file had before the portal. Commit two files at the root of the repository:

1. devsecops_config.yaml: on the product page, More, "Settings sent to Jenkins (devsecops_config.yaml)", Download. If the browser saves it as `devsecops_config (1).yaml`, rename it to exactly `devsecops_config.yaml`.
2. The Jenkinsfile: on the product page, the More menu of the pipeline, "Jenkinsfile without a key". For example:

```groovy
@Library('DevSecOpsJenkinsLibrary') _

devSecOpsPipeline(projectNames: 'gateway', agentNames: ['linux-agent'])
```

- `projectNames` names the services of the repository. The downloaded file holds every service of the product; without `projectNames` the library would build all of them from this repository.
- `agentNames` lists the Jenkins agents the pipeline may run on. It is required without a key.
- Such a pipeline does not ask the portal for its settings. A change in the portal reaches it only when you download and commit the file again. The Library defaults written under `defaults`, such as the security limits, the GoldenFix policy and the Node.js build defaults, reach it through the copy kept in the library, with the next library version; that copy leaves out the order of the static scans. The values written to `platform`, such as the AppScan, proxy, Nexus snapshot repository and iOS build agent values, never reach it; see [chapter 13](#13-library-defaults).
- A security pipeline that should start its extended pipeline needs `jenkins.pipeline.extendedPipeline` under its service in the file. The product download leaves it out, because the portal keeps it with the security pipeline.
- The pipeline report says "No pipeline key: settings from devsecops_config.yaml in the repository".
- The Jenkins administrators can require a key for every pipeline; such a Jenkinsfile then stops at its start.
- A Jenkinsfile with a key never reads the file. Delete the file from the repository once its pipelines have keys.

### Jenkins jobs

- Each pipeline needs a Jenkins Pipeline job that reads the Jenkinsfile from the repository (Pipeline script from SCM). The Next steps of [Self-service](#step-5-next-steps) create this job for you once an administrator has set up the Jenkins automation.
- The service template names the job, for example `DevSecOps/{CODE}/{service}-{type}` gives `DevSecOps/PAYHUB/gateway-full`.
- While the service template names a job, the pipelines that one save starts for the services of a repository share one job and one Jenkinsfile with `pipelineKeys`. A new pipeline joins a job only when two or more pipelines of its type, repository and Jenkins agents run in it already. See [chapter 8](#8-shared-version-catalogs-and-the-combined-jenkinsfile).
- Jenkins needs the global environment variable `ONEVIEW_URL`, for example `https://oneview.apps.bbh.com`. A Jenkins administrator sets it once under Manage Jenkins, System, Global properties, Environment variables. It is written as `https://<host>[:<port>][/<path>]`, without a user, password, query or spaces; a slash at its end is left out.
- The agents that read OneView before the stages start are those of the label in the variable `ONEVIEW_AGENT`, `linux-agent` when it is not set. They run Linux or macOS. An agent that sets its own `ONEVIEW_URL` reads OneView at that address, which must have the same form.
- The agents that run the pipelines must reach OneView too: after its stages a run with a key posts its report from the agent it ran on, see [Execution Report](#execution-report-pipeline-reporthtml). A job needs no setting for that.
- `DSO_PORTAL_URL` and `DSO_PORTAL_AGENT` are the former names of the two variables. They still work: the library reads a former name while the new one is not set or cannot be used, and the console of the build says how to rename it. `ONEVIEW_URL` wins when both are set. No Jenkinsfile changes. [Troubleshooting](#the-console-of-a-build-names-dso_portal_url-or-dso_portal_agent) lists the lines.
- A job whose Jenkinsfile pins a release of the library from before the new names, such as `@Library('DSOEnhanced@<older tag>')`, reads only `DSO_PORTAL_URL` and `DSO_PORTAL_AGENT`. Keep both variables of each pair set, with the same value, until no job uses such a release; meanwhile the current library says in each build that the former variable holds the same value and can be removed.

## 10. Import a devsecops_config.yaml and copy a service

### Import a devsecops_config.yaml

"Import devsecops_config.yaml" reads a `devsecops_config.yaml` or `config.yaml` of the library, a configuration the portal rendered or its JSON form. It is in two places of Self-service: next to "Add a service" in the Services step, and at the top of the dialog of a new service. It fills the form of a new service. Nothing is stored until you save in the Review step.

- A file with several projects asks which service to import. In the Services step the first choice is "All N services": the dialog of each service chosen opens in turn, and Cancel in a dialog leaves that service out. In the dialog of a new service you choose one.
- The notes under the form list what the portal did not take over ("Not imported") and what you should check ("Check").
- Secrets in the file, such as `asoc.keySecret`, are never echoed.
- A value equal to a Library default comes back empty, so the service keeps following the Library default. The same holds for the library's own Node.js defaults: `npm ci` then `npm run build`, 30 minutes and the Nexus IQ scan of `package-lock.json`.
- `build.node` without `enabled: true` comes back switched off, with its values kept.
- A Flutter file with `build.node.enabled: true` comes back switched off with the note "Check: the Node.js build is not used with Flutter".
- A Liquibase file with a `database.changelogFile` and `build.node.enabled: true` comes back switched off with the note "Check: the Node.js build is not used with database changes".
- `goldenFix.versionCatalogs` fills "Shared version catalogs".
- A project with `buildTool: liquibase` imports its Liquibase commands. `tools.sonar.liquibase.sources`, `tools.sonar.liquibase.inclusions` and `tools.sonar.liquibase.exclusions`, and `tools.sonar.sources` when the first is missing, become `-Dsonar.sources=`, `-Dsonar.inclusions=` and `-Dsonar.exclusions=` in the Flags of its SonarQube command, unless those flags are there already.
- A Gradle, Android, Maven, C# / .NET or MSBuild project imports its [Liquibase steps](#a-liquibase-step-in-a-gradle-android-maven-or-net-service) `build.liquibase` and `tests.unitTests.liquibase`, and a Gradle, Android or Maven project also `asoc.liquibase`: the `commands`, else the `tasks`, as the library runs them, with the flags, the folder, the environment variables, the label and `returnStdout`. A step without commands, tasks and flags is noted "not imported: without commands, tasks or flags the library skips the Liquibase step", and `asoc.liquibase` of a .NET project "not imported: the library runs asoc.liquibase only after a Gradle, Android or Maven compile of the AppScan scan". The library takes `asoc.liquibase` in place of `build.liquibase` whenever it holds a key, so `asoc.liquibase` of a Gradle, Android or Maven project without commands, tasks and flags, also one whose values are all empty, such as `commands: []`, is noted "not imported: without commands, tasks or flags this block keeps the AppScan compile from running build.liquibase, which the portal cannot do; after the import the compile on a Linux or macOS agent runs build.liquibase" while `build.liquibase` runs and "Compile before preparing the IRX" is on.
- `tools.sonar.liquibase` of a Gradle, Android or Maven project goes into the Flags of its SonarQube command, as the library adds it to the SonarQube tasks or goals: its `sources`, `inclusions` and `exclusions` as `-Dsonar.sources=`, `-Dsonar.inclusions=` and `-Dsonar.exclusions=`, then its `flags`, each unless a flag of the same name is there already. Without SonarQube tasks or goals the sonar-scanner CLI runs without it, so it is noted as not imported, and so are its other keys, such as `commands`, and the block of a .NET project.
- `tools.sonar.sonarScannerVersion` fills the SonarScanner version of every build tool but C# / .NET and MSBuild, whose note says that the SonarScanner for .NET does not read it.
- "Disable Nexus Delivery" is ticked when any of `delivery.enabled`, `delivery.nexusDeliveryEnabled`, `deploy.vm.rd.nexusDeliveryEnabled` and `deploy.openshift.rd.nexusDeliveryEnabled` is `false`, whatever the others say and whatever the deploy target, because the library switches the delivery off in that case.
- `tests.unitTests.failPipelineOnTestFailure` fills "Stop the pipeline when the unit tests fail" of a Gradle, Android or Maven project; for another build tool it is noted "not imported: the library stops the pipeline on failing unit tests only for a Gradle, Android or Maven service".
- `delivery.useProjectVersion` fills "Name the snapshot after the project version" of a Maven or Gradle project on virtual machines. On OpenShift it is noted "not imported: an OpenShift service names its image after the build number, not after the project version", and for another build tool "not imported: the library names the snapshot after the project version only for a Maven or Gradle service".
- `asoc.pollTimeoutMin`, `asoc.pollIntervalSec`, `saClientUtil.Linux`, `saClientUtil.Windows`, `tools.sonar.qualityGate.waitForQualityGate` and `tools.sonar.qualityGate.timeoutMinutes` fill the fields of the same keys under AppScan SAST and DAST and SonarQube; a value equal to the Library default comes back empty.
- `delivery.liquibase` is never imported, because no stage of the library reads it. Its note adds that a Liquibase service with database changes delivers its package to Nexus with `database.package`, and that any other Liquibase service delivers what its Deployment section sets: its image on OpenShift, nothing on virtual machines.
- A project with `buildTool: liquibase` and a `database.changelogFile` imports its `database` block and every key it shares with the other Liquibase services, its Liquibase commands included. `build.maven.mvnPath` fills "Maven home" under Database changes when the file has no `database.package.mvnPath`. Repositories equal to the Library defaults, and an artifact ID equal to the service name, come back empty. The notes of the database keys are in the table below.
- The imported service follows its name like a new service: the service template fills in an empty repository URL and Nexus IQ application, and a repository URL filled in that way makes the Bitbucket credentials ID required. The Bitbucket credentials ID stays as the file gives it, even when it is empty. The notes do not list the values filled in, so check them in the Bitbucket and Nexus IQ sections.
- The Jenkins agents of the imported pipeline fill the "Jenkins agents" of the Pipeline step while you have not changed them.
- The file may hold at most 262,144 characters and 50 projects.
- You may choose several files at once, for example both files of a repository. The import then reads devsecops_config.yaml and, when it is not among them, config.yaml, as the library does, and a note under "Check" names the files it did not read. It refuses several files of which none has either name. The help icon next to the button says the same.

Database passwords, users inside JDBC URLs and production databases are never imported. The notes name the key, never its value:

| In the file | Note |
|-------------|------|
| `database.rd.password`, or a `username` or `user` of a database | "not imported: the portal keeps no secrets, only the IDs of Jenkins credentials" |
| A JDBC URL with a user or a password, such as `jdbc:oracle:thin:scott/tiger@//qc-db.bbh.com:1521/ORDERS_QC` | "not imported: the URL holds a user or a password; the portal keeps only the ID of the Jenkins credentials" |
| `database.prod`, `database.production`, `database.prd` or `database.live` | "not imported: the pipelines never deploy to production" |
| `database.allowedTargets` under a project | "not imported: a Library default, the same for every service" |
| `tools.liquibase`, `tools.oracleJdbc` or `tools.utplsql` under a project | "not imported: the portal sets the tools of Liquibase database changes for every service in the Library defaults" |
| `database` under a Gradle, Maven or Flutter project, or under a Liquibase project without `database.changelogFile` | "not imported: only a Liquibase service with a database.changelogFile has database settings" |
| `deployTarget`, `appName`, `artifactName`, `baseArtifactName`, `deploy` or `delivery` of a project with `database.changelogFile` | "not imported: a Liquibase service with database changes has no deployment of its own" |

### Copy a service

"Copy values from", at the top of the dialog of a new service in Self-service, copies every setting of another service of the product, the Node.js build and the shared version catalogs included. What identifies the source service is not copied:

- The name. Type the name of the new service.
- The SonarQube project name and key, the monitoring project tag, the SAST scan name and the artifact ID of the database package stay empty.
- The OpenShift application name, the image repositories and the Nexus IQ application follow the name you type.
- The repository URL follows the name too while it is the URL the service template gives for the name of the source. When both services build from one repository, set the repository URL of the copy back to that of its source.

A copy keeps the Bitbucket credentials ID of its source, even an empty one. The service template fills in an empty repository URL from the name, and a copy without a Bitbucket credentials ID then needs one.

## 11. GoldenFix

GoldenFix runs in the Nexus IQ stage of the Full, Security and Nexus IQ GoldenFix pipelines. When Nexus IQ reports a policy violation, it looks up a safe version, changes the build files, builds the service and opens a pull request in the Bitbucket repository of the service. A developer of the service reviews and merges it.

### What GoldenFix changes

| Ecosystem | Files |
|-----------|-------|
| maven | `pom.xml` files, their properties, parent poms and BOMs of the repository |
| Gradle (with maven) | `build.gradle`, `build.gradle.kts`, `gradle.properties`, `*.versions.toml`, `settings.gradle(.kts)` catalogs and `apply from:` files |
| npm | `package.json`, with `overrides` and `resolutions`, and a refreshed `package-lock.json` |
| pypi | requirements, constraints and `pyproject.toml` files |
| pub | `pubspec.yaml` |

### The GoldenFix section of a service

- "Run GoldenFix (goldenFix.enabled)": a checkbox. It shows what applies to the service; while the service follows the Library default the note under it says so, with that default. Ticking or unticking it to something else sets the value for this service only, and setting it back to the Library default makes the service follow the default again, so that no service only repeats it.
- "Shared version catalogs": see [chapter 8](#8-shared-version-catalogs-and-the-combined-jenkinsfile).
- "Inherit the Library defaults" follows the GoldenFix policy on the Library defaults page, including later changes. The note under it summarises that policy.
- "Override for this service" shows the policy fields below. A field left empty keeps the Library default; its hint shows that value.

### The policy fields

Three rules are fixed by the library and have no field: GoldenFix changes only direct dependencies, it changes only the last number of a version (the patch, so `1.2.3` may become `1.2.4` but never `1.3.0`, and a dependency without such a version is left untouched), and it opens a pull request only after the pre-check build of the changed manifests and their unit tests have passed. A shared version catalog repository is built the same way before its pull request.

| Field | Meaning |
|-------|---------|
| Ecosystems | The kinds of dependencies GoldenFix upgrades: maven, npm, pypi, pub and nuget. Hold Ctrl (Cmd on a Mac) to choose several. |
| Minimum threat level | Only violations that Nexus IQ rates at least this high, from 0 to 10. 2 and above is moderate, 4 and above severe, 8 and above critical. |
| Golden version types | The Nexus IQ remediation types labelled Nexus IQ Golden Version in the pull request. |
| Excluded folders | Folder names, at any depth, whose manifests GoldenFix leaves alone. A list replaces the library list of `.git`, `node_modules`, `target`, `build` and similar folders. |
| Attempts | How many pre-check builds GoldenFix may run. When a build or a unit test fails, it lowers the versions and builds again. |
| Timeout (minutes) | The limit of each check: one check for each folder in which a changed manifest or catalog is built. |
| Maven, Gradle, npm, pip, pub and NuGet command | The command that builds the fix and runs its unit tests. Left empty, the library runs `mvn -B -q test`, `./gradlew --no-daemon --console=plain test`, `npm ci --ignore-scripts` followed by `npm test` when `package.json` has a test script, `pip install` in a temporary virtual environment followed by `pytest` (a folder without tests passes), `flutter pub get` and `flutter test` (`dart pub get` and `dart test` for a Dart package) or `dotnet test`. On Windows a classic .NET Framework project is restored with `nuget restore` and built with `MSBuild`, without its tests. |
| Author name, Author e-mail | The author of the GoldenFix commit. |
| Time zone | The time zone of the branch and pull request name `GoldenFix-YYYYMMDDHHMM`. |

### Where the verification runs

- Maven: in the folder of each changed `pom.xml`. A parent or BOM pom that other poms use is verified in the folder of the multi-module pom that builds them together. When a shared pom with a name other than `pom.xml` is built in its own folder, the library adds `-f` and its file name at the end of the command. It does so for a Maven command you set in the policy fields too, so write that command as one `mvn` call, for example `mvn -B -q -DskipTests verify`.
- Gradle: in the folder of each changed build or properties file. A catalog, a settings file or a platform is verified in the folder of each build that uses it.
- npm: in the folder of each changed `package.json`, in the Node.js environment of the service while its Node.js build is on.
- pip and pub: in the folder of each changed file.
- NuGet: in the folder of each changed `.csproj`, `.fsproj`, `.vbproj`, `Directory.Packages.props`, `Directory.Build.props` or `packages.config`.

## 12. The service template

Admin, Service template holds the values a new service starts with. A saved service keeps its own values.

| Block | Fields |
|-------|--------|
| Pipelines | Jenkins agents of a new pipeline; Jenkins job, for example `DevSecOps/{CODE}/{service}-{type}` |
| Build | Gradle tasks and Gradle artifact; Maven goals and Maven artifact; Nexus delivery goals (Maven services on virtual machines, and npm and pip services there once they list the package files to upload) |
| Nexus IQ and Bitbucket | Nexus IQ application, for example `{code}-{service}`; Bitbucket repository; Bitbucket credentials ID; the Gradle, Maven and Flutter scan patterns |
| OpenShift | OpenShift project (the projects end in -build, -rd and -qc); Image registry; Health check path |

The placeholders are:

| Placeholder | Becomes |
|-------------|---------|
| `{CODE}` | the product code, as in CERT |
| `{code}` | the product code in lower case, as in cert |
| `{service}` | the service name, as in backend-api |
| `{type}` | the pipeline type, in the Jenkins job only: full, security, extended, sast or nexusiq |

The page shows examples of the filled-in values. Self-service fills a new service from the template when its name is typed.

The template has no Liquibase fields. A new Liquibase service starts with the build command `updateSQL`, no artifact path and a Nexus IQ application without a scan pattern; see [chapter 7](#a-liquibase-service-without-database-changes).

## 13. Library defaults

Admin, Library defaults holds the values every pipeline shares. A service that leaves a field empty takes the value from here. These values change only when a tool moves; the DevSecOps team then enters the new value. The page has nine sections.

| Section | What it holds |
|---------|---------------|
| Tools and servers | Jenkins (Jenkins URL, shared library), HCL AppScan (service URL, scan client downloads, proxy), SonarQube and Nexus IQ servers, the Nexus snapshot repository, InfluxDB, the iOS build agent and the Portal monitoring block (the InfluxDB the portal reads and the Grafana dashboards) |
| Deployment defaults | The UrbanCode Deploy site and process, and the RD and QC test servers with their SSH user, deploy script and version file |
| Security limits | The most critical, high and medium findings each scan (SAST, SCA, Nexus IQ, DAST) may report |
| Scans and coverage | The minimum line coverage, how long the pipelines wait for each scan, and the order of the static scans |
| Release gate | Which scans the release gate checks, whether it requires the coverage, and its result file |
| Service defaults | The build tool (Gradle, Maven, Flutter, C# / .NET, MSBuild, npm, pip, Android or iOS), deployment target and source folder a new service starts with; the test jobs at the same time; the Node.js build defaults; the Gradle and Maven plugin repositories of the BBH Nexus; the release of the safe artifact (the release repository, its Maven server ID and its Gradle credentials) |
| Liquibase database changes | Liquibase, the Oracle JDBC driver and utPLSQL-cli, the allowed databases and the Nexus repositories of the database packages |
| .NET build tools | Where the agents hold the build tools of C# / .NET and MSBuild services: the .NET SDK, MSBuild, NuGet, the test runners, the coverage tools and the SonarScanner for .NET Framework |
| GoldenFix defaults | Whether GoldenFix runs by default and the GoldenFix policy |

A Jenkinsfile without a key does not read this page. The values written under `defaults` reach it through the copy the DevSecOps library keeps of them, which the DevSecOps team updates from "Shared settings sent to Jenkins (devsecops_config.yaml format)" before each library release. That copy leaves out `staticAnalysis.parallel` and `dynamicAnalysis.parallel`, so such a Jenkinsfile does not follow the boxes "Run unit tests, Nexus IQ, SAST and SonarQube at the same time" and "Run the regression, smoke and performance tests and DAST at the same time": it runs those stages one after another, the default of the library, unless the build parameter `RUN_SECURITY_STEPS_IN_PARALLEL` is ticked, a service or the `defaults` of its `devsecops_config.yaml` sets `staticAnalysis.parallel: true` or `dynamicAnalysis.parallel: true`, or the Jenkins environment says otherwise. The per-service servers and the Deployment defaults reach it in devsecops_config.yaml, once the file is downloaded and committed again. The values written to `platform`, such as the AppScan on Cloud URL of the scans, the scan client downloads, the proxy, the OIS host, the block "Credentials from OIS", the Nexus snapshot repository and the iOS build agent, never reach it: the library takes them from the environment of the Jenkins agent, from the optional `platform:` section of its own defaults, or uses its own.

### OIS host and scan client of HCL AppScan

The block "HCL AppScan" in Tools and servers holds the two downloads of the scan client and the OIS host the pipelines fetch the proxy password and the credentials of the tools from. The BBH seed sets SAClientUtil 8.0.1744 from the BBH Nexus and the OIS host `qcoisapi.bbh.com`, the values of the DevSecOps library since the corrections made at BBH on 2026-12-08. BBH changed the OIS host together with the API key of that call, and the library carries the new key.

An installation that saved its Library defaults before keeps what it stored, SAClientUtil 8.0.1646 and the OIS host `oisapi.bbh.com`. Every pipeline with a key runs with the stored values, because a value of OneView wins over the one of the library. The DevSecOps team enters the new values once and saves the page. The two downloads are required fields; the OIS host may stay empty, and the library then uses `qcoisapi.bbh.com`.

### Credentials from OIS

Every credential that the DevSecOps library itself hands to a tool is looked up in OIS (One Identity Safeguard) first, on the OIS host of the block "HCL AppScan": the AppScan on Cloud key, the SonarQube tokens of the calls the library makes, the Nexus IQ user of the policy report and of GoldenFix, the Nexus user of the release with Gradle, the Bitbucket user, the InfluxDB token and the database users of Liquibase. Only when OIS does not return a credential, the pipeline reads the Jenkins credential of the same ID, as before. Nothing has to be set for it: the credentials IDs stay where they are, in the services and on this page, and a job whose credentials are in Jenkins only keeps running with one more line in its console. The block "Credentials from OIS" in Tools and servers changes how the lookup works:

| Field | Written as | What it does |
|---|---|---|
| Look the credentials up in OIS first | `platform.ois.enabled` | Ticked by default. Unticked, every credential is read from the Jenkins credentials only. |
| A2A certificate | `platform.ois.certificate` | The base name of the certificate files of the library (`resources/a2a-certs/<name>.cert.pem`, `.key.pem` and `.keypsw`) the pipelines sign in to OIS with. Left empty, `PROXY_ASOCJenk`. Letters, digits, `.`, `_` and `-`, at most 100. |
| CA file for OIS | `platform.ois.caBundle` | The path of a CA file on the agents for the request that lists the accounts of the certificate. Left empty, the trust store of the agent. |
| Find an account by the name of the credentials ID | `platform.ois.lookupByAccountName` | Ticked by default: a credential without a line in "Credentials in OIS" is looked up among the accounts the certificate may retrieve, and the account named like the credentials ID is taken. Unticked, only the listed credentials are read from OIS. |
| Do not check the certificate of OIS | `platform.ois.insecure` | Unticked by default. Ticked, the request that lists the accounts does not check the certificate of OIS; name a CA file instead where possible. |
| Credentials in OIS | `platform.ois.credentials` | One Jenkins credentials ID per line, see below. |

A line of "Credentials in OIS" is `<credentials ID> apiKey=<A2A key> account=<name> username=<user>` with any of the three, in any order, or `<credentials ID> off`:

```text
sonar-token apiKey=<A2A key of the account>
nexusiqP account=svc_nexusiq username=svc_nexusiq
influxdb-token off
```

- `apiKey` is the A2A key of the account in OIS; the password is read with it, without the list of the accounts. An A2A key is not a password: it names the account and works only together with the A2A certificate.
- `account` is the name of the account in OIS when it is not the credentials ID, and `username` the user name handed to the tool. OIS returns a password and no user name, so a user and password credential with an `apiKey` needs a `username`.
- `off` leaves that credential to Jenkins.

The pipeline tries, for each credentials ID and in this order: the A2A key of its line, the account of that name, the Jenkins credentials. Its console says once per credential where it came from, for example "\[OIS\] sonar-token: read from OIS on qcoisapi.bbh.com (the A2A key of platform.ois.credentials)". A password that OIS returned is used; when the tool refuses it, the step fails and the Jenkins credential is not tried after it, so a wrong password in OIS is seen and not hidden. The Nexus IQ scan and the SonarQube analysis themselves, the checkout of the sources, the OpenShift token, the `.npmrc` file and the remote test jobs keep reading the Jenkins credentials, because Jenkins plugins read those by their ID, and so does every build on a Windows agent, as the lookup runs on Linux agents.

OneView writes only what differs from the defaults of the library, so an installation that never opened the block sends no `platform.ois` and every credential is looked up by its name. A line that cannot be read, a credentials ID listed twice and more than 4000 bytes of lines are refused when the page is saved, with the line named. The lookup has not yet run against the OIS of BBH: until a pilot build on a BBH agent confirms it, a refusal of OIS costs one request per build and the Jenkins credentials are used.

### Node.js build defaults

The block "Node.js build" in Service defaults has three fields: Node.js installation, npm registry and .npmrc credentials ID. A new service shows them as its "Library default". A service that leaves them empty takes them later as well, through `defaults.build.node` in `devsecops_config.yaml`. A service that names its own installation or a Node.js home on the agent uses that instead. The BBH seed leaves all three empty.

### Gradle and Maven plugin repositories

The agents reach only the BBH network, so a Gradle plugin from the Gradle Plugin Portal, or a Maven plugin that is not in the repositories of a build, is not found. The block "Gradle and Maven plugins" in Service defaults names the repositories of the BBH Nexus that the library then takes the plugin from, for every service:

- "Retry a Gradle or Maven step with these repositories when a plugin is missing" (`pluginRepositories.enabled`, ticked by default). Ticked, a Gradle or Maven step of a service (the build, the unit tests, SonarQube and the SAST compile) that fails because a plugin is missing runs once more with the repository below: Gradle with an init script that puts it first for the plugins of the settings and every buildscript, Maven with a copy of the user settings of the agent that adds it in an active profile. The console names the plugins and where to add the repository, so that the first attempt does not fail next time. A step that finds its plugins runs once, as before. Unticked, a failed step fails at once.
- "Gradle plugin repository" (`pluginRepositories.gradle`) and "Maven plugin repository" (`pluginRepositories.maven`): an http or https address of letters, digits and `. _ / + @ : = , ~ % -` only, because the library writes it into a Gradle init script and a Maven settings file. Empty, the library uses the repository of its own defaults.

The BBH seed sets `https://tools.bbh.com/nexus/repository/gradle-plugins/` and `https://tools.bbh.com/nexus/repository/maven-public/`, the repositories of the library defaults. The portal writes the values under `defaults.pluginRepositories`. A Jenkinsfile without a key takes them from the copy kept in the library.

### Release of the safe artifact

The block "Release of the safe artifact" in Service defaults sets the release of stage 12, *Nexus delivery - Safe Artifact - 0 known Security Vulnerabilities*, for every Maven, Gradle, npm and pip service on virtual machines that leaves it empty. After the release gate the stage publishes the files that the snapshot delivery stage uploaded once more, as the release of the build tag of the run, without building again; it checks their SHA-256 first and never replaces a release. A .NET service names its NuGet release feed itself (see [NuGet packages](#nuget-packages)).

- "Release the safe artifact of the Maven, Gradle, npm and pip services in stage 12" (`delivery.release.enabled`, ticked by default). Unticked, stage 12 releases nothing for a service that does not switch the release on itself.
- "Release repository URL" (`delivery.release.repositoryUrl`): the Nexus release repository, an http or https address without spaces, quotes, backslashes, `$` or backticks. It is never the snapshot repository of an upload. Empty, the library takes the one of its own defaults, which set none: stage 12 is then not required and the snapshot stays the delivered artifact, as before.
- "Maven server ID" (`delivery.release.repositoryId`): the server ID of the release repository in the Maven settings of the agents, which supplies the login of a Maven, npm or pip upload. Empty, the `-DrepositoryId` of the snapshot upload of the service.
- "Gradle credentials ID" (`delivery.release.credentialsId`): a Username with password credential that the Gradle upload logs in to the release repository with. Empty, no login is sent, as for the snapshot.

The BBH seed sets no release repository, so stage 12 stays not required until the DevSecOps team enters the release repository of the BBH Nexus. The portal writes only what differs from the library defaults under `defaults.delivery.release`: the switch only while it is off, and the repository, the server ID and the credentials only while they are set. A service may set each value of its own under Deployment (see [Release of the safe artifact of a service](#release-of-the-safe-artifact-of-a-service)). A wrong value falls back to the library defaults with a `[WARN]` line in the console.

### Liquibase database change defaults

The section "Liquibase database changes" gives every Liquibase service with database changes the locations of Liquibase, the Oracle JDBC driver and utPLSQL-cli, the databases its pipelines may deploy to and the Nexus repositories of its package. The portal writes these values under `defaults.tools.liquibase`, `defaults.tools.oracleJdbc`, `defaults.tools.utplsql` and `defaults.database`, and only while they are set, so the settings of every other service stay as they were. The allowed databases apply to every service; a service cannot set its own. A service may name its own Nexus repositories. The BBH seed leaves the section empty, so set the allowed databases and the repositories before the first service with database changes is saved. [Chapter 7](#library-defaults-for-database-changes) describes each field, the licences, the checksums and the allowed databases.

### .NET build tool defaults

The section ".NET build tools" names, for every C# / .NET and MSBuild service, where the agents hold the .NET SDK, MSBuild, NuGet, the test runners (VSTest, MSTest, NUnit console, xUnit console), the coverage tools (OpenCover, dotCover) and the SonarScanner for .NET Framework. A path is the folder of the tool or its file, as for a service (see [.NET build tools of a service](#net-build-tools-of-a-service)). The portal writes the paths under `defaults.tools.dotnet`, and only while they are set, so the settings of every other service stay as they were. A service may set a path of its own, which wins. A path that is not on an agent does not stop the build: the console names it and the library uses the tool it finds on the agent. The BBH seed leaves the section empty, because the library finds the tools of an agent with a standard installation itself; fill a field when the agents of BBH keep a tool in a folder of their own.

### Stages at the same time

The pipelines run their stages in this order:
1. **Build without tests**: the build artifact is compiled first, with the optional Node.js build as step 0.
2. **Static analysis**: the full and security pipelines run the unit tests, Nexus IQ, SAST and SonarQube one after another. On request they run at the same time, as parallel branches: SAST then compiles and queues its scans in a copy of the workspace, and SonarQube starts a service once the unit tests of the services of its source folder have written their coverage.
3. **Dynamic analysis**: after the deployment to the lower test region, the full and extended pipelines run the regression, smoke and performance tests and DAST one after another, and on request at the same time.

The block "Speed" in Scans and coverage provides two checkboxes, both unticked by default: "Run unit tests, Nexus IQ, SAST and SonarQube at the same time" (`staticAnalysis.parallel`) and "Run the regression, smoke and performance tests and DAST at the same time" (`dynamicAnalysis.parallel`). Unticked, those stages run one after another. Ticked, every job with a key runs the group at the same time; a Windows agent does so too: SAST in a copy outside the workspace, while the unit tests, Nexus IQ and SonarQube take turns on the workspace, as a .NET build there locks the files Nexus IQ scans.

Four things can ask for the parallel run, and the first that is set decides:

1. The Jenkins environment variables `DSO_STATIC_ANALYSIS_PARALLEL` and `DSO_DYNAMIC_ANALYSIS_PARALLEL`, when set to `true` or `false`, also in the node properties of one agent.
2. `parallel: true` in a call of `devSecOpsStepApi.staticAnalysis` or `devSecOpsStepApi.dynamicAnalysis`, in a pipeline a team designs itself.
3. The build parameter `RUN_SECURITY_STEPS_IN_PARALLEL` of the job, ticked for one build. The full, security and extended pipelines of the library declare it, unticked. It was named `RUN_IN_PARALLEL` until 2026-12-15; a build that still receives the former name ticked runs in parallel as before, and the console names the new parameter.
4. The two boxes of this block.

In Jenkins each group is one stage, "Static analysis" or "Dynamic analysis", with one block for each of its four checks, in both orders, so that the view shows which of them runs, which has ended and which has failed. Since 2026-12-15 the library lists the checks of a group once and runs that list one after another or as parallel branches, so Jenkins shows every check once and no stage as skipped because of the order. The console says in one line which order the build took and what asked for it, and the report of the run names in its header what ran in parallel with what and marks those stages. The report ends with the table "Manual Actions vs DevSecOps" and the time the run recovered. A Jenkinsfile without a key runs the stages one after another unless the parameter is ticked, a variable is `true` or its `devsecops_config.yaml` sets `staticAnalysis.parallel: true` or `dynamicAnalysis.parallel: true`.

Until 2026-12-09 both boxes were ticked by default. A stored tick cannot be told from that default, so the update of that day unticks both once ([changeset 059](#upgrade-note-changeset-059)); tick them again to keep every job in parallel.

### Which values follow later changes

- Saved services follow later changes of: the tools and servers, the deployment defaults, the security limits, the scan waiting times, the stages at the same time, the release gate, the test jobs at the same time, the Node.js build defaults, the Gradle and Maven plugin repositories, the release of the safe artifact, the Liquibase database change defaults and the GoldenFix policy of services that inherit it.
- The build tool, the deployment target and the source folder only prefill a new service.

### Portal monitoring

The Portal monitoring block sets the InfluxDB the portal reads (URL, organization, bucket and read token) and up to two Grafana instances. Values saved here win over the variables `INFLUX_URL`, `INFLUX_ORG`, `INFLUX_BUCKET`, `INFLUX_TOKEN` and `GRAFANA_*`. The read token is stored and never shown again. These settings are for the portal itself and are not written to `devsecops_config.yaml`.

## 14. Pipeline Monitoring and DORA

Pipeline Monitoring reads the results the pipelines write to InfluxDB.

- The overview shows the latest results of every product, by Business Service, the runs per day and the delivery performance (DORA) of the last 30 days.
- A product page lists its pipelines with their latest runs.
- A pipeline page shows the latest run, its stages, the recent runs, the runs per day and the Grafana dashboards. Choose the period: 7, 30, 90 or 180 days.

The four DORA figures are:

| Figure | Meaning | Elite | High | Medium | Low |
|--------|---------|-------|------|--------|-----|
| Deployment frequency | How often a change reaches production | 7 or more a week | 1 or more a week | 1 or more a month | less |
| Lead time for changes | How long a change takes from commit to production (median) | under a day | under a week | under a month | longer |
| Change failure rate | The share of deployments that failed | 5% or less | 10% or less | 15% or less | more |
| Time to restore | How long it takes to recover after a failed deployment (average) | under an hour | under a day | under a week | longer |

A pipeline that has not deployed successfully since a failed deployment shows "Not recovered yet".

The results of a pipeline are stored under the tags of the Monitoring section of its service: the project tag (`influx.project`, by default `<CODE>-<service>`) and the environment tag (`influx.env`, by default `test`). Pipelines other than Full add their type to the project tag, for example `CERT-guisecurity`. The pipeline page shows them as Monitoring tags. Without an InfluxDB, the monitoring status says that the metrics store is not configured and the runs stay empty.

### Execution Report (pipeline-report.html)

After its stages a run that read its settings from the portal sends its build status (build number, job, result, branch, commit, duration, stage tallies), the full HTML content of `pipeline-report.html` and the settings the library auto-resolved to the portal via `POST $ONEVIEW_URL/api/dso/reports`. The job needs no setting for it: the run uses the key of its Jenkinsfile and the address in `ONEVIEW_URL`.

- **One upload for each key.** A Jenkinsfile with `pipelineKeys` posts the report once for each key, in their order, so every pipeline of a shared job gets the report of the run. Each upload holds the report of the whole run.
- **What the console shows.** `[ONEVIEW] Uploading pipeline report to <address>/api/dso/reports for job <job> build <number> with pipeline key <hint>`, then `[ONEVIEW] HTTP 201` followed by the answer of the portal, in which the key reads `(not shown)`. The hint is the first 8 characters of the key, `...` and its last 4; the whole key is never printed.
- **Where it runs.** The upload runs on the agent that ran the pipeline, so that agent must reach the portal. It waits at most 10 seconds for the connection and 60 seconds for each upload.
- **A failed upload never changes the result of the build.** It is one line, `[ONEVIEW] Failed to upload pipeline report to OneView for pipeline key <hint>: <reason>`, and the next key is still tried.
- **A key in the environment of the job wins.** When the job sets `DSO_PIPELINE_KEY`, or `PIPELINE_KEY`, the report is posted once, with that key, and not for the keys of the Jenkinsfile. A job that sets it to a key of its own Jenkinsfile is told that it can be removed; for a Jenkinsfile with one key the line is `[ONEVIEW] DSO_PIPELINE_KEY holds the pipeline key of the Jenkinsfile (<hint>): the report is uploaded with the key of the Jenkinsfile without it, so it can be removed from the job`, and for one with several keys it says that the report is uploaded for that key only. Set as a global variable of Jenkins, the key would send the report of every job to one pipeline.
- **A run without a key** (see [A Jenkinsfile without a key](#a-jenkinsfile-without-a-key)) posts a report only when it is given a pipeline key and an address. The key is read from `DSO_PIPELINE_KEY`, then `PIPELINE_KEY` of the job, then `oneview.pipelineKey` of its `devsecops_config.yaml`, then `portal.pipelineKey`, the former name of that setting. The address is read from `ONEVIEW_URL`, then `DSO_PORTAL_URL`, then `PORTAL_URL` of Jenkins, then `oneview.url` of the file, then `portal.url`: the variables of Jenkins come before the file, also under their former names. The portal has no field for the block `oneview:` and never writes it to a download: it is added to the file by hand. Without a key nothing is posted and the console says nothing about it.

The portal stores the report with the pipeline whose active key it was posted with.

The Pipeline Monitoring page embeds this report directly in an interactive card, displaying:
- Complete visual stage flow, step tallies, and execution times.
- Status badges (PASS, FAIL, WARN) for each development, scanning, testing, and deployment stage.
- Direct clickable links to Nexus IQ policy evaluations, HCL AppScan SAST/DAST reports, SonarQube dashboards, remote Jenkins test jobs, and delivery artifacts, identical to the Jenkins report view.
- A button to open the full HTML report in a separate browser tab.

The portal provides the following endpoints for pipeline reports:
- `POST /api/dso/reports`: Ingests build status and HTML report from the pipeline.
- `GET /api/pipelines/{id}/report`: Returns report metadata and execution summary as JSON.
- `GET /api/pipelines/{id}/report/html`: Renders the latest HTML execution report directly in the browser.
- `GET /api/pipelines/{id}/runs/{build}/report/html`: Renders the HTML execution report for a specific build.

## 15. OWASP SAMM Software Assurance Maturity Model

The OWASP SAMM (Software Assurance Maturity Model v2.0) page provides continuous security posture and software assurance maturity evaluation for all BBH applications and business services.

The portal evaluates maturity objectively based on the pipeline's configuration, enforced security verification gates, scan results, and runtime telemetry.

### The Five Business Functions (Domains)

SAMM v2.0 defines five core business functions. The portal measures 11 automated practices across these functions:

1. **Governance**:
   - *Strategy & Metrics*: Application onboarding, pipeline tracking, and telemetry emission to InfluxDB.
   - *Policy & Compliance*: Automated policy verification, mandatory gating, and GoldenFix dependency upgrades.
2. **Design**:
   - *Security Requirements*: SAST scanning configuration (HCL AppScan) and mandatory unit test pass criteria.
   - *Security Architecture*: Containerized and secured deployment definitions (OpenShift, VM).
3. **Implementation**:
   - *Secure Build*: Standardized, automated build tools (Maven, Gradle, npm, Liquibase) with isolated agent execution.
   - *Secure Deployment*: Automated deployment pipelines with environment segregation and artifact verification.
   - *Defect Management*: Software Composition Analysis (Nexus IQ) and SonarQube quality gates.
4. **Verification**:
   - *Security Testing*: Deep static analysis (AppScan SAST) and dynamic testing (AppScan DAST).
   - *Requirements-Driven Testing*: Automated unit tests, Cypress component/E2E test suites, and JaCoCo/LCOV code coverage enforcement (>= 60%).
5. **Operations**:
   - *Environment Management*: Version catalog dependency pinning and infrastructure target segregation (RD, QC).
   - *Operational Monitoring*: Real-time pipeline execution reports, build status reporting, and DORA telemetry.

### Scoring Model and Maturity Levels

Each practice receives a score from 0.0 to 3.0 based on criteria met:
- **Level 0 (0.0 to 0.7 - Initial)**: Ad-hoc security and build processes with minimal or manual validation.
- **Level 1 (0.8 to 1.5 - Foundational)**: Baseline automated scans (SAST or SCA), automated builds, and standard unit tests in place.
- **Level 2 (1.6 to 2.4 - Defined)**: Multi-gate security verification with SAST, SCA, SonarQube, coverage thresholds, GoldenFix remediation, and containerized deployment.
- **Level 3 (2.5 to 3.0 - Optimized)**: Full DevSecOps maturity including comprehensive SAST, DAST, SCA with GoldenFix, SonarQube, unit and Cypress testing with >= 60% coverage, automated deployment, and continuous InfluxDB telemetry.

A domain score is the arithmetic mean of its practice scores. The application overall score is the mean of all five domains, rounded to one decimal place.

### The OWASP SAMM Overview Page

The OWASP SAMM page (`/samm`) shows the business service or the application chosen in the bar above it, or the whole of BBH with All business services, in two main tabs:

- **Executive Overview**:
  - Posture card displaying the average maturity score of the choice, overall level badge, assessed application count, and level distribution (Levels 0 through 3); with All business services it also counts the business services covered.
  - 5 Domain cards with visual progress meters and individual practice score badges.
  - Department breakdown grid showing each business service's average score, maturity tier, and application count.
- **Applications Inventory**:
  - Searchable, filterable list of the onboarded applications of the choice.
  - Filter by minimum maturity level or free-text search; the bar above the page chooses the business service or the application.
  - Columns for Application, Department, Build Tool, Domain scores (Governance, Design, Implementation, Verification, Operations), and Overall Score.
  - Clicking any application opens the detailed **Application Scorecard Modal**.

### Application Scorecard Modal

The scorecard modal displays:
- Overall maturity score, level badge, and tier description.
- Practice-by-practice breakdown with exact numerical scores (0.0 to 3.0).
- Checklist of criteria met (green checks) and criteria not met (muted crosses).
- Prioritized, actionable recommendations for leveling up (e.g., enabling GoldenFix, adding Cypress tests, enforcing code coverage >= 60%, or configuring DAST).

### Deep Link from Pipeline Monitoring

Every application card in **Pipeline Monitoring** includes an **OWASP SAMM Scorecard** action button. Clicking it navigates directly to the SAMM page and automatically opens the application's detailed scorecard modal (`/samm?pipelineId=<id>`). The link opens the scorecard once, also when the pipeline is outside the business service or the application chosen in the bar; closing it, or choosing another business service, does not open it again.

### REST API Endpoints

The portal exposes the following REST endpoints under `/api/samm`:
- `GET /api/samm/overview`: BBH organization overview, domain scores, department summaries, and all application maturity scores. With `departmentId` the overview of one business service, with `productId` of one application, which wins over `departmentId`; an unknown business service or application is answered with 404, as by `GET /api/monitoring/activity`.
- `GET /api/samm/departments`: List of department summaries with maturity scores and application tallies.
- `GET /api/samm/departments/{id}`: Department summary and its application scores.
- `GET /api/samm/pipelines/{id}`: Detailed application scorecard for a single pipeline, including practice scores, criteria checklist, and recommendations.

## 16. Read sources and autofill

A new service has 15 to 20 settings that its sources already show: the build tool, its commands, whether Node.js builds a frontend first, where the service runs. **Read sources / Autofill** reads them from the repository in Bitbucket, so that nobody has to look them up or type them.

### How it works

1. When you add or change a service in Self-service or in the admin editor, open the section **Bitbucket**, right after General, and check the **Repository URL** and, optionally, the **Target branch**.
2. Click **Read sources and autofill**.
3. OneView (`POST /api/pipeline-setup/sources`) signs in to Bitbucket as the generic user of Admin, Bitbucket automation ([chapter 25](#25-bitbucket-and-jenkins-automation)) and reads the target branch, or the default branch of the repository when none is set. On Bitbucket Server it lists every file of the branch, up to 5000 (`/rest/api/1.0/projects/<project>/repos/<repository>/files`), so it also finds markers in subfolders, such as `app/src/main/AndroidManifest.xml` or a `db/changelog/` folder. On Bitbucket Cloud it lists the root of the branch only. Of the files it finds it reads these: `Jenkinsfile`, `pom.xml`, `build.gradle`, `build.gradle.kts`, `settings.gradle`, `settings.gradle.kts`, `gradle/wrapper/gradle-wrapper.properties`, `package.json` at the root or in `frontend/`, `client/`, `ui/` or `web/`, `sonar-project.properties`, `pubspec.yaml`, `requirements.txt` and `pyproject.toml`. Every request only reads; OneView never changes a repository.
4. The form is filled in at once, and the box shows the branch that was read, a summary and a table of each setting found, its value and why. Check what was filled before you save. The read fills in only the build tool, the build and unit test commands, the Node.js build switch, OpenShift as the deployment target, an empty SonarQube project key and, in Self-service, the Jenkins agents of the pipeline while you have not changed them; every other field keeps its value. In Self-service the read fills only the sections the chosen pipeline shows: a SAST pipeline, for example, takes the build tool and the build command and leaves the deployment target, the unit test command and the SonarQube project key alone.

Nothing is ever guessed. When Bitbucket refuses the generic user, has no such repository or branch, or cannot be reached, the box says so with the reason and fills in nothing. While no generic user is set for Bitbucket, the button is switched off and the box names the Admin page where an administrator sets it.

### Supported Stacks and Heuristics

The detector (`RepoStackDetector`) decides the build tool in the order of the library: `pubspec.yaml` (Flutter), the iOS files, `pom.xml` (Maven), the Gradle files (Android with an `AndroidManifest.xml`), the .NET files, a Liquibase changelog, the Python files, `package.json` or `angular.json` at the root (npm), and at last a repository of only SQL and PL/SQL files:

- **Maven**: Detected via `pom.xml`.
  - Parses `<java.version>`, `<maven.compiler.source>`, `<maven.compiler.target>`, `<maven.compiler.release>` or `<jdk.version>` to determine the Java version, which the result message names; it sets no JDK path.
  - Fills in the build goals `clean verify` and the unit test goals `test`, or `test jacoco:report` when the `pom.xml` mentions JaCoCo. It sets no artifact path and no coverage reports.
  - Detects Kotlin plugins (`kotlin-maven-plugin`) and names Kotlin in the result message.
- **Gradle**: Detected via `build.gradle`, `build.gradle.kts`, `settings.gradle`, `settings.gradle.kts` or `gradle/wrapper/gradle-wrapper.properties`, as in the library; `gradlew` alone is no marker.
  - Reads `distributionUrl` in `gradle/wrapper/gradle-wrapper.properties` to identify the exact Gradle release (e.g. Gradle 8.5) and a Java version, which the result message names; it sets no JDK path. 
  - Fills in the build tasks `clean build` and the unit test tasks `test`, or `test jacocoTestReport` when the build file mentions JaCoCo. It sets no artifact path and no coverage reports.
  - Detects Kotlin DSL (`build.gradle.kts`) and Kotlin compiler plugins.
- **Android**: Detected via the Gradle files together with an `AndroidManifest.xml` at the root or in `app/src/main`.
  - Selects `ANDROID` as the build tool and fills in the Gradle tasks of the Gradle entry.
- **iOS**: Detected via `Podfile`, `Package.swift`, a `.xcodeproj` or a `.xcworkspace`, right after Flutter.
  - Selects `IOS` as the build tool. It fills in no commands.
- **npm (Angular, Node.js)**: Detected via `package.json` or `angular.json` at the root when the repository has none of the builds above, no .NET file, no Liquibase changelog and no Python file.
  - Selects `NPM` as the build tool. The Node.js build of the service is then its build, so the stage 0 switch stays off, and the test command stays empty: the library runs `npm test`.
- **Node.js (Stage 0)**: Detected via `package.json` at root or in common frontend directories (`frontend/`, `web/`, `client/`, `ui/`). On Bitbucket Cloud only the `package.json` at the root is found.
  - Automatically enables Stage 0 Node.js pre-build (`build.node.enabled: true`) of a service with another build tool than npm. The Folder with package.json and the other Node.js fields keep their values.
  - Parses `engines.node`, but selects no Node.js installation.
  - Inspects `package.json` to detect the frontend frameworks Angular and React and the test runners Cypress and Jest, and names them in the result message; it names the framework only when no build that the read also finds replaces it: Flutter, Liquibase and Python (pip) always do, Maven and Gradle when the build file mentions Spring Boot. A Python (pip) repository also names pytest instead of Cypress or Jest. It sets no coverage paths, and it writes build and unit test commands only when it finds Maven, Gradle or Liquibase, never npm commands; Flutter gets only the build tool. For a repository with only npm, the read ticks the Node.js build, sets the deployment target and fills in an empty SonarQube project key; the build tool and the commands of the service stay as they are.
- **C# / .NET**: Detected via `global.json`, `Directory.Packages.props`, `Directory.Build.props`, `packages.config` or `build.cake` at the root, or a `.sln`, `.csproj`, `.fsproj` or `.vbproj` file.
  - Selects `DOTNET` as the build tool. It fills in no commands. A service with the build tool MSBuild keeps it, and the result says so, because the read cannot tell classic .NET Framework code from SDK-style code.
- **Liquibase (SQL / PL/SQL)**: Detected via `changelog.xml`, `liquibase.properties`, or `db/changelog/` directories. On Bitbucket Cloud only the two root files are found.
  - Automatically selects `LIQUIBASE` as the primary build tool when the repository has no `pubspec.yaml`, iOS file, `pom.xml`, Gradle build or .NET file, setting the build command `validate` and the unit test commands `updateSQL validate`.
  - It fills only the Liquibase commands. To check, package and deploy the database changes, fill in "Database changes" with the changelog file yourself; see [chapter 7](#7-sql-and-plsql-changes-with-liquibase).
  - A service with database changes keeps its build tool, its commands and its deployment settings when its sources are read, also when the read finds Gradle or Maven at the root of the repository, as in a multi-module build. The read then fills in only an empty SonarQube project key, and its message says that the service keeps Liquibase and names the build tool found at the root.
- **SQL / PL/SQL files (no changelog)**: Detected when the repository has a `.sql`, `.pks`, `.pkb`, `.pls`, `.plb`, `.pck`, `.prc`, `.fnc`, `.trg`, `.tps`, `.tpb`, `.typ`, `.bdy` or `.vw` file outside folders whose name starts with a dot, and no `pubspec.yaml`, `pom.xml`, Gradle build, .NET file, Liquibase changelog, Python file or `package.json`.
  - Selects `SQL` as the build tool, fills "Search folder" with the one top folder that holds every such file and ticks "Set up the build tool automatically" when the service has no JDK path. It fills in no commands: the library writes the changelog and runs Liquibase itself.
- **Flutter / Dart**: Detected via `pubspec.yaml`.
  - Selects `FLUTTER` as the build tool. It fills in no commands and no Flutter field, such as the platform.
- **Python / pip**: Detected via `requirements.txt`, `pyproject.toml`, `setup.py`, or `Pipfile`.
  - Selects `PIP` as the build tool and fills in the build command `pip install -r requirements.txt`, or `pip install .` for a `pyproject.toml`. The test command stays empty: the library runs `pytest --junitxml=junit.xml`.
- **OpenShift Deployment Target**: Detected via `Dockerfile`, `Containerfile`, or manifests in `openshift/`, `k8s/`, or `helm/`. The read finds these folders by their names, without reading what they hold.
  - Sets the deployment target to `OPENSHIFT`. When it finds none of them it names no target and the service keeps the one it has. It fills in no OpenShift target. In Self-service the form takes the target only for a pipeline with a Deployment section, Security or Full: a SAST or OSA pipeline leaves it alone.
- **SonarQube Static Analysis**:
  - Checks if `sonar-project.properties` is present.
  - When omitted, infers default project key (`com.bbh:<derivedKey>`), discovers submodules from `pom.xml` (`<module>`) or `settings.gradle` (`include`), infers source paths (`src/main/java`, `src/main/kotlin`, `lib`, etc.) and test paths (`src/test/java`, `test`), and preconfigures `tools.sonar.projectKey`. The form takes only the project key, and only while its Project key is empty; the modules and the source and test paths are returned by the REST API only.
  - In the pipeline, the SonarQube stage checks if `sonar-project.properties` is present at the root of the workspace. When it is omitted, the stage writes one with the standard BBH default parameters. The read fills in none of them except the project key: it fills in an empty Project key of the form, and the stage writes that key to `sonar.projectKey`, with `com.bbh:` in front when it has none, or, without one, the `com.bbh:<service name>` that the auto-resolve fills in. A Liquibase service with database changes gets no such file ([chapter 7](#the-fields-of-a-service-with-database-changes)). The values below are those of a Maven service in Java, and the [Auto-Resolved Parameters Reference](#auto-resolved-parameters-reference) gives those of the other build tools and languages:
    - `sonar.java.binaries`: `target/classes`
    - `sonar.java.coveragePlugin`: `jacoco`
    - `sonar.language`: `java`
    - `sonar.jacoco.reportPaths`: `target/jacoco.exec`
    - `sonar.junit.reportPaths`: `target/surefire-reports`
    - `sonar.projectKey`: `com.bbh:<projectName>`
    - `sonar.sources`: `src/main/java`
    - `sonar.sourceEncoding`: `UTF-8`
    - `sonar.tests`: `src/test/java`
    - `sonar.dynamicAnalysis`: `reuseReports`
    - `sonar.modules`: inferred from Maven `<module>` or Gradle `include`
  - **Branch Pinning**: SonarQube always scans the specific branch evaluated in the DevSecOps pipeline (`sonar.branch.name`, evaluated from `CHANGE_BRANCH`, `BRANCH_NAME`, or `GIT_BRANCH`), never falling back to master.

### Auto-Resolved Parameters Reference

When auto-resolution is active (`autoresolve parameters: true`, the default, which the portal never changes), the library's `RepoStackAutoResolver` resolves at run time, from the files of the pipeline workspace, the settings that the configuration of a service leaves out. This is not Read sources / Autofill, which fills in only the fields that [How it works](#how-it-works) names. Every service of the portal has a build tool, so the Build Tool rows apply only to a `devsecops_config.yaml` without `buildTool`.

A Liquibase service without database changes gets the Liquibase rows: empty build commands become `updateSQL`, empty unit test commands `validate`, and empty Flags of either the `--changelog-file=` option that [A Liquibase service without database changes](#a-liquibase-service-without-database-changes) describes. Its SonarQube stage writes the `sonar.*` rows to a `sonar-project.properties` at the root of the workspace when the workspace has none there.

The library leaves a Liquibase service with database changes alone: it resolves none of these settings for it except an empty SonarQube project key, which becomes `com.bbh:<service name>`, so it detects no Node.js build and no deployment target, and its SonarQube stage writes no `sonar-project.properties`. Such a service has no Deployment section: the portal writes no deployment target and no deployment settings for it, because its database changes replace the deployment, and the library ignores any deployment target of such a service ([chapter 7](#two-ways-to-configure-a-liquibase-service)).

| Setting / Field | Target Key / Form Field | Workspace Indicator / Manifest | Resolved Default Value |
|---|---|---|---|
| Build Tool | `buildTool` | `pom.xml` present | `maven` |
| Build Tool | `buildTool` | `Podfile`, `Package.swift`, `*.xcodeproj` or `*.xcworkspace` present | `ios` |
| Build Tool | `buildTool` | `build.gradle(.kts)`, `settings.gradle(.kts)` or `gradle/wrapper/gradle-wrapper.properties` present | `gradle` |
| Build Tool | `buildTool` | Gradle files and `AndroidManifest.xml` at the root or in `app/src/main` | `android` |
| Build Tool | `buildTool` | `changelog.xml`, `changelog.yaml`, `liquibase.properties` | `liquibase` |
| Build Tool | `buildTool` | `pubspec.yaml` present | `flutter` |
| Build Tool | `buildTool` | `requirements.txt`, `pyproject.toml`, `setup.py`, `Pipfile` | `pip` |
| Build Tool | `buildTool` | `package.json` or `angular.json` at the root and none of the files above | `npm` |
| Build Tool Auto Setup | `buildToolAutoSetup` | Set to `true` whenever Maven or Gradle is detected | `true` |
| Java / JDK Version | `build.maven.javaVersion` / `build.gradle.javaVersion` | `<java.version>`, `<maven.compiler.source>`, `<maven.compiler.target>`, `<release>` in `pom.xml`, or `jvmToolchain`, `sourceCompatibility` in `build.gradle` | Matched JDK version (`17`, `21`, `11`, `8`) |
| Gradle Version | `build.gradle.version` | `distributionUrl` in `gradle/wrapper/gradle-wrapper.properties` | Exact Gradle wrapper version (e.g. `8.7`, `7.6`) |
| Node.js Stage 0 Enabled | `build.node.enabled` | `package.json` exists in root or standard frontend folders | `true` |
| Node.js Directory | `build.node.dir` | Detected subfolder holding `package.json` | `.`, `frontend`, `web`, `client`, or `ui` |
| Node.js Engine Version | `build.node.version` | `engines.node` in `package.json` (e.g. `>=20.0.0`) | Major Node version (e.g. `20`) |
| Cypress Unit Testing | `tests.unitTests.node.cypress` | `cypress` in `devDependencies` / `dependencies` of `package.json` | `true` |
| Jest Unit Testing | `tests.unitTests.node.jest` | `jest` in `devDependencies` / `dependencies` of `package.json` | `true` |
| Liquibase Build Command | `build.liquibase.commands` | Detected `changelog.xml` / `liquibase.properties` | `['updateSQL']` |
| Liquibase Test Command | `tests.unitTests.liquibase.commands` | Liquibase build tool | `['validate']` |
| Deployment Target | `deployTarget` | `Dockerfile`, `Containerfile`, `openshift/`, `k8s/`, `helm/` present | `openshift` (otherwise defaults to `vm`) |
| Sonar Project Key | `tools.sonar.projectKey` | Empty or missing in config | `com.bbh:<projectName>` or `com.bbh:<appName>` |
| Sonar Language | `sonar.language` | Source tree inspection (`pubspec.yaml` -> `dart`, `requirements.txt` -> `py`, Kotlin files -> `kotlin`, Liquibase -> `sql`, else `java`) | Detected language code |
| Sonar Sources Directory | `sonar.sources` | Missing `sonar-project.properties` | `src/main/java` (Java), `src/main/kotlin` (Kotlin), `lib` (Dart), `db` (SQL), `src` or `.` (Python) |
| Sonar Tests Directory | `sonar.tests` | Missing `sonar-project.properties` | `src/test/java` (Java), `src/test/kotlin` (Kotlin), `test` (Dart), `tests` (Python) |
| Sonar Java Binaries | `sonar.java.binaries` | Maven: `target/classes`; Gradle: `target/classes,build/classes/java/main` | Standard build output directories |
| Sonar Submodules | `sonar.modules` | Submodules in `pom.xml` (`<module>`) or `settings.gradle` (`include '...'`) | Comma-separated module names |
| Sonar Branch Pinning | `sonar.branch.name` | Auto-detected from pipeline branch (`CHANGE_BRANCH`, `BRANCH_NAME`, `GIT_BRANCH`) | Active evaluated branch (never master) |

### Configuration by Deployment Mode

#### 1. Version with Portal (main branch)
- **Read sources / Autofill**: Click **Read sources and autofill** in the Bitbucket section of a service in ITSS COE OneView. OneView reads the branch as its generic user for Bitbucket and fills in the build tool, the build and unit test commands, the Node.js build switch, OpenShift as the deployment target and an empty SonarQube project key; every other field keeps its value. A service with database changes keeps all of them except the SonarQube project key.
- **Pipeline Auto-Resolve (`autoResolveParameters: true`)**: If any fields are left blank, `RepoStackAutoResolver` auto-resolves them during Jenkins execution. Explicit fields always override auto-resolution. Of a Liquibase service with database changes it fills in only an empty SonarQube project key ([Auto-Resolved Parameters Reference](#auto-resolved-parameters-reference)).
- **Jenkinsfile**:
```groovy
@Library('DSOEnhanced@main') _
devSecOpsPipeline(pipelineKey: '<key from OneView>')
```

#### 2. Standalone Version without Portal (DSOEnhancedWithoutPortal)
- **Default Mode**: `autoresolve parameters: true` is enabled by default in `devsecops_config.yaml`.
- **Minimal Configuration**:
```yaml
projects:
  payment-service:
    appId: "APP-12345"
```
- **Disabling Auto-Resolve**: Set `autoresolve parameters: false` under the service to enforce strict manual configuration.
- **REST API SAST**: SAST and DAST go through the AppScan on Cloud REST API v4 and sign in with the one API key of the functional user from the library defaults (`asoc.keyId`, `asoc.token`); a key in `devsecops_config.yaml` is ignored with a warning, and findings marked as `Noise` are left out.

### REST API of the read

- `POST /api/pipeline-setup/sources`: accepts `{ "repositoryUrl": "...", "branch": "develop" }`, the branch optional, and returns `{ "stack": ..., "branch": ..., "jenkinsfilePath": ..., "jenkinsfile": ... }`: the detected stack `DiscoveredStack`, the branch that was read and what the Jenkinsfile of the branch shows (its shared libraries, the pipeline it starts, whether it carries a pipeline key, its Jenkins agents). It answers 409 Conflict while no generic user is set for Bitbucket, 400 for an address that is no Bitbucket repository and 503 with the reason when Bitbucket or OIS did not answer.

## 17. Bitbucket Pull Request Decoration & Shift-Left Feedback

Shift-left security is most effective when developers receive immediate, context-rich feedback inside their existing code review interface rather than logging into separate security dashboards.

The pipeline library decorates the pull requests itself, on Bitbucket Server (comments anchored in the diff) and Bitbucket Cloud (inline comments), with the Bitbucket credentials of the job. After it has commented on a pull request or opened one, it reports the decoration to OneView with `POST /api/dso/bitbucket/pull-requests/decorate`, with the pipeline key of the run (the `DSO_PIPELINE_KEY` or `PIPELINE_KEY` of the job when it sets one, else the key of the service) and the job, build, branch and commit of the run, and OneView records it for the pipeline of the run. OneView does not call Bitbucket for it.

### Pull Request Consolidation Strategy

To keep code review clean, uncluttered, and actionable, the pipeline divides security findings into two distinct Pull Requests:

1. **Static Security Pull Request (Single Consolidated PR)**:
   - Created during the static analysis stage of security and full pipelines.
   - **Nexus IQ GoldenFix**: When direct dependencies violate open source policy, GoldenFix updates package manifests (`pom.xml`, `build.gradle`, `package.json`, `requirements.txt`, `pubspec.yaml`) in a dedicated branch (`GoldenFix-YYYYMMDDHHMM`) and opens a Pull Request.
   - **HCL AppScan SAST**: SAST results are matched against files and line numbers. Findings with status `Noise` are filtered out. Genuine vulnerabilities (SQL Injection, XSS, Path Traversal, etc.) are posted as inline line comments directly on the affected code, providing the vulnerability description, severity, and remediation guidance.
   - **SonarQube**: Static code quality, vulnerability, and bug issues are added as inline line comments on the specific code lines.
   - Developers review and merge automated version upgrades and security recommendations in a single PR review.

2. **DAST Dynamic Security Pull Request (Dedicated PR)**:
   - Dynamic application security testing (DAST) inspects running applications against external web endpoints.
   - Findings from DAST (such as missing HTTP security headers, insecure cookie configurations, CORS misconfigurations, or SSL/TLS cipher suites) are operational and infrastructure concerns rather than source file flaws.
   - When DAST detects policy violations, a dedicated separate PR (`security-dast-<project>`) is created, keeping operational remediation cleanly isolated from application source code changes.

The pull request of the analysed branch, in a pull request build or when the branch has an open pull request in Bitbucket, gets the comments of the SAST, Nexus IQ and SonarQube findings as well.

### Where a comment goes

The rules are those of the library, which reads the files the pull request changes (Bitbucket Server `changes`, Bitbucket Cloud `diffstat`) before it comments:

- A finding with a line in a file the pull request changes is a comment under that line. When Bitbucket refuses the line, the finding becomes a pull request comment that starts with the file and the line.
- The findings of a file the pull request does not change are one pull request comment that names the file and the line of each finding.
- Findings without a file are one pull request comment.
- When the changed files cannot be read, every finding with a line is tried under its line.

The `remediation` of a finding is shown as **Recommended fix**. The library fills it with the fix recommendation it reads from the AppScan API for a SAST finding and with the version Nexus IQ recommends for a dependency.

### What OneView records

- **The pipeline.** OneView finds the pipeline of a decoration as it finds the pipeline of a report: by the active pipeline key sent with it, otherwise by its Jenkins job when exactly one pipeline has that job. A decoration for which neither finds a pipeline is still recorded, without a pipeline, and shows on no pipeline page.
- **What it keeps.** The run (job, build, branch and commit), the service, the kind of pull request, the pull request (repository, number, address, title, the branch it merges and the branch it merges into, and whether the library opened it in this decoration: a new `security-dast-<service>` holds the DAST report in its description and has no comment), the comments the library added under a line and on the pull request, whether it stopped at its maximum of comments and that maximum, the summary, and the first 500 findings with the number of all the findings. The pipeline key is not stored with a decoration, and neither the answer of `POST /api/dso/bitbucket/pull-requests/decorate` nor `GET /api/pipelines/{id}/pull-request-decorations` holds it.
- **Nothing is refused for its content.** A text longer than its column is cut and ends with `...`. A kind other than `BRANCH`, `STATIC` and `DAST` is recorded as no kind. An address of the pull request that is not `http` or `https`, or that is longer than its column (2000 bytes), is recorded as no address instead of being cut, so that the page never links a cut address, and the user name and password in an address are left out. A request without `repositoryUrl` or `pullRequestId` records nothing and is answered `SKIPPED`, as before.

### Where OneView shows them

The page of a pipeline shows **Pull request decorations** after **Latest runs**: the newest 20 decorations of the pipeline, newest first. Each row shows when OneView recorded the decoration, the build, the kind (*Pull request of the analysed branch*, *Static security pull request*, *DAST pull request*, or *Pull request* for a kind OneView does not know), the pull request by its title or number, with a link to Bitbucket, the branch it merges and the branch it merges into, the service, the comments added (under a line and on the pull request, and "limited to" the maximum when the library stopped there) and the number of findings per tool. **Show the findings** lists them with their tool, severity, file and line, title and recommended fix. Every text is shown as text, never as HTML.

### REST API of the pull request decoration

- `POST /api/dso/bitbucket/pull-requests/decorate`: records the decoration of a pull request that the library reports.
- `GET /api/pipelines/{id}/pull-request-decorations?limit=<n>`: the newest decorations of a pipeline, newest first, each with its findings, 20 unless `limit` asks for another number and at most 100. A decoration holds every field of the request except the pipeline key and `credentialsId`, with its `id`, the `pipelineId` and `recordedAt`. A pipeline that does not exist is answered with 404 and `Pipeline <id> does not exist`, as by `GET /api/pipelines/{id}`.

`POST /api/dso/bitbucket/pull-requests/decorate` keeps the path, the request and the answer it had when OneView posted the comments itself, so every request that was valid before still is. The fields after `summary` are new and optional:

| Field | Meaning |
|-------|---------|
| `repositoryUrl`, `pullRequestId` | The repository and the number of the pull request. Without one of them nothing is recorded. |
| `sourceBranch`, `targetBranch` | The branch the pull request merges and the branch it merges into. |
| `findings` | The findings of the decoration, each with `tool`, `severity`, `file`, `line`, `title`, `description` and `remediation`. |
| `summary` | The summary comment of the pull request, in Markdown. |
| `credentialsId` | Accepted and ignored: OneView does not call Bitbucket. |
| `pipelineKey`, `job`, `build`, `branch`, `commit` | The run that decorated the pull request: its pipeline key, Jenkins job, build number, branch and commit. |
| `service`, `kind` | The service and the kind of pull request: `BRANCH` (the pull request of the analysed branch), `STATIC` (the static security pull request) or `DAST` (the DAST pull request). |
| `pullRequestUrl`, `title`, `created` | The address and the title of the pull request, and `true` when the library opened the pull request in this decoration (`security-static-<service>`, `security-dast-<service>`), `false` for the pull request of the analysed branch and for the GoldenFix pull request. |
| `lineComments`, `generalComments` | The comments added under a line of a changed file and on the pull request itself. |
| `limited`, `maxComments` | `true` when the library stopped at its maximum of comments for one run (`pullRequestDecoration.maxComments`), and that maximum. |
| `findingsTotal` | The number of all the findings, also those the library did not send. |

The answer is `200` with the number of the pull request, `commentsAdded` (the `generalComments` of the request), `lineCommentsAdded` (its `lineComments`), both 0 when they are not sent, the status `RECORDED` (`SUCCESS` while OneView posted the comments) and a message:

```json
{"pullRequestId": "12", "commentsAdded": 2, "lineCommentsAdded": 3, "status": "RECORDED",
 "message": "Recorded the decoration of pull request 12 for pipeline 7"}
```

Without a pipeline the message is `Recorded the decoration of pull request 12 without a pipeline: OneView finds no pipeline by the pipeline key or the job`. Without `repositoryUrl` or `pullRequestId` the status is `SKIPPED` and the message `Missing repositoryUrl or pullRequestId`.

## 18. Business Services

Admin, Business Services lists the groups of products with their product, service and pipeline counts.

- "Add business service" creates one. A name must be unique.
- A Business Service can be renamed or deleted. A Business Service that still holds products cannot be deleted.
- The portal starts with the five BBH Business Services: AI Lab, Capital Partners, Corporate Technology, Custody and Fund Services.

The Pipelines page shows the pipelines of the Business Service chosen in the bar above it, or of every Business Service; see [Business service and application](#business-service-and-application). The table of Admin, Business Services counts the pipelines of each Business Service, active and with an invalidated key.

## 19. Action history

The Action history records every change made in the portal: who did it, when, what was done, on which resource and with which result. Search by user, resource or details, and filter by action, resource and status.

The recorded actions are: create, update and delete a product; create, update and delete a pipeline; create a Jenkins job; issue a new key; invalidate a key; create, rename and delete a business service; update the service template; update the Library defaults; update the Jenkins automation; update the Bitbucket automation; initialize the portal. An import of a devsecops_config.yaml or config.yaml stores nothing and is not recorded.

QM Metrics and Agile COE record these actions, under the names the Action filter shows:

| Area | Actions |
|------|---------|
| QM Metrics | Update BBH quality targets; Update QM Metrics application; Update QM Metrics business service (its LOB); Update QM Metrics Grafana panels; Update Apollo ID, which DevSecOps and Agile COE share. |
| Agile COE, administration | Update agile team; Update Agile COE department (its pillar); Add, Update and Delete maturity category; Add, Update and Delete question; Update and Remove department wording; Give, Update and Remove Agile COE role; Update permissions of the roles; Update Agile COE settings; Send test notification. |
| Agile COE, assessments | Request assessment; Start assessment; Cancel assessment; Invite participants; Remove participant; Send reminder; Request report (also when it is sent again); Review assessment; Upload report. |
| Agile COE, metrics | Update team metric; Record metric value; Remove metric value. |

An action of Agile COE that prepares notifications says in its details what happened to them, since delivery follows only after the action is saved: for example "Requested an assessment in Agile COE; 1 notification recorded, not sent because no delivery address is configured", "Sent 3 reminders for the assessment in Agile COE" only when all three were sent, and "Recorded 3 reminders for the assessment in Agile COE (...)" otherwise ([Notifications](#notifications)). A response to the questionnaire of Agile COE is never recorded, so that no entry tells who responded or when. A change that OneView refused, for example a role for a person who has it already, is recorded with the result Failure. While an administrator views Agile COE as another person ([View as](#roles-permissions-and-view-as)), every action is still recorded under the administrator. Entries of the former assessments of agile coaches, Record agile assessment and Delete agile assessment, stay in the history; nothing writes them any more.

The Action history shows the actions of the business service or the application chosen in the bar above it. Every action keeps the business service and the application it was on. Actions recorded before changeset 048 kept only the name of their business service: they are shown for the business service of that name, and not for one application.

The portal has no sign-in yet. Every action is recorded as the default administrator until BBH single sign-on is added.

## 20. QM Metrics

QM Metrics (`/qa`, title "QM Metrics", subtitle "Quality Management Overview") shows the quality of the applications: the test executions, the test automation, the manual testing, the defects and the manual hours saved by automation. Every product of the catalog is an application. An application is counted once an administrator sets it up, lets it take part and leaves it visible ([Administration of QM Metrics](#administration-of-qm-metrics)).

> [!IMPORTANT]
> The figures of QM Metrics are sample data today. They come from a sample source inside OneView until the test and defect tools are connected, and every level says so in a banner: "Sample data. These figures are examples that show how the page works; they are not production metrics." OneView has no metrics engine: it stores no metric and runs no job, it only sums and compares what its source answers. The real metrics, their tools and the Grafana panels are still to be agreed (item O.1 of `TODO.md`).

| State of an application | Meaning |
|-------------------------|---------|
| Takes part | The application was set up and takes part. It has its own dashboard and is counted in the figures of its business service and of BBH. |
| Not set up | Nobody has set up the application yet. It is in no figure and works to the BBH targets. |
| Does not take part | The application was set up and then taken out. Its dashboard says so; its settings are kept for when it takes part again. |
| Hidden | The application is not visible in QM Metrics: it is in no dashboard and no figure, and its own dashboard cannot be opened. Its set-up, its targets and its Apollo ID are kept. |

### The three levels of QM Metrics

The bar above the page chooses the level ([Business service and application](#business-service-and-application)): All business services opens Level 1, a business service Level 2 and one application Level 3. A click on a row of a table opens the next level, as if it had been chosen in the bar, and the breadcrumb "QM Metrics / business service / application" moves back up. The line of business (LOB) groups business services above them: it is a filter of Level 1 and is shown on Levels 2 and 3, but the bar does not offer it.

Every level has the filter Time period and a Refresh button, and shows a loading state, an error with Try again, and an empty state that says what is missing, for example that no application of the business service takes part yet.

| Level | Filters | KPI cards | Charts | Table |
|-------|---------|-----------|--------|-------|
| 1, All business services | Time period, Line of business (LOB), Business service | Total applications, Total test executions (automated and manual), Test automation coverage (of the test cases), Open defects (critical among them), Manual hours saved | Test execution trends, Manual vs automated testing, Defect trends (open defects above, new and resolved below, on one time axis), Quality overview by business service | Business services: Business service, Applications, Test executions, Automation coverage, Open defects, Quality status |
| 2, One business service | Time period | Applications, Test executions, Automated tests, Manual tests, Open defects, Manual hours saved | Testing activity over time, Automation vs manual testing, Defects by application, Test results overview | Applications: Application, Apollo ID, Automated tests, Manual tests, Test results, Open defects, Quality status |
| 3, One application | Time period, Application | Total test cases, Test executions, Passed tests, Failed tests, Open defects, Manual hours saved | The 14 charts of Grafana in four categories, see [Grafana panels of an application](#grafana-panels-of-an-application) | none |

- Level 1 lists every business service of the catalog after the LOB filter, also one whose applications are not counted (with zeros and the status No data). A row "No business service" appears only when a counted application has no business service. The filter Business service opens Level 2 like the bar; its list follows the LOB.
- Level 2 names the business service, its quality status and its LOB ("Not assigned" without one). Automated tests and Manual tests are the automated and manual executions of the period. An application without an Apollo ID shows "Not mapped".
- Level 3 names the application with its code, its quality status, its Apollo ID, its business service, its LOB and its QA lead, and the quality targets it works to. The filter Application lists the other applications of the same business service that take part and are visible. An application that does not take part shows "Does not take part" and no figures; a hidden or unknown application shows that it is not in QM Metrics.

![QM Metrics, all BBH, with sample data](../examples/screenshots/v25/01-qm-level-1-all-of-bbh.png)

![Applications of a business service and their quality status](../examples/screenshots/v25/02-qm-level-2-business-service.png)

![QM Metrics of one application: the header, its targets and the key figures](../examples/screenshots/v25/03-qm-level-3-header.png)

### Time period

Time period offers 7, 30, 90, 180 and 365 days, 30 days by default. The choice is kept in the address (`/qa?range=90d`), so a link opens the same period. The charts over time have one point a day for 7 and 30 days, one a week for 90 and 180 days (13 and 26 points, the oldest shorter) and one a month for 365 days (12 points); every period ends today. The Grafana panels of Level 3 show the same period (`from=now-<period>`).

### Quality status

Every application, business service and BBH as a whole has a quality status. An application is compared with the targets it works to (its own, or the BBH targets, see [Quality targets](#quality-targets)):

| Status | Rule |
|--------|------|
| No data | The application has no test execution in the period. |
| At risk | More open critical defects than allowed, or a pass rate more than 10 points below the pass rate target. |
| Needs attention | A pass rate below the pass rate target, or an automation coverage below the coverage target. |
| On target | None of the above. |

A business service and BBH have the worst status of their applications that have data, in the order At risk, Needs attention, On target, and No data when none has data. The thresholds are provisional, and the pages say so: the 10 points are a starting value, and the coverage target is compared with the automation coverage (the share of the test cases that are automated) because the sample source has no code coverage.

### Where the figures come from

The sample source derives the figures of an application from the number of its product and from the days of the period. It uses no random numbers and stores nothing: the same application shows the same figures for the same day, and the series moves on by one day each day. Applications differ in character, so that every quality status appears among a handful of them. The figures add up: passed and failed tests make the executions, automated and manual executions make them too, and the open defects of the severities make the open defects.

The banner is on all three levels and on the QM Metrics card of the Main Landing Page ("Sample data: these figures are examples, not production metrics."). Every answer of the API names its source, `"source": "SAMPLE"`. A real source later is a second adapter of the same port in the backend; the pages and the API stay as they are.

### Grafana panels of an application

Level 3 shows 14 charts in four categories. Each chart is a panel of Grafana, embedded in OneView, once an administrator configures it under [Admin, QM Metrics, Grafana panels](#grafana-panels):

| Category | Charts |
|----------|--------|
| Test execution | Test execution trends, Passed vs failed tests, Test execution history |
| Automated testing | Automated test executions, Automation coverage, Automation trends |
| Manual testing | Manual test executions, Manual test cases, Manual testing trends, Manual hours saved |
| Quality issues | Open defects, Defect severity distribution, Defect trends, Code quality |

A panel has the same height as the others, so that the charts line up, and it shows one of these states:

| State | What the panel shows |
|-------|----------------------|
| Loading | "Loading the panel from Grafana..." while Grafana answers. The panel is only asked for once it scrolls into view. |
| Shown | The panel of Grafana for this application and period, with "Open in Grafana", which opens the whole dashboard on the same application and period. |
| Error | "The Grafana panel did not load. Grafana did not answer within 15 seconds.", with Retry and Open in Grafana. |
| Placeholder | No panel is configured for the chart: "Placeholder: no Grafana panel is configured for this chart", a chart of the sample figures where the sample has them (a single figure for Manual test cases and Manual hours saved; a sentence for Code quality, for which the sample has nothing), and a link to Admin, QM Metrics, Grafana panels for the administrator. |

OneView builds the address of a panel itself. It takes the dashboard that applies (the dashboard of the chart, else the Grafana dashboard of the application, else the default quality dashboard), replaces `/d/` in its path with `/d-solo/`, keeps its query and adds `panelId=<panel id>`, `var-<variable>=<Apollo ID>` (left out without an Apollo ID), `from=now-<period>`, `to=now` and `theme=light`. A chart has no panel, and shows the placeholder, when it has no panel id, when no dashboard applies or when the address of the dashboard has no `/d/`. Grafana itself decides what the panel shows: the person must be able to open the dashboard in Grafana, and Grafana must allow its panels to be embedded.

![Grafana panels of an application, here placeholders because no panel is configured](../examples/screenshots/v25/04-qm-level-3-test-execution.png)

### The Apollo ID

The Apollo ID is the identifier of an application that QM Metrics, DevSecOps and Agile COE share. It is stored once, with the product: Admin, Products, the application dialog of QM Metrics and the team dialog of Agile COE change the same value, and a change in one shows in the others. Grafana receives it in the dashboard variable, so a panel shows the figures of that application. Level 2 lists it for every application. No two products may carry the same Apollo ID; the rules are those of [the product](#the-product).

### Quality targets

| Target | Meaning | Values | BBH target when OneView starts |
|--------|---------|--------|--------------------------------|
| Code coverage (%) | At least this share is covered; the quality status compares it with the automation coverage for now. | 0 to 100 | at least 80% |
| Test pass rate (%) | At least this share of the tests passes. | 0 to 100 | at least 95% |
| Open critical defects (at most) | At most this many critical defects are open. | 0 to 999999 | at most 0 |

Admin, QM Metrics, Applications and targets, BBH quality targets sets the targets of BBH. They need all three values. A change applies at once to every application without a target of its own, and leaving the page with a change that is not saved asks first. The BBH targets and the Grafana panels are stored together, in one row: when someone else saved either of them after you opened the page, nothing is saved and nothing is overwritten. The page then says "Someone else saved the BBH targets or the Grafana panels after you opened this page. The two are stored together."; Reload shows the current values, then make your change again.

### Administration of QM Metrics

Admin, QM Metrics has three tabs: Applications and targets (`/admin/qa/applications`, with the bar), Business services (`/admin/qa/business-services`) and Grafana panels (`/admin/qa/grafana`). `/admin/qa` opens the first.

#### Applications and targets

Below the BBH quality targets, the table lists the applications of the business service or the application chosen in the bar: Application, Apollo ID ("Not mapped" without one), Business service, LOB ("Not assigned"), QM Metrics (whether it takes part), Visible (Visible or Hidden), QA lead, Targets and Last changed. The summary above it counts them, for example "1 of 2 applications take part, 1 hidden". Set up, or Edit for an application set up before, or a click on its name opens the application:

| Field | Meaning |
|-------|---------|
| Takes part in QM Metrics | Ticked for an application that was never set up. Untick it to keep the application out; its settings are kept. |
| Visible in QM Metrics | Untick it to hide an application that must not be shown, for example one that is being retired. A hidden application is in no dashboard and no figure. |
| Apollo ID | The ID of the application in Apollo, for example `APM0012345`. Up to 100 letters, digits, `.`, `_`, `:` or `-`, starting with a letter or a digit, and unique. The hint says that it is shared with DevSecOps and Agile COE. |
| QA lead | The person who leads the quality of the application. At most 200 characters. |
| SonarQube project key | The key of its project in SonarQube, for example `com.bbh:cert-scanner`. At most 400 characters. |
| Defect project key | The key of the project its defects are tracked in, for example `CERT`. At most 100 characters. |
| Grafana dashboard | The address of its own quality dashboard in Grafana, starting with `http://` or `https://`, without spaces, double quotes, backslashes, `$` or backticks. At most 1000 characters. Its panels are used for the charts that have no dashboard of their own. |
| Code coverage (%), Test pass rate (%), Open critical defects (at most) | The targets of its own. Leave one empty to use the BBH target, which the hint under the field shows. |

The Apollo ID is saved first, by a request of its own, and only when it changed. When it is refused (not valid, or used by another product: "Apollo ID X is already used by Y"), the field says so and nothing else is saved. When the Apollo ID was saved and the rest is refused, the dialog stays open and says "The Apollo ID was saved; the rest was not." A field left empty is not set. The limits count an accented letter or a symbol as two or three characters. When someone else changed the application after you opened it, nothing is saved and nothing is overwritten: the window and the list then show their changes, so make your change again and save.

![Admin, QM Metrics, Applications and targets](../examples/screenshots/v25/05-admin-qm-applications-and-targets.png)

#### Business services

The table lists every business service with its LOB and the number of its applications. "Set LOB" or "Change LOB" opens one business service: the LOB is free text of at most 200 characters, and the line "Already in use:" offers the LOBs that other business services have as buttons, so that the same name is written the same way. An empty field removes the LOB. The LOB filter of Level 1 compares the names exactly.

![Admin, QM Metrics, Business services](../examples/screenshots/v25/06-admin-qm-business-services.png)

#### Grafana panels

| Field | Meaning |
|-------|---------|
| Default quality dashboard | The address of the Grafana dashboard that holds the quality panels, for example `https://grafana.bbh.com/d/<uid>/quality`. Rules as for the Grafana dashboard of an application. |
| Dashboard variable for the Apollo ID | The name of the variable of the dashboard that receives the Apollo ID: letters, digits and `_`, at most 100. Empty means `apollo_id`. |
| Panel id (one for each of the 14 charts) | The id of the panel in the dashboard, a whole number from 1. Empty removes the panel of the chart, which then shows the placeholder. |
| Own dashboard (one for each chart) | Optional: the address of another dashboard for this chart. A chart with its own dashboard needs a panel id. |

Under every chart a chip says what Level 3 will show: Embedded, Placeholder or Not decided, with the reason (no panel id, no dashboard, or an address without `/d/`). "Save Grafana panels" saves the page; leaving it with changes asks first. Which panels and dashboards BBH uses is not decided yet: until an administrator fills this page, every chart of Level 3 shows its placeholder.

![Admin, QM Metrics, Grafana panels](../examples/screenshots/v25/07-admin-qm-grafana-panels.png)

### REST API of QM Metrics

| Request | What it does |
|---------|--------------|
| `GET /api/qa/dashboard?range=&lineOfBusiness=` | Level 1: `totals`, `trend`, every business service with its totals, and `linesOfBusiness` for the filter. `range` is `7d`, `30d` (default), `90d`, `180d` or `365d`; another value is 400. |
| `GET /api/qa/dashboard/business-services/{departmentId}?range=` | Level 2: the business service with its LOB, `totals`, `trend` and its applications; 404 for an unknown business service. |
| `GET /api/qa/dashboard/applications/{productId}?range=` | Level 3: the application, `totals`, `trend`, `defectsBySeverity`, the effective `targets` and the 14 `panels` with `embedUrl` and `dashboardUrl` (`null` when not configured). 404 for an unknown or hidden application; 200 with `enabled: false` and no figures for one that does not take part. |
| `GET /api/qa/summary?departmentId=&productId=` | The figures of the card of the Main Landing Page, over 30 days. |
| `GET /api/qa/defaults`, `PUT /api/qa/defaults` | The BBH targets (`coveragePercent`, `passRatePercent`, `maxCriticalDefects`) with their `version`, which is `null` while they were never saved; the PUT sends `{"targets": {...}, "version": <the version read>}`. 409 means someone else saved the targets or the Grafana panels first. |
| `GET /api/qa/applications`, `GET /api/qa/applications/{productId}` | Every application, or one, with `apolloId`, `lineOfBusiness`, `enabled`, `visible`, `setUp`, its own `targets` and the `effectiveTargets` it works to. |
| `PUT /api/qa/applications/{productId}` | Sets up or changes one application: `enabled`, `visible` (true when left out), `qaLead`, `sonarProjectKey`, `defectProjectKey`, `dashboardUrl`, `targets` (a target left `null` is the BBH target) and the `version` read, `null` for an application never set up. |
| `GET /api/qa/business-services`, `PUT /api/qa/business-services/{departmentId}` | The business services with their LOB and `applicationCount`; the PUT sends `{"lineOfBusiness": ..., "version": ...}`. |
| `GET /api/qa/grafana`, `PUT /api/qa/grafana` | The default dashboard, the variable and the 14 charts with their panel id and own dashboard. The PUT changes only the charts it names; `panelId: null` removes a panel. It shares its `version` with `/api/qa/defaults`. |
| `PUT /api/products/{productId}/apollo-id` | Sets or removes (`null` or empty) the Apollo ID of a product: `{"apolloId": "APM0012345"}`. 400 for an ID that breaks the rules, 409 when another product has it, 404 for an unknown product. |

## 21. Agile COE

Agile COE (`/agile`, title "Agile COE", subtitle "Agile Maturity Overview") runs the agile maturity assessments of the products of BBH. It replaces the questionnaire in Microsoft Forms and the evaluation in Excel: a system owner starts an assessment of a product, the team answers an anonymous questionnaire, the agile coaches get three generated drafts and upload the final report, and the dashboards show the maturity and the progress by product, department and pillar.

Agile COE says department for a business service and product for an application. A department belongs to a pillar, which an administrator sets ([Departments](#departments)). A product takes part once an administrator sets up its team and ticks Takes part ([Teams](#teams)); a product that does not take part is in no dashboard, and its own page says so.

What is not decided yet is marked as such in OneView and in this chapter: the assessment frequency (a completed assessment is valid for six months, "pending confirmation"), the permissions of the roles ("Provisional"), the six maturity categories and their questions (a starting set that an administrator changes), and who may do what before BBH single sign-on exists ("View as").

### The three levels of Agile COE

The bar above the page chooses the level ([Business service and application](#business-service-and-application)): All business services opens Level 1, a department Level 2 and one product Level 3. A click on a row opens the next level, and the breadcrumb "Agile COE / department / product" moves back up. Every level has a Refresh button, a loading state, an error with Try again and an empty state, and says "You do not have access" with the reason when the person may not open it ([Roles, permissions and View as](#roles-permissions-and-view-as)).

| Level | Filters | KPI cards | Charts | Table |
|-------|---------|-----------|--------|-------|
| 1, Executive / pillar | Pillar, Department (the same as the bar), Assessment period, Assessment status | Total products (with how many have not started), Assessments requested, Assessments in progress (with the participation), Completed assessments, Average agile maturity (with its level), Overdue assessments | Agile maturity overview (a radar of the average of every category), Maturity distribution across products (how many products are at each of the five maturity levels), Assessment status distribution (all eight statuses), Agile maturity by department, Assessment completion trends (requested and completed assessments of the last 12 months) | Departments: Department, Pillar, Products, Requested, In progress, Completed, Overdue, Average maturity, Participation |
| 2, Department | Assessment period, Assessment status | The same six cards for the department, with the shorter labels In progress and Average maturity | Maturity by product (final or preliminary), Assessment progress (the participation of every product with an assessment, "threshold reached" or "below the threshold"), Maturity category comparison (a radar of the department against all of BBH) | Products: Product, Apollo ID, Assessment status, Participation rate, Maturity level, Last assessment, Next assessment due, Actions (View, Request) |
| 3, Product | none | Assessment status, Invited participants, Completed responses, Participation rate, Last assessment date, Next assessment due | The steps of the assessment: Requested, In progress, Threshold reached, Report requested, Under review, Completed | The tabs of the product, see [The page of a product](#the-page-of-a-product) |

- The filters are kept in the address (`/agile?pillar=...&period=2026-H2&status=OVERDUE`). Assessment period is "Latest assessment" (the current assessment of every product) or a half-year such as "2026 H2", which takes the newest assessment requested in that half-year; a product without one counts as Not started for it. Assessment status keeps only the products in that status, before anything is summed.
- In progress counts the statuses In progress, Ready for review, Report requested and Under review. Participation is the share of the invited people who responded, over the assessments shown.
- The maturity of a product is the overall score of its newest assessment whose report was requested, under review or completed. It is preliminary, and marked so, until the assessment is completed. Average agile maturity is the mean of the maturities of the products shown.
- Level 1 shows Agile maturity overview over the whole width, its radar and Maturity distribution across products side by side, then Assessment status distribution next to Agile maturity by department, then Assessment completion trends over the whole width. Level 2 shows Maturity by product above Assessment progress, next to Maturity category comparison. In a window narrower than 1100 px every chart takes the whole width.
- Level 1 shows only the departments the person may see; Level 2 compares a department with all counted products of BBH, whatever the person sees.
- Request in the table of Level 2 asks for an assessment of a product; it is off, with the reason written next to it, where the person may not request one or the product has an open assessment (requested, in progress, report requested or under review, also when it is overdue).
- A product whose code starts with `SAMPLE-` (case ignored) is sample data. While a level or a product page shows such a product, it carries the sample-data banner, and the Agile COE card of the Main Landing Page marks its figures as sample data ([Sample data on the local database](#sample-data-on-the-local-database)).

![Maturity of all BBH](../examples/screenshots/v25/08-agile-level-1.png)

![Maturity of a department](../examples/screenshots/v25/09-agile-level-2-department.png)

### The page of a product

Level 3 names the product with its code and its status, and lists its Apollo ID, department, pillar, team, way of working and agile coach. Below the six summary cards, the steps of the assessment show how far the current assessment is, with the day of each step. The tabs are kept in the address (`?tab=results`):

| Tab | What it shows |
|-----|---------------|
| Overview | Questionnaire completion ("6 of 8 invited people completed the questionnaire", with a bar that marks the threshold), whether the report can be requested and, once it is, when, by whom and for whom, the card Actions with every action of the assessment, the facts of the current assessment, the previous completed assessment, the assessment rules (threshold, frequency with "pending confirmation", time to respond, reminder due) and the assessment history. |
| Questionnaire | The categories and questions as the department of the product reads them, with a note that the wording can differ by department while the questions stay comparable; "Open my questionnaire" for a person who is invited. |
| Participants & responses | Invited, Completed, Pending and Participation rate, Invite participants, Send reminder to everybody pending, and the list of the invited people ([Inviting participants and reminders](#inviting-participants-and-reminders)). It never shows who gave which answer. |
| Maturity results | The results, once the report is requested ([Maturity results](#maturity-results)). |
| Reports | The report status, the request date, the agile coach of the team and the reviewer, Request report (or Request report again) with its reason when it is off, Start review, Upload final report, the validity and next assessment due, the three generated drafts (once the report is requested) and the final reports with View and Download. |
| Metrics | The agile metrics of the team ([Metrics of a team](#metrics-of-a-team)). |
| Notifications | The notifications of the product and whether they were sent ([Notifications](#notifications)). |

A click on an earlier assessment in Assessment history shows it read-only, with a banner and "Back to the current assessment"; the address keeps it (`?assessment=<id>`). The Metrics tab always shows the metrics as they are now.

![Maturity of a product: an assessment in progress](../examples/screenshots/v25/10-agile-level-3-in-progress.png)

![Maturity of a product: a completed assessment](../examples/screenshots/v25/11-agile-level-3-completed.png)

### Assessment statuses

An assessment is stored with its stage: Requested, In progress, Report requested, Under review, Completed or Cancelled. The status a product shows is derived from it every time it is read, never stored:

| Status | When |
|--------|------|
| Not started | The product has no assessment, or only cancelled ones. |
| Requested | Someone asked for an assessment; nobody has started it. |
| In progress | The questionnaire is open and the report cannot be requested yet: the participation threshold is not reached, or fewer than three people responded. |
| Ready for review | The questionnaire is open, the participation threshold is reached and at least three people responded: the report can be requested. No results are shown yet. |
| Report requested | The report was requested from the agile coaches. The questionnaire is closed. |
| Under review | An agile coach took the assessment into review. |
| Completed | The final report was uploaded and the assessment is still valid. |
| Overdue | The current assessment of the product is requested or in progress and its response deadline has passed, or it is completed and its validity has ended, so that the next assessment is due. An earlier assessment, superseded by a newer one, never shows Overdue; it shows the status of its stage. |

The current assessment of a product is its newest assessment that is not cancelled. A product has at most one open assessment (requested, in progress, report requested or under review); a second request is refused with "An assessment of <product> is already open."

### The life of an assessment

| Step | Action and who takes it by default | What happens |
|------|------------------------------------|--------------|
| Request | Request assessment (executive, department head, system owner, agile coach) | A dialog with an optional note. The assessment is Requested. OneView records an assessment request notification to the system owners of the product, when it has any. |
| Start | Start assessment (system owner) | A dialog with the Response deadline (today plus the response time of the settings), the Assessment owner e-mail (the person who starts it), the People to invite (may be empty) and the Invitation text of the settings. It starts the requested assessment, or creates one and starts it. The questionnaire is open: In progress. |
| Invite | Invite participants (system owner) | People are added while the assessment is in progress; each gets an invitation with a personal link. |
| Remind | Send reminder to everybody pending, or Remind on one person (system owner, team owner, agile coach) | A reminder with the personal link goes to the people who have not responded. |
| Threshold | Reached by the responses, or by taking back a pending invitation | The response or the take-back that first meets the threshold and the minimum of three responses records a threshold reached notification to the assessment owner, once. The status becomes Ready for review: the report can be requested. No results are shown yet. |
| Request report | Request report (system owner), only from Ready for review on | OneView closes the questionnaire, stores the results as they are, generates the three drafts and records the report request with them for the agile coaches: Report requested. From now on the results and the drafts are shown. |
| Review | Start review (agile coach) | The agile coach becomes the reviewer: Under review. |
| Upload | Upload final report (agile coach) | The first upload completes the assessment. |
| Cancel | Cancel assessment (system owner; also who may request while it is only requested) | Any open assessment can be cancelled; a cancelled assessment counts nowhere. |

Every action is on the Overview tab of the product, in the card Actions, or on the tab it belongs to. A button that is off says why in a line under it, for example "You need the permission Start assessment for Payments Hub." or "People are invited only while the assessment is in progress."; the reasons are not hidden in a tooltip. Every action is recorded in the Action history, except a response to the questionnaire; the entry says what happened to the notifications of the action, for example "Requested an assessment in Agile COE; 1 notification recorded, not sent because no delivery address is configured" ([Notifications](#notifications)). When someone else changed the assessment after the page was loaded, OneView refuses the action (409): the dialog closes, a message gives the reason followed by "The page now shows the current state of the assessment.", and the page loads again. OneView has no background job: invitations and reminders go out when a person sends them, and nothing is sent automatically when a deadline passes.

### Inviting participants and reminders

Invite participants (and the people field of Start assessment) takes e-mail addresses separated by new lines, commas or semicolons, also in the form `Name <name@bbh.com>`. The field counts the valid addresses as you type and lists the ones it cannot read. Addresses are compared in lower case; a person invited before is skipped and named. An optional Message goes with the invitation.

Every participant gets a personal link `<portal address>/agile/questionnaire/<token>`, where the token is 43 random characters. The portal address is set in Admin, Agile COE, Settings; without it the link is relative (`/agile/questionnaire/<token>`) and only works for someone who opens it on OneView. The tab Participants & responses lists the invited people with the day of their invitation, Completed or Pending, the reminders sent, and the buttons Remind, Copy link and Remove. Copy link is there only for a person who has not completed, only for whoever may manage participants, and only while the assessment is in progress; otherwise it is off with "Personal links work only while the assessment is in progress." The personal link goes only into the message that is delivered to the person: the stored notification, which the tab Notifications shows, carries "[personal link, sent only to the participant]" in its place. Remove takes back an invitation of a person who has not responded, while the assessment is in progress; a person who has responded stays a participant.

A pending person is marked "Reminder due" when the reminder time of the settings (7 days by default) has passed since the invitation or the last reminder. The mark is a hint: OneView sends nothing by itself.

![Participants and responses of an assessment in progress](../examples/screenshots/v25/12-agile-tab-participants-in-progress.png)

### The 70% rule and the minimum of three responses

The report of an assessment can be requested only when enough of the invited people have responded, and when enough people have responded at all. The threshold is a setting (70% by default) and is copied into an assessment when it starts, so a later change of the setting does not move it. The minimum of three responses is fixed in OneView (`MaturityAssessment.MINIMUM_RESPONSES`), is not a setting and is pending confirmation by the Agile COE ([Open decisions](#open-decisions)).

- Participation rate = completed responses / invited people. The threshold is reached when at least one person is invited and the rate is at or above the threshold.
- Below the threshold, Request report is off and the page says exactly: "At least 70% participation is required to request a report." (with the threshold of the assessment), and how many more responses are needed. The API refuses the request with the same sentence (409).
- With the threshold reached by fewer than three responses, for example two of two invited people, Request report stays off and the page says exactly: "At least 3 responses are required to request a report, so that no single person's answers can be read." The API refuses the request with the same sentence (409). The tab Overview lists the minimum among the assessment rules, marked "pending confirmation".
- With both met, Request report is on, and the status of the product is Ready for review. Taking back a pending invitation stays possible at any time while the assessment is in progress; the minimum protects the result, not the list of people.
- The API answers `minimumResponses` next to the threshold (`thresholdPercent` of an assessment, `participationThreshold` of the settings), so the pages never assume the number.

![Request report stays off below 70% participation](../examples/screenshots/v25/13-agile-request-report-disabled.png)

### The questionnaire

Each participant answers through the personal link. The page has no bar above it and needs no menu; `/agile/questionnaire` without a link lists the open invitations of the person and asks which product to answer for when there are several. The pages are:

1. Introduction: that the questionnaire is anonymous, the estimated time (1.5 minutes a question, about 60 minutes for the 38 questions of the starting set), the response deadline, when to choose "I don't know", and that the answers are kept in this browser tab.
2. About you: the roles of the respondent (at least one), the organization (optional), three agreements answered Yes, No or Not sure (whether they want the results of the team, the results of the organization, and to share details), a contact (optional, given on purpose), the satisfaction from 1 to 5 and the support the team needs.
3. One page for each category: its description, then every question with its help, its five levels and "I don't know", and an optional comment for the category.
4. Submit: a summary per category, the confirmation text and Submit answers. A thank-you page follows.

The navigation lists the pages with "n of m answered" and a progress bar "Answers given". Next is refused on a page with an unanswered required question: the page marks the missing answers, says "Please answer all required questions (N missing)." and moves to the first. Previous is always possible. The answers are kept in the browser tab (`sessionStorage`) while the person works, so moving between pages or reloading loses nothing; closing the tab discards them, and a successful submit removes them. When OneView refuses the submit (400 or 409), the page says why and offers "Reload the questionnaire"; the answers stay in the tab. A link whose questionnaire was submitted says so, as does a link of an assessment that no longer takes responses (409 "This assessment no longer takes responses."), and an unknown link says "This questionnaire link is not known. Open the personal link of your invitation or ask for a new one."

The five levels of every question are 0 Non-existent, 1 Just started, 2 Defined, 3 Maturing and 4 Seasoned; "I don't know" is counted separately and not as a level. The tab Questionnaire of a product shows the questions as its department sees them, with "Open my questionnaire" for a person who is invited.

![The questionnaire as a participant sees it: the introduction](../examples/screenshots/v25/14-q-introduction.png)

![The questionnaire as a participant sees it: a category page](../examples/screenshots/v25/15-q-category-page-answered.png)

![The questionnaire as a participant sees it: the thank-you page](../examples/screenshots/v25/16-q-confirmation.png)

### Anonymity

Answers are never linked to a person, and the database makes that impossible rather than merely hidden:

- A response (`AGL_RESPONSE`) has a random id and holds no participant, no e-mail and no time. Its answers and comments hang on that response only.
- A participant (`AGL_PARTICIPANT`) keeps only whether and on which day the person completed (`COMPLETED_ON`), and the number of reminders.
- Submitting writes no entry in the Action history and no log line that names the person; the request log keeps the route pattern, never the token.
- The pages show counts and averages only. Results, scores, the draft analysis and the three drafts exist only once the report is requested, which closes the questionnaire. While the assessment is in progress nobody sees them, whatever the participation, and the tab Maturity results says: "Results are shown once the report is requested. Requesting the report closes the questionnaire, so nobody can work out one person's answers from changes in the results." Live results next to the list of who completed would otherwise let a reader work out the answers of one person from the change between two looks.
- A report needs at least three responses ([The 70% rule and the minimum of three responses](#the-70-rule-and-the-minimum-of-three-responses)), so that no result stands for one or two people.
- The overall score, the satisfaction and their levels of an assessment are shown only to who may view results of the product; everybody else reads "Not available to you".
- Free text of respondents (the comments of the categories and the support texts) is answered by the API and written into the drafts only for who may review the assessment (agile coach, administrator). A draft downloaded by anyone else has no sheet "All comments" and no answer texts in "Areas pointed by team". The report request goes to the agile coaches and holds them. Comments are listed per category, sorted by their text (case ignored), never one respondent after the other.
- A stored notification never holds a personal link ([Notifications](#notifications)).

A respondent who writes a name or a contact in the optional contact field gives it on purpose; it is kept with the answers and shown nowhere: not on the pages, not in the answers of the API and not in the drafts.

The guarantee is about the data model, the API and the documents. A response and the completion of its participant are saved in one transaction, so that no answer is lost and no link is used twice; a database administrator who reads commit times or the redo log of the database can therefore relate the two, and is outside this guarantee.

### Wording of a department

An administrator can give a department its own wording of a question: its title, its help and any of its five level texts; a text left empty keeps the common text. The question keeps its id and its code, so the answers of every department count for the same question and the results stay comparable across departments and assessments. The same holds when a question is reworded, moved or made inactive.

### Maturity results

The tab Maturity results is open once the report is requested (Report requested, Under review, Completed); before that it shows the sentence of [Anonymity](#anonymity), also for a cancelled assessment. It is marked Preliminary until the assessment is completed: "Preliminary: the report is not final until an agile coach uploads it; the figures come from the responses collected when the report was requested." The API answers 409 with the sentence of [Anonymity](#anonymity) for results and drafts asked for earlier.

| What | Rule |
|------|------|
| Question average | Mean of its answers from 0 to 4; "I don't know" is left out. Level: below 0.6 Non-existent, below 1.6 Just started, below 2.6 Defined, below 3.6 Maturing, else Seasoned. |
| Category average | Mean of the averages of its questions. Level: below 0.8 Non-existent, below 1.8 Just started, below 2.8 Defined, below 3.8 Maturing, else Seasoned. |
| Overall maturity | Mean of the category averages, with the levels of a category. |
| "I don't know" | Share of the answers to a question that were "I don't know"; the tab marks a share of 25% or more, and states the total, for example "160 answers of 798 were "I don't know" (20.1%)." |
| Satisfaction | Mean of the answers from 1 to 5, with their distribution. |
| Support topics | The support needs grouped by keywords into topics, with their share. |

The results come from the snapshot taken when the report was requested: they list the categories of that moment, also one made inactive since, and score the questions that were answered then. A question moved to another category after the snapshot is shown under its current category. The tab shows the radar of the six categories (with the previous assessment as a second line), the average and level of every category, the questions by category with the count of each answer, the number of questions at each maturity level, the "I don't know" statistics, the satisfaction, the support topics and, for the reviewer, the comments and support requests. Previous against current: when the product has an earlier assessment whose report was requested, the tab names it ("Previous assessment, completed on ...") and shows the change of every category, for example "+0.25".

When the report is requested OneView stores the results (the number of responses, the overall and satisfaction scores, the average and the "I don't know" share of every category) unrounded, with six decimals; the levels come from these unrounded values (taken to the six stored decimals, so that a mean of several products such as (0.01 + 3.59) / 2 counts as 1.80, Defined, and not as a value just below it), and only the pages, the API answers and the drafts round to two decimals. The dashboards, the tab and the comparison with the previous assessment read these stored results. While the questionnaire is open and a response is saved, the report request waits for it (and the other way round), so a response is either in the snapshot or refused with "This assessment no longer takes responses.". Inviting people, taking back an invitation and sending reminders wait the same way, so none of them changes an assessment whose report is being requested. When the database gives up waiting, the action answers 409 "Someone else is changing the same record right now. Try again in a moment." and changes nothing. The six categories of the starting set are Value Delivery, Adaptability & Responsiveness to Change, Team Empowerment, Organizational & Leadership Support, Technical Excellence and Continuous Improvements, with 38 questions; their names are provisional and an administrator changes them ([Questionnaire](#questionnaire)).

![Maturity results of a completed assessment](../examples/screenshots/v25/17-agile-tab-results-shown.png)

### Report request and the three drafts

Request report opens a dialog with To (the coach e-mail of the team, else the coach e-mail of the settings), Cc (the assessment owner; several addresses separated by `;` or a comma, at most 2000 characters once joined), Subject, Note for the agile coaches, the participation ("6 of 8 invited people responded (75%).") and the names of the three drafts that will be generated. It shows no results and no analysis: "The draft summary and the other attachments are generated when the report is requested: requesting it closes the questionnaire and keeps the results as they are then." Sending it closes the questionnaire, stores the results, generates the three drafts and records a report request notification with the three files attached. While the report is requested or under review, "Send the request again" sends the same package again, without storing the results again, and offers the drafts as downloads; the drafts of every request and every download are built alike, from the stored results and the categories of the snapshot, also one made inactive since.

| Draft | File | What it holds |
|-------|------|---------------|
| Processed data (Excel) | `Agile maturity self-assessment - <team> team.xlsx` | The sheets Matrix (with formulas), Dictionary, Areas pointed by team, All comments, Participation (invited, responded, rate, required participation, dates) and, when the team links metrics, Metrics implementation. Aggregated data only: no row per respondent, comments and support needs as sorted anonymous lists. The sheet All comments and the answer texts of Areas pointed by team are only in the copy for who may review the assessment and in the report request. |
| Summary brief draft (Word) | `<team> summary brief - DRAFT.docx` | The draft line, the overview, satisfaction, strengths, low hanging fruits, highest needs, the metrics of the team, a table of the categories and room for the observations of the coach. |
| Report draft (PowerPoint) | `Agile maturity report - <team> - DRAFT.pptx` | Key findings, the research method, an executive summary with the radar chart, the challenges, the recommendations, the requests to the leadership, the metrics (when there are any) and two appendix slides. |

The drafts carry "DRAFT - generated automatically, needs coach review"; they are a starting point for the agile coaches, not the final report. Their texts follow the preliminary analysis of the former Excel evaluation. The tab Reports offers the same three downloads, to who may request the report, review the assessment or view reports, once the report is requested; before that it says "The drafts are generated when the report is requested, from the responses kept then."

![Requesting the report](../examples/screenshots/v25/18-story-request-report-dialog.png)

### Review, final report and validity

On the tab Reports an agile coach clicks Start review to become the reviewer (Under review), then Upload final report: a PDF, PPTX, DOCX or XLSX file of at most 20 MB, with an optional note of at most 2000 characters. OneView checks that the content matches the type. The first upload completes the assessment: it sets the completion date and Valid until = today plus the validity of the settings (six months by default), and records a notification to the assessment owner. An upload is also possible straight after the report request. A later upload adds a version; the tab lists the versions, newest first, with View (PDF) and Download.

Next assessment due is the Valid until of the newest completed assessment. When that day has passed, the product shows Overdue until a new assessment is requested. Who may view reports reads them on the tab Reports and on the dashboards; the frequency of six months is provisional and marked "pending confirmation" until the Agile COE confirms it.

![Uploading the final report](../examples/screenshots/v25/19-story-upload-dialog.png)

![The final report of a completed assessment](../examples/screenshots/v25/20-agile-tab-reports-final.png)

### Notifications

OneView prepares every message of an assessment as a notification and keeps it:

| Kind | Sent to |
|------|---------|
| Assessment request | The system owners of the product (none is recorded when the product has none). |
| Invitation, Reminder | The invited person. The message delivered to the person carries the personal link; the stored text carries "[personal link, sent only to the participant]" instead. |
| Threshold reached | The assessment owner. |
| Report request | The agile coaches (To and Cc of the dialog), with the three drafts. |
| Final report uploaded | The assessment owner. |
| Delivery test | The recipient of the test in the settings. |

An action records its notifications inside its own transaction, as Recorded with the detail "Recorded, not sent yet: it is delivered once the action that records it is saved." Delivery through the flow starts only after the action is saved, outside its transaction; the result of each notification is then stored on its own. A failed or slow delivery therefore never undoes an action, never makes it fail and never holds a database connection. The flow never receives a message about a change that was not saved.

Each notification ends with a delivery state: Recorded, not sent ("Recorded, not sent: no delivery address is configured for Agile COE."), Sent (the flow accepted it) or Failed (the flow refused it or could not be reached, with the reason, for example "Not sent: the delivery address answered HTTP 500."). The page never says a message was sent unless the flow accepted it. The answer of the action carries `delivery` (`sent`, `recorded`, `failed` and the `detail` of the first failure), and its entry in the Action history ends with what happened, for example "; 1 notification sent", "; 2 notifications: 1 sent; 1 not delivered: <reason>" or "; 1 notification recorded, not sent because no delivery address is configured". Reminders read "Sent N reminders ..." only when every reminder was sent, and "Recorded N reminders ... (<what happened>)" otherwise. The messages on the page say "... recorded. The Notifications tab shows whether they were sent." to who may open that tab.

A notification stays Recorded with the detail "not sent yet" when the process stops between saving the action and delivering, or when its result cannot be stored (the database is down right after the action); in the second case the action is listed in the Action history as failed although its change was saved. There is no retry job. Each delivery waits at most 5 seconds for the connection and 10 seconds for the answer, and the notifications of one action are delivered one after the other for at most 10 seconds in all: a notification whose turn comes later is not tried and stays Recorded with "Recorded, not sent: the notifications of this action took longer than 10 seconds to deliver, so this one was not tried. Send it again once the flow answers quickly.", and the answer and the Action history count it as "recorded, not sent because the delivery took longer than 10 seconds". So an action answers within about 25 seconds, before the route of OpenShift gives up after 30 seconds, even when the flow is slow. The tab Notifications of a product lists its newest 200 notifications with kind, recipient, subject, text, attachments and delivery, for whoever may manage participants or review; the attachments download the current drafts of the assessment. A recorded or failed notification is not sent again by itself: send a reminder or the report request again once delivery works.

Delivery goes through a Power Automate flow. `ONEVIEW_AGILE_DELIVERY_URL` holds the HTTP address of the flow; OneView posts one JSON message per notification to it (`action`, `kind`, `to`, `cc`, `subject`, `text` and `attachments` with the files in base64) and counts an answer 2xx within 10 seconds as sent. The address contains the signature of the flow (`sig=...`), a secret: it is never stored in the database, never shown and never written to the log, and in OpenShift it comes from the optional Secret `oneview-agile`. Without it, notifications are recorded only, and Admin, Agile COE, Settings says "Notifications are recorded only. Nobody receives them until the address of the flow is configured (ONEVIEW_AGILE_DELIVERY_URL)." See [Settings of QM Metrics and Agile COE](#settings-of-qm-metrics-and-agile-coe).

![The notifications of an assessment](../examples/screenshots/v25/21-agile-tab-notifications.png)

### Metrics of a team

The tab Metrics records which agile metrics a team uses. The catalogue is the Metrics Catalogue v3 of the Agile Community Working Groups (33 metrics), grouped by perspective (Flow & Speed, Predictability, Quality & Stability, Value & Customer, Team Efficacy, Learning & Improvement), by maturity category or by family; "The perspectives are a proposal." Tiles show how many metrics of a group are implemented or planned, and a click filters the catalogue below; search and a status filter narrow it further. The table Metrics in use lists the metrics of the product with their status, evidence, current value and trend.

A metric opens a side panel with the tabs Implementation and Catalogue description:

- Status: Not implemented, Planned / in progress or Implemented. Implemented fills Implemented since with today when it is empty; adding evidence to a metric that is not implemented sets it to Planned / in progress.
- Owner (200 characters), Implemented since, Notes (4000), Unit (50), Target and Better when (lower or higher).
- Evidence: up to 50 links (`http://` or `https://`, at most 2000 characters) with a label. A link is previewed in the panel only from a known host: Power BI from `powerbi.com`, Grafana from a host of `bbh.com` whose name has a label that starts with `grafana` (for example `grafana.bbh.com` or `grafana-prod.bbh.com`), Excel, Word and PowerPoint files from `sharepoint.com`; the frame of a preview is sandboxed, and the person must be signed in there. Every other address (for example a OneDrive link, a Grafana host with another name or a Grafana host outside `bbh.com`) is shown as a link only, "Open in a new tab".
- Measurements: a value for a day, entered by hand. "Measurements are saved at once. A measurement on a day that already has one replaces it." The panel shows the current value, its change, a chart with the target and the last eight measurements, each with Delete.

Save changes saves everything but the measurements; when someone else changed the metric first, nothing is saved and the panel shows their version. Values are entered by hand: OneView fetches nothing from Jira, SonarQube, Grafana or other tools. The metrics in use go into the report request and the three drafts.

![Metrics of a team](../examples/screenshots/v25/22-agile-tab-metrics.png)

### Roles, permissions and View as

OneView has no sign-in yet: everyone who opens it acts as the default administrator. Agile COE nevertheless knows who may do what, so that the rules can be agreed and tried before BBH single sign-on comes:

- An administrator gives people roles in Admin, Agile COE, Roles and permissions. A role holds everywhere, or for one pillar, one department or one product. A person invited to an assessment of a product is a team member of that product.
- What a role allows is the matrix below, the default of OneView. It is provisional, and the page says "Provisional: the permissions of the roles are pending confirmation by the Agile COE." The administrator changes any cell; the Administrator role always has every permission.
- View as: a bar on the pages of Agile COE, shown only to the administrator, says "OneView has no sign-in yet. Choose a person to see Agile COE with their roles." and lists the people who have a role. Choosing one shows Agile COE exactly as that person would see it: their levels, their actions, their reasons, their 403 answers. The choice holds for the browser tab; "Administrator (yourself)" in the list, or Back to administrator, ends it. It is a preview for the administrator, not a sign-in, and changes nothing: actions taken while viewing as someone are recorded under the administrator.

| Permission | Executive / Pillar manager | Department head | System owner | Team owner | Team member | Agile coach |
|------------|----------------------------|-----------------|--------------|------------|-------------|-------------|
| View executive dashboard | yes | | | | | yes |
| View department dashboard | yes | yes | | | | yes |
| View product | yes | yes | yes | yes | yes | yes |
| View results | yes | yes | yes | yes | | yes |
| View reports | yes | yes | yes | | | yes |
| Request assessment | yes | yes | yes | | | yes |
| Start assessment | | | yes | | | |
| Manage participants | | | yes | | | |
| Send reminders | | | yes | yes | | yes |
| Request report | | | yes | | | |
| Review assessment | | | | | | yes |
| Manage metrics | | | yes | yes | | yes |
| Configure Agile COE | | | | | | |

A permission counts where the role holds: a department head of Custody may request assessments of the products of Custody only. Level 1 needs View executive dashboard and shows only the departments the role covers; a department needs View department dashboard (or View executive dashboard) for it; Configure Agile COE counts only from a role that holds everywhere. A missing permission is answered with 403 and a sentence such as "You need the permission Request report for Payments Hub." The sentence names the product only to who may view it; anybody else reads "You do not have access to this product. You need the permission View product." or "You do not have access to this department. You need the permission View department dashboard.", so a refusal never reveals a product or department the person may not see. The page shows the places the person may open instead: a department only for a role that may open department dashboards, otherwise the products of that department ("Product <name>").

What a person may not view is left out of the open answers too: the card of the Main Landing Page (`/api/agile/summary`) counts only the products the person may view, shows an average maturity only of the products whose results the person may view (a team member sees none), and is refused (403) for a product or department outside them, and the list of teams (`/api/agile/applications`) leaves the status, the agile coach and the coach e-mail empty for a product the person may neither view nor configure.

![Viewing Agile COE as another person: the View as bar](../examples/screenshots/v25/23-viewas-bar.png)

![Viewing Agile COE as another person: a refused product](../examples/screenshots/v25/24-viewas-team-member-refused.png)

### Administration of Agile COE

Admin, Agile COE has five tabs: Teams (`/admin/agile/teams`, with the bar), Departments, Questionnaire, Roles and permissions and Settings. `/admin/agile` opens Teams. Every change needs Configure Agile COE; a page opened without it is read-only or says why. When the roles of the person cannot be loaded, Teams and Questionnaire say "Your roles in Agile COE could not be loaded." with Try again and change nothing until they are known. A change refused because someone else saved first (409) keeps the dialog open with the reason.

#### Teams

The table lists the products of the business service or the product chosen in the bar: Product, Team, Way of working, Agile coach (with the coach e-mail under the name), Apollo ID, Pillar (of its department), Status (of its assessment) and Takes part. Set up or Edit opens the team:

| Field | Meaning |
|-------|---------|
| Takes part in Agile COE | A product that takes part can be assessed and is counted in the dashboards. |
| Team | The name of the team; the questionnaire and the reports carry it. At most 200 characters. |
| Apollo ID | The same Apollo ID as in QM Metrics and DevSecOps ([The Apollo ID](#the-apollo-id)); it is saved first, as in QM Metrics. |
| Way of working | Scrum, Kanban, SAFe, Other or Not set. |
| Agile coach | The agile coach of the team. At most 200 characters. |
| Coach e-mail | The address the report request goes to; empty uses the coach e-mail of the settings. |

![Admin, Agile COE, Teams](../examples/screenshots/v25/25-admin-agile-teams.png)

#### Departments

The table lists every department with its pillar and the number of its products. A pillar is free text of at most 200 characters; the six pillars of BBH and the pillars in use are offered. An empty field removes it. The filter Pillar of Level 1 and the roles for a pillar compare it exactly as written.

![Admin, Agile COE, Departments](../examples/screenshots/v25/26-admin-agile-departments.png)

#### Questionnaire

The categories in their order, each with its code, Active or Inactive, its questions and the buttons Add question, Edit and Delete; every question with its code, short title, Team controlled, Active, the number of department wordings and the buttons Edit, Department wording and Delete.

- A category has a code (at most 20 characters, letters, digits, `.`, `_`, `-`, unique), a name (200), a description (2000), a position and Active.
- A question has its category, a code (unique over all questions), a title (500), a short title (200, used in the analysis), help (1000), the texts of its five levels (1000 each, all required), a recommendation (1000), Team controlled (whether the team can change it alone; the analysis uses it), a position and Active.
- A question that has answers, also "I don't know", cannot be deleted: "The question has answers; make it inactive instead." A category with questions or with results cannot be deleted either. An inactive question or category leaves the questionnaire and the results, and its answers stay stored.
- Department wording: choose a department and give the title, the help and the level texts it reads differently; "Remove the wording" goes back to the common text.

A change applies at once to every questionnaire opened afterwards, also of an assessment in progress; the results stored when a report was requested stay as they are, and a category made inactive after that still shows in them.

![Admin, Agile COE, Questionnaire](../examples/screenshots/v25/27-admin-agile-questionnaire.png)

#### Roles and permissions

The table Person, Role, Scope lists the roles given, with Edit and Remove; Add a role asks for the e-mail, the role and the scope (Everywhere, Pillar, Department or Product). The same person, role and scope cannot be given twice. Below it the matrix of the 13 permissions and the seven roles: a cell that differs from the default is marked, the list "Entries that differ from the default" names them with "Back to the default", and "Save permissions" saves the changed cells. OneView stores only what differs from the default.

![The provisional permission matrix](../examples/screenshots/v25/28-admin-agile-roles-and-permissions.png)

#### Settings

| Setting | Meaning | Default |
|---------|---------|---------|
| Participation threshold (%) | The share of the invited people who must respond before the report can be requested; copied into an assessment when it starts. 1 to 100. | 70 |
| Validity in months | How long a completed assessment stays valid before the next one is due. 1 to 60. Marked "pending confirmation": the requirements name both a yearly and a twice-yearly assessment. | 6 |
| Reminder due after (days) | When a pending participant is marked "Reminder due". 1 to 90. | 7 |
| Response time (days) | The response deadline that Start assessment proposes. 1 to 180. | 14 |
| Coach e-mail | The address of the agile coaches for report requests of teams without a coach e-mail. | `agilecoreteam@bbh.com` |
| Portal address | The address of OneView that the personal links start with, for example `https://oneview.apps.bbh.com`. | empty |
| Invitation text | The text of an invitation, which Start assessment proposes. At most 4000 characters; empty means the default text. | the text of the Agile Core Team |

The card Delivery of notifications shows "Recorded only" or "Sent through the flow". "Send a test notification" records a delivery test for the address in Recipient of the test and hands it to the delivery, as an invitation would be; the answer says whether it was sent, only recorded or refused, with the reason. The test is in the Action history, not in the notifications of a product.

![Delivery of notifications](../examples/screenshots/v25/29-admin-agile-settings-test-notification.png)

### What replaced the assessments of agile coaches

Before this version an agile coach recorded the level of a team in five dimensions in Admin, Teams and assessments. That model, its pages and its endpoints (`GET /api/agile/model` in its former form, `POST /api/agile/applications/{productId}/assessments`, `GET` and `DELETE /api/agile/assessments/{id}`) are gone. The assessments recorded with it are not converted: the tables `AGL_ASSESSMENT` and `AGL_ASSESSMENT_LEVEL` stay in the database unchanged and unused, and their Action history entries stay. The teams themselves (`AGL_APPLICATION`) are kept and are the teams of Agile COE.

### REST API of Agile COE

Every endpoint is under `/api/agile`. The header `X-OneView-View-As: <e-mail>` answers as that person would see it ([View as](#roles-permissions-and-view-as)). A missing permission is 403 with the reason in `detail`; changes of a stored row send the `version` read, and a stale one is 409.

| Request | Permission | What it does |
|---------|------------|--------------|
| `GET /access` | none | The effective person, their roles (each with `departmentDashboard`: whether the role may open department dashboards), whether they are an administrator, may open Level 1 or configure, and for the administrator the people of View as. |
| `GET /model` | none | Levels, categories with their questions, respondent roles, agreements, pillars, ways of working, statuses, roles and permissions with their labels. |
| `GET /dashboard?pillar=&period=&status=` | View executive dashboard | Level 1. `period` is `LATEST` or a half-year such as `2026-H2`; `status` one of the eight statuses. Also `maturityDistribution` (`[{level, label, products}]` for the levels 0 to 4) and `sample`. |
| `GET /dashboard/departments/{departmentId}?period=&status=` | View department dashboard | Level 2, with `sample` and, for every product, `open` (an open assessment exists). |
| `GET /summary?departmentId=&productId=` | View product, for the products counted | The card of the Main Landing Page, over the products the person may view, with `sample`. 403 for a product the person may not view or a department without one; 404 for an unknown department. |
| `GET /products/{productId}` | View product | Level 3: the product (with `sample`), its status, current assessment, history, next assessment due, settings (with `minimumResponses`), the person's own invitation and permissions. Scores of an assessment are `null` without View results or before the report is requested. |
| `POST /products/{productId}/assessments` | Request assessment | Requests an assessment, `{"note": ...}`; 201, the assessment with `delivery`. |
| `POST /products/{productId}/assessments/start` | Start assessment | `{"dueOn", "ownerEmail", "invitationText", "participants": [{"email", "name"}]}`; 200, or 201 when it created the assessment; the assessment with `delivery`. |
| `POST /assessments/{id}/cancel` | Start assessment (Request assessment too while only requested) | `{"version"}`. |
| `GET`, `POST /assessments/{id}/participants`; `DELETE /assessments/{id}/participants/{participantId}` | View product; Manage participants | The participants (empty without Manage participants or View results; `link` only for who manages them and only while the assessment is in progress); invites `{"participants", "message"}` and answers `added`, `alreadyInvited`, `participants` and `delivery`; takes an invitation back, 204. |
| `POST /assessments/{id}/reminders` | Send reminders | `{"participantIds": null}` reminds everybody pending; answers `reminded` and `delivery`. |
| `GET /assessments/{id}/results` | View results | The maturity results with `uncertainPercent` and `uncertain` on every category and question; `comments` and `supportTexts` only with Review assessment. 409 until the report is requested. |
| `GET /assessments/{id}/report-request/preview`, `POST /assessments/{id}/report-request` | Request report | The preview answers `recipient`, `copyTo`, `subject`, `invited`, `responded`, `participationRate` and the `documents` that will be generated, no results; the POST sends the request `{"recipient", "copyTo", "subject", "note", "version"}` and answers the assessment with `delivery`. 409 below the threshold or below three responses; 400 when `copyTo` joined with "; " is longer than 2000 characters. |
| `GET /assessments/{id}/documents/{kind}` | Request report, Review assessment or View reports | The draft `xlsx`, `docx` or `pptx` as a download, free texts only with Review assessment. 409 until the report is requested. |
| `POST /assessments/{id}/review` | Review assessment | `{"version"}`: Under review. |
| `POST /assessments/{id}/reports`, `GET /assessments/{id}/reports`, `GET /reports/{reportId}/content` | Review assessment; View reports | Uploads a final report (multipart `file`, optional `note`; 201); lists the reports; downloads one. |
| `GET /products/{productId}/notifications` | Manage participants or Review assessment | The newest 200 notifications of the product. |
| `GET /products/{productId}/questionnaire` | View product | The questionnaire as the department of the product reads it. |
| `GET /questionnaires/mine`, `GET /questionnaires/{token}`, `POST /questionnaires/{token}/responses` | the link | The open invitations of the person; one questionnaire (404 for an unknown link); submits the answers, 201. |
| `GET /metrics/catalogue` | none | The metrics catalogue. |
| `GET /products/{productId}/metrics` | View product | The metrics the product uses. |
| `PUT /products/{productId}/metrics/{metricCode}`; `PUT`, `DELETE /products/{productId}/metrics/{metricCode}/measurements/{date}` | Manage metrics | Saves a metric; records or removes the value of a day. |
| `GET`, `PUT /settings`; `POST /settings/delivery-test` | Configure Agile COE | The settings (with `minimumResponses`, not changeable); sends a test notification `{"recipient"}`, recorded first and delivered after it is saved, and answers `delivery` and `detail`. |
| `GET /departments`, `PUT /departments/{departmentId}` | Configure Agile COE | The pillars of the departments. |
| `GET /applications`, `GET /applications/{productId}`; `PUT /applications/{productId}` | none; Configure Agile COE | The teams (`status`, `coach` and `coachEmail` are `null` for a product the person may neither view nor configure); sets up or changes a team `{"enabled", "teamName", "framework", "coach", "coachEmail", "version"}`. |
| `POST /categories`, `PUT`, `DELETE /categories/{id}`; `POST /questions`, `PUT`, `DELETE /questions/{id}`; `GET /questions/{id}/variants`, `PUT`, `DELETE /questions/{id}/variants/{departmentId}` | Configure Agile COE | The questionnaire and the wordings of the departments. |
| `GET /roles`; `POST /roles/assignments`, `PUT`, `DELETE /roles/assignments/{id}`; `PUT /roles/matrix` | Configure Agile COE | The roles given and the matrix; the PUT of the matrix sends only the changed cells. |

The Apollo ID of a product is set with `PUT /api/products/{productId}/apollo-id`, shared with QM Metrics ([REST API of QM Metrics](#rest-api-of-qm-metrics)).

### Open decisions

These rules are provisional. OneView works with them today, marks them on the pages where a person meets them, and waits for the Agile COE to confirm or change them (item O.2 of `TODO.md`):

| Open decision | What OneView does until it is decided | Where it can be changed |
|---------------|----------------------------------------|-------------------------|
| Assessment frequency: the requirements name both a yearly and a twice-yearly assessment | A completed assessment is valid for six months; the tab Overview and Admin, Agile COE, Settings mark it "pending confirmation". | The setting Validity in months; the mark itself is fixed in the code (`AgileSettings.validityConfirmed`) and is removed once the policy is confirmed. |
| Minimum of responses for a report | Three responses, next to the participation threshold; the tab Overview marks it "pending confirmation". | Fixed in the code (`MaturityAssessment.MINIMUM_RESPONSES`); not a setting. |
| Participation threshold | 70%, as the requirements say. | The setting Participation threshold. |
| Permissions of the roles | The default matrix of [Roles, permissions and View as](#roles-permissions-and-view-as); Admin, Agile COE, Roles and permissions says "Provisional: the permissions of the roles are pending confirmation by the Agile COE." A dashboard permission includes the average maturity of what the dashboard covers, also for a role without View results; the default matrix gives View results to every role that has a dashboard. | The matrix in Admin, Agile COE, Roles and permissions. |
| The six maturity categories and their 38 questions | The starting set taken from the former questionnaire; the names of the categories are provisional labels. | Admin, Agile COE, Questionnaire. |
| Perspectives of the metrics catalogue | The six perspectives of the tab Metrics, marked "The perspectives are a proposal." | Only in the code (`backend/src/main/resources/agile/metrics-catalogue.json`). |
| Maturity levels, the "I don't know" mark and the analysis of the drafts | The limits of the former Excel evaluation (questions from 0.6, 1.6, 2.6, 3.6; categories from 0.8, 1.8, 2.8, 3.8), a question with 25% or more "I don't know" is marked, and the texts of the drafts follow the former preliminary analysis. | Only in the code (`MaturityScale`, `MaturityAnalysis`). |
| Order of the free texts | Comments and support texts are sorted by their text, so the order tells nothing about who wrote them. | Only in the code (`MaturityScore`). |
| Delivery of notifications | No Power Automate flow exists yet: every notification is recorded and not sent, and reminders go out only when a person sends them (item O.7 of `TODO.md`). | The Secret `oneview-agile` with `ONEVIEW_AGILE_DELIVERY_URL`, see [Settings of QM Metrics and Agile COE](#settings-of-qm-metrics-and-agile-coe). |
| The former assessments of agile coaches | The tables `AGL_ASSESSMENT` and `AGL_ASSESSMENT_LEVEL` are kept unused until their removal is confirmed (item O.8 of `TODO.md`). | A later changeset. |

Who may do what is decided by the matrix, but who a person is is not: OneView has no sign-in, and View as stands in for it until BBH single sign-on exists (item O.6 of `TODO.md`). That decision does not belong to the Agile COE; it is listed here because the roles take effect only with it. Action history is the log of the whole portal and is not limited by the roles of Agile COE: it names the actions of every product. Today every user is the local administrator; with sign-in its rows of Agile COE need the same scope as the pages.

## 22. Field reference: from the portal to devsecops_config.yaml

This chapter lists every field that writes to `devsecops_config.yaml`. The column "Key" shows the key in the code chip of the field. Service keys sit under `projects.<service>`. A chip that shows only the last part of a key is listed with its full key. A field that is empty writes nothing, and a checkbox that is off writes nothing unless the table says otherwise.

### Product and pipeline

| Field | Key | Notes |
|-------|-----|-------|
| Product code | `pipeline.product` | |
| Service name | `pipeline.projectNames`, `projects.<service>` | |
| Jenkins agents (product and pipeline) | `pipeline.agentNames` | |
| Pipeline type | `pipeline.type`, `pipeline.entryPoint` | |
| Extended pipeline job (Security) | `jenkins.pipeline.extendedPipeline` | under the service |
| Security pipeline job (Extended) | `pipeline.securityPipeline` | |
| Steps a pipeline of its own design may leave out | `pipeline.optionalSteps` | only the steps of the pipeline type; read only by a Jenkinsfile built with `devSecOpsStepApi` |

### General

| Field | Key | Notes |
|-------|-----|-------|
| Service name | the name of the project under `projects` | letters, digits, '.', '-' and '_' |
| Description | none | shown in the portal only |

### Build

| Field | Key | Notes |
|-------|-----|-------|
| Build tool | `buildTool` | `gradle`, `maven`, `flutter`, `liquibase`, `dotnet` (C# / .NET), `msbuild` (C# / .NET Framework (MSBuild)), `sql`, `npm`, `pip`, `android` or `ios` |
| Artifact path | `build.buildPath` | |
| Set up the build tool automatically | `buildToolAutoSetup` | |
| JDK path | `javaPath` | |
| Source folder (Advanced) | `sourceDir` | the folder the AppScan static scan prepares; for a Liquibase service, the folder of its code |
| Build the frontend with Node.js first | `build.node.enabled` | written as `true` only; nothing under `build.node` is written while it is off |
| Folder with package.json | `build.node.dir` | |
| Commands | `build.node.commands` | |
| Scan the npm dependencies with Nexus IQ | `build.node.nexusIqScan` | written only as `false` |
| Node.js installation | `build.node.installationName` | |
| Node.js home on the agent (Advanced) | `build.node.nodePath` | |
| Node.js timeout (minutes) (Advanced) | `build.node.timeoutMin` | |
| npm registry (Advanced) | `build.node.registry` | |
| .npmrc credentials ID (Advanced) | `build.node.npmrcCredentialsId` | |
| Node.js environment variables (Advanced) | `build.node.env` | a map of `NAME: value` |
| .NET SDK (Advanced, C# / .NET and MSBuild) | `build.dotnet.dotnetPath` | the folder of `dotnet` on the agent, or the file; written only while it is set |
| MSBuild (Advanced, C# / .NET and MSBuild) | `build.dotnet.msbuildPath` | the folder of `MSBuild.exe` on the agent, or the file; written only while it is set |
| NuGet (Advanced, C# / .NET and MSBuild) | `build.dotnet.nugetPath` | the folder of `nuget.exe` on the agent, or the file; written only while it is set |
| VSTest (Advanced, C# / .NET and MSBuild) | `build.dotnet.vstestPath` | the folder of `vstest.console.exe` on the agent, or the file; written only while it is set |
| MSTest (Advanced, C# / .NET and MSBuild) | `build.dotnet.mstestPath` | the folder of `MSTest.exe` on the agent, or the file; written only while it is set |
| NUnit console (Advanced, C# / .NET and MSBuild) | `build.dotnet.nunitPath` | the folder of `nunit3-console.exe` on the agent, or the file; written only while it is set |
| xUnit console (Advanced, C# / .NET and MSBuild) | `build.dotnet.xunitPath` | the folder of `xunit.console.exe` on the agent, or the file; written only while it is set |
| OpenCover (Advanced, C# / .NET and MSBuild) | `build.dotnet.opencoverPath` | the folder of `OpenCover.Console.exe` on the agent, or the file; written only while it is set |
| dotCover (Advanced, C# / .NET and MSBuild) | `build.dotnet.dotcoverPath` | the folder of `dotCover.exe` on the agent, or the file; written only while it is set |
| SonarScanner for .NET Framework (Advanced, C# / .NET and MSBuild) | `build.dotnet.sonarScannerPath` | the folder of `SonarScanner.MSBuild.exe` on the agent, or the file; written only while it is set |
| Liquibase step after the build (Advanced) | `build.liquibase` | Gradle, Android, Maven, C# / .NET and MSBuild; the Liquibase fields of the next table, without a Maven home |

The Gradle, Maven, Liquibase or .NET command of the build has the command fields of the next table.

### Command fields

Six steps share the same command fields: the build, the unit tests, the SonarQube analysis, the compile of the AppScan static scan, and the upload and the download of the Nexus delivery of a service on virtual machines. The keys depend on the build tool. C# / .NET and MSBuild write the same .NET keys, which the library reads for both. The Liquibase rows also hold the [Liquibase steps](#a-liquibase-step-in-a-gradle-android-maven-or-net-service) that a Gradle, Android, Maven or .NET service runs after its build and its unit tests, and a Gradle, Android or Maven service after the AppScan compile; there the fields are named "Liquibase directory", "Liquibase flags", "Liquibase environment variables", "Liquibase step label" and "Return the Liquibase output to the pipeline". A Maven upload is `delivery.push.maven` once the Delivery lists its artifacts and `delivery.maven`, the single upload of `build.buildPath`, without them. A Gradle upload and download take only their flags and environment variables, because the library runs its own task with the Gradle wrapper of the service.

| Field | Build | Unit tests | SonarQube | AppScan compile | Nexus delivery upload | Nexus delivery download |
|-------|-------|------------|-----------|-----------------|-----------------------|-------------------------|
| Gradle tasks | `build.gradle.tasks` | `tests.unitTests.gradle.tasks` | `tools.sonar.gradle.tasks` | `asoc.gradle.tasks` | | |
| Maven goals | `build.maven.goals` | `tests.unitTests.maven.goals` | `tools.sonar.maven.goals` | `asoc.maven.goals` | `delivery.maven.goals`, `delivery.push.maven.goals` | `delivery.pull.maven.goals` |
| Liquibase commands | `build.liquibase.commands` | `tests.unitTests.liquibase.commands` | `tools.sonar.liquibase.commands` | `asoc.liquibase.commands` | | |
| .NET commands | `build.dotnet.commands` | `tests.unitTests.dotnet.commands` | `tools.sonar.dotnet.commands` | `asoc.dotnet.commands` | | |
| Directory (Gradle) | `build.gradle.dir` | `tests.unitTests.gradle.dir` | `tools.sonar.gradle.dir` | `asoc.gradle.dir` | | |
| Directory (Maven) | `build.maven.dir` | `tests.unitTests.maven.dir` | `tools.sonar.maven.dir` | `asoc.maven.dir` | `delivery.maven.dir`, `delivery.push.maven.dir` | `delivery.pull.maven.dir` |
| Directory (Liquibase) | `build.liquibase.dir` | `tests.unitTests.liquibase.dir` | `tools.sonar.liquibase.dir` | `asoc.liquibase.dir` | | |
| Directory (.NET) | `build.dotnet.dir` | `tests.unitTests.dotnet.dir` | `tools.sonar.dotnet.dir` | `asoc.dotnet.dir` | | |
| Maven home | `build.maven.mvnPath` | `tests.unitTests.maven.mvnPath` | `tools.sonar.maven.mvnPath` | `asoc.maven.mvnPath` | `delivery.maven.mvnPath`, `delivery.push.maven.mvnPath` | `delivery.pull.maven.mvnPath` |
| Flags (Gradle) | `build.gradle.flags` | `tests.unitTests.gradle.flags` | `tools.sonar.gradle.flags` | `asoc.gradle.flags` | `delivery.push.gradle.flags` | `delivery.pull.gradle.flags` |
| Flags (Maven) | `build.maven.flags` | `tests.unitTests.maven.flags` | `tools.sonar.maven.flags` | `asoc.maven.flags` | `delivery.maven.flags`, `delivery.push.maven.flags` | `delivery.pull.maven.flags` |
| Flags (Liquibase) | `build.liquibase.flags` | `tests.unitTests.liquibase.flags` | `tools.sonar.liquibase.flags` | `asoc.liquibase.flags` | | |
| Flags (.NET) | `build.dotnet.flags` | `tests.unitTests.dotnet.flags` | `tools.sonar.dotnet.flags` | `asoc.dotnet.flags` | | |
| Environment variables (Gradle) | `build.gradle.env` | `tests.unitTests.gradle.env` | `tools.sonar.gradle.env` | `asoc.gradle.env` | `delivery.push.gradle.env` | `delivery.pull.gradle.env` |
| Environment variables (Maven) | `build.maven.env` | `tests.unitTests.maven.env` | `tools.sonar.maven.env` | `asoc.maven.env` | `delivery.maven.env`, `delivery.push.maven.env` | `delivery.pull.maven.env` |
| Environment variables (Liquibase) | `build.liquibase.env` | `tests.unitTests.liquibase.env` | `tools.sonar.liquibase.env` | `asoc.liquibase.env` | | |
| Environment variables (.NET) | `build.dotnet.env` | `tests.unitTests.dotnet.env` | `tools.sonar.dotnet.env` | `asoc.dotnet.env` | | |
| Step label (Gradle) | `build.gradle.label` | `tests.unitTests.gradle.label` | `tools.sonar.gradle.label` | `asoc.gradle.label` | | |
| Step label (Maven) | `build.maven.label` | `tests.unitTests.maven.label` | `tools.sonar.maven.label` | `asoc.maven.label` | `delivery.maven.label`, `delivery.push.maven.label` | `delivery.pull.maven.label` |
| Step label (Liquibase) | `build.liquibase.label` | `tests.unitTests.liquibase.label` | `tools.sonar.liquibase.label` | `asoc.liquibase.label` | | |
| Step label (.NET) | `build.dotnet.label` | `tests.unitTests.dotnet.label` | `tools.sonar.dotnet.label` | `asoc.dotnet.label` | | |
| Return the output to the pipeline (Gradle) | `build.gradle.returnStdout` | `tests.unitTests.gradle.returnStdout` | `tools.sonar.gradle.returnStdout` | `asoc.gradle.returnStdout` | | |
| Return the output to the pipeline (Maven) | `build.maven.returnStdout` | `tests.unitTests.maven.returnStdout` | `tools.sonar.maven.returnStdout` | `asoc.maven.returnStdout` | `delivery.maven.returnStdout`, `delivery.push.maven.returnStdout` | `delivery.pull.maven.returnStdout` |
| Return the output to the pipeline (Liquibase) | `build.liquibase.returnStdout` | `tests.unitTests.liquibase.returnStdout` | `tools.sonar.liquibase.returnStdout` | `asoc.liquibase.returnStdout` | | |
| Return the output to the pipeline (.NET) | `build.dotnet.returnStdout` | `tests.unitTests.dotnet.returnStdout` | `tools.sonar.dotnet.returnStdout` | `asoc.dotnet.returnStdout` | | |

For a service with database changes, the Directory of the SonarQube command, `tools.sonar.liquibase.dir`, must be `.` or a relative path inside the repository that holds the package folder and, while the utPLSQL tests run, the Folder of the test packages; see [When a service with database changes stops](#when-a-service-with-database-changes-stops).

For C# / .NET and MSBuild, the library adds the .NET Flags only to the commands it runs itself while no ".NET commands" are given; the AppScan compile and the SonarQube analysis run the ".NET commands" of the build when they have none of their own, and take its Flags when their own are empty. The Step label names only given ".NET commands", and the library never uses "Return the output to the pipeline" for .NET: it prints the output of every .NET step to the build log.

### Database changes

Only a Liquibase service with a changelog file writes `database`, right after `build`. A value equal to its library default is not written.

| Field | Key | Notes |
|-------|-----|-------|
| Changelog file | `database.changelogFile` | the other keys of `database` are written only with it |
| Search folder | `database.searchPath` | written unless `.` |
| Changelog parameters | `database.parameters` | a map of `name: value` |
| Deliver the package to Nexus | `database.package.nexusDelivery` | written only as `false` |
| Group ID | `database.package.groupId` | |
| Artifact ID | `database.package.artifactId` | written unless it is the service name |
| Snapshot repository ID | `database.package.snapshotRepository.id` | written when set on the service; the Library default is written under `defaults` |
| Snapshot repository URL | `database.package.snapshotRepository.url` | as above |
| Release repository ID | `database.package.releaseRepository.id` | as above |
| Release repository URL | `database.package.releaseRepository.url` | as above |
| Maven home (Advanced) | `database.package.mvnPath` | |
| Oracle version (Advanced) | `database.oracleVersion` | written unless 19.0 |
| Contexts (Advanced) | `database.contexts` | written unless `!test` |
| Labels (Advanced) | `database.labels` | |
| Lock wait (minutes) (Advanced) | `database.lockWaitMinutes` | written unless 5 |
| Default schema (Advanced) | `database.defaultSchema` | |
| Liquibase schema (Advanced) | `database.liquibaseSchema` | |
| Require a rollback for every change (Advanced) | `database.requireRollback` | written only as `true` |
| Tag each deployment (Advanced) | `database.tag` | written only as `false` |
| Check for invalid objects after a deployment (Advanced) | `database.compileCheck.enabled` | written only as `false` |
| Recompile invalid objects first (Advanced) | `database.compileCheck.recompile` | written only as `false` |
| Objects the check ignores (Advanced) | `database.compileCheck.ignoreObjects` | a list |
| Files the static checks ignore (Advanced) | `database.checks.ignoreFiles` | a list |

Each database has its own section: `database.test` for the test database, `database.rd` for RD and `database.qc` for QC.

| Field | Key in the database | Notes |
|-------|---------------------|-------|
| JDBC URL | `url` | for example `database.rd.url` |
| Credentials ID | `credentialsId` | required with a JDBC URL |
| Contexts (Advanced) | `contexts` | written unless empty |
| Labels (Advanced) | `labels` | |
| Default schema (Advanced) | `defaultSchema` | |
| Liquibase schema (Advanced) | `liquibaseSchema` | |
| Changelog parameters (Advanced) | `parameters` | a map, merged name by name over `database.parameters` |
| Timeout (minutes) (Advanced) | `timeoutMinutes` | written unless 30 |

The test database also has:

| Field | Key in `database.test` | Notes |
|-------|------------------------|-------|
| Empty the test schema before each deployment | `reset` | `database.test.reset`, written only as `true` |
| Run the utPLSQL tests | `utplsql.enabled` | `database.test.utplsql.enabled`, written only as `true` |
| Test suites | `utplsql.paths` | `database.test.utplsql.paths` |
| Owner of the tests | `utplsql.owner` | `database.test.utplsql.owner` |
| Folder of the packages | `utplsql.sourcePath` | `database.test.utplsql.sourcePath` |
| Folder of the test packages | `utplsql.testPath` | `database.test.utplsql.testPath` |
| utPLSQL timeout (minutes) | `utplsql.timeoutMinutes` | `database.test.utplsql.timeoutMinutes`, written unless 30 |

A Liquibase service with database changes writes every other key of a Liquibase service, but no deployment: no `deployTarget`, `appName`, `artifactName`, `baseArtifactName`, `deploy` or `delivery`.

### Unit tests and coverage

| Field | Key | Notes |
|-------|-----|-------|
| Test results | `tests.unitTests.unitTestResult` | Gradle builds |
| Coverage reports | `coverage.reportPath` | Usually left empty; one path or pattern per line |
| Enable Cypress unit tests | `tests.unitTests.cypress.enabled` | Runs Cypress tests and collects coverage |
| Cypress command | `tests.unitTests.cypress.command` | Defaults to `npx cypress run --component` |
| Cypress reports folder | `tests.unitTests.cypress.reportsDir` | Directory containing JUnit results |
| Stop the pipeline when the unit tests fail | `tests.unitTests.failPipelineOnTestFailure` | Gradle, Android and Maven; written only as `true`. Unticked, a failing unit test command turns the stage orange and the build unstable, and the coverage is checked on the reports that were produced |
| Root folder (Advanced) | `tests.unitTests.rootDir` | Maven builds |
| Report folder (Advanced) | `tests.unitTests.reportOutDir` | Maven builds |
| Accept a run without test results (Advanced) | `tests.unitTests.allowEmptyResults` | Maven builds |
| Liquibase step after the unit tests (Advanced) | `tests.unitTests.liquibase` | Gradle, Android, Maven, C# / .NET and MSBuild; the Liquibase fields of [Command fields](#command-fields), without a Maven home |

Leave Coverage reports empty unless the pipeline reads the wrong reports. Empty, the Unit tests stage finds every JaCoCo XML and LCOV report of the service by itself: in the Directory of its unit test command, otherwise of its build command, otherwise in the Source folder; also in the Folder with package.json of its Node.js build; and, when it finds none there, in the whole repository. On Windows agents the stage does not look for LCOV reports: it reads the usual JaCoCo report of the build tool, and when that is missing every `jacoco.xml` of the workspace, or `total_lcov.info` for Flutter, so a service on a Windows agent names every report in Coverage reports, the LCOV report of the frontend included. A JaCoCo report needs `python3` on the agent. In a folder that several services share, each service takes the reports of its own build tool, and the report of the run says when a report also counts for another service. The line coverage of the service is the average of its reports. The report of the run lists every report it found, and says why a report is not counted, for example because it is a copy of another one or combines other reports.

For Node.js frontends or fullstack applications using Cypress, ticking **Enable Cypress unit tests** (`tests.unitTests.cypress.enabled`) runs Cypress unit and component tests during the Unit tests stage. You can configure a custom command in **Cypress command** (`tests.unitTests.cypress.command`) and the test report folder in **Cypress reports folder** (`tests.unitTests.cypress.reportsDir`). Code coverage is automatically collected from `coverage/lcov.info` generated by Cypress instrumentation.

Filled in, only the reports named in the field count. Name the report of the frontend too, and for a Flutter service the `lcov.info` of each package: the library now reads the field for Flutter as well, where it ignored it before. Paths are relative to the repository root; `*`, `?` and `**` are allowed. When none of them exists, the stage searches as if the field were empty. An imported `coverage.reportPath` longer than the 500 characters the portal keeps is left out with a note.

### Test jobs

| Field | Key | Notes |
|-------|-----|-------|
| Parallel jobs, every stage | `tests.maxParallel` | Library default: test jobs at the same time |
| Parallel jobs (smoke, regression, performance) | `tests.smoke.maxParallel`, `tests.regression.maxParallel`, `tests.performance.maxParallel` | |
| Poll interval (seconds) of a stage | `tests.smoke.pollIntervalSec`, `tests.regression.pollIntervalSec`, `tests.performance.pollIntervalSec` | |
| Required | `tests.smoke.required`, `tests.regression.required`, `tests.performance.required` | written only as `false` |
| Stage of a job | `tests.smoke.jobs`, `tests.regression.jobs`, `tests.performance.jobs` | the list the job is written to |

Each job is an entry of its stage list:

| Field | Key in the entry | Notes |
|-------|------------------|-------|
| Name | `name` | |
| Jenkins job | `job`, or `url` for the full address of a job on another Jenkins | |
| Runs on | `type` | `local` or `remote`; left empty, a full address runs on another Jenkins |
| Timeout (minutes) | `timeoutMin` | |
| Parameters | `parameters` | `NAME=value` lines |
| Remote Jenkins | `remoteJenkins` | another Jenkins only |
| Remote Jenkins URL | `remoteJenkinsUrl` | another Jenkins only |
| Credentials ID | `credentialsId` | another Jenkins only |
| Poll interval (seconds) | `pollIntervalSec` | another Jenkins only |
| Token credentials ID | `tokenCredentialsId` | another Jenkins only |
| Abort the remote job with this run | `abortTriggeredJob` | another Jenkins only |
| Wait for an idle remote job | `preventRemoteBuildQueue` | another Jenkins only |
| Cache the crumb | `useCrumbCache` | another Jenkins only |
| Trust every certificate | `trustAllCertificates` | another Jenkins only |
| Override the remote Jenkins' certificate trust | `overrideTrustAllCertificates` | another Jenkins only |
| Cache the job information | `useJobInfoCache` | another Jenkins only |

### Deployment

| Field | Key | Notes |
|-------|-----|-------|
| Virtual machine or OpenShift | `deployTarget` | `vm` or `openshift` |
| Disable Nexus Delivery | `delivery.nexusDeliveryEnabled` | written only as `false`; the library switches the delivery off when any of `delivery.enabled`, `delivery.nexusDeliveryEnabled`, `deploy.vm.rd.nexusDeliveryEnabled` and `deploy.openshift.rd.nexusDeliveryEnabled` of older configs is `false`, and the import reads them all |
| Application name | `appName` | required on OpenShift |
| Artifact name | `artifactName` | required on OpenShift |
| Built file name (Advanced) | `baseArtifactName` | |
| Delivery (Maven, Gradle, npm or pip on virtual machines) | the command fields of the upload and the download, see [Command fields](#command-fields) | an npm or pip service uploads its package with Maven goals, so it has the Maven fields of `delivery.push.maven` and no download |

#### Nexus delivery

A service on virtual machines that builds with Maven or Gradle sets the files of the snapshot delivery stage and the download of the Extended pipeline under Deployment. An npm or pip service uploads its package, such as the `.tgz` of `npm pack` or a Python wheel, with the Maven goals of `delivery.push.maven`, for example `deploy:deploy-file`: the goals are required once the package files are listed, and without the files the package is not published. Each artifact is a line: a glob of the workspace for the upload, a file name for the download, optionally followed by a space and its classifier. The portal writes each line as an entry with its `path` and, when the line names one, its `classifier`. Without a classifier the library takes the file name without its extension. The upload and the download share one group, artifact and repository, so the import keeps the first one it reads and leaves out a different one with a note.

| Field | Key | Notes |
|-------|-----|-------|
| Artifacts (Delivery) | `delivery.push.maven.artifacts`, `delivery.push.gradle.artifacts` | a Maven service without them uploads `build.buildPath` with `delivery.maven`; a Gradle service without them is not required in the snapshot delivery stage |
| Group | `delivery.push.gradle.group`, `delivery.pull.group` | required with artifacts to upload with Gradle or to download |
| Artifact | `delivery.push.gradle.artifact`, `delivery.pull.artifact` | required with artifacts to upload with Gradle or to download |
| Repository URL | `delivery.push.gradle.repositoryUrl`, `delivery.pull.gradle.repositoryUrl` | Gradle only, required with artifacts |
| Allow an http repository | `delivery.push.gradle.allowInsecureProtocol`, `delivery.pull.gradle.allowInsecureProtocol` | Gradle only, written only as `true` |
| Artifacts (Download in the Extended pipeline) | `delivery.pull.maven.artifacts`, `delivery.pull.gradle.artifacts` | without them the Extended pipeline downloads nothing; a Maven download also needs its goals, for example `org.apache.maven.plugins:maven-dependency-plugin:3.6.1:get` |
| Download folder | `delivery.pull.outputDirectory` | left empty: `downloaded-artifacts` |
| Name the snapshot after the project version | `delivery.useProjectVersion` | Maven and Gradle only, written only as `true`: the snapshot of the run, and the build tag of the later stages, take the plain version of `pom.xml`, or of `build.gradle`, `build.gradle.kts` or `gradle.properties`, without a `-SNAPSHOT` ending, instead of `<BUILD_NUMBER>-<yyyyMMdd-HHmmss>`; a version that needs a property or a variable fails the run. The run has one snapshot version, so the first service that the snapshot delivery stage delivers decides it |

The Gradle steps of the delivery run only `publishNexusDeliveryPublicationToNexusRepository` and `pullNexusArtifacts`, so the portal refuses other tasks and the flags the library sets itself: `-p`, `-b`, `-x`, `-m`, `--dry-run`, `--project-dir`, `--build-file`, `--exclude-task` and `-PnexusManifest`.

#### Release of the safe artifact of a service

After the release gate, stage 12, *Nexus delivery - Safe Artifact - 0 known Security Vulnerabilities*, publishes the files that the snapshot delivery stage uploaded once more, as the release of the build tag of the run (`build.tag`), without building again. The library checks their SHA-256 first, looks the release up before it uploads and never replaces one. The block shows for a Maven, Gradle, npm or pip service on virtual machines while the Nexus delivery is on. A value left empty comes from the Library defaults (page **Library defaults**, section **Service defaults**, block **Release of the safe artifact**), and without a release repository there either the stage is not required and the snapshot stays the delivered artifact, as before. An OpenShift service delivers its image and releases no artifact, so the import leaves its `delivery.release` out with a note.

| Field | Key | Notes |
|-------|-----|-------|
| Release in stage 12 | `delivery.release.enabled` | Library default, On or Off; written only when it is set |
| Release repository URL | `delivery.release.repositoryUrl` | an http or https address without spaces, quotes, backslashes, `$` or backticks; never the snapshot repository of the upload (the repository URL of a Gradle upload, the `-Durl` flag of a Maven upload) |
| Release server ID | `delivery.release.repositoryId` | Maven, npm and pip: the server ID of the release repository in the Maven settings of the agents; left empty, the `-DrepositoryId` of the upload |
| Release credentials ID | `delivery.release.credentialsId` | Gradle: a Username with password credential for the release repository; left empty, no login is sent, as for the snapshot |

#### NuGet packages

A .NET service names its NuGet feeds under Deployment, on virtual machines and on OpenShift alike. On virtual machines the snapshot delivery stage pushes the package to the NuGet feed, and stage 12 of the Full pipeline pushes it to the release feed after the release gate, with `--skip-duplicate` (`-SkipDuplicate` for `nuget.exe`). With the Nexus delivery off, and on OpenShift, where the snapshot delivery stage builds the image, stage 12 of the Full pipeline pushes the package to the release feed, else to the NuGet feed, as before. The Extended pipeline builds no NuGet package, pushes none and does not use the release feed: on virtual machines with the Nexus delivery on, the package that the Security pipeline pushed to the NuGet feed stays the delivered package; with the Nexus delivery off, and on OpenShift, only stage 12 of the Full pipeline pushes the package. A feed is what `dotnet nuget push --source` takes: a feed address, a folder or the name of a source in `NuGet.Config`. The import reads `delivery.nuget` or, without it, `delivery.dotnet` with its older names `repositoryUrl` and `apiKeyCredentialsId`.

| Field | Key | Notes |
|-------|-----|-------|
| NuGet feed | `delivery.nuget.source` | a feed address, a folder or a `NuGet.Config` source name, without quotes |
| API key credentials ID | `delivery.nuget.credentialsId` | a Secret text credential with the API key; left empty, the push sends no key |
| Release feed | `delivery.nuget.releaseSource` | a feed address, a folder or a `NuGet.Config` source name, without quotes; used by stage 12 of the Full pipeline only; left empty: on virtual machines with the Nexus delivery on, the package of the snapshot delivery stage is the delivered package and is not pushed twice; with the Nexus delivery off, and on OpenShift, stage 12 pushes it to the NuGet feed |
| Release API key credentials ID | `delivery.nuget.releaseCredentialsId` | left empty: the API key of the NuGet feed |
| Packages | `delivery.nuget.packagePattern` | a glob without quotes; left empty: `build.buildPath`, else `**/*.nupkg` |

### UrbanCode Deploy

The settings of the section sit under `deploy.vm.dod`.

| Field | Key | Notes |
|-------|-----|-------|
| Site name | `deploy.vm.dod.siteName` | Library default |
| Deployment process | `deploy.vm.dod.deployProcess` | Library default |
| Deploy with a snapshot | `deployWithSnapshot` | `deploy.vm.dod.deployWithSnapshot` |
| Snapshot holds only the deployed versions | `includeOnlyDeployVersions` | `deploy.vm.dod.includeOnlyDeployVersions` |
| Update the snapshot's components | `updateSnapshotComp` | `deploy.vm.dod.updateSnapshotComp` |
| Deploy only changed versions | `deployOnlyChanged` | `deploy.vm.dod.deployOnlyChanged` |
| Do not wait for the deployment result | `skipWait` | `deploy.vm.dod.skipWait` |
| Deployment description | `deploy.vm.dod.deployDescription` | |
| Request properties | `deploy.vm.dod.requestProperties` | |
| Applications | `deploy.vm.dod.applications` | a list |

Each application is an entry of `deploy.vm.dod.applications`:

| Field | Key in the entry | Notes |
|-------|------------------|-------|
| Application name | `applicationName` | |
| Order | `order` | |
| Environments | `environments` | left empty: all of them |
| Snapshot name | `snapshotName` | |
| Site name | `siteName` | left empty: the setting above |
| Deployment process | `deployProcess` | left empty: the setting above |
| Deploy with a snapshot, Snapshot holds only the deployed versions, Update the snapshot's components, Deploy only changed versions, Do not wait for the result | `deployWithSnapshot`, `includeOnlyDeployVersions`, `updateSnapshotComp`, `deployOnlyChanged`, `skipWait` | Setting above, Yes or No |
| Description | `description` | |
| Deployment description | `deployDescription` | |
| Request properties | `requestProperties` | |
| Components | `components` | a list |

Each component is an entry of `components`:

| Field | Key in the entry |
|-------|------------------|
| Component name | `componentName` |
| Base folder | `baseDir` |
| Version prefix | `versionPrefix` |
| Version | `version` |
| Files to include | `fileIncludePatterns` |
| Files to exclude | `fileExcludePatterns` |
| Extensions | `extensions` |
| Charset | `charset` |
| Push description | `pushDescription` |
| Version description | `versionDescription` |
| Version properties | `versionProperties` |
| Incremental version | `incrementalVersion` |

### SSH targets

Each region has its own section: `deploy.vm.rd` for RD, the lower test region, and `deploy.vm.qc` for QC, the higher test region.

| Field | Key in the region | Notes |
|-------|-------------------|-------|
| Host | `host` | Library default: the RD or QC test server |
| User | `user` | Library default |
| Deployment folder | `deployDir` | left empty: /opt/ta/deployment |
| Deployment script | `deployScript` | Library default |
| Version file | `versionFile` | Library default |

### OpenShift targets

Each region has its own section: `deploy.openshift.rd` and `deploy.openshift.qc`.

| Field | Key in the region | Notes |
|-------|-------------------|-------|
| Build project | `projectBuildR` | required in RD |
| BuildConfig file | `buildConfigPath` | required in RD |
| Dockerfile | `dockerFilePath` | required in RD |
| Build context | `buildContext` | required in RD |
| File added to the image | `addFile` | |
| Image pushed to | `qcDockerRepoPush` | required in RD |
| Image pulled from | `qcDockerRepoPull` | |
| OpenShift certificates folder | `openshiftCertDir` | |
| Nexus auth file | `nexus.authfile` | required in RD |
| Deployment project | `projectDeploymentR` | |
| Deployment file | `deployConfigPath` | |
| Configuration file | `configPathR` | |
| Health check path | `healthCheckUrl` | |
| Route host name | `routeHostnameR` | |
| Deployment path | `deploymentPath` | RD only |
| Skip deploying the configuration | `skipConfigDeploy` | |
| Repository URL (deployment repository) | `deploymentRepo.url` | RD only |
| Branch (deployment repository) | `deploymentRepo.branch` | |
| Credentials ID (deployment repository) | `deploymentRepo.credentials` | |
| Build tag | `buildTag` | |
| Internal image URL | `internalDockerUrl` | RD only |

### AppScan SAST and DAST

| Field | Key | Notes |
|-------|-----|-------|
| AppScan application ID | `appId` | required; when multiple services in the same repository share the same appId, the SAST scan runs only once and findings are reused. Services across different repositories must have distinct appIds. |
| Run DAST against the deployed application | `dast.enabled` | Full pipeline |
| DAST target URL | `dast.targetUrl` | |
| Presence ID | `dast.presenceId` | |
| SAST scan name (Advanced) | `sast.scanName` | left empty: the SonarQube project name followed by -sast; `${GIT_BRANCH}` in it is replaced by the branch of the run without `origin/`, so each branch has a scan of its own |
| AppScan client path (Advanced) | `appscanPath` | Windows agents |
| Included folders (Advanced) | `includedDirs` | written comma-separated |
| Excluded folders (Advanced) | `excludedDirs` | written comma-separated |
| Compile before preparing the IRX (Advanced) | `asoc.doCompile` | on by default; written only as `false`. On a Linux or macOS agent the compile runs Gradle for a Gradle or Android service and Maven for a Maven service, each followed by the Liquibase step after the compile; Liquibase for a Liquibase or SQL service; and the .NET build for a C# / .NET or MSBuild service. An npm, pip, iOS or Flutter service has no compile step: its IRX is prepared from the sources. A Windows agent compiles only a C# / .NET or MSBuild service. |
| Scan source code only (Advanced) | `asoc.sourceCodeOnly` | |
| Use the repository's AppScan configuration (Advanced) | `asoc.useAppScanConfig` | |
| Accept any TLS certificate (Advanced) | `asoc.insecureTls` | |
| Compile command (Advanced) | `asoc.gradle.tasks`, `asoc.maven.goals` and the other command fields | Another command than the build command makes the full and security pipelines run Nexus IQ, SAST and SonarQube one after another. |
| Liquibase step after the compile (Advanced) | `asoc.liquibase` | Gradle, Android and Maven, while the compile runs; the Liquibase fields of [Command fields](#command-fields), without a Maven home; left empty, the compile runs `build.liquibase` |
| Longest wait for the SAST result (minutes) (Advanced) | `asoc.pollTimeoutMin` | 1 to 1440; left empty: *Longest wait for the result* of the static scan in the Library defaults (`sast.pollTimeoutMin`). The dynamic scan keeps the wait of the Library defaults |
| Check for the SAST result every (seconds) (Advanced) | `asoc.pollIntervalSec` | 1 to 3600; left empty: `sast.pollIntervalSec` of the Library defaults |
| Scan client download for Linux (Advanced) | `saClientUtil.Linux` | the ZIP archive of SAClientUtil for a Linux or macOS agent; left empty: *Scan client download for Linux* of the Library defaults. The client is set up once per run, so in a run of several services the first service decides |
| Scan client download for Windows (Advanced) | `saClientUtil.Windows` | the ZIP archive of SAClientUtil for a Windows agent; left empty: *Scan client download for Windows* of the Library defaults. The client is set up once per run, so in a run of several services the first service decides |

The address of AppScan on Cloud comes from the Library defaults and is written to every service as `asoc.url`.

### SonarQube

| Field | Key | Notes |
|-------|-----|-------|
| Project name | `tools.sonar.projectName` | |
| Project key | `tools.sonar.projectKey` | when multiple services in the same repository share the projectKey, analysis runs only once and findings are reused. Services across different repositories must have distinct project keys. |
| Jenkins installation | `tools.sonar.installationName` | Library default |
| Analysis command | `tools.sonar.gradle.tasks`, `tools.sonar.maven.goals` and the other command fields | required with a project key |
| Token credentials ID (Advanced) | `tools.sonar.authToken` | |
| Scanner credentials ID (Advanced) | `tools.sonar.credentialsId` | |
| Server URL (Advanced) | `tools.sonar.serverUrl` | Library default |
| Badge token (Advanced) | `tools.sonar.badgeToken` | |
| Badge token credentials ID (Advanced) | `tools.sonar.badgeCredentialsId` | give the badge token or its credentials ID, not both |
| Badges in the Jenkins build description (Advanced) | `tools.sonar.addBadges` | |
| Every badge (Advanced) | `tools.sonar.fullBadges` | |
| Wait for the quality gate (Advanced) | `tools.sonar.qualityGate.waitForQualityGate` | Library default, Wait or Do not wait; written only when it is set |
| Longest wait for the quality gate (minutes) (Advanced) | `tools.sonar.qualityGate.timeoutMinutes` | 1 to 1440; left empty: the *Longest wait* of the quality gate in the Library defaults |
| SonarScanner version (Advanced) | `tools.sonar.sonarScannerVersion` | every build tool but C# / .NET and MSBuild; the Jenkins tool `sonar-scanner-cli-<version>` of every analysis with the sonar-scanner CLI: Flutter, Liquibase, SQL and PL/SQL files, npm, pip and iOS, and Gradle, Android and Maven without SonarQube tasks or goals; left empty: the `sonar-scanner` on the PATH of the agent |

### Nexus IQ

A service scans one Nexus IQ application, written under `tools.nexusIq.application`.

| Field | Key | Notes |
|-------|-----|-------|
| Application | `application` | `tools.nexusIq.application`; when multiple services in the same repository share the application, evaluation runs only once and verdicts are reused. Services across different repositories must have distinct application IDs. |
| Stage | `stage` | `tools.nexusIq.stage`, by default `build` |
| Treat a network error as a failed scan | `failOnNetworkError` | `tools.nexusIq.failOnNetworkError` |
| Scan patterns | `scanPatterns` | `tools.nexusIq.scanPatterns` |
| Server URL (Advanced) | `tools.nexusIq.serverUrl` | Library default |
| Credentials ID (Advanced) | `tools.nexusIq.credentialsId` | Library default |

### Bitbucket

| Field | Key | Notes |
|-------|-----|-------|
| Repository URL | `scm.bitbucket.url` | |
| Credentials ID | `scm.bitbucket.credentialsId` | required with a repository URL |
| Target branch | `scm.bitbucket.targetBranch` | left empty: the branch the pipeline runs on |
| Reviewers | `scm.bitbucket.reviewers` | |
| Sign-in (Advanced) | `scm.bitbucket.authType` | `basic` or `bearer` |
| Bitbucket (Advanced) | `scm.bitbucket.type` | `server` or `cloud`; left empty: detected from the URL |
| Clone URL (Advanced) | `scm.bitbucket.cloneUrl` | |
| Bitbucket API URL (Advanced) | `scm.bitbucket.apiUrl` | |
| Workspace (Advanced) | `scm.bitbucket.workspace` | Bitbucket Cloud |
| Project key (Advanced) | `scm.bitbucket.projectKey` | Data Center |
| Repository slug (Advanced) | `scm.bitbucket.repoSlug` | |

### GoldenFix

| Field | Key | Notes |
|-------|-----|-------|
| Run GoldenFix | `goldenFix.enabled` | Library default, On or Off |
| Shared version catalogs | `goldenFix.versionCatalogs` | the service's own list, outside the inherited policy |
| External catalog repository URL | `goldenFix.versionCatalogRepo.url` | optional separate Git/Bitbucket repository |
| External catalog credentials ID | `goldenFix.versionCatalogRepo.credentialsId` | left empty: uses SCM credentials |
| External catalog branch | `goldenFix.versionCatalogRepo.branch` | left empty: `master` |
| External catalog path | `goldenFix.versionCatalogRepo.path` | relative path to catalog file or directory |
| Ecosystems | `goldenFix.ecosystems` | Override only |
| Minimum threat level | `minThreatLevel` | `goldenFix.minThreatLevel` |
| Golden version types | `goldenVersionTypes` | `goldenFix.goldenVersionTypes` |
| Excluded folders | `excludeDirs` | `goldenFix.excludeDirs` |
| Attempts | `verify.maxAttempts` | `goldenFix.verify.maxAttempts` |
| Timeout (minutes) | `verify.timeoutMinutes` | `goldenFix.verify.timeoutMinutes` |
| Maven command | `verify.commands.maven` | `goldenFix.verify.commands.maven` |
| Gradle command | `verify.commands.gradle` | `goldenFix.verify.commands.gradle` |
| npm command | `verify.commands.npm` | `goldenFix.verify.commands.npm` |
| pip command | `verify.commands.pip` | `goldenFix.verify.commands.pip` |
| pub command | `verify.commands.pub` | `goldenFix.verify.commands.pub` |
| NuGet command | `verify.commands.nuget` | `goldenFix.verify.commands.nuget` |
| Author name | `commitAuthorName` | `goldenFix.commitAuthorName` |
| Author e-mail | `commitAuthorEmail` | `goldenFix.commitAuthorEmail` |
| Time zone | `timeZone` | `goldenFix.timeZone` |

### Monitoring

| Field | Key | Notes |
|-------|-----|-------|
| Write pipeline metrics to InfluxDB | `influx.enabled` | |
| Project tag | `influx.project` | left empty: `<CODE>-<service>` |
| Environment tag | `influx.env` | left empty: test |
| InfluxDB write URL (Advanced) | `influx.url` | Library default |
| Credentials ID (Advanced) | `influx.credentialsId` | Library default |

### Flutter

| Field | Key | Notes |
|-------|-----|-------|
| Platform | `flutter.platform` | |
| Modules | `tools.flutter.flutterModules` | |
| Tested modules | `tests.modules` | |
| Tested submodules | `tests.submodules` | |
| Tested subplugins | `tests.subplugins` | |
| Certificate password, Production licence, Test licence | `build.credentialsId` | a list in this order |
| Group (Delivery) | `delivery.group` | required on virtual machines |
| Artifact (Delivery) | `delivery.artifact` | |
| Maven plugin (Delivery) | `delivery.plugin` | |
| Sources | `tools.sonar.sources` | |
| Tests | `tools.sonar.tests` | |
| Dart analyze command | `tools.sonar.dartAnalyzeCommand` | |
| Flutter plugin | `tools.sonar.flutterPlugin` | |

### Library defaults

The values of Tools and servers are written to `platform`, and the per-service values (AppScan, SonarQube, Nexus IQ and InfluxDB servers) to each project unless the service sets its own. The other values are written under `defaults`.

| Field | Key | Notes |
|-------|-----|-------|
| Jenkins URL | `platform.jenkinsUrl` | |
| Shared library | `platform.jenkinsLibrary` | the name in `@Library` |
| AppScan on Cloud URL | `asoc.url` | also `platform.environment.APPSCAN_SERVER_URL` and `APPSCAN_HOST` |
| Scan client download for Linux | `SA_LINUX_URL` | `platform.environment.SA_LINUX_URL`; required, the BBH seed names SAClientUtil 8.0.1744 |
| Scan client download for Windows | `SA_WIN_URL` | `platform.environment.SA_WIN_URL`; required, the BBH seed names SAClientUtil 8.0.1744 |
| Proxy host | `PROXY_HOST` | `platform.environment.PROXY_HOST` |
| Proxy port | `PROXY_PORT` | `platform.environment.PROXY_PORT` |
| Proxy user | `PROXY_USER` | `platform.environment.PROXY_USER` |
| OIS host | `platform.oisHost` | left empty, the library uses `qcoisapi.bbh.com` |
| Look the credentials up in OIS first | `platform.ois.enabled` | written only when unticked, as `false` |
| A2A certificate | `platform.ois.certificate` | written only when it is not `PROXY_ASOCJenk` |
| CA file for OIS | `platform.ois.caBundle` | written only when filled in |
| Find an account by the name of the credentials ID | `platform.ois.lookupByAccountName` | written only when unticked, as `false` |
| Do not check the certificate of OIS | `platform.ois.insecure` | written only when ticked, as `true` |
| Credentials in OIS | `platform.ois.credentials` | a map by credentials ID: the A2A key, a map of `apiKey`, `account` and `username`, or `false` for `off` |
| SonarQube server URL | `tools.sonar.serverUrl` | per project |
| SonarQube installation | `tools.sonar.installationName` | per project |
| Nexus IQ server URL | `tools.nexusIq.serverUrl` | per project |
| Nexus IQ credentials ID | `tools.nexusIq.credentialsId` | per project |
| Nexus snapshot repository URL | `platform.nexusSnapshotRepositoryUrl` | |
| Nexus snapshot repository ID | `platform.nexusSnapshotRepositoryId` | |
| InfluxDB write URL | `influx.url` | per project |
| InfluxDB credentials ID | `influx.credentialsId` | per project |
| iOS build agent | `platform.iosBuildAgent` | |
| UrbanCode Deploy site name | `deploy.vm.dod.siteName` | filled into a service with UrbanCode Deploy settings |
| UrbanCode Deploy process | `deploy.vm.dod.deployProcess` | filled in the same way |
| RD test server | `deploy.vm.rd.host` | filled into a service on virtual machines |
| QC test server | `deploy.vm.qc.host` | filled in the same way |
| SSH user | `deploy.vm.<region>.user` | filled in the same way |
| Deploy script | `deploy.vm.<region>.deployScript` | filled in the same way |
| Version file | `deploy.vm.<region>.versionFile` | filled in the same way |
| Security limits | `defaults.sast`, `defaults.sca`, `defaults.tools.nexusIq` and `defaults.dast`, each with `maxCritical`, `maxHigh` and `maxMedium` | |
| Minimum line coverage (%) | `coverage.minLine` | `defaults.coverage.minLine` |
| SAST: longest preparation | `sast.prepareTimeoutMin` | `defaults.sast.prepareTimeoutMin`; not applied yet by the library |
| SAST: longest wait for the result | `sast.pollTimeoutMin` | `defaults.sast.pollTimeoutMin` |
| SAST: check for the result every | `sast.pollIntervalSec` | `defaults.sast.pollIntervalSec` |
| DAST: longest wait for the result | `dast.pollTimeoutMin` | `defaults.dast.pollTimeoutMin` |
| DAST: check for the result every | `dast.pollIntervalSec` | `defaults.dast.pollIntervalSec` |
| DAST: longest wait for the report | `dast.reportTimeoutMin` | `defaults.dast.reportTimeoutMin` |
| DAST: check for the report every | `dast.reportIntervalSec` | `defaults.dast.reportIntervalSec` |
| Wait for the quality gate | `tools.sonar.qualityGate.waitForQualityGate` | `defaults.tools.sonar.qualityGate.waitForQualityGate` |
| Longest wait (minutes) for the quality gate | `tools.sonar.qualityGate.timeoutMinutes` | `defaults.tools.sonar.qualityGate.timeoutMinutes` |
| Run unit tests, Nexus IQ, SAST and SonarQube at the same time | `staticAnalysis.parallel` | `defaults.staticAnalysis.parallel`; unticked by default |
| Run the regression, smoke and performance tests and DAST at the same time | `dynamicAnalysis.parallel` | `defaults.dynamicAnalysis.parallel`; unticked by default |
| Release gate scans | `releaseGate.scanners` | written as `sast`, `sca`, `niq` and `dast` |
| Also require the minimum line coverage | `releaseGate.requireCoverage` | `defaults.releaseGate.requireCoverage` |
| Result file | `releaseGate.stateFile` | `defaults.releaseGate.stateFile`, fixed |
| Build tool | `buildTool` | `defaults.buildTool` |
| Runs on | `deployTarget` | `defaults.deployTarget` |
| Source folder | `sourceDir` | `defaults.sourceDir` |
| Test jobs at the same time | `tests.maxParallel` | `defaults.tests.maxParallel` |
| Node.js installation | `build.node.installationName` | `defaults.build.node.installationName` |
| npm registry | `build.node.registry` | `defaults.build.node.registry` |
| .npmrc credentials ID | `build.node.npmrcCredentialsId` | `defaults.build.node.npmrcCredentialsId` |
| Retry a Gradle or Maven step with these repositories when a plugin is missing | `pluginRepositories.enabled` | `defaults.pluginRepositories.enabled`; ticked by default |
| Gradle plugin repository | `pluginRepositories.gradle` | `defaults.pluginRepositories.gradle`, only while it is set |
| Maven plugin repository | `pluginRepositories.maven` | `defaults.pluginRepositories.maven`, only while it is set |
| Release the safe artifact of the Maven, Gradle, npm and pip services in stage 12 | `delivery.release.enabled` | `defaults.delivery.release.enabled`, written only as `false`; ticked by default |
| Release repository URL | `delivery.release.repositoryUrl` | `defaults.delivery.release.repositoryUrl`, only while it is set |
| Maven server ID | `delivery.release.repositoryId` | `defaults.delivery.release.repositoryId`, only while it is set |
| Gradle credentials ID | `delivery.release.credentialsId` | `defaults.delivery.release.credentialsId`, only while it is set |
| Liquibase folder on the agent | `tools.liquibase.home` | `defaults.tools.liquibase.home` |
| Java version (Liquibase) | `tools.liquibase.javaVersion` | `defaults.tools.liquibase.javaVersion` |
| Liquibase download | `tools.liquibase.url` | `defaults.tools.liquibase.url` |
| Its SHA-256 (Liquibase) | `tools.liquibase.sha256` | `defaults.tools.liquibase.sha256` |
| Driver on the agent | `tools.oracleJdbc.path` | `defaults.tools.oracleJdbc.path` |
| Driver download | `tools.oracleJdbc.url` | `defaults.tools.oracleJdbc.url` |
| Its SHA-256 (driver) | `tools.oracleJdbc.sha256` | `defaults.tools.oracleJdbc.sha256` |
| utPLSQL-cli folder on the agent | `tools.utplsql.home` | `defaults.tools.utplsql.home` |
| utPLSQL-cli download | `tools.utplsql.url` | `defaults.tools.utplsql.url` |
| Its SHA-256 (utPLSQL-cli) | `tools.utplsql.sha256` | `defaults.tools.utplsql.sha256` |
| Allowed databases | `database.allowedTargets` | `defaults.database.allowedTargets`, a list; a service cannot set it |
| Snapshot repository ID | `database.package.snapshotRepository.id` | `defaults.database.package.snapshotRepository.id` |
| Snapshot repository URL | `database.package.snapshotRepository.url` | `defaults.database.package.snapshotRepository.url` |
| Release repository ID | `database.package.releaseRepository.id` | `defaults.database.package.releaseRepository.id` |
| Release repository URL | `database.package.releaseRepository.url` | `defaults.database.package.releaseRepository.url` |
| .NET SDK | `tools.dotnet.dotnetPath` | `defaults.tools.dotnet.dotnetPath` |
| MSBuild | `tools.dotnet.msbuildPath` | `defaults.tools.dotnet.msbuildPath` |
| NuGet | `tools.dotnet.nugetPath` | `defaults.tools.dotnet.nugetPath` |
| VSTest | `tools.dotnet.vstestPath` | `defaults.tools.dotnet.vstestPath` |
| MSTest | `tools.dotnet.mstestPath` | `defaults.tools.dotnet.mstestPath` |
| NUnit console | `tools.dotnet.nunitPath` | `defaults.tools.dotnet.nunitPath` |
| xUnit console | `tools.dotnet.xunitPath` | `defaults.tools.dotnet.xunitPath` |
| OpenCover | `tools.dotnet.opencoverPath` | `defaults.tools.dotnet.opencoverPath` |
| dotCover | `tools.dotnet.dotcoverPath` | `defaults.tools.dotnet.dotcoverPath` |
| SonarScanner for .NET Framework | `tools.dotnet.sonarScannerPath` | `defaults.tools.dotnet.sonarScannerPath` |
| GoldenFix runs by default | `goldenFix.enabled` | `defaults.goldenFix.enabled` |
| The GoldenFix policy fields | as in the GoldenFix table above | under `defaults.goldenFix` |

The values of Liquibase database changes and of the .NET build tools are written only while they are set.

The Portal monitoring block sets the portal itself and is not written to `devsecops_config.yaml`:

| Field | Portal setting |
|-------|----------------|
| InfluxDB read URL | `oneview.influx.url` |
| InfluxDB organization | `oneview.influx.org` |
| InfluxDB bucket | `oneview.influx.bucket` |
| InfluxDB read token | `oneview.influx.token` |
| Grafana instance name | `oneview.grafana.instances[0].name` |
| Grafana pipeline dashboard URL | `oneview.grafana.instances[0].dashboard-url` |
| Grafana security dashboard URL | `oneview.grafana.instances[0].security-dashboard-url` |
| Second Grafana instance name | `oneview.grafana.instances[1].name` |
| Second Grafana pipeline dashboard URL | `oneview.grafana.instances[1].dashboard-url` |
| Second Grafana security dashboard URL | `oneview.grafana.instances[1].security-dashboard-url` |

### Headings with keys

Some headings of the service form name the section they write to: `deploy.vm.rd` and `deploy.vm.qc` (SSH targets), `deploy.openshift.rd` and `deploy.openshift.qc` (OpenShift targets), `tools.nexusIq.application` (Nexus IQ), `deploy.vm.dod.applications` and `components` (UrbanCode Deploy), `build.credentialsId` (Flutter credentials) and `database.test`, `database.rd` and `database.qc` (Database changes).

## 23. Database and environments

### Where the portal runs

| Environment | Database | How it starts |
|-------------|----------|---------------|
| A BBH laptop | H2 in Oracle mode, in the file `~/bbh-itss-coe/oneview/oneview.mv.db` (`ONEVIEW_DATA_DIR` moves the folder) | `gradlew :backend:bootRun` or `java -jar backend/build/libs/oneview-<version>.jar` |
| RD | Oracle | the `oneview` Deployment in OpenShift, profile `rd` |
| QC | Oracle | the same image, profile `qc` |
| Production | Oracle | the same image, profile `prod` |

`SPRING_PROFILES_ACTIVE` chooses the profile; `local` is the default. The profiles `rd`, `qc` and `prod` use Oracle with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`, and a pool of 5, 10 or 20 connections by default (`DB_POOL_SIZE`). `PORT` sets the HTTP port (8080 by default). [deploy/openshift/README.md](../deploy/openshift/README.md) describes the OpenShift deployment.

### Settings of QM Metrics and Agile COE

| Variable | Property | Default | Meaning |
|----------|----------|---------|---------|
| `ONEVIEW_AGILE_DELIVERY_URL` | `oneview.agile.delivery-url` | empty | The HTTP address of the Power Automate flow that delivers the notifications of Agile COE ([Notifications](#notifications)). Empty: notifications are recorded and not sent. A value that is not an `http://` or `https://` address with a host stops the start with "oneview.agile.delivery-url (ONEVIEW_AGILE_DELIVERY_URL) must be an http:// or https:// address"; the message never shows the value. |
| `ONEVIEW_LIQUIBASE_CONTEXTS` | `spring.liquibase.contexts` | `sample-data` with the profile `local`, not set otherwise | The Liquibase contexts of the local H2 database. `sample-data` loads the sample data of changeset 063; any other value, for example `none`, leaves it out ([Sample data on the local database](#sample-data-on-the-local-database)). The profiles `rd`, `qc` and `prod` do not read it. |

The address of the flow contains its signature (`sig=...`) and is a secret. OneView never stores it in the database, never returns it from the API and never writes it to the log. In OpenShift it comes from the optional Secret `oneview-agile` (key `ONEVIEW_AGILE_DELIVERY_URL`), which `deploy/openshift/oneview/base/deployment.yaml` reads with `envFrom` and `optional: true`; the ConfigMap `oneview-config` does not hold it. Without the Secret the pod starts and Agile COE records its notifications without sending them. Create it once per namespace, keeping the address out of Git:

```bash
oc create secret generic oneview-agile --from-literal=ONEVIEW_AGILE_DELIVERY_URL='<address of the flow>'
```

After a change, restart the pod and send a test notification from Admin, Agile COE, Settings. [deploy/openshift/README.md](../deploy/openshift/README.md) lists the Secret with the other settings.

The Grafana panels of QM Metrics are no variables: an administrator sets them in Admin, QM Metrics, Grafana panels ([Grafana panels](#grafana-panels)). The upload of a final report of Agile COE is limited to 20 MB (`spring.servlet.multipart.max-file-size`, and 21 MB for the whole request); a larger upload is refused with 413 before it reaches OneView.

### Liquibase rules

Liquibase updates the schema when the portal starts. The changesets are in `backend/src/main/resources/db/changelog`.

1. Never change a changeset that a database has already applied. Liquibase refuses to start when its checksum changes.
2. Add a new file `oracle/<next number>-<name>.sql` that starts with `--liquibase formatted sql`.
3. Give each changeset the header `--changeset oneview:<id> dbms:oracle,h2` and a `--rollback` that undoes it. The only exception is the local sample data of changeset 063, `dbms:h2 context:@sample-data` ([Sample data on the local database](#sample-data-on-the-local-database)).
4. Include the file in `db.changelog-master.yaml`.
5. Keep names of constraints at 30 characters or fewer, as Oracle requires.
6. Test the update, the rollback and the update again on H2, and on Oracle Free 23 when a container can run it.

### Sample data on the local database

On a BBH laptop OneView fills its H2 database with sample data, so that QM Metrics and Agile COE can be tried and shown without real data. Changeset 063 (`oracle/063-qm-agile-sample-data.sql`) holds it in 17 changesets `063-sample-...`, each with the header `--changeset oneview:063-sample-<part> dbms:h2 context:@sample-data`:

- `dbms:h2`: Liquibase runs them only on H2, never on Oracle, so RD, QC and production never get them.
- `context:@sample-data`: Liquibase runs them only when the context `sample-data` is asked for. The profile `local` asks for it by default (`ONEVIEW_LIQUIBASE_CONTEXTS`, see [Settings of QM Metrics and Agile COE](#settings-of-qm-metrics-and-agile-coe)); the other profiles and the automated tests do not.

Every row is labelled as sample data: the twelve applications are named "Sample ..." with the codes `SAMPLE-...`, the Apollo IDs `SAMPLE-1001` to `SAMPLE-1012` and the description "Sample application of the local sample data; not a real BBH application."; the people are `<name>.sample@example.com`; the final reports are small PDF files that say "This document is sample data of ITSS COE OneView." with the note "Sample data: a placeholder file, not a real report.".

| Part | What changeset 063 loads |
|------|--------------------------|
| Applications | 12 sample applications over the five BBH business services (AI Lab, Capital Partners, Corporate Technology, Custody, Fund Services), with owner team and contact. |
| QM Metrics | The LOB of the five business services (Investor Services, Investment Management, Corporate Functions); 11 applications set up with a QA lead and project keys, of which Sample Corporate Actions Portal does not take part, Sample ETF Basket Builder is hidden and Sample Custody Ledger has targets of its own. No BBH targets and no Grafana panels: every chart shows its placeholder. The figures themselves come from the sample source, as always. |
| Agile COE, set-up | The pillars of the five departments; a team for each of the 12 products (Sample Forecasting Workbench does not take part), with the coaches Casey Sample and Kim Sample; 14 roles for 13 sample people, every role at least once, with scopes everywhere, for a pillar, for a department and for a product, to try View as (for example `robin.sample@example.com` is an administrator, `morgan.sample@example.com` the department head of Fund Services). |
| Agile COE, assessments | 10 assessments in every stage: two completed assessments of Sample Alts Data Explorer (ADX), the newer one with the 21 responses of the sample of the mockup (overall 2.23, satisfaction 3.52) and the older one to compare with; a completed one whose validity has ended (Overdue); one report requested; one under review; three in progress (one past the threshold, one past its deadline, one below the threshold); one requested; one cancelled. Two products that take part have none (Not started). With them 107 participants, 73 anonymous responses with their answers and comments, 3 placeholder final reports and 19 notifications, all "Recorded, not sent". |
| Agile COE, metrics | 6 metrics of three products with their status, 4 evidence links to `example.com` and 18 measurements. |

The dates are counted back from the day the sample data is loaded, so the deadlines and validities make sense on that day; they then age like real data.

Each changeset first checks the database and, when the check fails, is marked as run and loads nothing (`onFail:MARK_RAN`). The sample data is skipped when the database already holds a product with one of its codes, names or Apollo IDs, a LOB or a pillar of the five business services, or a role of one of its people, and when the five business services (under their starting names) or the six categories and 38 questions of changeset 062 are not there. The later changesets load only when the twelve sample applications exist. So a database that holds real rows of these names keeps them, and a database is never filled twice. Each changeset has a rollback that deletes exactly its sample rows.

This holds for a local database that exists from an earlier version, too: it gets the sample data at its first start with this version. To work without the sample data, start a new database with `ONEVIEW_LIQUIBASE_CONTEXTS=none`, and keep the setting for every later start: a database started without the sample data gets it at the first start with the default, as long as its checks pass. Switching it off later does not remove what was loaded: stop OneView, move the data folder away (or point `ONEVIEW_DATA_DIR` to an empty folder) and start again with `ONEVIEW_LIQUIBASE_CONTEXTS=none`.

### Upgrade note: changeset 031

Changeset 031 moves the AppScan key ID and the secret credentials ID of each product to its services. It also adds the SAST scan name (`APPSCAN_SCAN_NAME`), the Sonar badge credentials ID (`SONAR_BADGE_CREDENTIALS_ID`) and the Nexus delivery switch (`NEXUS_DELIVERY_DISABLED`) to `DSO_SERVICE`.

> [!WARNING]
> A product without services loses both AppScan values, and a rollback cannot restore them. Record them before the upgrade and enter them on the first service of the product afterwards.

### Upgrade note: changeset 032

Changeset 032 adds the Node.js build and the shared version catalogs. It has three changesets:

- `032-node-build` adds to `DSO_SERVICE` the columns `NODE_ENABLED` (0 or 1, 0 by default), `NODE_DIRECTORY`, `NODE_COMMANDS`, `NODE_INSTALLATION_NAME`, `NODE_PATH`, `NODE_ENVIRONMENT`, `NODE_REGISTRY`, `NODE_NPMRC_CREDENTIALS_ID`, `NODE_TIMEOUT_MINUTES` and `NODE_NEXUS_IQ_SCAN`, with the checks `CK_DSO_SERVICE_NODE_ENABLED` and `CK_DSO_SERVICE_NODE_IQ_SCAN`.
- `032-version-catalogs` adds `GOLDEN_FIX_VERSION_CATALOGS` to `DSO_SERVICE`.
- `032-node-defaults` adds `NODE_INSTALLATION_NAME`, `NPM_REGISTRY` and `NPMRC_CREDENTIALS_ID` to `DSO_GLOBAL_SETTINGS`.

Every service starts with the Node.js build off and no catalogs, so every configuration stays as it was. A rollback drops the columns with whatever they hold.

### Upgrade note: changeset 033

Changeset `033-parallel-static-analysis` adds `PARALLEL_STATIC_ANALYSIS` (0 or 1, 1 by default) to `DSO_GLOBAL_SETTINGS`, with the check `CK_DSO_GLOBAL_PARALLEL_SCANS`. The saved settings get 1, so the box now named "Run unit tests, Nexus IQ, SAST and SonarQube at the same time" is ticked after the upgrade and the settings sent to Jenkins hold `defaults.staticAnalysis.parallel: true`. A library version without this order ignores the key. Untick the box before the next runs to keep the stages one after another. A rollback drops the column. Since [changeset 059](#upgrade-note-changeset-059) the box is unticked by default and the upgrade unticks it once.

### Upgrade note: changeset 034

Changeset `034-version-catalog-repo` adds `VC_REPO_URL`, `VC_CREDENTIALS_ID`, `VC_BRANCH` and `VC_PATH` to `DSO_SERVICE`, for the external version catalog repository of GoldenFix ([chapter 8](#external-version-catalog-repository)). Every service starts without one, so every configuration stays as it was. A rollback drops the columns with whatever they hold.

### Upgrade note: changeset 035

Changeset `035-cypress-unit-tests` adds `UNIT_TEST_CYPRESS_ENABLED` (0 or 1, 0 by default), `UNIT_TEST_CYPRESS_COMMAND` and `UNIT_TEST_CYPRESS_REPORTS_DIR` to `DSO_SERVICE`, with the check `CK_DSO_SERVICE_CYPRESS_ENABLED`. Every service starts with the Cypress tests off. A rollback drops the check and the columns.

### Upgrade note: changeset 036

Changeset `036-pipeline-reports` creates the table `DSO_PIPELINE_REPORT` with two indexes. It keeps the execution report that each pipeline run sends to the portal ([chapter 14](#execution-report-pipeline-reporthtml)). A rollback drops the table with the stored reports.

### Upgrade note: changeset 037

Changeset 037 adds the database changes of Liquibase services and lets Liquibase services be saved. It has eight changesets, one DDL statement each:

- `037-service-database` adds the `DB_` columns of the Database changes section to `DSO_SERVICE`, and `037-service-database-flags` adds their check `CK_DSO_SERVICE_DB_FLAGS`.
- `037-service-database-target` creates `DSO_SERVICE_DATABASE_TARGET`, with one row for each test, RD or QC database of a service.
- `037-global-database` adds the `DB_` columns of the section Liquibase database changes to `DSO_GLOBAL_SETTINGS`.
- `037-service-build-tool-old` drops the check `CK_DSO_SERVICE_BUILD_TOOL` of `DSO_SERVICE`, which allowed only `GRADLE`, `MAVEN` and `FLUTTER`, and `037-service-build-tool-new` adds it again with `LIQUIBASE`. `037-global-build-tool-old` and `037-global-build-tool-new` do the same for `CK_DSO_GLOBAL_BUILD_TOOL` of `DSO_GLOBAL_SETTINGS`.

Before 037 these checks refused the build tool Liquibase, which the form and the API already offered, so the save of any Liquibase service failed in the database. The recreated checks let every Liquibase service be saved, with or without database changes. The Library defaults still refuse Liquibase as the build tool of a new service. Every service keeps its build tool, and its settings sent to Jenkins stay as they were. The section Liquibase database changes of the Library defaults starts empty, so set the allowed databases and the Nexus repositories of the database packages before the first service with database changes is saved. The Full, Security and Extended pipelines of such a service that delivers its package need a group ID and the repositories of [chapter 7](#what-the-pipelines-do-with-a-liquibase-service).

> [!WARNING]
> A rollback of 037 stops at the build tool checks while a service has the build tool Liquibase (SQL / PL/SQL). Change the build tool of those services, or delete them, and run the same rollback again. It then drops the columns and the table with whatever they hold.

### Upgrade note: changeset 040

Changeset 040 (`040-drop-service-appscan-key`) drops `APPSCAN_KEY_ID` and `APPSCAN_SECRET_CREDENTIALS_ID` from `DSO_SERVICE`. The library signs in to AppScan on Cloud with the one API key of the functional user, which the DevSecOps team sets in `asoc.keyId` and `asoc.token` of `resources/com/bbh/devsecops/defaults.yaml` of the library, so a service keeps only its AppScan application ID. The configuration sent to Jenkins no longer holds `asoc.keyId` or `asoc.token`, and an imported `devsecops_config.yaml` that sets them gets a note that they are not imported.

> [!WARNING]
> The key IDs and credential IDs of the services are dropped with the columns, and a rollback brings the columns back empty. Before the upgrade, make sure the key of the functional user is in the defaults of the library.

### Upgrade note: changeset 042

Changeset `042-parallel-dynamic-analysis` adds `PARALLEL_DYNAMIC_ANALYSIS` (0 or 1, 1 by default) to `DSO_GLOBAL_SETTINGS`, with the check `CK_DSO_GLOBAL_PARALLEL_TESTS`. The saved settings get 1, so "Run the regression, smoke and performance tests and DAST at the same time" is ticked after the upgrade and the settings sent to Jenkins hold `defaults.dynamicAnalysis.parallel: true`, the default of the library. A request to `PUT /api/settings` without `scans.parallelDynamicAnalysis`, such as one of an older client, ticks the box. A library version without the Dynamic analysis stage ignores the key. Untick the box to keep the tests and DAST one after another. A rollback drops the column. Since [changeset 059](#upgrade-note-changeset-059) the box is unticked by default, the upgrade unticks it once, and a request without the field leaves it unticked.

### Upgrade note: changeset 043

Changeset `043-plugin-repositories` adds `PLUGIN_REPOSITORIES_ENABLED` (0 or 1, 1 by default, with the check `CK_DSO_GLOBAL_PLUGIN_REPOS`), `GRADLE_PLUGIN_REPOSITORY` and `MAVEN_PLUGIN_REPOSITORY` to `DSO_GLOBAL_SETTINGS`. The saved settings get 1 and the two repositories of the BBH Nexus, so the settings sent to Jenkins hold the `defaults.pluginRepositories` of the library defaults after the upgrade. A request to `PUT /api/settings` without the three fields, such as one of an older client, ticks the box and leaves the repositories empty, which means the repositories of the library defaults. A library version without the retry ignores the keys. A rollback drops the columns.

### Upgrade note: changeset 047

Changeset 047 adds the first tables of QM Metrics and of Agile COE, in five changesets, one table each:

- `047-qa-settings` creates `QA_SETTINGS`, the one row of the BBH quality targets (check `CK_QA_SETTINGS_ONE_ROW`). It starts empty: until the targets are saved the first time, OneView works to at least 80% code coverage, at least a 95% test pass rate and no open critical defects.
- `047-qa-application` creates `QA_APPLICATION`, one row for each application set up in QM Metrics, with its targets of its own.
- `047-agl-application` creates `AGL_APPLICATION`, one row for each team set up, with the check `CK_AGL_APPLICATION_FRAMEWORK`.
- `047-agl-assessment` creates `AGL_ASSESSMENT` with the index `IX_AGL_ASSESSMENT_PRODUCT`, and `047-agl-assessment-level` creates `AGL_ASSESSMENT_LEVEL`, the level of each dimension of an assessment, with the check `CK_AGL_LEVEL_RANGE`. Since changeset 061 OneView no longer reads or writes these two tables; they stay with what they hold ([What replaced the assessments of agile coaches](#what-replaced-the-assessments-of-agile-coaches)).

The rows of an application are deleted with its product. Every application starts as not set up in both areas, so DevSecOps and every pipeline stay as they were. A rollback drops the tables with whatever they hold.

### Upgrade note: changeset 048

Changeset `048-action-log-context` adds `DEPARTMENT_ID` and `PRODUCT_ID` to `DSO_ACTION_LOG`, with the indexes `IX_DSO_ACTION_LOG_DEPARTMENT` and `IX_DSO_ACTION_LOG_PRODUCT`, so that the Action history shows the actions of the business service or the application chosen. The entries recorded before keep both empty; they are shown for the business service they name, and not for one application. A rollback drops the indexes and the columns.

### Upgrade note: changeset 051

Changeset 051 (`oracle/051-liquibase-step.sql`) adds the [Liquibase steps](#a-liquibase-step-in-a-gradle-android-maven-or-net-service) and gives every build tool but C# / .NET and MSBuild the SonarScanner version, which only Flutter had. It has four changesets of one statement each, because Oracle commits every DDL statement on its own: a statement that fails leaves nothing of its changeset applied, and the next start runs that changeset again.

- `051-service-liquibase-step` adds to `DSO_SERVICE` the columns of the three steps: `BUILD_LIQUIBASE_`, `UNIT_TEST_LIQUIBASE_` and `APPSCAN_COMPILE_LIQUIBASE_`, each followed by `TASKS`, `FLAGS`, `DIRECTORY`, `MAVEN_HOME`, `ENVIRONMENT`, `LABEL` and `RETURN_STDOUT` (0 or 1, 0 by default), and `051-service-liquibase-step-check` adds their check `CK_DSO_SERVICE_LIQUIBASE_STEP`. Every service starts without a step, so it renders as before; the `MAVEN_HOME` columns stay empty, because a step runs no Maven. A rollback drops the check and the columns with whatever they hold.
- `051-service-sonar-scanner-version` adds `SONAR_SCANNER_VERSION`, and `051-service-sonar-scanner-version-copy` copies into it the `FLUTTER_SONAR_SCANNER_VERSION` of every Flutter service, the only build tool whose version the portal rendered. Every Flutter service keeps its version and renders as before; a version that another service kept there, such as one an import read, was never rendered and stays unread, so that service renders as before as well. `FLUTTER_SONAR_SCANNER_VERSION` stays, but OneView no longer reads or writes it, so that the pod of the previous release keeps serving during the rolling update; a later release drops it (item 3.9 of `TODO.md`). A version that the pod of the previous release saves while the new pod starts stays in the old column only: save it again after the rollout. A rollback copies the version of every Flutter service back into `FLUTTER_SONAR_SCANNER_VERSION`, which the portal before 051 reads, and drops `SONAR_SCANNER_VERSION` with the versions of the other services.

The API of the services changes with it, and every request that worked before keeps working:

- `build.liquibase`, `unitTests.liquibase` and `appScan.liquibaseCompileCommand` are new, each a command with the fields of the other commands (`tasks`, `flags`, `directory`, `mavenHome`, `environment`, `label`, `returnStdout`). A request without them saves a service without steps, and `mavenHome` must stay empty.
- The SonarScanner version moves from `flutter.sonarScannerVersion` to `sonar.sonarScannerVersion`. A request may still send it in the old place for a Flutter service: it fills `sonar.sonarScannerVersion` while that is empty, and a version in the new place wins. The old field of another build tool is ignored, because the portal never rendered it for one. A response of a Flutter service holds the version under `sonar` and, for the clients of the earlier API, under `flutter` as well, so that such a client, such as a OneView page opened before the upgrade, keeps the version when it saves the service; the old field of every other service is empty. To remove the version, a request leaves both places empty. A wrong version is reported at `sonar.sonarScannerVersion`, also when the request sent it in the old place.

### Upgrade note: changeset 059

Changeset 059 (`oracle/059-sequential-by-default-and-ois-credentials.sql`) does two things to `DSO_GLOBAL_SETTINGS`, in two changesets of one statement each, because Oracle commits every DDL statement on its own.

- `059-sequential-by-default` sets `PARALLEL_STATIC_ANALYSIS` and `PARALLEL_DYNAMIC_ANALYSIS` of the saved settings to 0. The pipelines run their stages one after another by default since 2026-12-09, and a tick stored before cannot be told from the default of that time, so both boxes of the block "Speed" are unticked after the upgrade and the settings sent to Jenkins hold `defaults.staticAnalysis.parallel: false` and `defaults.dynamicAnalysis.parallel: false`. Tick the boxes again to keep every job with a key in parallel; one build runs in parallel with its build parameter `RUN_SECURITY_STEPS_IN_PARALLEL`.
- `059-ois-credentials` adds the columns of the block "Credentials from OIS": `OIS_LOOKUP_ENABLED`, `OIS_LOOKUP_BY_ACCOUNT_NAME` and `OIS_INSECURE` (0 or 1), `OIS_CERTIFICATE`, `OIS_CA_BUNDLE` and `OIS_CREDENTIALS`. They start empty, which OneView reads as the defaults of the library: the lookup on, the certificate `PROXY_ASOCJenk`, the search by account name on, no CA file, the certificate of OIS checked and no listed credential. Nothing is written to `platform.ois` until a value differs from those defaults.

The API of the Library defaults gets `platform.oisLookupEnabled`, `platform.oisCertificate`, `platform.oisLookupByAccountName`, `platform.oisCaBundle`, `platform.oisInsecure` and `platform.oisCredentials`; a request without them saves the defaults. A rollback drops the six columns with what they hold and leaves both flags at 0.

### Upgrade note: changeset 060

Changeset 060 (`oracle/060-qm-metrics.sql`) adds what QM Metrics needs, in five changesets of one statement each:

- `060-qa-application-visible` adds `VISIBLE` (0 or 1, 1 by default) to `QA_APPLICATION`, and `060-qa-application-visible-check` its check `CK_QA_APPLICATION_VISIBLE`. Every application set up before stays visible.
- `060-qa-settings-grafana` adds `DASHBOARD_URL` (the default quality dashboard) and `DASHBOARD_VARIABLE` (the variable for the Apollo ID, `apollo_id` when empty) to `QA_SETTINGS`, the row of the BBH targets. Both are saved with the same `version` as the targets.
- `060-qa-department` creates `QA_DEPARTMENT`, the LOB of a business service, one row for each business service that has one, deleted with the business service.
- `060-qa-panel` creates `QA_PANEL`, one row for each chart of Level 3 that has a Grafana panel: the chart (`CHART`, primary key), its `PANEL_ID` (check `CK_QA_PANEL_ID`, 1 or more) and an optional `DASHBOARD_URL` of its own.

The tables start empty, so every chart shows its placeholder until an administrator fills Admin, QM Metrics, Grafana panels. A rollback drops the tables and the columns with what they hold.

### Upgrade note: changeset 061

Changeset 061 (`oracle/061-agile-coe.sql`) creates the tables of Agile COE, one statement per changeset. By purpose:

| Purpose | Tables and columns |
|---------|--------------------|
| Settings | `AGL_SETTINGS`, one row (check `CK_AGL_SETTINGS_ONE_ROW`): threshold, validity in months, reminder and response days, coach e-mail, portal address and invitation text, with checks of their ranges. Empty until first saved; OneView then works to the defaults of [Settings](#settings). |
| Departments and teams | `AGL_DEPARTMENT`, the pillar of a department; `AGL_APPLICATION.COACH_EMAIL`, the coach e-mail of a team. |
| Questionnaire | `AGL_CATEGORY`, `AGL_QUESTION` (five level texts, recommendation, team controlled, position, active; index `IX_AGL_QUESTION_CATEGORY`) and `AGL_QUESTION_VARIANT`, the wording of a department. |
| Assessments | `AGL_MATURITY_ASSESSMENT` (stage, the dates and people of every step, threshold, deadline, validity and the stored scores; index `IX_AGL_MATURITY_PRODUCT`) and `AGL_ASSESSMENT_CATEGORY`, the stored average and "I don't know" share of every category. |
| Participation and answers | `AGL_PARTICIPANT` (e-mail, personal token, invitation, completion day, reminders; unique token and e-mail per assessment); `AGL_RESPONSE`, `AGL_RESPONSE_ANSWER` and `AGL_RESPONSE_COMMENT`, the anonymous responses, with no column that leads to a participant ([Anonymity](#anonymity)). |
| Reports and notifications | `AGL_REPORT`, the uploaded final reports with their content; `AGL_NOTIFICATION`, every notification with its delivery state. |
| Roles | `AGL_ROLE_ASSIGNMENT`, the roles of people with their scope; `AGL_ROLE_PERMISSION`, the cells of the matrix that differ from the default. |
| Metrics | `AGL_METRIC`, `AGL_METRIC_EVIDENCE` and `AGL_METRIC_MEASUREMENT`, the metrics of a product. |

The stored scores (`OVERALL_SCORE`, `SATISFACTION_SCORE`, `AVERAGE_SCORE`, `UNKNOWN_SHARE`) are `NUMBER(9,6)`, unrounded. The foreign keys that no other index covers have an index of their own (`IX_AGL_VARIANT_DEPARTMENT`, `IX_AGL_RESULT_CATEGORY`, `IX_AGL_ANSWER_QUESTION`, `IX_AGL_COMMENT_CATEGORY`, `IX_AGL_ROLE_DEPARTMENT`, `IX_AGL_ROLE_PRODUCT`), and `UK_AGL_ROLE_ASSIGNMENT` keeps the same person, role and scope from being given twice. E-mail addresses of participants and roles are stored in lower case. The rows of a product (assessments, notifications, roles for it, metrics) are deleted with the product, and the rows of a department with the department. `AGL_ASSESSMENT` and `AGL_ASSESSMENT_LEVEL` of changeset 047 stay as they are and are no longer read. A rollback drops the tables and the column with what they hold.

### Upgrade note: changeset 062

Changeset 062 (`oracle/062-agile-coe-questionnaire.sql`) fills the starting questionnaire: `062-agl-categories` the six categories (codes `VD`, `AR`, `TE`, `OL`, `TX`, `CI`) and one changeset per category the 38 questions (codes `Q10` to `Q52`), with their five level texts, short titles, recommendations and whether the team controls them. They are the questions of the former questionnaire in Microsoft Forms and remain the provisional set until the Agile COE agrees the final one; an administrator changes them in Admin, Agile COE, Questionnaire. A rollback deletes them.

### Upgrade note: changeset 063

Changeset 063 is the local sample data and changes nothing on Oracle; see [Sample data on the local database](#sample-data-on-the-local-database).

## 24. Troubleshooting

### "line '<line>' ...: write <credentials ID> apiKey=<A2A key> account=<name> username=<user> with any of the three, or <credentials ID> off"

A line of "Credentials in OIS" in the Library defaults cannot be read. A line starts with the Jenkins credentials ID, followed either by the word `off` or by one to three of `apiKey=<A2A key>`, `account=<name>` and `username=<user>`, each at most once and separated by spaces. The same message with "is listed twice" names a credentials ID that has two lines: keep one.

### The stages run one after another although they ran at the same time before

Since 2026-12-09 the pipelines run the unit tests, Nexus IQ, SAST and SonarQube, and the regression, smoke and performance tests and DAST, one after another by default, and the update of OneView of that day unticked both boxes of the block "Speed" in the Library defaults once. Tick the boxes to run every job with a key in parallel again, or tick the build parameter `RUN_SECURITY_STEPS_IN_PARALLEL` of one build. The console of the build names the order it took and what asked for it in a line that starts with `[STATIC]` or `[DYNAMIC]`.

### The console says "[OIS] <credentials ID>: ... the Jenkins credentials are used"

OIS did not return that credential, and the pipeline read the Jenkins credential of the same ID, as before. The line names the reason: no A2A key and no account of that name among those the certificate may retrieve, a line with `off`, a Windows agent, or the lookup switched off. To read the credential from OIS, give its account the name of the credentials ID, or add a line to "Credentials in OIS" of the Library defaults with its A2A key or the name of its account.

### "Add service" stays disabled

In the dialog of a service in Self-service, the text next to the button names the missing fields, for example "Complete these fields first: AppScan application ID". Click a field name. The form opens its section, under Advanced settings if needed, and puts the cursor in the field.

### A service shows "Needs attention"

A field of the service has a problem. Open the service and look for the red marks in the list of sections. Saving opens the first section with a problem.

### "must be the absolute folder of the tool or its file, such as C:\Program Files\dotnet, %ProgramFiles%\dotnet or /usr/lib64/dotnet, without quotes"

A field of ".NET build tools", of a service or of the Library defaults, holds a relative path, a name without a folder or a path in quotes. Give the whole path from the drive, from `/` or from a variable of the agent such as `%ProgramFiles%`, without quotes also when it holds spaces, or empty the field: the library then finds the tool on the agent.

### "give the Node.js installation or its home on the agent, not both"

The service names a Node.js installation and a Node.js home on the agent. Empty one of them. The Library default installation that a new service, a copy or an import shows as prefilled does not count while you leave it unchanged. The home wins in the library, so keep the home when the agent has a fixed Node.js folder.

### "must be off for Flutter: a Flutter build has no Gradle or Maven stage for the Node.js build to run before"

A Flutter service cannot use the Node.js build. Switch it off, or choose Gradle or Maven when the service is not a Flutter app.

### The Node.js build does not run

- The report shows no "Node.js build" stage and the log has no `[NODE]` line: no service of the run needs the build. Tick "Build the frontend with Node.js first" for the service. In SAST scanning, also turn on "Compile before preparing the IRX", and run the pipeline on an agent that is not Windows.
- The log says `[NODE] <service>: build.node.enabled is not set - no Node.js build`: another service of the run builds, this one does not. Tick "Build the frontend with Node.js first" for the service.
- The log says `[NODE] <service>: the SAST scan does not compile this service - no Node.js build`: in SAST scanning a service builds only while "Compile before preparing the IRX" is on.

### The Node.js build fails

- `npm: not found` or `node: not found`: the agent has no Node.js on its path. Set the Node.js installation (NodeJS plugin, Manage Jenkins, Tools) or the Node.js home on the agent.
- npm cannot reach its registry: set the npm registry, or an .npmrc credentials ID whose file names the registry and its login. A registry line of an .npmrc in the repository wins over that file, so change that line or remove it. The npm registry is ignored while an .npmrc credentials ID is set; otherwise it wins over the registry line of an .npmrc in the repository, so leave it empty when that .npmrc names a registry the packages need.
- The stage times out: raise the Node.js timeout (30 minutes by default).
- The Build artifact or Unit tests stage of a Gradle, Android or Maven service with the Node.js build stops with a timeout, or with `node: not found`: both run in the Node.js environment of the service. Raise the Node.js timeout, or set the Node.js installation or the Node.js home on the agent.
- A failing command fails the stage, and the later stages are shown as blocked.

### The frontend is missing from the jar

- Write the Node.js output outside `build` and `target`. The `clean` of the Gradle or Maven build deletes those folders.
- Copy the output into the jar with the Gradle `processResources` or Maven `resources` snippet of [chapter 6](#package-the-frontend-into-the-jar).
- On OpenShift, the image gets only the artifact. Put the frontend into the jar, not next to it.

### The Nexus IQ stage turns orange after the Node.js build was switched on

Nexus IQ now scans the npm dependencies of `package-lock.json`. Fix them with GoldenFix, or untick "Scan the npm dependencies with Nexus IQ" when another pipeline scans them.

### The Liquibase command of a Liquibase service fails

The Build artifact stage turns red at the step "Liquibase: <command>", or the Unit tests stage turns orange at "Liquibase test: <command>".

- `liquibase: not found`: the agent has no Liquibase on its path. The Liquibase commands of a service always run the `liquibase` on the path of the agent, also when the Library defaults name a Liquibase folder or download for the database changes. Install Liquibase on the agents, or choose agents that have it.
- Liquibase asks for a changelog file or a URL: the command, such as the `updateSQL` that a new service starts with, has no flags. Add them under Advanced settings of Build, such as `--changelog-file=db/changelog-master.xml` and `--url=offline:oracle`, or commit a `liquibase.properties` that names them in the Directory of the command.
- A service with database changes needs no Liquibase command of its own: the pipelines check and package its changelog themselves. Empty the Liquibase commands and their flags under Build, and the AppScan compile then runs none either. See [chapter 7](#the-fields-of-a-service-with-database-changes).

### `Service <service> is a Liquibase service with database changes, for which the library runs no Nexus IQ GoldenFix pipeline`

The message goes on: "Choose another pipeline type, or delete the Nexus IQ GoldenFix pipeline of the service before you set its changelog file". The portal refuses a Nexus IQ GoldenFix pipeline for a Liquibase service with database changes, also when a saved service with such a pipeline gets a changelog file. A Liquibase service without a changelog file takes the Nexus IQ GoldenFix pipeline as any other service. Choose the Full, Security, Extended or SAST pipeline. To set the changelog file, delete the Nexus IQ GoldenFix pipeline of the service on the product page first. In the Self-service wizard, the OSA pipeline asks you to remove such services instead.

### `Service <service> delivers its database package to Nexus in the <type> pipeline but has no <item>`

The item is the group ID, the snapshot repository ID or URL, or the release repository ID or URL. The Full and Extended pipelines need all five, the Security pipeline the group ID and the snapshot repository; see [chapter 7](#what-the-pipelines-do-with-a-liquibase-service). Set the group ID under Database changes, "Package and Nexus delivery". Set a repository there, or ask the DevSecOps team to set it in the Library defaults, section "Liquibase database changes". When the package need not reach Nexus, untick "Deliver the package to Nexus".

### "is set, but the Library defaults allow no database yet"

The message goes on: "the pipelines deploy only to the databases the DevSecOps team allows in the Library defaults". The list "Allowed databases" of the Library defaults is empty, so no JDBC URL can be saved. Ask the DevSecOps team to add the hosts of the test, RD and QC databases. Until then, leave the JDBC URLs empty: the service can be saved, and its deployment stages are not required.

### "names a database that the Library defaults do not allow"

The JDBC URL names a host or a service that no line of "Allowed databases" matches. Check the URL for a typing error; every host of a URL with several hosts must be allowed. When the database is right, ask the DevSecOps team to add it. The library refuses the same URL when a pipeline starts, also when the line was removed after the service was saved.

### "must not contain a user or a password: keep them in the Jenkins credentials of the credentials ID"

The JDBC URL holds a user or a password, such as `scott/tiger@` or `password=`. Remove them from the URL. The user and the password belong in the *Username with password* credential that the Credentials ID names. An import never takes such a URL; its note says that the URL holds a user or a password.

### "must not be Liquibase (SQL / PL/SQL): a Liquibase service needs its own changelog, so every new service starts with Gradle, Maven or Flutter"

The build tool of Service defaults in the Library defaults cannot be Liquibase. The page offers only Gradle, Maven and Flutter, and the API refuses the value. Choose Liquibase (SQL / PL/SQL) on each service instead.

### "must not be SQL / PL/SQL files: such a service needs its own databases, so every new service starts with Gradle, Maven or Flutter"

The build tool of Service defaults in the Library defaults cannot be SQL / PL/SQL files (no changelog) either, for the same reason. Choose it on each service instead.

### "must be empty for SQL and PL/SQL files without a changelog: the library writes the changelog dso-changelog.xml itself; choose the build tool Liquibase to deploy a changelog of your own"

A service with the build tool SQL / PL/SQL files (no changelog) was sent with a Changelog file. The form hides the field for this build tool; the API refuses the value. Choose Liquibase (SQL / PL/SQL) to deploy a changelog of your own.

### "must be empty for SQL and PL/SQL files without a changelog: the library writes the changelog and runs Liquibase itself; choose the build tool Liquibase for commands of your own"

A service with the build tool SQL / PL/SQL files (no changelog) was sent with Liquibase commands for Build or Unit tests. The form switches them off for this build tool; the API refuses them, because the library would run such a service as a plain Liquibase service.

### `[GOLDENFIX] The branch <branch> already exists in <repository>`

Two GoldenFix jobs of one repository ran in the same minute. Run one job for all services of the repository with the combined Jenkinsfile. See [chapter 8](#one-jenkins-job-for-each-repository).

### `version catalog <path> not found in the repository`

A path in "Shared version catalogs" matches no file, or the file lies in a folder that GoldenFix excludes. Check the spelling and the excluded folders of the GoldenFix policy. A path must be relative to the repository root.

### `version catalog <path> is outside the repository`

The path starts with `/` or uses `..`. Write it relative to the repository root.

### `GoldenFix: no Gradle build found for <file> - not verified`

No `settings.gradle` of the repository uses the changed catalog. GoldenFix still raises the version but cannot verify it. Review the pull request with care.

### `managed by BOM g:a:v imported in <file>: raise the BOM or add an override to the catalog`

A BOM or platform decides the version of the dependency. Raise the BOM, or add an entry for the dependency to the catalog.

### `managed by the version catalog artifact g:a:v outside this repository` or `version <name> is defined in buildSrc/<file>: not updated automatically`

GoldenFix does not change a catalog outside the repository or a version in `buildSrc`. Raise the version by hand.

### `[GOLDENFIX] The pull request comment could not be added: <reason>`

The upgrades are in the shared pull request, but the comment that lists them failed. Check that the Bitbucket credentials of the service may comment on pull requests.

### Jenkins answers 403 or 404 before the stages

- 403 `Pipeline key invalidated`: the key was invalidated. Issue a new key on the pipeline page and put it in the Jenkinsfile.
- 404 `Unknown DevSecOps pipeline key`: the Jenkinsfile holds a key the portal never issued. Copy the Jenkinsfile again from the portal.

### The console of a build names DSO_PORTAL_URL or DSO_PORTAL_AGENT

`DSO_PORTAL_URL` and `DSO_PORTAL_AGENT` are the names the Jenkins variables had before `ONEVIEW_URL` and `ONEVIEW_AGENT`; the report upload also read `PORTAL_URL`. The library still reads them and says in the console what it did with them. A line about a name is printed once in a build, however often the name is read, and no line repeats a value that is not an address of the form the lines name. Only the messages of the last group stop the build.

The build ran with the former variable:

- `[ONEVIEW] DSO_PORTAL_URL is the former name of ONEVIEW_URL: it still works; rename it in Manage Jenkins > System > Global properties > Environment variables`: only the former variable is set. A Jenkins administrator adds `ONEVIEW_URL` with the same address, and removes `DSO_PORTAL_URL` once no job uses a release of the library from before the new names; see [Jenkins jobs](#jenkins-jobs). The same line names `DSO_PORTAL_AGENT` and `ONEVIEW_AGENT`, and for the report upload `PORTAL_URL` and `ONEVIEW_URL`.
- `[ONEVIEW] ONEVIEW_URL is ignored because it is blank: DSO_PORTAL_URL, its former name, is used instead; correct it in Manage Jenkins > System > Global properties > Environment variables`: `ONEVIEW_URL` is set but empty. Give it the address or remove it. The same line names `ONEVIEW_AGENT` and `DSO_PORTAL_AGENT`.
- `[ONEVIEW] ONEVIEW_URL is ignored because it is not an address of the form https://<host>[:<port>][/<path>], without a user, password, query or spaces: DSO_PORTAL_URL, its former name, is used instead; correct it in Manage Jenkins > System > Global properties > Environment variables`: correct `ONEVIEW_URL`.
- `[ONEVIEW] DSO_PORTAL_URL is the former name of ONEVIEW_URL: its value still works for the report upload as before; under the name ONEVIEW_URL it must be written as https://<host>[:<port>][/<path>], without a user, password, query or spaces, in Manage Jenkins > System > Global properties > Environment variables`: the report upload prints it, in practice only in a run without a key, for a value that is not of that form, such as an address without `https://`. The report is uploaded to the same address as before. Do not copy the value to `ONEVIEW_URL` as it is: write it there in the form the line names. The same line names `PORTAL_URL`.
- `[ONEVIEW] Uploading pipeline report to the address in DSO_PORTAL_URL (path /api/dso/reports) for job <job> build <number>`: the same case. The line names the variable instead of the address, because such a value may hold a password. The same line names `PORTAL_URL`.

The build ran with the new variable:

- `[ONEVIEW] DSO_PORTAL_URL is the former name of ONEVIEW_URL and holds the same value: it can be removed in Manage Jenkins > System > Global properties > Environment variables`: both are set to the same address. Remove `DSO_PORTAL_URL` once no job uses a release of the library from before the new names; until then the line is expected. The same line names `DSO_PORTAL_AGENT` and `ONEVIEW_AGENT`, and for the report upload `PORTAL_URL` and `ONEVIEW_URL`.
- `[ONEVIEW] ONEVIEW_URL is used: DSO_PORTAL_URL, its former name, holds another value and is ignored`: the two hold different values and the build used `ONEVIEW_URL`. Check which address is the right one, then correct or remove `DSO_PORTAL_URL`: a job that uses an older release of the library still reads it. The same line names `DSO_PORTAL_AGENT` and `ONEVIEW_AGENT`, and for the report upload `PORTAL_URL` and `ONEVIEW_URL`.

The report upload passed the variable over or found no address; the build goes on:

- `[ONEVIEW] DSO_PORTAL_URL is ignored because it is blank: PORTAL_URL is used instead; correct it in Manage Jenkins > System > Global properties > Environment variables`: `DSO_PORTAL_URL` is set but empty, and the upload took the next name that holds an address, which the line names. Give the variable its address or remove it.
- `[ONEVIEW] The pipeline report is not uploaded: ONEVIEW_URL, DSO_PORTAL_URL hold no address of OneView; a Jenkins administrator writes ONEVIEW_URL as https://<host>[:<port>][/<path>], without a user, password, query or spaces, in Manage Jenkins > System > Global properties > Environment variables`: the run has a pipeline key for the upload but no address. The line lists each variable that is set but empty and each new name whose value is not of that form; with one name it says `holds`.

The build stops before its stages, because a run with a key cannot read its settings:

- `[ONEVIEW] ONEVIEW_URL is not set: a Jenkins administrator sets it once to the address of OneView, for example https://oneview.apps.bbh.com, in Manage Jenkins > System > Global properties > Environment variables`: neither variable holds a value.
- `[ONEVIEW] ONEVIEW_URL is not the address of OneView: a Jenkins administrator writes it as https://<host>[:<port>][/<path>], without a user, password, query or spaces`: `ONEVIEW_URL` holds a value that is not of that form, and `DSO_PORTAL_URL` is not set or empty.
- `[ONEVIEW] ONEVIEW_URL is not set and DSO_PORTAL_URL, its former name, is not the address of OneView: a Jenkins administrator sets ONEVIEW_URL to https://<host>[:<port>][/<path>], without a user, password, query or spaces, in Manage Jenkins > System > Global properties > Environment variables`: `ONEVIEW_URL` is not set or empty, and the value of `DSO_PORTAL_URL` is not of that form.
- `[ONEVIEW] ONEVIEW_URL is not the address of OneView, and neither is DSO_PORTAL_URL, its former name: a Jenkins administrator writes ONEVIEW_URL as https://<host>[:<port>][/<path>], without a user, password, query or spaces`: both are set and neither value is of that form.
- `[ONEVIEW] Agent <agent> cannot read OneView because it runs Windows: set ONEVIEW_AGENT to a Linux or macOS label`: the label of the reading agents led to a Windows agent. The message names `ONEVIEW_AGENT` also when the label came from `DSO_PORTAL_AGENT`; give the variable that is set a label of Linux or macOS agents.

The address is checked before an agent is taken and again on the agent that reads OneView, so the four messages about the address also stop a build whose reading agent sets a value of its own for one of the two variables.

### The page of a pipeline says "No Pipeline Report Uploaded"

The portal holds no report of the latest run of the pipeline. A run with the key of the pipeline in its Jenkinsfile posts it after its stages; see [Execution Report](#execution-report-pipeline-reporthtml). Look in the console of the last build, near its end:

- `[ONEVIEW] Uploading pipeline report to <address>/api/dso/reports for job <job> build <number> with pipeline key <hint>` and `[ONEVIEW] HTTP 201`: the report reached the portal at that address. Check that it is the portal you are looking at and that the hint is the one of the key on the page of the pipeline. The portal does not refuse a report for its key: with a key that is not the active key of a pipeline (a `DSO_PIPELINE_KEY` of the job that was replaced or invalidated) the answer is still 201, and the report is stored with the pipeline only when its Jenkins job belongs to exactly one pipeline; otherwise the answer shows `"pipelineId":null` and no page shows the report.
- `[ONEVIEW] Failed to upload pipeline report to OneView for pipeline key <hint>: <reason>`: the agent that ran the pipeline could not post the report; the build kept its result. Most often that agent does not reach the portal, or the portal did not answer within 60 seconds.
- The upload line ends without `with pipeline key <hint>`: the job sets `DSO_PIPELINE_KEY` or `PIPELINE_KEY`, and the report went to the pipeline of that key only. Remove the variable from the job, and from the global properties of Jenkins if it is set there.
- No `Uploading pipeline report` line: the job uses a release of the library from before the upload with the key of the Jenkinsfile, or its Jenkinsfile has no key.

### The import of a devsecops_config.yaml or config.yaml is refused

The portal names the line and the column of the problem. It also refuses a file that names no project setting, a file larger than 262,144 characters and a file with more than 50 projects. It also refuses several files of which none is named devsecops_config.yaml or config.yaml.

### Saving fails because someone else changed the product

Another user saved the product after you opened it. Reload the page and make your change again.

### Pipeline Monitoring shows no runs

The InfluxDB of the portal is not set, or the pipeline has not run yet. Set it in Library defaults, Portal monitoring, or with `INFLUX_URL`, and check that the service writes its metrics ("Write pipeline metrics to InfluxDB"). A service that runs in the shared job of its repository, but not with the first key, gets no runs of its own: see "One Jenkins job for each repository" in [chapter 8](#8-shared-version-catalogs-and-the-combined-jenkinsfile).

### The AppScan key of a product disappeared after the upgrade

Changeset 031 moved the key to the services. A product without services lost it. Enter the key on the first service of the product.

### A Grafana panel of QM Metrics stays empty or shows "The Grafana panel did not load"

- "Placeholder: no Grafana panel is configured for this chart": the chart has no panel id, no dashboard applies, or the address of the dashboard has no `/d/`. Admin, QM Metrics, Grafana panels shows the reason under the chart; give the panel id and a default quality dashboard of the form `https://<grafana>/d/<uid>/<name>`.
- "The Grafana panel did not load. Grafana did not answer within 15 seconds.": the browser did not reach Grafana in time. Check that the address opens in the same browser, then Retry; Open in Grafana opens the dashboard itself.
- The frame shows the sign-in of Grafana, a refusal, or a panel without data: the frame shows what Grafana answers. The person must be signed in to Grafana and may open the dashboard, Grafana must allow its panels to be embedded in OneView, and the dashboard must have the variable of Admin, QM Metrics, Grafana panels (`apollo_id` by default) and know the Apollo ID of the application. An application without an Apollo ID gets the panel without the variable, so it shows whatever the dashboard shows by default: map the Apollo ID in Admin, QM Metrics, Applications and targets.

### Saving the Grafana panels or the BBH targets answers 409

The Grafana panels and the BBH quality targets are stored in one row with one version. After saving one of them, the other page holds the old version: "Someone else saved the Grafana panels or the BBH quality targets after you opened this page." Nothing was saved. Click Reload (or open the tab again), then make the change again.

### "Request report" is off

The line under the button says why:

- "At least 70% participation is required to request a report.": too few of the invited people have responded; the Overview says how many more responses are needed. Send a reminder, or invite the people who are missing. The threshold is the one of the assessment, copied from the settings when it started.
- "At least 3 responses are required to request a report, so that no single person's answers can be read.": the threshold is reached, but by fewer than three responses (for example two of two invited people). Invite more people and wait for their responses; the minimum is fixed and pending confirmation by the Agile COE ([Open decisions](#open-decisions)).
- "You need the permission Request report for <product>.": by default only a system owner of the product may request the report. Give the person that role, or change the matrix, in Admin, Agile COE, Roles and permissions.
- The assessment is not in progress: a requested assessment must be started first; after the request the button reads "Send the request again".

### A participant lost the personal link

Whoever may manage participants (by default a system owner of the product) opens the product, tab Participants & responses, and clicks Copy link next to the person, then sends it to them; when the browser does not allow copying, the page shows the link to copy by hand. The link is not in the tab Notifications: the stored invitation carries "[personal link, sent only to the participant]". Copy link works only while the assessment is in progress; after the report request the questionnaire is closed and the button says "Personal links work only while the assessment is in progress." Send reminder to everybody pending, or Remind next to the person, sends the link again as well, once delivery works. For a person who has responded the page shows no link: a link takes one response.

### Notifications stay "Recorded, not sent"

`ONEVIEW_AGILE_DELIVERY_URL` is empty, so OneView records the notifications and sends none; Admin, Agile COE, Settings shows "Recorded only". Set the address of the flow ([Settings of QM Metrics and Agile COE](#settings-of-qm-metrics-and-agile-coe)), restart OneView and click "Send a test notification". The answer says Sent, Recorded, not sent, or Failed with the reason, for example "Not sent: the delivery address answered HTTP 500." or "Not sent: the delivery address did not answer in time.". Notifications recorded before are not sent afterwards: send the reminders or the report request again.

In OpenShift the address comes only from the Secret `oneview-agile`; a value put into the ConfigMap is not read by the deployment of `deploy/openshift`. A notification with the detail "Recorded, not sent yet: it is delivered once the action that records it is saved." was recorded, but OneView stopped, or could not store the result, before it was delivered ([Notifications](#notifications)); it is not sent again by itself either.

### The tab Maturity results shows no results

"Results are shown once the report is requested. Requesting the report closes the questionnaire, so nobody can work out one person's answers from changes in the results.": the assessment is still in progress, also when it is Ready for review. Nobody sees results, scores or drafts before the report request, whatever the participation. Request the report once it can be requested ([The 70% rule and the minimum of three responses](#the-70-rule-and-the-minimum-of-three-responses)). A score that reads "Not available to you" needs the permission View results on the product.

### An action on the page of a product answers that the assessment changed

Someone else changed the assessment after the page was loaded, for example started, cancelled or requested the report. OneView saved nothing; the message gives the reason, followed by "The page now shows the current state of the assessment.", and the page shows the current state. Check it and act again if the action still makes sense.

### 403 while viewing Agile COE as another person

The person chosen under View as has no role that allows what you opened, for example a department head on Level 1, which needs View executive dashboard. The page says "You do not have access" with the reason, such as "You need the permission View executive dashboard.", and offers the places the person may open. This is what that person would see. Choose "Administrator (yourself)" or Back to administrator to see everything again, or give the role in Admin, Agile COE, Roles and permissions.

### The sample data did not load, or is not wanted

- Nothing labelled "Sample" appears on a laptop: OneView runs with a profile other than `local`, `ONEVIEW_LIQUIBASE_CONTEXTS` is set to another value, or the checks of changeset 063 found rows of its names, a LOB or pillar of the five business services, or the starting business services or questionnaire changed; then the changesets were marked as run and loaded nothing. Start with an empty data folder and without `ONEVIEW_LIQUIBASE_CONTEXTS` to get it.
- The sample data is not wanted: see [Sample data on the local database](#sample-data-on-the-local-database). RD, QC and production never load it.

### Saves answer 409 "The change violates a database constraint" on the local database

Symptom: on a laptop with the local H2 database, saves that worked a little earlier, for example an invitation, a reminder, a questionnaire response, a test notification or a product, answer 409 "The change violates a database constraint, most likely a duplicate name or key." for every person, and the log shows H2 error 23514 "Check constraint invalid" with the name of a constraint such as `CK_AGL_NOTIFICATION_KIND`. A restart makes them work again.

Cause: H2 2.4.240, the version Spring Boot manages for OneView, ties every check constraint of the form `X IN (...)` (every flag `IN (0, 1)` and every list of values) to the connection that created it. When the pool closes that connection, every insert or update of such a table fails until H2 opens the database again. The pool of the profile `local` keeps its connections for the life of the application (`spring.datasource.hikari.max-lifetime: 0` in `application.yml`), so this happens only when the setting is overridden, for example with `SPRING_DATASOURCE_HIKARI_MAXLIFETIME` or `--spring.datasource.hikari.max-lifetime`; with the default of 30 minutes it happened about half an hour after a start that ran changesets, which every first start on a new folder does. Oracle (`rd`, `qc`, `prod`) is not affected.

What to do: remove the override of `max-lifetime` and start OneView again; the restart alone makes the saves work until the pool closes a connection again. Nothing is lost: the refused saves changed nothing.

### An action answers 409 "Someone else is changing the same record right now"

Symptom: a response, an invitation, a reminder, taking back an invitation, a report request or the request or start of an assessment answers 409 "Someone else is changing the same record right now. Try again in a moment.".

Cause: another action held the same assessment or product at that moment, for example a report request that was generating its drafts, and the database gave up waiting for it. Nothing was changed.

What to do: try again a moment later. When the questionnaire was closed meanwhile, the second try answers with the reason, such as "This assessment no longer takes responses.".

### Notifications stay Recorded with "took longer than 10 seconds to deliver"

Symptom: after an action with many notifications, such as a start or reminders to everybody, some notifications stay Recorded with "Recorded, not sent: the notifications of this action took longer than 10 seconds to deliver, so this one was not tried. Send it again once the flow answers quickly.".

Cause: the flow of `ONEVIEW_AGILE_DELIVERY_URL` answered slowly, and OneView delivers the notifications of one action for at most 10 seconds in all, so that the action answers before the route of OpenShift gives up.

What to do: check that the flow answers quickly (the delivery test in Admin, Agile COE, Settings), then send the reminders, or the report request, again.

## 25. Bitbucket and Jenkins automation

OneView does two things by itself for Self-service, each as a generic user that an administrator sets once in Admin, DevSecOps:

| What | Where it is used | Admin page | Without it |
|------|------------------|------------|------------|
| Reads the sources of a repository in Bitbucket | **Read sources / Autofill** in the Bitbucket section of a service ([chapter 16](#16-read-sources-and-autofill)) | Bitbucket automation | The button is switched off and people enter the settings themselves. |
| Creates Jenkins jobs | **OneView creates the Jenkins jobs** in the Next steps of Self-service ([chapter 4](#step-5-next-steps)) | Jenkins automation | The choice is switched off and people ask their Jenkins administrator for the jobs. |

OneView only reads in Bitbucket. The one thing it creates outside itself is a new Jenkins job, with the folders it is in when Jenkins does not have them yet. It never changes or removes a job that exists.

![Architecture and data flow of the Bitbucket and Jenkins automation](images/pipeline-setup-architecture.png)

### The generic user and its secret

Both pages have the same three fields. The two generic users are separate: each page stores its own, and the same account may be entered on both.

| Field | Meaning |
|-------|---------|
| Generic user | The technical account OneView signs in with. Empty turns the automation off and removes the OIS API key. |
| OIS host | The host of OIS that OneView asks for the secret of the generic user, for example the OIS of the QC environment. A host name, with `:port` when OIS does not listen on 443. |
| OIS API key | The application-to-application (A2A) API key that OIS issued for the secret of the generic user. It is stored, never shown again and never sent back to the browser; leave the field empty to keep the stored key. |

The secret of a generic user is not a field and is stored nowhere. For every call to Bitbucket or Jenkins, OneView fetches it from OIS the way the DevSecOps library fetches its proxy password: `GET https://<OIS host>/service/a2a/v4/Credentials?type=Password` with the header `Authorization: A2A <API key>`, signing in with the client certificate of OneView. The certificate belongs to the deployment of OneView, not to the Admin pages: see [the README](../README.md#bitbucket-and-jenkins-automation).

The tag next to the title of each page says **Ready** or **Not set up**; while something is missing, a note names it: the generic user, the OIS host or the OIS API key. Every save is recorded in the Action history.

### Admin, Bitbucket automation

The generic user needs read access to the repositories whose sources Self-service reads.

**Check the connection** takes the address of a repository, fetches the secret from OIS and reads the repository with it. It changes nothing and says which of the two failed. Save your changes first: the check uses what is stored.

### Admin, Jenkins automation

Besides the generic user, the page holds what every job OneView creates gets:

| Field | Meaning |
|-------|---------|
| Looks for changes | The Jenkins schedule on which a job OneView creates looks for changes, `H/5 * * * *` by default. |
| Library repository, version, Jenkins credential | Optional: the Git repository of the DevSecOps library, its branch or tag (`main` by default) and the Jenkins credential to check it out, for Multibranch Pipeline jobs that carry the library themselves. |

The generic user needs Overall/Read in Jenkins, and Job/Create in the folders where OneView creates jobs.

**Check the connection** fetches the secret from OIS and signs in to the Jenkins whose address you give. It changes nothing and says which of the two failed.

### The Jenkins job OneView creates

- The job gets the name Self-service shows for it, in the folders of that name, for example `DevSecOps/PAYHUB/ledger-security`. Services whose pipelines share a Jenkinsfile get one job, and OneView notes its address on each of their pipelines.
- A **Pipeline** job takes its script from the repository (Pipeline script from SCM, branch and Jenkinsfile path as given, `main` and `Jenkinsfile` when left empty) and has the trigger **Poll SCM** with the schedule of the Jenkins automation: every five minutes by default Jenkins asks the repository whether the branch changed, and builds when it did.
- A **Multibranch Pipeline** job builds every branch of the repository that has the Jenkinsfile. It scans the branches at the interval of the minutes of the same schedule. With the Git repository of the library set in the Jenkins automation, the job carries the DevSecOps library itself, under the name the Jenkinsfile loads; otherwise it uses the library registered in Jenkins, as a Pipeline job always does.
- When Jenkins already has a job of that name in that folder, OneView creates nothing and says so.
- A job that could not be created says why next to its name; the pipelines are saved all the same, and **Try the remaining jobs again** creates only the jobs that are still missing.
- OneView leaves a job to you, and the list says why, when the key of its pipeline is invalidated, when its pipeline already names a Jenkins job by its address, or when its service has no Bitbucket repository.
- The creation of each job is recorded in the Action history as "Created the Jenkins job" with its address.

OneView does not commit the Jenkinsfile: copy it from the Next steps into the repository. The commit is a change of the sources, so it starts the first build of a job that exists.

A Bitbucket webhook is not set up by OneView: polling works on every Jenkins without a plugin. A Jenkins with a Bitbucket webhook plugin can add the webhook trigger to the job afterwards; the job OneView created keeps working.

### When something does not work

| Message | Meaning and what to do |
|---------|------------------------|
| "OneView cannot read Bitbucket repositories by itself yet" or "OneView cannot create Jenkins jobs by itself yet" | An administrator has to complete Admin, Bitbucket automation or Admin, Jenkins automation; the message names what is missing. |
| "Bitbucket refused the generic user ... (HTTP 401)" | Give the generic user read access to the repository, or enter the settings of the service yourself. |
| "Bitbucket has no such repository, or no branch ... in it" | Check the repository URL and the target branch of the service. |
| "must be the address of the repository in Bitbucket" | Give the address as the browser shows it (`https://bitbucket/projects/KEY/repos/name`) or as Git clones it over http (`https://bitbucket/scm/key/name.git`). |
| "Jenkins refused the generic user ... (HTTP 401 or 403)" | Creating a job or a folder needs the Job/Create permission, and Overall/Read to sign in. |
| "Jenkins already has ..." | OneView never changes an existing job. Rename or remove the job in Jenkins, or keep it and use it. |
| "The pipeline has no active key" | Issue a new key on the page of the pipeline first: the Jenkinsfile of the job needs it. |
| "OIS at ... did not give the secret of the generic user (HTTP 401 or 403)" | The API key is wrong, or the certificate of OneView is not registered for it in OIS. |
| "OneView has no OIS certificate" | The deployment of OneView has no SSL bundle `ois`; see the README. |
