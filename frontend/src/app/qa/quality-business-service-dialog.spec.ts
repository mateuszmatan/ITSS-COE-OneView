import { DIALOG_DATA, DialogRef } from '@angular/cdk/dialog';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { inject } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { GroupingDialog } from '@common/shared/grouping-dialog';
import { buttonOf, fieldOf, helpOf, inputOf, text, unexplained } from '@common/testing/dom';
import { qualityBusinessService, qualityBusinessServices } from '../testing/fixtures';
import { QualityBusinessService } from './qa-models';
import { QualityApi } from './qa-api';
import { businessServiceDialog } from './quality-business-service-dialog';

describe('businessServiceDialog in the grouping dialog', () => {
  let fixture: ComponentFixture<GroupingDialog<QualityBusinessService>>;
  let http: HttpTestingController;
  const close = vi.fn();
  const reloaded = vi.fn();
  const custody = () => qualityBusinessServices()[1];

  async function open(
    businessService: QualityBusinessService,
    linesOfBusiness = ['Investor Services', 'Technology'],
  ) {
    TestBed.configureTestingModule({
      imports: [GroupingDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: DIALOG_DATA,
          useFactory: () =>
            businessServiceDialog(inject(QualityApi), {
              businessService,
              linesOfBusiness,
              reloaded,
            }),
        },
        { provide: DialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent<GroupingDialog<QualityBusinessService>>(GroupingDialog);
    await fixture.whenStable();
  }

  afterEach(() => {
    http.verify();
    close.mockReset();
    reloaded.mockReset();
  });

  const page = () => fixture.nativeElement as HTMLElement;
  const field = () => inputOf(page(), 'Line of business (LOB)');
  const suggestions = () => [...page().querySelectorAll<HTMLButtonElement>('.suggestion')];

  async function type(value: string) {
    field().value = value;
    field().dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function submit() {
    page().querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();
  }

  it('offers the lines of business already in use and saves the one chosen', async () => {
    await open(custody());

    expect(text(page().querySelector('h2'))).toBe('Line of business of Custody');
    expect(text(page().querySelector('.intro'))).toBe(
      'Custody has no applications in the catalog yet. Every application added to it shows this line of business in QM Metrics.',
    );
    expect(field().value).toBe('');
    expect(unexplained(page())).toEqual([]);
    expect(helpOf(fieldOf(page(), 'Line of business (LOB)')!)).toContain(
      'write a LOB the same way for every business service that belongs to it',
    );
    expect(text(page().querySelector('ov-hint'))).toBe(
      'Leave it empty when the business service belongs to no line of business',
    );
    expect(suggestions().map(text)).toEqual(['Investor Services', 'Technology']);
    expect(
      [...page().querySelectorAll<HTMLOptionElement>('datalist option')].map(
        (option) => option.value,
      ),
    ).toEqual(['Investor Services', 'Technology']);
    expect(field().getAttribute('list')).toBe(page().querySelector('datalist')?.id);
    expect(page().querySelector('.suggestions')?.getAttribute('aria-label')).toBe(
      'Lines of business already in use',
    );

    buttonOf(page(), 'Investor Services').click();
    await fixture.whenStable();
    expect(field().value).toBe('Investor Services');
    expect(suggestions().map((button) => button.getAttribute('aria-pressed'))).toEqual([
      'true',
      'false',
    ]);
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/qa/business-services/4' });
    expect(request.request.body).toEqual({ lineOfBusiness: 'Investor Services', version: null });
    const saved = { ...custody(), lineOfBusiness: 'Investor Services', version: 0 };
    request.flush(saved);

    expect(close).toHaveBeenCalledWith(saved);
  });

  it('saves a new line of business trimmed, with the version it was read at', async () => {
    await open(qualityBusinessService(), []);

    expect(text(page().querySelector('.intro'))).toContain(
      'Corporate Technology has 1 application',
    );
    expect(field().value).toBe('Technology');
    expect(page().querySelector('.suggestions')).toBeNull();
    expect(page().querySelector('datalist')).toBeNull();
    expect(field().hasAttribute('list')).toBe(false);

    await type('  Markets ');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/qa/business-services/3' });
    expect(request.request.body).toEqual({ lineOfBusiness: 'Markets', version: 1 });
    request.flush(qualityBusinessService({ lineOfBusiness: 'Markets', version: 2 }));

    expect(close).toHaveBeenCalledWith(
      qualityBusinessService({ lineOfBusiness: 'Markets', version: 2 }),
    );
  });

  it('takes a business service out of its line of business when the field is emptied', async () => {
    await open(qualityBusinessService());

    await type('   ');
    await submit();

    const request = http.expectOne({ method: 'PUT', url: '/api/qa/business-services/3' });
    expect(request.request.body).toEqual({ lineOfBusiness: null, version: 1 });
    request.flush(qualityBusinessService({ lineOfBusiness: null, version: 2 }));

    expect(close).toHaveBeenCalled();
  });

  it('does not send a name that is too long, and shows what the portal refuses at the field', async () => {
    await open(qualityBusinessService());

    await type('x'.repeat(201));
    await submit();
    http.expectNone('/api/qa/business-services/3');
    expect(
      text(fieldOf(page(), 'Line of business (LOB)')?.querySelector('.invalid-feedback')),
    ).toBe('At most 200 characters');

    await type('Markets');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/qa/business-services/3' })
      .flush(
        { errors: [{ field: 'lineOfBusiness', message: 'must be at most 200 characters' }] },
        { status: 400, statusText: 'Bad Request' },
      );
    await fixture.whenStable();

    expect(
      text(fieldOf(page(), 'Line of business (LOB)')?.querySelector('.invalid-feedback')),
    ).toBe('must be at most 200 characters');
    expect(text(page().querySelector('[role=alert]'))).toBe(
      'The portal did not accept some values. They are marked in the form.',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('shows what someone else saved in the meantime and saves again with their version', async () => {
    await open(qualityBusinessService());

    await type('Markets');
    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/qa/business-services/3' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    const theirs = [
      qualityBusinessService({ lineOfBusiness: 'Operations', version: 2 }),
      ...qualityBusinessServices().slice(1),
    ];
    http.expectOne({ method: 'GET', url: '/api/qa/business-services' }).flush(theirs);
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toBe(
      'Not saved: someone else changed the line of business of Corporate Technology after you opened it. The form now shows their value: make your change again, then save.',
    );
    expect(field().value).toBe('Operations');
    expect(reloaded).toHaveBeenCalledWith(theirs);
    expect(close).not.toHaveBeenCalled();

    await type('Markets');
    await submit();
    const again = http.expectOne({ method: 'PUT', url: '/api/qa/business-services/3' });
    expect(again.request.body).toEqual({ lineOfBusiness: 'Markets', version: 2 });
    again.flush(qualityBusinessService({ lineOfBusiness: 'Markets', version: 3 }));

    expect(close).toHaveBeenCalled();
  });

  it('says when the business service is gone or their value could not be loaded', async () => {
    await open(qualityBusinessService());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/qa/business-services/3' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    http
      .expectOne({ method: 'GET', url: '/api/qa/business-services' })
      .flush(qualityBusinessServices().slice(1));
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toBe(
      'Not saved: someone else changed the line of business of Corporate Technology after you opened it. Corporate Technology is no longer a business service of the catalog, so there is nothing to save.',
    );
    expect(reloaded).toHaveBeenCalledWith(qualityBusinessServices().slice(1));

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/qa/business-services/3' })
      .flush({ detail: 'stale' }, { status: 409, statusText: 'Conflict' });
    http
      .expectOne({ method: 'GET', url: '/api/qa/business-services' })
      .flush({ detail: 'down' }, { status: 503, statusText: 'Service Unavailable' });
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toBe(
      'Not saved: someone else changed the line of business of Corporate Technology after you opened it. Their value could not be loaded: down',
    );
    expect(close).not.toHaveBeenCalled();
  });

  it('says why the line of business could not be saved', async () => {
    await open(qualityBusinessService());

    await submit();
    http
      .expectOne({ method: 'PUT', url: '/api/qa/business-services/3' })
      .flush(
        { detail: 'Business service 3 does not exist' },
        { status: 404, statusText: 'Not Found' },
      );
    await fixture.whenStable();

    expect(text(page().querySelector('[role=alert]'))).toBe('Business service 3 does not exist');
    expect(close).not.toHaveBeenCalled();
  });
});
