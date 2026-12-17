import { Dialog, DialogRef } from '@angular/cdk/dialog';
import { GroupingDialog, GroupingDialogData } from '@common/shared/grouping-dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import {
  buttonOf,
  gridCell,
  gridColumn,
  gridHeaders,
  gridRows,
  text,
  toast,
} from '@common/testing/dom';
import { qualityBusinessService, qualityBusinessServices } from '../testing/fixtures';
import { QaAdminBusinessServices } from './qa-admin-business-services';
import { QualityBusinessService } from './qa-models';

describe('QaAdminBusinessServices', () => {
  let fixture: ComponentFixture<QaAdminBusinessServices>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [QaAdminBusinessServices],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(QaAdminBusinessServices);
  });

  afterEach(() => http.verify());

  const page = () => fixture.nativeElement as HTMLElement;
  const row = (name: string) =>
    gridRows(page()).find((tr) => text(tr.querySelector('.name')) === name)!;

  async function load(businessServices: QualityBusinessService[] = qualityBusinessServices()) {
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/qa/business-services' }).flush(businessServices);
    await fixture.whenStable();
  }

  const dialogClosing = (...results: unknown[]) => {
    const open = vi.spyOn(TestBed.inject(Dialog), 'open');
    results.forEach((result) =>
      open.mockReturnValueOnce({ closed: of(result) } as unknown as DialogRef<unknown>),
    );
    return open;
  };

  it('lists every business service with its line of business and its applications', async () => {
    await load();

    expect(text(page().querySelector('h2'))).toBe('Business services and their line of business');
    expect(text(page().querySelector('.summary'))).toBe('2 of 3 business services have a LOB');
    expect(text(page().querySelector('.section-help'))).toContain(
      'The line of business (LOB) groups the business services in QM Metrics',
    );
    expect(gridHeaders(page())).toEqual(['Business service', 'LOB', 'Applications', '']);
    expect(gridColumn(page(), 'name')).toEqual([
      'Corporate Technology',
      'Custody',
      'Fund Services',
    ]);
    expect(gridColumn(page(), 'lineOfBusiness')).toEqual([
      'Technology',
      'Not assigned',
      'Investor Services',
    ]);
    expect(gridColumn(page(), 'applicationCount')).toEqual(['1', '0', '2']);
    expect(gridColumn(page(), 'actions')).toEqual(['Change LOB', 'Set LOB', 'Change LOB']);
    expect(page().querySelector('ov-grid')?.getAttribute('aria-label')).toBe('Business services');
  });

  it('sets the line of business in a dialog that suggests the ones in use, and shows what was saved', async () => {
    await load();
    const saved = { ...qualityBusinessServices()[1], lineOfBusiness: 'Technology', version: 0 };
    const open = dialogClosing(saved);

    buttonOf(row('Custody'), 'Set the LOB of Custody').click();
    await fixture.whenStable();

    expect(open.mock.calls[0][0]).toBe(GroupingDialog);
    expect(open.mock.calls[0][1]?.data).toMatchObject({
      texts: { title: 'Line of business of Custody', label: 'Line of business (LOB)' },
      field: 'lineOfBusiness',
      value: qualityBusinessServices()[1].lineOfBusiness,
      version: qualityBusinessServices()[1].version,
      suggestions: ['Investor Services', 'Technology'],
    });
    expect(text(toast())).toContain(
      'Custody saved. It belongs to the line of business Technology now.',
    );
    expect(text(gridCell(row('Custody'), 'lineOfBusiness'))).toBe('Technology');
    expect(text(gridCell(row('Custody'), 'actions'))).toBe('Change LOB');
    expect(text(page().querySelector('.summary'))).toBe('3 of 3 business services have a LOB');
    http.expectNone('/api/qa/business-services');
  });

  it('says when a business service was taken out of its line of business', async () => {
    await load();
    dialogClosing(qualityBusinessService({ lineOfBusiness: null, version: 2 }));

    buttonOf(row('Corporate Technology'), 'Change the LOB of Corporate Technology').click();
    await fixture.whenStable();

    expect(text(toast())).toContain(
      'Corporate Technology saved. It belongs to no line of business now.',
    );
    expect(text(gridCell(row('Corporate Technology'), 'lineOfBusiness'))).toBe('Not assigned');
    expect(text(page().querySelector('.summary'))).toBe('1 of 3 business services have a LOB');
  });

  it('shows what someone else saved once the dialog loaded it, also when it closes unsaved', async () => {
    await load();
    const open = dialogClosing(undefined);

    buttonOf(row('Custody'), 'Set the LOB of Custody').click();
    await fixture.whenStable();
    const data = open.mock.calls[0][1]?.data as GroupingDialogData<QualityBusinessService>;
    const current = vi.fn();
    data.reload().subscribe(current);
    http
      .expectOne({ method: 'GET', url: '/api/qa/business-services' })
      .flush([
        qualityBusinessService(),
        { ...qualityBusinessServices()[1], lineOfBusiness: 'Banking', version: 0 },
      ]);
    await fixture.whenStable();

    expect(current).toHaveBeenCalledWith({ value: 'Banking', version: 0 });

    expect(gridColumn(page(), 'lineOfBusiness')).toEqual(['Technology', 'Banking']);
    expect(toast()).toBeNull();
    http.expectNone('/api/qa/business-services');
  });

  it('points to the catalog when there is no business service yet', async () => {
    await load([]);

    expect(text(page().querySelector('.empty-state h3'))).toBe('No business services yet');
    expect(page().querySelector('.empty-state a')?.getAttribute('href')).toBe('/admin/departments');
    expect(text(page().querySelector('.empty-state a'))).toBe('Open Business Services');
    expect(page().querySelector('ov-grid')).toBeNull();
    expect(text(page().querySelector('.summary'))).toBe('0 of 0 business services have a LOB');
  });

  it('says why the business services could not be read, and tries again', async () => {
    fixture.detectChanges();
    http
      .expectOne('/api/qa/business-services')
      .flush(null, { status: 503, statusText: 'Unavailable' });
    await fixture.whenStable();

    expect(text(page().querySelector('ov-load-error .banner-text'))).toBe(
      'The business services could not be loaded. The portal could not complete the request (error 503 Unavailable). Try again in a moment; if it keeps failing, tell the portal administrator.',
    );
    expect(page().querySelector('ov-grid')).toBeNull();

    buttonOf(page(), 'Try again').click();
    fixture.detectChanges();
    http.expectOne('/api/qa/business-services').flush(qualityBusinessServices());
    await fixture.whenStable();

    expect(page().querySelector('ov-load-error')).toBeNull();
    expect(gridRows(page())).toHaveLength(3);
  });
});
