import { formatDate } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { buttonOf, text } from '@common/testing/dom';
import {
  agileModel,
  agileProductDashboard,
  assessmentView,
  notificationView,
} from '../testing/fixtures';
import { AgilePermission, AgileProductDashboard, NotificationView } from './agile-models';
import {
  AgileProductNotifications,
  deliveryOf,
  kindLabel,
  newestNotificationsFirst,
} from './agile-product-notifications';

const LIST = '/api/agile/products/1/notifications';
const MANAGER: AgilePermission[] = ['VIEW_PRODUCT', 'MANAGE_PARTICIPANTS', 'VIEW_REPORTS'];

const entries = (): NotificationView[] => [
  notificationView(),
  notificationView({
    id: 902,
    kind: 'REPORT_REQUEST',
    recipient: 'joe.coach@bbh.com',
    copyTo: 'sam.owner@bbh.com',
    subject: 'Agile maturity assessment of Cert Squad: request for report',
    body: 'Hi,\n\nplease prepare the report.',
    attachments: ['XLSX', 'DOCX', 'PPTX'],
    delivery: 'SENT',
    deliveryDetail: null,
    createdAt: '2026-11-12T08:15:00Z',
  }),
  notificationView({
    id: 903,
    kind: 'REMINDER',
    delivery: 'FAILED',
    deliveryDetail: 'The delivery service answered 502 Bad Gateway.',
    createdAt: '2026-11-11T08:00:00Z',
  }),
];

describe('AgileProductNotifications', () => {
  let fixture: ComponentFixture<AgileProductNotifications>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AgileProductNotifications);
  });

  afterEach(() => http.verify());

  const page = () => fixture.nativeElement as HTMLElement;
  const items = () => [...page().querySelectorAll<HTMLElement>('li.notification')];

  function show(dashboard: AgileProductDashboard) {
    fixture.componentRef.setInput('dashboard', dashboard);
    fixture.componentRef.setInput('model', agileModel());
    fixture.detectChanges();
  }

  async function arrive() {
    await new Promise<void>((resolve) => setTimeout(resolve));
    fixture.detectChanges();
  }

  async function load(list: NotificationView[] = entries(), permissions = MANAGER) {
    show(
      agileProductDashboard({
        permissions,
        status: 'REPORT_REQUESTED',
        current: assessmentView({
          stage: 'REPORT_REQUESTED',
          status: 'REPORT_REQUESTED',
          resultsVisible: true,
        }),
      }),
    );
    await arrive();
    http.expectOne(LIST).flush(list);
    await fixture.whenStable();
  }

  it('reads nothing and says why without the permission', async () => {
    show(agileProductDashboard());
    await arrive();

    http.expectNone(LIST);
    expect(text(page().querySelector('.notifications-blocked'))).toBe(
      'You need the permission Manage participants or Review assessment for CertScanner.',
    );
    expect(page().querySelector('.delivery-note')).toBeNull();
  });

  it('says that recorded notifications reach nobody until delivery is configured', async () => {
    await load();

    expect(text(page().querySelector('h2'))).toBe('Notifications');
    expect(text(page().querySelector('.delivery-note'))).toBe(
      'Recorded notifications reach nobody until the delivery of notifications is configured for Agile COE. OneView keeps every notification it prepares and shows here whether it was sent.',
    );
  });

  it('lists the notifications newest first with kind, subject, delivery, time and addresses', async () => {
    await load();

    expect(text(page().querySelector('.card-header .muted'))).toBe('3');
    expect(
      items().map((item) => [
        text(item.querySelector('.kind')),
        text(item.querySelector('.subject')),
        text(item.querySelector('.delivery')),
        item.querySelector('.delivery')!.className,
        text(item.querySelector('.time')),
        text(item.querySelector('.to')),
        text(item.querySelector('.cc')),
        text(item.querySelector('.delivery-detail')),
      ]),
    ).toEqual([
      [
        'Report request',
        'Agile maturity assessment of Cert Squad: request for report',
        'Sent',
        'chip delivery success',
        formatDate('2026-11-12T08:15:00Z', 'd MMM y, HH:mm', 'en-US'),
        'To joe.coach@bbh.com',
        'Cc sam.owner@bbh.com',
        '',
      ],
      [
        'Reminder',
        'Agile maturity assessment of Cert Squad',
        'Failed',
        'chip delivery danger',
        formatDate('2026-11-11T08:00:00Z', 'd MMM y, HH:mm', 'en-US'),
        'To dev.one@bbh.com',
        '',
        'The delivery service answered 502 Bad Gateway.',
      ],
      [
        'Invitation',
        'Agile maturity assessment of Cert Squad',
        'Recorded, not sent',
        'chip delivery warning',
        formatDate('2026-11-04T10:30:00Z', 'd MMM y, HH:mm', 'en-US'),
        'To dev.one@bbh.com',
        '',
        'Recorded, not sent: no delivery address is configured for Agile COE.',
      ],
    ]);
  });

  it('shows the text of a notification and its attachments as downloads on request', async () => {
    await load();
    const first = items()[0];
    const toggle = first.querySelector<HTMLButtonElement>('button.toggle')!;
    expect(toggle.getAttribute('aria-expanded')).toBe('false');
    expect(first.querySelector('.body')).toBeNull();

    toggle.click();
    await fixture.whenStable();

    expect(toggle.getAttribute('aria-expanded')).toBe('true');
    expect(text(toggle)).toBe('Hide the text');
    const body = first.querySelector<HTMLElement>('.body')!;
    expect(body.id).toBe(toggle.getAttribute('aria-controls'));
    expect(body.querySelector('pre')?.textContent).toBe('Hi,\n\nplease prepare the report.');
    expect(
      [...body.querySelectorAll<HTMLButtonElement>('button.document')].map((button) => [
        text(button),
        button.disabled,
      ]),
    ).toEqual([
      ['Processed data (Excel)', false],
      ['Summary brief draft (Word)', false],
      ['Report draft (PowerPoint)', false],
    ]);
    expect(body.querySelector('[role=group]')?.getAttribute('aria-label')).toBe('Attachments');

    buttonOf(first, 'Hide the text').click();
    await fixture.whenStable();
    expect(first.querySelector('.body')).toBeNull();
  });

  it('keeps the attachments back with the reason for who may not download them', async () => {
    await load(entries(), ['VIEW_PRODUCT', 'MANAGE_PARTICIPANTS']);

    items()[0].querySelector<HTMLButtonElement>('button.toggle')!.click();
    await fixture.whenStable();

    expect(text(items()[0].querySelector('ov-agile-documents .reason'))).toBe(
      'You need the permission Request report, Review assessment or View reports for CertScanner.',
    );
  });

  it('says when nothing was prepared yet', async () => {
    await load([]);

    expect(text(page().querySelector('.empty'))).toBe(
      'No notification was prepared for CertScanner yet.',
    );
  });

  it('says what went wrong and reads again', async () => {
    show(agileProductDashboard({ permissions: MANAGER }));
    await arrive();
    http.expectOne(LIST).flush({ detail: 'Broken' }, { status: 500, statusText: 'Error' });
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error'))).toContain(
      'The notifications could not be loaded. Broken',
    );
    buttonOf(page(), 'Try again').click();
    await arrive();
    http.expectOne(LIST).flush(entries());
    await fixture.whenStable();
    expect(items()).toHaveLength(3);
  });
});

describe('notification helpers', () => {
  it('orders by time and names kinds and deliveries', () => {
    expect(newestNotificationsFirst(entries()).map((entry) => entry.id)).toEqual([902, 903, 901]);
    expect(kindLabel(notificationView({ kind: 'THRESHOLD_REACHED' }))).toBe('Threshold reached');
    expect(deliveryOf(notificationView({ delivery: 'RECORDED' }))).toEqual({
      label: 'Recorded, not sent',
      tone: 'warning',
    });
  });
});
