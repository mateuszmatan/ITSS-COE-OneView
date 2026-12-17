import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { HTTP_URL_ERROR } from '@common/shared/form-controls';
import { buttonOf, choose, fieldOf, inputOf, text, toast, unexplained } from '@common/testing/dom';
import { agileAccess, agileModel, agileSettings, departmentHeadAccess } from '../testing/fixtures';
import {
  AgileAdminSettings,
  SETTINGS_INVALID,
  SETTINGS_SAVED,
  linkExample,
} from './agile-admin-settings';
import { AgileSettings } from './agile-models';
import { AGILE_VIEW_AS_KEY } from './agile-viewer';

describe('linkExample', () => {
  it('shows the personal link with and without the address of the portal', () => {
    expect(linkExample('https://oneview.bbh.com/')).toBe(
      'https://oneview.bbh.com/agile/questionnaire/<personal key>',
    );
    expect(linkExample(null)).toBe('/agile/questionnaire/<personal key>');
  });
});

describe('AgileAdminSettings', () => {
  let fixture: ComponentFixture<AgileAdminSettings>;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
    TestBed.configureTestingModule({
      imports: [AgileAdminSettings],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileAdminSettings);
  });

  afterEach(() => {
    http.verify();
    document.querySelectorAll('ov-toast').forEach((element) => element.remove());
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const validity = () =>
    page().querySelector<HTMLInputElement>('input[formcontrolname=validityMonths]')!;
  const errorOf = (label: string) => text(fieldOf(page(), label)?.querySelector('ov-error'));
  const hintOf = (label: string) => text(fieldOf(page(), label)?.querySelector('ov-hint'));
  const delivery = () => page().querySelector<HTMLElement>('.delivery')!;
  const save = () => buttonOf(page(), 'Save settings');

  async function load(stored: AgileSettings = agileSettings()) {
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/agile/access' }).flush(agileAccess());
    http.expectOne({ method: 'GET', url: '/api/agile/model' }).flush(agileModel());
    http.expectOne({ method: 'GET', url: '/api/agile/settings' }).flush(stored);
    await fixture.whenStable();
  }

  async function type(input: HTMLInputElement, value: string) {
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    save().click();
    await fixture.whenStable();
  }

  it('shows the settings, with the validity pending confirmation and the delivery recorded only', async () => {
    await load();

    expect([...page().querySelectorAll('h2')].map(text)).toEqual([
      'Assessments',
      'Invitations and report requests',
      'Delivery of notifications',
    ]);
    expect(unexplained(page())).toEqual([]);
    expect(inputOf(page(), 'Participation threshold (%)').value).toBe('70');
    expect(text(validity().closest('ov-form-field')?.querySelector('ov-label'))).toBe(
      'Validity in months pending confirmation',
    );
    expect(validity().closest('ov-form-field')?.querySelector('.chip.warning')).not.toBeNull();
    expect(validity().value).toBe('6');
    expect(inputOf(page(), 'Reminder due after (days)').value).toBe('7');
    expect(inputOf(page(), 'Response time (days)').value).toBe('14');
    expect(inputOf(page(), 'Coach e-mail').value).toBe('agilecoreteam@bbh.com');
    expect(inputOf(page(), 'Portal address').value).toBe('https://oneview.bbh.com');
    expect(hintOf('Portal address')).toBe(
      'Personal links read https://oneview.bbh.com/agile/questionnaire/<personal key>',
    );
    expect(inputOf(page(), 'Invitation text').value).toBe('Please fill in the questionnaire.');
    expect(save().disabled).toBe(true);
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);

    expect(text(delivery().querySelector('.chip.mode'))).toBe('Recorded only');
    expect(text(delivery().querySelector('.mode-text'))).toBe(
      'Notifications are recorded only. Nobody receives them until the address of the flow is configured (ONEVIEW_AGILE_DELIVERY_URL).',
    );
  });

  it('shows a confirmed validity and a delivery through the flow without a warning', async () => {
    await load(agileSettings({ validityConfirmed: true, delivery: { mode: 'WEBHOOK' } }));

    expect(validity().closest('ov-form-field')?.querySelector('.pending')).toBeNull();
    expect(text(validity().closest('ov-form-field')?.querySelector('ov-label'))).toBe(
      'Validity in months',
    );
    expect(text(delivery().querySelector('.chip.mode'))).toBe('Sent through the flow');
    expect(delivery().querySelector('.chip.mode')?.classList).toContain('success');
    expect(text(delivery().querySelector('.mode-text'))).toBe(
      'Notifications are sent through the configured flow.',
    );
  });

  it('saves the settings with the version they were read at', async () => {
    await load();

    await type(inputOf(page(), 'Participation threshold (%)'), '80');
    await type(validity(), '12');
    await type(inputOf(page(), 'Coach e-mail'), '  ');
    await type(inputOf(page(), 'Portal address'), 'https://oneview.example.com/');
    await type(inputOf(page(), 'Invitation text'), '  ');

    expect(text(page().querySelector('.save-bar .muted'))).toBe('Unsaved changes');
    expect(hintOf('Portal address')).toBe(
      'Personal links read https://oneview.example.com/agile/questionnaire/<personal key>',
    );
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(true);
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/agile/settings' });
    expect(request.request.body).toEqual({
      participationThreshold: 80,
      validityMonths: 12,
      reminderAfterDays: 7,
      responseDays: 14,
      coachEmail: null,
      portalUrl: 'https://oneview.example.com/',
      invitationText: '',
      version: 1,
    });
    request.flush(
      agileSettings({
        participationThreshold: 80,
        validityMonths: 12,
        coachEmail: null,
        portalUrl: 'https://oneview.example.com/',
        invitationText: 'You are invited to the assessment of your team.',
        version: 2,
      }),
    );
    await fixture.whenStable();

    expect(text(toast())).toContain(SETTINGS_SAVED);
    expect(inputOf(page(), 'Invitation text').value).toBe(
      'You are invited to the assessment of your team.',
    );
    expect(inputOf(page(), 'Coach e-mail').value).toBe('');
    expect(save().disabled).toBe(true);
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);
  });

  it('checks the values before anything is sent', async () => {
    await load();

    await type(inputOf(page(), 'Participation threshold (%)'), '0');
    await type(validity(), '61');
    await type(inputOf(page(), 'Reminder due after (days)'), '');
    await type(inputOf(page(), 'Response time (days)'), '181');
    await type(inputOf(page(), 'Coach e-mail'), 'coaches');
    await type(inputOf(page(), 'Portal address'), 'oneview.bbh.com');
    await submit();

    expect(errorOf('Participation threshold (%)')).toBe('At least 1');
    expect(text(validity().closest('ov-form-field')?.querySelector('ov-error'))).toBe('At most 60');
    expect(errorOf('Reminder due after (days)')).toBe('Required');
    expect(errorOf('Response time (days)')).toBe('At most 180');
    expect(errorOf('Coach e-mail')).toBe('Enter an e-mail address');
    expect(errorOf('Portal address')).toBe(HTTP_URL_ERROR);
    expect(text(page().querySelector('.save-error'))).toBe(SETTINGS_INVALID);
    http.expectNone('/api/agile/settings');
  });

  it('marks what the portal refused and discards changes on request', async () => {
    await load();
    await type(inputOf(page(), 'Response time (days)'), '30');
    await submit();

    http
      .expectOne({ method: 'PUT', url: '/api/agile/settings' })
      .flush(
        { errors: [{ field: 'responseDays', message: 'must be at most the validity' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('.save-error'))).toBe(
      'The portal did not accept some values. They are marked in the form.',
    );
    expect(errorOf('Response time (days)')).toBe('must be at most the validity');

    buttonOf(page(), 'Discard changes').click();
    await fixture.whenStable();

    expect(inputOf(page(), 'Response time (days)').value).toBe('14');
    expect(page().querySelector('.save-error')).toBeNull();
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);
  });

  it('says that someone else saved meanwhile and reads the settings again', async () => {
    await load();
    await type(inputOf(page(), 'Participation threshold (%)'), '75');
    await submit();

    http
      .expectOne({ method: 'PUT', url: '/api/agile/settings' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(text(page().querySelector('.conflict strong'))).toBe(
      'Someone else saved the settings of Agile COE after you opened this page.',
    );
    expect(text(page().querySelector('.save-error'))).toBe(
      'Not saved: someone else saved the settings of Agile COE after you opened this page.',
    );
    expect(save().disabled).toBe(true);

    buttonOf(page().querySelector('.conflict')!, 'Reload').click();
    fixture.detectChanges();
    http
      .expectOne({ method: 'GET', url: '/api/agile/settings' })
      .flush(agileSettings({ participationThreshold: 60, version: 3 }));
    await fixture.whenStable();

    expect(page().querySelector('.conflict')).toBeNull();
    expect(inputOf(page(), 'Participation threshold (%)').value).toBe('60');
    expect(page().querySelector('.save-error')).toBeNull();

    await type(inputOf(page(), 'Participation threshold (%)'), '75');
    await submit();
    expect(http.expectOne({ method: 'PUT', url: '/api/agile/settings' }).request.body.version).toBe(
      3,
    );
  });

  it('sends a test notification and says honestly that it was only recorded', async () => {
    await load();

    buttonOf(delivery(), 'Send a test notification').click();
    await fixture.whenStable();
    expect(errorOf('Recipient of the test')).toBe('Required');
    http.expectNone('/api/agile/settings/delivery-test');

    await type(inputOf(page(), 'Recipient of the test'), ' kim.ray@bbh.com ');
    buttonOf(delivery(), 'Send a test notification').click();
    const request = http.expectOne({
      method: 'POST',
      url: '/api/agile/settings/delivery-test',
    });
    expect(request.request.body).toEqual({ recipient: 'kim.ray@bbh.com' });
    request.flush({
      delivery: 'RECORDED',
      detail: 'Recorded, not sent: no delivery address is configured for Agile COE.',
    });
    await fixture.whenStable();

    expect(text(delivery().querySelector('.test-result .chip'))).toBe('Recorded, not sent');
    expect(delivery().querySelector('.test-result .chip')?.classList).toContain('warning');
    expect(text(delivery().querySelector('.test-text'))).toBe(
      'Recorded, not sent: no delivery address is configured for Agile COE.',
    );
    expect(fixture.componentInstance.hasUnsavedChanges()).toBe(false);
  });

  it('says when the test notification was sent or failed', async () => {
    await load(agileSettings({ delivery: { mode: 'WEBHOOK' } }));
    await type(inputOf(page(), 'Recipient of the test'), 'kim.ray@bbh.com');

    buttonOf(delivery(), 'Send a test notification').click();
    http.expectOne('/api/agile/settings/delivery-test').flush({ delivery: 'SENT', detail: null });
    await fixture.whenStable();

    expect(text(delivery().querySelector('.test-result'))).toBe(
      'Sent The test notification was sent to kim.ray@bbh.com.',
    );

    buttonOf(delivery(), 'Send a test notification').click();
    http
      .expectOne('/api/agile/settings/delivery-test')
      .flush({ delivery: 'FAILED', detail: 'The flow answered 500 Internal Server Error.' });
    await fixture.whenStable();

    expect(text(delivery().querySelector('.test-result'))).toBe(
      'Failed The flow answered 500 Internal Server Error.',
    );
    expect(delivery().querySelector('.test-result .chip')?.classList).toContain('danger');
  });

  it('shows why the test was not made', async () => {
    await load();
    await type(inputOf(page(), 'Recipient of the test'), 'kim.ray@bbh.com');

    buttonOf(delivery(), 'Send a test notification').click();
    http
      .expectOne('/api/agile/settings/delivery-test')
      .flush(
        { errors: [{ field: 'recipient', message: 'enter an address of BBH' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(errorOf('Recipient of the test')).toBe('enter an address of BBH');
    expect(text(delivery().querySelector('.test-error'))).toBe(
      'The test was not made: The portal did not accept some values. They are marked in the form.',
    );

    buttonOf(delivery(), 'Send a test notification').click();
    http.expectNone('/api/agile/settings/delivery-test');

    await type(inputOf(page(), 'Recipient of the test'), 'kim.ray@bbh.co.uk');
    expect(errorOf('Recipient of the test')).toBe('');
    buttonOf(delivery(), 'Send a test notification').click();
    http
      .expectOne('/api/agile/settings/delivery-test')
      .flush({ detail: 'Timeout' }, { status: 504, statusText: 'Gateway Timeout' });
    await fixture.whenStable();

    expect(text(delivery().querySelector('.test-error'))).toBe('The test was not made: Timeout');
    expect(delivery().querySelector('.test-result')).toBeNull();
  });

  it('says that the user has no access when the portal refuses, and reads again for the administrator', async () => {
    await load();

    choose(page().querySelector<HTMLSelectElement>('ov-agile-view-as select')!, 'ann.lee@bbh.com');
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(departmentHeadAccess());
    http
      .expectOne('/api/agile/settings')
      .flush(
        { title: 'Forbidden', status: 403, detail: 'You need the permission Configure Agile COE.' },
        { status: 403, statusText: 'Forbidden' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('ov-agile-no-access .reason'))).toBe(
      'You need the permission Configure Agile COE.',
    );
    expect(page().querySelector('.settings-form')).toBeNull();
    expect(page().querySelector('.delivery')).toBeNull();

    buttonOf(page(), 'Back to administrator').click();
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    http.expectOne('/api/agile/settings').flush(agileSettings());
    await fixture.whenStable();

    expect(page().querySelector('ov-agile-no-access')).toBeNull();
    expect(page().querySelector('.settings-form')).not.toBeNull();
  });

  it('shows that the settings are being read, says why they could not be read and reads them again', async () => {
    fixture.detectChanges();
    http.expectOne('/api/agile/access').flush(agileAccess());
    http.expectOne('/api/agile/model').flush(agileModel());
    const settings = http.expectOne('/api/agile/settings');
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();

    expect(page().querySelector('ov-loading')).not.toBeNull();
    expect(page().querySelector('.settings-form')).toBeNull();

    settings.flush(
      { detail: 'The database is not reachable.' },
      { status: 502, statusText: 'Bad Gateway' },
    );
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toBe(
      'The settings of Agile COE could not be loaded. The database is not reachable.',
    );

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    http.expectOne('/api/agile/settings').flush(agileSettings());
    await fixture.whenStable();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(inputOf(page(), 'Participation threshold (%)').value).toBe('70');
  });
});
