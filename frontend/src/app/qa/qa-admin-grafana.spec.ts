import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, fieldOf, helpOf, inputOf, text, toast, unexplained } from '@common/testing/dom';
import { qualityGrafanaPanels, qualityGrafanaSettings } from '../testing/fixtures';
import { QaAdminGrafana } from './qa-admin-grafana';
import { QualityGrafanaSettings } from './qa-models';

describe('QaAdminGrafana', () => {
  let fixture: ComponentFixture<QaAdminGrafana>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [QaAdminGrafana],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(QaAdminGrafana);
  });

  afterEach(() => http.verify());

  const DASHBOARD = 'Default quality dashboard';
  const VARIABLE = 'Dashboard variable for the Apollo ID';
  const page = () => fixture.nativeElement as HTMLElement;
  const settings = () => page().querySelector<HTMLElement>('.dashboard')!;
  const charts = () => [...page().querySelectorAll<HTMLElement>('.chart')];
  const chart = (title: string) =>
    charts().find((row) => text(row.querySelector('.chart-title')) === title)!;
  const fate = (title: string) => text(chart(title).querySelector('.fate'));
  const error = (root: ParentNode, label: string) =>
    text(fieldOf(root, label)?.querySelector('.invalid-feedback'));
  const saveButton = () => page().querySelector<HTMLButtonElement>('button[type=submit]')!;

  async function load(stored: QualityGrafanaSettings = qualityGrafanaSettings()) {
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/qa/grafana' }).flush(stored);
    await fixture.whenStable();
  }

  async function type(root: ParentNode, label: string, value: string) {
    const input = inputOf(root, label);
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    saveButton().click();
    await fixture.whenStable();
  }

  it('shows the default dashboard, the variable and the 14 charts in their four categories', async () => {
    await load();

    expect([...page().querySelectorAll('h2')].map(text)).toEqual([
      'Quality dashboard in Grafana',
      'Test execution',
      'Automated testing',
      'Manual testing',
      'Quality issues',
    ]);
    expect([...page().querySelectorAll('.summary')].map(text)).toEqual([
      '2 of 14 charts have a panel',
      '1 of 3 charts with a panel',
      '0 of 3 charts with a panel',
      '0 of 4 charts with a panel',
      '1 of 4 charts with a panel',
    ]);
    expect(inputOf(settings(), DASHBOARD).value).toBe(
      'https://grafana.bbh.com/d/qm-quality/quality',
    );
    expect(inputOf(settings(), VARIABLE).value).toBe('');
    expect(inputOf(settings(), VARIABLE).placeholder).toBe('apollo_id');
    expect(text(fieldOf(settings(), VARIABLE)?.querySelector('ov-hint'))).toBe(
      'Grafana receives var-apollo_id=<Apollo ID of the application>',
    );
    expect(charts().map((row) => text(row.querySelector('.chart-title')))).toEqual([
      'Test execution trends',
      'Passed vs failed tests',
      'Test execution history',
      'Automated test executions',
      'Automation coverage',
      'Automation trends',
      'Manual test executions',
      'Manual test cases',
      'Manual testing trends',
      'Manual hours saved',
      'Open defects',
      'Defect severity distribution',
      'Defect trends',
      'Code quality',
    ]);
    expect(
      [...page().querySelectorAll('.category')].map(
        (category) => category.querySelectorAll('.chart').length,
      ),
    ).toEqual([3, 3, 4, 4]);
    expect(inputOf(chart('Test execution trends'), 'Panel id').value).toBe('2');
    expect(inputOf(chart('Test execution trends'), 'Own dashboard').value).toBe('');
    expect(inputOf(chart('Open defects'), 'Panel id').value).toBe('14');
    expect(inputOf(chart('Open defects'), 'Own dashboard').value).toBe(
      'https://grafana.bbh.com/d/qm-defects/defects',
    );
    expect(inputOf(chart('Code quality'), 'Panel id').value).toBe('');
    expect(unexplained(page())).toEqual([]);
    expect(helpOf(fieldOf(chart('Code quality'), 'Panel id')!)).toBe(
      'The number of the Grafana panel that draws Code quality. Grafana shows it in the address of the panel, as viewPanel or panelId. Leave it empty to show a placeholder.',
    );
    expect(chart('Code quality').getAttribute('role')).toBe('group');
    expect(chart('Code quality').getAttribute('aria-labelledby')).toBe(
      chart('Code quality').querySelector('.chart-title')?.id,
    );
    expect(saveButton().disabled).toBe(true);
    expect(buttonOf(page(), 'Discard changes').disabled).toBe(true);
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);
  });

  it('says under each chart whether it will be embedded or shown as a placeholder', async () => {
    await load();

    expect(fate('Test execution trends')).toBe(
      'Embedded Panel 2 of the default dashboard is shown in QM Metrics; an application with a dashboard of its own shows panel 2 of that dashboard instead.',
    );
    expect(fate('Open defects')).toBe(
      'Embedded Panel 14 of the dashboard of this chart is shown in QM Metrics.',
    );
    expect(fate('Passed vs failed tests')).toBe(
      'Placeholder No panel id: QM Metrics shows a labelled placeholder in place of this chart.',
    );
    expect(
      ['Test execution trends', 'Open defects', 'Passed vs failed tests'].map((title) => [
        ...chart(title).querySelector('.fate .chip')!.classList,
      ]),
    ).toEqual([
      ['chip', 'success'],
      ['chip', 'success'],
      ['chip', 'neutral'],
    ]);
  });

  it('says it anew while the dashboard, the variable and the panels are changed', async () => {
    await load();

    await type(settings(), DASHBOARD, '');
    expect(fate('Test execution trends')).toBe(
      'Placeholder No default dashboard is set. Only an application with a dashboard of its own shows panel 2 of that dashboard.',
    );
    expect([...chart('Test execution trends').querySelector('.fate .chip')!.classList]).toEqual([
      'chip',
      'warning',
    ]);
    expect(fate('Open defects')).toContain('Embedded Panel 14 of the dashboard of this chart');

    await type(settings(), DASHBOARD, 'https://grafana.bbh.com/dashboards/quality');
    expect(text(fieldOf(settings(), DASHBOARD)?.querySelector('ov-hint'))).toBe(
      'This address has no /d/ part: Grafana shows single panels only of a dashboard address such as https://grafana.bbh.com/d/abc123/quality',
    );
    expect(fate('Test execution trends')).toBe(
      'Placeholder The address of the default dashboard has no /d/ part, so Grafana cannot show a single panel of it. Only an application with a dashboard of its own shows panel 2 of that dashboard.',
    );

    await type(settings(), DASHBOARD, 'https://grafana.bbh.com/d/new/quality');
    expect(text(fieldOf(settings(), DASHBOARD)?.querySelector('ov-hint'))).toBe(
      'The address of the dashboard as the browser shows it, with /d/ in it',
    );
    await type(chart('Code quality'), 'Panel id', '31');
    expect(fate('Code quality')).toContain('Embedded Panel 31 of the default dashboard');
    expect(text(page().querySelector('.dashboard .summary'))).toBe('3 of 14 charts have a panel');
    expect(text(page().querySelectorAll('.category .summary')[3])).toBe(
      '2 of 4 charts with a panel',
    );

    await type(chart('Code quality'), 'Own dashboard', 'https://sonar.bbh.com/dashboard');
    expect(fate('Code quality')).toBe(
      'Placeholder The address of the dashboard of this chart has no /d/ part, so Grafana cannot show a single panel of it.',
    );
    await type(chart('Code quality'), 'Panel id', '');
    expect(fate('Code quality')).toBe(
      'Not decided Give the panel id, or clear the dashboard of this chart.',
    );
    await type(chart('Code quality'), 'Own dashboard', '');
    expect(fate('Code quality')).toContain('Placeholder No panel id');

    await type(settings(), DASHBOARD, 'grafana');
    expect(fate('Test execution trends')).toBe(
      'Not decided Correct the address of the default dashboard first.',
    );

    await type(settings(), VARIABLE, 'app_id');
    expect(text(fieldOf(settings(), VARIABLE)?.querySelector('ov-hint'))).toBe(
      'Grafana receives var-app_id=<Apollo ID of the application>',
    );
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(true);
  });

  it('saves the dashboard, the variable and all 14 charts at once with the version it read', async () => {
    await load();

    await type(settings(), VARIABLE, ' app_id ');
    await type(chart('Passed vs failed tests'), 'Panel id', '4');
    await type(chart('Open defects'), 'Panel id', '');
    await type(chart('Open defects'), 'Own dashboard', '');
    await type(chart('Code quality'), 'Panel id', '31');
    await type(chart('Code quality'), 'Own dashboard', 'https://grafana.bbh.com/d/sonar');
    expect(text(page().querySelector('.save-bar .muted'))).toBe('Unsaved changes');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/qa/grafana' });
    expect(request.request.body).toEqual({
      dashboardUrl: 'https://grafana.bbh.com/d/qm-quality/quality',
      variable: 'app_id',
      panels: qualityGrafanaPanels({
        TEST_EXECUTION_TRENDS: { panelId: 2 },
        PASSED_VS_FAILED: { panelId: 4 },
        CODE_QUALITY: { panelId: 31, dashboardUrl: 'https://grafana.bbh.com/d/sonar' },
      }).map(({ chart: name, panelId, dashboardUrl }) => ({ chart: name, panelId, dashboardUrl })),
      version: 3,
    });
    expect(saveButton().disabled).toBe(true);
    request.flush(
      qualityGrafanaSettings({
        variable: 'app_id',
        panels: qualityGrafanaPanels({
          TEST_EXECUTION_TRENDS: { panelId: 2 },
          PASSED_VS_FAILED: { panelId: 4 },
          CODE_QUALITY: { panelId: 31, dashboardUrl: 'https://grafana.bbh.com/d/sonar' },
        }),
        version: 4,
      }),
    );
    await fixture.whenStable();

    expect(text(toast())).toContain(
      'Grafana panels saved. 3 of 14 charts have a panel; the other charts show a placeholder.',
    );
    expect(inputOf(settings(), VARIABLE).value).toBe('app_id');
    expect(fate('Code quality')).toBe(
      'Embedded Panel 31 of the dashboard of this chart is shown in QM Metrics.',
    );
    expect(page().querySelector('.save-bar .muted')).toBeNull();
    expect(saveButton().disabled).toBe(true);
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);

    await type(chart('Code quality'), 'Panel id', '32');
    await submit();
    const again = http.expectOne({ method: 'PUT', url: '/api/qa/grafana' });
    expect(again.request.body.version).toBe(4);
    again.flush(qualityGrafanaSettings({ version: 5 }));
  });

  it('checks the addresses, the variable and the panel ids before it sends anything', async () => {
    await load();

    await type(settings(), DASHBOARD, 'grafana.bbh.com/d/quality');
    await type(settings(), VARIABLE, 'apollo-id');
    await type(chart('Test execution trends'), 'Panel id', '0');
    await type(chart('Passed vs failed tests'), 'Panel id', '1.5');
    await type(chart('Test execution history'), 'Own dashboard', 'https://grafana.bbh.com/d/x');
    await type(chart('Code quality'), 'Panel id', '9');
    await type(chart('Code quality'), 'Own dashboard', 'ftp://grafana.bbh.com/d/x');
    await submit();

    http.expectNone('/api/qa/grafana');
    expect(error(settings(), DASHBOARD)).toBe(
      'An http or https URL without spaces, double quotes, backslashes, $ or backticks',
    );
    expect(error(settings(), VARIABLE)).toBe('Letters, digits and _ only');
    expect(error(chart('Test execution trends'), 'Panel id')).toBe('At least 1');
    expect(error(chart('Passed vs failed tests'), 'Panel id')).toBe('Enter a whole number');
    expect(error(chart('Test execution history'), 'Panel id')).toBe(
      'Give the panel id, or clear the dashboard of this chart',
    );
    expect(error(chart('Code quality'), 'Own dashboard')).toBe(
      'An http or https URL without spaces, double quotes, backslashes, $ or backticks',
    );
    expect(fate('Test execution trends')).toBe('Not decided Correct the panel id first.');
    expect(fate('Code quality')).toBe(
      'Not decided Correct the address of the dashboard of this chart first.',
    );
    expect(text(page().querySelector('.save-bar .save-error'))).toBe(
      'Nothing was saved: correct the marked values first.',
    );

    await type(chart('Test execution history'), 'Panel id', '6');
    expect(error(chart('Test execution history'), 'Panel id')).toBe('');
    expect(fate('Test execution history')).toContain('Embedded Panel 6 of the dashboard of this');
  });

  it('marks what the portal did not accept at the chart it belongs to', async () => {
    await load();

    await type(chart('Automated test executions'), 'Panel id', '8');
    await submit();
    http.expectOne({ method: 'PUT', url: '/api/qa/grafana' }).flush(
      {
        errors: [
          { field: 'dashboardUrl', message: 'must be a dashboard of grafana.bbh.com' },
          { field: 'variable', message: 'is not a variable of the dashboard' },
          { field: 'panels[3].panelId', message: 'is not a panel of the dashboard' },
          { field: 'panels[10].dashboardUrl', message: 'must be an https address' },
          { field: 'panels[0].chart', message: 'is listed more than once' },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();

    expect(error(settings(), DASHBOARD)).toBe('must be a dashboard of grafana.bbh.com');
    expect(error(settings(), VARIABLE)).toBe('is not a variable of the dashboard');
    expect(error(chart('Automated test executions'), 'Panel id')).toBe(
      'is not a panel of the dashboard',
    );
    expect(error(chart('Open defects'), 'Own dashboard')).toBe('must be an https address');
    expect(fate('Test execution trends')).toBe(
      'Not decided The portal did not accept this chart: is listed more than once.',
    );
    expect(text(page().querySelector('.save-bar .save-error'))).toBe(
      'The portal did not accept some values. They are marked in the form.',
    );
    expect(page().querySelector('.conflict')).toBeNull();
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(true);
  });

  it('offers to reload when someone else saved the panels or the BBH targets first', async () => {
    await load();

    await type(chart('Code quality'), 'Panel id', '31');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/qa/grafana' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(text(page().querySelector('.conflict .banner-text'))).toBe(
      'Someone else saved the Grafana panels or the BBH quality targets after you opened this page. The two are stored together. Your changes were not saved, so nothing was overwritten. Reload to get the current settings, then make your changes again.',
    );
    expect(text(page().querySelector('.save-bar .save-error'))).toBe(
      'Not saved: someone else saved the Grafana panels or the BBH quality targets after you opened this page.',
    );
    expect(saveButton().disabled).toBe(true);
    expect(inputOf(chart('Code quality'), 'Panel id').value).toBe('31');

    buttonOf(page(), 'Reload').click();
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/qa/grafana' }).flush(
      qualityGrafanaSettings({
        dashboardUrl: 'https://grafana.bbh.com/d/theirs/quality',
        version: 7,
      }),
    );
    await fixture.whenStable();

    expect(page().querySelector('.conflict')).toBeNull();
    expect(page().querySelector('.save-bar .save-error')).toBeNull();
    expect(inputOf(settings(), DASHBOARD).value).toBe('https://grafana.bbh.com/d/theirs/quality');
    expect(inputOf(chart('Code quality'), 'Panel id').value).toBe('');
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);

    await type(chart('Code quality'), 'Panel id', '31');
    await submit();
    const again = http.expectOne({ method: 'PUT', url: '/api/qa/grafana' });
    expect(again.request.body.version).toBe(7);
    again.flush(qualityGrafanaSettings({ version: 8 }));
  });

  it('says why the panels could not be saved and keeps what was typed', async () => {
    await load();

    await type(chart('Code quality'), 'Panel id', '31');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/qa/grafana' })
      .flush(null, { status: 503, statusText: 'Unavailable' });
    await fixture.whenStable();

    expect(text(page().querySelector('.save-bar .save-error'))).toBe(
      'The portal could not complete the request (error 503 Unavailable). Try again in a moment; if it keeps failing, tell the portal administrator.',
    );
    expect(toast()).toBeNull();
    expect(inputOf(chart('Code quality'), 'Panel id').value).toBe('31');
    expect(saveButton().disabled).toBe(false);
  });

  it('discards the changes on request', async () => {
    await load();

    await type(settings(), DASHBOARD, 'nonsense');
    await type(chart('Test execution trends'), 'Panel id', '99');
    await submit();
    expect(page().querySelector('.save-bar .save-error')).not.toBeNull();

    buttonOf(page(), 'Discard changes').click();
    await fixture.whenStable();

    expect(inputOf(settings(), DASHBOARD).value).toBe(
      'https://grafana.bbh.com/d/qm-quality/quality',
    );
    expect(inputOf(chart('Test execution trends'), 'Panel id').value).toBe('2');
    expect(page().querySelector('.save-bar .save-error')).toBeNull();
    expect(page().querySelector('.invalid-feedback')).toBeNull();
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);
    http.expectNone('/api/qa/grafana');
  });

  it('starts empty when nothing is configured yet, every chart a placeholder', async () => {
    await load({
      dashboardUrl: null,
      variable: null,
      panels: qualityGrafanaPanels(),
      version: null,
    });

    expect(inputOf(settings(), DASHBOARD).value).toBe('');
    expect(text(page().querySelector('.dashboard .summary'))).toBe('0 of 14 charts have a panel');
    expect(charts().map((row) => text(row.querySelector('.fate .chip')))).toEqual(
      Array(14).fill('Placeholder'),
    );

    await type(settings(), DASHBOARD, 'https://grafana.bbh.com/d/qm/quality');
    await submit();
    const request = http.expectOne({ method: 'PUT', url: '/api/qa/grafana' });
    expect(request.request.body).toMatchObject({
      dashboardUrl: 'https://grafana.bbh.com/d/qm/quality',
      variable: null,
      version: null,
    });
    expect(request.request.body.panels).toHaveLength(14);
    request.flush(
      qualityGrafanaSettings({ dashboardUrl: 'https://grafana.bbh.com/d/qm/quality', version: 0 }),
    );
  });

  it('says why the panels could not be read, and tries again', async () => {
    fixture.detectChanges();
    http.expectOne('/api/qa/grafana').flush(null, { status: 0, statusText: 'Unknown Error' });
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toBe(
      'The Grafana panels could not be loaded. The portal cannot be reached. Check your network connection and try again.',
    );
    expect(page().querySelector('form')).toBeNull();

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    http.expectOne('/api/qa/grafana').flush(qualityGrafanaSettings());
    await fixture.whenStable();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(charts()).toHaveLength(14);
  });
});
