import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  AGILE_VIEW_AS_KEY,
  AgileViewer,
  VIEW_AS_HEADER,
  agileViewAsInterceptor,
} from './agile-viewer';

describe('AgileViewer', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
  });

  it('views Agile COE as the administrator until a person is chosen', () => {
    const viewer = TestBed.inject(AgileViewer);

    expect(viewer.viewAs()).toBeNull();
    expect(sessionStorage.getItem(AGILE_VIEW_AS_KEY)).toBeNull();
  });

  it('keeps the person chosen for the browser session under oneview.agile.viewAs', () => {
    const viewer = TestBed.inject(AgileViewer);

    viewer.view('  ann.lee@bbh.com ');

    expect(AGILE_VIEW_AS_KEY).toBe('oneview.agile.viewAs');
    expect(viewer.viewAs()).toBe('ann.lee@bbh.com');
    expect(sessionStorage.getItem('oneview.agile.viewAs')).toBe('ann.lee@bbh.com');
  });

  it('starts with the person chosen earlier in the session', () => {
    sessionStorage.setItem(AGILE_VIEW_AS_KEY, ' joe.coach@bbh.com ');

    expect(TestBed.inject(AgileViewer).viewAs()).toBe('joe.coach@bbh.com');
  });

  it('goes back to the administrator and forgets the person', () => {
    const viewer = TestBed.inject(AgileViewer);
    viewer.view('ann.lee@bbh.com');

    viewer.backToAdministrator();

    expect(viewer.viewAs()).toBeNull();
    expect(sessionStorage.getItem(AGILE_VIEW_AS_KEY)).toBeNull();

    viewer.view('ann.lee@bbh.com');
    viewer.view('   ');

    expect(viewer.viewAs()).toBeNull();
    expect(sessionStorage.getItem(AGILE_VIEW_AS_KEY)).toBeNull();
  });

  it('does not tell its readers again when the same person is chosen', () => {
    const viewer = TestBed.inject(AgileViewer);
    viewer.view('ann.lee@bbh.com');
    const write = vi.spyOn(Storage.prototype, 'setItem');

    viewer.view('ann.lee@bbh.com ');

    expect(write).not.toHaveBeenCalled();
  });

  it('works without the session storage of the browser', () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new Error('denied');
    });
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('denied');
    });
    vi.spyOn(Storage.prototype, 'removeItem').mockImplementation(() => {
      throw new Error('denied');
    });
    const viewer = TestBed.inject(AgileViewer);

    expect(viewer.viewAs()).toBeNull();
    viewer.view('ann.lee@bbh.com');
    expect(viewer.viewAs()).toBe('ann.lee@bbh.com');
    viewer.backToAdministrator();
    expect(viewer.viewAs()).toBeNull();
  });
});

describe('agileViewAsInterceptor', () => {
  let client: HttpClient;
  let http: HttpTestingController;
  let viewer: AgileViewer;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([agileViewAsInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    client = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
    viewer = TestBed.inject(AgileViewer);
  });

  afterEach(() => {
    http.verify();
    sessionStorage.removeItem(AGILE_VIEW_AS_KEY);
  });

  function headerOf(url: string, method: 'GET' | 'POST' = 'GET'): string | null {
    (method === 'GET' ? client.get(url) : client.post(url, {})).subscribe();
    const request = http.expectOne(url);
    request.flush({});
    return request.request.headers.get(VIEW_AS_HEADER);
  }

  it('sends no header while the administrator looks at Agile COE as himself', () => {
    expect(VIEW_AS_HEADER).toBe('X-OneView-View-As');
    expect(headerOf('/api/agile/access')).toBeNull();
  });

  it('adds the person viewed to every request of Agile COE, reading or changing', () => {
    viewer.view('ann.lee@bbh.com');

    expect(headerOf('/api/agile/access')).toBe('ann.lee@bbh.com');
    expect(headerOf('/api/agile/dashboard/departments/3')).toBe('ann.lee@bbh.com');
    expect(headerOf('/api/agile/products/1/assessments', 'POST')).toBe('ann.lee@bbh.com');
  });

  it.each([
    '/api/qa/summary',
    '/api/products/2/apollo-id',
    '/api/departments',
    '/api/agile',
    '/api/agileish/access',
    'https://grafana.bbh.com/api/agile/access',
  ])('leaves %s alone, it is not a request of Agile COE', (url) => {
    viewer.view('ann.lee@bbh.com');

    expect(headerOf(url)).toBeNull();
  });

  it('follows the person chosen from one request to the next', () => {
    viewer.view('ann.lee@bbh.com');
    expect(headerOf('/api/agile/model')).toBe('ann.lee@bbh.com');

    viewer.view('joe.coach@bbh.com');
    expect(headerOf('/api/agile/model')).toBe('joe.coach@bbh.com');

    viewer.backToAdministrator();
    expect(headerOf('/api/agile/model')).toBeNull();
  });
});
