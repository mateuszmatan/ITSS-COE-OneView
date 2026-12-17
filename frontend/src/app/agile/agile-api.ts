import { HttpClient, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { ContextScope, scopeParams } from '@common/context/oneview-context';
import {
  AgileAccess,
  AgileApplication,
  AgileApplicationRequest,
  AgileCategory,
  AgileCategoryRequest,
  AgileDashboardFilter,
  AgileDepartment,
  AgileDepartmentDashboard,
  AgileDepartmentRequest,
  AgileDownload,
  AgileExecutiveDashboard,
  AgileModel,
  AgileProductDashboard,
  AgileQuestion,
  AgileQuestionRequest,
  AgileRoles,
  AgileSettings,
  AgileSettingsRequest,
  AgileSummary,
  AssessmentView,
  DeliveryTestResult,
  DocumentKind,
  InviteParticipantsRequest,
  InvitedParticipants,
  MaturityResults,
  MetricUse,
  MetricUseRequest,
  MetricsCatalogue,
  MyQuestionnaire,
  NotificationView,
  Participant,
  PermissionEntry,
  ProductApolloId,
  QuestionVariant,
  QuestionVariantRequest,
  Questionnaire,
  QuestionnaireResponse,
  QuestionnaireSubmitted,
  RemindersSent,
  ReportRequest,
  ReportRequestPreview,
  ReportView,
  RoleAssignment,
  RoleAssignmentRequest,
  StartAssessmentRequest,
} from './agile-models';

const BASE = '/api/agile';

function filterParams(filter: AgileDashboardFilter = {}): Record<string, string> {
  const params: Record<string, string> = {};
  if (filter.pillar) {
    params['pillar'] = filter.pillar;
  }
  if (filter.period) {
    params['period'] = filter.period;
  }
  if (filter.status) {
    params['status'] = filter.status;
  }
  return params;
}

export function fileNameOf(disposition: string | null | undefined, fallback: string): string {
  if (!disposition) {
    return fallback;
  }
  const encoded = /filename\*\s*=\s*(?:UTF-8|utf-8)''([^;]+)/.exec(disposition)?.[1];
  if (encoded) {
    try {
      return decodeURIComponent(encoded.trim()) || fallback;
    } catch {
      return fallback;
    }
  }
  const quoted = /filename\s*=\s*"((?:[^"\\]|\\.)*)"/.exec(disposition)?.[1];
  if (quoted !== undefined) {
    return quoted.replace(/\\(.)/g, '$1') || fallback;
  }
  return /filename\s*=\s*([^;]+)/.exec(disposition)?.[1]?.trim() || fallback;
}

function download(fallback: string) {
  return map((response: HttpResponse<Blob>): AgileDownload => ({
    fileName: fileNameOf(response.headers.get('Content-Disposition'), fallback),
    content: response.body ?? new Blob(),
  }));
}

@Injectable({ providedIn: 'root' })
export class AgileApi {
  private readonly http = inject(HttpClient);

  access(): Observable<AgileAccess> {
    return this.http.get<AgileAccess>(`${BASE}/access`);
  }

  model(): Observable<AgileModel> {
    return this.http.get<AgileModel>(`${BASE}/model`);
  }

  summary(scope?: ContextScope | null): Observable<AgileSummary> {
    return this.http.get<AgileSummary>(`${BASE}/summary`, { params: scopeParams(scope) });
  }

  dashboard(filter?: AgileDashboardFilter): Observable<AgileExecutiveDashboard> {
    return this.http.get<AgileExecutiveDashboard>(`${BASE}/dashboard`, {
      params: filterParams(filter),
    });
  }

  department(
    departmentId: number,
    filter?: Omit<AgileDashboardFilter, 'pillar'>,
  ): Observable<AgileDepartmentDashboard> {
    return this.http.get<AgileDepartmentDashboard>(
      `${BASE}/dashboard/departments/${departmentId}`,
      { params: filterParams({ period: filter?.period, status: filter?.status }) },
    );
  }

  product(productId: number): Observable<AgileProductDashboard> {
    return this.http.get<AgileProductDashboard>(`${BASE}/products/${productId}`);
  }

  requestAssessment(productId: number, note: string | null): Observable<AssessmentView> {
    return this.http.post<AssessmentView>(`${BASE}/products/${productId}/assessments`, { note });
  }

  startAssessment(productId: number, request: StartAssessmentRequest): Observable<AssessmentView> {
    return this.http.post<AssessmentView>(
      `${BASE}/products/${productId}/assessments/start`,
      request,
    );
  }

  participants(assessmentId: number): Observable<Participant[]> {
    return this.http.get<Participant[]>(`${BASE}/assessments/${assessmentId}/participants`);
  }

  inviteParticipants(
    assessmentId: number,
    request: InviteParticipantsRequest,
  ): Observable<InvitedParticipants> {
    return this.http.post<InvitedParticipants>(
      `${BASE}/assessments/${assessmentId}/participants`,
      request,
    );
  }

  removeParticipant(assessmentId: number, participantId: number): Observable<void> {
    return this.http.delete<void>(
      `${BASE}/assessments/${assessmentId}/participants/${participantId}`,
    );
  }

  sendReminders(
    assessmentId: number,
    participantIds: number[] | null = null,
  ): Observable<RemindersSent> {
    return this.http.post<RemindersSent>(`${BASE}/assessments/${assessmentId}/reminders`, {
      participantIds,
    });
  }

  results(assessmentId: number): Observable<MaturityResults> {
    return this.http.get<MaturityResults>(`${BASE}/assessments/${assessmentId}/results`);
  }

  reportRequestPreview(assessmentId: number): Observable<ReportRequestPreview> {
    return this.http.get<ReportRequestPreview>(
      `${BASE}/assessments/${assessmentId}/report-request/preview`,
    );
  }

  requestReport(assessmentId: number, request: ReportRequest): Observable<AssessmentView> {
    return this.http.post<AssessmentView>(
      `${BASE}/assessments/${assessmentId}/report-request`,
      request,
    );
  }

  document(assessmentId: number, kind: DocumentKind): Observable<AgileDownload> {
    const type = kind.toLowerCase();
    return this.http
      .get(`${BASE}/assessments/${assessmentId}/documents/${type}`, {
        observe: 'response',
        responseType: 'blob',
      })
      .pipe(download(`agile-maturity-assessment-${assessmentId}.${type}`));
  }

  startReview(assessmentId: number, version: number): Observable<AssessmentView> {
    return this.http.post<AssessmentView>(`${BASE}/assessments/${assessmentId}/review`, {
      version,
    });
  }

  reports(assessmentId: number): Observable<ReportView[]> {
    return this.http.get<ReportView[]>(`${BASE}/assessments/${assessmentId}/reports`);
  }

  uploadReport(
    assessmentId: number,
    file: File,
    note: string | null = null,
  ): Observable<ReportView> {
    const form = new FormData();
    form.append('file', file, file.name);
    if (note) {
      form.append('note', note);
    }
    return this.http.post<ReportView>(`${BASE}/assessments/${assessmentId}/reports`, form);
  }

  reportContent(reportId: number): Observable<AgileDownload> {
    return this.http
      .get(`${BASE}/reports/${reportId}/content`, { observe: 'response', responseType: 'blob' })
      .pipe(download(`agile-maturity-report-${reportId}`));
  }

  cancelAssessment(assessmentId: number, version: number): Observable<AssessmentView> {
    return this.http.post<AssessmentView>(`${BASE}/assessments/${assessmentId}/cancel`, {
      version,
    });
  }

  notifications(productId: number): Observable<NotificationView[]> {
    return this.http.get<NotificationView[]>(`${BASE}/products/${productId}/notifications`);
  }

  questionnairePreview(productId: number): Observable<Questionnaire> {
    return this.http.get<Questionnaire>(`${BASE}/products/${productId}/questionnaire`);
  }

  questionnaire(token: string): Observable<Questionnaire> {
    return this.http.get<Questionnaire>(`${BASE}/questionnaires/${encodeURIComponent(token)}`);
  }

  myQuestionnaires(): Observable<MyQuestionnaire[]> {
    return this.http.get<MyQuestionnaire[]>(`${BASE}/questionnaires/mine`);
  }

  submitQuestionnaire(
    token: string,
    response: QuestionnaireResponse,
  ): Observable<QuestionnaireSubmitted> {
    return this.http.post<QuestionnaireSubmitted>(
      `${BASE}/questionnaires/${encodeURIComponent(token)}/responses`,
      response,
    );
  }

  settings(): Observable<AgileSettings> {
    return this.http.get<AgileSettings>(`${BASE}/settings`);
  }

  changeSettings(request: AgileSettingsRequest): Observable<AgileSettings> {
    return this.http.put<AgileSettings>(`${BASE}/settings`, request);
  }

  testDelivery(recipient: string): Observable<DeliveryTestResult> {
    return this.http.post<DeliveryTestResult>(`${BASE}/settings/delivery-test`, { recipient });
  }

  departments(): Observable<AgileDepartment[]> {
    return this.http.get<AgileDepartment[]>(`${BASE}/departments`);
  }

  changeDepartment(
    departmentId: number,
    request: AgileDepartmentRequest,
  ): Observable<AgileDepartment> {
    return this.http.put<AgileDepartment>(`${BASE}/departments/${departmentId}`, request);
  }

  applications(): Observable<AgileApplication[]> {
    return this.http.get<AgileApplication[]>(`${BASE}/applications`);
  }

  application(productId: number): Observable<AgileApplication> {
    return this.http.get<AgileApplication>(`${BASE}/applications/${productId}`);
  }

  changeApplication(
    productId: number,
    request: AgileApplicationRequest,
  ): Observable<AgileApplication> {
    return this.http.put<AgileApplication>(`${BASE}/applications/${productId}`, request);
  }

  changeApolloId(productId: number, apolloId: string | null): Observable<ProductApolloId> {
    return this.http.put<ProductApolloId>(`/api/products/${productId}/apollo-id`, { apolloId });
  }

  createCategory(request: AgileCategoryRequest): Observable<AgileCategory> {
    return this.http.post<AgileCategory>(`${BASE}/categories`, request);
  }

  changeCategory(id: number, request: AgileCategoryRequest): Observable<AgileCategory> {
    return this.http.put<AgileCategory>(`${BASE}/categories/${id}`, request);
  }

  deleteCategory(id: number): Observable<void> {
    return this.http.delete<void>(`${BASE}/categories/${id}`);
  }

  createQuestion(request: AgileQuestionRequest): Observable<AgileQuestion> {
    return this.http.post<AgileQuestion>(`${BASE}/questions`, request);
  }

  changeQuestion(id: number, request: AgileQuestionRequest): Observable<AgileQuestion> {
    return this.http.put<AgileQuestion>(`${BASE}/questions/${id}`, request);
  }

  deleteQuestion(id: number): Observable<void> {
    return this.http.delete<void>(`${BASE}/questions/${id}`);
  }

  variants(questionId: number): Observable<QuestionVariant[]> {
    return this.http.get<QuestionVariant[]>(`${BASE}/questions/${questionId}/variants`);
  }

  changeVariant(
    questionId: number,
    departmentId: number,
    request: QuestionVariantRequest,
  ): Observable<QuestionVariant> {
    return this.http.put<QuestionVariant>(
      `${BASE}/questions/${questionId}/variants/${departmentId}`,
      request,
    );
  }

  deleteVariant(questionId: number, departmentId: number): Observable<void> {
    return this.http.delete<void>(`${BASE}/questions/${questionId}/variants/${departmentId}`);
  }

  roles(): Observable<AgileRoles> {
    return this.http.get<AgileRoles>(`${BASE}/roles`);
  }

  assignRole(request: RoleAssignmentRequest): Observable<RoleAssignment> {
    return this.http.post<RoleAssignment>(`${BASE}/roles/assignments`, request);
  }

  changeAssignment(
    id: number,
    request: RoleAssignmentRequest,
    version: number,
  ): Observable<RoleAssignment> {
    return this.http.put<RoleAssignment>(`${BASE}/roles/assignments/${id}`, {
      ...request,
      version,
    });
  }

  removeAssignment(id: number): Observable<void> {
    return this.http.delete<void>(`${BASE}/roles/assignments/${id}`);
  }

  changeMatrix(entries: PermissionEntry[]): Observable<AgileRoles> {
    return this.http.put<AgileRoles>(`${BASE}/roles/matrix`, { entries });
  }

  metricsCatalogue(): Observable<MetricsCatalogue> {
    return this.http.get<MetricsCatalogue>(`${BASE}/metrics/catalogue`);
  }

  metrics(productId: number): Observable<MetricUse[]> {
    return this.http.get<MetricUse[]>(`${BASE}/products/${productId}/metrics`);
  }

  changeMetric(
    productId: number,
    metricCode: string,
    request: MetricUseRequest,
  ): Observable<MetricUse> {
    return this.http.put<MetricUse>(this.metricUrl(productId, metricCode), request);
  }

  recordMeasurement(
    productId: number,
    metricCode: string,
    date: string,
    value: number,
  ): Observable<MetricUse> {
    return this.http.put<MetricUse>(
      `${this.metricUrl(productId, metricCode)}/measurements/${date}`,
      { value },
    );
  }

  deleteMeasurement(productId: number, metricCode: string, date: string): Observable<MetricUse> {
    return this.http.delete<MetricUse>(
      `${this.metricUrl(productId, metricCode)}/measurements/${date}`,
    );
  }

  private metricUrl(productId: number, metricCode: string): string {
    return `${BASE}/products/${productId}/metrics/${encodeURIComponent(metricCode)}`;
  }
}
