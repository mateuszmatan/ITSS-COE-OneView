export type AssessmentStage =
  'REQUESTED' | 'IN_PROGRESS' | 'REPORT_REQUESTED' | 'UNDER_REVIEW' | 'COMPLETED' | 'CANCELLED';
export type AssessmentStatus =
  | 'NOT_STARTED'
  | 'REQUESTED'
  | 'IN_PROGRESS'
  | 'READY_FOR_REVIEW'
  | 'REPORT_REQUESTED'
  | 'UNDER_REVIEW'
  | 'COMPLETED'
  | 'OVERDUE';
export type AgileRole =
  | 'ADMIN'
  | 'EXECUTIVE'
  | 'DEPARTMENT_HEAD'
  | 'SYSTEM_OWNER'
  | 'TEAM_OWNER'
  | 'TEAM_MEMBER'
  | 'AGILE_COACH';
export type AgilePermission =
  | 'VIEW_EXECUTIVE_DASHBOARD'
  | 'VIEW_DEPARTMENT_DASHBOARD'
  | 'VIEW_PRODUCT'
  | 'VIEW_RESULTS'
  | 'VIEW_REPORTS'
  | 'REQUEST_ASSESSMENT'
  | 'START_ASSESSMENT'
  | 'MANAGE_PARTICIPANTS'
  | 'SEND_REMINDERS'
  | 'REQUEST_REPORT'
  | 'REVIEW_ASSESSMENT'
  | 'MANAGE_METRICS'
  | 'CONFIGURE';
export type Agreement = 'YES' | 'NO' | 'NOT_SURE';
export type NotificationKind =
  | 'ASSESSMENT_REQUEST'
  | 'INVITATION'
  | 'REMINDER'
  | 'THRESHOLD_REACHED'
  | 'REPORT_REQUEST'
  | 'REPORT_UPLOADED'
  | 'DELIVERY_TEST';
export type Delivery = 'RECORDED' | 'SENT' | 'FAILED';
export type DocumentKind = 'XLSX' | 'DOCX' | 'PPTX';
export type MetricStatus = 'NONE' | 'PLANNED' | 'IMPLEMENTED';
export type AgileFramework = 'SCRUM' | 'KANBAN' | 'SAFE' | 'OTHER';
export type AgreementKey = 'TEAM_RESULTS' | 'ORGANIZATION_RESULTS' | 'SHARE_DETAILS';
type QuestionnaireState = 'OPEN' | 'COMPLETED' | 'CLOSED' | 'PREVIEW';
export type DeliveryMode = 'RECORD_ONLY' | 'WEBHOOK';
export type BetterWhen = 'LOWER' | 'HIGHER';

export interface AgileAccess {
  user: { email: string; displayName: string };
  viewingAs: string | null;
  administrator: boolean;
  roles: {
    role: AgileRole;
    pillar: string | null;
    departmentId: number | null;
    departmentName: string | null;
    productId: number | null;
    productName: string | null;
    departmentDashboard: boolean;
  }[];
  executive: boolean;
  configure: boolean;
  people: string[];
}

export interface AgileModel {
  levels: { level: number; name: string; label: string; description: string }[];
  categories: AgileCategory[];
  respondentRoles: string[];
  agreements: { key: AgreementKey; text: string }[];
  pillars: string[];
  frameworks: { key: AgileFramework; label: string }[];
  statuses: { key: AssessmentStatus; label: string }[];
  roles: { key: AgileRole; label: string }[];
  permissions: { key: AgilePermission; label: string; description: string }[];
}

export interface AgileCategory {
  id: number;
  code: string;
  name: string;
  description: string | null;
  position: number;
  active: boolean;
  version: number;
  questions: AgileQuestion[];
}

export interface AgileQuestion {
  id: number;
  categoryId: number;
  code: string;
  title: string;
  shortTitle: string | null;
  help: string | null;
  levels: string[];
  recommendation: string | null;
  teamControlled: boolean;
  position: number;
  active: boolean;
  variants: number;
  version: number;
}

export interface AgileTotals {
  products: number;
  requested: number;
  inProgress: number;
  completed: number;
  overdue: number;
  notStarted: number;
  averageMaturity: number | null;
  maturityLabel: string | null;
  participationRate: number | null;
}

export interface StatusCount {
  status: AssessmentStatus;
  products: number;
}

export interface MaturityCount {
  level: number;
  label: string;
  products: number;
}

export interface CategoryAverage {
  categoryId: number;
  code: string;
  name: string;
  average: number | null;
  comparison: number | null;
}

export interface AgileDepartmentRow {
  departmentId: number | null;
  name: string;
  pillar: string | null;
  totals: AgileTotals;
}

export interface AgilePeriod {
  key: string;
  label: string;
}

export interface AgileExecutiveDashboard {
  period: string;
  periods: AgilePeriod[];
  pillars: string[];
  totals: AgileTotals;
  statusDistribution: StatusCount[];
  categories: CategoryAverage[];
  maturityByDepartment: { departmentId: number | null; name: string; average: number | null }[];
  completionTrend: { month: string; requested: number; completed: number }[];
  departments: AgileDepartmentRow[];
  maturityDistribution: MaturityCount[];
  sample: boolean;
}

export interface AgileProductRow {
  productId: number;
  name: string;
  code: string;
  apolloId: string | null;
  teamName: string | null;
  status: AssessmentStatus;
  assessmentId: number | null;
  invited: number;
  responded: number;
  participationRate: number | null;
  maturity: number | null;
  maturityLabel: string | null;
  preliminary: boolean;
  lastAssessmentOn: string | null;
  nextAssessmentDueOn: string | null;
  permissions: AgilePermission[];
  open: boolean;
}

export interface AgileDepartmentDashboard {
  department: { departmentId: number; name: string; pillar: string | null };
  period: string;
  periods: AgilePeriod[];
  totals: AgileTotals;
  statusDistribution: StatusCount[];
  categories: CategoryAverage[];
  products: AgileProductRow[];
  permissions: AgilePermission[];
  sample: boolean;
}

export interface AgileSummary {
  products: number;
  notTakingPart: number;
  inProgress: number;
  completed: number;
  overdue: number;
  averageMaturity: number | null;
  maturityLabel: string | null;
  sample: boolean;
}

export interface AgileDashboardFilter {
  pillar?: string | null;
  period?: string | null;
  status?: AssessmentStatus | null;
}

export interface AssessmentView {
  id: number;
  productId: number;
  stage: AssessmentStage;
  status: AssessmentStatus;
  requestedAt: string;
  requestedBy: string;
  requestNote: string | null;
  startedAt: string | null;
  startedBy: string | null;
  ownerEmail: string | null;
  dueOn: string | null;
  invitationText: string | null;
  thresholdPercent: number;
  minimumResponses: number;
  invited: number;
  responded: number;
  participationRate: number | null;
  thresholdReached: boolean;
  responsesNeeded: number;
  thresholdReachedAt: string | null;
  reportRequestedAt: string | null;
  reportRequestedBy: string | null;
  reportRecipient: string | null;
  reportNote: string | null;
  reviewStartedAt: string | null;
  reviewer: string | null;
  completedAt: string | null;
  validUntil: string | null;
  cancelledAt: string | null;
  resultsVisible: boolean;
  preliminary: boolean;
  overallScore: number | null;
  overallLabel: string | null;
  satisfaction: number | null;
  reports: number;
  version: number;
}

export interface AgileProductDashboard {
  product: {
    productId: number;
    name: string;
    code: string;
    apolloId: string | null;
    departmentId: number | null;
    departmentName: string | null;
    pillar: string | null;
    enabled: boolean;
    teamName: string | null;
    framework: AgileFramework | null;
    coach: string | null;
    coachEmail: string | null;
    sample: boolean;
  };
  status: AssessmentStatus;
  current: AssessmentView | null;
  history: AssessmentView[];
  nextAssessmentDueOn: string | null;
  settings: {
    participationThreshold: number;
    minimumResponses: number;
    validityMonths: number;
    validityConfirmed: boolean;
    reminderAfterDays: number;
    responseDays: number;
    coachEmail: string | null;
    invitationText: string;
  };
  myQuestionnaire: { token: string; completed: boolean } | null;
  permissions: AgilePermission[];
}

export interface Person {
  email: string;
  name: string | null;
}

export interface Participant {
  id: number;
  email: string;
  name: string | null;
  invitedAt: string;
  completedOn: string | null;
  reminders: number;
  remindedAt: string | null;
  link: string | null;
}

export interface MaturityResults {
  assessmentId: number;
  preliminary: boolean;
  responses: number;
  invited: number;
  overall: number | null;
  overallLabel: string | null;
  satisfaction: number | null;
  satisfactionDistribution: number[];
  categories: {
    categoryId: number;
    code: string;
    name: string;
    average: number | null;
    label: string | null;
    unknownShare: number;
    uncertain: boolean;
    previousAverage: number | null;
    questions: {
      questionId: number;
      code: string;
      title: string;
      shortTitle: string | null;
      average: number | null;
      label: string | null;
      unknownShare: number;
      uncertain: boolean;
      counts: number[];
    }[];
  }[];
  distribution: { level: number; label: string; questions: number }[];
  unknown: { answers: number; total: number; share: number };
  previous: {
    assessmentId: number;
    completedAt: string | null;
    overall: number | null;
    overallLabel: string | null;
  } | null;
  supportTopics: { name: string; count: number; share: number }[];
  comments: { category: string; text: string }[];
  supportTexts: string[];
  uncertainPercent: number;
}

export interface ReportRequestPreview {
  recipient: string | null;
  copyTo: string | null;
  subject: string;
  invited: number;
  responded: number;
  participationRate: number | null;
  documents: { kind: DocumentKind; fileName: string }[];
}

export interface ReportView {
  id: number;
  assessmentId: number;
  fileName: string;
  contentType: string;
  size: number;
  note: string | null;
  uploadedBy: string;
  uploadedAt: string;
}

export interface NotificationView {
  id: number;
  assessmentId: number | null;
  kind: NotificationKind;
  recipient: string;
  copyTo: string | null;
  subject: string;
  body: string;
  attachments: DocumentKind[];
  delivery: Delivery;
  deliveryDetail: string | null;
  createdAt: string;
  createdBy: string | null;
}

export interface StartAssessmentRequest {
  dueOn: string | null;
  ownerEmail: string | null;
  invitationText: string | null;
  participants: Person[];
}

export interface InviteParticipantsRequest {
  participants: Person[];
  message: string | null;
}

export interface InvitedParticipants {
  added: number;
  alreadyInvited: string[];
  participants: Participant[];
}

export interface RemindersSent {
  reminded: number;
}

export interface ReportRequest {
  recipient: string;
  copyTo: string | null;
  subject: string | null;
  note: string | null;
  version: number;
}

export interface AgileDownload {
  fileName: string;
  content: Blob;
}

export interface Questionnaire {
  token: string | null;
  state: QuestionnaireState;
  product: {
    name: string;
    teamName: string | null;
    departmentName: string | null;
    pillar: string | null;
  };
  dueOn: string | null;
  respondentRoles: string[];
  agreements: { key: AgreementKey; text: string }[];
  levels: { level: number; name: string; label: string; description: string }[];
  categories: {
    categoryId: number;
    code: string;
    name: string;
    description: string | null;
    questions: {
      questionId: number;
      code: string;
      title: string;
      help: string | null;
      levels: string[];
    }[];
  }[];
}

export interface MyQuestionnaire {
  token: string;
  productId: number;
  productName: string;
  teamName: string | null;
  departmentName: string | null;
  dueOn: string | null;
}

export interface QuestionnaireResponse {
  roles: string[];
  organization: string | null;
  agreements: {
    TEAM_RESULTS: Agreement;
    ORGANIZATION_RESULTS: Agreement;
    SHARE_DETAILS: Agreement;
  };
  contact: string | null;
  satisfaction: number;
  supportNeeds: string;
  answers: { questionId: number; level: number | null }[];
  comments: { categoryId: number; text: string }[];
}

export interface QuestionnaireSubmitted {
  state: 'COMPLETED';
}

export interface AgileSettings {
  participationThreshold: number;
  minimumResponses: number;
  validityMonths: number;
  validityConfirmed: boolean;
  reminderAfterDays: number;
  responseDays: number;
  coachEmail: string | null;
  portalUrl: string | null;
  invitationText: string;
  delivery: { mode: DeliveryMode };
  version: number | null;
}

export interface AgileSettingsRequest {
  participationThreshold: number;
  validityMonths: number;
  reminderAfterDays: number;
  responseDays: number;
  coachEmail: string | null;
  portalUrl: string | null;
  invitationText: string;
  version: number | null;
}

export interface DeliveryTestResult {
  delivery: Delivery;
  detail: string | null;
}

export interface AgileDepartment {
  departmentId: number;
  name: string;
  pillar: string | null;
  productCount: number;
  version: number | null;
}

export interface AgileDepartmentRequest {
  pillar: string | null;
  version: number | null;
}

export interface AgileApplication {
  productId: number;
  code: string;
  name: string;
  apolloId: string | null;
  departmentId: number | null;
  departmentName: string | null;
  pillar: string | null;
  enabled: boolean;
  setUp: boolean;
  teamName: string | null;
  framework: AgileFramework | null;
  coach: string | null;
  coachEmail: string | null;
  status: AssessmentStatus | null;
  version: number | null;
  updatedAt: string | null;
}

export interface AgileApplicationRequest {
  enabled: boolean;
  teamName: string | null;
  framework: AgileFramework | null;
  coach: string | null;
  coachEmail: string | null;
  version: number | null;
}

export interface ProductApolloId {
  productId: number;
  apolloId: string | null;
}

export interface AgileCategoryRequest {
  code: string;
  name: string;
  description: string | null;
  position: number;
  active: boolean;
  version: number | null;
}

export interface AgileQuestionRequest {
  categoryId: number;
  code: string;
  title: string;
  shortTitle: string | null;
  help: string | null;
  levels: string[];
  recommendation: string | null;
  teamControlled: boolean;
  position: number;
  active: boolean;
  version: number | null;
}

export interface QuestionVariant {
  questionId: number;
  departmentId: number;
  departmentName: string;
  title: string | null;
  help: string | null;
  levels: (string | null)[];
  version: number | null;
}

export interface QuestionVariantRequest {
  title: string | null;
  help: string | null;
  levels: (string | null)[];
  version: number | null;
}

export interface RoleAssignment {
  id: number;
  email: string;
  role: AgileRole;
  pillar: string | null;
  departmentId: number | null;
  departmentName: string | null;
  productId: number | null;
  productName: string | null;
  version: number;
}

export interface RoleAssignmentRequest {
  email: string;
  role: AgileRole;
  pillar: string | null;
  departmentId: number | null;
  productId: number | null;
}

export interface PermissionEntry {
  role: AgileRole;
  permission: AgilePermission;
  allowed: boolean;
}

export interface AgileRoles {
  assignments: RoleAssignment[];
  matrix: { role: AgileRole; permission: AgilePermission; allowed: boolean; byDefault: boolean }[];
}

export interface MetricsCatalogue {
  source: string;
  perspectives: { key: string; name: string; question: string }[];
  categories: { key: string; name: string; categoryCode: string }[];
  efficacy: { key: string; name: string }[];
  families: { key: string; name: string; sections: { title: string; html: string }[] }[];
  metrics: {
    code: string;
    title: string;
    metricName: string | null;
    alternativeNames: string | null;
    family: string | null;
    perspectives: string[];
    perspectiveProposed: boolean;
    efficacy: string | null;
    categories: string[];
    levels: string | null;
    description: {
      why: string;
      level: string;
      category: string;
      use: string;
      measure: string;
      source: string;
      interpretation: string;
      risks: string;
      antiPatterns: string;
      other: string;
      examples: string;
    };
    appendix: { title: string; html: string } | null;
  }[];
}

export interface MetricUse {
  metricCode: string;
  status: MetricStatus;
  owner: string | null;
  implementedSince: string | null;
  notes: string | null;
  unit: string | null;
  target: number | null;
  betterWhen: BetterWhen | null;
  evidence: { label: string | null; url: string }[];
  measurements: { date: string; value: number }[];
  version: number | null;
  updatedAt: string | null;
}

export interface MetricUseRequest {
  status: MetricStatus;
  owner: string | null;
  implementedSince: string | null;
  notes: string | null;
  unit: string | null;
  target: number | null;
  betterWhen: BetterWhen | null;
  evidence: { label: string | null; url: string }[];
  version: number | null;
}
