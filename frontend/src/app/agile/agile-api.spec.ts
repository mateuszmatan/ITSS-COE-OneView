import { HttpHeaders, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Observable } from 'rxjs';
import {
  agileAccess,
  agileApplication,
  agileCategory,
  agileDepartment,
  agileDepartmentDashboard,
  agileExecutiveDashboard,
  agileModel,
  agileProductDashboard,
  agileQuestion,
  agileRoles,
  agileSettings,
  agileSummary,
  assessmentView,
  maturityResults,
  metricUse,
  metricsCatalogue,
  myQuestionnaire,
  notificationView,
  participant,
  questionVariant,
  questionnaire,
  questionnaireResponse,
  reportRequestPreview,
  reportView,
  roleAssignment,
} from '../testing/fixtures';
import { AgileApi, fileNameOf } from './agile-api';
import {
  AgileApplicationRequest,
  AgileCategoryRequest,
  AgileDownload,
  AgileQuestionRequest,
  AgileSettingsRequest,
  MetricUseRequest,
  QuestionVariantRequest,
  ReportRequest,
  RoleAssignmentRequest,
  StartAssessmentRequest,
} from './agile-models';

describe('AgileApi', () => {
  let api: AgileApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(AgileApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function read<T>(call: Observable<T>, url: string, body: T): void {
    let answer: T | undefined;
    call.subscribe((value) => (answer = value));
    const request = http.expectOne(url);
    expect(request.request.method).toBe('GET');
    request.flush(body as object);
    expect(answer).toEqual(body);
  }

  function sent<T>(
    call: Observable<T>,
    method: 'POST' | 'PUT' | 'DELETE',
    url: string,
    body: unknown,
    answer: T,
  ): void {
    let received: T | undefined;
    call.subscribe((value) => (received = value));
    const request = http.expectOne(url);
    expect(request.request.method).toBe(method);
    expect(request.request.body).toEqual(body);
    request.flush(answer as object);
    expect(received).toEqual(answer);
  }

  function removed(call: Observable<void>, url: string): void {
    let done = false;
    call.subscribe(() => (done = true));
    const request = http.expectOne(url);
    expect(request.request.method).toBe('DELETE');
    expect(request.request.body).toBeNull();
    request.flush(null, { status: 204, statusText: 'No Content' });
    expect(done).toBe(true);
  }

  it('reads who the user is in Agile COE, the model and the summary for the scope of the bar', () => {
    read(api.access(), '/api/agile/access', agileAccess());
    read(api.model(), '/api/agile/model', agileModel());
    read(api.summary(), '/api/agile/summary', agileSummary());
    read(api.summary(null), '/api/agile/summary', agileSummary());
    read(
      api.summary({ departmentId: 5, productId: null }),
      '/api/agile/summary?departmentId=5',
      agileSummary(),
    );
    read(
      api.summary({ departmentId: 3, productId: 1 }),
      '/api/agile/summary?departmentId=3&productId=1',
      agileSummary(),
    );
  });

  it('reads the dashboard of all departments with the filters that are set, and no others', () => {
    const dashboard = agileExecutiveDashboard();

    read(api.dashboard(), '/api/agile/dashboard', dashboard);
    read(
      api.dashboard({ pillar: null, period: null, status: null }),
      '/api/agile/dashboard',
      dashboard,
    );
    read(
      api.dashboard({ pillar: 'Fund Services & ETF', period: '2026-H2', status: 'OVERDUE' }),
      '/api/agile/dashboard?pillar=Fund%20Services%20%26%20ETF&period=2026-H2&status=OVERDUE',
      dashboard,
    );
    read(
      api.dashboard({ status: 'READY_FOR_REVIEW' }),
      '/api/agile/dashboard?status=READY_FOR_REVIEW',
      dashboard,
    );
  });

  it('reads the dashboard of one department and the page of one product', () => {
    const department = agileDepartmentDashboard();
    const product = agileProductDashboard();

    read(api.department(3), '/api/agile/dashboard/departments/3', department);
    read(
      api.department(3, { period: '2026-H1', status: 'COMPLETED' }),
      '/api/agile/dashboard/departments/3?period=2026-H1&status=COMPLETED',
      department,
    );
    read(api.product(1), '/api/agile/products/1', product);
  });

  it('requests, starts, reviews and cancels an assessment', () => {
    const start: StartAssessmentRequest = {
      dueOn: '2026-12-01',
      ownerEmail: null,
      invitationText: null,
      participants: [{ email: 'dev.one@bbh.com', name: 'Dev One' }],
    };

    sent(
      api.requestAssessment(1, 'Before the next planning.'),
      'POST',
      '/api/agile/products/1/assessments',
      { note: 'Before the next planning.' },
      assessmentView({ stage: 'REQUESTED', status: 'REQUESTED' }),
    );
    sent(
      api.requestAssessment(1, null),
      'POST',
      '/api/agile/products/1/assessments',
      { note: null },
      assessmentView({ stage: 'REQUESTED', status: 'REQUESTED' }),
    );
    sent(
      api.startAssessment(1, start),
      'POST',
      '/api/agile/products/1/assessments/start',
      start,
      assessmentView(),
    );
    sent(
      api.startReview(40, 4),
      'POST',
      '/api/agile/assessments/40/review',
      { version: 4 },
      assessmentView({ stage: 'UNDER_REVIEW', status: 'UNDER_REVIEW' }),
    );
    sent(
      api.cancelAssessment(40, 5),
      'POST',
      '/api/agile/assessments/40/cancel',
      { version: 5 },
      assessmentView({ stage: 'CANCELLED' }),
    );
  });

  it('reads, invites, removes and reminds the participants of an assessment', () => {
    const invitation = {
      participants: [
        { email: 'dev.one@bbh.com', name: 'Dev One' },
        { email: 'dev.two@bbh.com', name: null },
      ],
      message: 'Please answer this week.',
    };

    read(api.participants(40), '/api/agile/assessments/40/participants', [participant()]);
    sent(
      api.inviteParticipants(40, invitation),
      'POST',
      '/api/agile/assessments/40/participants',
      invitation,
      { added: 1, alreadyInvited: ['dev.one@bbh.com'], participants: [participant()] },
    );
    removed(api.removeParticipant(40, 501), '/api/agile/assessments/40/participants/501');
    sent(
      api.sendReminders(40),
      'POST',
      '/api/agile/assessments/40/reminders',
      { participantIds: null },
      { reminded: 5 },
    );
    sent(
      api.sendReminders(40, [501, 502]),
      'POST',
      '/api/agile/assessments/40/reminders',
      { participantIds: [501, 502] },
      { reminded: 2 },
    );
  });

  it('reads the results, previews the report request and sends it', () => {
    const request: ReportRequest = {
      recipient: 'joe.coach@bbh.com',
      copyTo: 'sam.owner@bbh.com',
      subject: null,
      note: 'The team would like the report before the review.',
      version: 3,
    };

    read(api.results(40), '/api/agile/assessments/40/results', maturityResults());
    read(
      api.reportRequestPreview(40),
      '/api/agile/assessments/40/report-request/preview',
      reportRequestPreview(),
    );
    sent(
      api.requestReport(40, request),
      'POST',
      '/api/agile/assessments/40/report-request',
      request,
      assessmentView({ stage: 'REPORT_REQUESTED', status: 'REPORT_REQUESTED' }),
    );
  });

  it('downloads a generated document as a file named by the portal', () => {
    let download: AgileDownload | undefined;
    api.document(40, 'DOCX').subscribe((value) => (download = value));

    const request = http.expectOne('/api/agile/assessments/40/documents/docx');
    expect(request.request.method).toBe('GET');
    expect(request.request.responseType).toBe('blob');
    const content = new Blob(['brief'], { type: 'application/msword' });
    request.flush(content, {
      headers: new HttpHeaders({
        'Content-Disposition': 'attachment; filename="Cert Squad - summary brief draft.docx"',
      }),
    });

    expect(download?.fileName).toBe('Cert Squad - summary brief draft.docx');
    expect(download?.content).toBe(content);
  });

  it.each([
    ['XLSX', 'xlsx'],
    ['PPTX', 'pptx'],
  ] as const)(
    'names a %s document after the assessment when the portal sends no name',
    (kind, type) => {
      let download: AgileDownload | undefined;
      api.document(40, kind).subscribe((value) => (download = value));

      http.expectOne(`/api/agile/assessments/40/documents/${type}`).flush(new Blob(['x']));

      expect(download?.fileName).toBe(`agile-maturity-assessment-40.${type}`);
    },
  );

  it('reads the final reports of an assessment and downloads one of them', () => {
    read(api.reports(31), '/api/agile/assessments/31/reports', [reportView()]);

    let download: AgileDownload | undefined;
    api.reportContent(71).subscribe((value) => (download = value));
    const request = http.expectOne('/api/agile/reports/71/content');
    expect(request.request.method).toBe('GET');
    expect(request.request.responseType).toBe('blob');
    const content = new Blob(['%PDF'], { type: 'application/pdf' });
    request.flush(content, {
      headers: new HttpHeaders({
        'Content-Disposition':
          'attachment; filename="report.pdf"; filename*=UTF-8\'\'Cert%20Squad%20%E2%80%93%20final%20report.pdf',
      }),
    });

    expect(download).toEqual({ fileName: 'Cert Squad – final report.pdf', content });

    api.reportContent(72).subscribe((value) => (download = value));
    http.expectOne('/api/agile/reports/72/content').flush(new Blob(['x']));

    expect(download?.fileName).toBe('agile-maturity-report-72');
  });

  it('uploads a final report as a form with the file and, when given, a note', () => {
    const file = new File(['%PDF'], 'Cert Squad - final report.pdf', { type: 'application/pdf' });

    let saved: unknown;
    api.uploadReport(31, file, 'Agreed with the team.').subscribe((value) => (saved = value));
    const noted = http.expectOne('/api/agile/assessments/31/reports');
    expect(noted.request.method).toBe('POST');
    const form = noted.request.body as FormData;
    expect(form).toBeInstanceOf(FormData);
    expect([...form.keys()]).toEqual(['file', 'note']);
    expect((form.get('file') as File).name).toBe('Cert Squad - final report.pdf');
    expect((form.get('file') as File).size).toBe(4);
    expect(form.get('note')).toBe('Agreed with the team.');
    noted.flush(reportView(), { status: 201, statusText: 'Created' });
    expect(saved).toEqual(reportView());

    api.uploadReport(31, file).subscribe();
    const plain = http.expectOne('/api/agile/assessments/31/reports');
    expect([...(plain.request.body as FormData).keys()]).toEqual(['file']);
    plain.flush(reportView());
  });

  it('reads the notifications of a product and the questionnaire as its department gets it', () => {
    read(api.notifications(1), '/api/agile/products/1/notifications', [notificationView()]);
    read(
      api.questionnairePreview(1),
      '/api/agile/products/1/questionnaire',
      questionnaire({ token: null, state: 'PREVIEW' }),
    );
  });

  it('reads a questionnaire by its token, the open invitations of the user, and sends a response', () => {
    const response = questionnaireResponse();

    read(api.questionnaire('tok-1'), '/api/agile/questionnaires/tok-1', questionnaire());
    read(api.questionnaire('a/b c'), '/api/agile/questionnaires/a%2Fb%20c', questionnaire());
    read(api.myQuestionnaires(), '/api/agile/questionnaires/mine', [myQuestionnaire()]);
    sent(
      api.submitQuestionnaire('tok-1', response),
      'POST',
      '/api/agile/questionnaires/tok-1/responses',
      response,
      { state: 'COMPLETED' },
    );
  });

  it('reads and changes the settings and tests the delivery of notifications', () => {
    const request: AgileSettingsRequest = {
      participationThreshold: 75,
      validityMonths: 12,
      reminderAfterDays: 5,
      responseDays: 21,
      coachEmail: null,
      portalUrl: 'https://oneview.bbh.com',
      invitationText: 'Please fill in the questionnaire.',
      version: 1,
    };

    read(api.settings(), '/api/agile/settings', agileSettings());
    sent(
      api.changeSettings(request),
      'PUT',
      '/api/agile/settings',
      request,
      agileSettings({ participationThreshold: 75, version: 2 }),
    );
    sent(
      api.testDelivery('joe.coach@bbh.com'),
      'POST',
      '/api/agile/settings/delivery-test',
      { recipient: 'joe.coach@bbh.com' },
      { delivery: 'RECORDED', detail: 'Recorded, not sent: no delivery address is configured.' },
    );
  });

  it('reads the departments and sets the pillar of one', () => {
    read(api.departments(), '/api/agile/departments', [agileDepartment()]);
    sent(
      api.changeDepartment(4, { pillar: 'Custody & Markets & AI Lab', version: null }),
      'PUT',
      '/api/agile/departments/4',
      { pillar: 'Custody & Markets & AI Lab', version: null },
      agileDepartment({ departmentId: 4, pillar: 'Custody & Markets & AI Lab', version: 0 }),
    );
  });

  it('reads the teams, changes one and maps the Apollo ID of its product in the catalog', () => {
    const request: AgileApplicationRequest = {
      enabled: true,
      teamName: 'Pay Squad',
      framework: 'KANBAN',
      coach: 'Joe Coach',
      coachEmail: null,
      version: null,
    };

    read(api.applications(), '/api/agile/applications', [agileApplication()]);
    read(api.application(1), '/api/agile/applications/1', agileApplication());
    sent(
      api.changeApplication(2, request),
      'PUT',
      '/api/agile/applications/2',
      request,
      agileApplication({ productId: 2, teamName: 'Pay Squad', version: 0 }),
    );
    sent(
      api.changeApolloId(2, 'APM0020002'),
      'PUT',
      '/api/products/2/apollo-id',
      { apolloId: 'APM0020002' },
      { productId: 2, apolloId: 'APM0020002' },
    );
    sent(
      api.changeApolloId(2, null),
      'PUT',
      '/api/products/2/apollo-id',
      { apolloId: null },
      { productId: 2, apolloId: null },
    );
  });

  it('adds, changes and deletes the categories and the questions of the questionnaire', () => {
    const category: AgileCategoryRequest = {
      code: 'CO',
      name: 'Collaboration',
      description: null,
      position: 7,
      active: true,
      version: null,
    };
    const question: AgileQuestionRequest = {
      categoryId: 1,
      code: 'Q53',
      title: 'How does the team plan its work?',
      shortTitle: 'Planning',
      help: null,
      levels: ['Never', 'Rarely', 'Sometimes', 'Mostly', 'Always'],
      recommendation: null,
      teamControlled: true,
      position: 9,
      active: true,
      version: null,
    };

    sent(
      api.createCategory(category),
      'POST',
      '/api/agile/categories',
      category,
      agileCategory({ id: 7, code: 'CO', name: 'Collaboration', questions: [] }),
    );
    sent(
      api.changeCategory(7, { ...category, active: false, version: 1 }),
      'PUT',
      '/api/agile/categories/7',
      { ...category, active: false, version: 1 },
      agileCategory({ id: 7, active: false, version: 2 }),
    );
    removed(api.deleteCategory(7), '/api/agile/categories/7');

    sent(
      api.createQuestion(question),
      'POST',
      '/api/agile/questions',
      question,
      agileQuestion({ id: 153, code: 'Q53' }),
    );
    sent(
      api.changeQuestion(153, { ...question, version: 1 }),
      'PUT',
      '/api/agile/questions/153',
      { ...question, version: 1 },
      agileQuestion({ id: 153, code: 'Q53', version: 2 }),
    );
    removed(api.deleteQuestion(153), '/api/agile/questions/153');
  });

  it('reads, sets and removes the wording of a question for one department', () => {
    const request: QuestionVariantRequest = {
      title: 'How often does the team release to production?',
      help: null,
      levels: [null, null, null, null, 'A release every sprint or more often'],
      version: null,
    };

    read(api.variants(101), '/api/agile/questions/101/variants', [questionVariant()]);
    sent(
      api.changeVariant(101, 3, request),
      'PUT',
      '/api/agile/questions/101/variants/3',
      request,
      questionVariant(),
    );
    removed(api.deleteVariant(101, 3), '/api/agile/questions/101/variants/3');
  });

  it('reads the roles, gives, changes and takes a role and changes the permissions', () => {
    const assignment: RoleAssignmentRequest = {
      email: 'ann.lee@bbh.com',
      role: 'DEPARTMENT_HEAD',
      pillar: null,
      departmentId: 3,
      productId: null,
    };
    const entries = [
      { role: 'TEAM_OWNER', permission: 'VIEW_REPORTS', allowed: true },
      { role: 'TEAM_MEMBER', permission: 'VIEW_RESULTS', allowed: false },
    ] as const;

    read(api.roles(), '/api/agile/roles', agileRoles());
    sent(
      api.assignRole(assignment),
      'POST',
      '/api/agile/roles/assignments',
      assignment,
      roleAssignment(),
    );
    sent(
      api.changeAssignment(61, { ...assignment, departmentId: 5 }, 2),
      'PUT',
      '/api/agile/roles/assignments/61',
      { ...assignment, departmentId: 5, version: 2 },
      roleAssignment({ departmentId: 5, departmentName: 'Fund Services', version: 3 }),
    );
    removed(api.removeAssignment(61), '/api/agile/roles/assignments/61');
    sent(
      api.changeMatrix([...entries]),
      'PUT',
      '/api/agile/roles/matrix',
      { entries },
      agileRoles(),
    );
  });

  it('reads the metrics catalogue and the metrics a product uses, and records their use and values', () => {
    const request: MetricUseRequest = {
      status: 'PLANNED',
      owner: 'sam.owner@bbh.com',
      implementedSince: null,
      notes: 'Starts with the next release.',
      unit: 'days',
      target: 5,
      betterWhen: 'LOWER',
      evidence: [{ label: null, url: 'https://grafana.bbh.com/d/lead-time' }],
      version: null,
    };

    read(api.metricsCatalogue(), '/api/agile/metrics/catalogue', metricsCatalogue());
    read(api.metrics(1), '/api/agile/products/1/metrics', [metricUse()]);
    sent(
      api.changeMetric(1, 'M01', request),
      'PUT',
      '/api/agile/products/1/metrics/M01',
      request,
      metricUse({ status: 'PLANNED' }),
    );
    sent(
      api.changeMetric(1, 'DORA/lead time', request),
      'PUT',
      '/api/agile/products/1/metrics/DORA%2Flead%20time',
      request,
      metricUse({ metricCode: 'DORA/lead time' }),
    );
    sent(
      api.recordMeasurement(1, 'M01', '2026-12-01', 4.5),
      'PUT',
      '/api/agile/products/1/metrics/M01/measurements/2026-12-01',
      { value: 4.5 },
      metricUse(),
    );

    let left: unknown;
    api.deleteMeasurement(1, 'M01', '2026-12-01').subscribe((value) => (left = value));
    const deleted = http.expectOne('/api/agile/products/1/metrics/M01/measurements/2026-12-01');
    expect(deleted.request.method).toBe('DELETE');
    deleted.flush(metricUse({ measurements: [] }));
    expect(left).toEqual(metricUse({ measurements: [] }));
  });
});

describe('fileNameOf', () => {
  it.each([
    [null, 'fallback.bin'],
    [undefined, 'fallback.bin'],
    ['', 'fallback.bin'],
    ['inline', 'fallback.bin'],
    ['attachment; filename="report.pdf"', 'report.pdf'],
    ['attachment; filename=report.pdf', 'report.pdf'],
    ['attachment; filename=report.pdf; size=12', 'report.pdf'],
    ['attachment; filename="Cert \\"Squad\\" report.pdf"', 'Cert "Squad" report.pdf'],
    ['attachment; filename=""', 'fallback.bin'],
    ["attachment; filename*=UTF-8''Bericht%20%C3%BCber%20Team.pdf", 'Bericht über Team.pdf'],
    ['attachment; filename="plain.pdf"; filename*=utf-8\'\'better.pdf', 'better.pdf'],
    ["attachment; filename*=UTF-8''%E0%A4%A", 'fallback.bin'],
  ])('reads the file name of %s as %s', (disposition, expected) => {
    expect(fileNameOf(disposition, 'fallback.bin')).toBe(expected);
  });
});
