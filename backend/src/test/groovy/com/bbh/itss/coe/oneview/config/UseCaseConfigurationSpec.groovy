package com.bbh.itss.coe.oneview.config

import com.bbh.itss.coe.oneview.application.UseCase
import com.bbh.itss.coe.oneview.application.actionlog.port.out.ActionLogRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileAccessRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileDashboardRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileMetricRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileModelRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AgileRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentDocumentPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentLookupPort
import com.bbh.itss.coe.oneview.application.agile.port.out.AssessmentRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.MetricsCataloguePort
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationDeliveryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.NotificationRepositoryPort
import com.bbh.itss.coe.oneview.application.agile.port.out.ReportRepositoryPort
import com.bbh.itss.coe.oneview.application.automation.port.out.GenericUserSecretPort
import com.bbh.itss.coe.oneview.application.qa.port.out.QualityMetricsPort
import com.bbh.itss.coe.oneview.application.qa.port.out.QualityRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.in.ProductsUseCase
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentRepositoryPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.DepartmentUsagePort
import com.bbh.itss.coe.oneview.application.catalog.port.out.PipelineCountsPort
import com.bbh.itss.coe.oneview.application.catalog.port.out.ProductRepositoryPort
import com.bbh.itss.coe.oneview.application.monitoring.port.in.MonitorPipelinesUseCase
import com.bbh.itss.coe.oneview.application.monitoring.port.out.DashboardLinksPort
import com.bbh.itss.coe.oneview.application.monitoring.port.out.PipelineRunsPort
import com.bbh.itss.coe.oneview.application.bitbucket.port.in.PullRequestDecorationsUseCase
import com.bbh.itss.coe.oneview.application.bitbucket.port.out.BitbucketAutomationRepositoryPort
import com.bbh.itss.coe.oneview.application.bitbucket.port.out.PullRequestDecorationPort
import com.bbh.itss.coe.oneview.application.discovery.port.out.BitbucketRepositoryPort
import com.bbh.itss.coe.oneview.application.jenkins.port.out.JenkinsAutomationRepositoryPort
import com.bbh.itss.coe.oneview.application.jenkins.port.out.JenkinsPort
import com.bbh.itss.coe.oneview.application.pipeline.port.in.PipelinesUseCase
import com.bbh.itss.coe.oneview.application.pipeline.port.out.PipelineRepositoryPort
import com.bbh.itss.coe.oneview.application.report.port.out.PipelineReportPort
import com.bbh.itss.coe.oneview.application.settings.port.in.ManageGlobalSettingsUseCase
import com.bbh.itss.coe.oneview.application.settings.port.in.ManageServiceTemplateUseCase
import com.bbh.itss.coe.oneview.application.settings.port.out.GlobalSettingsRepositoryPort
import com.bbh.itss.coe.oneview.application.settings.port.out.ServiceTemplateRepositoryPort
import com.bbh.itss.coe.oneview.domain.bitbucket.PrDecorationRequest
import com.bbh.itss.coe.oneview.domain.bitbucket.PullRequestDecoration
import com.bbh.itss.coe.oneview.domain.monitoring.LatestRuns
import com.bbh.itss.coe.oneview.domain.pipeline.KeyGenerator
import com.bbh.itss.coe.oneview.domain.settings.GlobalSettings
import com.bbh.itss.coe.oneview.domain.settings.GlobalSettingsValues
import com.bbh.itss.coe.oneview.domain.settings.Scanner
import com.bbh.itss.coe.oneview.domain.shared.InvalidRequestException
import com.bbh.itss.coe.oneview.support.Fixtures
import com.bbh.itss.coe.oneview.support.RecordingTransactionManager
import org.springframework.aop.framework.Advised
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration
import org.springframework.context.ApplicationContext
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.interceptor.TransactionInterceptor
import spock.lang.Specification

import java.time.Clock
import java.time.Instant
import java.util.function.Supplier

import static com.bbh.itss.coe.oneview.domain.settings.GlobalSettingsValues.bbhDefaults
import static com.bbh.itss.coe.oneview.domain.settings.Scanner.SAST
import static com.bbh.itss.coe.oneview.support.CatalogFixtures.copy
import static com.bbh.itss.coe.oneview.support.RecordingTransactionManager.transactionState
import static java.time.Clock.systemUTC
import static java.time.Instant.EPOCH
import static org.springframework.aop.support.AopUtils.isAopProxy

class UseCaseConfigurationSpec extends Specification {

    def transactions = new RecordingTransactionManager()
    List<String> calls = []
    GlobalSettings stored = new GlobalSettings(bbhDefaults(), 1, Instant.parse('2026-10-04T12:00:00Z'))
    def repository = [load: { -> calls << 'load ' + transactionState(); Optional.ofNullable(stored) },
                      save: { GlobalSettings settings ->
                          calls << 'save ' + transactionState()
                          stored = new GlobalSettings(settings.values(), settings.version() + 1, EPOCH)
                      }] as GlobalSettingsRepositoryPort
    def bbh = bbhDefaults()
    ProductRepositoryPort products = Mock()
    DepartmentRepositoryPort departments = Mock()
    DepartmentUsagePort departmentUsage = Mock()
    PipelineCountsPort pipelineCounts = Mock()
    PipelineRepositoryPort pipelines = Mock()
    PipelineRunsPort runs = Mock()
    DashboardLinksPort dashboards = Mock()
    ServiceTemplateRepositoryPort templates = Mock()
    ActionLogRepositoryPort actionLogs = Mock()
    PipelineReportPort reports = Mock()
    BitbucketRepositoryPort bitbucketRepository = Mock()
    PullRequestDecorationPort decorations = Mock()
    QualityRepositoryPort quality = Mock()
    QualityMetricsPort qualityMetrics = Mock()
    AgileRepositoryPort agile = Mock()
    AgileAccessRepositoryPort agileRoles = Mock()
    AgileModelRepositoryPort agileModel = Mock()
    AssessmentLookupPort agileAssessments = Mock()
    NotificationDeliveryPort agileDelivery = Mock()
    AssessmentRepositoryPort agileAssessmentRecords = Mock()
    NotificationRepositoryPort agileNotifications = Mock()
    ReportRepositoryPort agileReports = Mock()
    AssessmentDocumentPort agileDocuments = Mock()
    AgileMetricRepositoryPort agileMetrics = Mock()
    MetricsCataloguePort agileCatalogue = Mock()
    AgileDashboardRepositoryPort agileDashboards = Mock()
    JenkinsAutomationRepositoryPort jenkinsAutomation = Mock()
    BitbucketAutomationRepositoryPort bitbucketAutomation = Mock()
    GenericUserSecretPort secrets = Mock()
    JenkinsPort jenkins = Mock()

    def runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AopAutoConfiguration, TransactionAutoConfiguration))
            .withUserConfiguration(UseCaseConfiguration)
            .withBean(PlatformTransactionManager, { transactions } as Supplier<PlatformTransactionManager>)
            .withBean(GlobalSettingsRepositoryPort, { repository } as Supplier<GlobalSettingsRepositoryPort>)
            .withBean(ProductRepositoryPort, { products } as Supplier<ProductRepositoryPort>)
            .withBean(DepartmentRepositoryPort, { departments } as Supplier<DepartmentRepositoryPort>)
            .withBean(DepartmentUsagePort, { departmentUsage } as Supplier<DepartmentUsagePort>)
            .withBean(PipelineCountsPort, { pipelineCounts } as Supplier<PipelineCountsPort>)
            .withBean(PipelineRepositoryPort, { pipelines } as Supplier<PipelineRepositoryPort>)
            .withBean(PipelineRunsPort, { runs } as Supplier<PipelineRunsPort>)
            .withBean(DashboardLinksPort, { dashboards } as Supplier<DashboardLinksPort>)
            .withBean(ServiceTemplateRepositoryPort, { templates } as Supplier<ServiceTemplateRepositoryPort>)
            .withBean(ActionLogRepositoryPort, { actionLogs } as Supplier<ActionLogRepositoryPort>)
            .withBean(PipelineReportPort, { reports } as Supplier<PipelineReportPort>)
            .withBean(BitbucketRepositoryPort, { bitbucketRepository } as Supplier<BitbucketRepositoryPort>)
            .withBean(PullRequestDecorationPort, { decorations } as Supplier<PullRequestDecorationPort>)
            .withBean(QualityRepositoryPort, { quality } as Supplier<QualityRepositoryPort>)
            .withBean(QualityMetricsPort, { qualityMetrics } as Supplier<QualityMetricsPort>)
            .withBean(AgileRepositoryPort, { agile } as Supplier<AgileRepositoryPort>)
            .withBean(AgileAccessRepositoryPort, { agileRoles } as Supplier<AgileAccessRepositoryPort>)
            .withBean(AgileModelRepositoryPort, { agileModel } as Supplier<AgileModelRepositoryPort>)
            .withBean(AssessmentLookupPort, { agileAssessments } as Supplier<AssessmentLookupPort>)
            .withBean(NotificationDeliveryPort, { agileDelivery } as Supplier<NotificationDeliveryPort>)
            .withBean(AssessmentRepositoryPort, { agileAssessmentRecords } as Supplier<AssessmentRepositoryPort>)
            .withBean(NotificationRepositoryPort, { agileNotifications } as Supplier<NotificationRepositoryPort>)
            .withBean(ReportRepositoryPort, { agileReports } as Supplier<ReportRepositoryPort>)
            .withBean(AssessmentDocumentPort, { agileDocuments } as Supplier<AssessmentDocumentPort>)
            .withBean(AgileMetricRepositoryPort, { agileMetrics } as Supplier<AgileMetricRepositoryPort>)
            .withBean(MetricsCataloguePort, { agileCatalogue } as Supplier<MetricsCataloguePort>)
            .withBean(AgileDashboardRepositoryPort, { agileDashboards } as Supplier<AgileDashboardRepositoryPort>)
            .withBean(JenkinsAutomationRepositoryPort, { jenkinsAutomation } as Supplier<JenkinsAutomationRepositoryPort>)
            .withBean(BitbucketAutomationRepositoryPort,
                    { bitbucketAutomation } as Supplier<BitbucketAutomationRepositoryPort>)
            .withBean(GenericUserSecretPort, { secrets } as Supplier<GenericUserSecretPort>)
            .withBean(JenkinsPort, { jenkins } as Supplier<JenkinsPort>)
            .withBean(KeyGenerator, { { -> 'key' } as KeyGenerator } as Supplier<KeyGenerator>)
            .withBean(Clock, { systemUTC() } as Supplier<Clock>)

    def "every use case of the application layer is a bean behind a transactional proxy"() {
        expect:
        runner.run { ApplicationContext context ->
            def useCases = context.getBeansWithAnnotation(UseCase)
            assert useCases.keySet() == ['globalSettingsService', 'productCatalogService', 'departmentService',
                                         'pipelineService', 'pipelineConfigService', 'pipelineMonitoringService',
                                         'monitoringTargetsService', 'serviceTemplateService', 'actionLogService',
                                         'pipelineReportService', 'sammMaturityService', 'inspectSourcesService',
                                         'pullRequestDecorationService', 'qualityManagementService',
                                         'qualityDashboardService', 'apolloIdService',
                                         'agileAccessService', 'agileConfigurationService',
                                         'agileModelService', 'agileAssessmentService',
                                         'agileQuestionnaireService', 'agileReportService',
                                         'agileDashboardService', 'agileMetricsService',
                                         'agileDeliveryService',
                                         'jenkinsAutomationService',
                                         'jenkinsJobService', 'bitbucketAutomationService'] as Set
            useCases.values().each { useCase ->
                assert isAopProxy(useCase)
                assert (useCase as Advised).advisors*.advice.any { it instanceof TransactionInterceptor }
            }
        }
    }

    def "reading the settings runs read-only and creating them at start-up runs read-write"() {
        given:
        stored = existing

        when:
        runner.run { ApplicationContext context -> context.getBean(ManageGlobalSettingsUseCase)."$method"() }

        then:
        transactions.log == ['begin ' + mode, 'commit']
        calls == expected

        where:
        method         | existing                     || mode        | expected
        'current'      | GlobalSettings.bbhDefaults() || 'read-only'  | ['load read-only']
        'ensureExists' | null                         || 'read-write' | ['load read-write', 'save read-write']
    }

    def "a change is saved in one read-write transaction"() {
        when:
        runner.run { ApplicationContext context ->
            context.getBean(ManageGlobalSettingsUseCase).update(1L,
                    bbh.withPlatform(bbh.platform().withJenkinsUrl('https://jenkins.bbh.com')))
        }

        then:
        transactions.log == ['begin read-write', 'commit']
        calls == ['load read-write', 'save read-write']
        stored.jenkinsUrl() == 'https://jenkins.bbh.com'
    }

    def "a domain exception rolls the transaction back: #reason"() {
        given:
        Throwable failure = null

        when:
        runner.run { ApplicationContext context ->
            try {
                context.getBean(ManageGlobalSettingsUseCase).update(version, values)
            } catch (RuntimeException e) {
                failure = e
            }
        }

        then:
        exception.isInstance(failure)
        transactions.log == ['begin read-write', 'rollback']
        calls == ['load read-write']

        where:
        reason                   | version | values             || exception
        'a concurrent change'    | 0L      | bbhDefaults()      || IllegalStateException
        'a broken business rule' | 1L      | withoutLimit(SAST) || InvalidRequestException
    }

    def "the monitoring pages query InfluxDB with no transaction and no database connection of their own"() {
        given:
        def influx = { String query, Object answer -> calls << query + ' ' + transactionState(); answer }
        runs.configured(_) >> true
        runs.ping(_) >> { influx('ping', null) }
        runs.latestRuns(*_) >> { influx('latest runs', LatestRuns.none()) }
        runs.recentRuns(*_) >> { influx('recent runs', []) }
        runs.doraPoints(*_) >> { influx('DORA points', [:]) }
        dashboards.dashboards(*_) >> []
        def product = Fixtures.product(id: 5L, services: [[id: 10L, name: 'gui']])
        def pipeline = Fixtures.pipeline(id: 20L, productId: 5L, serviceId: 10L)

        when:
        runner.run { ApplicationContext context ->
            context.getBean(MonitorPipelinesUseCase).status()
            context.getBean(MonitorPipelinesUseCase).overview()
            context.getBean(MonitorPipelinesUseCase).pipeline(20L, '30d')
        }

        then: 'only the short reads of the settings and the catalogue run in a transaction, the InfluxDB queries do not'
        transactions.log == ['begin read-only', 'begin read-only', 'commit', 'commit'] * 3
        calls == ['load read-only', 'ping without transaction', 'load read-only', 'latest runs without transaction',
                  'load read-only', 'recent runs without transaction', 'DORA points without transaction',
                  'latest runs without transaction']
        1 * products.findAll() >> [product]
        1 * pipelines.findAll() >> [pipeline]
        1 * products.load(5L) >> Optional.of(product)
        1 * pipelines.load(20L) >> Optional.of(pipeline)
        2 * pipelines.sharedMetricsTags() >> ([] as Set)
    }

    def "the catalog, pipeline and service template queries run in read-only transactions, also when they read the settings"() {
        when:
        runner.run { ApplicationContext context ->
            context.getBean(ProductsUseCase).list(null)
            context.getBean(PipelinesUseCase).listForProduct(5L)
            context.getBean(ManageServiceTemplateUseCase).current()
        }

        then:
        transactions.log == ['begin read-only', 'commit', 'begin read-only', 'begin read-only', 'commit', 'commit',
                             'begin read-only', 'commit']
        1 * templates.load() >> Optional.empty()
        1 * products.servicesPerProduct() >> [:]
        1 * pipelineCounts.pipelinesPerProduct() >> [:]
        1 * pipelineCounts.activePipelinesPerProduct() >> [:]
        1 * products.summaries() >> []
        1 * products.load(5L) >> Optional.of(Fixtures.product(id: 5L))
        1 * pipelines.findByProductId(5L) >> []
    }

    def "a reported pull request decoration is recorded read-write and the decorations of a pipeline are read read-only"() {
        given:
        def request = new PrDecorationRequest('https://bitbucket.bbh.com/projects/CERT/repos/gui', '12', null, null,
                null, [], null, 'key', 'CERT/gui', 42L, null, null, null, 'BRANCH', null, null, null, 2, 1, null, null,
                null)

        when:
        runner.run { ApplicationContext context ->
            def useCase = context.getBean(PullRequestDecorationsUseCase)
            useCase.record(request)
            useCase.recent(20L, 20)
        }

        then:
        transactions.log == ['begin read-write', 'commit', 'begin read-only', 'commit']
        1 * reports.findPipelineOfRun('key', 'CERT/gui') >> Optional.of(20L)
        1 * decorations.save({ it.pipelineId() == 20L }) >> { PullRequestDecoration decoration -> decoration }
        1 * pipelines.load(20L) >> Optional.of(Fixtures.pipeline(id: 20L, productId: 5L, serviceId: 10L))
        1 * decorations.findRecentByPipelineId(20L, 20) >> []
    }

    private static GlobalSettingsValues withoutLimit(Scanner scanner) {
        def bbh = bbhDefaults()
        copy(bbh, limits: bbh.limits().findAll { it.key != scanner })
    }
}
