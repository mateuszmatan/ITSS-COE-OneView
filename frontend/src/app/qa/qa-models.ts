export type QualityRange = '7d' | '30d' | '90d' | '180d' | '365d';
export type QualityStatus = 'ON_TARGET' | 'NEEDS_ATTENTION' | 'AT_RISK' | 'NO_DATA';
export type QualitySource = 'SAMPLE';
export type QualityChartCategory =
  'TEST_EXECUTION' | 'AUTOMATED_TESTING' | 'MANUAL_TESTING' | 'QUALITY_ISSUES';
export type QualityChart =
  | 'TEST_EXECUTION_TRENDS'
  | 'PASSED_VS_FAILED'
  | 'EXECUTION_HISTORY'
  | 'AUTOMATED_EXECUTIONS'
  | 'AUTOMATION_COVERAGE'
  | 'AUTOMATION_TRENDS'
  | 'MANUAL_EXECUTIONS'
  | 'MANUAL_TEST_CASES'
  | 'MANUAL_TESTING_TRENDS'
  | 'MANUAL_HOURS_SAVED'
  | 'OPEN_DEFECTS'
  | 'DEFECT_SEVERITY'
  | 'DEFECT_TRENDS'
  | 'CODE_QUALITY';
export type DefectSeverity = 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';

export interface QualityTotals {
  applications: number;
  testCases: number;
  testExecutions: number;
  automatedExecutions: number;
  manualExecutions: number;
  passed: number;
  failed: number;
  passRate: number | null;
  automationCoverage: number | null;
  openDefects: number;
  criticalDefects: number;
  manualHoursSaved: number;
  status: QualityStatus;
}

export interface QualityTrendPoint {
  date: string;
  automatedExecutions: number;
  manualExecutions: number;
  passed: number;
  failed: number;
  openDefects: number;
  newDefects: number;
  resolvedDefects: number;
  automationCoverage: number | null;
}

export interface QualityBusinessServiceRow {
  departmentId: number | null;
  name: string;
  lineOfBusiness: string | null;
  totals: QualityTotals;
}

export interface QualityApplicationRow {
  productId: number;
  name: string;
  code: string;
  apolloId: string | null;
  totals: QualityTotals;
}

export interface QualityDashboard {
  range: QualityRange;
  source: QualitySource;
  linesOfBusiness: string[];
  totals: QualityTotals;
  trend: QualityTrendPoint[];
  businessServices: QualityBusinessServiceRow[];
}

export interface QualityBusinessServiceDashboard {
  range: QualityRange;
  source: QualitySource;
  businessService: { departmentId: number; name: string; lineOfBusiness: string | null };
  totals: QualityTotals;
  trend: QualityTrendPoint[];
  applications: QualityApplicationRow[];
}

export interface QualityPanel {
  chart: QualityChart;
  category: QualityChartCategory;
  title: string;
  embedUrl: string | null;
  dashboardUrl: string | null;
}

interface QualityEffectiveTargets {
  coverageTarget: number;
  passRateTarget: number;
  maxCriticalDefects: number;
}

export interface QualityApplicationDashboard {
  range: QualityRange;
  source: QualitySource;
  application: {
    productId: number;
    name: string;
    code: string;
    apolloId: string | null;
    departmentId: number | null;
    departmentName: string | null;
    lineOfBusiness: string | null;
    qaLead: string | null;
    enabled: boolean;
  };
  totals: QualityTotals;
  trend: QualityTrendPoint[];
  defectsBySeverity: { severity: DefectSeverity; count: number }[];
  targets: QualityEffectiveTargets;
  panels: QualityPanel[];
}

export interface QualitySummary {
  source: QualitySource;
  applications: number;
  notSetUp: number;
  automationCoverage: number | null;
  openDefects: number;
  status: QualityStatus;
}

export interface QualityTargets {
  coveragePercent: number | null;
  passRatePercent: number | null;
  maxCriticalDefects: number | null;
}

export interface QualityDefaults {
  targets: QualityTargets;
  version: number | null;
  updatedAt: string | null;
}

export interface QualityDefaultsRequest {
  targets: QualityTargets;
  version: number | null;
}

export interface QualityApplication {
  productId: number;
  code: string;
  name: string;
  apolloId: string | null;
  departmentId: number | null;
  departmentName: string | null;
  lineOfBusiness: string | null;
  enabled: boolean;
  visible: boolean;
  setUp: boolean;
  qaLead: string | null;
  sonarProjectKey: string | null;
  defectProjectKey: string | null;
  dashboardUrl: string | null;
  targets: QualityTargets;
  effectiveTargets: QualityTargets;
  version: number | null;
  updatedAt: string | null;
}

export interface QualityApplicationRequest {
  enabled: boolean;
  visible: boolean;
  qaLead: string | null;
  sonarProjectKey: string | null;
  defectProjectKey: string | null;
  dashboardUrl: string | null;
  targets: QualityTargets;
  version: number | null;
}

export interface QualityBusinessService {
  departmentId: number;
  name: string;
  lineOfBusiness: string | null;
  applicationCount: number;
  version: number | null;
}

export interface QualityBusinessServiceRequest {
  lineOfBusiness: string | null;
  version: number | null;
}

export interface QualityGrafanaPanel {
  chart: QualityChart;
  category: QualityChartCategory;
  title: string;
  panelId: number | null;
  dashboardUrl: string | null;
}

export interface QualityGrafanaSettings {
  dashboardUrl: string | null;
  variable: string | null;
  panels: QualityGrafanaPanel[];
  version: number | null;
}

export interface QualityGrafanaRequest {
  dashboardUrl: string | null;
  variable: string | null;
  panels: { chart: QualityChart; panelId: number | null; dashboardUrl: string | null }[];
  version: number | null;
}

export interface ProductApolloId {
  productId: number;
  apolloId: string | null;
}
